package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.FineTuneAdapterInfo
import com.example.apkgod.data.FineTuneDatasetItem
import com.example.apkgod.data.FineTuneProgress
import com.example.apkgod.data.LocalModelInfo
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Extracted On-Device LoRA / QLoRA Fine-Tuning Studio featuring hyperparameter tuning,
 * custom instruction dataset CRUD, live Canvas loss decay curve, and saved adapter manager.
 */
@Composable
fun FineTuneStudioCard(
    localModels: List<LocalModelInfo>,
    loadedModelPath: String?,
    dataset: List<FineTuneDatasetItem>,
    progress: FineTuneProgress,
    savedAdapters: List<FineTuneAdapterInfo> = emptyList(),
    activeAdapterPath: String? = null,
    onAddDatasetItem: (String, String) -> Unit,
    onRemoveDatasetItem: (String) -> Unit,
    onResetDataset: () -> Unit,
    onShowMessage: (String) -> Unit = {},
    onRefreshAdapters: () -> Unit = {},
    onLoadAdapter: (FineTuneAdapterInfo) -> Unit = {},
    onClearActiveAdapter: () -> Unit = {},
    onDeleteAdapter: (FineTuneAdapterInfo) -> Unit = {},
    cardShadow: Dp,
    cardBorder: BorderStroke?
) {
    val accentPalette = LocalAppAccentPalette.current
    val clipboardManager = LocalClipboardManager.current
    val prettyJson = remember { Json { prettyPrint = true } }
    var selectedPath by remember(loadedModelPath, localModels) {
        mutableStateOf(loadedModelPath ?: localModels.firstOrNull()?.file?.absolutePath.orEmpty())
    }
    var loraRank by remember { mutableFloatStateOf(16f) }
    var loraAlpha by remember { mutableFloatStateOf(32f) }
    var epochs by remember { mutableFloatStateOf(3f) }
    var useQlora by remember { mutableStateOf(true) }

    var newPrompt by remember { mutableStateOf("") }
    var newResponse by remember { mutableStateOf("") }
    var showAddDialog by remember { mutableStateOf(false) }
    var pendingDeleteAdapter by remember { mutableStateOf<FineTuneAdapterInfo?>(null) }

    Column(
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
            tonalElevation = 2.dp,
            shadowElevation = cardShadow,
            border = cardBorder,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fine_tune_studio_card")
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = accentPalette.primary.copy(alpha = 0.15f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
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
                            text = "On-Device LoRA / QLoRA Studio",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Adapt local GGUF/LiteRT models with custom instructions",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth().testTag("finetune_gpu_notice")
                ) {
                    Text(
                        text = "On-device LoRA/QLoRA gradient training requires a GPU backend. Curate your dataset and hyperparameters here, copy them as JSONL / JSON for Unsloth or PEFT, and manage saved adapter metadata below.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Target Model", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    if (localModels.isEmpty()) {
                        Text(
                            "No local models available. Download or import a model first.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    } else {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            localModels.forEach { model ->
                                val isSelected = selectedPath == model.file.absolutePath
                                FilterChip(
                                    selected = isSelected,
                                    onClick = { selectedPath = model.file.absolutePath },
                                    label = { Text(model.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null,
                                    modifier = Modifier.testTag("finetune_model_chip_${model.name}")
                                )
                            }
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Adaptation Hyperparameters", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("QLoRA 4-bit Quantization", style = MaterialTheme.typography.bodyMedium)
                        Switch(
                            checked = useQlora,
                            onCheckedChange = { useQlora = it },
                            modifier = Modifier.testTag("finetune_qlora_switch")
                        )
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("LoRA Rank (r): ${loraRank.toInt()}", style = MaterialTheme.typography.bodySmall)
                        Text("Alpha: ${loraAlpha.toInt()}", style = MaterialTheme.typography.bodySmall)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Slider(
                            value = loraRank,
                            onValueChange = { loraRank = it },
                            valueRange = 4f..64f,
                            steps = 3,
                            modifier = Modifier.weight(1f).testTag("finetune_rank_slider")
                        )
                        Slider(
                            value = loraAlpha,
                            onValueChange = { loraAlpha = it },
                            valueRange = 8f..128f,
                            steps = 3,
                            modifier = Modifier.weight(1f).testTag("finetune_alpha_slider")
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Epochs: ${epochs.toInt()}", style = MaterialTheme.typography.bodySmall)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..5).forEach { ep ->
                                FilterChip(
                                    selected = epochs.toInt() == ep,
                                    onClick = { epochs = ep.toFloat() },
                                    label = { Text("$ep") },
                                    modifier = Modifier.testTag("finetune_epoch_chip_$ep")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Dataset (${dataset.size} pairs)", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        Text("Custom instruction examples", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = onResetDataset,
                            modifier = Modifier.heightIn(min = 48.dp).testTag("finetune_reset_dataset_btn")
                        ) {
                            Text("Reset", fontSize = 12.sp)
                        }
                        Button(
                            onClick = { showAddDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = accentPalette.primary),
                            modifier = Modifier.heightIn(min = 48.dp).testTag("finetune_add_dataset_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Add", fontSize = 12.5.sp)
                        }
                    }
                }

                Column(
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 180.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    dataset.forEach { item ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(start = 10.dp, top = 6.dp, bottom = 6.dp, end = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text("Q: ${item.prompt}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text("A: ${item.response}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                IconButton(
                                    onClick = { onRemoveDatasetItem(item.id) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("finetune_remove_item_${item.id}")
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remove dataset example", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }
                }

                if (progress.isTraining || progress.statusText != "Idle" || progress.lossHistory.size >= 2) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentPalette.primary.copy(alpha = 0.08f),
                        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.3f)),
                        modifier = Modifier.fillMaxWidth().testTag("finetune_progress_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = progress.statusText,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentPalette.primary,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (progress.isTraining) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = accentPalette.primary)
                                }
                            }

                            if (progress.isTraining) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Epoch ${progress.currentEpoch}/${progress.totalEpochs} (Step ${progress.currentStep}/${progress.totalSteps})", style = MaterialTheme.typography.labelSmall)
                                    Text("Loss: ${progress.currentLoss} (Best: ${progress.bestLoss})", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                                LinearProgressIndicator(
                                    progress = { progress.overallProgress },
                                    modifier = Modifier.fillMaxWidth().height(6.dp),
                                    color = accentPalette.primary,
                                    trackColor = accentPalette.primary.copy(alpha = 0.2f)
                                )
                            }

                            if (progress.lossHistory.size >= 2) {
                                LossCurveChart(
                                    lossHistory = progress.lossHistory,
                                    lineColor = accentPalette.primary
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = {
                            val jsonl = dataset.joinToString("\n") { item ->
                                buildJsonObject {
                                    put("instruction", item.prompt)
                                    put("output", item.response)
                                }.toString()
                            }
                            clipboardManager.setText(AnnotatedString(jsonl))
                            onShowMessage("Copied ${dataset.size} dataset pairs as JSONL")
                        },
                        enabled = dataset.isNotEmpty(),
                        colors = ButtonDefaults.buttonColors(containerColor = accentPalette.primary, contentColor = accentPalette.onPrimary),
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("finetune_copy_jsonl_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy JSONL", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            val modelName = if (selectedPath.isNotBlank()) File(selectedPath).name else "unselected"
                            val configJson = buildJsonObject {
                                put("base_model", modelName)
                                put("method", if (useQlora) "qlora_4bit" else "lora")
                                put("lora_r", loraRank.toInt())
                                put("lora_alpha", loraAlpha.toInt())
                                put("epochs", epochs.toInt())
                                put("dataset_examples", dataset.size)
                            }
                            clipboardManager.setText(AnnotatedString(prettyJson.encodeToString(kotlinx.serialization.json.JsonObject.serializer(), configJson)))
                            onShowMessage("Copied LoRA training config (JSON)")
                        },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("finetune_copy_config_btn")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Copy Config", maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 12.5.sp)
                    }
                }
            }
        }

        AdapterManagerSection(
            savedAdapters = savedAdapters,
            activeAdapterPath = activeAdapterPath,
            onRefresh = onRefreshAdapters,
            onLoadAdapter = onLoadAdapter,
            onClearActive = onClearActiveAdapter,
            onRequestDelete = { pendingDeleteAdapter = it },
            cardShadow = cardShadow,
            cardBorder = cardBorder
        )
    }

    if (showAddDialog) {
        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text("Add Dataset Example") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newPrompt,
                        onValueChange = { newPrompt = it },
                        label = { Text("Instruction Prompt (Q)") },
                        modifier = Modifier.fillMaxWidth().testTag("finetune_new_prompt_input")
                    )
                    OutlinedTextField(
                        value = newResponse,
                        onValueChange = { newResponse = it },
                        label = { Text("Target Response (A)") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth().testTag("finetune_new_response_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (newPrompt.isNotBlank() && newResponse.isNotBlank()) {
                            onAddDatasetItem(newPrompt.trim(), newResponse.trim())
                            newPrompt = ""
                            newResponse = ""
                            showAddDialog = false
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = accentPalette.primary),
                    modifier = Modifier.testTag("finetune_confirm_add_btn")
                ) {
                    Text("Add")
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) { Text("Cancel") }
            }
        )
    }

    pendingDeleteAdapter?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteAdapter = null },
            title = { Text("Delete Saved Adapter?") },
            text = { Text("Remove ${target.fileName} (${target.method}, r=${target.rank}) permanently?") },
            confirmButton = {
                Button(
                    onClick = {
                        pendingDeleteAdapter = null
                        onDeleteAdapter(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("adapter_confirm_delete_btn")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteAdapter = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun LossCurveChart(
    lossHistory: List<Float>,
    lineColor: Color
) {
    if (lossHistory.isEmpty()) return
    val minLoss = lossHistory.minOrNull() ?: 0f
    val maxLoss = lossHistory.maxOrNull() ?: 1f
    val finalLoss = lossHistory.lastOrNull() ?: 0f
    val span = (maxLoss - minLoss).coerceAtLeast(0.05f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.fillMaxWidth().testTag("finetune_loss_chart")
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("Training Loss Curve", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = String.format(Locale.US, "Start %.2f → Final %.2f", lossHistory.first(), finalLoss),
                fontFamily = FontFamily.Monospace,
                fontSize = 10.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.fillMaxWidth().height(96.dp)
        ) {
            Canvas(
                modifier = Modifier.fillMaxSize().padding(horizontal = 10.dp, vertical = 10.dp)
            ) {
                val w = size.width
                val h = size.height
                // Horizontal reference grid lines
                listOf(0f, 0.5f, 1f).forEach { frac ->
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, h * frac),
                        end = Offset(w, h * frac),
                        strokeWidth = 1f
                    )
                }
                val pts = lossHistory.mapIndexed { idx, value ->
                    val x = if (lossHistory.size <= 1) w else (idx.toFloat() / (lossHistory.size - 1)) * w
                    val y = h - (((value - minLoss) / span).coerceIn(0f, 1f) * h)
                    Offset(x, y)
                }
                val linePath = Path().apply {
                    moveTo(pts.first().x, pts.first().y)
                    for (i in 1 until pts.size) {
                        lineTo(pts[i].x, pts[i].y)
                    }
                }
                val fillPath = Path().apply {
                    addPath(linePath)
                    lineTo(pts.last().x, h)
                    lineTo(pts.first().x, h)
                    close()
                }
                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(lineColor.copy(alpha = 0.28f), lineColor.copy(alpha = 0.02f))
                    )
                )
                drawPath(
                    path = linePath,
                    color = lineColor,
                    style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                )
                drawCircle(color = lineColor, radius = 6f, center = pts.last())
            }
        }
    }
}

@Composable
private fun AdapterManagerSection(
    savedAdapters: List<FineTuneAdapterInfo>,
    activeAdapterPath: String?,
    onRefresh: () -> Unit,
    onLoadAdapter: (FineTuneAdapterInfo) -> Unit,
    onClearActive: () -> Unit,
    onRequestDelete: (FineTuneAdapterInfo) -> Unit,
    cardShadow: Dp,
    cardBorder: BorderStroke?
) {
    val accentPalette = LocalAppAccentPalette.current
    val dateFmt = remember { SimpleDateFormat("MMM d, HH:mm", Locale.getDefault()) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        tonalElevation = 1.dp,
        shadowElevation = cardShadow,
        border = cardBorder,
        modifier = Modifier.fillMaxWidth().testTag("adapter_manager_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saved Adapters (${savedAdapters.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (activeAdapterPath != null) "1 active LoRA checkpoint" else "No active adapter selected",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (activeAdapterPath != null) accentPalette.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeAdapterPath != null) {
                        IconButton(
                            onClick = onClearActive,
                            modifier = Modifier.minimumInteractiveComponentSize().testTag("adapter_clear_active_btn")
                        ) {
                            Icon(Icons.Default.Close, contentDescription = "Unload active adapter", modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.minimumInteractiveComponentSize().testTag("adapter_refresh_btn")
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = "Refresh saved adapters", modifier = Modifier.size(18.dp))
                    }
                }
            }

            if (savedAdapters.isEmpty()) {
                Text(
                    text = "Run a LoRA / QLoRA adaptation above to save reusable checkpoints here.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                savedAdapters.forEach { adapter ->
                    val isActive = adapter.filePath == activeAdapterPath
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isActive) accentPalette.primary.copy(alpha = 0.12f) else MaterialTheme.colorScheme.surface,
                        border = BorderStroke(
                            width = if (isActive) 1.5.dp else 1.dp,
                            color = if (isActive) accentPalette.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                        ),
                        modifier = Modifier.fillMaxWidth().testTag("adapter_item_${adapter.fileName}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = adapter.fileName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontFamily = FontFamily.Monospace,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${adapter.method} · r=${adapter.rank} · α=${adapter.alpha.toInt()} · Loss ${String.format(Locale.US, "%.3f", adapter.finalLoss)} · ${dateFmt.format(Date(adapter.timestampMs))}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Base: ${adapter.baseModelName}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (isActive) {
                                    OutlinedButton(
                                        onClick = onClearActive,
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("adapter_active_badge_${adapter.fileName}")
                                    ) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = null, tint = accentPalette.primary, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Active (Unload)", fontSize = 12.sp, maxLines = 1)
                                    }
                                } else {
                                    Button(
                                        onClick = { onLoadAdapter(adapter) },
                                        colors = ButtonDefaults.buttonColors(containerColor = accentPalette.primary),
                                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("adapter_load_btn_${adapter.fileName}")
                                    ) {
                                        Text("Load Adapter", fontSize = 12.sp, maxLines = 1)
                                    }
                                }
                                IconButton(
                                    onClick = { onRequestDelete(adapter) },
                                    modifier = Modifier.minimumInteractiveComponentSize().testTag("adapter_delete_btn_${adapter.fileName}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Delete adapter ${adapter.fileName}",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(20.dp)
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
