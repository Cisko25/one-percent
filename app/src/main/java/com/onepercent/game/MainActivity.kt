package com.onepercent.game

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.lifecycleScope
import com.onepercent.game.auth.GoogleAuthService
import com.onepercent.game.data.FirebaseService
import com.onepercent.game.data.LeaderboardEntry
import com.onepercent.game.engine.GameEngine
import com.onepercent.game.feedback.FeedbackManager
import com.onepercent.game.model.CursedPhone
import com.onepercent.game.model.RankBadge
import com.onepercent.game.ui.OnePercentApp
import com.onepercent.game.ui.OnePercentTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var engine: GameEngine
    private lateinit var feedback: FeedbackManager
    private lateinit var authService: GoogleAuthService
    private val firebaseService = FirebaseService()
    private val leaderboardFlow = MutableStateFlow<List<LeaderboardEntry>>(emptyList())
    private val isLoadingLeaderboardFlow = MutableStateFlow(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        authService = GoogleAuthService(this)
        val initialUserId = authService.authState.value.user?.id
        val savedBest = prefs.getFloat(bestTimeKey(initialUserId), 0f)
        val savedVolts = prefs.getInt(voltsKey(initialUserId), 0)
        val savedUnlocked = loadUnlockedPhones(prefs, initialUserId)
        val savedSelected = CursedPhone.fromId(prefs.getString(selectedPhoneKey(initialUserId), null))

        feedback = FeedbackManager(this)
        engine = GameEngine(
            scope = lifecycleScope,
            initialBestTimeSec = savedBest,
            initialVolts = savedVolts,
            initialUnlockedPhones = savedUnlocked,
            initialSelectedPhone = savedSelected,
            onNewBestTime = { newBest ->
                val uid = authService.authState.value.user?.id
                prefs.edit().putFloat(bestTimeKey(uid), newBest).apply()
            },
            onMetaUpdated = { volts, unlocked, selected ->
                val user = authService.authState.value.user
                val uid = user?.id
                saveMetaLocal(prefs, uid, volts, unlocked, selected)
                if (user != null) {
                    lifecycleScope.launch {
                        firebaseService.saveMeta(user, volts, unlocked, selected)
                    }
                }
            },
            onRunFinished = { elapsedSec, hazardsCleared, bestTimeSec, _ ->
                val user = authService.authState.value.user
                if (user != null) {
                    lifecycleScope.launch {
                        firebaseService.recordRun(
                            user = user,
                            elapsedSec = elapsedSec,
                            hazardsCleared = hazardsCleared,
                            bestTimeSec = bestTimeSec
                        )
                        refreshLeaderboard()
                    }
                }
            }
        )

        // Sync per-account cloud profile whenever signed-in user changes (or signs out)
        lifecycleScope.launch {
            authService.authState.collect { auth ->
                val user = auth.user
                if (user != null) {
                    val userLocalBest = prefs.getFloat(bestTimeKey(user.id), 0f)
                    val userLocalVolts = prefs.getInt(voltsKey(user.id), 0)
                    val userLocalUnlocked = loadUnlockedPhones(prefs, user.id)
                    val userLocalSelected = CursedPhone.fromId(prefs.getString(selectedPhoneKey(user.id), null))

                    engine.setBestTime(userLocalBest)
                    engine.setMetaState(userLocalVolts, userLocalUnlocked, userLocalSelected)

                    val cloudStats = firebaseService.syncOnSignIn(
                        user = user,
                        localBestSec = userLocalBest,
                        localVolts = userLocalVolts,
                        localUnlocked = userLocalUnlocked,
                        localSelected = userLocalSelected
                    )
                    prefs.edit().putFloat(bestTimeKey(user.id), cloudStats.bestTimeSec).apply()
                    saveMetaLocal(prefs, user.id, cloudStats.volts, cloudStats.unlockedPhones, cloudStats.selectedPhone)

                    engine.setBestTime(cloudStats.bestTimeSec)
                    engine.setMetaState(cloudStats.volts, cloudStats.unlockedPhones, cloudStats.selectedPhone)
                    refreshLeaderboard()
                } else {
                    val guestBest = prefs.getFloat(bestTimeKey(null), 0f)
                    val guestVolts = prefs.getInt(voltsKey(null), 0)
                    val guestUnlocked = loadUnlockedPhones(prefs, null)
                    val guestSelected = CursedPhone.fromId(prefs.getString(selectedPhoneKey(null), null))
                    engine.setBestTime(guestBest)
                    engine.setMetaState(guestVolts, guestUnlocked, guestSelected)
                }
            }
        }

        refreshLeaderboard()

        intent?.data?.let { uri ->
            lifecycleScope.launch { authService.handleAuthCallback(uri) }
        }

        setContent {
            OnePercentTheme {
                val state by engine.state.collectAsState()
                val authState by authService.authState.collectAsState()
                val leaderboard by leaderboardFlow.collectAsState()
                val isLoadingLeaderboard by isLoadingLeaderboardFlow.collectAsState()

                LaunchedEffect(Unit) {
                    engine.events.collect { event ->
                        feedback.trigger(event, soundEnabled = engine.state.value.soundEnabled)
                    }
                }

                OnePercentApp(
                    state = state,
                    authState = authState,
                    leaderboard = leaderboard,
                    isLoadingLeaderboard = isLoadingLeaderboard,
                    onRefreshLeaderboard = ::refreshLeaderboard,
                    onGoogleSignIn = { authService.startSignIn(this@MainActivity) },
                    onGoogleSignOut = authService::signOut,
                    onStartGame = engine::startGame,
                    onPauseGame = engine::pauseGame,
                    onResumeGame = engine::resumeGame,
                    onToggleSound = engine::toggleSound,
                    onSelectOrBuyPhone = engine::selectOrBuyPhone,
                    onSetHoldingBoost = engine::setHoldingBoost,
                    onToggleTapped = engine::onToggleTapped,
                    onBrightnessChanged = engine::onBrightnessChanged,
                    onDismissNotification = engine::onDismissNotification,
                    onDeclineCall = engine::onDeclineCall,
                    onAcceptCallMistake = engine::onAcceptCallMistake,
                    onDismissUpdateTrap = engine::onDismissUpdateTrap,
                    onInstallUpdateMistake = engine::onInstallUpdateMistake,
                    onGrabBoost = engine::onGrabBoost,
                    onSelectPerk = engine::onSelectPerk,
                    onFakeAdCloseTapped = engine::onFakeAdCloseTapped,
                    onFakeAdBodyMistake = engine::onFakeAdBodyMistake,
                    onCloseFloodTab = engine::onCloseFloodTab,
                    onCoolPhoneTap = engine::onCoolPhoneTap,
                    onCatchRunawayCharger = engine::onCatchRunawayCharger,
                    onSpinRoulette = engine::onSpinRoulette,
                    onSkipRoulette = engine::onSkipRoulette,
                    onShareScore = ::shareScore,
                    onReturnToTitle = engine::returnToTitle
                )
            }
        }
    }

    private fun refreshLeaderboard() {
        lifecycleScope.launch {
            isLoadingLeaderboardFlow.value = true
            leaderboardFlow.value = firebaseService.fetchLeaderboard(limit = 10)
            isLoadingLeaderboardFlow.value = false
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        intent.data?.let { uri ->
            lifecycleScope.launch { authService.handleAuthCallback(uri) }
        }
    }

    override fun onResume() {
        super.onResume()
        authService.onActivityResumed()
    }

    private fun shareScore(seconds: Float, cleared: Int) {
        val rank = RankBadge.forSeconds(seconds)
        val playerTag = authService.authState.value.user?.name?.let { "$it " }.orEmpty()
        val shareText = "${playerTag}survived ${String.format("%.1fs", seconds)} on 1% battery in One Percent! " +
            "[${rank.tierCode}] ${rank.title} ($cleared hazards killed). Can you beat it?"

        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            action = Intent.ACTION_SEND
            putExtra(Intent.EXTRA_TEXT, shareText)
            type = "text/plain"
        }
        startActivity(Intent.createChooser(sendIntent, "Share your 1% survival score"))
    }

    private fun saveMetaLocal(
        prefs: SharedPreferences,
        uid: String?,
        volts: Int,
        unlocked: Set<CursedPhone>,
        selected: CursedPhone
    ) {
        prefs.edit()
            .putInt(voltsKey(uid), volts)
            .putStringSet(unlockedPhonesKey(uid), unlocked.map { it.id }.toSet())
            .putString(selectedPhoneKey(uid), selected.id)
            .apply()
    }

    private fun loadUnlockedPhones(prefs: SharedPreferences, uid: String?): Set<CursedPhone> {
        val ids = prefs.getStringSet(unlockedPhonesKey(uid), null)
        if (ids.isNullOrEmpty()) return setOf(CursedPhone.HAND_ME_DOWN)
        return ids.map { CursedPhone.fromId(it) }.toSet() + CursedPhone.HAND_ME_DOWN
    }

    override fun onDestroy() {
        engine.stop()
        feedback.release()
        super.onDestroy()
    }

    private fun scopeKey(userId: String?): String =
        if (userId.isNullOrBlank()) "guest" else userId

    private fun bestTimeKey(userId: String?): String = "best_time_${scopeKey(userId)}"
    private fun voltsKey(userId: String?): String = "volts_${scopeKey(userId)}"
    private fun unlockedPhonesKey(userId: String?): String = "phones_${scopeKey(userId)}"
    private fun selectedPhoneKey(userId: String?): String = "selected_phone_${scopeKey(userId)}"

    companion object {
        private const val PREFS_NAME = "one_percent_prefs"
    }
}
