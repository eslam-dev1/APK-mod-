package com.example.apkgod.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

enum class WindowWidthClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

enum class WindowHeightClass {
    COMPACT,
    MEDIUM,
    EXPANDED
}

@Immutable
data class WindowSizeClass(
    val widthClass: WindowWidthClass,
    val heightClass: WindowHeightClass
) {
    val isCompactWidth: Boolean get() = widthClass == WindowWidthClass.COMPACT
    val isMediumWidth: Boolean get() = widthClass == WindowWidthClass.MEDIUM
    val isExpandedWidth: Boolean get() = widthClass == WindowWidthClass.EXPANDED

    val isCompactHeight: Boolean get() = heightClass == WindowHeightClass.COMPACT
    val isMediumHeight: Boolean get() = heightClass == WindowHeightClass.MEDIUM
    val isExpandedHeight: Boolean get() = heightClass == WindowHeightClass.EXPANDED

    companion object {
        fun from(widthDp: Int, heightDp: Int): WindowSizeClass {
            val safeW = widthDp.coerceAtLeast(240)
            val safeH = heightDp.coerceAtLeast(240)
            val widthClass = when {
                safeW < 600 -> WindowWidthClass.COMPACT
                safeW < 840 -> WindowWidthClass.MEDIUM
                else -> WindowWidthClass.EXPANDED
            }
            val heightClass = when {
                safeH < 480 -> WindowHeightClass.COMPACT
                safeH < 900 -> WindowHeightClass.MEDIUM
                else -> WindowHeightClass.EXPANDED
            }
            return WindowSizeClass(widthClass = widthClass, heightClass = heightClass)
        }
    }
}

@Immutable
data class AdaptiveDisplaySpec(
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val fontScale: Float,
    val widthClass: WindowWidthClass,
    val heightClass: WindowHeightClass,
    val isNarrowPhone: Boolean,
    val isCompactWidth: Boolean,
    val isCompactHeight: Boolean,
    val isLandscape: Boolean,
    val isLargeFontScale: Boolean,
    val useNavigationRail: Boolean,
    val stackCompactControls: Boolean,
    val horizontalPaddingDp: Int,
    val verticalPaddingDp: Int,
    val contentMaxWidthDp: Int,
    val maxDialogHeightDp: Int,
    val maxSheetListHeightDp: Int,
    val maxBuildLogHeightDp: Int,
    val consolePanelHeightDp: Int
) {
    val windowSizeClass: WindowSizeClass
        get() = WindowSizeClass(widthClass = widthClass, heightClass = heightClass)

    val horizontalPadding: Dp get() = horizontalPaddingDp.dp
    val verticalPadding: Dp get() = verticalPaddingDp.dp
    val minTouchTarget: Dp get() = 48.dp

    val spacingXs: Dp get() = if (isNarrowPhone) 4.dp else 6.dp
    val spacingSm: Dp get() = if (isNarrowPhone) 6.dp else 8.dp
    val spacingMd: Dp get() = if (isNarrowPhone) 10.dp else 12.dp
    val spacingLg: Dp get() = if (isCompactWidth) 16.dp else 20.dp

    val gridColumns: Int
        get() = when {
            isNarrowPhone -> 1
            widthClass == WindowWidthClass.COMPACT -> if (isLandscape) 2 else 1
            widthClass == WindowWidthClass.MEDIUM -> 2
            else -> 3
        }

    val dialogWidthFraction: Float
        get() = when {
            isNarrowPhone -> 0.96f
            widthClass == WindowWidthClass.COMPACT -> 0.94f
            widthClass == WindowWidthClass.MEDIUM -> 0.84f
            else -> 0.72f
        }

    fun <T> adaptiveValue(
        compact: T,
        medium: T = compact,
        expanded: T = medium
    ): T = when (widthClass) {
        WindowWidthClass.COMPACT -> compact
        WindowWidthClass.MEDIUM -> medium
        WindowWidthClass.EXPANDED -> expanded
    }

    fun scaledDp(
        baseDp: Int,
        minDp: Int = (baseDp * 0.75f).roundToInt(),
        maxDp: Int = (baseDp * 1.35f).roundToInt()
    ): Dp = computeScaledDimensionDp(
        baseDp = baseDp,
        screenWidthDp = screenWidthDp,
        minDp = minDp,
        maxDp = maxDp
    ).dp

    fun boundedSp(
        baseSp: Float,
        minEffectiveSp: Float = baseSp * 0.85f,
        maxEffectiveSp: Float = baseSp * 1.35f
    ): TextUnit = computeBoundedFontSizeSp(
        baseSp = baseSp,
        fontScale = fontScale,
        minEffectiveSp = minEffectiveSp,
        maxEffectiveSp = maxEffectiveSp
    ).sp
}

fun computeScaledDimensionDp(
    baseDp: Int,
    screenWidthDp: Int,
    minDp: Int = (baseDp * 0.75f).roundToInt(),
    maxDp: Int = (baseDp * 1.35f).roundToInt()
): Int {
    val safeMin = minDp.coerceAtMost(maxDp)
    val safeMax = maxDp.coerceAtLeast(safeMin)
    val factor = (screenWidthDp.coerceAtLeast(240) / 412f).coerceIn(0.75f, 1.35f)
    return (baseDp * factor).roundToInt().coerceIn(safeMin, safeMax)
}

/**
 * Computes an sp value that respects user accessibility [fontScale] while guarding against
 * extreme clipping on fixed-height chips, status badges, or compact toolbar labels.
 */
fun computeBoundedFontSizeSp(
    baseSp: Float,
    fontScale: Float,
    minEffectiveSp: Float = baseSp * 0.85f,
    maxEffectiveSp: Float = baseSp * 1.35f
): Float {
    val safeScale = fontScale.coerceIn(0.5f, 3.0f)
    val effective = baseSp * safeScale
    val clampedEffective = effective.coerceIn(
        minimumValue = minEffectiveSp.coerceAtMost(maxEffectiveSp),
        maximumValue = maxEffectiveSp.coerceAtLeast(minEffectiveSp)
    )
    return clampedEffective / safeScale
}

fun classifyAdaptiveDisplaySpec(
    screenWidthDp: Int,
    screenHeightDp: Int,
    fontScale: Float = 1f
): AdaptiveDisplaySpec {
    val safeW = screenWidthDp.coerceAtLeast(240)
    val safeH = screenHeightDp.coerceAtLeast(240)
    val safeFontScale = fontScale.coerceIn(0.5f, 3.0f)

    val sizeClass = WindowSizeClass.from(safeW, safeH)
    val widthClass = sizeClass.widthClass
    val heightClass = sizeClass.heightClass

    val isNarrowPhone = safeW < 365
    val isCompactWidth = sizeClass.isCompactWidth
    val isCompactHeight = sizeClass.isCompactHeight
    val isLandscape = safeW > safeH
    val isLargeFontScale = safeFontScale >= 1.25f

    // Use a side NavigationRail on tablets/foldables AND landscape phones with short height
    val useNavigationRail = !isCompactWidth || (isLandscape && isCompactHeight)

    // Stack dual-button rows / segmented label rows on narrow screens or large accessibility text
    val stackCompactControls = isNarrowPhone || (isCompactWidth && isLargeFontScale)

    val horizontalPaddingDp = when {
        isNarrowPhone -> 10
        isCompactWidth -> 14
        else -> 20
    }
    val verticalPaddingDp = when {
        isCompactHeight -> 6
        else -> 10
    }
    val contentMaxWidthDp = when (widthClass) {
        WindowWidthClass.COMPACT -> 600
        WindowWidthClass.MEDIUM -> 720
        WindowWidthClass.EXPANDED -> 880
    }

    val maxDialogHeightDp = (safeH * 0.88f).roundToInt().coerceIn(240, 720)
    val maxSheetListHeightDp = (safeH * 0.42f).roundToInt().coerceIn(130, 360)
    val maxBuildLogHeightDp = (safeH * 0.30f).roundToInt().coerceIn(104, 260)
    val consolePanelHeightDp = (safeH * 0.22f).roundToInt().coerceIn(96, 180)

    return AdaptiveDisplaySpec(
        screenWidthDp = safeW,
        screenHeightDp = safeH,
        fontScale = safeFontScale,
        widthClass = widthClass,
        heightClass = heightClass,
        isNarrowPhone = isNarrowPhone,
        isCompactWidth = isCompactWidth,
        isCompactHeight = isCompactHeight,
        isLandscape = isLandscape,
        isLargeFontScale = isLargeFontScale,
        useNavigationRail = useNavigationRail,
        stackCompactControls = stackCompactControls,
        horizontalPaddingDp = horizontalPaddingDp,
        verticalPaddingDp = verticalPaddingDp,
        contentMaxWidthDp = contentMaxWidthDp,
        maxDialogHeightDp = maxDialogHeightDp,
        maxSheetListHeightDp = maxSheetListHeightDp,
        maxBuildLogHeightDp = maxBuildLogHeightDp,
        consolePanelHeightDp = consolePanelHeightDp
    )
}

val LocalAdaptiveDisplaySpec = staticCompositionLocalOf {
    classifyAdaptiveDisplaySpec(
        screenWidthDp = 412,
        screenHeightDp = 915,
        fontScale = 1f
    )
}

@Composable
fun rememberAdaptiveDisplaySpec(): AdaptiveDisplaySpec {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val widthDp = configuration.screenWidthDp
    val heightDp = configuration.screenHeightDp
    val fontScale = density.fontScale
    return remember(widthDp, heightDp, fontScale) {
        classifyAdaptiveDisplaySpec(
            screenWidthDp = widthDp,
            screenHeightDp = heightDp,
            fontScale = fontScale
        )
    }
}
