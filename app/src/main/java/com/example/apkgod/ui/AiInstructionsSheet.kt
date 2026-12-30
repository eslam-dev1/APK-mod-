package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.ui.theme.LocalAppAccentPalette

internal data class AiInstructionPreset(
    val id: String,
    val label: String,
    val ruleText: String
)

internal object AiInstructionPresets {
    val shared: List<AiInstructionPreset> = listOf(
        AiInstructionPreset(
            id = "minimal_modern",
            label = "Modern Minimal UI",
            ruleText = "Use a refined, clean minimal layout with generous spacing, crisp visual hierarchy, and high-contrast typography."
        ),
        AiInstructionPreset(
            id = "dark_glass",
            label = "Dark Glassmorphism",
            ruleText = "Prefer a rich dark slate surface palette with subtle translucent cards, crisp 1px borders, and vibrant accent highlights."
        ),
        AiInstructionPreset(
            id = "accessibility",
            label = "Strict Accessibility",
            ruleText = "Ensure >=48px/48dp touch targets, strong WCAG AA contrast, clear labels, and full keyboard/screen-reader support."
        ),
        AiInstructionPreset(
            id = "no_placeholders",
            label = "Production Complete",
            ruleText = "Never leave TODOs or stub handlers; include realistic seed data, full edge-case handling, and clear empty states."
        )
    )

    val webSpecific: List<AiInstructionPreset> = listOf(
        AiInstructionPreset(
            id = "web_offline",
            label = "Zero External CDNs",
            ruleText = "Keep all CSS, JS, and inline SVG graphics self-contained with zero external CDN dependencies so everything runs offline."
        ),
        AiInstructionPreset(
            id = "web_localstorage",
            label = "Persist in localStorage",
            ruleText = "Automatically save and restore all user data and preferences in localStorage with safe JSON parsing."
        )
    )

    val androidSpecific: List<AiInstructionPreset> = listOf(
        AiInstructionPreset(
            id = "android_m3",
            label = "Expressive Material 3",
            ruleText = "Use Jetpack Compose Material 3 expressive components, dynamic color tokens, and smooth AnimatedVisibility transitions."
        ),
        AiInstructionPreset(
            id = "android_mvvm",
            label = "Clean MVVM StateFlow",
            ruleText = "Structure business logic with ViewModel and StateFlow, keeping composables stateless and modular."
        )
    )

    fun forTarget(targetType: ProjectTargetType): List<AiInstructionPreset> =
        shared + if (targetType == ProjectTargetType.NATIVE_ANDROID) androidSpecific else webSpecific

    fun appendPresetRule(currentText: String, ruleText: String): String {
        val trimmedCurrent = currentText.trim()
        val trimmedRule = ruleText.trim()
        if (trimmedRule.isEmpty()) return currentText
        if (trimmedCurrent.contains(trimmedRule, ignoreCase = true)) return currentText
        return if (trimmedCurrent.isEmpty()) {
            "- $trimmedRule"
        } else {
            "$trimmedCurrent\n- $trimmedRule"
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiInstructionsBottomSheet(
    isVisible: Boolean,
    currentInstructions: String,
    projectTargetType: ProjectTargetType,
    onSave: (String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    val accentPalette = LocalAppAccentPalette.current
    var draft by remember(isVisible, currentInstructions) { mutableStateOf(currentInstructions) }
    val presets = remember(projectTargetType) { AiInstructionPresets.forTarget(projectTargetType) }
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("ai_instructions_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 20.dp)
                .navigationBarsPadding(),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentPalette.softBox,
                        modifier = Modifier.size(40.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = accentPalette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "AI Instructions",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "System instructions applied to every build & edit",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_ai_instructions_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close AI Instructions"
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = accentPalette.primary.copy(alpha = 0.08f),
                border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoAwesome,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "Active for ${projectTargetType.displayName} & Native builds. Output JSON structure is preserved automatically.",
                        fontSize = 12.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Quick Instruction Presets",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    presets.forEach { preset ->
                        val isIncluded = draft.contains(preset.ruleText, ignoreCase = true)
                        AssistChip(
                            onClick = {
                                draft = AiInstructionPresets.appendPresetRule(draft, preset.ruleText)
                            },
                            label = {
                                Text(
                                    text = preset.label,
                                    fontSize = 12.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                            },
                            enabled = !isIncluded,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("ai_instruction_preset_${preset.id}")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = draft,
                onValueChange = { if (it.length <= 4000) draft = it },
                label = { Text("System Instructions") },
                placeholder = {
                    Text(
                        "e.g. Always use an emerald & slate palette, add keyboard shortcuts, persist state to localStorage, and keep UI clean and compact...",
                        fontSize = 13.sp
                    )
                },
                minLines = 5,
                maxLines = 10,
                shape = RoundedCornerShape(14.dp),
                colors = settingsFieldColors(accentPalette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("ai_instructions_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${draft.trim().length} / 4000 chars",
                    fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (draft.isNotBlank()) {
                    TextButton(
                        onClick = { draft = "" },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("clear_ai_instructions_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Clear", color = MaterialTheme.colorScheme.error, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 50.dp)
                        .testTag("cancel_ai_instructions_btn")
                ) {
                    Text("Cancel", fontWeight = FontWeight.SemiBold)
                }
                Button(
                    onClick = {
                        onSave(draft.trim())
                        onDismiss()
                    },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1.4f)
                        .heightIn(min = 50.dp)
                        .testTag("save_ai_instructions_btn")
                ) {
                    Text("Save Instructions", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
