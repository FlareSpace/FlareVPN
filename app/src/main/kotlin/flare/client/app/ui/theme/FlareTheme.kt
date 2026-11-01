package flare.client.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontSynthesis
import androidx.compose.ui.text.font.createFontFamilyResolver
import android.content.Context
import android.os.Build
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import flare.client.app.data.SettingsManager
import flare.client.app.ui.manager.ThemeManager
import flare.client.app.ui.notification.AppNotificationManager
import flare.client.app.ui.notification.NotificationType
import flare.client.app.ui.i18n.I18n

@Immutable
data class FlareEffectsConfig(
    val isBlurEnabled: Boolean,
    val isLiquidGlassEnabled: Boolean
)

val LocalFlareEffects = staticCompositionLocalOf {
    FlareEffectsConfig(isBlurEnabled = true, isLiquidGlassEnabled = true)
}

@Immutable
data class FlareColors(
    val bgDark: Color,
    val bgSurface: Color,
    val bgItem: Color,
    val bgNavBar: Color,
    val bgNotificationBar: Color,
    val accent: Color,
    val accentEnd: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val white: Color,
    val glassStroke: Color,
    val dividerColor: Color,
    val menuTextColor: Color,
    val navIconTint: Color,
    val connectedGreen: Color,
    val disconnectedRed: Color,
    val dialogGlassFill: Color,
    val dialogGlassStroke: Color,
    val bgProfileSelected: Color,
    val textProfileSelectedPrimary: Color,
    val textProfileSelectedSecondary: Color,
    val dividerProfileSelected: Color,
    
    
    val btnConnectRimStart: Color,
    val btnConnectRimEnd: Color,
    val btnConnectBodyStart: Color,
    val btnConnectBodyCenter: Color,
    val btnConnectBodyEnd: Color,
    val btnConnectIconTint: Color,
    val gradientBase: Color,
    val gradientBlueStart: Color,
    val gradientBlueEnd: Color,
    val gradientPurpleStart: Color,
    val gradientPurpleEnd: Color,
    val gradientMagentaStart: Color,
    val gradientMagentaEnd: Color,
    val gradientCyanStart: Color,
    val gradientCyanEnd: Color,
    val gradientWhiteStart: Color,
    val gradientWhiteEnd: Color,
    val glassInputBg: Color,
    val infoBg: Color,
    val infoStroke: Color,
    val trafficTextColor: Color,

    val headerGradientStart: Color,
    val headerGradientEnd: Color,

    val isDark: Boolean
)

val LocalFlareColors = staticCompositionLocalOf {
    FlareColors(
        bgDark = Color(0xFFEFF1F4),
        bgSurface = Color(0xFFEFF1F4),
        bgItem = Color(0xFFFFFFFF),
        bgNavBar = Color(0xDDEFF1F4),
        bgNotificationBar = Color(0xFFEFF1F4),
        accent = Color(0xFF5B8CFF),
        accentEnd = Color(0xFF5B8CFF),
        textPrimary = Color(0xFF1A1C1E),
        textSecondary = Color(0xFF707991),
        white = Color(0xFFFFFFFF),
        glassStroke = Color(0x1A000000),
        dividerColor = Color(0x18000000),
        menuTextColor = Color(0xFF1A1C1E),
        navIconTint = Color(0xFF4A5568),
        connectedGreen = Color(0xFF30D158),
        disconnectedRed = Color(0xFFFF453A),
        dialogGlassFill = Color(0x4DFFFFFF),
        dialogGlassStroke = Color(0x33000000),
        bgProfileSelected = Color(0xFFD8DEE9),
        textProfileSelectedPrimary = Color(0xFF1A1C1E),
        textProfileSelectedSecondary = Color(0xFF707991),
        dividerProfileSelected = Color(0x18000000),
        
        btnConnectRimStart = Color(0xFFD1D5DB),
        btnConnectRimEnd = Color(0xFFF3F4F6),
        btnConnectBodyStart = Color(0xFFF9FAFB),
        btnConnectBodyCenter = Color(0xFFE5E7EB),
        btnConnectBodyEnd = Color(0xFFD1D5DB),
        btnConnectIconTint = Color(0xFF707991),
        gradientBase = Color(0xFFEFF1F4),
        gradientBlueStart = Color(0x355B8CFF),
        gradientBlueEnd = Color(0x005B8CFF),
        gradientPurpleStart = Color(0x35A066FF),
        gradientPurpleEnd = Color(0x00A066FF),
        gradientMagentaStart = Color(0x25FF4081),
        gradientMagentaEnd = Color(0x00FF4081),
        gradientCyanStart = Color(0x2500E5FF),
        gradientCyanEnd = Color(0x0000E5FF),
        gradientWhiteStart = Color(0x80FFFFFF),
        gradientWhiteEnd = Color(0x00FFFFFF),
        glassInputBg = Color(0x1A000000),
        infoBg = Color(0x1A000000),
        infoStroke = Color(0x26000000),
        trafficTextColor = Color(0xFFFFFFFF),

        headerGradientStart = Color(0xFFEFF1F4),
        headerGradientEnd = Color(0xFFEFF1F4),

        isDark = false
    )
}

@Composable
private fun animatedColor(targetValue: Color): Color {
    return androidx.compose.animation.animateColorAsState(
        targetValue = targetValue,
        animationSpec = androidx.compose.animation.core.tween(durationMillis = 500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
        label = "ThemeColorTransition"
    ).value
}

private fun blendColors(base: Color, tint: Color, amount: Float): Color {
    val r = base.red + (tint.red - base.red) * amount
    val g = base.green + (tint.green - base.green) * amount
    val b = base.blue + (tint.blue - base.blue) * amount
    return Color(
        red = r.coerceIn(0f, 1f),
        green = g.coerceIn(0f, 1f),
        blue = b.coerceIn(0f, 1f),
        alpha = base.alpha
    )
}

private fun computeFlareColors(
    context: Context,
    isDark: Boolean,
    accentColor: Color,
    accentEndColor: Color,
    backgroundStyle: Int,
    isMaterialYou: Boolean
): FlareColors {
    if (isDark) {
        if (isMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = dynamicDarkColorScheme(context)
            val effAccent = scheme.primary
            val effAccentEnd = scheme.secondary
            return when (backgroundStyle) {
                SettingsManager.BG_STYLE_AMOLED -> {
                    FlareColors(
                        bgDark = Color(0xFF000000),
                        bgSurface = Color(0xFF000000),
                        bgItem = Color(0xFF101013),
                        bgNavBar = Color(0xD0000000),
                        bgNotificationBar = Color(0xFF101013),
                        accent = effAccent,
                        accentEnd = effAccentEnd,
                        textPrimary = scheme.onSurface,
                        textSecondary = scheme.onSurfaceVariant,
                        white = Color(0xFFFFFFFF),
                        glassStroke = Color(0x1AFFFFFF),
                        dividerColor = Color(0x0EFFFFFF),
                        menuTextColor = Color(0xFFFFFFFF),
                        navIconTint = Color(0xFFFFFFFF),
                        connectedGreen = Color(0xFF30D158),
                        disconnectedRed = Color(0xFFFF453A),
                        dialogGlassFill = Color(0xFF101013).copy(alpha = 0.70f),
                        dialogGlassStroke = Color(0x22FFFFFF),
                        bgProfileSelected = Color(0xFF1E1E24),
                        textProfileSelectedPrimary = Color(0xFFFFFFFF),
                        textProfileSelectedSecondary = Color(0xFFB0BDD1),
                        dividerProfileSelected = Color(0x20FFFFFF),
                        btnConnectRimStart = Color(0xFF0A0C1C),
                        btnConnectRimEnd = Color(0xFF3F4678),
                        btnConnectBodyStart = Color(0xFF333866),
                        btnConnectBodyCenter = Color(0xFF1B1E38),
                        btnConnectBodyEnd = Color(0xFF0B0D19),
                        btnConnectIconTint = Color(0xFFA0A5D6),
                        gradientBase = Color(0xFF000000),
                        gradientBlueStart = Color(0x401565C0),
                        gradientBlueEnd = Color(0x001565C0),
                        gradientPurpleStart = Color(0x406A1B9A),
                        gradientPurpleEnd = Color(0x006A1B9A),
                        gradientMagentaStart = Color(0x30D81B60),
                        gradientMagentaEnd = Color(0x00D81B60),
                        gradientCyanStart = Color(0x2500ACC1),
                        gradientCyanEnd = Color(0x0000ACC1),
                        gradientWhiteStart = Color(0x15FFFFFF),
                        gradientWhiteEnd = Color(0x00FFFFFF),
                        glassInputBg = Color(0x1AFFFFFF),
                        infoBg = Color(0x26FFFFFF),
                        infoStroke = Color(0x33FFFFFF),
                        trafficTextColor = Color(0xFFE8ECF4),
                        headerGradientStart = Color(0xD0000000),
                        headerGradientEnd = Color(0x90000000),
                        isDark = true
                    )
                }
                SettingsManager.BG_STYLE_NEUTRAL -> {
                    FlareColors(
                        bgDark = Color(0xFF000000),
                        bgSurface = Color(0xFF0F0F11),
                        bgItem = Color(0xFF1C1C1E),
                        bgNavBar = Color(0x951C1C1E),
                        bgNotificationBar = Color(0xFF1C1C1E),
                        accent = effAccent,
                        accentEnd = effAccentEnd,
                        textPrimary = Color(0xFFE8ECF4),
                        textSecondary = Color(0xFF8E9099),
                        white = Color(0xFFFFFFFF),
                        glassStroke = Color(0x26FFFFFF),
                        dividerColor = Color(0x0DFFFFFF),
                        menuTextColor = Color(0xFFFFFFFF),
                        navIconTint = Color(0xFFFFFFFF),
                        connectedGreen = Color(0xFF30D158),
                        disconnectedRed = Color(0xFFFF453A),
                        dialogGlassFill = Color(0xFF1A1A1E).copy(alpha = 0.08f),
                        dialogGlassStroke = Color(0x20FFFFFF),
                        bgProfileSelected = Color(0xFF2C2C2E),
                        textProfileSelectedPrimary = Color(0xFFFFFFFF),
                        textProfileSelectedSecondary = Color(0xFFB0BDD1),
                        dividerProfileSelected = Color(0x26FFFFFF),
                        btnConnectRimStart = Color(0xFF0A0C1C),
                        btnConnectRimEnd = Color(0xFF3F4678),
                        btnConnectBodyStart = Color(0xFF333866),
                        btnConnectBodyCenter = Color(0xFF1B1E38),
                        btnConnectBodyEnd = Color(0xFF0B0D19),
                        btnConnectIconTint = Color(0xFFA0A5D6),
                        gradientBase = Color(0xFF000000),
                        gradientBlueStart = Color(0x401565C0),
                        gradientBlueEnd = Color(0x001565C0),
                        gradientPurpleStart = Color(0x406A1B9A),
                        gradientPurpleEnd = Color(0x006A1B9A),
                        gradientMagentaStart = Color(0x30D81B60),
                        gradientMagentaEnd = Color(0x00D81B60),
                        gradientCyanStart = Color(0x2500ACC1),
                        gradientCyanEnd = Color(0x0000ACC1),
                        gradientWhiteStart = Color(0x15FFFFFF),
                        gradientWhiteEnd = Color(0x00FFFFFF),
                        glassInputBg = Color(0x1AFFFFFF),
                        infoBg = Color(0x26FFFFFF),
                        infoStroke = Color(0x33FFFFFF),
                        trafficTextColor = Color(0xFFE8ECF4),
                        headerGradientStart = Color(0xB01C1C1E),
                        headerGradientEnd = Color(0x8A000000),
                        isDark = true
                    )
                }
                else -> {
                    val darkSurface = scheme.surface
                    val darkItem = blendColors(Color(0xFF14151A), scheme.primary, 0.14f)
                    FlareColors(
                        bgDark = darkSurface,
                        bgSurface = darkSurface,
                        bgItem = darkItem,
                        bgNavBar = darkItem.copy(alpha = 0.88f),
                        bgNotificationBar = darkItem,
                        accent = effAccent,
                        accentEnd = effAccentEnd,
                        textPrimary = scheme.onSurface,
                        textSecondary = scheme.onSurfaceVariant,
                        white = Color(0xFFFFFFFF),
                        glassStroke = scheme.outlineVariant.copy(alpha = 0.30f),
                        dividerColor = scheme.outlineVariant.copy(alpha = 0.18f),
                        menuTextColor = scheme.onSurface,
                        navIconTint = Color(0xFFFFFFFF),
                        connectedGreen = Color(0xFF30D158),
                        disconnectedRed = Color(0xFFFF453A),
                        dialogGlassFill = darkItem.copy(alpha = 0.50f),
                        dialogGlassStroke = scheme.outlineVariant.copy(alpha = 0.35f),
                        bgProfileSelected = blendColors(darkSurface, effAccent, 0.22f),
                        textProfileSelectedPrimary = Color(0xFFFFFFFF),
                        textProfileSelectedSecondary = Color(0xFFB0BDD1),
                        dividerProfileSelected = scheme.outlineVariant.copy(alpha = 0.25f),
                        btnConnectRimStart = Color(0xFF0A0C1C),
                        btnConnectRimEnd = Color(0xFF3F4678),
                        btnConnectBodyStart = Color(0xFF333866),
                        btnConnectBodyCenter = Color(0xFF1B1E38),
                        btnConnectBodyEnd = Color(0xFF0B0D19),
                        btnConnectIconTint = Color(0xFFA0A5D6),
                        gradientBase = darkSurface,
                        gradientBlueStart = Color(0x401565C0),
                        gradientBlueEnd = Color(0x001565C0),
                        gradientPurpleStart = Color(0x406A1B9A),
                        gradientPurpleEnd = Color(0x006A1B9A),
                        gradientMagentaStart = Color(0x30D81B60),
                        gradientMagentaEnd = Color(0x00D81B60),
                        gradientCyanStart = Color(0x2500ACC1),
                        gradientCyanEnd = Color(0x0000ACC1),
                        gradientWhiteStart = Color(0x15FFFFFF),
                        gradientWhiteEnd = Color(0x00FFFFFF),
                        glassInputBg = Color(0x1AFFFFFF),
                        infoBg = Color(0x26FFFFFF),
                        infoStroke = Color(0x33FFFFFF),
                        trafficTextColor = Color(0xFFE8ECF4),
                        headerGradientStart = darkItem.copy(alpha = 0.90f),
                        headerGradientEnd = darkSurface.copy(alpha = 0.85f),
                        isDark = true
                    )
                }
            }
        }

        return when (backgroundStyle) {
            SettingsManager.BG_STYLE_AMOLED -> {
                FlareColors(
                    bgDark = Color(0xFF000000),
                    bgSurface = Color(0xFF000000),
                    bgItem = Color(0xFF101013),
                    bgNavBar = Color(0xD0000000),
                    bgNotificationBar = Color(0xFF101013),
                    accent = accentColor,
                    accentEnd = accentEndColor,
                    textPrimary = Color(0xFFE8ECF4),
                    textSecondary = Color(0xFF8E9099),
                    white = Color(0xFFFFFFFF),
                    glassStroke = Color(0x1AFFFFFF),
                    dividerColor = Color(0x0EFFFFFF),
                    menuTextColor = Color(0xFFFFFFFF),
                    navIconTint = Color(0xFFFFFFFF),
                    connectedGreen = Color(0xFF30D158),
                    disconnectedRed = Color(0xFFFF453A),
                    dialogGlassFill = Color(0xFF101013).copy(alpha = 0.70f),
                    dialogGlassStroke = Color(0x22FFFFFF),
                    bgProfileSelected = Color(0xFF1E1E24),
                    textProfileSelectedPrimary = Color(0xFFFFFFFF),
                    textProfileSelectedSecondary = Color(0xFFB0BDD1),
                    dividerProfileSelected = Color(0x20FFFFFF),
                    btnConnectRimStart = Color(0xFF0A0C1C),
                    btnConnectRimEnd = Color(0xFF3F4678),
                    btnConnectBodyStart = Color(0xFF333866),
                    btnConnectBodyCenter = Color(0xFF1B1E38),
                    btnConnectBodyEnd = Color(0xFF0B0D19),
                    btnConnectIconTint = Color(0xFFA0A5D6),
                    gradientBase = Color(0xFF000000),
                    gradientBlueStart = Color(0x401565C0),
                    gradientBlueEnd = Color(0x001565C0),
                    gradientPurpleStart = Color(0x406A1B9A),
                    gradientPurpleEnd = Color(0x006A1B9A),
                    gradientMagentaStart = Color(0x30D81B60),
                    gradientMagentaEnd = Color(0x00D81B60),
                    gradientCyanStart = Color(0x2500ACC1),
                    gradientCyanEnd = Color(0x0000ACC1),
                    gradientWhiteStart = Color(0x15FFFFFF),
                    gradientWhiteEnd = Color(0x00FFFFFF),
                    glassInputBg = Color(0x1AFFFFFF),
                    infoBg = Color(0x26FFFFFF),
                    infoStroke = Color(0x33FFFFFF),
                    trafficTextColor = Color(0xFFE8ECF4),
                    headerGradientStart = Color(0xD0000000),
                    headerGradientEnd = Color(0x90000000),
                    isDark = true
                )
            }
            SettingsManager.BG_STYLE_NEUTRAL -> {
                FlareColors(
                    bgDark = Color(0xFF000000),
                    bgSurface = Color(0xFF0F0F11),
                    bgItem = Color(0xFF1C1C1E),
                    bgNavBar = Color(0x951C1C1E),
                    bgNotificationBar = Color(0xFF1C1C1E),
                    accent = accentColor,
                    accentEnd = accentEndColor,
                    textPrimary = Color(0xFFE8ECF4),
                    textSecondary = Color(0xFF8E9099),
                    white = Color(0xFFFFFFFF),
                    glassStroke = Color(0x26FFFFFF),
                    dividerColor = Color(0x0DFFFFFF),
                    menuTextColor = Color(0xFFFFFFFF),
                    navIconTint = Color(0xFFFFFFFF),
                    connectedGreen = Color(0xFF30D158),
                    disconnectedRed = Color(0xFFFF453A),
                    dialogGlassFill = Color(0xFF1A1A1E).copy(alpha = 0.08f),
                    dialogGlassStroke = Color(0x20FFFFFF),
                    bgProfileSelected = Color(0xFF2C2C2E),
                    textProfileSelectedPrimary = Color(0xFFFFFFFF),
                    textProfileSelectedSecondary = Color(0xFFB0BDD1),
                    dividerProfileSelected = Color(0x26FFFFFF),
                    btnConnectRimStart = Color(0xFF0A0C1C),
                    btnConnectRimEnd = Color(0xFF3F4678),
                    btnConnectBodyStart = Color(0xFF333866),
                    btnConnectBodyCenter = Color(0xFF1B1E38),
                    btnConnectBodyEnd = Color(0xFF0B0D19),
                    btnConnectIconTint = Color(0xFFA0A5D6),
                    gradientBase = Color(0xFF000000),
                    gradientBlueStart = Color(0x401565C0),
                    gradientBlueEnd = Color(0x001565C0),
                    gradientPurpleStart = Color(0x406A1B9A),
                    gradientPurpleEnd = Color(0x006A1B9A),
                    gradientMagentaStart = Color(0x30D81B60),
                    gradientMagentaEnd = Color(0x00D81B60),
                    gradientCyanStart = Color(0x2500ACC1),
                    gradientCyanEnd = Color(0x0000ACC1),
                    gradientWhiteStart = Color(0x15FFFFFF),
                    gradientWhiteEnd = Color(0x00FFFFFF),
                    glassInputBg = Color(0x1AFFFFFF),
                    infoBg = Color(0x26FFFFFF),
                    infoStroke = Color(0x33FFFFFF),
                    trafficTextColor = Color(0xFFE8ECF4),
                    headerGradientStart = Color(0xB01C1C1E),
                    headerGradientEnd = Color(0x8A000000),
                    isDark = true
                )
            }
            else -> {
                val darkBg = blendColors(Color(0xFF0A0B0E), accentColor, 0.08f)
                val darkSurface = blendColors(Color(0xFF0F1014), accentColor, 0.10f)
                val darkItem = blendColors(Color(0xFF16171C), accentColor, 0.12f)
                val stroke = blendColors(Color(0x26FFFFFF), accentColor, 0.35f).copy(alpha = 0.18f)
                val divider = blendColors(Color(0x0DFFFFFF), accentColor, 0.25f).copy(alpha = 0.10f)
                FlareColors(
                    bgDark = darkBg,
                    bgSurface = darkSurface,
                    bgItem = darkItem,
                    bgNavBar = darkItem.copy(alpha = 0.88f),
                    bgNotificationBar = darkItem,
                    accent = accentColor,
                    accentEnd = accentEndColor,
                    textPrimary = Color(0xFFE8ECF4),
                    textSecondary = Color(0xFF8E9099),
                    white = Color(0xFFFFFFFF),
                    glassStroke = stroke,
                    dividerColor = divider,
                    menuTextColor = Color(0xFFFFFFFF),
                    navIconTint = Color(0xFFFFFFFF),
                    connectedGreen = Color(0xFF30D158),
                    disconnectedRed = Color(0xFFFF453A),
                    dialogGlassFill = darkItem.copy(alpha = 0.50f),
                    dialogGlassStroke = stroke,
                    bgProfileSelected = blendColors(Color(0xFF24262E), accentColor, 0.22f),
                    textProfileSelectedPrimary = Color(0xFFFFFFFF),
                    textProfileSelectedSecondary = Color(0xFFB0BDD1),
                    dividerProfileSelected = stroke,
                    btnConnectRimStart = Color(0xFF0A0C1C),
                    btnConnectRimEnd = Color(0xFF3F4678),
                    btnConnectBodyStart = Color(0xFF333866),
                    btnConnectBodyCenter = Color(0xFF1B1E38),
                    btnConnectBodyEnd = Color(0xFF0B0D19),
                    btnConnectIconTint = Color(0xFFA0A5D6),
                    gradientBase = darkBg,
                    gradientBlueStart = Color(0x401565C0),
                    gradientBlueEnd = Color(0x001565C0),
                    gradientPurpleStart = Color(0x406A1B9A),
                    gradientPurpleEnd = Color(0x006A1B9A),
                    gradientMagentaStart = Color(0x30D81B60),
                    gradientMagentaEnd = Color(0x00D81B60),
                    gradientCyanStart = Color(0x2500ACC1),
                    gradientCyanEnd = Color(0x0000ACC1),
                    gradientWhiteStart = Color(0x15FFFFFF),
                    gradientWhiteEnd = Color(0x00FFFFFF),
                    glassInputBg = Color(0x1AFFFFFF),
                    infoBg = Color(0x26FFFFFF),
                    infoStroke = Color(0x33FFFFFF),
                    trafficTextColor = Color(0xFFE8ECF4),
                    headerGradientStart = darkItem.copy(alpha = 0.90f),
                    headerGradientEnd = darkBg.copy(alpha = 0.85f),
                    isDark = true
                )
            }
        }
    } else {
        if (isMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val scheme = dynamicLightColorScheme(context)
            val effAccent = scheme.primary
            val effAccentEnd = scheme.secondary
            return when (backgroundStyle) {
                SettingsManager.BG_STYLE_NEUTRAL, SettingsManager.BG_STYLE_AMOLED -> {
                    FlareColors(
                        bgDark = Color(0xFFEFF1F4),
                        bgSurface = Color(0xFFEFF1F4),
                        bgItem = Color(0xFFFFFFFF),
                        bgNavBar = Color(0xDDEFF1F4),
                        bgNotificationBar = Color(0xFFEFF1F4),
                        accent = effAccent,
                        accentEnd = effAccentEnd,
                        textPrimary = Color(0xFF1A1C1E),
                        textSecondary = Color(0xFF707991),
                        white = Color(0xFFFFFFFF),
                        glassStroke = Color(0x0C000000),
                        dividerColor = Color(0x0A000000),
                        menuTextColor = Color(0xFF1A1C1E),
                        navIconTint = Color(0xFF4A5568),
                        connectedGreen = Color(0xFF30D158),
                        disconnectedRed = Color(0xFFFF453A),
                        dialogGlassFill = Color(0xFFFFFFFF).copy(alpha = 0.08f),
                        dialogGlassStroke = Color(0x33000000),
                        bgProfileSelected = Color(0xFFE2EAFD),
                        textProfileSelectedPrimary = Color(0xFF1A1C1E),
                        textProfileSelectedSecondary = Color(0xFF707991),
                        dividerProfileSelected = Color(0x0A000000),
                        btnConnectRimStart = Color(0xFFD1D5DB),
                        btnConnectRimEnd = Color(0xFFF3F4F6),
                        btnConnectBodyStart = Color(0xFFF9FAFB),
                        btnConnectBodyCenter = Color(0xFFE5E7EB),
                        btnConnectBodyEnd = Color(0xFFD1D5DB),
                        btnConnectIconTint = Color(0xFF707991),
                        gradientBase = Color(0xFFEFF1F4),
                        gradientBlueStart = Color(0x245B8CFF),
                        gradientBlueEnd = Color(0x005B8CFF),
                        gradientPurpleStart = Color(0x20A066FF),
                        gradientPurpleEnd = Color(0x00A066FF),
                        gradientMagentaStart = Color(0x1CEB4B93),
                        gradientMagentaEnd = Color(0x00EB4B93),
                        gradientCyanStart = Color(0x1C00E5FF),
                        gradientCyanEnd = Color(0x0000E5FF),
                        gradientWhiteStart = Color(0x70FFFFFF),
                        gradientWhiteEnd = Color(0x00FFFFFF),
                        glassInputBg = Color(0x0F000000),
                        infoBg = Color(0x1A000000),
                        infoStroke = Color(0x26000000),
                        trafficTextColor = Color(0xFFFFFFFF),
                        headerGradientStart = Color(0xFFEFF1F4),
                        headerGradientEnd = Color(0xFFEFF1F4),
                        isDark = false
                    )
                }
                else -> {
                    val lightSurface = scheme.surface
                    FlareColors(
                        bgDark = lightSurface,
                        bgSurface = lightSurface,
                        bgItem = Color(0xFFFFFFFF),
                        bgNavBar = lightSurface.copy(alpha = 0.88f),
                        bgNotificationBar = lightSurface,
                        accent = effAccent,
                        accentEnd = effAccentEnd,
                        textPrimary = scheme.onSurface,
                        textSecondary = scheme.onSurfaceVariant,
                        white = Color(0xFFFFFFFF),
                        glassStroke = scheme.outlineVariant.copy(alpha = 0.35f),
                        dividerColor = scheme.outlineVariant.copy(alpha = 0.20f),
                        menuTextColor = scheme.onSurface,
                        navIconTint = Color(0xFF4A5568),
                        connectedGreen = Color(0xFF30D158),
                        disconnectedRed = Color(0xFFFF453A),
                        dialogGlassFill = Color(0xFFFFFFFF).copy(alpha = 0.70f),
                        dialogGlassStroke = scheme.outlineVariant.copy(alpha = 0.35f),
                        bgProfileSelected = blendColors(Color(0xFFE2EAFD), effAccent, 0.25f),
                        textProfileSelectedPrimary = Color(0xFF1A1C1E),
                        textProfileSelectedSecondary = Color(0xFF707991),
                        dividerProfileSelected = scheme.outlineVariant.copy(alpha = 0.15f),
                        btnConnectRimStart = Color(0xFFD1D5DB),
                        btnConnectRimEnd = Color(0xFFF3F4F6),
                        btnConnectBodyStart = Color(0xFFF9FAFB),
                        btnConnectBodyCenter = Color(0xFFE5E7EB),
                        btnConnectBodyEnd = Color(0xFFD1D5DB),
                        btnConnectIconTint = Color(0xFF707991),
                        gradientBase = lightSurface,
                        gradientBlueStart = Color(0x245B8CFF),
                        gradientBlueEnd = Color(0x005B8CFF),
                        gradientPurpleStart = Color(0x20A066FF),
                        gradientPurpleEnd = Color(0x00A066FF),
                        gradientMagentaStart = Color(0x1CEB4B93),
                        gradientMagentaEnd = Color(0x00EB4B93),
                        gradientCyanStart = Color(0x1C00E5FF),
                        gradientCyanEnd = Color(0x0000E5FF),
                        gradientWhiteStart = Color(0x70FFFFFF),
                        gradientWhiteEnd = Color(0x00FFFFFF),
                        glassInputBg = Color(0x0F000000),
                        infoBg = Color(0x1A000000),
                        infoStroke = Color(0x26000000),
                        trafficTextColor = Color(0xFFFFFFFF),
                        headerGradientStart = lightSurface,
                        headerGradientEnd = lightSurface,
                        isDark = false
                    )
                }
            }
        }

        return when (backgroundStyle) {
            SettingsManager.BG_STYLE_NEUTRAL, SettingsManager.BG_STYLE_AMOLED -> {
                FlareColors(
                    bgDark = Color(0xFFEFF1F4),
                    bgSurface = Color(0xFFEFF1F4),
                    bgItem = Color(0xFFFFFFFF),
                    bgNavBar = Color(0xDDEFF1F4),
                    bgNotificationBar = Color(0xFFEFF1F4),
                    accent = accentColor,
                    accentEnd = accentEndColor,
                    textPrimary = Color(0xFF1A1C1E),
                    textSecondary = Color(0xFF707991),
                    white = Color(0xFFFFFFFF),
                    glassStroke = Color(0x0C000000),
                    dividerColor = Color(0x0A000000),
                    menuTextColor = Color(0xFF1A1C1E),
                    navIconTint = Color(0xFF4A5568),
                    connectedGreen = Color(0xFF30D158),
                    disconnectedRed = Color(0xFFFF453A),
                    dialogGlassFill = Color(0xFFFFFFFF).copy(alpha = 0.08f),
                    dialogGlassStroke = Color(0x33000000),
                    bgProfileSelected = Color(0xFFE2EAFD),
                    textProfileSelectedPrimary = Color(0xFF1A1C1E),
                    textProfileSelectedSecondary = Color(0xFF707991),
                    dividerProfileSelected = Color(0x0A000000),
                    btnConnectRimStart = Color(0xFFD1D5DB),
                    btnConnectRimEnd = Color(0xFFF3F4F6),
                    btnConnectBodyStart = Color(0xFFF9FAFB),
                    btnConnectBodyCenter = Color(0xFFE5E7EB),
                    btnConnectBodyEnd = Color(0xFFD1D5DB),
                    btnConnectIconTint = Color(0xFF707991),
                    gradientBase = Color(0xFFEFF1F4),
                    gradientBlueStart = Color(0x245B8CFF),
                    gradientBlueEnd = Color(0x005B8CFF),
                    gradientPurpleStart = Color(0x20A066FF),
                    gradientPurpleEnd = Color(0x00A066FF),
                    gradientMagentaStart = Color(0x1CEB4B93),
                    gradientMagentaEnd = Color(0x00EB4B93),
                    gradientCyanStart = Color(0x1C00E5FF),
                    gradientCyanEnd = Color(0x0000E5FF),
                    gradientWhiteStart = Color(0x70FFFFFF),
                    gradientWhiteEnd = Color(0x00FFFFFF),
                    glassInputBg = Color(0x0F000000),
                    infoBg = Color(0x1A000000),
                    infoStroke = Color(0x26000000),
                    trafficTextColor = Color(0xFFFFFFFF),
                    headerGradientStart = Color(0xFFEFF1F4),
                    headerGradientEnd = Color(0xFFEFF1F4),
                    isDark = false
                )
            }
            else -> {
                val lightBg = blendColors(Color(0xFFEFF1F4), accentColor, 0.06f)
                FlareColors(
                    bgDark = lightBg,
                    bgSurface = lightBg,
                    bgItem = Color(0xFFFFFFFF),
                    bgNavBar = lightBg.copy(alpha = 0.88f),
                    bgNotificationBar = lightBg,
                    accent = accentColor,
                    accentEnd = accentEndColor,
                    textPrimary = Color(0xFF1A1C1E),
                    textSecondary = Color(0xFF707991),
                    white = Color(0xFFFFFFFF),
                    glassStroke = blendColors(Color(0x0C000000), accentColor, 0.15f),
                    dividerColor = blendColors(Color(0x0A000000), accentColor, 0.15f),
                    menuTextColor = Color(0xFF1A1C1E),
                    navIconTint = Color(0xFF4A5568),
                    connectedGreen = Color(0xFF30D158),
                    disconnectedRed = Color(0xFFFF453A),
                    dialogGlassFill = Color(0xFFFFFFFF).copy(alpha = 0.70f),
                    dialogGlassStroke = Color(0x33000000),
                    bgProfileSelected = blendColors(Color(0xFFE2EAFD), accentColor, 0.25f),
                    textProfileSelectedPrimary = Color(0xFF1A1C1E),
                    textProfileSelectedSecondary = Color(0xFF707991),
                    dividerProfileSelected = Color(0x0A000000),
                    btnConnectRimStart = Color(0xFFD1D5DB),
                    btnConnectRimEnd = Color(0xFFF3F4F6),
                    btnConnectBodyStart = Color(0xFFF9FAFB),
                    btnConnectBodyCenter = Color(0xFFE5E7EB),
                    btnConnectBodyEnd = Color(0xFFD1D5DB),
                    btnConnectIconTint = Color(0xFF707991),
                    gradientBase = lightBg,
                    gradientBlueStart = Color(0x245B8CFF),
                    gradientBlueEnd = Color(0x005B8CFF),
                    gradientPurpleStart = Color(0x20A066FF),
                    gradientPurpleEnd = Color(0x00A066FF),
                    gradientMagentaStart = Color(0x1CEB4B93),
                    gradientMagentaEnd = Color(0x00EB4B93),
                    gradientCyanStart = Color(0x1C00E5FF),
                    gradientCyanEnd = Color(0x0000E5FF),
                    gradientWhiteStart = Color(0x70FFFFFF),
                    gradientWhiteEnd = Color(0x00FFFFFF),
                    glassInputBg = Color(0x0F000000),
                    infoBg = Color(0x1A000000),
                    infoStroke = Color(0x26000000),
                    trafficTextColor = Color(0xFFFFFFFF),
                    headerGradientStart = lightBg,
                    headerGradientEnd = lightBg,
                    isDark = false
                )
            }
        }
    }
}

@Composable
fun FlareTheme(
    isDark: Boolean = isSystemInDarkTheme(),
    accentColor: Color = Color(ThemeManager.COLOR_DEFAULT),
    accentEndColor: Color = Color(ThemeManager.COLOR_DEFAULT_END),
    isBlurEnabled: Boolean = true,
    isLiquidGlassEnabled: Boolean = true,
    fontKey: String = "geologica",
    backgroundStyle: Int = SettingsManager.BG_STYLE_NEUTRAL,
    isMaterialYou: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val targetColors = remember(isDark, accentColor, accentEndColor, backgroundStyle, isMaterialYou, context) {
        computeFlareColors(context, isDark, accentColor, accentEndColor, backgroundStyle, isMaterialYou)
    }
    
    val colors = FlareColors(
        bgDark = animatedColor(targetColors.bgDark),
        bgSurface = animatedColor(targetColors.bgSurface),
        bgItem = animatedColor(targetColors.bgItem),
        bgNavBar = animatedColor(targetColors.bgNavBar),
        bgNotificationBar = animatedColor(targetColors.bgNotificationBar),
        accent = animatedColor(targetColors.accent),
        accentEnd = animatedColor(targetColors.accentEnd),
        textPrimary = animatedColor(targetColors.textPrimary),
        textSecondary = animatedColor(targetColors.textSecondary),
        white = animatedColor(targetColors.white),
        glassStroke = animatedColor(targetColors.glassStroke),
        dividerColor = animatedColor(targetColors.dividerColor),
        menuTextColor = animatedColor(targetColors.menuTextColor),
        navIconTint = animatedColor(targetColors.navIconTint),
        connectedGreen = animatedColor(targetColors.connectedGreen),
        disconnectedRed = animatedColor(targetColors.disconnectedRed),
        dialogGlassFill = animatedColor(targetColors.dialogGlassFill),
        dialogGlassStroke = animatedColor(targetColors.dialogGlassStroke),
        bgProfileSelected = animatedColor(targetColors.bgProfileSelected),
        textProfileSelectedPrimary = animatedColor(targetColors.textProfileSelectedPrimary),
        textProfileSelectedSecondary = animatedColor(targetColors.textProfileSelectedSecondary),
        dividerProfileSelected = animatedColor(targetColors.dividerProfileSelected),
        btnConnectRimStart = animatedColor(targetColors.btnConnectRimStart),
        btnConnectRimEnd = animatedColor(targetColors.btnConnectRimEnd),
        btnConnectBodyStart = animatedColor(targetColors.btnConnectBodyStart),
        btnConnectBodyCenter = animatedColor(targetColors.btnConnectBodyCenter),
        btnConnectBodyEnd = animatedColor(targetColors.btnConnectBodyEnd),
        btnConnectIconTint = animatedColor(targetColors.btnConnectIconTint),
        gradientBase = animatedColor(targetColors.gradientBase),
        gradientBlueStart = animatedColor(targetColors.gradientBlueStart),
        gradientBlueEnd = animatedColor(targetColors.gradientBlueEnd),
        gradientPurpleStart = animatedColor(targetColors.gradientPurpleStart),
        gradientPurpleEnd = animatedColor(targetColors.gradientPurpleEnd),
        gradientMagentaStart = animatedColor(targetColors.gradientMagentaStart),
        gradientMagentaEnd = animatedColor(targetColors.gradientMagentaEnd),
        gradientCyanStart = animatedColor(targetColors.gradientCyanStart),
        gradientCyanEnd = animatedColor(targetColors.gradientCyanEnd),
        gradientWhiteStart = animatedColor(targetColors.gradientWhiteStart),
        gradientWhiteEnd = animatedColor(targetColors.gradientWhiteEnd),
        glassInputBg = animatedColor(targetColors.glassInputBg),
        infoBg = animatedColor(targetColors.infoBg),
        infoStroke = animatedColor(targetColors.infoStroke),
        trafficTextColor = animatedColor(targetColors.trafficTextColor),
        headerGradientStart = animatedColor(targetColors.headerGradientStart),
        headerGradientEnd = animatedColor(targetColors.headerGradientEnd),
        isDark = isDark
    )

    val textSelectionColors = remember(colors.accent) {
        TextSelectionColors(
            handleColor = colors.accent,
            backgroundColor = colors.accent.copy(alpha = 0.4f)
        )
    }

    val effectsConfig = remember(isBlurEnabled, isLiquidGlassEnabled) {
        FlareEffectsConfig(isBlurEnabled = isBlurEnabled, isLiquidGlassEnabled = isLiquidGlassEnabled)
    }

    val customResolver = remember(context, fontKey) {
        createFontFamilyResolver(context)
    }

    CompositionLocalProvider(
        LocalFlareColors provides colors,
        LocalTextSelectionColors provides textSelectionColors,
        LocalFlareEffects provides effectsConfig,
        LocalFontFamilyResolver provides customResolver,
        content = content
    )
}

object FlareTheme {
    val colors: FlareColors
        @Composable
        @ReadOnlyComposable
        get() = LocalFlareColors.current

    val effects: FlareEffectsConfig
        @Composable
        @ReadOnlyComposable
        get() = LocalFlareEffects.current
}
