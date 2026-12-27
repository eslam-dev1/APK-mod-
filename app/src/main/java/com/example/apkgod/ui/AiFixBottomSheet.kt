package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Message
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.*
import androidx.compose.runtime.*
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
import com.example.apkgod.data.AiFixProposal
import com.example.apkgod.data.AiFixUiState
import com.example.apkgod.data.AiPatchFileChange
import com.example.apkgod.data.AiProgressCalculator
import com.example.apkgod.data.DiffLineKind

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiFixBottomSheet(
    state: AiFixUiState,
    onApplyPatch: () -> Unit,
    onUndoPatch: () -> Unit,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onDismiss: () -> Unit,
    onOpenSettings: () -> Unit,
    onSendToChat: () -> Unit,
    onOpenFileInCode: (String) -> Unit,
    onOpenPreview: () -> Unit
) {
    if (state is AiFixUiState.Idle) return

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0F172A),
        contentColor = Color(0xFFE2E8F0),
        dragHandle = { BottomSheetDefaults.DragHandle(color = Color(0xFF475569)) },
        modifier = Modifier.testTag("ai_fix_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            when (state) {
                is AiFixUiState.Analyzing -> AnalyzingFixContent(
                    state = state,
                    onCancel = onCancel
                )
                is AiFixUiState.Ready -> ReadyPatchProposalContent(
                    proposal = state.proposal,
                    onApplyPatch = onApplyPatch,
                    onDismiss = onDismiss,
                    onSendToChat = onSendToChat,
                    onOpenFileInCode = onOpenFileInCode
                )
                is AiFixUiState.Applied -> AppliedFixContent(
                    state = state,
                    onUndoPatch = onUndoPatch,
                    onFixRemaining = onRetry,
                    onOpenPreview = onOpenPreview,
                    onDone = onDismiss
                )
                is AiFixUiState.Error -> FixErrorContent(
                    state = state,
                    onRetry = onRetry,
                    onOpenSettings = onOpenSettings,
                    onSendToChat = onSendToChat,
                    onDismiss = onDismiss
                )
                AiFixUiState.Idle -> Unit
            }
        }
    }
}

@Composable
private fun AnalyzingFixContent(
    state: AiFixUiState.Analyzing,
    onCancel: () -> Unit
) {
    val targetFraction = (state.progressPercent.coerceIn(1, 100)) / 100f
    val animatedProgress by animateFloatAsState(
        targetValue = targetFraction,
        animationSpec = tween(durationMillis = 220),
        label = "ai_fix_real_progress"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color(0xFF2DD4BF).copy(alpha = 0.12f))
        ) {
            CircularProgressIndicator(
                progress = { animatedProgress },
                color = Color(0xFF2DD4BF),
                trackColor = Color(0xFF1E293B),
                strokeWidth = 3.5.dp,
                modifier = Modifier.size(48.dp)
            )
            Text(
                text = "${state.progressPercent.coerceIn(1, 100)}%",
                color = Color(0xFFF8FAFC),
                fontSize = 11.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.testTag("ai_fix_progress_percent")
            )
        }
        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = state.title,
                color = Color(0xFFF8FAFC),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.stageLabel,
                color = Color(0xFF2DD4BF),
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF1E293B),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = state.targetSummary,
            color = Color(0xFFCBD5E1),
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace,
            maxLines = 4,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(12.dp)
        )
    }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        LinearProgressIndicator(
            progress = { animatedProgress },
            color = Color(0xFF2DD4BF),
            trackColor = Color(0xFF1E293B),
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(999.dp))
                .testTag("ai_fix_progress_bar")
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${state.issueCount} issue(s) · ${state.progressPercent.coerceIn(1, 100)}%",
                color = Color(0xFF94A3B8),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = if (state.receivedChars > 0) {
                    "${AiProgressCalculator.formatBytes(state.receivedChars)} · ~${state.estimatedTokens} tok"
                } else {
                    "Awaiting stream…"
                },
                color = Color(0xFF64748B),
                fontSize = 11.sp,
                fontFamily = FontFamily.Monospace
            )
        }
    }

    OutlinedButton(
        onClick = onCancel,
        border = BorderStroke(1.dp, Color(0xFF475569)),
        modifier = Modifier
            .fillMaxWidth()
            .defaultMinSize(minHeight = 48.dp)
            .testTag("ai_fix_cancel_btn")
    ) {
        Icon(
            imageVector = Icons.Default.Close,
            contentDescription = null,
            tint = Color(0xFFCBD5E1),
            modifier = Modifier.size(16.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text("Cancel Analysis", color = Color(0xFFE2E8F0))
    }
}

@Composable
private fun ReadyPatchProposalContent(
    proposal: AiFixProposal,
    onApplyPatch: () -> Unit,
    onDismiss: () -> Unit,
    onSendToChat: () -> Unit,
    onOpenFileInCode: (String) -> Unit
) {
    // Header
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = Color(0xFF065F46).copy(alpha = 0.55f),
            border = BorderStroke(1.dp, Color(0xFF34D399).copy(alpha = 0.55f)),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = "Suggested patch ready",
                    tint = Color(0xFF34D399),
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = proposal.title,
                color = Color(0xFFF8FAFC),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "${proposal.patchFiles.size} file(s) • +${proposal.totalAddedLines} / -${proposal.totalRemovedLines} • ${proposal.durationMs}ms",
                color = Color(0xFF94A3B8),
                fontSize = 11.5.sp,
                fontFamily = FontFamily.Monospace,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        IconButton(
            onClick = onDismiss,
            modifier = Modifier.testTag("ai_fix_close_btn")
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "Close patch preview",
                tint = Color(0xFF94A3B8)
            )
        }
    }

    // Root cause card
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = Color(0xFF064E3B).copy(alpha = 0.36f),
        border = BorderStroke(1.dp, Color(0xFF2DD4BF).copy(alpha = 0.4f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_fix_root_cause_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = "ROOT CAUSE & PATCH SUMMARY",
                color = Color(0xFF2DD4BF),
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            )
            Text(
                text = proposal.rootCause,
                color = Color(0xFFECFDF5),
                fontSize = 12.5.sp,
                lineHeight = 18.sp
            )
            if (proposal.summary != proposal.rootCause) {
                Text(
                    text = proposal.summary,
                    color = Color(0xFF99F6E4),
                    fontSize = 11.5.sp,
                    lineHeight = 16.sp
                )
            }
        }
    }

    // File Diff List
    LazyColumn(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(max = 290.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(proposal.patchFiles, key = { it.path }) { fileChange ->
            PatchFileDiffCard(
                fileChange = fileChange,
                initiallyExpanded = proposal.patchFiles.size <= 2,
                onOpenFileInCode = { onOpenFileInCode(fileChange.path) }
            )
        }
    }

    // Actions
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        OutlinedButton(
            onClick = onSendToChat,
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("ai_fix_send_to_chat_btn")
        ) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.Message,
                contentDescription = "Discuss in Chat",
                tint = Color(0xFF94A3B8),
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text("Chat", color = Color(0xFFCBD5E1), fontSize = 12.5.sp)
        }

        Button(
            onClick = onApplyPatch,
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF10B981),
                contentColor = Color(0xFF042F2E)
            ),
            modifier = Modifier
                .weight(1f)
                .defaultMinSize(minHeight = 48.dp)
                .testTag("ai_fix_apply_patch_btn")
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = "Apply Patch & Check",
                fontWeight = FontWeight.Bold,
                fontSize = 13.5.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun PatchFileDiffCard(
    fileChange: AiPatchFileChange,
    initiallyExpanded: Boolean,
    onOpenFileInCode: () -> Unit
) {
    var expanded by remember(fileChange.path) { mutableStateOf(initiallyExpanded) }

    Surface(
        shape = RoundedCornerShape(10.dp),
        color = Color(0xFF0B111A),
        border = BorderStroke(1.dp, Color(0xFF1E293B)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .size(28.dp)
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (expanded) "Collapse diff" else "Expand diff",
                        tint = Color(0xFF94A3B8),
                        modifier = Modifier.size(18.dp)
                    )
                }

                Text(
                    text = fileChange.path,
                    color = Color(0xFFE2E8F0),
                    fontSize = 12.sp,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = Color(0xFF14532D).copy(alpha = 0.55f)
                ) {
                    Text(
                        text = "+${fileChange.addedLines}",
                        color = Color(0xFF86EFAC),
                        fontSize = 10.sp,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                if (fileChange.removedLines > 0) {
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = Color(0xFF7F1D1D).copy(alpha = 0.55f)
                    ) {
                        Text(
                            text = "-${fileChange.removedLines}",
                            color = Color(0xFFFCA5A5),
                            fontSize = 10.sp,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }

                if (!fileChange.isNewFile) {
                    IconButton(
                        onClick = onOpenFileInCode,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .size(28.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Code,
                            contentDescription = "Open ${fileChange.path} in Code editor",
                            tint = Color(0xFF60A5FA),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = expanded && fileChange.diffLines.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFF040A14))
                        .horizontalScroll(rememberScrollState())
                        .padding(vertical = 6.dp)
                ) {
                    Column {
                        fileChange.diffLines.forEach { diff ->
                            val (prefix, textColor, bgColor) = when (diff.kind) {
                                DiffLineKind.ADDED -> Triple(
                                    "+",
                                    Color(0xFF86EFAC),
                                    Color(0xFF14532D).copy(alpha = 0.35f)
                                )
                                DiffLineKind.REMOVED -> Triple(
                                    "-",
                                    Color(0xFFFCA5A5),
                                    Color(0xFF7F1D1D).copy(alpha = 0.35f)
                                )
                                DiffLineKind.UNCHANGED -> Triple(
                                    " ",
                                    Color(0xFF94A3B8),
                                    Color.Transparent
                                )
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(bgColor)
                                    .padding(horizontal = 10.dp, vertical = 1.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = diff.lineNumber.toString().padStart(3, ' '),
                                    color = Color(0xFF475569),
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                                Text(
                                    text = "$prefix ${diff.text}",
                                    color = textColor,
                                    fontSize = 11.sp,
                                    fontFamily = FontFamily.Monospace
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppliedFixContent(
    state: AiFixUiState.Applied,
    onUndoPatch: () -> Unit,
    onFixRemaining: () -> Unit,
    onOpenPreview: () -> Unit,
    onDone: () -> Unit
) {
    val isClean = state.remainingErrors == 0
    val statusColor = if (isClean) Color(0xFF34D399) else Color(0xFFFBBF24)

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = if (isClean) Icons.Default.CheckCircle else Icons.Default.WarningAmber,
            contentDescription = null,
            tint = statusColor,
            modifier = Modifier.size(30.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = if (isClean) "Patch Applied • Checks Clean" else "Patch Applied • ${state.remainingErrors} issue(s) remain",
                color = Color(0xFFF8FAFC),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Updated ${state.patchedFilePaths.joinToString(", ")}",
                color = Color(0xFF94A3B8),
                fontSize = 12.sp,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (state.canUndo) {
            OutlinedButton(
                onClick = onUndoPatch,
                border = BorderStroke(1.dp, Color(0xFF475569)),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ai_fix_undo_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Undo,
                    contentDescription = null,
                    tint = Color(0xFFFCA5A5),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Undo", color = Color(0xFFFCA5A5))
            }
        }

        if (!isClean) {
            OutlinedButton(
                onClick = onFixRemaining,
                border = BorderStroke(1.dp, Color(0xFFFBBF24).copy(alpha = 0.6f)),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ai_fix_remaining_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFFFBBF24),
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Fix Remaining", color = Color(0xFFFDE68A), fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedButton(
                onClick = onOpenPreview,
                border = BorderStroke(1.dp, Color(0xFF38BDF8).copy(alpha = 0.55f)),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ai_fix_open_preview_btn")
            ) {
                Text("Open Preview", color = Color(0xFF7DD3FC), fontWeight = FontWeight.SemiBold)
            }
        }

        Button(
            onClick = onDone,
            colors = ButtonDefaults.buttonColors(
                containerColor = statusColor,
                contentColor = Color(0xFF0F172A)
            ),
            modifier = Modifier
                .defaultMinSize(minHeight = 48.dp)
                .testTag("ai_fix_done_btn")
        ) {
            Text("Done", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FixErrorContent(
    state: AiFixUiState.Error,
    onRetry: () -> Unit,
    onOpenSettings: () -> Unit,
    onSendToChat: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Default.ErrorOutline,
            contentDescription = null,
            tint = Color(0xFFF87171),
            modifier = Modifier.size(28.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = state.title,
                color = Color(0xFFF8FAFC),
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = state.message,
                color = Color(0xFFFCA5A5),
                fontSize = 12.5.sp,
                lineHeight = 17.sp
            )
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            onClick = onDismiss,
            border = BorderStroke(1.dp, Color(0xFF475569)),
            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
        ) {
            Text("Close", color = Color(0xFFCBD5E1))
        }

        if (state.needsApiKey) {
            Button(
                onClick = onOpenSettings,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF38BDF8), contentColor = Color(0xFF0F172A)),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ai_fix_open_settings_btn")
            ) {
                Icon(Icons.Default.Settings, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Open Settings", fontWeight = FontWeight.Bold)
            }
        } else {
            OutlinedButton(
                onClick = onSendToChat,
                border = BorderStroke(1.dp, Color(0xFF334155)),
                modifier = Modifier.defaultMinSize(minHeight = 48.dp)
            ) {
                Text("Chat", color = Color(0xFFCBD5E1))
            }
            Button(
                onClick = onRetry,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF2DD4BF), contentColor = Color(0xFF042F2E)),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("ai_fix_retry_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry", fontWeight = FontWeight.Bold)
            }
        }
    }
}
