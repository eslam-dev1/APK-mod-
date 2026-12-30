package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.apkgod.data.ComposeArchitectureStyle
import com.example.apkgod.data.ComposeCodeGeneratorEngine
import com.example.apkgod.data.ComposeFeatureModule
import com.example.apkgod.data.ComposeGenUiState
import com.example.apkgod.data.ModelDiscoveryService
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ComposeGeneratorScreen(
    viewModel: MainViewModel,
    onOpenSettings: () -> Unit,
    onOpenPreview: () -> Unit,
    modifier: Modifier = Modifier
) {
    val controller = viewModel.composeGeneratorController
    val uiState by controller.uiState.collectAsStateWithLifecycle()
    val ideaInput by controller.ideaInput.collectAsStateWithLifecycle()
    val appNameInput by controller.appNameInput.collectAsStateWithLifecycle()
    val packageNameInput by controller.packageNameInput.collectAsStateWithLifecycle()
    val selectedArchitecture by controller.selectedArchitecture.collectAsStateWithLifecycle()
    val selectedFeatures by controller.selectedFeatures.collectAsStateWithLifecycle()
    val selectedFilePath by controller.selectedFilePath.collectAsStateWithLifecycle()
    val refinementInput by controller.refinementInput.collectAsStateWithLifecycle()

    val selectedProvider by viewModel.selectedProvider.collectAsStateWithLifecycle()
    val selectedModel by viewModel.selectedModel.collectAsStateWithLifecycle()
    val aiSettings by viewModel.aiSettings.collectAsStateWithLifecycle()

    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f
    val adaptiveSurface = MaterialTheme.colorScheme.surface
    val adaptiveOnSurface = MaterialTheme.colorScheme.onSurface
    val adaptiveSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val adaptiveOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant
    val adaptiveOutline = MaterialTheme.colorScheme.outline
    val adaptivePrimary = MaterialTheme.colorScheme.primary
    val editorColorScheme = remember(
        aiSettings.editorTheme,
        isLightMode,
        adaptiveSurface,
        adaptiveOnSurface,
        adaptiveSurfaceVariant,
        adaptiveOnSurfaceVariant,
        adaptiveOutline,
        adaptivePrimary
    ) {
        resolveEditorColorScheme(
            theme = aiSettings.editorTheme,
            isAppDark = !isLightMode,
            adaptiveSurface = adaptiveSurface,
            adaptiveOnSurface = adaptiveOnSurface,
            adaptiveSurfaceVariant = adaptiveSurfaceVariant,
            adaptiveOnSurfaceVariant = adaptiveOnSurfaceVariant,
            adaptiveOutline = adaptiveOutline,
            adaptivePrimary = adaptivePrimary
        )
    }
    val haptic = LocalHapticFeedback.current
    val scrollState = rememberScrollState()
    var showConfigOptions by remember { mutableStateOf(true) }

    val cardBorder = BorderStroke(
        1.dp,
        MaterialTheme.colorScheme.outline.copy(alpha = if (isLightMode) 0.7f else 0.9f)
    )
    val cardShadow = if (isLightMode) 4.dp else 0.dp
    val isGenerating = uiState is ComposeGenUiState.Generating

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("compose_generator_screen")
    ) {
        val isCompact = maxWidth < 360.dp
        val isWideConfig = maxWidth >= 560.dp
        val padH = if (isCompact) 12.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = padH, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Banner
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = if (isLightMode) 0.3f else 0.4f)),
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
                                    Color(0xFF7F52FF).copy(alpha = if (isLightMode) 0.14f else 0.2f),
                                    accentPalette.primary.copy(alpha = if (isLightMode) 0.12f else 0.16f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color(0xFF7F52FF).copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = stringResource(R.string.compose_gen_title),
                                    tint = Color(0xFF7F52FF),
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(R.string.compose_gen_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = stringResource(R.string.compose_gen_subtitle),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(accentPalette.primary)
                                    )
                                    Text(
                                        text = "${selectedProvider.displayName} · ${ModelDiscoveryService.formatModelDisplayName(selectedModel)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Starter Ideas Strip
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = stringResource(R.string.compose_gen_presets_label),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 2.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComposeCodeGeneratorEngine.presets.forEach { preset ->
                        Surface(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                controller.applyPreset(preset)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = cardBorder,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("compose_gen_preset_${preset.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Architecture,
                                    contentDescription = null,
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = preset.title,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Prompt Composer & Config Card
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = cardBorder,
                shadowElevation = cardShadow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedTextField(
                        value = ideaInput,
                        onValueChange = controller::updateIdea,
                        enabled = !isGenerating,
                        label = { Text(stringResource(R.string.compose_gen_idea_label)) },
                        placeholder = { Text(stringResource(R.string.compose_gen_idea_placeholder)) },
                        minLines = 3,
                        maxLines = 6,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = accentPalette.primary,
                            focusedLabelColor = accentPalette.primary,
                            cursorColor = accentPalette.primary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compose_gen_idea_input")
                    )

                    // Collapsible Configuration Header
                    Surface(
                        onClick = { showConfigOptions = !showConfigOptions },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("compose_gen_toggle_config_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = accentPalette.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Project Config · ${selectedArchitecture.label} · ${selectedFeatures.size} modules",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Icon(
                                imageVector = if (showConfigOptions) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = if (showConfigOptions) "Collapse config" else "Expand config",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    AnimatedVisibility(visible = showConfigOptions) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (isWideConfig) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    OutlinedTextField(
                                        value = appNameInput,
                                        onValueChange = controller::updateAppName,
                                        enabled = !isGenerating,
                                        singleLine = true,
                                        label = { Text(stringResource(R.string.compose_gen_app_name_label)) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("compose_gen_app_name_input")
                                    )
                                    OutlinedTextField(
                                        value = packageNameInput,
                                        onValueChange = controller::updatePackageName,
                                        enabled = !isGenerating,
                                        singleLine = true,
                                        label = { Text(stringResource(R.string.compose_gen_package_label)) },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1.3f)
                                            .testTag("compose_gen_package_input")
                                    )
                                }
                            } else {
                                OutlinedTextField(
                                    value = appNameInput,
                                    onValueChange = controller::updateAppName,
                                    enabled = !isGenerating,
                                    singleLine = true,
                                    label = { Text(stringResource(R.string.compose_gen_app_name_label)) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("compose_gen_app_name_input")
                                )
                                OutlinedTextField(
                                    value = packageNameInput,
                                    onValueChange = controller::updatePackageName,
                                    enabled = !isGenerating,
                                    singleLine = true,
                                    label = { Text(stringResource(R.string.compose_gen_package_label)) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("compose_gen_package_input")
                                )
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.compose_gen_architecture_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ComposeArchitectureStyle.entries.forEach { arch ->
                                        val isSelected = selectedArchitecture == arch
                                        Surface(
                                            onClick = {
                                                if (!isGenerating) {
                                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                    controller.selectArchitecture(arch)
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (isSelected) {
                                                accentPalette.primary.copy(alpha = 0.16f)
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                            },
                                            border = BorderStroke(
                                                1.dp,
                                                if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .heightIn(min = 52.dp)
                                                .testTag("compose_gen_arch_${arch.id}")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(2.dp),
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Text(
                                                    text = arch.label,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                    color = if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = arch.shortDescription,
                                                    fontSize = 10.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = stringResource(R.string.compose_gen_features_label),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    ComposeFeatureModule.entries.forEach { feature ->
                                        val selected = selectedFeatures.contains(feature)
                                        FilterChip(
                                            selected = selected,
                                            onClick = {
                                                if (!isGenerating) {
                                                    controller.toggleFeature(feature)
                                                }
                                            },
                                            label = {
                                                Text(
                                                    text = feature.label,
                                                    fontSize = 12.sp,
                                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                                                )
                                            },
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = accentPalette.primary.copy(alpha = 0.18f),
                                                selectedLabelColor = accentPalette.primary
                                            ),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("compose_gen_feature_${feature.id}")
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Primary Generate / Cancel Action Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                controller.generate()
                            },
                            enabled = !isGenerating && ideaInput.isNotBlank(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accentPalette.primary,
                                contentColor = accentPalette.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(1f)
                                .heightIn(min = 50.dp)
                                .testTag("compose_gen_generate_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(R.string.compose_gen_button_generate),
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }

                        if (isGenerating) {
                            OutlinedButton(
                                onClick = { controller.cancelGeneration() },
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                modifier = Modifier
                                    .heightIn(min = 50.dp)
                                    .testTag("compose_gen_cancel_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(R.string.compose_gen_button_cancel),
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = stringResource(R.string.compose_gen_button_cancel),
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // State-specific Content Section
            when (val state = uiState) {
                is ComposeGenUiState.Idle -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compose_gen_empty_state")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(18.dp))
                                    .background(accentPalette.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Code,
                                    contentDescription = null,
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Text(
                                text = stringResource(R.string.compose_gen_empty_title),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.compose_gen_empty_body),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                is ComposeGenUiState.Generating -> {
                    val targetFraction = (state.progressPercent.coerceIn(1, 100)) / 100f
                    val animatedProgress by animateFloatAsState(
                        targetValue = targetFraction,
                        animationSpec = tween(durationMillis = 220),
                        label = "compose_gen_real_progress"
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compose_gen_loading_state")
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = state.stageLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "${state.progressPercent.coerceIn(1, 100)}%",
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    color = accentPalette.primary,
                                    modifier = Modifier.testTag("compose_gen_progress_percent")
                                )
                            }
                            LinearProgressIndicator(
                                progress = { animatedProgress },
                                color = accentPalette.primary,
                                trackColor = accentPalette.primary.copy(alpha = 0.16f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .testTag("compose_gen_progress_bar")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = if (state.receivedChars > 0) {
                                        "${com.example.apkgod.data.AiProgressCalculator.formatBytes(state.receivedChars)} · ~${state.estimatedTokens} tok"
                                    } else {
                                        "Waiting for response…"
                                    },
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "${state.elapsedSeconds}s",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    fontFamily = FontFamily.Monospace,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (state.partialPreview.isNotBlank()) {
                                val streamLines = remember(state.partialPreview) {
                                    state.partialPreview.lines().takeLast(6)
                                }
                                val streamCode = remember(streamLines) {
                                    streamLines.joinToString("\n")
                                }
                                val streamHighlighted = remember(streamCode, editorColorScheme) {
                                    CodeSyntaxHighlighter.highlight(
                                        raw = streamCode,
                                        filePath = "MainActivity.kt",
                                        isDark = editorColorScheme.isDark,
                                        palette = editorColorScheme.syntaxPalette
                                    )
                                }
                                val totalLinesSoFar = remember(state.partialPreview) {
                                    state.partialPreview.lines().size.coerceAtLeast(streamLines.size)
                                }
                                val streamLineNumbers = remember(totalLinesSoFar, streamLines.size) {
                                    val startLine = (totalLinesSoFar - streamLines.size + 1).coerceAtLeast(1)
                                    (startLine..totalLinesSoFar).joinToString("\n")
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = editorColorScheme.editorBackground,
                                    border = BorderStroke(1.dp, editorColorScheme.gutterDivider),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(IntrinsicSize.Min)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .widthIn(min = 32.dp)
                                                .fillMaxHeight()
                                                .background(editorColorScheme.gutterBackground)
                                                .padding(horizontal = 6.dp, vertical = 10.dp),
                                            contentAlignment = Alignment.TopEnd
                                        ) {
                                            Text(
                                                text = streamLineNumbers,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                                color = editorColorScheme.gutterText,
                                                textAlign = TextAlign.End,
                                                softWrap = false
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .width(1.dp)
                                                .fillMaxHeight()
                                                .background(editorColorScheme.gutterDivider)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .horizontalScroll(rememberScrollState())
                                                .padding(10.dp)
                                        ) {
                                            Text(
                                                text = streamHighlighted,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = 11.sp,
                                                lineHeight = 16.sp,
                                                color = editorColorScheme.editorText,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                is ComposeGenUiState.Error -> {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = if (isLightMode) 0.55f else 0.45f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compose_gen_error_state")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ErrorOutline,
                                    contentDescription = "Generation error",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = "Generation Failed",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onErrorContainer
                                )
                            }
                            Text(
                                text = state.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (state.isMissingApiKey) {
                                    Button(
                                        onClick = onOpenSettings,
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.error,
                                            contentColor = MaterialTheme.colorScheme.onError
                                        ),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .heightIn(min = 48.dp)
                                            .testTag("compose_gen_open_settings_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Settings,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(stringResource(R.string.compose_gen_button_settings))
                                    }
                                }
                                OutlinedButton(
                                    onClick = { controller.generate() },
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("compose_gen_retry_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Refresh,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(R.string.compose_gen_button_retry),
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }

                is ComposeGenUiState.Success -> {
                    ComposeStructureResultCard(
                        structure = state.structure,
                        selectedFilePath = selectedFilePath,
                        providerName = state.providerName,
                        durationSeconds = state.durationSeconds,
                        appliedToWorkspace = state.appliedToWorkspace,
                        editorColorScheme = editorColorScheme,
                        onSelectFile = controller::selectFile,
                        onApplyToWorkspace = { controller.applyToWorkspace(openCodeAfter = false) },
                        onOpenSelectedFileInCode = { controller.openSelectedFileInCode() },
                        onOpenPreview = onOpenPreview,
                        onCopyToast = { msg -> viewModel.showToast(msg) }
                    )

                    // Iterative Refinement Card
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = cardBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("compose_gen_refine_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Iterate & Refine",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            if (state.structure.suggestions.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    state.structure.suggestions.forEachIndexed { idx, suggestion ->
                                        Surface(
                                            onClick = { controller.generate(refinementOverride = suggestion) },
                                            shape = RoundedCornerShape(12.dp),
                                            color = accentPalette.primary.copy(alpha = 0.12f),
                                            border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.3f)),
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("compose_gen_suggestion_$idx")
                                        ) {
                                            Box(
                                                contentAlignment = Alignment.Center,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = suggestion,
                                                    fontSize = 12.sp,
                                                    fontWeight = FontWeight.Medium,
                                                    color = accentPalette.primary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = refinementInput,
                                    onValueChange = controller::updateRefinementInput,
                                    singleLine = true,
                                    placeholder = { Text(stringResource(R.string.compose_gen_refine_placeholder)) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("compose_gen_refine_input")
                                )
                                IconButton(
                                    onClick = {
                                        if (refinementInput.isNotBlank()) {
                                            controller.generate(refinementOverride = refinementInput)
                                        }
                                    },
                                    enabled = refinementInput.isNotBlank(),
                                    modifier = Modifier
                                        .background(
                                            color = if (refinementInput.isNotBlank()) {
                                                accentPalette.primary
                                            } else {
                                                MaterialTheme.colorScheme.surfaceVariant
                                            },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        .testTag("compose_gen_refine_send_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = stringResource(R.string.compose_gen_refine_action),
                                        tint = if (refinementInput.isNotBlank()) {
                                            accentPalette.onPrimary
                                        } else {
                                            MaterialTheme.colorScheme.onSurfaceVariant
                                        },
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}
