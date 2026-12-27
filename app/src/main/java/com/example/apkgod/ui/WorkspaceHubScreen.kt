package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.Memory
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.ApiUsageRegistry
import com.example.apkgod.data.PromptTemplateCatalog
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel

@Composable
fun WorkspaceHubScreen(
    viewModel: MainViewModel,
    onOpenTemplates: () -> Unit,
    onOpenStudio: () -> Unit,
    onOpenOfflineModels: () -> Unit,
    onOpenTerminal: () -> Unit,
    onOpenBuildDialog: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenComposeGenerator: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val customTemplates by viewModel.customPromptTemplates.collectAsStateWithLifecycle()
    val favoriteTemplateIds by viewModel.favoriteTemplateIds.collectAsStateWithLifecycle()
    val loadedModelName by viewModel.loadedLocalModelName.collectAsStateWithLifecycle()
    val isLocalModelLoaded by viewModel.isLocalModelLoaded.collectAsStateWithLifecycle()
    val localModels by viewModel.localModels.collectAsStateWithLifecycle()
    val localTokensPerSec by viewModel.localTokensPerSec.collectAsStateWithLifecycle()
    val totalErrors by viewModel.totalErrorCount.collectAsStateWithLifecycle()
    val compilationStatus by viewModel.compilationStatus.collectAsStateWithLifecycle()
    val projectFiles by viewModel.projectFiles.collectAsStateWithLifecycle()
    val usageRevision by ApiUsageRegistry.tracker.revision.collectAsStateWithLifecycle()
    val usageSummary = remember(usageRevision) { ApiUsageRegistry.tracker.snapshot() }

    val consoleErrorCount = totalErrors + compilationStatus.errorCount
    val totalTemplatesCount = PromptTemplateCatalog.builtInTemplates.size + customTemplates.size
    val featuredStarters = remember(customTemplates) {
        (customTemplates + PromptTemplateCatalog.builtInTemplates).filter { it.isFeatured }.take(3)
    }

    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val cardBorder = if (isLightMode) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f))
    }
    val cardShadow = if (isLightMode) 4.dp else 0.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 660.dp
        val isCompact = maxWidth < 360.dp
        val padH = if (isCompact) 12.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = padH, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Workspace Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.dp,
                    accentPalette.primary.copy(alpha = if (isLightMode) 0.28f else 0.35f)
                ),
                shadowElevation = if (isLightMode) 6.dp else 0.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accentPalette.primary.copy(alpha = if (isLightMode) 0.14f else 0.18f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accentPalette.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Widgets,
                                    contentDescription = "Workspace Hub",
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Workspace Hub",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Templates, AI Studio, offline GGUF & LiteRT-LM models, and build tools in one place.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HubMiniMetric(
                                label = "Workspace",
                                value = "${projectFiles.size} files",
                                modifier = Modifier.weight(1f)
                            )
                            HubMiniMetric(
                                label = "Local AI",
                                value = if (isLocalModelLoaded) {
                                    localTokensPerSec?.let { String.format("%.1f t/s", it) } ?: "Loaded"
                                } else {
                                    "${localModels.size} local"
                                },
                                modifier = Modifier.weight(1f)
                            )
                            HubMiniMetric(
                                label = "Issues",
                                value = if (consoleErrorCount == 0) "Clean" else "$consoleErrorCount err",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Core Tools Grid (Responsive 1 or 2 columns)
            val toolCards = listOf(
                HubToolSpec(
                    id = "compose_gen",
                    title = "AI Compose Generator",
                    subtitle = "Describe an app idea to scaffold Kotlin screens, ViewModel, Theme & Gradle files.",
                    badgeText = "Compose M3",
                    icon = Icons.Default.AutoAwesome,
                    tint = Color(0xFF7F52FF),
                    testTag = "hub_card_compose_gen",
                    onClick = onOpenComposeGenerator
                ),
                HubToolSpec(
                    id = "templates",
                    title = "Prompt Templates",
                    subtitle = "Launch curated e-commerce, chatbot, dashboard & utility starters.",
                    badgeText = "$totalTemplatesCount templates · ${favoriteTemplateIds.size} saved",
                    icon = Icons.Default.AutoAwesome,
                    tint = Color(0xFFF59E0B),
                    testTag = "hub_card_templates",
                    onClick = onOpenTemplates
                ),
                HubToolSpec(
                    id = "studio",
                    title = "Icon & Splash Studio",
                    subtitle = "Generate adaptive icons and splash artwork via AI or local Hugging Face models.",
                    badgeText = "Design Assets",
                    icon = Icons.Default.Brush,
                    tint = Color(0xFFEC4899),
                    testTag = "hub_card_studio",
                    onClick = onOpenStudio
                ),
                HubToolSpec(
                    id = "models",
                    title = "Offline LLM Models",
                    subtitle = "Download, import, validate, and run quantized GGUF & LiteRT-LM models on device.",
                    badgeText = if (isLocalModelLoaded) {
                        "Active: ${loadedModelName ?: "Local"}"
                    } else {
                        "${localModels.size} stored"
                    },
                    icon = Icons.Default.Memory,
                    tint = Color(0xFF3B82F6),
                    testTag = "hub_card_models",
                    onClick = onOpenOfflineModels
                ),
                HubToolSpec(
                    id = "terminal",
                    title = "Terminal & Build Logs",
                    subtitle = "Inspect runtime console, Gradle output, diagnostics, and run APK builds.",
                    badgeText = if (consoleErrorCount > 0) "$consoleErrorCount errors" else "Ready",
                    badgeIsAlert = consoleErrorCount > 0,
                    icon = Icons.Default.Terminal,
                    tint = Color(0xFF10B981),
                    testTag = "hub_card_terminal",
                    onClick = onOpenTerminal
                )
            )

            if (isWide) {
                toolCards.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { spec ->
                            HubToolCard(
                                spec = spec,
                                cardBorder = cardBorder,
                                cardShadow = cardShadow,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            } else {
                toolCards.forEach { spec ->
                    HubToolCard(
                        spec = spec,
                        cardBorder = cardBorder,
                        cardShadow = cardShadow,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            // Quick-Start Featured Templates Strip
            if (featuredStarters.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "One-Tap Starters",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Surface(
                            onClick = onOpenTemplates,
                            shape = CircleShape,
                            color = Color.Transparent,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Browse all",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = accentPalette.primary
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Browse all templates",
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        featuredStarters.forEach { starter ->
                            Surface(
                                onClick = { viewModel.launchPromptTemplate(starter, autoSend = true) },
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = cardBorder,
                                shadowElevation = cardShadow,
                                modifier = Modifier
                                    .width(210.dp)
                                    .heightIn(min = 48.dp)
                                    .testTag("hub_quick_starter_${starter.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = starter.category.label.uppercase(),
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = accentPalette.primary
                                    )
                                    Text(
                                        text = starter.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.PlayArrow,
                                            contentDescription = null,
                                            tint = accentPalette.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = "Quick Start",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentPalette.primary
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Build & Provider Actions Footer Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    onClick = onOpenBuildDialog,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = cardBorder,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("hub_build_apk_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Android,
                            contentDescription = "Build APK",
                            tint = Color(0xFF10B981),
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "Build APK",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = "Package or export",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }

                Surface(
                    onClick = onOpenSettings,
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = cardBorder,
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 56.dp)
                        .testTag("hub_api_settings_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "API Monitor & Keys",
                            tint = accentPalette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Column {
                            Text(
                                text = "API & Keys",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Text(
                                text = "${usageSummary.totalRequests} req total",
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

private data class HubToolSpec(
    val id: String,
    val title: String,
    val subtitle: String,
    val badgeText: String,
    val badgeIsAlert: Boolean = false,
    val icon: ImageVector,
    val tint: Color,
    val testTag: String,
    val onClick: () -> Unit
)

@Composable
private fun HubMiniMetric(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = label,
                fontSize = 10.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
            Text(
                text = value,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun HubToolCard(
    spec: HubToolSpec,
    cardBorder: BorderStroke,
    cardShadow: Dp,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = spec.onClick,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = modifier
            .heightIn(min = 48.dp)
            .testTag(spec.testTag)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(13.dp))
                    .background(spec.tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = spec.icon,
                    contentDescription = spec.title,
                    tint = spec.tint,
                    modifier = Modifier.size(22.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = spec.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (spec.badgeIsAlert) {
                            MaterialTheme.colorScheme.errorContainer
                        } else {
                            spec.tint.copy(alpha = 0.14f)
                        }
                    ) {
                        Text(
                            text = spec.badgeText,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (spec.badgeIsAlert) {
                                MaterialTheme.colorScheme.onErrorContainer
                            } else {
                                spec.tint
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                        )
                    }
                }
                Text(
                    text = spec.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                contentDescription = "Open ${spec.title}",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}
