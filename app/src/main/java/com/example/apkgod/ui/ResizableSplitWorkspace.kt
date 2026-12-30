package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DragHandle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.ViewAgenda
import androidx.compose.material.icons.filled.ViewColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import kotlin.math.abs
import kotlin.math.roundToInt

enum class SplitAxisMode(
    val id: String,
    val label: String
) {
    AUTO("auto", "Auto"),
    HORIZONTAL("horizontal", "Side by Side"),
    VERTICAL("vertical", "Top & Bottom");

    fun next(): SplitAxisMode = when (this) {
        AUTO -> HORIZONTAL
        HORIZONTAL -> VERTICAL
        VERTICAL -> AUTO
    }
}

object SplitWorkspaceMath {
    const val DEFAULT_RATIO = 0.5f
    const val MIN_RATIO = 0.22f
    const val MAX_RATIO = 0.78f
    private const val SNAP_CENTER_THRESHOLD = 0.025f

    fun clampRatio(ratio: Float): Float {
        if (!ratio.isFinite()) return DEFAULT_RATIO
        return ratio.coerceIn(MIN_RATIO, MAX_RATIO)
    }

    fun applyDragDelta(
        currentRatio: Float,
        deltaPx: Float,
        totalSizePx: Float,
        snapToCenter: Boolean = false
    ): Float {
        if (totalSizePx <= 1f || !deltaPx.isFinite()) return clampRatio(currentRatio)
        val raw = clampRatio(currentRatio + (deltaPx / totalSizePx))
        return if (snapToCenter && abs(raw - DEFAULT_RATIO) <= SNAP_CENTER_THRESHOLD) {
            DEFAULT_RATIO
        } else {
            raw
        }
    }

    fun resolveIsHorizontal(
        axisMode: SplitAxisMode,
        availableWidthDp: Float,
        availableHeightDp: Float
    ): Boolean = when (axisMode) {
        SplitAxisMode.HORIZONTAL -> availableWidthDp >= 380f
        SplitAxisMode.VERTICAL -> false
        SplitAxisMode.AUTO -> availableWidthDp >= 580f || (availableWidthDp > availableHeightDp * 1.15f && availableWidthDp >= 480f)
    }

    fun formatPercentPair(primaryRatio: Float): Pair<Int, Int> {
        val clamped = clampRatio(primaryRatio)
        val firstPct = (clamped * 100f).roundToInt().coerceIn(22, 78)
        return firstPct to (100 - firstPct)
    }
}

@Composable
fun ResizableSplitWorkspace(
    splitRatio: Float,
    isSwapped: Boolean,
    axisMode: SplitAxisMode,
    primaryLabel: String,
    secondaryLabel: String,
    onSplitRatioChange: (Float) -> Unit,
    onResetRatio: () -> Unit,
    onSwapPanes: () -> Unit,
    onCycleAxisMode: () -> Unit,
    onCloseSplit: () -> Unit,
    primaryPane: @Composable (Modifier) -> Unit,
    secondaryPane: @Composable (Modifier) -> Unit,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current
    val accentPalette = LocalAppAccentPalette.current
    val clampedRatio = SplitWorkspaceMath.clampRatio(splitRatio)
    var isDragging by remember { mutableStateOf(false) }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("split_workbench_container")
    ) {
        val availWidthDp = maxWidth
        val availHeightDp = maxHeight
        val isHorizontal = SplitWorkspaceMath.resolveIsHorizontal(
            axisMode = axisMode,
            availableWidthDp = availWidthDp.value,
            availableHeightDp = availHeightDp.value
        )
        val canToggleAxis = availWidthDp.value >= 380f
        val dividerThicknessDp = 48.dp
        val dividerThicknessPx = with(density) { dividerThicknessDp.toPx() }
        val totalAxisPx = with(density) {
            (if (isHorizontal) availWidthDp else availHeightDp).toPx()
        }
        val usableAxisPx = (totalAxisPx - dividerThicknessPx).coerceAtLeast(120f)
        val (firstPct, secondPct) = SplitWorkspaceMath.formatPercentPair(clampedRatio)
        val firstWeight = clampedRatio
        val secondWeight = (1f - clampedRatio).coerceAtLeast(SplitWorkspaceMath.MIN_RATIO)

        val renderFirst: @Composable (Modifier) -> Unit = if (isSwapped) secondaryPane else primaryPane
        val renderSecond: @Composable (Modifier) -> Unit = if (isSwapped) primaryPane else secondaryPane
        val firstLabel = if (isSwapped) secondaryLabel else primaryLabel
        val secondLabel = if (isSwapped) primaryLabel else secondaryLabel

        if (isHorizontal) {
            Row(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(firstWeight)
                        .fillMaxHeight()
                        .testTag(if (isSwapped) "split_preview_pane" else "split_primary_pane")
                ) {
                    renderFirst(Modifier.fillMaxSize())
                }

                HorizontalSplitHandleBar(
                    firstLabel = firstLabel,
                    secondLabel = secondLabel,
                    firstPct = firstPct,
                    secondPct = secondPct,
                    isDragging = isDragging,
                    canToggleAxis = canToggleAxis,
                    accentColor = accentPalette.primary,
                    usableAxisPx = usableAxisPx,
                    currentRatio = clampedRatio,
                    onDraggingChange = { isDragging = it },
                    onRatioDelta = { deltaPx ->
                        val next = SplitWorkspaceMath.applyDragDelta(
                            currentRatio = clampedRatio,
                            deltaPx = deltaPx,
                            totalSizePx = usableAxisPx
                        )
                        if ((next == SplitWorkspaceMath.MIN_RATIO || next == SplitWorkspaceMath.MAX_RATIO) &&
                            next != clampedRatio
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSplitRatioChange(next)
                    },
                    onResetRatio = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onResetRatio()
                    },
                    onSwapPanes = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSwapPanes()
                    },
                    onCycleAxisMode = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleAxisMode()
                    },
                    onCloseSplit = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCloseSplit()
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(secondWeight)
                        .fillMaxHeight()
                        .testTag(if (isSwapped) "split_primary_pane" else "split_preview_pane")
                ) {
                    renderSecond(Modifier.fillMaxSize())
                }
            }
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                Box(
                    modifier = Modifier
                        .weight(firstWeight)
                        .fillMaxWidth()
                        .testTag(if (isSwapped) "split_preview_pane" else "split_primary_pane")
                ) {
                    renderFirst(Modifier.fillMaxSize())
                }

                VerticalSplitHandleBar(
                    firstLabel = firstLabel,
                    secondLabel = secondLabel,
                    firstPct = firstPct,
                    secondPct = secondPct,
                    isDragging = isDragging,
                    canToggleAxis = canToggleAxis,
                    accentColor = accentPalette.primary,
                    currentRatio = clampedRatio,
                    onDraggingChange = { isDragging = it },
                    onRatioDelta = { deltaPx ->
                        val next = SplitWorkspaceMath.applyDragDelta(
                            currentRatio = clampedRatio,
                            deltaPx = deltaPx,
                            totalSizePx = usableAxisPx
                        )
                        if ((next == SplitWorkspaceMath.MIN_RATIO || next == SplitWorkspaceMath.MAX_RATIO) &&
                            next != clampedRatio
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        }
                        onSplitRatioChange(next)
                    },
                    onResetRatio = {
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onResetRatio()
                    },
                    onSwapPanes = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSwapPanes()
                    },
                    onCycleAxisMode = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleAxisMode()
                    },
                    onCloseSplit = {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCloseSplit()
                    }
                )

                Box(
                    modifier = Modifier
                        .weight(secondWeight)
                        .fillMaxWidth()
                        .testTag(if (isSwapped) "split_primary_pane" else "split_preview_pane")
                ) {
                    renderSecond(Modifier.fillMaxSize())
                }
            }
        }
    }
}

@Composable
private fun HorizontalSplitHandleBar(
    firstLabel: String,
    secondLabel: String,
    firstPct: Int,
    secondPct: Int,
    isDragging: Boolean,
    canToggleAxis: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    usableAxisPx: Float,
    currentRatio: Float,
    onDraggingChange: (Boolean) -> Unit,
    onRatioDelta: (Float) -> Unit,
    onResetRatio: () -> Unit,
    onSwapPanes: () -> Unit,
    onCycleAxisMode: () -> Unit,
    onCloseSplit: () -> Unit
) {
    val dragState = rememberDraggableState { delta ->
        if (usableAxisPx > 1f) onRatioDelta(delta)
    }
    Surface(
        color = if (isDragging) {
            accentColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isDragging) accentColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .width(48.dp)
            .fillMaxHeight()
            .draggable(
                state = dragState,
                orientation = Orientation.Horizontal,
                onDragStarted = { onDraggingChange(true) },
                onDragStopped = { onDraggingChange(false) }
            )
            .pointerInput(currentRatio) {
                detectTapGestures(onDoubleTap = { onResetRatio() })
            }
            .semantics {
                contentDescription = "Resize split panes ($firstLabel $firstPct%, $secondLabel $secondPct%). Drag horizontally or double-tap to reset."
            }
            .testTag("split_resize_handle")
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(vertical = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(
                    onClick = onCloseSplit,
                    modifier = Modifier.testTag("split_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Split Screen",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onSwapPanes,
                    modifier = Modifier.testTag("split_swap_panes_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Swap Split Panes",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
                if (canToggleAxis) {
                    IconButton(
                        onClick = onCycleAxisMode,
                        modifier = Modifier.testTag("split_axis_toggle_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ViewAgenda,
                            contentDescription = "Switch to Top and Bottom Split",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .width(4.dp)
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(
                            if (isDragging) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                        )
                )
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(6.dp))
                        .clickable { onResetRatio() }
                        .testTag("split_ratio_badge")
                ) {
                    Text(
                        text = "$firstPct\n$secondPct",
                        fontSize = 9.sp,
                        lineHeight = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        color = if (isDragging) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun VerticalSplitHandleBar(
    firstLabel: String,
    secondLabel: String,
    firstPct: Int,
    secondPct: Int,
    isDragging: Boolean,
    canToggleAxis: Boolean,
    accentColor: androidx.compose.ui.graphics.Color,
    currentRatio: Float,
    onDraggingChange: (Boolean) -> Unit,
    onRatioDelta: (Float) -> Unit,
    onResetRatio: () -> Unit,
    onSwapPanes: () -> Unit,
    onCycleAxisMode: () -> Unit,
    onCloseSplit: () -> Unit
) {
    val dragState = rememberDraggableState { delta ->
        onRatioDelta(delta)
    }
    Surface(
        color = if (isDragging) {
            accentColor.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = 1.dp,
            color = if (isDragging) accentColor.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .draggable(
                state = dragState,
                orientation = Orientation.Vertical,
                onDragStarted = { onDraggingChange(true) },
                onDragStopped = { onDraggingChange(false) }
            )
            .pointerInput(currentRatio) {
                detectTapGestures(onDoubleTap = { onResetRatio() })
            }
            .semantics {
                contentDescription = "Resize split panes ($firstLabel $firstPct%, $secondLabel $secondPct%). Drag vertically or double-tap to reset."
            }
            .testTag("split_resize_handle")
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 8.dp)
        ) {
            val isTightWidth = maxWidth < 380.dp
            Row(
                modifier = Modifier.fillMaxSize(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(999.dp))
                        .clickable { onResetRatio() }
                        .testTag("split_ratio_badge")
                ) {
                    Text(
                        text = if (isTightWidth) {
                            "$firstPct% / $secondPct%"
                        } else {
                            "$firstLabel $firstPct% · $secondLabel $secondPct%"
                        },
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.SemiBold,
                        color = if (isDragging) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .width(34.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                if (isDragging) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                            )
                    )
                    Icon(
                        imageVector = Icons.Default.DragHandle,
                        contentDescription = null,
                        tint = if (isDragging) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                        modifier = Modifier.size(16.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(
                        onClick = onSwapPanes,
                        modifier = Modifier.testTag("split_swap_panes_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapVert,
                            contentDescription = "Swap Top and Bottom Panes",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    if (canToggleAxis) {
                        IconButton(
                            onClick = onCycleAxisMode,
                            modifier = Modifier.testTag("split_axis_toggle_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ViewColumn,
                                contentDescription = "Switch to Side by Side Split",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onCloseSplit,
                        modifier = Modifier.testTag("split_close_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close Split Screen",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}
