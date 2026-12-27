package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Error
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.NetworkCheck
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.ApiKeyPool
import com.example.apkgod.data.ApiKeyVerificationResult
import com.example.apkgod.data.ProviderType
import com.example.apkgod.ui.theme.LocalAppAccentPalette

@Composable
internal fun BackupApiKeysSection(
    provider: ProviderType,
    primaryKey: String,
    backupKeys: List<String>,
    isVaultUnlocked: Boolean,
    onRequestVaultUnlock: () -> Unit,
    backupValidationStates: Map<String, ApiKeyVerificationResult>,
    onAddBackupKey: (String) -> Unit,
    onRemoveBackupKey: (String) -> Unit,
    onPromoteBackupKey: (String) -> Unit,
    onTestBackupKey: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentPalette = LocalAppAccentPalette.current
    val clipboardManager = LocalClipboardManager.current
    var expanded by rememberSaveable(provider.id) { mutableStateOf(backupKeys.isNotEmpty()) }
    var newKeyInput by remember(provider.id) { mutableStateOf("") }
    var showNewKey by remember(provider.id) { mutableStateOf(false) }
    var inputError by remember(provider.id) { mutableStateOf<String?>(null) }
    val revealedKeys = remember(provider.id) { mutableStateMapOf<String, Boolean>() }

    val placeholder = when (provider) {
        ProviderType.GEMINI -> "AIza..."
        ProviderType.GROQ -> "gsk_..."
        ProviderType.OPENROUTER -> "sk-or-v1-..."
        ProviderType.OPENAI -> "sk-..."
        ProviderType.LOCAL -> ""
    }

    val atLimit = backupKeys.size >= ApiKeyPool.MAX_BACKUP_KEYS_PER_PROVIDER

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("backup_api_keys_section_${provider.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // Header row (expandable, 48dp touch target)
            Surface(
                onClick = { expanded = !expanded },
                shape = RoundedCornerShape(10.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("backup_api_keys_toggle_${provider.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        tint = accentPalette.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Backup API Keys",
                            fontSize = 13.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Auto-rotates on 401/403/429 or quota errors",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (backupKeys.isNotEmpty()) {
                            accentPalette.primary.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        }
                    ) {
                        Text(
                            text = "${backupKeys.size}/${ApiKeyPool.MAX_BACKUP_KEYS_PER_PROVIDER}",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (backupKeys.isNotEmpty()) accentPalette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Collapse backup keys" else "Expand backup keys",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (backupKeys.isNotEmpty()) {
                        backupKeys.forEachIndexed { index, key ->
                            val stateKey = "${provider.id}:$key"
                            val validation = backupValidationStates[stateKey] ?: ApiKeyVerificationResult.Idle
                            val isRevealed = isVaultUnlocked && (revealedKeys[key] == true)

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("backup_key_row_${provider.id}_$index")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(accentPalette.primary.copy(alpha = 0.14f))
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        ) {
                                            Text(
                                                text = "#${index + 1}",
                                                fontSize = 10.5.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = accentPalette.primary,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                        Text(
                                            text = if (isRevealed) key else ApiKeyPool.maskKey(key),
                                            fontSize = 12.sp,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        when (validation) {
                                            is ApiKeyVerificationResult.Verifying -> {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(16.dp),
                                                    strokeWidth = 2.dp
                                                )
                                            }
                                            is ApiKeyVerificationResult.Success -> {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Backup key valid (${validation.latencyMs}ms)",
                                                    tint = Color(0xFF10B981),
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            is ApiKeyVerificationResult.RateLimited -> {
                                                Icon(
                                                    imageVector = Icons.Default.WarningAmber,
                                                    contentDescription = "Backup key rate limited",
                                                    tint = Color(0xFFF59E0B),
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            is ApiKeyVerificationResult.Error -> {
                                                Icon(
                                                    imageVector = Icons.Default.Error,
                                                    contentDescription = "Backup key invalid",
                                                    tint = MaterialTheme.colorScheme.error,
                                                    modifier = Modifier.size(17.dp)
                                                )
                                            }
                                            ApiKeyVerificationResult.Idle -> Unit
                                        }
                                    }

                                    // Action row with full 48dp touch targets
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                                        ) {
                                            IconButton(
                                                onClick = { onTestBackupKey(key) },
                                                enabled = validation !is ApiKeyVerificationResult.Verifying,
                                                modifier = Modifier.testTag("backup_key_test_${provider.id}_$index")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.NetworkCheck,
                                                    contentDescription = "Verify backup key #${index + 1}",
                                                    tint = accentPalette.primary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = {
                                                    if (!isVaultUnlocked) {
                                                        onRequestVaultUnlock()
                                                    } else {
                                                        revealedKeys[key] = !(revealedKeys[key] ?: false)
                                                    }
                                                },
                                                modifier = Modifier.testTag("backup_key_visibility_${provider.id}_$index")
                                            ) {
                                                Icon(
                                                    imageVector = if (isRevealed) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                    contentDescription = if (isRevealed) "Hide backup key" else "Show backup key",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                            IconButton(
                                                onClick = { onPromoteBackupKey(key) },
                                                modifier = Modifier.testTag("backup_key_promote_${provider.id}_$index")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.ArrowUpward,
                                                    contentDescription = "Promote backup key #${index + 1} to primary",
                                                    tint = Color(0xFF10B981),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                        IconButton(
                                            onClick = {
                                                revealedKeys.remove(key)
                                                onRemoveBackupKey(key)
                                            },
                                            modifier = Modifier.testTag("backup_key_delete_${provider.id}_$index")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remove backup key #${index + 1}",
                                                tint = MaterialTheme.colorScheme.error,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    when (validation) {
                                        is ApiKeyVerificationResult.Success -> {
                                            Text(
                                                text = "Verified (${validation.latencyMs}ms)",
                                                fontSize = 11.sp,
                                                color = Color(0xFF10B981),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        is ApiKeyVerificationResult.RateLimited -> {
                                            Text(
                                                text = validation.message,
                                                fontSize = 11.sp,
                                                color = Color(0xFFF59E0B),
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        is ApiKeyVerificationResult.Error -> {
                                            Text(
                                                text = validation.message,
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.error,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        else -> Unit
                                    }
                                }
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                    }

                    // Add new backup key form
                    OutlinedTextField(
                        value = newKeyInput,
                        onValueChange = {
                            newKeyInput = it
                            inputError = null
                        },
                        label = {
                            Text(
                                text = "Add ${provider.displayName} backup key",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        placeholder = { Text(placeholder) },
                        singleLine = true,
                        enabled = !atLimit,
                        isError = inputError != null,
                        supportingText = if (inputError != null) {
                            { Text(inputError.orEmpty()) }
                        } else if (atLimit) {
                            { Text("Maximum ${ApiKeyPool.MAX_BACKUP_KEYS_PER_PROVIDER} backup keys reached.") }
                        } else null,
                        visualTransformation = if (showNewKey && isVaultUnlocked) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = {
                                        val pasted = clipboardManager.getText()?.text?.trim().orEmpty()
                                        if (pasted.isNotEmpty()) {
                                            newKeyInput = pasted
                                            inputError = null
                                        }
                                    },
                                    enabled = !atLimit,
                                    modifier = Modifier.testTag("backup_key_paste_${provider.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentPaste,
                                        contentDescription = "Paste backup key",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        if (!isVaultUnlocked) {
                                            onRequestVaultUnlock()
                                        } else {
                                            showNewKey = !showNewKey
                                        }
                                    },
                                    modifier = Modifier.testTag("backup_key_new_visibility_${provider.id}")
                                ) {
                                    Icon(
                                        imageVector = if (showNewKey && isVaultUnlocked) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle backup key visibility",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        },
                        colors = settingsFieldColors(accentPalette.primary),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_key_input_${provider.id}")
                    )

                    Button(
                        onClick = {
                            val candidate = newKeyInput.trim()
                            when {
                                candidate.isEmpty() -> inputError = "Enter a backup API key first."
                                candidate == primaryKey.trim() -> inputError = "Matches your primary API key."
                                backupKeys.any { it.trim() == candidate } -> inputError = "Already in backup list."
                                atLimit -> inputError = "Max ${ApiKeyPool.MAX_BACKUP_KEYS_PER_PROVIDER} backup keys allowed."
                                else -> {
                                    onAddBackupKey(candidate)
                                    newKeyInput = ""
                                    showNewKey = false
                                    inputError = null
                                }
                            }
                        },
                        enabled = !atLimit && newKeyInput.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = accentPalette.primary,
                            contentColor = accentPalette.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("backup_key_add_btn_${provider.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Add Backup Key",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
