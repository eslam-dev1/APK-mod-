package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.AppIconGeneratorEngine
import com.example.apkgod.data.BuildCheckSeverity
import com.example.apkgod.data.BuildReadinessReport
import com.example.apkgod.data.BuildServerHealthResult

private val ICON_BG_PRESETS = listOf(
    "#2563EB" to "Blue",
    "#0F172A" to "Slate",
    "#059669" to "Emerald",
    "#7C3AED" to "Violet",
    "#DC2626" to "Crimson",
    "#D97706" to "Amber"
)

/**
 * Editable APK metadata fields (App Title, Package ID, Version Name/Code) and
 * adaptive launcher icon picker used in the Android Project export wizard.
 */
@Composable
fun ExportCustomizationSection(
    appTitle: String,
    onAppTitleChange: (String) -> Unit,
    applicationId: String,
    onApplicationIdChange: (String) -> Unit,
    versionName: String,
    onVersionNameChange: (String) -> Unit,
    versionCodeText: String,
    onVersionCodeChange: (String) -> Unit,
    selectedIconTemplateId: String?,
    onIconTemplateSelected: (String?) -> Unit,
    selectedIconBgHex: String,
    onIconBgSelected: (String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth().testTag("export_customization_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "App Identity, Versioning & Icon",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )

            OutlinedTextField(
                value = appTitle,
                onValueChange = onAppTitleChange,
                label = { Text("App Name") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("export_app_title_input")
            )

            OutlinedTextField(
                value = applicationId,
                onValueChange = onApplicationIdChange,
                label = { Text("Package ID (applicationId)") },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth().testTag("export_application_id_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = versionName,
                    onValueChange = onVersionNameChange,
                    label = { Text("Version Name") },
                    placeholder = { Text("1.0") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("export_version_name_input")
                )
                OutlinedTextField(
                    value = versionCodeText,
                    onValueChange = { raw -> onVersionCodeChange(raw.filter { it.isDigit() }.take(6)) },
                    label = { Text("Version Code") },
                    placeholder = { Text("1") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).testTag("export_version_code_input")
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Adaptive Launcher Icon",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium
                )
                Row(
                    modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedIconTemplateId == null,
                        onClick = { onIconTemplateSelected(null) },
                        label = { Text("None", fontSize = 11.5.sp) },
                        modifier = Modifier.testTag("export_icon_none_chip")
                    )
                    AppIconGeneratorEngine.templates.forEach { tpl ->
                        FilterChip(
                            selected = selectedIconTemplateId == tpl.id,
                            onClick = { onIconTemplateSelected(tpl.id) },
                            label = { Text(tpl.name, fontSize = 11.5.sp, maxLines = 1) },
                            modifier = Modifier.testTag("export_icon_${tpl.id}_chip")
                        )
                    }
                }
                if (selectedIconTemplateId != null) {
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ICON_BG_PRESETS.forEach { (hex, label) ->
                            val isSelected = selectedIconBgHex.equals(hex, ignoreCase = true)
                            val parsedColor = runCatching { Color(android.graphics.Color.parseColor(hex)) }
                                .getOrDefault(MaterialTheme.colorScheme.primary)
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(parsedColor)
                                    .clickable { onIconBgSelected(hex) }
                                    .testTag("export_icon_bg_${label.lowercase()}")
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Selected $label icon background",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Compact pre-build readiness checklist showing errors/warnings/info and one-tap Quick Fixes.
 */
@Composable
fun BuildReadinessCard(
    report: BuildReadinessReport,
    onApplyQuickFix: ((Map<String, String>) -> Map<String, String>) -> Unit
) {
    val borderColor = when {
        report.errorCount > 0 -> MaterialTheme.colorScheme.error.copy(alpha = 0.5f)
        report.warningCount > 0 -> Color(0xFFF59E0B).copy(alpha = 0.5f)
        else -> Color(0xFF10B981).copy(alpha = 0.45f)
    }
    val headerIcon = when {
        report.errorCount > 0 -> Icons.Default.ErrorOutline
        report.warningCount > 0 -> Icons.Default.WarningAmber
        else -> Icons.Default.CheckCircle
    }
    val headerTint = when {
        report.errorCount > 0 -> MaterialTheme.colorScheme.error
        report.warningCount > 0 -> Color(0xFFD97706)
        else -> Color(0xFF10B981)
    }

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = headerTint.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, borderColor),
        modifier = Modifier.fillMaxWidth().testTag("build_readiness_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(imageVector = headerIcon, contentDescription = null, tint = headerTint, modifier = Modifier.size(18.dp))
                Text(
                    text = when {
                        report.errorCount > 0 -> "${report.errorCount} blocking issue(s) before APK build"
                        report.warningCount > 0 -> "Ready with ${report.warningCount} warning(s)"
                        else -> "Pre-build checks passed"
                    },
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            report.issues.take(5).forEach { issue ->
                val icon = when (issue.severity) {
                    BuildCheckSeverity.ERROR -> Icons.Default.ErrorOutline
                    BuildCheckSeverity.WARNING -> Icons.Default.WarningAmber
                    BuildCheckSeverity.INFO -> Icons.Default.Info
                }
                val tint = when (issue.severity) {
                    BuildCheckSeverity.ERROR -> MaterialTheme.colorScheme.error
                    BuildCheckSeverity.WARNING -> Color(0xFFD97706)
                    BuildCheckSeverity.INFO -> MaterialTheme.colorScheme.primary
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(15.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(issue.title, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(issue.detail, fontSize = 10.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    issue.quickFix?.let { fix ->
                        TextButton(
                            onClick = { onApplyQuickFix(fix.apply) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("quick_fix_${issue.id}")
                        ) {
                            Icon(Icons.Default.Build, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(fix.label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * Displays structured diagnostics chips and one-tap fix command copy buttons for Termux / local APK build servers.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TermuxDiagnosticsSummary(
    health: BuildServerHealthResult,
    onCopyCommand: (command: String, notice: String) -> Unit
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth().testTag("termux_diagnostics_summary")
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            DiagnosticStatusChip(label = "Server", ok = health.reachable, value = if (health.reachable) "Online" else "Offline")
            if (health.architecture.isNotBlank()) {
                DiagnosticStatusChip(label = "Arch", ok = true, value = health.architecture)
            }
            DiagnosticStatusChip(label = "Gradle", ok = health.gradleReady, value = if (health.gradleReady) "Ready" else "Missing")
            DiagnosticStatusChip(label = "aapt2", ok = health.aapt2Path.isNotBlank(), value = if (health.aapt2Path.isNotBlank()) "OK" else "Missing")
            DiagnosticStatusChip(label = "SDK", ok = health.androidSdkRoot.isNotBlank(), value = if (health.androidSdkRoot.isNotBlank()) "Set" else "Unset")
            if (health.javaVersion.isNotBlank()) {
                DiagnosticStatusChip(label = "Java", ok = true, value = health.javaVersion.take(16))
            }
        }

        if (health.reachable && health.aapt2Path.isBlank()) {
            OutlinedButton(
                onClick = { onCopyCommand("pkg install -y aapt2", "Copied: pkg install -y aapt2") },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_termux_fix_aapt2_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Fix: pkg install -y aapt2", fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }

        if (health.reachable && health.androidSdkRoot.isBlank()) {
            OutlinedButton(
                onClick = {
                    onCopyCommand(
                        "export ANDROID_SDK_ROOT=\$HOME/android-sdk ANDROID_HOME=\$HOME/android-sdk",
                        "Copied ANDROID_SDK_ROOT export command"
                    )
                },
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("copy_termux_fix_sdk_btn")
            ) {
                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Copy Fix: export ANDROID_SDK_ROOT=...", fontSize = 12.sp, fontFamily = FontFamily.Monospace)
            }
        }
    }
}

@Composable
private fun DiagnosticStatusChip(label: String, ok: Boolean, value: String) {
    val tint = if (ok) Color(0xFF10B981) else MaterialTheme.colorScheme.error
    Surface(
        shape = RoundedCornerShape(8.dp),
        color = tint.copy(alpha = 0.12f),
        border = BorderStroke(1.dp, tint.copy(alpha = 0.4f))
    ) {
        Text(
            text = "$label: $value",
            fontSize = 10.5.sp,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.SemiBold,
            color = tint,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
        )
    }
}
