package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class BdEntSemanticColors(
    val success: Color,
    val successContainer: Color,
    val warning: Color,
    val warningContainer: Color,
    val danger: Color,
    val dangerContainer: Color,
    val estimate: Color,
    val estimateContainer: Color,
    val purchase: Color,
    val purchaseContainer: Color,
    val deliveryNote: Color,
    val deliveryNoteContainer: Color,
    val whatsApp: Color,
    val whatsAppContainer: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val glassFill: Color,
    val glassFillStrong: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val glassShadow: Color,
    val isDark: Boolean
)

private fun buildLightSemanticColors(preset: AppThemePreset): BdEntSemanticColors {
    val isPearl = preset == AppThemePreset.SOFT_PEARL
    return BdEntSemanticColors(
        success = Color(0xFF1B8A3D),
        successContainer = Color(0xFFC4F0D2),
        warning = Color(0xFFEA580C),
        warningContainer = Color(0xFFFFDFB8),
        danger = Color(0xFFDC2626),
        dangerContainer = Color(0xFFFFCDD2),
        estimate = Color(0xFF1565C0),
        estimateContainer = Color(0xFFBFDBFE),
        purchase = Color(0xFF7C3AED),
        purchaseContainer = Color(0xFFDDD6FE),
        deliveryNote = Color(0xFF0F766E),
        deliveryNoteContainer = Color(0xFFA7F3D0),
        whatsApp = Color(0xFF16A34A),
        whatsAppContainer = Color(0xFFC4F0D2),
        heroStart = preset.lightHeroStart,
        heroEnd = preset.lightHeroEnd,
        glassFill = Color.White,
        glassFillStrong = Color.White,
        glassBorderTop = Color(0xFFE6ECF4),
        glassBorderBottom = Color(0xFFD5DFEC),
        glassShadow = Color(0x2E475569),
        isDark = false
    )
}

private fun buildDarkSemanticColors(preset: AppThemePreset) = BdEntSemanticColors(
    success = BdSuccessDark,
    successContainer = BdSuccessContainerDark,
    warning = BdWarningDark,
    warningContainer = BdWarningContainerDark,
    danger = BdDangerDark,
    dangerContainer = BdDangerContainerDark,
    estimate = BdEstimateBlueDark,
    estimateContainer = BdEstimateBlueContainerDark,
    purchase = BdPurchasePurpleDark,
    purchaseContainer = BdPurchasePurpleContainerDark,
    deliveryNote = BdDeliveryTealDark,
    deliveryNoteContainer = BdDeliveryTealContainerDark,
    whatsApp = BdWhatsAppDark,
    whatsAppContainer = BdWhatsAppContainerDark,
    heroStart = preset.darkHeroStart,
    heroEnd = preset.darkHeroEnd,
    glassFill = preset.darkSurface.copy(alpha = 0.78f),
    glassFillStrong = preset.darkSurfaceVariant.copy(alpha = 0.90f),
    glassBorderTop = GlassBorderTopDark,
    glassBorderBottom = preset.darkPrimary.copy(alpha = 0.24f),
    glassShadow = GlassShadowDark,
    isDark = true
)

val LocalBdEntColors = staticCompositionLocalOf { buildLightSemanticColors(AppThemePreset.SOFT_PEARL) }

private fun buildLightColorScheme(preset: AppThemePreset): androidx.compose.material3.ColorScheme {
    val isPearl = preset == AppThemePreset.SOFT_PEARL
    return lightColorScheme(
        primary = preset.primary,
        onPrimary = Color.White,
        primaryContainer = preset.softAccent.copy(alpha = if (isPearl) 1f else 0.90f),
        onPrimaryContainer = preset.lightInk,
        secondary = preset.midAccent,
        onSecondary = Color.White,
        secondaryContainer = if (isPearl) Color(0xFFCCE0FB) else preset.softAccent.copy(alpha = 0.65f),
        onSecondaryContainer = if (isPearl) Color(0xFF1E3A8A) else preset.primaryDeep,
        tertiary = preset.primaryDeep,
        onTertiary = Color.White,
        tertiaryContainer = preset.lightSheetBottom,
        onTertiaryContainer = preset.lightInk,
        background = Color.White,
        onBackground = preset.lightInk,
        surface = Color.White,
        onSurface = preset.lightInk,
        surfaceVariant = Color(0xFFF4F6FA),
        onSurfaceVariant = preset.lightSubInk,
        surfaceContainerLowest = Color.White,
        surfaceContainerLow = Color(0xFFFAFAFC),
        surfaceContainer = Color(0xFFF6F8FB),
        surfaceContainerHigh = Color(0xFFF0F3F8),
        surfaceContainerHighest = Color(0xFFE8EDF5),
        outline = preset.lightOutline,
        outlineVariant = preset.lightCardBorder,
        error = Color(0xFFDC2626),
        onError = Color.White,
        errorContainer = Color(0xFFFFCDD2),
        onErrorContainer = Color(0xFF8E1414)
    )
}

private fun buildDarkColorScheme(preset: AppThemePreset) = darkColorScheme(
    primary = preset.darkPrimary,
    onPrimary = preset.darkOnPrimary,
    primaryContainer = preset.darkPrimaryContainer,
    onPrimaryContainer = preset.darkInk,
    secondary = preset.darkSoftAccent,
    onSecondary = preset.darkOnPrimary,
    secondaryContainer = preset.darkHeroMid.copy(alpha = 0.82f),
    onSecondaryContainer = preset.darkInk,
    tertiary = preset.darkPrimary,
    onTertiary = preset.darkOnPrimary,
    tertiaryContainer = preset.darkHeroEnd.copy(alpha = 0.78f),
    onTertiaryContainer = preset.darkInk,
    background = preset.darkCanvas,
    onBackground = preset.darkInk,
    surface = preset.darkSurface.copy(alpha = 0.84f),
    onSurface = preset.darkInk,
    surfaceVariant = preset.darkSurfaceVariant.copy(alpha = 0.86f),
    onSurfaceVariant = preset.darkSubInk,
    surfaceContainerLowest = preset.darkSheetBottom.copy(alpha = 0.82f),
    surfaceContainerLow = preset.darkSheetTop.copy(alpha = 0.82f),
    surfaceContainer = preset.darkSurface.copy(alpha = 0.84f),
    surfaceContainerHigh = preset.darkSurfaceVariant.copy(alpha = 0.88f),
    surfaceContainerHighest = preset.darkHeroMid.copy(alpha = 0.88f),
    outline = preset.darkCardBorder,
    outlineVariant = preset.darkPrimary.copy(alpha = 0.28f),
    error = BdDangerDark,
    onError = Color(0xFF450A0A),
    errorContainer = BdDangerContainerDark,
    onErrorContainer = Color(0xFFFFD8D6)
)

private val BdShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun BdEntTheme(
    darkTheme: Boolean = false,
    themePreset: AppThemePreset = AppThemePreset.SOFT_PEARL,
    content: @Composable () -> Unit
) {
    // Full app canvas is permanently crisp white without altering any accent/status colors.
    val effectivePreset = AppThemePreset.SOFT_PEARL
    val colorScheme = buildLightColorScheme(effectivePreset)
    val semanticColors = buildLightSemanticColors(effectivePreset)

    CompositionLocalProvider(LocalBdEntColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BdEntTypography,
            shapes = BdShapes,
            content = content
        )
    }
}
