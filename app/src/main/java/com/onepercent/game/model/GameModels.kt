package com.onepercent.game.model

enum class GamePhase {
    TITLE,
    PLAYING,
    PAUSED,
    PERK_PICK,
    DYING,
    GAME_OVER
}

enum class ToggleType(
    val label: String,
    val drainPerSec: Float
) {
    WIFI("Wi-Fi", 2.4f),
    BLUETOOTH("Bluetooth", 2.2f),
    FLASHLIGHT("Flashlight", 4.5f),
    HOTSPOT("5G Hotspot", 3.8f)
}

enum class PerkType(
    val title: String,
    val emoji: String,
    val description: String
) {
    OLED_BLACKOUT("OLED Blackout", "🖤", "-22% passive battery drain"),
    AD_BLOCKER("Ad-Blocker Pro", "🛡️", "Fake ads close on the 1st tap (no dodging X)"),
    SPAM_SHIELD("Spam Shield", "📵", "Spam calls auto-block & restore +4%"),
    LIQUID_COOLING("Liquid Cooling", "❄️", "Overheat crises cool down 2x faster"),
    COMBO_SIPHON("Combo Siphon", "⚡", "Every 4 hazards cleared restores +8%"),
    TURBO_THUMB("Turbo Thumb", "👆", "Every cleared hazard gives +2% bonus charge"),
    DIM_LOCK("Dim Lock", "🌙", "Brightness spikes stay weak (max 40%)"),
    CHARGER_MAGNET("Charger Magnet", "🔌", "Boosts & runaway chargers give +50% more charge")
}

sealed interface PhoneCrisis {
    val id: Long
    val drainPerSec: Float

    data class FakeAd(
        override val id: Long,
        val headline: String,
        val subline: String,
        val dodgesLeft: Int,
        /** 0 = TopEnd, 1 = TopStart, 2 = BottomEnd, 3 = BottomStart */
        val cornerIndex: Int,
        override val drainPerSec: Float = 5.5f
    ) : PhoneCrisis

    data class TabFlood(
        override val id: Long,
        val tabs: List<String>,
        override val drainPerSec: Float = 5.2f
    ) : PhoneCrisis

    data class Overheat(
        override val id: Long,
        val tempCelsius: Int,
        val tapsNeeded: Int,
        val tapsDone: Int = 0,
        override val drainPerSec: Float = 6.8f
    ) : PhoneCrisis

    data class RunawayCharger(
        override val id: Long,
        val posX: Float, // 0f..1f
        val posY: Float, // 0f..1f
        val velX: Float,
        val velY: Float,
        val remainingSec: Float,
        val chargeReward: Float = 18f,
        override val drainPerSec: Float = 0f
    ) : PhoneCrisis
}

data class ChaosNotification(
    val id: Long,
    val appName: String,
    val title: String,
    val body: String,
    val accentColorHex: Long,
    val drainPerSec: Float = 2.6f
)

data class SpamCall(
    val id: Long,
    val callerName: String,
    val subtitle: String,
    val drainPerSec: Float = 6.2f,
    val acceptedPenaltyLeft: Float = 0f
)

data class SystemUpdateTrap(
    val id: Long,
    val versionTitle: String,
    val body: String,
    val swapButtons: Boolean,
    val drainPerSec: Float = 4.2f
)

data class PowerBoost(
    val id: Long,
    val label: String,
    val chargeBonus: Float,
    val remainingSec: Float
)

enum class FeedbackEvent {
    TAP_FIX,
    SWIPE_DISMISS,
    BOOST_GRAB,
    HAZARD_SPAWN,
    CALL_RING,
    MISTAKE_PENALTY,
    PHONE_DIED
}

data class RankBadge(
    val title: String,
    val subtitle: String,
    val emoji: String
) {
    companion object {
        fun forSeconds(seconds: Float): RankBadge = when {
            seconds < 12f -> RankBadge(
                title = "Dead on Arrival",
                subtitle = "Didn't even reach the charger.",
                emoji = "💀"
            )
            seconds < 25f -> RankBadge(
                title = "Low-Battery Rookie",
                subtitle = "Your screen dimmed too late.",
                emoji = "🪫"
            )
            seconds < 45f -> RankBadge(
                title = "Doomscroll Survivor",
                subtitle = "Squeezed every drop out of 1%.",
                emoji = "⚡"
            )
            seconds < 75f -> RankBadge(
                title = "Power-Saver Ninja",
                subtitle = "Phone engineers fear your thumb speed.",
                emoji = "🥷"
            )
            else -> RankBadge(
                title = "1% Immortal",
                subtitle = "Physics no longer applies to this battery.",
                emoji = "👑"
            )
        }
    }
}

data class GameState(
    val phase: GamePhase = GamePhase.TITLE,
    /** Internal charge from 100f down to 0f (displayed as 1.00% -> 0.00%). */
    val charge: Float = 100f,
    val elapsedSec: Float = 0f,
    val bestTimeSec: Float = 0f,
    val isNewBest: Boolean = false,
    val brightness: Float = 0.08f,
    val activeToggles: Set<ToggleType> = emptySet(),
    val notifications: List<ChaosNotification> = emptyList(),
    val activeCall: SpamCall? = null,
    val activeUpdateTrap: SystemUpdateTrap? = null,
    val activeCrisis: PhoneCrisis? = null,
    val activeBoost: PowerBoost? = null,
    val ownedPerks: List<PerkType> = emptyList(),
    val perkChoices: List<PerkType> = emptyList(),
    val nextPerkAtSec: Float = 20f,
    val hazardsCleared: Int = 0,
    val streak: Int = 0,
    val currentDrainPerSec: Float = 0f,
    val statusBanner: String? = null,
    val statusBannerIsError: Boolean = false,
    val soundEnabled: Boolean = true
) {
    val activeHazardCount: Int
        get() = activeToggles.size +
            notifications.size +
            (if (brightness > 0.25f) 1 else 0) +
            (if (activeCall != null) 1 else 0) +
            (if (activeUpdateTrap != null) 1 else 0) +
            (if (activeCrisis != null && activeCrisis !is PhoneCrisis.RunawayCharger) 1 else 0)

    val displayPercentText: String
        get() = String.format("%.2f%%", (charge / 100f).coerceIn(0f, 1f))
}

object ChaosContent {
    data class NotifTemplate(
        val appName: String,
        val title: String,
        val body: String,
        val accentColorHex: Long
    )

    val notifications = listOf(
        NotifTemplate("Messages", "Mom", "Call me RIGHT NOW.", 0xFF34D399),
        NotifTemplate("Group Chat", "47 Unread Messages", "Bro did you see what just happened?!", 0xFF60A5FA),
        NotifTemplate("BobaDash", "Driver is outside", "Please come down, I'm double-parked", 0xFFF59E0B),
        NotifTemplate("TokTik", "Profile View", "Your crush viewed your profile 2s ago", 0xFFF43F5E),
        NotifTemplate("OwlLingo", "Streak in Danger!", "Spanish or vanish. 3 minutes left.", 0xFF22C55E),
        NotifTemplate("Calendar", "Assignment Due", "Final Project due in 4 minutes", 0xFFA78BFA),
        NotifTemplate("Bank App", "Low Balance Alert", "You spent \$8.50 on iced matcha again", 0xFF38BDF8),
        NotifTemplate("Maps", "GPS Rerouting", "Turn left into the ocean (14% battery/min)", 0xFFFB923C),
        NotifTemplate("CloudSync", "Backing up 4,812 memes", "Using 5G data at maximum power...", 0xFF818CF8),
        NotifTemplate("Alarm", "Snooze #9", "You are officially late.", 0xFFEF4444)
    )

    val spamCallers = listOf(
        "SCAM LIKELY" to "Spam Risk • +1 (800) 555-0199",
        "Unknown Caller" to "No Caller ID • Probably awkward",
        "Ex (Do Not Answer)" to "Mobile • 3:47 AM",
        "Car Warranty Dept" to "Final Notice • Urgent",
        "Boss (Weekend)" to "Quick 5-min sync? • Mobile",
        "Crypto Bro" to "Incoming Video Call • HD"
    )

    val updateTraps = listOf(
        "System Update 99.4" to "Requires 85% battery. Install right now anyway?",
        "Mandatory Reboot" to "Restarting in 3 seconds to move one icon 2 pixels.",
        "AI Assistant Upgrade" to "Enable 24/7 background listening at max CPU?",
        "Terms of Service" to "Scroll 400 pages or tap Later to keep living."
    )

    val fakeAds = listOf(
        "99% CAN'T BEAT LVL 1!" to "Download Royal Brainrot Merge NOW (4.9GB)",
        "YOU WON A FREE PHONE!" to "Tap anywhere to download 17 mystery apps",
        "HOT CHARGERS NEAR YOU" to "0.2 miles away • Click fast before it expires!",
        "DOWNLOAD MORE RAM" to "Instant 64GB upgrade — totally legit 100%"
    )

    val chromeTabs = listOf(
        "why is my cat staring at the wall",
        "can you charge a phone with a potato",
        "am i shadowbanned test 2026",
        "3am microwave mug cake recipe",
        "meme coin portfolio -98.4% live",
        "how many hours of sleep is lethal",
        "is 58 degrees celsius bad for hands",
        "closest boba shop open right now"
    )

    val boostLabels = listOf(
        "Close 48 Background Tabs" to 11f,
        "Borrowed Power Bank" to 14f,
        "Airplane Mode Glitch" to 10f,
        "Dark Mode Overdrive" to 9f
    )
}
