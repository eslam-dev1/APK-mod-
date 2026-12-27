package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/**
 * Reusable container-aware responsive layout wrapper.
 *
 * Measures actual available container bounds with [BoxWithConstraints] (supporting multi-window,
 * foldables, and panes adjacent to a NavigationRail), updates [LocalAdaptiveDisplaySpec] for child
 * composables, and optionally enforces safe-drawing/IME insets, centered max-width framing,
 * responsive padding, and vertical scrolling.
 */
@Composable
fun ResponsiveLayoutWrapper(
    modifier: Modifier = Modifier,
    applySafeDrawingInsets: Boolean = false,
    applyImePadding: Boolean = false,
    constrainMaxWidth: Boolean = false,
    applyAdaptivePadding: Boolean = false,
    scrollable: Boolean = false,
    contentAlignment: Alignment = Alignment.TopCenter,
    content: @Composable BoxWithConstraintsScope.(AdaptiveDisplaySpec) -> Unit
) {
    val configuration = LocalConfiguration.current
    val density = LocalDensity.current
    val parentSpec = LocalAdaptiveDisplaySpec.current

    val rootModifier = modifier
        .let { if (applySafeDrawingInsets) it.safeDrawingPadding() else it }
        .let { if (applyImePadding) it.imePadding() else it }

    BoxWithConstraints(
        modifier = rootModifier,
        contentAlignment = contentAlignment
    ) {
        val boxWithConstraintsScope = this
        val measuredWidthDp = if (maxWidth != Dp.Infinity) {
            maxWidth.value.roundToInt().coerceAtLeast(240)
        } else {
            configuration.screenWidthDp
        }
        val measuredHeightDp = if (maxHeight != Dp.Infinity) {
            maxHeight.value.roundToInt().coerceAtLeast(240)
        } else {
            configuration.screenHeightDp
        }
        val fontScale = density.fontScale

        val containerSpec = remember(measuredWidthDp, measuredHeightDp, fontScale, parentSpec.useNavigationRail) {
            classifyAdaptiveDisplaySpec(
                screenWidthDp = measuredWidthDp,
                screenHeightDp = measuredHeightDp,
                fontScale = fontScale
            )
        }

        val innerModifier = Modifier
            .let { if (constrainMaxWidth) it.widthIn(max = containerSpec.contentMaxWidthDp.dp) else it }
            .let { if (scrollable) it.verticalScroll(rememberScrollState()) else it }
            .let {
                if (applyAdaptivePadding) {
                    it.padding(
                        horizontal = containerSpec.horizontalPadding,
                        vertical = containerSpec.verticalPadding
                    )
                } else {
                    it
                }
            }

        CompositionLocalProvider(LocalAdaptiveDisplaySpec provides containerSpec) {
            if (constrainMaxWidth || applyAdaptivePadding || scrollable) {
                Box(
                    modifier = innerModifier,
                    contentAlignment = contentAlignment
                ) {
                    boxWithConstraintsScope.content(containerSpec)
                }
            } else {
                boxWithConstraintsScope.content(containerSpec)
            }
        }
    }
}

/**
 * Reusable two-item adaptive row/column wrapper that automatically switches from a horizontal
 * [Row] to a vertically stacked [Column] on narrow widths or large accessibility font scales.
 */
@Composable
fun ResponsiveAdaptiveRowColumn(
    modifier: Modifier = Modifier,
    shouldStack: Boolean = LocalAdaptiveDisplaySpec.current.stackCompactControls,
    spacing: Dp = LocalAdaptiveDisplaySpec.current.spacingSm,
    firstWeight: Float = 1f,
    secondWeight: Float = 1f,
    verticalAlignment: Alignment.Vertical = Alignment.CenterVertically,
    first: @Composable (Modifier) -> Unit,
    second: @Composable (Modifier) -> Unit
) {
    if (shouldStack) {
        Column(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(spacing)
        ) {
            first(Modifier.fillMaxWidth())
            second(Modifier.fillMaxWidth())
        }
    } else {
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(spacing),
            verticalAlignment = verticalAlignment
        ) {
            first(Modifier.weight(firstWeight))
            second(Modifier.weight(secondWeight))
        }
    }
}

/**
 * Reusable flow-wrapping action row that automatically wraps buttons/chips cleanly onto
 * additional lines on compact displays without horizontal clipping.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ResponsiveFlowActionRow(
    modifier: Modifier = Modifier,
    horizontalAlignment: Alignment.Horizontal = Alignment.End,
    horizontalSpacing: Dp = LocalAdaptiveDisplaySpec.current.spacingSm,
    verticalSpacing: Dp = LocalAdaptiveDisplaySpec.current.spacingSm,
    content: @Composable FlowRowScope.() -> Unit
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(horizontalSpacing, horizontalAlignment),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
        content = content
    )
}

/**
 * Reusable dialog surface wrapper bounded cleanly by system bars, IME keyboard height,
 * responsive horizontal margins, and landscape-safe maximum dialog height.
 */
@Composable
fun ResponsiveDialogSurface(
    modifier: Modifier = Modifier,
    maxWidth: Dp = 580.dp,
    shape: RoundedCornerShape = RoundedCornerShape(20.dp),
    content: @Composable (AdaptiveDisplaySpec) -> Unit
) {
    val adaptiveSpec = LocalAdaptiveDisplaySpec.current
    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        tonalElevation = 6.dp,
        modifier = modifier
            .systemBarsPadding()
            .imePadding()
            .padding(
                horizontal = if (adaptiveSpec.isNarrowPhone) 8.dp else 12.dp,
                vertical = 8.dp
            )
            .fillMaxWidth()
            .widthIn(max = maxWidth)
            .heightIn(max = adaptiveSpec.maxDialogHeightDp.dp)
    ) {
        content(adaptiveSpec)
    }
}
