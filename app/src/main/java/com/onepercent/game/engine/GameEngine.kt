package com.onepercent.game.engine

import com.onepercent.game.model.ChaosContent
import com.onepercent.game.model.ChaosNotification
import com.onepercent.game.model.CursedPhone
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
import kotlin.math.roundToInt
import kotlin.random.Random

class GameEngine(
    private val scope: CoroutineScope,
    initialBestTimeSec: Float,
    initialVolts: Int = 0,
    initialUnlockedPhones: Set<CursedPhone> = setOf(CursedPhone.HAND_ME_DOWN),
    initialSelectedPhone: CursedPhone = CursedPhone.HAND_ME_DOWN,
    private val onNewBestTime: (Float) -> Unit,
    private val onMetaUpdated: (volts: Int, unlocked: Set<CursedPhone>, selected: CursedPhone) -> Unit = { _, _, _ -> },
    private val onRunFinished: (elapsedSec: Float, hazardsCleared: Int, bestTimeSec: Float, voltsEarned: Int) -> Unit = { _, _, _, _ -> }
) {
    private val _state = MutableStateFlow(
        GameState(
            bestTimeSec = initialBestTimeSec,
            totalVolts = initialVolts,
            unlockedPhones = initialUnlockedPhones,
            selectedPhone = initialSelectedPhone
        )
    )
    val state: StateFlow<GameState> = _state.asStateFlow()

    private val _events = MutableSharedFlow<FeedbackEvent>(extraBufferCapacity = 24)
    val events: SharedFlow<FeedbackEvent> = _events.asSharedFlow()

    private var loopJob: Job? = null
    private var nextId = 1L
    private var spawnCooldown = 1.0f
    private var crisisCooldown = 8.5f
    private var boostCooldown = 10.0f
    private var bannerTimer = 0f
    private var callRingTimer = 0f
    private var runBonusVolts = 0

    fun toggleSound() {
        _state.update { it.copy(soundEnabled = !it.soundEnabled) }
    }

    fun setBestTime(bestSec: Float) {
        _state.update { it.copy(bestTimeSec = bestSec.coerceAtLeast(0f)) }
    }

    fun setMetaState(volts: Int, unlocked: Set<CursedPhone>, selected: CursedPhone) {
        val safeUnlocked = unlocked + CursedPhone.HAND_ME_DOWN
        val safeSelected = if (selected in safeUnlocked) selected else CursedPhone.HAND_ME_DOWN
        _state.update {
            it.copy(
                totalVolts = volts.coerceAtLeast(0),
                unlockedPhones = safeUnlocked,
                selectedPhone = safeSelected
            )
        }
    }

    fun selectOrBuyPhone(phone: CursedPhone) {
        val s = _state.value
        if (phone in s.unlockedPhones) {
            _state.update { it.copy(selectedPhone = phone) }
            onMetaUpdated(s.totalVolts, s.unlockedPhones, phone)
            emit(FeedbackEvent.TAP_FIX)
        } else if (s.totalVolts >= phone.costVolts) {
            val remainingVolts = s.totalVolts - phone.costVolts
            val newUnlocked = s.unlockedPhones + phone
            _state.update {
                it.copy(
                    totalVolts = remainingVolts,
                    unlockedPhones = newUnlocked,
                    selectedPhone = phone
                )
            }
            onMetaUpdated(remainingVolts, newUnlocked, phone)
            emit(FeedbackEvent.MISSION_COMPLETE)
        } else {
            emit(FeedbackEvent.MISTAKE_PENALTY)
        }
    }

    fun startGame() {
        loopJob?.cancel()
        spawnCooldown = 0.75f
        crisisCooldown = 8.0f
        boostCooldown = 9.5f
        bannerTimer = 0f
        callRingTimer = 0f
        runBonusVolts = 0

        val prev = _state.value
        val phone = prev.selectedPhone
        val startBrightness = if (phone == CursedPhone.MOMS_PHONE) 0.95f else 0.08f

        _state.value = GameState(
            phase = GamePhase.PLAYING,
            charge = 100f,
            elapsedSec = 0f,
            bestTimeSec = prev.bestTimeSec,
            isNewBest = false,
            brightness = startBrightness,
            missionTitle = ChaosContent.missions.random(),
            missionProgress = 0f,
            missionsCompleted = 0,
            nextPerkAtSec = 20f,
            totalVolts = prev.totalVolts,
            unlockedPhones = prev.unlockedPhones,
            selectedPhone = phone,
            soundEnabled = prev.soundEnabled
        )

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
        _state.update { it.copy(phase = GamePhase.PAUSED, isHoldingBoost = false) }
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
                totalVolts = prev.totalVolts,
                unlockedPhones = prev.unlockedPhones,
                selectedPhone = prev.selectedPhone,
                soundEnabled = prev.soundEnabled
            )
        }
    }

    fun setHoldingBoost(holding: Boolean) {
        if (_state.value.phase != GamePhase.PLAYING) return
        _state.update { it.copy(isHoldingBoost = holding) }
    }

    private fun tick(dt: Float) {
        val s = _state.value
        val phone = s.selectedPhone
        val newElapsed = s.elapsedSec + dt

        // Check Roguelike Perk Pick every 20s (unless using 2005 Brick Phone!)
        if (phone.allowPerks && newElapsed >= s.nextPerkAtSec && s.activeCrisis == null) {
            val available = PerkType.entries.filter { it !in s.ownedPerks }.shuffled().take(3)
            if (available.isNotEmpty()) {
                loopJob?.cancel()
                _state.update {
                    it.copy(
                        phase = GamePhase.PERK_PICK,
                        elapsedSec = newElapsed,
                        isHoldingBoost = false,
                        perkChoices = available,
                        nextPerkAtSec = it.nextPerkAtSec + 20f
                    )
                }
                emit(FeedbackEvent.BOOST_GRAB)
                return
            }
        }

        // Fever countdown
        val nextFeverLeft = (s.feverTimeLeft - dt).coerceAtLeast(0f)
        val inFever = nextFeverLeft > 0f

        // Combo decay
        var nextCombo = s.comboCount
        var nextComboTimer = s.comboTimerSec
        if (nextCombo > 0) {
            nextComboTimer -= dt
            if (nextComboTimer <= 0f) {
                nextCombo = 0
                nextComboTimer = 0f
            }
        }

        // Difficulty & Drain Calculation
        val difficulty = 1f + (newElapsed / 26f).coerceAtMost(2.3f)
        val oledMultiplier = if (PerkType.OLED_BLACKOUT in s.ownedPerks) 0.78f else 1f
        val baseDrain = (1.75f + (newElapsed * 0.052f).coerceAtMost(4.4f)) * oledMultiplier * phone.drainMultiplier
        val brightnessDrain = if (s.brightness > 0.22f) (s.brightness - 0.15f) * 8.0f else 0f
        val toggleDrain = s.activeToggles.sumOf { it.drainPerSec.toDouble() }.toFloat()
        val notifDrain = s.notifications.sumOf { it.drainPerSec.toDouble() }.toFloat()
        val callDrain = s.activeCall?.let { call ->
            if (call.acceptedPenaltyLeft > 0f) 9.5f else call.drainPerSec
        } ?: 0f
        val updateDrain = s.activeUpdateTrap?.drainPerSec ?: 0f
        val crisisDrain = s.activeCrisis?.drainPerSec ?: 0f
        val boostDrain = if (s.isHoldingBoost && !inFever) 4.4f else 0f

        val rawDrain = baseDrain + brightnessDrain + toggleDrain + notifDrain + callDrain + updateDrain + crisisDrain + boostDrain
        val totalDrain = if (inFever) 0f else rawDrain
        var newCharge = (s.charge - totalDrain * dt).coerceAtLeast(0f)

        // Hold-to-Boost Mission Progress!
        var nextMissionProgress = s.missionProgress
        var nextMissionsCompleted = s.missionsCompleted
        var nextMissionTitle = s.missionTitle
        var nextScore = s.score

        if (s.isHoldingBoost && s.activeCrisis == null && s.activeUpdateTrap == null) {
            val feverBoostMult = if (inFever) 2.0f else 1.0f
            val gainPerSec = 24f * phone.boostSpeedMultiplier * feverBoostMult
            nextMissionProgress += gainPerSec * dt
            nextScore += (15 * dt * s.comboMultiplier).roundToInt()

            if (nextMissionProgress >= 100f) {
                nextMissionProgress = 0f
                nextMissionsCompleted += 1
                nextMissionTitle = ChaosContent.missions.filterNot { it == s.missionTitle }.random()
                newCharge = (newCharge + 28f).coerceAtMost(100f)
                nextScore += 500 * s.comboMultiplier * (if (inFever) 2 else 1)
                runBonusVolts += (25 * phone.voltsMultiplier).roundToInt()
                showBanner("MISSION COMPLETE! +0.28% & +25V", isError = false)
                emit(FeedbackEvent.MISSION_COMPLETE)
            }
        }

        // Update call ring & accepted penalty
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
                missionTitle = nextMissionTitle,
                missionProgress = nextMissionProgress,
                missionsCompleted = nextMissionsCompleted,
                comboCount = nextCombo,
                comboTimerSec = nextComboTimer,
                feverTimeLeft = nextFeverLeft,
                score = nextScore,
                activeCall = updatedCall,
                activeCrisis = updatedCrisis,
                activeBoost = updatedBoost,
                statusBanner = updatedBanner,
                statusBannerIsError = updatedBannerErr
            )
        }

        // Spawn standard hazards
        spawnCooldown -= dt
        if (spawnCooldown <= 0f && _state.value.activeCrisis == null) {
            spawnHazard(newElapsed)
            val phoneSpeedMult = if (phone == CursedPhone.MOMS_PHONE) 1.35f else 1.0f
            val minGap = (1.55f / (difficulty * phoneSpeedMult)).coerceAtLeast(0.50f)
            val maxGap = (2.40f / (difficulty * phoneSpeedMult)).coerceAtLeast(0.90f)
            spawnCooldown = Random.nextFloat() * (maxGap - minGap) + minGap
        }

        // Spawn screen-hijacking random Phone Crisis
        crisisCooldown -= dt
        if (crisisCooldown <= 0f) {
            val current = _state.value
            if (current.activeCrisis == null && current.activeUpdateTrap == null) {
                spawnRandomCrisis(newElapsed)
                crisisCooldown = (Random.nextFloat() * 4.5f + 9.0f) / (1f + (newElapsed / 90f).coerceAtMost(0.5f))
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
        val s = _state.value
        val perks = s.ownedPerks
        val phone = s.selectedPhone

        // RGB Gaming Phone overheats twice as often!
        val roll = if (phone == CursedPhone.RGB_GAMING && Random.nextFloat() < 0.45f) {
            2
        } else {
            Random.nextInt(5)
        }

        val crisis: PhoneCrisis = when (roll) {
            0 -> {
                val (headline, subline) = ChaosContent.fakeAds.random()
                PhoneCrisis.FakeAd(
                    id = nextId++,
                    headline = headline,
                    subline = subline,
                    dodgesLeft = if (PerkType.AD_BLOCKER in perks || phone == CursedPhone.CYBERDECK_ROOT) 0 else 2,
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
                    tempCelsius = Random.nextInt(55, 65),
                    tapsNeeded = taps
                )
            }
            3 -> {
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
            else -> PhoneCrisis.BatteryRoulette(id = nextId++)
        }

        _state.update { it.copy(activeCrisis = crisis, isHoldingBoost = false) }
        emit(FeedbackEvent.HAZARD_SPAWN)
    }

    private fun spawnHazard(elapsedSec: Float) {
        val s = _state.value
        val candidates = mutableListOf<() -> Unit>()

        val inactiveToggles = ToggleType.entries.filter { it !in s.activeToggles }
        if (inactiveToggles.isNotEmpty()) {
            candidates.add {
                val picked = inactiveToggles.random()
                _state.update { it.copy(activeToggles = it.activeToggles + picked) }
                emit(FeedbackEvent.HAZARD_SPAWN)
            }
        }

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

        if ((elapsedSec >= 5f || s.selectedPhone == CursedPhone.MOMS_PHONE) && s.brightness < 0.35f) {
            candidates.add {
                val maxSpike = if (PerkType.DIM_LOCK in s.ownedPerks) 0.40f else 1.0f
                val spike = (Random.nextFloat() * 0.25f + 0.75f).coerceAtMost(maxSpike)
                _state.update { it.copy(brightness = spike) }
                emit(FeedbackEvent.HAZARD_SPAWN)
            }
        }

        if (elapsedSec >= 12f && s.activeCall == null) {
            candidates.add {
                if (PerkType.SPAM_SHIELD in s.ownedPerks || s.selectedPhone == CursedPhone.CYBERDECK_ROOT) {
                    _state.update {
                        it.copy(
                            charge = (it.charge + 4f).coerceAtMost(100f),
                            hazardsCleared = it.hazardsCleared + 1
                        )
                    }
                    showBanner("Firewall blocked spam call! (+0.04%)", isError = false)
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
        showBanner("${perk.title} equipped! (+0.10%)", isError = false)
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
            rewardHazardClear(baseCharge = 4.5f, feverGain = 22f, banner = "Fake ad destroyed!")
        }
    }

    fun onFakeAdBodyMistake() {
        if (_state.value.activeCrisis !is PhoneCrisis.FakeAd) return
        applyMistake(chargeLoss = 7f, message = "Clicked the scam ad! -0.07%")
    }

    fun onCloseFloodTab(tabName: String) {
        val crisis = _state.value.activeCrisis as? PhoneCrisis.TabFlood ?: return
        val remaining = crisis.tabs.filterNot { it == tabName }
        if (remaining.isEmpty()) {
            _state.update { it.copy(activeCrisis = null) }
            rewardHazardClear(baseCharge = 5.0f, feverGain = 24f, banner = "All Chrome tabs purged!")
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
            rewardHazardClear(baseCharge = 5.5f, feverGain = 24f, banner = "Phone cooled down!")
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
        _state.update { it.copy(activeCrisis = null) }
        rewardHazardClear(
            baseCharge = crisis.chargeReward,
            feverGain = 26f,
            banner = "Caught USB-C! +0.${crisis.chargeReward.toInt()}%",
            event = FeedbackEvent.BOOST_GRAB
        )
    }

    fun onSpinRoulette() {
        val crisis = _state.value.activeCrisis as? PhoneCrisis.BatteryRoulette ?: return
        val winChance = if (_state.value.selectedPhone == CursedPhone.GOLD_FLEX_PRO) 0.75f else 0.55f
        _state.update { it.copy(activeCrisis = null) }
        if (Random.nextFloat() < winChance) {
            runBonusVolts += crisis.bonusVolts
            rewardHazardClear(
                baseCharge = crisis.winCharge,
                feverGain = 30f,
                banner = "JACKPOT! +0.${crisis.winCharge.toInt()}% & +${crisis.bonusVolts}V",
                event = FeedbackEvent.MISSION_COMPLETE
            )
        } else {
            applyMistake(
                chargeLoss = crisis.loseCharge,
                message = "BUST! Lost -0.${crisis.loseCharge.toInt()}%!"
            )
        }
    }

    fun onSkipRoulette() {
        if (_state.value.activeCrisis !is PhoneCrisis.BatteryRoulette) return
        _state.update { it.copy(activeCrisis = null) }
        showBanner("Played it safe.", isError = false)
        emit(FeedbackEvent.TAP_FIX)
    }

    // --- Standard Hazard Interactions ---
    fun onToggleTapped(type: ToggleType) {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return

        if (type in s.activeToggles) {
            _state.update { it.copy(activeToggles = it.activeToggles - type) }
            rewardHazardClear(baseCharge = 1.4f, feverGain = 14f)
        } else {
            _state.update { it.copy(activeToggles = it.activeToggles + type) }
            applyMistake(chargeLoss = 0f, message = "${type.label} turned ON!")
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
            rewardHazardClear(baseCharge = 1.8f, feverGain = 15f)
        }
    }

    fun onDismissNotification(id: Long) {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        if (s.notifications.none { it.id == id }) return

        _state.update { it.copy(notifications = it.notifications.filterNot { n -> n.id == id }) }
        rewardHazardClear(baseCharge = 1.6f, feverGain = 15f, event = FeedbackEvent.SWIPE_DISMISS)
    }

    fun onDeclineCall() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        val call = s.activeCall ?: return
        if (call.acceptedPenaltyLeft > 0f) return

        _state.update { it.copy(activeCall = null) }
        rewardHazardClear(baseCharge = 2.5f, feverGain = 20f, banner = "Spam call blocked!")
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
                )
            )
        }
        applyMistake(chargeLoss = 6f, message = "You answered the spam call! -0.06%")
    }

    fun onDismissUpdateTrap() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        if (s.activeUpdateTrap == null) return

        _state.update { it.copy(activeUpdateTrap = null) }
        rewardHazardClear(baseCharge = 2.2f, feverGain = 18f)
    }

    fun onInstallUpdateMistake() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        if (s.activeUpdateTrap == null) return

        _state.update { it.copy(activeUpdateTrap = null) }
        applyMistake(chargeLoss = 14f, message = "Update drained your battery! -0.14%")
    }

    fun onGrabBoost() {
        val s = _state.value
        if (s.phase != GamePhase.PLAYING) return
        val boost = s.activeBoost ?: return

        _state.update { it.copy(activeBoost = null) }
        rewardHazardClear(
            baseCharge = boost.chargeBonus,
            feverGain = 18f,
            banner = "${boost.label} (+0.${boost.chargeBonus.toInt()}%)",
            event = FeedbackEvent.BOOST_GRAB
        )
    }

    private fun applyMistake(chargeLoss: Float, message: String) {
        _state.update {
            it.copy(
                streak = 0,
                comboCount = 0,
                comboTimerSec = 0f,
                charge = (it.charge - chargeLoss).coerceAtLeast(1f),
                shakeCounter = it.shakeCounter + 1
            )
        }
        showBanner(message, isError = true)
        emit(FeedbackEvent.MISTAKE_PENALTY)
    }

    private fun rewardHazardClear(
        baseCharge: Float,
        feverGain: Float = 15f,
        banner: String? = null,
        event: FeedbackEvent = FeedbackEvent.TAP_FIX
    ) {
        val s = _state.value
        val newCleared = s.hazardsCleared + 1
        val newCombo = s.comboCount + 1
        val newComboMult = (1 + (newCombo / 2)).coerceAtMost(10)
        val feverMult = if (s.isFeverActive) 2 else 1

        val turboBonus = if (PerkType.TURBO_THUMB in s.ownedPerks) 2.0f else 0f
        val siphonTriggered = PerkType.COMBO_SIPHON in s.ownedPerks && (newCleared % 4 == 0)
        val siphonBonus = if (siphonTriggered) 8.0f else 0f

        val foldFeverMult = if (s.selectedPhone == CursedPhone.FOLD_FLOP_Z) 1.25f else 1.0f
        var nextFeverGauge = if (s.isFeverActive) s.feverGauge else (s.feverGauge + feverGain * foldFeverMult)
        var nextFeverLeft = s.feverTimeLeft
        var feverJustTriggered = false

        if (!s.isFeverActive && nextFeverGauge >= 100f) {
            nextFeverGauge = 0f
            nextFeverLeft = 5.0f
            feverJustTriggered = true
        }

        _state.update {
            it.copy(
                hazardsCleared = newCleared,
                streak = it.streak + 1,
                comboCount = newCombo,
                comboTimerSec = 2.8f,
                score = it.score + (100 * newComboMult * feverMult),
                feverGauge = nextFeverGauge.coerceIn(0f, 100f),
                feverTimeLeft = nextFeverLeft,
                charge = (it.charge + baseCharge + turboBonus + siphonBonus).coerceAtMost(100f)
            )
        }

        when {
            feverJustTriggered -> {
                showBanner("FEVER OVERDRIVE! 0% DRAIN FOR 5s!", isError = false)
                emit(FeedbackEvent.FEVER_START)
            }
            siphonTriggered -> {
                showBanner("Combo Siphon! +0.08%", isError = false)
                emit(FeedbackEvent.BOOST_GRAB)
            }
            else -> {
                if (banner != null) showBanner(banner, isError = false)
                emit(event)
            }
        }
    }

    private fun handlePhoneDied(finalElapsed: Float) {
        loopJob?.cancel()
        val s = _state.value
        val prevBest = s.bestTimeSec
        val isNewBest = finalElapsed > prevBest
        val newBest = if (isNewBest) finalElapsed else prevBest
        if (isNewBest) {
            onNewBestTime(newBest)
        }

        val baseVolts = (finalElapsed * 1.4f).roundToInt() + (s.hazardsCleared * 2) + (s.missionsCompleted * 20)
        val earnedVolts = ((baseVolts * s.selectedPhone.voltsMultiplier).roundToInt() + runBonusVolts).coerceAtLeast(5)
        val updatedTotalVolts = s.totalVolts + earnedVolts

        onMetaUpdated(updatedTotalVolts, s.unlockedPhones, s.selectedPhone)
        onRunFinished(finalElapsed, s.hazardsCleared, newBest, earnedVolts)

        emit(FeedbackEvent.PHONE_DIED)

        _state.update {
            it.copy(
                phase = GamePhase.DYING,
                charge = 0f,
                elapsedSec = finalElapsed,
                bestTimeSec = newBest,
                isNewBest = isNewBest,
                isHoldingBoost = false,
                totalVolts = updatedTotalVolts,
                lastRunVoltsEarned = earnedVolts,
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
