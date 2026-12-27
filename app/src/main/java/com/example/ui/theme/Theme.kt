package com.example.ui.theme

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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

@Immutable
data class TaxiBrandColors(
    val limeVolt: Color,
    val onLimeVolt: Color,
    val petitRed: Color,
    val petitRedContainer: Color,
    val grandTeal: Color,
    val grandTealContainer: Color,
    val amberWarm: Color,
    val amberWarmContainer: Color,
    val mapLand: Color,
    val mapWater: Color,
    val mapWaterDeep: Color,
    val mapRoad: Color,
    val mapMajorRoad: Color,
    val mapPark: Color,
    val emeraldOnline: Color
)

private val LightBrandColors = TaxiBrandColors(
    limeVolt = LimeVolt,
    onLimeVolt = OnLimeVolt,
    petitRed = NadorTaxiRed,
    petitRedContainer = NadorTaxiRedContainerLight,
    grandTeal = MarchicaTeal,
    grandTealContainer = MarchicaTealContainerLight,
    amberWarm = AmberWarm,
    amberWarmContainer = AmberWarmContainerLight,
    mapLand = MapLandLight,
    mapWater = MapWaterLight,
    mapWaterDeep = MapWaterDeepLight,
    mapRoad = MapRoadLight,
    mapMajorRoad = MapMajorRoadLight,
    mapPark = MapParkLight,
    emeraldOnline = Color(0xFF059669)
)

private val DarkBrandColors = TaxiBrandColors(
    limeVolt = LimeVolt,
    onLimeVolt = OnLimeVolt,
    petitRed = Color(0xFFFF4D58),
    petitRedContainer = NadorTaxiRedContainerDark,
    grandTeal = Color(0xFFE4E4EA),
    grandTealContainer = MarchicaTealContainerDark,
    amberWarm = Color(0xFFFF7A80),
    amberWarmContainer = AmberWarmContainerDark,
    mapLand = MapLandDark,
    mapWater = MapWaterDark,
    mapWaterDeep = MapWaterDeepDark,
    mapRoad = MapRoadDark,
    mapMajorRoad = MapMajorRoadDark,
    mapPark = MapParkDark,
    emeraldOnline = Color(0xFF10B981)
)

val LocalTaxiBrandColors = staticCompositionLocalOf { DarkBrandColors }

private val LightColorScheme = lightColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerLight,
    onPrimaryContainer = Color(0xFF5C0512),
    secondary = MarchicaTeal,
    onSecondary = Color.White,
    secondaryContainer = MarchicaTealContainerLight,
    onSecondaryContainer = Color(0xFF18181D),
    tertiary = NadorTaxiRed,
    onTertiary = Color.White,
    tertiaryContainer = NadorTaxiRedContainerLight,
    onTertiaryContainer = Color(0xFF5C0A12),
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceVariant,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant
)

private val DarkColorScheme = darkColorScheme(
    primary = EmeraldPrimaryDark,
    onPrimary = Color.White,
    primaryContainer = EmeraldContainerDark,
    onPrimaryContainer = Color(0xFFFFD6DA),
    secondary = Color(0xFFDCDCE2),
    onSecondary = Color(0xFF141418),
    secondaryContainer = MarchicaTealContainerDark,
    onSecondaryContainer = Color(0xFFF0F0F4),
    tertiary = Color(0xFFFF4D58),
    onTertiary = Color.White,
    tertiaryContainer = NadorTaxiRedContainerDark,
    onTertiaryContainer = Color(0xFFFFD6DA),
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceVariant,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant
)

val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun TaxiNadorTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val brandColors = if (darkTheme) DarkBrandColors else LightBrandColors

    CompositionLocalProvider(
        LocalTaxiBrandColors provides brandColors,
        LocalLayoutDirection provides LayoutDirection.Rtl
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}

object TaxiNadorThemeExtras {
    val brandColors: TaxiBrandColors
        @Composable get() = LocalTaxiBrandColors.current
}
