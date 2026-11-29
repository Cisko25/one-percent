package com.onepercent.game.engine

import com.onepercent.game.model.ChaosContent
import com.onepercent.game.model.ChaosNotification
import com.onepercent.game.model.FeedbackEvent
import com.onepercent.game.model.GamePhase
import com.onepercent.game.model.GameState
import com.onepercent.game.model.PerkType
import com.onepercent.game.model.PhoneCrisis
import com.onepercent.game.model.PowerBoost
import com.onepercent.game.model.SpamCall
import com.onepercent.game.model.SystemUpdateTrap
import com.onepercent.game.model.ToggleType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.random.Random

class GameEngine(
    private val scope: CoroutineScope,
    initialBestTimeSec: Float,
    private val onNewBestTime: (Float) -> Unit,
    private val onRunFinished: (elapsedSec: Float, hazardsCleared: Int, bestTimeSec: Float) -> Unit = { _, _, _ -> }
) {
    private val _state = MutableStateFlow(GameState(bestTimeSec = initialBestTimeSec))
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<FeedbackEvent>(extraBufferCapacity = 16)
    val events: SharedFlow<FeedbackEvent> = _events.asSharedFlow()

    private var loopJob: Job? = null
    private var nextId = 1L
    private var spawnCooldown = 1.0f
    private var crisisCooldown = 8.5f
    private var boostCooldown = 10.0f
    private var bannerTimer = 0f
    private var callRingTimer = 0f

    fun toggleSound() {
        _state.update { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun setBestTime(bestSec: Float) {
        _state.update { it.copy(bestTimeSec = bestSec.coerceAtLeast(0f)) }
    }

    fun startGame() {
        loopJob?.cancel()
        spawnCooldown = 0.75f
        crisisCooldown = 8.0f
        boostCooldown = 9.5f
        bannerTimer = 0f
        callRingTimer = 0f

        _state.update { prev ->
            GameState(
                phase = GamePhase.PLAYING,
                charge = 100f,
                elapsedSec = 0f,
                bestTimeSec = prev.bestTimeSec,
                isNewBest = false,
                brightness = 0.08f,
                nextPerkAtSec = 20f,
                soundEnabled = prev.soundEnabled
            )
        }

        startLoop()
    }

    private fun startLoop() {
        loopJob?.cancel()
        loopJob = scope.launch {
            var lastTimeNs = System.nanoTime()
            while (isActive) {
                delay(16L)
                val nowNs = System.nanoTime()
                val dt = ((nowNs - lastTimeNs) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
                lastTimeNs = nowNs

                val current = _state.value
                if (current.phase != GamePhase.PLAYING) break

                tick(dt)
            }
        }
    }

    fun pauseGame() {
        if (_state.value.phase != GamePhase.PLAYING) return
        loopJob?.cancel()
        _state.update { it.copy(phase = GamePhase.PAUSED) }
    }

    fun resumeGame() {
        if (_state.value.phase != GamePhase.PAUSED) return
        _state.update { it.copy(phase = GamePhase.PLAYING) }
        startLoop()
    }

    fun returnToTitle() {
        loopJob?.cancel()
        _state.update { prev ->
            GameState(
                phase = GamePhase.TITLE,
                bestTimeSec = prev.bestTimeSec,
                soundEnabled = prev.soundEnabled
            )
        }
    }

    private fun tick(dt: Float) {
        val s = _state.value
        val newElapsed = s.elapsedSec + dt

        // Check if it's time for a Roguelike Perk Pick!
        if (newElapsed >= s.nextPerkAtSec && s.activeCrisis == null) {
            val available = PerkType.entries.filter { it !in s.ownedPerks }.shuffled().take(3)
            if (available.isNotEmpty()) {
                loopJob?.cancel()
                _state.update {
                    it.copy(
                        phase = GamePhase.PERK_PICK,
                        elapsedSec = newElapsed,
                        perkChoices = available,
                        nextPerkAtSec = it.nextPerkAtSec + 20f
                    )
                }
                emit(FeedbackEvent.BOOST_GRAB)
                return
            }
        }

        // Difficulty scales smoothly with survival time
        val difficulty = 1f + (newElapsed / 26f).coerceAtMost(2.3f)
        val oledMultiplier = if (PerkType.OLED_BLACKOUT in s.ownedPerks) 0.78f else 1f
        val baseDrain = (1.85f + (newElapsed * 0.055f).coerceAtMost(4.5f)) * oledMultiplier
        val brightnessDrain = if (s.brightness > 0.22f) (s.brightness - 0.15f) * 8.2f else 0f
        val toggleDrain = s.activeToggles.sumOf { it.drainPerSec.toDouble() }.toFloat()
        val notifDrain = s.notifications.sumOf { it.drainPerSec.toDouble() }.toFloat()
        val callDrain = s.activeCall?.let { call ->
            if (call.acceptedPenaltyLeft > 0f) 9.5f else call.drainPerSec
        } ?: 0f
        val updateDrain = s.activeUpdateTrap?.drainPerSec ?: 0f
        val crisisDrain = s.activeCrisis?.drainPerSec ?: 0f

        val totalDrain = baseDrain + brightnessDrain + toggleDrain + notifDrain + callDrain + updateDrain + crisisDrain
        val newCharge = (s.charge - totalDrain * dt).coerceAtLeast(0f)

        // Update call ring haptic cadence & accepted penalty countdown
        var updatedCall = s.activeCall
        if (updatedCall != null) {
            if (updatedCall.acceptedPenaltyLeft > 0f) {
                val left = updatedCall.acceptedPenaltyLeft - dt
                updatedCall = if (left <= 0f) null else updatedCall.copy(acceptedPenaltyLeft = left)
            } else {
                callRingTimer -= dt
                if (callRingTimer <= 0f) {
                    callRingTimer = 1.15f
                    emit(FeedbackEvent.CALL_RING)
                }
            }
        }

        // Animate Runaway Charger crisis if active
        var updatedCrisis = s.activeCrisis
        if (updatedCrisis is PhoneCrisis.RunawayCharger) {
            val left = updatedCrisis.remainingSec - dt
            if (left <= 0f) {
                updatedCrisis = null
                showBanner("Charger escaped!", isError = true)
            } else {
                var nx = updatedCrisis.posX + updatedCrisis.velX * dt
                var ny = updatedCrisis.posY + updatedCrisis.velY * dt
                var vx = updatedCrisis.velX
                var vy = updatedCrisis.velY
                if (nx < 0.08f) { nx = 0.08f; vx = -vx }
                if (nx > 0.92f) { nx = 0.92f; vx = -vx }
                if (ny < 0.12f) { ny = 0.12f; vy = -vy }
                if (ny > 0.88f) { ny = 0.88f; vy = -vy }
                updatedCrisis = updatedCrisis.copy(
                    posX = nx,
                    posY = ny,
                    velX = vx,
                    velY = vy,
                    remainingSec = left
                )
            }
        }

        // Update active power boost lifetime
        var updatedBoost = s.activeBoost
        if (updatedBoost != null) {
            val left = updatedBoost.remainingSec - dt
            updatedBoost = if (left <= 0f) null else updatedBoost.copy(remainingSec = left)
        }

        // Banner timer
        var updatedBanner = s.statusBanner
        var updatedBannerErr = s.statusBannerIsError
        if (bannerTimer > 0f) {
            bannerTimer -= dt
            if (bannerTimer <= 0f) {
                updatedBanner = null
                updatedBannerErr = false
            }
        }

        // Check phone death
        if (newCharge <= 0f) {
            handlePhoneDied(newElapsed)
            return
        }

        _state.update {
            it.copy(
                charge = newCharge,
                elapsedSec = newElapsed,
                currentDrainPerSec = totalDrain,
                activeCall = updatedCall,
                activeCrisis = updatedCrisis,
                activeBoost = updatedBoost,
                statusBanner = updatedBanner,
                statusBannerIsError = updatedBannerErr
            )
        }

        // Spawn standard hazards on escalating interval
        spawnCooldown -= dt
        if (spawnCooldown <= 0f && _state.value.activeCrisis == null) {
            spawnHazard(newElapsed)
            val minGap = (1.6f / difficulty).coerceAtLeast(0.55f)
            val maxGap = (2.45f / difficulty).coerceAtLeast(0.95f)
            spawnCooldown = Random.nextFloat() * (maxGap - minGap) + minGap
        }

        // Spawn screen-hijacking random Phone Crisis every ~9-14s
        crisisCooldown -= dt
        if (crisisCooldown <= 0f) {
            val current = _state.value
            if (current.activeCrisis == null && current.activeUpdateTrap == null) {
                spawnRandomCrisis(newElapsed)
                crisisCooldown = (Random.nextFloat() * 4.5f + 9.5f) / (1f + (newElapsed / 90f).coerceAtMost(0.5f))
            } else {
                crisisCooldown = 2.0f
            }
        }

        // Spawn occasional clutch power boost
        boostCooldown -= dt
        if (boostCooldown <= 0f) {
            if (_state.value.activeBoost == null && _state.value.activeCrisis == null && _state.value.charge < 82f) {
                val (label, bonus) = ChaosContent.boostLabels.random()
                val magnetMult = if (PerkType.CHARGER_MAGNET in _state.value.ownedPerks) 1.5f else 1f
                _state.update {
                    it.copy(
                        activeBoost = PowerBoost(
                            id = nextId++,
                            label = label,
                            chargeBonus = bonus * magnetMult,
                            remainingSec = 3.0f
                        )
                    )
                }
            }
            boostCooldown = Random.nextFloat() * 6f + 9f
        }
    }

    private fun spawnRandomCrisis(elapsedSec: Float) {
        val perks = _state.value.ownedPerks
        val roll = Random.nextInt(4)
        val crisis: PhoneCrisis = when (roll) {
            0 -> {
                val (headline, subline) = ChaosContent.fakeAds.random()
                PhoneCrisis.FakeAd(
                    id = nextId++,
                    headline = headline,
                    subline = subline,
                    dodgesLeft = if (PerkType.AD_BLOCKER in perks) 0 else 2,
                    cornerIndex = Random.nextInt(4)
                )
            }
            1 -> {
                val count = if (elapsedSec > 35f) 5 else 4
                PhoneCrisis.TabFlood(
                    id = nextId++,
                    tabs = ChaosContent.chromeTabs.shuffled().take(count)
                )
            }
            2 -> {
                val baseTaps = if (elapsedSec > 40f) 8 else 6
                val taps = if (PerkType.LIQUID_COOLING in perks) (baseTaps / 2).coerceAtLeast(3) else baseTaps
                PhoneCrisis.Overheat(
                    id = nextId++,
                    tempCelsius = Random.nextInt(54, 63),
                    tapsNeeded = taps
                )
            }
            else -> {
                val magnetMult = if (PerkType.CHARGER_MAGNET in perks) 1.5f else 1f
                val speed = 0.55f + (elapsedSec * 0.004f).coerceAtMost(0.35f)
                PhoneCrisis.RunawayCharger(
                    id = nextId++,
                    posX = Random.nextFloat() * 0.6f + 0.2f,
                    posY = Random.nextFloat() * 0.5f + 0.25f,
                    velX = if (Random.nextBoolean()) speed else -speed,
                    velY = if (Random.nextBoolean()) speed * 0.85f else -speed * 0.85f,
                    remainingSec = 4.2f,
                    chargeReward = 18f * magnetMult
                )
            }
        }

        _state.update { it.copy(activeCrisis = crisis) }
        emit(FeedbackEvent.HAZARD_SPAWN)
    }

    private fun spawnHazard(elapsedSec: Float) {
        val s = _state.value
        val candidates = mutableListOf<() -> Unit>()

        // 1. Rogue quick-setting toggle
        val inactiveToggles = ToggleType.entries.filter { it !in s.activeToggles }
        if (inactiveToggles.isNotEmpty()) {
            candidates.add {
                val picked = inactiveToggles.random()
                _state.update { it.copy(activeToggles = it.activeToggles + picked) }
                emit(FeedbackEvent.HAZARD_SPAWN)
            }
        }

        // 2. Notification card (cap at 3 visible)
        if (s.notifications.size < 3) {
            candidates.add {
                val template = ChaosContent.notifications.random()
                val notif = ChaosNotification(
                    id = nextId++,
                    appName = template.appName,
                    title = template.title,
                    body = template.body,
                    accentColorHex = template.accentColorHex
                )
                _state.update { it.copy(notifications = listOf(notif) + it.notifications) }
                emit(FeedbackEvent.HAZARD_SPAWN)
            }
        }

        // 3. Brightness spike (unlocks after 5s)
        if (elapsedSec >= 5f && s.brightness < 0.35f) {
            candidates.add {
                val maxSpike = if (PerkType.DIM_LOCK in s.ownedPerks) 0.40f else 1.0f
                val spike = (Random.nextFloat() * 0.25f + 0.75f).coerceAtMost(maxSpike)
                _state.update { it.copy(brightness = spike) }
                emit(FeedbackEvent.HAZARD_SPAWN)
            }
        }

        // 4. Spam call (unlocks after 12s)
        if (elapsedSec >= 12f && s.activeCall == null) {
            candidates.add {
                if (PerkType.SPAM_SHIELD in s.ownedPerks) {
                    _state.update {
                        it.copy(
                            charge = (it.charge + 4f).coerceAtMost(100f),
                            hazardsCleared = it.hazardsCleared + 1
                        )
                    }
                    showBanner("📵 Spam Shield auto-blocked call! (+0.04%)", isError = false)
                    emit(FeedbackEvent.TAP_FIX)
                } else {
                    val (caller, subtitle) = ChaosContent.spamCallers.random()
                    callRingTimer = 0.05f
                    _state.update {
                        it.copy(
                            activeCall = SpamCall(
                                id = nextId++,
                                callerName = caller,
                                subtitle = subtitle
                            )
                        )
                    }
                    emit(FeedbackEvent.CALL_RING)
                }
            }
        }

        // 5. System Update modal trap (unlocks after 22s)
        if (elapsedSec >= 22f && s.activeUpdateTrap == null) {
            candidates.add {
                val (version, body) = ChaosContent.updateTraps.random()
                _state.update {
                    it.copy(
                        activeUpdateTrap = SystemUpdateTrap(
                            id = nextId++,
                            versionTitle = version,
                            body = body,
                            swapButtons = elapsedSec >= 35f && Random.nextBoolean()
                        )
                    )
                }
                emit(FeedbackEvent.HAZARD_SPAWN)
            }
        }

        if (candidates.isNotEmpty()) {
            candidates.random().invoke()
        }
    }

    // --- Roguelike Perk Selection ---
    fun onSelectPerk(perk: PerkType) {
        val s = _state.value
        if (s.phase != GamePhase.PERK_PICK) return

        _state.update {
            it.copy(
                phase = GamePhase.PLAYING,
                ownedPerks = it.ownedPerks + perk,
                perkChoices = emptyList(),
                charge = (it.charge + 10f).coerceAtMost(100f)
            )
        }
        showBanner("${perk.emoji} ${perk.title} equipped! (+0.10%)", isError = false)
        emit(FeedbackEvent.BOOST_GRAB)
        startLoop()
    }

    // --- Phone Crisis Interactions ---
    fun onFakeAdCloseTapped() {
        val crisis = _state.value.activeCrisis as? PhoneCrisis.FakeAd ?: return
        if (crisis.dodgesLeft > 0) {
            val nextCorner = ((crisis.cornerIndex + Random.nextInt(1, 4)) % 4)
            _state.update {
                it.copy(
                    activeCrisis = crisis.copy(
                        dodgesLeft = crisis.dodgesLeft - 1,
                        cornerIndex = nextCorner
                    )
                )
            }
            emit(FeedbackEvent.HAZARD_SPAWN)
        } else {
            _state.update { it.copy(activeCrisis = null) }
            rewardHazardClear(baseCharge = 4.5f, banner = "Fake ad destroyed!")
        }
    }

    fun onFakeAdBodyMistake() {
        if (_state.value.activeCrisis !is PhoneCrisis.FakeAd) return
        _state.update {
            it.copy(
                streak = 0,
                charge = (it.charge - 7f).coerceAtLeast(1f)
            )
        }
        showBanner("Clicked the scam ad! -0.07%", isError = true)
        emit(FeedbackEvent.MISTAKE_PENALTY)
    }

    fun onCloseFloodTab(tabName: String) {
        val crisis = _state.value.activeCrisis as? PhoneCrisis.TabFlood ?: return
        val remaining = crisis.tabs.filterNot { it == tabName }
        if (remaining.isEmpty()) {
            _state.update { it.copy(activeCrisis = null) }
            rewardHazardClear(baseCharge = 5.0f, banner = "All Chrome tabs purged!")
        } else {
            _state.update { it.copy(activeCrisis = crisis.copy(tabs = remaining)) }
            emit(FeedbackEvent.SWIPE_DISMISS)
        }
    }

    fun onCoolPhoneTap() {
        val crisis = _state.value.activeCrisis as? PhoneCrisis.Overheat ?: return
        val nextTaps = crisis.tapsDone + 1
        if (nextTaps >= crisis.tapsNeeded) {
            _state.update { it.copy(activeCrisis = null) }
            rewardHazardClear(baseCharge = 5.5f, banner = "Phone cooled down! ❄️")
        } else {
            val cooledTemp = (crisis.tempCelsius - 4).coerceAtLeast(36)
            _state.update {
                it.copy(activeCrisis = crisis.copy(tapsDone = nextTaps, tempCelsius = cooledTemp))
            }
            emit(FeedbackEvent.TAP_FIX)
        }
    }

    fun onCatchRunawayCharger() {
        val crisis = _state.value.activeCrisis as? PhoneCrisis.RunawayCharger ?: return
        _state.update {
            it.copy(
                activeCrisis = null,
                charge = (it.charge + crisis.chargeReward).coerceAtMost(100f),
                hazardsCleared = it.hazardsCleared + 1,
                streak = it.streak + 1
            )
        }
        showBanner("🔌 Caught USB-C! +0.${crisis.chargeReward.toInt()}%", isError = false)
        emit(FeedbackEvent.BOOST_GRAB)
    }

    // --- Standard Hazard Interactions ---
    fun onToggleTapped(type: ToggleType) {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return

        if (type in s.activeToggles) {
            _state.update { it.copy(activeToggles = it.activeToggles - type) }
            rewardHazardClear(baseCharge = 1.4f)
        } else {
            _state.update {
                it.copy(
                    activeToggles = it.activeToggles + type,
                    streak = 0
                )
            }
            showBanner("${type.label} turned ON!", isError = true)
            emit(FeedbackEvent.MISTAKE_PENALTY)
        }
    }

    fun onBrightnessChanged(newValue: Float) {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return

        val clamped = newValue.coerceIn(0f, 1f)
        val wasHigh = s.brightness > 0.25f
        val isNowSafe = clamped <= 0.15f

        _state.update { it.copy(brightness = clamped) }
        if (wasHigh && isNowSafe) {
            rewardHazardClear(baseCharge = 1.8f)
        }
    }

    fun onDismissNotification(id: Long) {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        if (s.notifications.none { it.id == id }) return

        _state.update { it.copy(notifications = it.notifications.filterNot { n -> n.id == id }) }
        rewardHazardClear(baseCharge = 1.6f, event = FeedbackEvent.SWIPE_DISMISS)
    }

    fun onDeclineCall() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        val call = s.activeCall ?: return
        if (call.acceptedPenaltyLeft > 0f) return

        _state.update { it.copy(activeCall = null) }
        rewardHazardClear(baseCharge = 2.5f, banner = "Spam call blocked!")
    }

    fun onAcceptCallMistake() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        val call = s.activeCall ?: return
        if (call.acceptedPenaltyLeft > 0f) return

        _state.update {
            it.copy(
                activeCall = call.copy(
                    subtitle = "Awkward silence... draining fast!",
                    acceptedPenaltyLeft = 2.0f
                ),
                streak = 0,
                charge = (it.charge - 6f).coerceAtLeast(1f)
            )
        }
        showBanner("You answered the spam call! -0.06%", isError = true)
        emit(FeedbackEvent.MISTAKE_PENALTY)
    }

    fun onDismissUpdateTrap() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        if (s.activeUpdateTrap == null) return

        _state.update { it.copy(activeUpdateTrap = null) }
        rewardHazardClear(baseCharge = 2.2f)
    }

    fun onInstallUpdateMistake() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        if (s.activeUpdateTrap == null) return

        _state.update {
            it.copy(
                activeUpdateTrap = null,
                streak = 0,
                charge = (it.charge - 14f).coerceAtLeast(1f)
            )
        }
        showBanner("Update drained your battery! -0.14%", isError = true)
        emit(FeedbackEvent.MISTAKE_PENALTY)
    }

    fun onGrabBoost() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        val boost = s.activeBoost ?: return

        _state.update {
            it.copy(
                activeBoost = null,
                charge = (it.charge + boost.chargeBonus).coerceAtMost(100f),
                hazardsCleared = it.hazardsCleared + 1,
                streak = it.streak + 1
            )
        }
        showBanner("${boost.label} (+0.${boost.chargeBonus.toInt()}%)", isError = false)
        emit(FeedbackEvent.BOOST_GRAB)
    }

    private fun rewardHazardClear(
        baseCharge: Float,
        banner: String? = null,
        event: FeedbackEvent = FeedbackEvent.TAP_FIX
    ) {
        val s = _state.value
        val newCleared = s.hazardsCleared + 1
        val turboBonus = if (PerkType.TURBO_THUMB in s.ownedPerks) 2.0f else 0f
        val siphonTriggered = PerkType.COMBO_SIPHON in s.ownedPerks && (newCleared % 4 == 0)
        val siphonBonus = if (siphonTriggered) 8.0f else 0f

        _state.update {
            it.copy(
                hazardsCleared = newCleared,
                streak = it.streak + 1,
                charge = (it.charge + baseCharge + turboBonus + siphonBonus).coerceAtMost(100f)
            )
        }

        if (siphonTriggered) {
            showBanner("⚡ Combo Siphon! +0.08%", isError = false)
            emit(FeedbackEvent.BOOST_GRAB)
        } else {
            if (banner != null) showBanner(banner, isError = false)
            emit(event)
        }
    }

    private fun handlePhoneDied(finalElapsed: Float) {
        loopJob?.cancel()
        val prevBest = _state.value.bestTimeSec
        val hazardsCleared = _state.value.hazardsCleared
        val isNewBest = finalElapsed > prevBest
        val newBest = if (isNewBest) finalElapsed else prevBest
        if (isNewBest) {
            onNewBestTime(newBest)
        }
        onRunFinished(finalElapsed, hazardsCleared, newBest)

        emit(FeedbackEvent.PHONE_DIED)

        _state.update {
            it.copy(
                phase = GamePhase.DYING,
                charge = 0f,
                elapsedSec = finalElapsed,
                bestTimeSec = newBest,
                isNewBest = isNewBest,
                activeCall = null,
                activeUpdateTrap = null,
                activeCrisis = null,
                activeBoost = null
            )
        }

        scope.launch {
            delay(850L)
            _state.update {
                if (it.phase == GamePhase.DYING) it.copy(phase = GamePhase.GAME_OVER) else it
            }
        }
    }

    private fun showBanner(message: String, isError: Boolean) {
        bannerTimer = 1.5f
        _state.update {
            it.copy(statusBanner = message, statusBannerIsError = isError)
        }
    }

    private fun emit(event: FeedbackEvent) {
        _events.tryEmit(event)
    }

    fun stop() {
        loopJob?.cancel()
    }
}
