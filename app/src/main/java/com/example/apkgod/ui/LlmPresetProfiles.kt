package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.theme.LocalAppAccentPalette

internal data class LlmPresetProfile(
    val id: String,
    val title: String,
    val subtitle: String,
    val provider: ProviderType,
    val modelName: String,
    val autoSelectModel: Boolean,
    val temperature: Float,
    val maxTokens: Int,
    val topP: Float
)

internal object LlmPresetProfiles {
    val entries: List<LlmPresetProfile> = listOf(
        LlmPresetProfile(
            id = "gemini_balanced",
            title = "Gemini Balanced",
            subtitle = "Google Gemini · Balanced creativity & code generation",
            provider = ProviderType.GEMINI,
            modelName = "gemini-4-hydrogen",
            autoSelectModel = true,
            temperature = 0.7f,
            maxTokens = 8192,
            topP = 0.95f
        ),
        LlmPresetProfile(
            id = "openrouter_coder",
            title = "OpenRouter Coder",
            subtitle = "Qwen 2.5 Coder 32B Free · Optimized for robust programming",
            provider = ProviderType.OPENROUTER,
            modelName = "qwen/qwen-2.5-coder-32b-instruct:free",
            autoSelectModel = false,
            temperature = 0.2f,
            maxTokens = 8192,
            topP = 0.9f
        ),
        LlmPresetProfile(
            id = "groq_speed",
            title = "Groq Ultra Speed",
            subtitle = "Llama 3.3 70B Versatile · High-speed inference",
            provider = ProviderType.GROQ,
            modelName = "llama-3.3-70b-versatile",
            autoSelectModel = false,
            temperature = 0.5f,
            maxTokens = 4096,
            topP = 0.95f
        ),
        LlmPresetProfile(
            id = "local_offline",
            title = "Local Offline LLM",
            subtitle = "On-device GGUF execution without cloud connectivity",
            provider = ProviderType.LOCAL,
            modelName = "Qwen2.5-Coder-1.5B-Instruct",
            autoSelectModel = false,
            temperature = 0.3f,
            maxTokens = 2048,
            topP = 0.9f
        )
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun LlmPresetProfileSwitcher(
    selectedProvider: ProviderType,
    selectedModel: String,
    onApplyPreset: (LlmPresetProfile) -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    var expanded by remember { mutableStateOf(false) }

    val activePresetName = LlmPresetProfiles.entries.firstOrNull {
        it.provider == selectedProvider && (it.autoSelectModel || it.modelName == selectedModel)
    }?.title ?: "Custom Configuration"

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = "Preset Profiles",
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = !expanded },
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = activePresetName,
                onValueChange = {},
                readOnly = true,
                singleLine = true,
                label = { Text("Quick Preset Switcher") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                },
                trailingIcon = {
                    ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
                },
                shape = RoundedCornerShape(14.dp),
                colors = settingsFieldColors(accentPalette.primary),
                modifier = Modifier
                    .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                    .fillMaxWidth()
                    .heightIn(min = 52.dp)
                    .testTag("llm_preset_profile_dropdown")
            )

            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
                containerColor = MaterialTheme.colorScheme.surface
            ) {
                LlmPresetProfiles.entries.forEach { preset ->
                    val isCurrent = preset.provider == selectedProvider &&
                        (preset.autoSelectModel || preset.modelName == selectedModel)
                    DropdownMenuItem(
                        text = {
                            Column {
                                Text(
                                    text = preset.title,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 13.5.sp
                                )
                                Text(
                                    text = preset.subtitle,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 11.5.sp
                                )
                            }
                        },
                        onClick = {
                            expanded = false
                            onApplyPreset(preset)
                        },
                        modifier = Modifier.testTag("llm_preset_option_${preset.id}")
                    )
                }
            }
        }
    }
}
