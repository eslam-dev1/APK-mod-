package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Token
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.ApiPricingCatalog
import com.example.apkgod.data.ApiUsageOverviewSnapshot
import com.example.apkgod.data.ApiUsageRegistry
import com.example.apkgod.data.MONITORED_USAGE_PROVIDERS
import com.example.apkgod.data.ProviderRateLimitConfig
import com.example.apkgod.data.ProviderType
import com.example.apkgod.data.ProviderUsageSnapshot
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
internal fun rememberLiveUsageSnapshot(): ApiUsageOverviewSnapshot {
    val tracker = ApiUsageRegistry.tracker
    val revision by tracker.revision.collectAsStateWithLifecycle()
    var clockTick by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val initialSnapshot = remember(revision, clockTick) {
        tracker.snapshot(clockTick.coerceAtLeast(System.currentTimeMillis()))
    }

    LaunchedEffect(initialSnapshot.autoRefreshEnabled, initialSnapshot.refreshIntervalSec) {
        if (!initialSnapshot.autoRefreshEnabled) return@LaunchedEffect
        val intervalMs = initialSnapshot.refreshIntervalSec.coerceIn(1, 10) * 1000L
        while (true) {
            delay(intervalMs)
            clockTick = System.currentTimeMillis()
        }
    }

    return initialSnapshot
}

@Composable
private fun providerAccentColor(provider: ProviderType): Color = when (provider) {
    ProviderType.GEMINI -> Color(0xFF3B82F6)
    ProviderType.GROQ -> Color(0xFFF97316)
    ProviderType.OPENROUTER -> Color(0xFF10B981)
    else -> MaterialTheme.colorScheme.primary
}

@Composable
private fun pulsingLiveAlpha(active: Boolean): Float {
    if (!active) return 0.55f
    val transition = rememberInfiniteTransition(label = "live_usage_pulse")
    val alpha by transition.animateFloat(
        initialValue = 1f,
        targetValue = 0.25f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 850),
            repeatMode = RepeatMode.Reverse
        ),
        label = "live_dot_alpha"
    )
    return alpha
}

/**
 * Compact live auto-refreshing strip shown inside the Settings hub.
 */
@Composable
internal fun SettingsHubLiveUsageStrip(
    onOpenMonitor: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke,
    modifier: Modifier = Modifier
) {
    val snapshot = rememberLiveUsageSnapshot()
    val accentPalette = LocalAppAccentPalette.current
    val liveDotAlpha = pulsingLiveAlpha(snapshot.autoRefreshEnabled)
    val hasWarning = snapshot.providers.any { it.isThrottled || it.isNearLimit }
    val statusColor = when {
        snapshot.providers.any { it.isThrottled } -> MaterialTheme.colorScheme.error
        hasWarning -> Color(0xFFF59E0B)
        snapshot.autoRefreshEnabled -> Color(0xFF10B981)
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    Surface(
        onClick = onOpenMonitor,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = modifier
            .fillMaxWidth()
            .testTag("settings_hub_live_usage_strip")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .alpha(liveDotAlpha)
                        .clip(CircleShape)
                        .background(statusColor)
                )
                Text(
                    text = if (snapshot.autoRefreshEnabled) {
                        "LIVE RATE · ${snapshot.refreshIntervalSec}s"
                    } else {
                        "USAGE MONITOR"
                    },
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = statusColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(
                    text = ApiPricingCatalog.formatUsd(snapshot.totalEstimatedCostUsd),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    fontFamily = FontFamily.Monospace,
                    color = accentPalette.primary,
                    maxLines = 1,
                    softWrap = false
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                    contentDescription = "Open Usage & Limits",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactMetricChip(
                    label = "RPM",
                    value = "${snapshot.liveRequestsPerMin}",
                    modifier = Modifier.weight(1f)
                )
                CompactMetricChip(
                    label = "TOK/S",
                    value = ApiPricingCatalog.formatRatePerSecond(snapshot.liveTokensPerSec),
                    modifier = Modifier.weight(1f)
                )
                CompactMetricChip(
                    label = "TOKENS",
                    value = ApiPricingCatalog.formatCompactTokens(snapshot.totalTokens),
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
private fun CompactMetricChip(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
            horizontalAlignment = Alignment.Start
        ) {
            Text(
                text = label,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                softWrap = false
            )
            Text(
                text = value,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
internal fun ApiUsageMonitorPage(
    activeModels: Map<ProviderType, String>,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val tracker = ApiUsageRegistry.tracker
    val snapshot = rememberLiveUsageSnapshot()
    var showResetDialog by remember { mutableStateOf(false) }

    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }
    val updatedLabel = remember(snapshot.sampledAtMs) {
        timeFormatter.format(Date(snapshot.sampledAtMs))
    }

    // 1. Auto-refresh & Limiter Control Card
    UsageLiveControlCard(
        snapshot = snapshot,
        updatedLabel = updatedLabel,
        onToggleAutoRefresh = { enabled ->
            tracker.setAutoRefresh(enabled, snapshot.refreshIntervalSec)
        },
        onChangeInterval = { seconds ->
            tracker.setAutoRefresh(true, seconds)
        },
        onManualRefresh = {
            tracker.forceRefreshTick()
        },
        onToggleEnforce = { enabled ->
            tracker.setEnforceRateLimits(enabled)
        },
        cardShadow = cardShadow,
        cardBorder = cardBorder
    )

    // 2. Overview KPI Cards
    UsageOverviewKpiGrid(
        snapshot = snapshot,
        cardShadow = cardShadow,
        cardBorder = cardBorder
    )

    // 3. Per-provider real-time monitors (Gemini, Groq, OpenRouter)
    snapshot.providers.forEach { providerSnapshot ->
        val effectiveModel = activeModels[providerSnapshot.provider]
            ?.takeIf { it.isNotBlank() }
            ?: providerSnapshot.lastModel
        ProviderUsageCard(
            data = providerSnapshot,
            activeModel = effectiveModel,
            enforceRateLimits = snapshot.enforceRateLimits,
            onUpdateConfig = { newConfig ->
                tracker.updateProviderConfig(providerSnapshot.provider, newConfig)
            },
            onResetConfig = {
                tracker.resetProviderConfig(providerSnapshot.provider)
            },
            cardShadow = cardShadow,
            cardBorder = cardBorder
        )
    }

    // 4. Interactive Cost Estimator
    CostEstimatorCard(
        activeModels = activeModels,
        cardShadow = cardShadow,
        cardBorder = cardBorder
    )

    // 5. Reset Usage Counters
    OutlinedButton(
        onClick = { showResetDialog = true },
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag("usage_reset_counters_btn")
    ) {
        Icon(
            imageVector = Icons.Default.DeleteSweep,
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = "Reset Usage Counters",
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }

    Text(
        text = "Cost estimates use reference USD per-1M token rates; OpenRouter :free models calculate at $0.00. Exact token counts are recorded when returned by provider APIs and estimated (~4 chars/token) during streaming.",
        fontSize = 11.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        lineHeight = 15.sp,
        modifier = Modifier.padding(horizontal = 4.dp)
    )

    if (showResetDialog) {
        AlertDialog(
            onDismissRequest = { showResetDialog = false },
            title = { Text("Reset Usage Counters?") },
            text = {
                Text("This clears recorded token totals, request history, cooldown timers, and cost estimates for Gemini, Groq, and OpenRouter. Your API keys and rate limits stay saved.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showResetDialog = false
                        tracker.clearUsageStats()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("usage_reset_confirm_btn")
                ) {
                    Text("Reset")
                }
            },
            dismissButton = {
                TextButton(onClick = { showResetDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun UsageLiveControlCard(
    snapshot: ApiUsageOverviewSnapshot,
    updatedLabel: String,
    onToggleAutoRefresh: (Boolean) -> Unit,
    onChangeInterval: (Int) -> Unit,
    onManualRefresh: () -> Unit,
    onToggleEnforce: (Boolean) -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val liveAlpha = pulsingLiveAlpha(snapshot.autoRefreshEnabled)
    val liveColor = if (snapshot.autoRefreshEnabled) Color(0xFF10B981) else MaterialTheme.colorScheme.onSurfaceVariant

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("usage_live_control_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = liveColor.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(7.dp)
                                    .alpha(liveAlpha)
                                    .clip(CircleShape)
                                    .background(liveColor)
                            )
                            Text(
                                text = if (snapshot.autoRefreshEnabled) "LIVE" else "PAUSED",
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = liveColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Text(
                        text = "Updated $updatedLabel",
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onManualRefresh,
                    modifier = Modifier.testTag("usage_manual_refresh_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Refresh,
                        contentDescription = "Refresh usage now",
                        tint = accentPalette.primary
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Auto-Refresh Rate",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (snapshot.autoRefreshEnabled) {
                            "Updating live every ${snapshot.refreshIntervalSec}s"
                        } else {
                            "Live auto-refresh paused"
                        },
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = snapshot.autoRefreshEnabled,
                    onCheckedChange = onToggleAutoRefresh,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = accentPalette.onPrimary,
                        checkedTrackColor = accentPalette.primary
                    ),
                    modifier = Modifier.testTag("usage_auto_refresh_switch")
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(1, 2, 5).forEach { seconds ->
                    val selected = snapshot.autoRefreshEnabled && snapshot.refreshIntervalSec == seconds
                    FilterChip(
                        selected = selected,
                        onClick = { onChangeInterval(seconds) },
                        label = {
                            Text(
                                text = "${seconds}s",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentPalette.primary.copy(alpha = 0.2f),
                            selectedLabelColor = accentPalette.primary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("usage_interval_${seconds}s")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Enforce Rate Limiter",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Blocks requests locally when RPM/TPM caps or cooldowns are active",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Switch(
                    checked = snapshot.enforceRateLimits,
                    onCheckedChange = onToggleEnforce,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = accentPalette.onPrimary,
                        checkedTrackColor = accentPalette.primary
                    ),
                    modifier = Modifier.testTag("usage_enforce_limiter_switch")
                )
            }
        }
    }
}

@Composable
private fun UsageOverviewKpiGrid(
    snapshot: ApiUsageOverviewSnapshot,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val items = listOf(
        UsageKpiData(
            title = "Live Rate",
            value = "${snapshot.liveRequestsPerMin} RPM",
            subtitle = "${ApiPricingCatalog.formatRatePerSecond(snapshot.liveTokensPerSec)} tok/s · ${ApiPricingCatalog.formatCompactTokens(snapshot.liveTokensPerMin.toLong())} TPM",
            icon = Icons.Default.Speed,
            tint = Color(0xFF10B981)
        ),
        UsageKpiData(
            title = "Total Tokens",
            value = ApiPricingCatalog.formatCompactTokens(snapshot.totalTokens),
            subtitle = "In ${ApiPricingCatalog.formatCompactTokens(snapshot.totalInputTokens)} · Out ${ApiPricingCatalog.formatCompactTokens(snapshot.totalOutputTokens)}",
            icon = Icons.Default.Token,
            tint = Color(0xFF3B82F6)
        ),
        UsageKpiData(
            title = "Est. Cost",
            value = ApiPricingCatalog.formatUsd(snapshot.totalEstimatedCostUsd),
            subtitle = "${ApiPricingCatalog.formatUsd(snapshot.totalProjectedMonthlyCostUsd)} / mo proj.",
            icon = Icons.Default.AttachMoney,
            tint = accentPalette.primary
        ),
        UsageKpiData(
            title = "Limit Hits",
            value = "${snapshot.totalRateLimitHits}",
            subtitle = "${snapshot.totalRequests} total reqs",
            icon = Icons.Default.WarningAmber,
            tint = if (snapshot.totalRateLimitHits > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
        )
    )

    BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
        val columns = when {
            maxWidth < 290.dp -> 1
            maxWidth >= 640.dp -> 4
            else -> 2
        }
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items.chunked(columns).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    rowItems.forEach { kpi ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = cardBorder,
                            shadowElevation = cardShadow,
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = kpi.icon,
                                        contentDescription = null,
                                        tint = kpi.tint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = kpi.title,
                                        fontSize = 11.5.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = kpi.value,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = kpi.subtitle,
                                    fontSize = 10.5.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                    repeat(columns - rowItems.size) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

private data class UsageKpiData(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color
)

@Composable
private fun ProviderUsageCard(
    data: ProviderUsageSnapshot,
    activeModel: String,
    enforceRateLimits: Boolean,
    onUpdateConfig: (ProviderRateLimitConfig) -> Unit,
    onResetConfig: () -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val providerColor = providerAccentColor(data.provider)
    val accentPalette = LocalAppAccentPalette.current
    var showLimitsEditor by rememberSaveable(data.provider.id) { mutableStateOf(false) }

    val statusText: String
    val statusColor: Color
    when {
        data.cooldownRemainingSec > 0 -> {
            statusText = "WAIT ${data.cooldownRemainingSec}s"
            statusColor = MaterialTheme.colorScheme.error
        }
        data.isThrottled -> {
            statusText = "CAPPED"
            statusColor = MaterialTheme.colorScheme.error
        }
        data.isNearLimit -> {
            statusText = "HIGH"
            statusColor = Color(0xFFF59E0B)
        }
        else -> {
            statusText = if (enforceRateLimits) "OK" else "OPEN"
            statusColor = Color(0xFF10B981)
        }
    }

    val displayedRate = remember(data.provider, activeModel) {
        ApiPricingCatalog.pricingFor(data.provider, activeModel)
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("usage_provider_card_${data.provider.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(providerColor)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = data.provider.displayName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = activeModel.removePrefix("models/"),
                        fontSize = 11.sp,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = statusColor.copy(alpha = 0.14f)
                ) {
                    Text(
                        text = statusText,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                    )
                }
            }

            // Live 60s sparkline bar chart
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "60s Token Throughput (5s buckets)",
                        fontSize = 10.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${ApiPricingCatalog.formatRatePerSecond(data.tokensPerSecond)} tok/s",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = providerColor,
                        maxLines = 1,
                        softWrap = false
                    )
                }
                LiveTokenSparkline(
                    buckets = data.recentFiveSecondBuckets,
                    barColor = if (data.isThrottled) MaterialTheme.colorScheme.error else providerColor,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(34.dp)
                )
            }

            // Progress bars: RPM, TPM, Budget
            UsageMeterRow(
                label = "RPM",
                valueText = "${data.requestsLastMinute} / ${data.rpmLimit}",
                fraction = data.rpmUtilization,
                color = if (data.rpmUtilization >= 1f) MaterialTheme.colorScheme.error else providerColor
            )
            UsageMeterRow(
                label = "TPM",
                valueText = "${ApiPricingCatalog.formatCompactTokens(data.tokensLastMinute.toLong())} / ${ApiPricingCatalog.formatCompactTokens(data.tpmLimit.toLong())}",
                fraction = data.tpmUtilization,
                color = if (data.tpmUtilization >= 1f) MaterialTheme.colorScheme.error else providerColor
            )
            UsageMeterRow(
                label = "Est. Budget",
                valueText = "${ApiPricingCatalog.formatUsd(data.estimatedCostUsd)} / ${ApiPricingCatalog.formatUsd(data.monthlyBudgetUsd)}",
                fraction = data.budgetUtilization,
                color = if (data.budgetUtilization >= 0.9f) MaterialTheme.colorScheme.error else accentPalette.primary
            )

            // Breakdown row
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val statsCols = if (maxWidth < 300.dp) 2 else 4
                val stats = listOf(
                    "In" to ApiPricingCatalog.formatCompactTokens(data.totalInputTokens),
                    "Out" to ApiPricingCatalog.formatCompactTokens(data.totalOutputTokens),
                    "Reqs" to "${data.totalRequests}",
                    "Latency" to if (data.lastLatencyMs > 0L) "${data.lastLatencyMs}ms" else "--"
                )
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    stats.chunked(statsCols).forEach { row ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            row.forEach { (label, value) ->
                                CompactMetricChip(
                                    label = label,
                                    value = value,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Pricing rate summary
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (displayedRate.isFreeTier) {
                        "Free Tier ($0.00 / 1M tokens)"
                    } else {
                        "Ref: $${displayedRate.inputUsdPerMillion} in · $${displayedRate.outputUsdPerMillion} out / 1M"
                    },
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (data.rateLimitHits > 0) {
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "${data.rateLimitHits}× 429",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            // Expandable rate-limit editor
            TextButton(
                onClick = { showLimitsEditor = !showLimitsEditor },
                contentPadding = PaddingValues(horizontal = 8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("usage_edit_limits_btn_${data.provider.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = providerColor,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = if (showLimitsEditor) "Hide Limits & Budget" else "Edit Limits & Budget",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = providerColor,
                    maxLines = 1,
                    softWrap = false,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Icon(
                    imageVector = if (showLimitsEditor) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = null,
                    tint = providerColor,
                    modifier = Modifier.size(18.dp)
                )
            }

            AnimatedVisibility(visible = showLimitsEditor) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LimitSliderRow(
                        label = "RPM Cap",
                        valueLabel = "${data.rpmLimit} req/min",
                        value = data.rpmLimit.toFloat(),
                        range = 5f..120f,
                        color = providerColor,
                        onValueChange = {
                            onUpdateConfig(
                                ProviderRateLimitConfig(
                                    rpmLimit = it.roundToInt(),
                                    tpmLimit = data.tpmLimit,
                                    monthlyBudgetUsd = data.monthlyBudgetUsd
                                )
                            )
                        }
                    )
                    LimitSliderRow(
                        label = "TPM Cap",
                        valueLabel = "${ApiPricingCatalog.formatCompactTokens(data.tpmLimit.toLong())} tok/min",
                        value = (data.tpmLimit / 1000f).coerceIn(2f, 500f),
                        range = 2f..500f,
                        color = providerColor,
                        onValueChange = {
                            onUpdateConfig(
                                ProviderRateLimitConfig(
                                    rpmLimit = data.rpmLimit,
                                    tpmLimit = (it.roundToInt() * 1000).coerceIn(2_000, 500_000),
                                    monthlyBudgetUsd = data.monthlyBudgetUsd
                                )
                            )
                        }
                    )
                    LimitSliderRow(
                        label = "Monthly Budget",
                        valueLabel = ApiPricingCatalog.formatUsd(data.monthlyBudgetUsd),
                        value = data.monthlyBudgetUsd.toFloat().coerceIn(1f, 50f),
                        range = 1f..50f,
                        color = accentPalette.primary,
                        onValueChange = {
                            onUpdateConfig(
                                ProviderRateLimitConfig(
                                    rpmLimit = data.rpmLimit,
                                    tpmLimit = data.tpmLimit,
                                    monthlyBudgetUsd = it.roundToInt().toDouble()
                                )
                            )
                        }
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onResetConfig,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text(
                                text = "Reset Defaults",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun UsageMeterRow(
    label: String,
    valueText: String,
    fraction: Float,
    color: Color
) {
    val animatedFraction by animateFloatAsState(
        targetValue = fraction.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 320),
        label = "usage_meter_$label"
    )
    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = valueText,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(animatedFraction)
                    .height(6.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(color)
            )
        }
    }
}

@Composable
private fun LiveTokenSparkline(
    buckets: List<Int>,
    barColor: Color,
    modifier: Modifier = Modifier
) {
    val trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f)
    val idleBarColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
    Canvas(modifier = modifier) {
        val count = buckets.size.coerceAtLeast(1)
        val maxVal = (buckets.maxOrNull() ?: 0).coerceAtLeast(100)
        val gapPx = 4.dp.toPx()
        val totalGap = gapPx * (count - 1)
        val barWidth = ((size.width - totalGap) / count).coerceAtLeast(2f)

        // Subtle baseline
        drawLine(
            color = trackColor,
            start = Offset(0f, size.height - 1f),
            end = Offset(size.width, size.height - 1f),
            strokeWidth = 1.dp.toPx(),
            cap = StrokeCap.Round
        )

        buckets.forEachIndexed { idx, value ->
            val left = idx * (barWidth + gapPx)
            val norm = if (value > 0) (value.toFloat() / maxVal.toFloat()).coerceIn(0.14f, 1f) else 0.08f
            val barHeight = (size.height - 2f) * norm
            val top = size.height - barHeight
            drawRoundRect(
                color = if (value > 0) barColor else idleBarColor,
                topLeft = Offset(left, top),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx())
            )
        }
    }
}

@Composable
private fun LimitSliderRow(
    label: String,
    valueLabel: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    color: Color,
    onValueChange: (Float) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = valueLabel,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                color = color,
                maxLines = 1,
                softWrap = false
            )
        }
        Slider(
            value = value.coerceIn(range.start, range.endInclusive),
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = color,
                activeTrackColor = color
            ),
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun CostEstimatorCard(
    activeModels: Map<ProviderType, String>,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    var selectedProvider by rememberSaveable { mutableStateOf(ProviderType.GEMINI) }
    var inputPerReq by rememberSaveable { mutableFloatStateOf(1500f) }
    var outputPerReq by rememberSaveable { mutableFloatStateOf(1200f) }
    var reqsPerDay by rememberSaveable { mutableFloatStateOf(40f) }

    val estimates = remember(activeModels, inputPerReq, outputPerReq, reqsPerDay) {
        MONITORED_USAGE_PROVIDERS.map { provider ->
            val model = activeModels[provider]?.takeIf { it.isNotBlank() } ?: provider.defaultModel
            ApiPricingCatalog.estimateWorkloadCost(
                provider = provider,
                model = model,
                inputTokensPerRequest = inputPerReq.roundToInt(),
                outputTokensPerRequest = outputPerReq.roundToInt(),
                requestsPerDay = reqsPerDay.roundToInt()
            )
        }
    }
    val selectedEstimate = estimates.firstOrNull { it.provider == selectedProvider } ?: estimates.first()

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("usage_cost_estimator_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Calculate,
                    contentDescription = null,
                    tint = accentPalette.primary,
                    modifier = Modifier.size(18.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Cost Estimator",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Project spend across Gemini, Groq & OpenRouter",
                        fontSize = 11.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MONITORED_USAGE_PROVIDERS.forEach { provider ->
                    val isSelected = selectedProvider == provider
                    val pColor = providerAccentColor(provider)
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedProvider = provider },
                        label = {
                            Text(
                                text = provider.displayName,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = pColor.copy(alpha = 0.2f),
                            selectedLabelColor = pColor
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("estimator_provider_${provider.id}")
                    )
                }
            }

            LimitSliderRow(
                label = "Input tokens / request",
                valueLabel = "${inputPerReq.roundToInt()}",
                value = inputPerReq,
                range = 200f..8000f,
                color = providerAccentColor(selectedProvider),
                onValueChange = { inputPerReq = it }
            )
            LimitSliderRow(
                label = "Output tokens / request",
                valueLabel = "${outputPerReq.roundToInt()}",
                value = outputPerReq,
                range = 200f..8000f,
                color = providerAccentColor(selectedProvider),
                onValueChange = { outputPerReq = it }
            )
            LimitSliderRow(
                label = "Requests / day",
                valueLabel = "${reqsPerDay.roundToInt()} req/day",
                value = reqsPerDay,
                range = 5f..500f,
                color = accentPalette.primary,
                onValueChange = { reqsPerDay = it }
            )

            // Selected summary strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactMetricChip(
                    label = "PER REQ",
                    value = ApiPricingCatalog.formatUsd(selectedEstimate.perRequestUsd),
                    modifier = Modifier.weight(1f)
                )
                CompactMetricChip(
                    label = "DAILY",
                    value = ApiPricingCatalog.formatUsd(selectedEstimate.dailyUsd),
                    modifier = Modifier.weight(1f)
                )
                CompactMetricChip(
                    label = "30 DAYS",
                    value = ApiPricingCatalog.formatUsd(selectedEstimate.monthlyUsd),
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            // Side-by-side 30d comparison
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "30-Day Provider Comparison",
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val maxMonthly = estimates.maxOfOrNull { it.monthlyUsd }?.takeIf { it > 0.0 } ?: 1.0
                estimates.forEach { est ->
                    val pColor = providerAccentColor(est.provider)
                    UsageMeterRow(
                        label = "${est.provider.displayName} (${if (est.pricingRate.isFreeTier) "Free" else est.model.substringAfterLast('/').take(18)})",
                        valueText = "${ApiPricingCatalog.formatUsd(est.monthlyUsd)}/mo",
                        fraction = if (est.monthlyUsd <= 0.0) 0.04f else (est.monthlyUsd / maxMonthly).toFloat(),
                        color = pColor
                    )
                }
            }
        }
    }
}
