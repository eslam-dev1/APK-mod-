package com.example.apkgod.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.KeystoreType
import com.example.apkgod.data.ProGuardGeneratorEngine
import com.example.apkgod.data.SigningConfigManager
import com.example.apkgod.data.SigningProguardConfig
import com.example.apkgod.ui.theme.LocalAppAccentPalette

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SigningProguardSettingsPage(
    config: SigningProguardConfig,
    projectFiles: Map<String, String>,
    onConfigChange: (SigningProguardConfig) -> Unit,
    onImportKeystoreUri: (Uri) -> Unit,
    onRemoveKeystore: () -> Unit,
    onApplyProguardToWorkspace: (String) -> String,
    onNotify: (String) -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke
) {
    val accentPalette = LocalAppAccentPalette.current
    val clipboardManager = LocalClipboardManager.current

    var showStorePassword by remember { mutableStateOf(false) }
    var showKeyPassword by remember { mutableStateOf(false) }
    var detectedLibraries by remember { mutableStateOf<List<ProGuardGeneratorEngine.DetectedLibrary>>(emptyList()) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val keystorePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            onImportKeystoreUri(uri)
        }
    }

    val validationIssues = remember(config) { SigningConfigManager.validate(config) }
    val hasErrors = validationIssues.any { it.isError }
    val gradlePreview = remember(config) { SigningConfigManager.generateGradlePreviewSnippet(config) }
    val isNativeProject = remember(projectFiles) { ApkBuilder.isNativeAndroidProject(projectFiles) }
    val targetProguardPath = remember(projectFiles) { SigningConfigManager.resolveProguardTargetPath(projectFiles) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("signing_proguard_page"),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Keystore & Release Signing Card
        SettingsSectionCard(
            title = "Keystore & Release Signing",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Key
        ) {
            Text(
                text = "Configure custom release signing for exported Android projects. Keystore passwords stay encrypted on this device; generated Gradle files read credentials from environment variables.",
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 17.sp
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = !config.useCustomKeystore,
                    onClick = { onConfigChange(config.copy(useCustomKeystore = false)) },
                    label = { Text("Debug Default") },
                    leadingIcon = if (!config.useCustomKeystore) {
                        { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("signing_mode_debug_chip")
                )
                FilterChip(
                    selected = config.useCustomKeystore,
                    onClick = { onConfigChange(config.copy(useCustomKeystore = true)) },
                    label = { Text("Custom Release") },
                    leadingIcon = if (config.useCustomKeystore) {
                        { Icon(Icons.Default.Key, contentDescription = null, modifier = Modifier.size(16.dp)) }
                    } else null,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("signing_mode_release_chip")
                )
            }

            if (config.useCustomKeystore) {
                if (config.hasImportedKeystore) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("imported_keystore_card")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Lock,
                                contentDescription = null,
                                tint = accentPalette.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = config.keystoreDisplayName,
                                    fontSize = 13.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = buildString {
                                        append(SigningConfigManager.formatByteSize(config.keystoreSizeBytes))
                                        if (config.keystoreSha256Short.isNotBlank()) {
                                            append(" · SHA-256 ")
                                            append(config.keystoreSha256Short)
                                        }
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(
                                onClick = onRemoveKeystore,
                                modifier = Modifier.testTag("remove_keystore_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DeleteOutline,
                                    contentDescription = "Remove imported keystore",
                                    tint = MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }

                OutlinedButton(
                    onClick = { keystorePickerLauncher.launch(arrayOf("*/*")) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag("import_keystore_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.UploadFile,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (config.hasImportedKeystore) "Replace Keystore (.jks / .p12)" else "Import Keystore (.jks / .keystore / .p12)"
                    )
                }

                Text(
                    text = "Keystore Format",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    KeystoreType.entries.forEach { type ->
                        FilterChip(
                            selected = config.keystoreType == type,
                            onClick = { onConfigChange(config.copy(keystoreType = type)) },
                            label = { Text(type.displayName) },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("keystore_type_${type.id}_chip")
                        )
                    }
                }

                SettingsTextField(
                    value = config.keyAlias,
                    onValueChange = { onConfigChange(config.copy(keyAlias = it)) },
                    label = "Key Alias",
                    placeholder = "e.g., release_key",
                    modifier = Modifier.testTag("signing_key_alias_input")
                )

                MaskedPasswordField(
                    value = config.storePassword,
                    onValueChange = { onConfigChange(config.copy(storePassword = it)) },
                    label = "Keystore Password",
                    placeholder = "Encrypted locally (env STORE_PASSWORD on export)",
                    visible = showStorePassword,
                    onToggleVisibility = { showStorePassword = !showStorePassword },
                    testTag = "signing_store_password_input"
                )

                MaskedPasswordField(
                    value = config.keyPassword,
                    onValueChange = { onConfigChange(config.copy(keyPassword = it)) },
                    label = "Key Password",
                    placeholder = "Optional if same as store password",
                    visible = showKeyPassword,
                    onToggleVisibility = { showKeyPassword = !showKeyPassword },
                    testTag = "signing_key_password_input"
                )
            }

            if (validationIssues.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    validationIssues.forEach { issue ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = if (issue.isError) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.7f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = if (issue.isError) Icons.Default.ErrorOutline else Icons.Default.WarningAmber,
                                    contentDescription = null,
                                    tint = if (issue.isError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = issue.message,
                                    fontSize = 11.5.sp,
                                    color = if (issue.isError) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    lineHeight = 15.sp
                                )
                            }
                        }
                    }
                }
            } else if (config.useCustomKeystore) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentPalette.primary.copy(alpha = 0.12f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = accentPalette.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Release signing configuration is complete and ready for export.",
                            fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // 2. APK Signature Schemes Card
        SettingsSectionCard(
            title = "APK Signature Schemes",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Security
        ) {
            SettingsToggleRow(
                title = "V1 (JAR Signature)",
                subtitle = "Legacy compatibility for Android 6.0 and earlier",
                checked = config.enableV1Signing,
                onCheckedChange = { onConfigChange(config.copy(enableV1Signing = it)) },
                testTag = "signing_v1_toggle"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            SettingsToggleRow(
                title = "V2 (Full APK Signature)",
                subtitle = "Recommended integrity protection for Android 7.0+",
                checked = config.enableV2Signing,
                onCheckedChange = { onConfigChange(config.copy(enableV2Signing = it)) },
                testTag = "signing_v2_toggle"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            SettingsToggleRow(
                title = "V3 (Key Rotation Support)",
                subtitle = "Enables safe signing key rotation on Android 9.0+",
                checked = config.enableV3Signing,
                onCheckedChange = { onConfigChange(config.copy(enableV3Signing = it)) },
                testTag = "signing_v3_toggle"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            SettingsToggleRow(
                title = "V4 (Incremental Install)",
                subtitle = "Faster ADB/streaming installs via detached .idsig file",
                checked = config.enableV4Signing,
                onCheckedChange = { onConfigChange(config.copy(enableV4Signing = it)) },
                testTag = "signing_v4_toggle"
            )
        }

        // 3. ProGuard / R8 Optimization & Rules Card
        SettingsSectionCard(
            title = "ProGuard & R8 Rules",
            cardShadow = cardShadow,
            cardBorder = cardBorder,
            icon = Icons.Default.Shield
        ) {
            SettingsToggleRow(
                title = "Code Shrinking & Obfuscation (R8)",
                subtitle = "Sets isMinifyEnabled in release buildTypes",
                checked = config.minifyEnabled,
                onCheckedChange = { enabled ->
                    onConfigChange(
                        config.copy(
                            minifyEnabled = enabled,
                            shrinkResources = if (enabled) config.shrinkResources else false
                        )
                    )
                },
                testTag = "proguard_minify_toggle"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            SettingsToggleRow(
                title = "Shrink Unused Resources",
                subtitle = "Removes unreferenced drawables & layouts (requires R8)",
                checked = config.shrinkResources,
                onCheckedChange = { enabled ->
                    onConfigChange(
                        config.copy(
                            shrinkResources = enabled,
                            minifyEnabled = if (enabled) true else config.minifyEnabled
                        )
                    )
                },
                testTag = "proguard_shrink_resources_toggle"
            )
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            SettingsToggleRow(
                title = "Aggressive Optimization",
                subtitle = "Use proguard-android-optimize.txt instead of default rules",
                checked = config.optimizeProguard,
                onCheckedChange = { onConfigChange(config.copy(optimizeProguard = it)) },
                testTag = "proguard_optimize_toggle"
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        val (libs, generated) = ProGuardGeneratorEngine.analyzeAndGenerateRules(projectFiles)
                        detectedLibraries = libs
                        onConfigChange(config.copy(customProguardRules = generated))
                        val msg = if (libs.isEmpty()) {
                            "Loaded standard Kotlin & Compose keep rules."
                        } else {
                            "Detected ${libs.size} library rule set(s): ${libs.joinToString { it.name }}."
                        }
                        statusMessage = msg
                        onNotify(msg)
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("proguard_autodetect_button")
                ) {
                    Icon(Icons.Default.AutoFixHigh, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Auto-Detect Rules", fontSize = 12.5.sp)
                }

                OutlinedButton(
                    onClick = {
                        val defaults = SigningConfigManager.generateEffectiveProguardRules(
                            config = config.copy(customProguardRules = ""),
                            isNativeProject = isNativeProject
                        )
                        onConfigChange(config.copy(customProguardRules = defaults))
                        detectedLibraries = emptyList()
                        statusMessage = "Loaded default ${if (isNativeProject) "Compose" else "WebView"} template rules."
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("proguard_load_defaults_button")
                ) {
                    Text("Load Defaults", fontSize = 12.5.sp)
                }
            }

            if (detectedLibraries.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    detectedLibraries.forEach { lib ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Text(
                                text = lib.name,
                                fontSize = 11.5.sp,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            OutlinedTextField(
                value = config.customProguardRules,
                onValueChange = { onConfigChange(config.copy(customProguardRules = it)) },
                label = { Text("Custom proguard-rules.pro") },
                placeholder = {
                    Text(
                        "-keepattributes *Annotation*\n-dontwarn okhttp3.**",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
                    )
                },
                textStyle = TextStyle(
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp,
                    lineHeight = 17.sp
                ),
                minLines = 6,
                maxLines = 14,
                shape = RoundedCornerShape(14.dp),
                colors = settingsFieldColors(accentPalette.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("proguard_rules_editor")
            )

            Button(
                onClick = {
                    statusMessage = onApplyProguardToWorkspace(config.customProguardRules)
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPalette.primary,
                    contentColor = accentPalette.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("apply_proguard_rules_button")
            ) {
                Icon(Icons.Default.Shield, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Save to $targetProguardPath", fontWeight = FontWeight.SemiBold)
            }

            statusMessage?.let { msg ->
                Text(
                    text = msg,
                    fontSize = 11.5.sp,
                    color = accentPalette.primary,
                    modifier = Modifier.testTag("signing_proguard_status_text")
                )
            }
        }

        // 4. Collapsible Generated Gradle Snippet Preview
        SettingsCollapsibleCard(
            title = "Generated Gradle Config Preview",
            subtitle = if (hasErrors) "Resolve validation warnings before release builds" else "Live Kotlin DSL snippet for exported projects",
            icon = Icons.Default.Code,
            initiallyExpanded = false,
            testTag = "gradle_signing_preview_card"
        ) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = gradlePreview,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .padding(12.dp)
                        .testTag("gradle_signing_preview_text")
                )
            }

            OutlinedButton(
                onClick = {
                    clipboardManager.setText(AnnotatedString(gradlePreview))
                    onNotify("Copied Gradle signing & buildTypes snippet")
                },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("copy_gradle_signing_snippet_button")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text("Copy Kotlin DSL Snippet")
            }
        }
    }
}

@Composable
private fun MaskedPasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    placeholder: String,
    visible: Boolean,
    onToggleVisibility: () -> Unit,
    testTag: String
) {
    val accentColor = LocalAppAccentPalette.current.primary
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = { Text(placeholder, color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 12.sp) },
        singleLine = true,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = onToggleVisibility) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) "Hide password" else "Show password"
                )
            }
        },
        shape = RoundedCornerShape(14.dp),
        colors = settingsFieldColors(accentColor),
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(testTag)
    )
}
