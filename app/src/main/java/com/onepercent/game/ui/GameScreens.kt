package com.onepercent.game.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.onepercent.game.auth.AuthState
import com.onepercent.game.data.LeaderboardEntry
import com.onepercent.game.model.ChaosNotification
import com.onepercent.game.model.CursedPhone
import com.onepercent.game.model.GamePhase
import com.onepercent.game.model.GameState
import com.onepercent.game.model.PerkType
import com.onepercent.game.model.PhoneCrisis
import com.onepercent.game.model.PowerBoost
import com.onepercent.game.model.RankBadge
import com.onepercent.game.model.SpamCall
import com.onepercent.game.model.SystemUpdateTrap
import com.onepercent.game.model.ToggleType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.roundToInt

private val AvatarBitmapCache = ConcurrentHashMap<String, ImageBitmap>()

@Composable
private fun ProfileAvatar(
    photoUrl: String?,
    name: String,
    size: Dp,
    borderColor: Color = OnePercentColors.BorderSubtle
) {
    val bitmap by produceState<ImageBitmap?>(
        initialValue = photoUrl?.let { AvatarBitmapCache[it] },
        key1 = photoUrl
    ) {
        if (photoUrl.isNullOrBlank()) {
            value = null
            return@produceState
        }
        AvatarBitmapCache[photoUrl]?.let {
            value = it
            return@produceState
        }
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                URL(photoUrl).openStream().use { stream ->
                    BitmapFactory.decodeStream(stream)?.asImageBitmap()
                }
            }.getOrNull()
        }
        if (loaded != null) {
            AvatarBitmapCache[photoUrl] = loaded
            value = loaded
        }
    }

    val initial = name.trim().firstOrNull()?.uppercase() ?: "?"

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(OnePercentColors.SurfaceElevated)
            .border(1.5.dp, borderColor, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap!!,
                contentDescription = "$name profile picture",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Text(
                text = initial,
                color = OnePercentColors.TextPrimary,
                fontSize = (size.value * 0.44f).sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

private enum class HomeTab(val label: String) {
    PLAY("Play"),
    PHONES("Phones"),
    RANKS("Ranks"),
    PROFILE("Profile")
}

@Composable
fun OnePercentApp(
    state: GameState,
    authState: AuthState,
    leaderboard: List<LeaderboardEntry>,
    isLoadingLeaderboard: Boolean,
    onRefreshLeaderboard: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onStartGame: () -> Unit,
    onPauseGame: () -> Unit,
    onResumeGame: () -> Unit,
    onToggleSound: () -> Unit,
    onSelectOrBuyPhone: (CursedPhone) -> Unit,
    onSetHoldingBoost: (Boolean) -> Unit,
    onToggleTapped: (ToggleType) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onDismissNotification: (Long) -> Unit,
    onDeclineCall: () -> Unit,
    onAcceptCallMistake: () -> Unit,
    onDismissUpdateTrap: () -> Unit,
    onInstallUpdateMistake: () -> Unit,
    onGrabBoost: () -> Unit,
    onSelectPerk: (PerkType) -> Unit,
    onFakeAdCloseTapped: () -> Unit,
    onFakeAdBodyMistake: () -> Unit,
    onCloseFloodTab: (String) -> Unit,
    onCoolPhoneTap: () -> Unit,
    onCatchRunawayCharger: () -> Unit,
    onSpinRoulette: () -> Unit,
    onSkipRoulette: () -> Unit,
    onShareScore: (Float, Int) -> Unit,
    onReturnToTitle: () -> Unit
) {
    var selectedTab by remember { mutableStateOf(HomeTab.PLAY) }

    BackHandler(enabled = state.phase != GamePhase.TITLE || selectedTab != HomeTab.PLAY) {
        when (state.phase) {
            GamePhase.PLAYING -> onPauseGame()
            GamePhase.PAUSED -> onResumeGame()
            GamePhase.GAME_OVER -> {
                selectedTab = HomeTab.PLAY
                onReturnToTitle()
            }
            GamePhase.TITLE -> selectedTab = HomeTab.PLAY
            else -> Unit
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = OnePercentColors.Background
    ) {
        when (state.phase) {
            GamePhase.TITLE -> HomeHubScreen(
                selectedTab = selectedTab,
                onSelectTab = { tab ->
                    selectedTab = tab
                    if (tab == HomeTab.RANKS) onRefreshLeaderboard()
                },
                state = state,
                authState = authState,
                leaderboard = leaderboard,
                isLoadingLeaderboard = isLoadingLeaderboard,
                onRefreshLeaderboard = onRefreshLeaderboard,
                onGoogleSignIn = onGoogleSignIn,
                onGoogleSignOut = onGoogleSignOut,
                onSelectOrBuyPhone = onSelectOrBuyPhone,
                onStartGame = onStartGame,
                onToggleSound = onToggleSound
            )

            GamePhase.PLAYING, GamePhase.PAUSED, GamePhase.PERK_PICK -> Box(modifier = Modifier.fillMaxSize()) {
                PlayingScreen(
                    state = state,
                    onPauseGame = onPauseGame,
                    onSetHoldingBoost = onSetHoldingBoost,
                    onToggleTapped = onToggleTapped,
                    onBrightnessChanged = onBrightnessChanged,
                    onDismissNotification = onDismissNotification,
                    onDeclineCall = onDeclineCall,
                    onAcceptCallMistake = onAcceptCallMistake,
                    onDismissUpdateTrap = onDismissUpdateTrap,
                    onInstallUpdateMistake = onInstallUpdateMistake,
                    onGrabBoost = onGrabBoost,
                    onFakeAdCloseTapped = onFakeAdCloseTapped,
                    onFakeAdBodyMistake = onFakeAdBodyMistake,
                    onCloseFloodTab = onCloseFloodTab,
                    onCoolPhoneTap = onCoolPhoneTap,
                    onCatchRunawayCharger = onCatchRunawayCharger,
                    onSpinRoulette = onSpinRoulette,
                    onSkipRoulette = onSkipRoulette
                )

                if (state.phase == GamePhase.PERK_PICK) {
                    PerkPickerOverlay(
                        choices = state.perkChoices,
                        onSelectPerk = onSelectPerk
                    )
                }

                if (state.phase == GamePhase.PAUSED) {
                    PausedOverlay(
                        elapsedSec = state.elapsedSec,
                        soundEnabled = state.soundEnabled,
                        onToggleSound = onToggleSound,
                        onResume = onResumeGame,
                        onRestart = onStartGame,
                        onQuit = {
                            selectedTab = HomeTab.PLAY
                            onReturnToTitle()
                        }
                    )
                }
            }

            GamePhase.DYING -> DyingScreen()

            GamePhase.GAME_OVER -> GameOverScreen(
                state = state,
                onRetry = onStartGame,
                onViewRanks = {
                    selectedTab = HomeTab.RANKS
                    onRefreshLeaderboard()
                    onReturnToTitle()
                },
                onShare = { onShareScore(state.elapsedSec, state.hazardsCleared) },
                onHome = {
                    selectedTab = HomeTab.PLAY
                    onReturnToTitle()
                }
            )
        }
    }
}

@Composable
private fun HomeHubScreen(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit,
    state: GameState,
    authState: AuthState,
    leaderboard: List<LeaderboardEntry>,
    isLoadingLeaderboard: Boolean,
    onRefreshLeaderboard: () -> Unit,
    onGoogleSignIn: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onSelectOrBuyPhone: (CursedPhone) -> Unit,
    onStartGame: () -> Unit,
    onToggleSound: () -> Unit
) {
    Scaffold(
        containerColor = OnePercentColors.Background,
        bottomBar = {
            HomeBottomBar(
                selectedTab = selectedTab,
                onSelectTab = onSelectTab
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .padding(innerPadding)
        ) {
            when (selectedTab) {
                HomeTab.PLAY -> PlayTab(
                    bestTimeSec = state.bestTimeSec,
                    totalVolts = state.totalVolts,
                    selectedPhone = state.selectedPhone,
                    playerName = authState.user?.name,
                    playerPhotoUrl = authState.user?.photoUrl,
                    onStartGame = onStartGame,
                    onGoToPhones = { onSelectTab(HomeTab.PHONES) },
                    onGoToProfile = { onSelectTab(HomeTab.PROFILE) }
                )

                HomeTab.PHONES -> PhonesShopTab(
                    totalVolts = state.totalVolts,
                    unlockedPhones = state.unlockedPhones,
                    selectedPhone = state.selectedPhone,
                    onSelectOrBuyPhone = onSelectOrBuyPhone
                )

                HomeTab.RANKS -> RanksTab(
                    entries = leaderboard,
                    currentUserId = authState.user?.id,
                    isLoading = isLoadingLeaderboard,
                    onRefresh = onRefreshLeaderboard
                )

                HomeTab.PROFILE -> ProfileTab(
                    bestTimeSec = state.bestTimeSec,
                    soundEnabled = state.soundEnabled,
                    authState = authState,
                    onGoogleSignIn = onGoogleSignIn,
                    onGoogleSignOut = onGoogleSignOut,
                    onToggleSound = onToggleSound
                )
            }
        }
    }
}

@Composable
private fun HomeBottomBar(
    selectedTab: HomeTab,
    onSelectTab: (HomeTab) -> Unit
) {
    Surface(
        color = OnePercentColors.Surface,
        border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            HomeTab.entries.forEach { tab ->
                val isSelected = tab == selectedTab
                val bgColor = if (isSelected) OnePercentColors.SurfaceElevated else Color.Transparent
                val textColor = if (isSelected) OnePercentColors.TextPrimary else OnePercentColors.TextSecondary

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(bgColor)
                        .clickable { onSelectTab(tab) }
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    when (tab) {
                        HomeTab.PLAY -> VoltBoltIcon(
                            size = 20.dp,
                            color = if (isSelected) OnePercentColors.DangerRed else OnePercentColors.TextSecondary
                        )
                        HomeTab.PHONES -> CursedPhoneArt(
                            phone = CursedPhone.HAND_ME_DOWN,
                            size = 20.dp
                        )
                        HomeTab.RANKS -> TrophyIcon(
                            size = 20.dp,
                            color = if (isSelected) OnePercentColors.WarningAmber else OnePercentColors.TextSecondary
                        )
                        HomeTab.PROFILE -> ProfileGlyphIcon(
                            size = 20.dp,
                            color = if (isSelected) OnePercentColors.SafeGreen else OnePercentColors.TextSecondary
                        )
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = tab.label,
                        color = textColor,
                        fontSize = 11.sp,
                        fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayTab(
    bestTimeSec: Float,
    totalVolts: Int,
    selectedPhone: CursedPhone,
    playerName: String?,
    playerPhotoUrl: String?,
    onStartGame: () -> Unit,
    onGoToPhones: () -> Unit,
    onGoToProfile: () -> Unit
) {
    val pulse = rememberInfiniteTransition(label = "titlePulse")
    val glowAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(
            animation = tween(750, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "glowAlpha"
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onGoToPhones,
                color = OnePercentColors.Surface,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OnePercentColors.WarningAmber.copy(alpha = 0.5f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoltBoltIcon(size = 14.dp, color = OnePercentColors.WarningAmber)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$totalVolts V",
                        color = OnePercentColors.WarningAmber,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
            Surface(
                onClick = onGoToProfile,
                color = OnePercentColors.Surface,
                shape = RoundedCornerShape(50),
                border = BorderStroke(
                    1.dp,
                    if (playerName != null) OnePercentColors.SafeGreen.copy(alpha = 0.5f) else OnePercentColors.BorderSubtle
                )
            ) {
                Row(
                    modifier = Modifier.padding(
                        start = if (playerName != null) 6.dp else 12.dp,
                        end = 12.dp,
                        top = 5.dp,
                        bottom = 5.dp
                    ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (playerName != null) {
                        ProfileAvatar(
                            photoUrl = playerPhotoUrl,
                            name = playerName,
                            size = 24.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = playerName ?: "Guest • Sign in",
                        color = if (playerName != null) OnePercentColors.SafeGreen else OnePercentColors.TextSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(28.dp))
                    .background(OnePercentColors.DangerGlow.copy(alpha = glowAlpha * 0.45f))
                    .border(2.dp, OnePercentColors.DangerRed.copy(alpha = glowAlpha), RoundedCornerShape(28.dp)),
                contentAlignment = Alignment.Center
            ) {
                CursedPhoneArt(phone = selectedPhone, size = 60.dp)
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "1%",
                fontSize = 68.sp,
                fontWeight = FontWeight.Black,
                color = OnePercentColors.DangerRed,
                fontFamily = FontFamily.Monospace
            )

            Text(
                text = "ONE PERCENT",
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 4.sp,
                color = OnePercentColors.TextPrimary
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Active Cursed Phone Pill
            Surface(
                onClick = onGoToPhones,
                color = OnePercentColors.SurfaceElevated,
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "EQUIPPED: ${selectedPhone.title.uppercase()}",
                        color = OnePercentColors.TextPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = selectedPhone.summary,
                        color = OnePercentColors.TextSecondary,
                        fontSize = 11.sp,
                        textAlign = TextAlign.Center
                    )
                }
            }

            if (bestTimeSec > 0f) {
                Spacer(modifier = Modifier.height(14.dp))
                Surface(
                    color = OnePercentColors.SurfaceElevated,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                ) {
                    Text(
                        text = "BEST SURVIVAL: ${String.format("%.1fs", bestTimeSec)}",
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 7.dp),
                        color = OnePercentColors.SafeGreen,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Button(
            onClick = onStartGame,
            modifier = Modifier
                .fillMaxWidth()
                .height(62.dp),
            shape = RoundedCornerShape(18.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = OnePercentColors.DangerRed,
                contentColor = Color.White
            )
        ) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(28.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "PLAY NOW",
                fontSize = 18.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 1.5.sp
            )
        }
    }
}

@Composable
private fun PhonesShopTab(
    totalVolts: Int,
    unlockedPhones: Set<CursedPhone>,
    selectedPhone: CursedPhone,
    onSelectOrBuyPhone: (CursedPhone) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "CURSED PHONES",
                    color = OnePercentColors.TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Each phone changes the game rules",
                    color = OnePercentColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            Surface(
                color = OnePercentColors.SurfaceElevated,
                shape = RoundedCornerShape(50),
                border = BorderStroke(1.dp, OnePercentColors.WarningAmber)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    VoltBoltIcon(size = 15.dp, color = OnePercentColors.WarningAmber)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "$totalVolts V",
                        color = OnePercentColors.WarningAmber,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))

        CursedPhone.entries.forEach { phone ->
            val isUnlocked = phone in unlockedPhones
            val isSelected = phone == selectedPhone
            val canAfford = totalVolts >= phone.costVolts

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (isSelected) OnePercentColors.SurfaceElevated else OnePercentColors.Surface
                ),
                border = BorderStroke(
                    width = if (isSelected) 2.dp else 1.dp,
                    color = when {
                        isSelected -> OnePercentColors.SafeGreen
                        isUnlocked -> OnePercentColors.BorderSubtle
                        canAfford -> OnePercentColors.WarningAmber.copy(alpha = 0.7f)
                        else -> OnePercentColors.BorderSubtle
                    }
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CursedPhoneArt(phone = phone, size = 46.dp)
                    Spacer(modifier = Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = phone.title,
                            color = OnePercentColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = phone.summary,
                            color = OnePercentColors.TextSecondary,
                            fontSize = 12.sp,
                            lineHeight = 16.sp
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Button(
                        onClick = { onSelectOrBuyPhone(phone) },
                        enabled = isUnlocked || canAfford,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = when {
                                isSelected -> OnePercentColors.SafeGreen
                                isUnlocked -> OnePercentColors.SurfaceElevated
                                else -> OnePercentColors.WarningAmber
                            },
                            contentColor = if (isSelected || !isUnlocked) Color.Black else Color.White
                        )
                    ) {
                        Text(
                            text = when {
                                isSelected -> "EQUIPPED"
                                isUnlocked -> "USE"
                                else -> "${phone.costVolts} V"
                            },
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RanksTab(
    entries: List<LeaderboardEntry>,
    currentUserId: String?,
    isLoading: Boolean,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "GLOBAL RANKS",
                    color = OnePercentColors.WarningAmber,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 1.5.sp
                )
                Text(
                    text = "Top 10 longest 1% survivors",
                    color = OnePercentColors.TextSecondary,
                    fontSize = 12.sp
                )
            }
            OutlinedButton(
                onClick = onRefresh,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Refresh",
                    tint = OnePercentColors.TextPrimary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Refresh", color = OnePercentColors.TextPrimary, fontSize = 12.sp)
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        when {
            isLoading && entries.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Loading global leaderboard...",
                        color = OnePercentColors.TextSecondary,
                        fontSize = 14.sp
                    )
                }
            }
            entries.isEmpty() -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "No scores yet!\nSign in on the Profile tab and play a round to claim #1.",
                        color = OnePercentColors.TextSecondary,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        lineHeight = 20.sp
                    )
                }
            }
            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    entries.forEachIndexed { index, entry ->
                        val isMe = currentUserId != null && entry.userId == currentUserId
                        val rankColor = when (index) {
                            0 -> Color(0xFFFACC15)
                            1 -> Color(0xFFCBD5E1)
                            2 -> Color(0xFFF97316)
                            else -> OnePercentColors.TextSecondary
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isMe) OnePercentColors.SafeGreen.copy(alpha = 0.16f) else OnePercentColors.Surface,
                            border = BorderStroke(
                                1.dp,
                                if (isMe) OnePercentColors.SafeGreen else OnePercentColors.BorderSubtle
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "#${index + 1}",
                                    color = rankColor,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.width(34.dp)
                                )
                                ProfileAvatar(
                                    photoUrl = entry.photoUrl,
                                    name = entry.name,
                                    size = 34.dp
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isMe) "${entry.name} (You)" else entry.name,
                                        color = OnePercentColors.TextPrimary,
                                        fontSize = 15.sp,
                                        fontWeight = if (isMe) FontWeight.ExtraBold else FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${entry.bestHazardsCleared} hazards cleared",
                                        color = OnePercentColors.TextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                Text(
                                    text = String.format("%.1fs", entry.bestTimeSec),
                                    color = OnePercentColors.SafeGreen,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Black,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ProfileTab(
    bestTimeSec: Float,
    soundEnabled: Boolean,
    authState: AuthState,
    onGoogleSignIn: () -> Unit,
    onGoogleSignOut: () -> Unit,
    onToggleSound: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "PROFILE & SETTINGS",
            color = OnePercentColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.5.sp
        )

        // Google Account Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = OnePercentColors.Surface),
            border = BorderStroke(
                1.dp,
                if (authState.user != null) OnePercentColors.SafeGreen.copy(alpha = 0.5f) else OnePercentColors.BorderSubtle
            )
        ) {
            Column(modifier = Modifier.padding(18.dp)) {
                if (authState.user == null) {
                    Text(
                        text = "Playing as Guest",
                        color = OnePercentColors.TextPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Sign in with Google to save your best time to the cloud and appear on the Global Leaderboard.",
                        color = OnePercentColors.TextSecondary,
                        fontSize = 13.sp,
                        lineHeight = 18.sp
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onGoogleSignIn,
                        enabled = !authState.isSigningIn,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = Color.Black
                        )
                    ) {
                        Text(
                            text = "G",
                            color = Color(0xFF4285F4),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Black
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = if (authState.isSigningIn) "Signing in..." else "Sign in with Google",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ProfileAvatar(
                            photoUrl = authState.user.photoUrl,
                            name = authState.user.name,
                            size = 56.dp,
                            borderColor = OnePercentColors.SafeGreen
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "GOOGLE ACCOUNT CONNECTED",
                                color = OnePercentColors.SafeGreen,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.sp
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = authState.user.name,
                                color = OnePercentColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.ExtraBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (authState.user.email.isNotBlank()) {
                                Text(
                                    text = authState.user.email,
                                    color = OnePercentColors.TextSecondary,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    OutlinedButton(
                        onClick = onGoogleSignOut,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OnePercentColors.DangerRed.copy(alpha = 0.6f))
                    ) {
                        Text("Sign Out", color = OnePercentColors.DangerRed, fontWeight = FontWeight.Bold)
                    }
                }

                if (authState.errorMessage != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = authState.errorMessage,
                        color = OnePercentColors.DangerRed,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Settings Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = OnePercentColors.Surface),
            border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Sound Effects",
                        color = OnePercentColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (soundEnabled) "Audio alerts & tones enabled" else "Muted",
                        color = OnePercentColors.TextSecondary,
                        fontSize = 12.sp
                    )
                }
                Switch(
                    checked = soundEnabled,
                    onCheckedChange = { onToggleSound() },
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = Color.White,
                        checkedTrackColor = OnePercentColors.SafeGreen
                    )
                )
            }
        }

        // How to Play Card
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(containerColor = OnePercentColors.Surface),
            border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "HOW TO SURVIVE ON 1%",
                    color = OnePercentColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text("• Tap glowing Quick Settings toggles to turn them OFF.", color = OnePercentColors.TextPrimary, fontSize = 13.sp)
                Text("• Drag the Brightness slider down when it spikes.", color = OnePercentColors.TextPrimary, fontSize = 13.sp)
                Text("• Swipe notification cards left or right to dismiss.", color = OnePercentColors.TextPrimary, fontSize = 13.sp)
                Text("• Decline spam calls, close fake ads & cool overheats.", color = OnePercentColors.TextPrimary, fontSize = 13.sp)
                Text("• Pick a new Roguelike Perk every 20 seconds!", color = OnePercentColors.SafeGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        if (bestTimeSec > 0f) {
            Text(
                text = "Personal Best: ${String.format("%.1fs", bestTimeSec)}",
                color = OnePercentColors.TextSecondary,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            )
        }
    }
}

@Composable
private fun PlayingScreen(
    state: GameState,
    onPauseGame: () -> Unit,
    onSetHoldingBoost: (Boolean) -> Unit,
    onToggleTapped: (ToggleType) -> Unit,
    onBrightnessChanged: (Float) -> Unit,
    onDismissNotification: (Long) -> Unit,
    onDeclineCall: () -> Unit,
    onAcceptCallMistake: () -> Unit,
    onDismissUpdateTrap: () -> Unit,
    onInstallUpdateMistake: () -> Unit,
    onGrabBoost: () -> Unit,
    onFakeAdCloseTapped: () -> Unit,
    onFakeAdBodyMistake: () -> Unit,
    onCloseFloodTab: (String) -> Unit,
    onCoolPhoneTap: () -> Unit,
    onCatchRunawayCharger: () -> Unit,
    onSpinRoulette: () -> Unit,
    onSkipRoulette: () -> Unit
) {
    val isCritical = state.charge < 25f && !state.isFeverActive
    val pulse = rememberInfiniteTransition(label = "criticalPulse")
    val criticalAlpha by pulse.animateFloat(
        initialValue = 0.05f,
        targetValue = 0.35f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (isCritical) 320 else 900),
            repeatMode = RepeatMode.Reverse
        ),
        label = "criticalAlpha"
    )

    // Punchy screen shake on mistakes
    val shakeOffset = remember { Animatable(0f) }
    LaunchedEffect(state.shakeCounter) {
        if (state.shakeCounter > 0) {
            for (dx in listOf(-18f, 18f, -12f, 12f, -6f, 0f)) {
                shakeOffset.animateTo(dx, tween(32))
            }
        }
    }

    val flashlightOn = ToggleType.FLASHLIGHT in state.activeToggles
    val skin = remember(state.selectedPhone) { PhoneUiSkin.forPhone(state.selectedPhone) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(skin.background)
            .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
    ) {
        // Equipped Cursed Phone live hardware/OS overlay (cracks, RGB frame, scanlines, fold crease, gold rim, matrix grid)
        PhoneChassisOverlay(
            phone = state.selectedPhone,
            modifier = Modifier.fillMaxSize()
        )
        // Simulated screen brightness glare overlay (brighter = drains fast!)
        if (state.brightness > 0.22f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.White.copy(alpha = (state.brightness - 0.22f) * 0.28f))
            )
        }

        // Simulated flashlight top beam glow
        if (flashlightOn) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(220.dp)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                OnePercentColors.FlashlightActive.copy(alpha = 0.28f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }

        // Fever Overdrive golden neon border OR Critical red danger border
        if (state.isFeverActive) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(width = 6.dp, color = Color(0xFFFACC15))
            )
        } else if (isCritical) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .border(
                        width = 6.dp,
                        color = OnePercentColors.DangerRed.copy(alpha = criticalAlpha)
                    )
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            // 1. Fake Android Status Bar + Pause Button (synced to equipped phone OS)
            FakeStatusBar(
                elapsedSec = state.elapsedSec,
                skin = skin,
                onPauseGame = onPauseGame
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Live 1% Micro-Charge Meter & Drain Readout
            BatteryHudCard(state = state, skin = skin)

            Spacer(modifier = Modifier.height(6.dp))

            // 2b. Combo + Fever Overdrive Bar
            ComboFeverBar(state = state)

            Spacer(modifier = Modifier.height(6.dp))

            // 2c. Owned Perks & Next Perk Countdown Strip
            ActivePerksStrip(
                ownedPerks = state.ownedPerks,
                nextPerkInSec = (state.nextPerkAtSec - state.elapsedSec).coerceAtLeast(0f),
                perksAllowed = state.selectedPhone.allowPerks
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 3. Quick Status Feedback Banner
            AnimatedVisibility(
                visible = state.statusBanner != null,
                enter = fadeIn() + slideInVertically { -it / 2 },
                exit = fadeOut()
            ) {
                val bannerColor = if (state.statusBannerIsError) {
                    OnePercentColors.DangerRed
                } else {
                    OnePercentColors.SafeGreen
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(bannerColor.copy(alpha = 0.18f))
                        .border(1.dp, bannerColor.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = state.statusBanner.orEmpty(),
                        color = bannerColor,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // 4. Incoming Spam Call Banner (High Priority)
            AnimatedVisibility(
                visible = state.activeCall != null,
                enter = slideInVertically { -it } + fadeIn(),
                exit = slideOutVertically { -it } + fadeOut()
            ) {
                state.activeCall?.let { call ->
                    SpamCallBanner(
                        call = call,
                        onDecline = onDeclineCall,
                        onAcceptMistake = onAcceptCallMistake
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                }
            }

            // 5. Notification Stack (Swipe Left/Right to Dismiss)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (state.notifications.isEmpty() && state.activeCall == null) {
                    Column(
                        modifier = Modifier.align(Alignment.Center),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (state.activeHazardCount == 0) "ALL CLEAR... FOR NOW" else "KILL THE DRAIN!",
                            color = OnePercentColors.TextSecondary.copy(alpha = 0.45f),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp,
                            fontFamily = FontFamily.Monospace
                        )
                    }
                } else {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        state.notifications.forEach { notif ->
                            key(notif.id) {
                                SwipeableNotificationCard(
                                    notification = notif,
                                    onDismiss = { onDismissNotification(notif.id) }
                                )
                            }
                        }
                    }
                }

                // Floating Clutch Power Boost Pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = state.activeBoost != null,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                    enter = fadeIn() + slideInVertically { it },
                    exit = fadeOut()
                ) {
                    state.activeBoost?.let { boost ->
                        PowerBoostPill(boost = boost, onGrab = onGrabBoost)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 5b. Active Mission + Hold-to-Boost Greed Button
            MissionBoostCard(
                missionTitle = state.missionTitle,
                progress = state.missionProgress,
                missionsCompleted = state.missionsCompleted,
                isHolding = state.isHoldingBoost,
                isFever = state.isFeverActive,
                skin = skin,
                onSetHolding = onSetHoldingBoost
            )

            Spacer(modifier = Modifier.height(8.dp))

            // 6. Brightness Slider Hazard
            BrightnessControlCard(
                brightness = state.brightness,
                skin = skin,
                onBrightnessChanged = onBrightnessChanged
            )

            Spacer(modifier = Modifier.height(10.dp))

            // 7. Quick Settings Toggle Grid (2x2)
            QuickSettingsGrid(
                activeToggles = state.activeToggles,
                skin = skin,
                onToggleTapped = onToggleTapped
            )
        }

        // 8. Sneaky System Update Modal Overlay
        if (state.activeUpdateTrap != null) {
            SystemUpdateOverlay(
                trap = state.activeUpdateTrap,
                onDismiss = onDismissUpdateTrap,
                onInstallMistake = onInstallUpdateMistake
            )
        }

        // 9. Screen-Hijacking Random Phone Crisis Overlay
        if (state.activeCrisis != null) {
            PhoneCrisisOverlay(
                crisis = state.activeCrisis,
                onFakeAdCloseTapped = onFakeAdCloseTapped,
                onFakeAdBodyMistake = onFakeAdBodyMistake,
                onCloseFloodTab = onCloseFloodTab,
                onCoolPhoneTap = onCoolPhoneTap,
                onCatchRunawayCharger = onCatchRunawayCharger,
                onSpinRoulette = onSpinRoulette,
                onSkipRoulette = onSkipRoulette
            )
        }
    }
}

@Composable
private fun FakeStatusBar(
    elapsedSec: Float,
    skin: PhoneUiSkin,
    onPauseGame: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = skin.clockLabel,
                color = skin.textPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = skin.carrierLabel,
                color = skin.textSecondary,
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = String.format("%.1fs", elapsedSec),
                color = skin.textPrimary,
                fontSize = 14.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.width(8.dp))
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .background(skin.accent)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "1%",
                    color = Color.Black,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            Surface(
                onClick = onPauseGame,
                shape = RoundedCornerShape(skin.cornerRadius / 2),
                color = skin.surfaceElevated,
                border = BorderStroke(1.dp, skin.border)
            ) {
                Box(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PauseBarsIcon(color = skin.textPrimary, size = 12.dp)
                }
            }
        }
    }
}

@Composable
private fun BatteryHudCard(state: GameState, skin: PhoneUiSkin) {
    val progress = (state.charge / 100f).coerceIn(0f, 1f)
    val barColor by animateColorAsState(
        targetValue = when {
            state.charge > 50f -> skin.secondaryAccent
            else -> skin.accent
        },
        label = "barColor"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(skin.cornerRadius),
        colors = CardDefaults.cardColors(containerColor = skin.surface),
        border = BorderStroke(
            1.dp,
            if (state.charge < 25f) OnePercentColors.DangerRed else skin.border
        )
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column {
                    Text(
                        text = "REMAINING CHARGE",
                        color = skin.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    Text(
                        text = state.displayPercentText,
                        color = barColor,
                        fontSize = 28.sp,
                        fontWeight = FontWeight.Black,
                        fontFamily = FontFamily.Monospace
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "DRAIN RATE",
                        color = skin.textSecondary,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp
                    )
                    Text(
                        text = "-${(state.currentDrainPerSec * 12).roundToInt()} mW",
                        color = if (state.activeHazardCount >= 2) OnePercentColors.DangerRed else skin.textPrimary,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.ExtraBold,
                        fontFamily = FontFamily.Monospace
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50)),
                color = barColor,
                trackColor = skin.border.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
private fun SwipeableNotificationCard(
    notification: ChaosNotification,
    onDismiss: () -> Unit
) {
    var offsetX by remember { mutableFloatStateOf(0f) }
    val alpha = (1f - (abs(offsetX) / 360f)).coerceIn(0.2f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(offsetX.roundToInt(), 0) }
            .alpha(alpha)
            .pointerInput(notification.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (abs(offsetX) > 130f) {
                            onDismiss()
                        } else {
                            offsetX = 0f
                        }
                    },
                    onDragCancel = { offsetX = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        offsetX += dragAmount
                        if (abs(offsetX) > 220f) {
                            onDismiss()
                        }
                    }
                )
            },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = OnePercentColors.SurfaceElevated),
        border = BorderStroke(1.dp, Color(notification.accentColorHex).copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(notification.accentColorHex).copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Notifications,
                    contentDescription = null,
                    tint = Color(notification.accentColorHex),
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${notification.appName} • ${notification.title}",
                        color = OnePercentColors.TextPrimary,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = "SWIPE →",
                        color = OnePercentColors.TextSecondary,
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.body,
                    color = OnePercentColors.TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SpamCallBanner(
    call: SpamCall,
    onDecline: () -> Unit,
    onAcceptMistake: () -> Unit
) {
    val isTrapped = call.acceptedPenaltyLeft > 0f
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isTrapped) Color(0xFF3F1214) else Color(0xFF1A1F2C)
        ),
        border = BorderStroke(1.5.dp, OnePercentColors.DangerRed)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (isTrapped) "ON CALL (TRAPPED)" else "INCOMING CALL",
                    color = OnePercentColors.DangerRed,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
                Text(
                    text = call.callerName,
                    color = Color.White,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = call.subtitle,
                    color = OnePercentColors.TextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (!isTrapped) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(OnePercentColors.DangerRed)
                            .clickable(onClick = onDecline),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Decline",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(OnePercentColors.SafeGreen)
                            .clickable(onClick = onAcceptMistake),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Accept",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PowerBoostPill(
    boost: PowerBoost,
    onGrab: () -> Unit
) {
    Surface(
        onClick = onGrab,
        shape = RoundedCornerShape(50),
        color = OnePercentColors.SafeGreen,
        shadowElevation = 8.dp
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VoltBoltIcon(size = 16.dp, color = Color.Black)
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "${boost.label}  •  TAP!",
                color = Color.Black,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun BrightnessControlCard(
    brightness: Float,
    skin: PhoneUiSkin,
    onBrightnessChanged: (Float) -> Unit
) {
    val isDraining = brightness > 0.25f
    val borderColor by animateColorAsState(
        targetValue = if (isDraining) OnePercentColors.WarningAmber else skin.border,
        label = "brightBorder"
    )

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(skin.cornerRadius),
        colors = CardDefaults.cardColors(containerColor = skin.surface),
        border = BorderStroke(if (isDraining) 1.5.dp else 1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    BrightnessGlyphIcon(
                        isHigh = isDraining,
                        color = if (isDraining) OnePercentColors.WarningAmber else skin.textSecondary,
                        size = 18.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isDraining) "BRIGHTNESS SPIKE! DRAG DOWN" else "Screen Brightness",
                        color = if (isDraining) OnePercentColors.WarningAmber else skin.textSecondary,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Text(
                    text = "${(brightness * 100).roundToInt()}%",
                    color = if (isDraining) OnePercentColors.WarningAmber else skin.textSecondary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Slider(
                value = brightness,
                onValueChange = onBrightnessChanged,
                colors = SliderDefaults.colors(
                    thumbColor = if (isDraining) OnePercentColors.WarningAmber else skin.accent,
                    activeTrackColor = if (isDraining) OnePercentColors.WarningAmber else skin.secondaryAccent,
                    inactiveTrackColor = skin.border.copy(alpha = 0.45f)
                )
            )
        }
    }
}

@Composable
private fun QuickSettingsGrid(
    activeToggles: Set<ToggleType>,
    skin: PhoneUiSkin,
    onToggleTapped: (ToggleType) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickToggleTile(
                type = ToggleType.WIFI,
                isActive = ToggleType.WIFI in activeToggles,
                skin = skin,
                modifier = Modifier.weight(1f),
                onClick = { onToggleTapped(ToggleType.WIFI) }
            )
            QuickToggleTile(
                type = ToggleType.BLUETOOTH,
                isActive = ToggleType.BLUETOOTH in activeToggles,
                skin = skin,
                modifier = Modifier.weight(1f),
                onClick = { onToggleTapped(ToggleType.BLUETOOTH) }
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            QuickToggleTile(
                type = ToggleType.FLASHLIGHT,
                isActive = ToggleType.FLASHLIGHT in activeToggles,
                skin = skin,
                modifier = Modifier.weight(1f),
                onClick = { onToggleTapped(ToggleType.FLASHLIGHT) }
            )
            QuickToggleTile(
                type = ToggleType.HOTSPOT,
                isActive = ToggleType.HOTSPOT in activeToggles,
                skin = skin,
                modifier = Modifier.weight(1f),
                onClick = { onToggleTapped(ToggleType.HOTSPOT) }
            )
        }
    }
}

@Composable
private fun QuickToggleTile(
    type: ToggleType,
    isActive: Boolean,
    skin: PhoneUiSkin,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val activeColor = if (type == ToggleType.FLASHLIGHT) {
        OnePercentColors.FlashlightActive
    } else {
        skin.secondaryAccent
    }

    val bgColor by animateColorAsState(
        targetValue = if (isActive) activeColor else skin.surface,
        label = "toggleBg"
    )
    val contentColor = when {
        isActive && (type == ToggleType.FLASHLIGHT || skin.secondaryAccent == Color(0xFF00F5FF) || skin.secondaryAccent == Color(0xFFD4AF37)) -> Color.Black
        isActive -> Color.White
        else -> skin.textSecondary
    }

    Card(
        modifier = modifier
            .height(66.dp)
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(skin.cornerRadius),
        colors = CardDefaults.cardColors(containerColor = bgColor),
        border = BorderStroke(
            width = if (isActive) 2.dp else 1.dp,
            color = if (isActive) Color.White.copy(alpha = 0.6f) else skin.border
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ToggleBrandIcon(type = type, color = contentColor, size = 22.dp)
            Spacer(modifier = Modifier.width(10.dp))
            Column {
                Text(
                    text = type.label,
                    color = contentColor,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (isActive) "ON • TAP OFF!" else "Off",
                    color = contentColor.copy(alpha = 0.75f),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
private fun SystemUpdateOverlay(
    trap: SystemUpdateTrap,
    onDismiss: () -> Unit,
    onInstallMistake: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = OnePercentColors.SurfaceElevated),
            border = BorderStroke(1.5.dp, OnePercentColors.ToggleActive)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = OnePercentColors.ToggleActive.copy(alpha = 0.2f),
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OnePercentColors.ToggleActive)
                ) {
                    Text(
                        text = "OS UPDATE",
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                        color = OnePercentColors.ToggleActive,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 1.5.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = trap.versionTitle,
                    color = OnePercentColors.TextPrimary,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = trap.body,
                    color = OnePercentColors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
                Spacer(modifier = Modifier.height(18.dp))

                val installBtn: @Composable () -> Unit = {
                    Button(
                        onClick = onInstallMistake,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OnePercentColors.ToggleActive,
                            contentColor = Color.White
                        )
                    ) {
                        Text("Install Now", fontWeight = FontWeight.Bold)
                    }
                }

                val laterBtn: @Composable () -> Unit = {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                    ) {
                        Text("Later", color = OnePercentColors.TextSecondary)
                    }
                }

                if (trap.swapButtons) {
                    laterBtn()
                    Spacer(modifier = Modifier.height(8.dp))
                    installBtn()
                } else {
                    installBtn()
                    Spacer(modifier = Modifier.height(8.dp))
                    laterBtn()
                }
            }
        }
    }
}

@Composable
private fun DyingScreen() {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            BatteryBrandMark(size = 84.dp, isDead = true, accentColor = OnePercentColors.DangerRed)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "0%",
                color = OnePercentColors.DangerRed,
                fontSize = 26.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun GameOverScreen(
    state: GameState,
    onRetry: () -> Unit,
    onViewRanks: () -> Unit,
    onShare: () -> Unit,
    onHome: () -> Unit
) {
    val rank = remember(state.elapsedSec) { RankBadge.forSeconds(state.elapsedSec) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = "PHONE DIED",
            color = OnePercentColors.DangerRed,
            fontSize = 14.sp,
            fontWeight = FontWeight.ExtraBold,
            letterSpacing = 3.sp,
            fontFamily = FontFamily.Monospace
        )

        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = OnePercentColors.Surface),
            border = BorderStroke(
                1.5.dp,
                if (state.isNewBest) OnePercentColors.SafeGreen else OnePercentColors.BorderSubtle
            )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (state.isNewBest) {
                    Surface(
                        color = OnePercentColors.SafeGreen.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(50)
                    ) {
                        Text(
                            text = "NEW PERSONAL BEST!",
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                            color = OnePercentColors.SafeGreen,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.sp
                        )
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Surface(
                    color = OnePercentColors.DangerGlow,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, OnePercentColors.DangerRed)
                ) {
                    Text(
                        text = rank.tierCode,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp),
                        color = OnePercentColors.DangerRed,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Black,
                        letterSpacing = 2.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = rank.title,
                    color = OnePercentColors.TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = rank.subtitle,
                    color = OnePercentColors.TextSecondary,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )

                Spacer(modifier = Modifier.height(22.dp))

                Text(
                    text = String.format("%.1fs", state.elapsedSec),
                    color = OnePercentColors.TextPrimary,
                    fontSize = 54.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "SURVIVED ON 1% BATTERY",
                    color = OnePercentColors.TextSecondary,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.5.sp
                )

                Spacer(modifier = Modifier.height(20.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatColumn(label = "BEST", value = String.format("%.1fs", state.bestTimeSec))
                    StatColumn(label = "MISSIONS", value = "${state.missionsCompleted}")
                    StatColumn(label = "VOLTS", value = "+${state.lastRunVoltsEarned}V")
                }
            }
        }

        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Button(
                onClick = onRetry,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OnePercentColors.DangerRed,
                    contentColor = Color.White
                )
            ) {
                Icon(Icons.Rounded.Refresh, contentDescription = null)
                Spacer(modifier = Modifier.width(8.dp))
                Text("TRY AGAIN", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onShare,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                ) {
                    Icon(
                        Icons.Rounded.Share,
                        contentDescription = null,
                        tint = OnePercentColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Share", color = OnePercentColors.TextPrimary, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onHome,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                ) {
                    Text("Home", color = OnePercentColors.TextSecondary, fontWeight = FontWeight.Bold)
                }
            }

            TextButton(
                onClick = onViewRanks,
                modifier = Modifier.align(Alignment.CenterHorizontally)
            ) {
                Text(
                    text = "VIEW GLOBAL LEADERBOARD →",
                    color = OnePercentColors.WarningAmber,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
private fun StatColumn(label: String, value: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            color = OnePercentColors.TextPrimary,
            fontSize = 20.sp,
            fontWeight = FontWeight.ExtraBold,
            fontFamily = FontFamily.Monospace
        )
        Text(
            text = label,
            color = OnePercentColors.TextSecondary,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 1.sp
        )
    }
}

@Composable
private fun ComboFeverBar(state: GameState) {
    val isFever = state.isFeverActive
    val progress = if (isFever) {
        (state.feverTimeLeft / 5.0f).coerceIn(0f, 1f)
    } else {
        (state.feverGauge / 100f).coerceIn(0f, 1f)
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            color = if (state.comboMultiplier > 1) Color(0xFF451A03) else OnePercentColors.Surface,
            shape = RoundedCornerShape(8.dp),
            border = BorderStroke(
                1.dp,
                if (state.comboMultiplier > 1) OnePercentColors.WarningAmber else OnePercentColors.BorderSubtle
            )
        ) {
            Text(
                text = "COMBO x${state.comboMultiplier}",
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                color = if (state.comboMultiplier > 1) Color(0xFFFACC15) else OnePercentColors.TextSecondary,
                fontSize = 10.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = if (isFever) "FEVER OVERDRIVE • 0% DRAIN" else "FEVER GAUGE",
                    color = if (isFever) Color(0xFFFACC15) else OnePercentColors.TextSecondary,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = if (isFever) String.format("%.1fs", state.feverTimeLeft) else "${state.score} pts",
                    color = if (isFever) Color(0xFFFACC15) else OnePercentColors.TextPrimary,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(3.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (isFever) Color(0xFFFACC15) else Color(0xFFA855F7),
                trackColor = OnePercentColors.BorderSubtle
            )
        }
    }
}

@Composable
private fun MissionBoostCard(
    missionTitle: String,
    progress: Float,
    missionsCompleted: Int,
    isHolding: Boolean,
    isFever: Boolean,
    skin: PhoneUiSkin,
    onSetHolding: (Boolean) -> Unit
) {
    val activeBorder = when {
        isHolding && isFever -> Color(0xFFFACC15)
        isHolding -> skin.accent
        else -> skin.border
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(skin.cornerRadius),
        colors = CardDefaults.cardColors(containerColor = skin.surface),
        border = BorderStroke(if (isHolding) 1.5.dp else 1.dp, activeBorder)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "MISSION #${missionsCompleted + 1} • ${progress.roundToInt()}%",
                    color = skin.accent,
                    fontSize = 9.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = missionTitle,
                    color = skin.textPrimary,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                LinearProgressIndicator(
                    progress = { (progress / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(RoundedCornerShape(50)),
                    color = if (isFever) Color(0xFFFACC15) else skin.accent,
                    trackColor = skin.border.copy(alpha = 0.45f)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(skin.cornerRadius / 1.5f))
                    .background(
                        when {
                            isHolding && isFever -> Color(0xFFFACC15)
                            isHolding -> skin.accent
                            else -> skin.surfaceElevated
                        }
                    )
                    .border(
                        1.5.dp,
                        if (isHolding) Color.White else skin.accent,
                        RoundedCornerShape(skin.cornerRadius / 1.5f)
                    )
                    .pointerInput(Unit) {
                        detectTapGestures(
                            onPress = {
                                onSetHolding(true)
                                tryAwaitRelease()
                                onSetHolding(false)
                            }
                        )
                    }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (isHolding) "BOOSTING" else "HOLD\nBOOST",
                    color = if (isHolding) Color.Black else skin.accent,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center,
                    lineHeight = 13.sp
                )
            }
        }
    }
}

@Composable
private fun ActivePerksStrip(
    ownedPerks: List<PerkType>,
    nextPerkInSec: Float,
    perksAllowed: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!perksAllowed) {
                Text(
                    text = "BRICK MODE • NO PERKS",
                    color = OnePercentColors.WarningAmber,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            } else if (ownedPerks.isEmpty()) {
                Text(
                    text = "NO PERKS YET",
                    color = OnePercentColors.TextSecondary.copy(alpha = 0.55f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            } else {
                ownedPerks.forEach { perk ->
                    Surface(
                        color = OnePercentColors.SurfaceElevated,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, OnePercentColors.SafeGreen.copy(alpha = 0.5f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PerkBadgeIcon(perk = perk, size = 14.dp)
                            Spacer(modifier = Modifier.width(3.dp))
                            Text(
                                text = perk.code,
                                color = OnePercentColors.TextPrimary,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.ExtraBold,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        if (perksAllowed && ownedPerks.size < PerkType.entries.size) {
            Text(
                text = "NEXT PERK: ${nextPerkInSec.roundToInt()}s",
                color = OnePercentColors.SafeGreen,
                fontSize = 10.sp,
                fontWeight = FontWeight.ExtraBold,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

@Composable
private fun PerkPickerOverlay(
    choices: List<PerkType>,
    onSelectPerk: (PerkType) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(22.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "BATTERY HACK UNLOCKED",
                color = OnePercentColors.SafeGreen,
                fontSize = 13.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 2.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Pick 1 Perk (+0.10% Charge)",
                color = OnePercentColors.TextPrimary,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black
            )
            Spacer(modifier = Modifier.height(18.dp))

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                choices.forEach { perk ->
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectPerk(perk) },
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = OnePercentColors.SurfaceElevated),
                        border = BorderStroke(1.5.dp, OnePercentColors.SafeGreen.copy(alpha = 0.65f))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PerkBadgeIcon(perk = perk, size = 34.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = perk.title,
                                    color = OnePercentColors.TextPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = perk.description,
                                    color = OnePercentColors.TextSecondary,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PhoneCrisisOverlay(
    crisis: PhoneCrisis,
    onFakeAdCloseTapped: () -> Unit,
    onFakeAdBodyMistake: () -> Unit,
    onCloseFloodTab: (String) -> Unit,
    onCoolPhoneTap: () -> Unit,
    onCatchRunawayCharger: () -> Unit,
    onSpinRoulette: () -> Unit,
    onSkipRoulette: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.72f))
            .padding(20.dp),
        contentAlignment = Alignment.Center
    ) {
        when (crisis) {
            is PhoneCrisis.FakeAd -> FakeAdCrisisCard(
                crisis = crisis,
                onCloseTapped = onFakeAdCloseTapped,
                onBodyMistake = onFakeAdBodyMistake
            )

            is PhoneCrisis.TabFlood -> TabFloodCrisisCard(
                crisis = crisis,
                onCloseTab = onCloseFloodTab
            )

            is PhoneCrisis.Overheat -> OverheatCrisisCard(
                crisis = crisis,
                onCoolTap = onCoolPhoneTap
            )

            is PhoneCrisis.RunawayCharger -> RunawayChargerCrisisCard(
                crisis = crisis,
                onCatch = onCatchRunawayCharger
            )

            is PhoneCrisis.BatteryRoulette -> BatteryRouletteCrisisCard(
                crisis = crisis,
                onSpin = onSpinRoulette,
                onSkip = onSkipRoulette
            )
        }
    }
}

@Composable
private fun BatteryRouletteCrisisCard(
    crisis: PhoneCrisis.BatteryRoulette,
    onSpin: () -> Unit,
    onSkip: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1F1035)),
        border = BorderStroke(2.dp, Color(0xFFFACC15))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            RouletteWheelIcon(size = 48.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "BATTERY ROULETTE",
                color = Color(0xFFFACC15),
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                letterSpacing = 1.5.sp,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "55% chance to WIN +0.${crisis.winCharge.toInt()}% & +${crisis.bonusVolts}V\n45% chance to LOSE -0.${crisis.loseCharge.toInt()}%!",
                color = OnePercentColors.TextPrimary,
                fontSize = 13.sp,
                textAlign = TextAlign.Center,
                lineHeight = 19.sp
            )
            Spacer(modifier = Modifier.height(18.dp))
            Button(
                onClick = onSpin,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFFFACC15),
                    contentColor = Color.Black
                )
            ) {
                Text("RISK IT & SPIN", fontSize = 16.sp, fontWeight = FontWeight.Black, letterSpacing = 1.sp)
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
            ) {
                Text("Play it safe (Skip)", color = OnePercentColors.TextSecondary)
            }
        }
    }
}

@Composable
private fun FakeAdCrisisCard(
    crisis: PhoneCrisis.FakeAd,
    onCloseTapped: () -> Unit,
    onBodyMistake: () -> Unit
) {
    val closeAlignment = when (crisis.cornerIndex) {
        0 -> Alignment.TopEnd
        1 -> Alignment.TopStart
        2 -> Alignment.BottomEnd
        else -> Alignment.BottomStart
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(270.dp),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B1055)),
        border = BorderStroke(2.dp, Color(0xFFFACC15))
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onBodyMistake)
                .padding(14.dp)
        ) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Surface(
                    color = Color(0xFFFACC15),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = "SPONSORED POP-UP AD",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                        color = Color.Black,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = crisis.headline,
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Black,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = crisis.subline,
                    color = Color(0xFFE9D5FF),
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = if (crisis.dodgesLeft > 0) "Tap the tiny ✕ (it's slippery!)" else "Tap ✕ to destroy ad!",
                    color = Color(0xFFFDE047),
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            // Slippery Close Button
            Box(
                modifier = Modifier
                    .align(closeAlignment)
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.75f))
                    .border(1.5.dp, Color.White, CircleShape)
                    .clickable(onClick = onCloseTapped),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close Ad",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun TabFloodCrisisCard(
    crisis: PhoneCrisis.TabFlood,
    onCloseTab: (String) -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = OnePercentColors.SurfaceElevated),
        border = BorderStroke(2.dp, OnePercentColors.ToggleActive)
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "BROWSER TAB FLOOD",
                    color = OnePercentColors.ToggleActive,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = "${crisis.tabs.size} LEFT",
                    color = OnePercentColors.DangerRed,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.Monospace
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Tap every tab to kill RAM drain!",
                color = OnePercentColors.TextSecondary,
                fontSize = 12.sp
            )
            Spacer(modifier = Modifier.height(12.dp))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                crisis.tabs.forEach { tab ->
                    Surface(
                        onClick = { onCloseTab(tab) },
                        shape = RoundedCornerShape(12.dp),
                        color = OnePercentColors.Surface,
                        border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = tab,
                                color = OnePercentColors.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Close Tab",
                                tint = OnePercentColors.DangerRed,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun OverheatCrisisCard(
    crisis: PhoneCrisis.Overheat,
    onCoolTap: () -> Unit
) {
    val progress = (crisis.tapsDone.toFloat() / crisis.tapsNeeded.toFloat()).coerceIn(0f, 1f)
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF2B0D0E)),
        border = BorderStroke(2.dp, OnePercentColors.DangerRed)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            HeatCoreIcon(size = 48.dp)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "PHONE OVERHEATING: ${crisis.tempCelsius}°C",
                color = OnePercentColors.DangerRed,
                fontSize = 18.sp,
                fontWeight = FontWeight.Black,
                fontFamily = FontFamily.Monospace
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "Mash the fan to stop thermal drain!",
                color = OnePercentColors.TextSecondary,
                fontSize = 13.sp
            )
            Spacer(modifier = Modifier.height(14.dp))
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(10.dp)
                    .clip(RoundedCornerShape(50)),
                color = Color(0xFF38BDF8),
                trackColor = OnePercentColors.BorderSubtle
            )
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onCoolTap,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(58.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = Color(0xFF0284C7),
                    contentColor = Color.White
                )
            ) {
                Text(
                    text = "COOL DOWN (${crisis.tapsNeeded - crisis.tapsDone} left)",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 1.sp
                )
            }
        }
    }
}

@Composable
private fun RunawayChargerCrisisCard(
    crisis: PhoneCrisis.RunawayCharger,
    onCatch: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(290.dp),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF092214)),
        border = BorderStroke(2.dp, OnePercentColors.SafeGreen)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "CATCH THE CHARGER!",
                    color = OnePercentColors.SafeGreen,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold,
                    fontFamily = FontFamily.Monospace
                )
                Text(
                    text = String.format("%.1fs", crisis.remainingSec),
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.Black.copy(alpha = 0.4f))
            ) {
                val pillWidth = 104.dp
                val pillHeight = 46.dp
                val maxX = (maxWidth - pillWidth).coerceAtLeast(0.dp)
                val maxY = (maxHeight - pillHeight).coerceAtLeast(0.dp)

                Surface(
                    onClick = onCatch,
                    modifier = Modifier
                        .offset(x = maxX * crisis.posX, y = maxY * crisis.posY)
                        .size(width = pillWidth, height = pillHeight),
                    shape = RoundedCornerShape(50),
                    color = OnePercentColors.SafeGreen,
                    shadowElevation = 8.dp
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        VoltBoltIcon(size = 15.dp, color = Color.Black)
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "+0.${crisis.chargeReward.toInt()}%",
                            color = Color.Black,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Black
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PausedOverlay(
    elapsedSec: Float,
    soundEnabled: Boolean,
    onToggleSound: () -> Unit,
    onResume: () -> Unit,
    onRestart: () -> Unit,
    onQuit: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .padding(28.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(24.dp),
            colors = CardDefaults.cardColors(containerColor = OnePercentColors.Surface),
            border = BorderStroke(1.5.dp, OnePercentColors.BorderSubtle)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "PAUSED",
                    color = OnePercentColors.TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Black,
                    letterSpacing = 3.sp
                )
                Text(
                    text = "Survived so far: ${String.format("%.1fs", elapsedSec)}",
                    color = OnePercentColors.TextSecondary,
                    fontSize = 13.sp,
                    fontFamily = FontFamily.Monospace
                )

                Spacer(modifier = Modifier.height(6.dp))

                Button(
                    onClick = onResume,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OnePercentColors.SafeGreen,
                        contentColor = Color.Black
                    )
                ) {
                    Text("▶ RESUME", fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                }

                OutlinedButton(
                    onClick = onRestart,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                ) {
                    Text("↻ Restart Run", color = OnePercentColors.TextPrimary, fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onToggleSound,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, OnePercentColors.BorderSubtle)
                ) {
                    Text(
                        text = if (soundEnabled) "Sound: ON" else "Sound: OFF",
                        color = OnePercentColors.TextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(onClick = onQuit) {
                    Text(
                        text = "Quit to Home",
                        color = OnePercentColors.DangerRed,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
