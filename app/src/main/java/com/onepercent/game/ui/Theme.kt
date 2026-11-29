package com.onepercent.game.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.onepercent.game.model.CursedPhone

data class PhoneUiSkin(
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val border: Color,
    val accent: Color,
    val secondaryAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val cornerRadius: Dp,
    val carrierLabel: String,
    val clockLabel: String
) {
    companion object {
        fun forPhone(phone: CursedPhone): PhoneUiSkin = when (phone) {
            CursedPhone.HAND_ME_DOWN -> PhoneUiSkin(
                background = Color(0xFF09090B),
                surface = Color(0xFF141418),
                surfaceElevated = Color(0xFF1E1E24),
                border = Color(0xFF27272F),
                accent = Color(0xFFFF3B30),
                secondaryAccent = Color(0xFF3B82F6),
                textPrimary = Color(0xFFFAFAFA),
                textSecondary = Color(0xFFA1A1AA),
                cornerRadius = 16.dp,
                carrierLabel = "NO SIGNAL",
                clockLabel = "3:47 AM"
            )
            CursedPhone.RGB_GAMING -> PhoneUiSkin(
                background = Color(0xFF0B0618),
                surface = Color(0xFF160E2C),
                surfaceElevated = Color(0xFF211442),
                border = Color(0xFF00F5FF),
                accent = Color(0xFFFF2E93),
                secondaryAccent = Color(0xFF00F5FF),
                textPrimary = Color(0xFFF8FAFC),
                textSecondary = Color(0xFFA5B4FC),
                cornerRadius = 8.dp,
                carrierLabel = "144Hz TURBO",
                clockLabel = "03:47:01"
            )
            CursedPhone.MOMS_PHONE -> PhoneUiSkin(
                background = Color(0xFF26181A),
                surface = Color(0xFF362124),
                surfaceElevated = Color(0xFF472B2F),
                border = Color(0xFFF59E0B),
                accent = Color(0xFFFB7185),
                secondaryAccent = Color(0xFFFBBF24),
                textPrimary = Color(0xFFFFFBEB),
                textSecondary = Color(0xFFFDE68A),
                cornerRadius = 24.dp,
                carrierLabel = "MOM-5G • 412 TABS",
                clockLabel = "3:47 AM"
            )
            CursedPhone.BRICK_2005 -> PhoneUiSkin(
                background = Color(0xFF111A0E),
                surface = Color(0xFF1B2B15),
                surfaceElevated = Color(0xFF24381C),
                border = Color(0xFF84CC16),
                accent = Color(0xFFA3E635),
                secondaryAccent = Color(0xFF65A30D),
                textPrimary = Color(0xFFDCFCE7),
                textSecondary = Color(0xFF86EFAC),
                cornerRadius = 4.dp,
                carrierLabel = "GSM 2005",
                clockLabel = "03:47"
            )
            CursedPhone.FOLD_FLOP_Z -> PhoneUiSkin(
                background = Color(0xFF0C1118),
                surface = Color(0xFF151E2A),
                surfaceElevated = Color(0xFF1F2B3C),
                border = Color(0xFF64748B),
                accent = Color(0xFF38BDF8),
                secondaryAccent = Color(0xFF818CF8),
                textPrimary = Color(0xFFF1F5F9),
                textSecondary = Color(0xFF94A3B8),
                cornerRadius = 14.dp,
                carrierLabel = "FOLD-5G",
                clockLabel = "3:47 AM"
            )
            CursedPhone.GOLD_FLEX_PRO -> PhoneUiSkin(
                background = Color(0xFF0D0B07),
                surface = Color(0xFF1A160E),
                surfaceElevated = Color(0xFF262013),
                border = Color(0xFFD4AF37),
                accent = Color(0xFFFACC15),
                secondaryAccent = Color(0xFFD4AF37),
                textPrimary = Color(0xFFFFFBEB),
                textSecondary = Color(0xFFD6B96E),
                cornerRadius = 18.dp,
                carrierLabel = "VIP 6G",
                clockLabel = "3:47 AM"
            )
            CursedPhone.CYBERDECK_ROOT -> PhoneUiSkin(
                background = Color(0xFF020805),
                surface = Color(0xFF07160D),
                surfaceElevated = Color(0xFF0D2617),
                border = Color(0xFF00FF66),
                accent = Color(0xFF00FF66),
                secondaryAccent = Color(0xFF10B981),
                textPrimary = Color(0xFFD1FAE5),
                textSecondary = Color(0xFF34D399),
                cornerRadius = 2.dp,
                carrierLabel = "ROOT@1%",
                clockLabel = "03:47:FF"
            )
        }
    }
}

object OnePercentColors {
    val Background = Color(0xFF09090B)
    val Surface = Color(0xFF141418)
    val SurfaceElevated = Color(0xFF1E1E24)
    val BorderSubtle = Color(0xFF27272F)
    val DangerRed = Color(0xFFFF3B30)
    val DangerGlow = Color(0x44FF3B30)
    val WarningAmber = Color(0xFFF59E0B)
    val SafeGreen = Color(0xFF22C55E)
    val ToggleActive = Color(0xFF3B82F6)
    val FlashlightActive = Color(0xFFFACC15)
    val TextPrimary = Color(0xFFFAFAFA)
    val TextSecondary = Color(0xFFA1A1AA)
}

private val DarkPalette = darkColorScheme(
    primary = OnePercentColors.DangerRed,
    secondary = OnePercentColors.SafeGreen,
    background = OnePercentColors.Background,
    surface = OnePercentColors.Surface,
    onPrimary = Color.White,
    onBackground = OnePercentColors.TextPrimary,
    onSurface = OnePercentColors.TextPrimary
)

@Composable
fun OnePercentTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = DarkPalette,
        content = content
    )
}
