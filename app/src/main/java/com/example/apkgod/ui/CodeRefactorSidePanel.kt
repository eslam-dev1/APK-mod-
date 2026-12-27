package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.AiRefactorUiState
import com.example.apkgod.data.DiffLine
import com.example.apkgod.data.DiffLineKind
import com.example.apkgod.data.RefactorGoal
import com.example.apkgod.data.RefactorProposal
import com.example.apkgod.data.RefactorScope
import com.example.apkgod.ui.theme.LocalAppAccentPalette

private enum class ProposalViewTab {
    DIFF,
    OPTIMIZED
}

@Composable
fun CodeRefactorSidePanel(
    activeFilePath: String,
    fullCode: String,
    selectedCode: String,
    selectionStart: Int,
    selectionEnd: Int,
    state: AiRefactorUiState,
    onRequestRefactor: (filePath: String, codeSnippet: String, scope: RefactorScope, goal: RefactorGoal, customInstruction: String, selStart: Int, selEnd: Int) -> Unit,
    onApplyProposal: (RefactorProposal) -> Unit,
    onCancelRefactor: () -> Unit,
    onDismissPanel: () -> Unit,
    onRetryRefactor: () -> Unit,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accentPalette = LocalAppAccentPalette.current
    val clipboardManager = LocalClipboardManager.current

    val hasSelection = selectedCode.isNotBlank() && selectionEnd > selectionStart
    var chosenScope by remember(hasSelection) {
        mutableStateOf(if (hasSelection) RefactorScope.SELECTION else RefactorScope.CURRENT_FILE)
    }
    var chosenGoal by remember { mutableStateOf(RefactorGoal.OPTIMIZE_PERFORMANCE) }
    var customInstruction by remember { mutableStateOf("") }
    var activeProposalTab by remember { mutableStateOf(ProposalViewTab.DIFF) }

    Surface(
        modifier = modifier
            .testTag("code_refactor_side_panel"),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 3.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(accentPalette.softBox),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = accentPalette.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "AI Refactor Assistant",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = activeFilePath.substringAfterLast('/'),
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                IconButton(
                    onClick = onDismissPanel,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_refactor_panel_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close Refactor Panel",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                modifier = Modifier.padding(bottom = 10.dp)
            )

            // Content Area depending on State
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (state) {
                    is AiRefactorUiState.Idle -> {
                        RefactorConfigView(
                            activeFilePath = activeFilePath,
                            fullCode = fullCode,
                            selectedCode = selectedCode,
                            hasSelection = hasSelection,
                            chosenScope = chosenScope,
                            onSelectScope = { chosenScope = it },
                            chosenGoal = chosenGoal,
                            onSelectGoal = { chosenGoal = it },
                            customInstruction = customInstruction,
                            onCustomInstructionChange = { customInstruction = it },
                            onTriggerRefactor = {
                                val targetSnippet = if (chosenScope == RefactorScope.SELECTION && hasSelection) {
                                    selectedCode
                                } else {
                                    fullCode
                                }
                                onRequestRefactor(
                                    activeFilePath,
                                    targetSnippet,
                                    chosenScope,
                                    chosenGoal,
                                    customInstruction,
                                    if (chosenScope == RefactorScope.SELECTION) selectionStart else 0,
                                    if (chosenScope == RefactorScope.SELECTION) selectionEnd else fullCode.length
                                )
                            }
                        )
                    }

                    is AiRefactorUiState.Analyzing -> {
                        RefactorAnalyzingView(
                            state = state,
                            onCancel = onCancelRefactor
                        )
                    }

                    is AiRefactorUiState.Ready -> {
                        RefactorProposalReadyView(
                            proposal = state.proposal,
                            activeTab = activeProposalTab,
                            onSelectTab = { activeProposalTab = it },
                            onApply = { onApplyProposal(state.proposal) },
                            onCopyCode = {
                                clipboardManager.setText(AnnotatedString(state.proposal.optimizedSnippet))
                                onShowToast("Copied optimized code to clipboard")
                            },
                            onDiscard = onDismissPanel
                        )
                    }

                    is AiRefactorUiState.Applied -> {
                        RefactorAppliedView(
                            state = state,
                            onRefactorAgain = onDismissPanel
                        )
                    }

                    is AiRefactorUiState.Error -> {
                        RefactorErrorView(
                            errorMessage = state.message,
                            needsApiKey = state.needsApiKey,
                            onRetry = onRetryRefactor,
                            onDismiss = onDismissPanel
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RefactorConfigView(
    activeFilePath: String,
    fullCode: String,
    selectedCode: String,
    hasSelection: Boolean,
    chosenScope: RefactorScope,
    onSelectScope: (RefactorScope) -> Unit,
    chosenGoal: RefactorGoal,
    onSelectGoal: (RefactorGoal) -> Unit,
    customInstruction: String,
    onCustomInstructionChange: (String) -> Unit,
    onTriggerRefactor: () -> Unit
) {
    val scrollState = rememberScrollState()
    val accentPalette = LocalAppAccentPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(scrollState),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Scope Selector Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Text(
                    text = "Refactoring Scope",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = chosenScope == RefactorScope.SELECTION,
                        onClick = {
                            if (hasSelection) onSelectScope(RefactorScope.SELECTION)
                        },
                        enabled = hasSelection,
                        label = {
                            val count = if (hasSelection) selectedCode.lines().size else 0
                            Text("Selection ($count ${if (count == 1) "line" else "lines"})")
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentPalette.softBox,
                            selectedLabelColor = accentPalette.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                            .testTag("refactor_scope_selection_chip")
                    )

                    FilterChip(
                        selected = chosenScope == RefactorScope.CURRENT_FILE,
                        onClick = { onSelectScope(RefactorScope.CURRENT_FILE) },
                        label = {
                            val count = fullCode.lines().size
                            Text("Full File ($count ${if (count == 1) "line" else "lines"})")
                        },
                        leadingIcon = {
                            Icon(Icons.Default.Description, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentPalette.softBox,
                            selectedLabelColor = accentPalette.primary
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .weight(1f)
                            .testTag("refactor_scope_file_chip")
                    )
                }

                if (!hasSelection && chosenScope == RefactorScope.CURRENT_FILE) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tip: Highlight specific lines in the editor to refactor only that snippet.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontSize = 11.sp
                    )
                }
            }
        }

        // Goals Selector
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Optimization Goal",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            val goals = RefactorGoal.entries
            goals.forEach { goal ->
                val isSelected = goal == chosenGoal
                Surface(
                    onClick = { onSelectGoal(goal) },
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) accentPalette.softBox else MaterialTheme.colorScheme.surface,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .minimumInteractiveComponentSize()
                        .testTag("refactor_goal_chip_${goal.id}")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val icon = when (goal) {
                            RefactorGoal.OPTIMIZE_PERFORMANCE -> Icons.Default.Speed
                            RefactorGoal.CLEAN_ARCHITECTURE -> Icons.Default.Tune
                            RefactorGoal.BUG_PROOFING -> Icons.Default.Security
                            RefactorGoal.MODERNIZE_COMPOSE -> Icons.Default.AutoAwesome
                            RefactorGoal.ADD_DOCS -> Icons.Default.Description
                            RefactorGoal.CUSTOM -> Icons.Default.Code
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isSelected) accentPalette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = goal.title,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold,
                                color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = goal.description,
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }
        }

        // Custom Instructions field (always accessible or highlighted when CUSTOM is chosen)
        AnimatedVisibility(visible = chosenGoal == RefactorGoal.CUSTOM || customInstruction.isNotBlank()) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Custom Instructions",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = customInstruction,
                    onValueChange = onCustomInstructionChange,
                    placeholder = { Text("E.g., Convert to sealed interface or replace loop with fold...", fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("refactor_custom_input"),
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accentPalette.primary
                    ),
                    maxLines = 3
                )
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        // Trigger Button
        Button(
            onClick = onTriggerRefactor,
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentPalette.primary,
                contentColor = accentPalette.onPrimary
            ),
            modifier = Modifier
                .fillMaxWidth()
                .minimumInteractiveComponentSize()
                .height(48.dp)
                .testTag("analyze_refactor_btn")
        ) {
            Icon(
                imageVector = Icons.Default.AutoAwesome,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Analyze & Refactor Code",
                fontWeight = FontWeight.Bold,
                fontSize = 14.sp
            )
        }
    }
}

@Composable
private fun RefactorAnalyzingView(
    state: AiRefactorUiState.Analyzing,
    onCancel: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(CircleShape)
                .background(accentPalette.softBox),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(44.dp),
                color = accentPalette.primary,
                strokeWidth = 3.dp
            )
        }

        Spacer(modifier = Modifier.height(18.dp))

        Text(
            text = "Refactoring with AI…",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Optimizing for ${state.goal.title} (${state.scope.label.lowercase()})",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        if (state.targetPreview.isNotBlank()) {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = "Analyzing snippet:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = state.targetPreview,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        OutlinedButton(
            onClick = onCancel,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("cancel_refactor_btn")
        ) {
            Text("Cancel Analysis")
        }
    }
}

@Composable
private fun RefactorProposalReadyView(
    proposal: RefactorProposal,
    activeTab: ProposalViewTab,
    onSelectTab: (ProposalViewTab) -> Unit,
    onApply: () -> Unit,
    onCopyCode: () -> Unit,
    onDiscard: () -> Unit
) {
    val scrollState = rememberScrollState()
    val accentPalette = LocalAppAccentPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .animateContentSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Summary & Diff Pill Header
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = proposal.goal.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = accentPalette.primary
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = "+${proposal.addedLines}",
                                color = Color(0xFF10B981),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = "-${proposal.removedLines}",
                                color = MaterialTheme.colorScheme.error,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = "${proposal.durationMs}ms",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = proposal.explanation,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 18.sp
                )

                if (proposal.keyImprovements.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        proposal.keyImprovements.take(4).forEach { item ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = item,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // View Tabs (Diff View vs Optimized Code)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilterChip(
                selected = activeTab == ProposalViewTab.DIFF,
                onClick = { onSelectTab(ProposalViewTab.DIFF) },
                label = { Text("Diff View (${proposal.diffLines.size} lines)") },
                leadingIcon = {
                    Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accentPalette.softBox,
                    selectedLabelColor = accentPalette.primary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .weight(1f)
                    .testTag("refactor_tab_diff")
            )

            FilterChip(
                selected = activeTab == ProposalViewTab.OPTIMIZED,
                onClick = { onSelectTab(ProposalViewTab.OPTIMIZED) },
                label = { Text("Optimized Code") },
                leadingIcon = {
                    Icon(Icons.Default.Code, contentDescription = null, modifier = Modifier.size(16.dp))
                },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = accentPalette.softBox,
                    selectedLabelColor = accentPalette.primary
                ),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .weight(1f)
                    .testTag("refactor_tab_optimized")
            )
        }

        // Code / Diff Display Box
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(8.dp)
            ) {
                when (activeTab) {
                    ProposalViewTab.DIFF -> {
                        DiffLinesViewer(diffLines = proposal.diffLines)
                    }

                    ProposalViewTab.OPTIMIZED -> {
                        SelectionContainer {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .verticalScroll(rememberScrollState())
                                    .horizontalScroll(rememberScrollState())
                            ) {
                                Text(
                                    text = proposal.optimizedSnippet,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom Action Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onCopyCode,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(44.dp)
                    .testTag("copy_refactor_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.ContentCopy,
                    contentDescription = "Copy Code",
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text("Copy", fontSize = 12.sp)
            }

            OutlinedButton(
                onClick = onDiscard,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .height(44.dp)
                    .testTag("discard_refactor_btn")
            ) {
                Text("Discard", fontSize = 12.sp)
            }

            Button(
                onClick = onApply,
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPalette.primary,
                    contentColor = accentPalette.onPrimary
                ),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .weight(1f)
                    .height(44.dp)
                    .testTag("apply_refactor_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Apply to Editor", fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun DiffLinesViewer(diffLines: List<DiffLine>) {
    val vertScroll = rememberScrollState()
    val horizScroll = rememberScrollState()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(vertScroll)
            .horizontalScroll(horizScroll)
    ) {
        if (diffLines.isEmpty()) {
            Text(
                text = "No diff lines generated.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            diffLines.forEach { line ->
                val bg = when (line.kind) {
                    DiffLineKind.ADDED -> Color(0xFF10B981).copy(alpha = 0.16f)
                    DiffLineKind.REMOVED -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.38f)
                    DiffLineKind.UNCHANGED -> Color.Transparent
                }
                val prefix = when (line.kind) {
                    DiffLineKind.ADDED -> "+"
                    DiffLineKind.REMOVED -> "-"
                    DiffLineKind.UNCHANGED -> " "
                }
                val textColor = when (line.kind) {
                    DiffLineKind.ADDED -> Color(0xFF10B981)
                    DiffLineKind.REMOVED -> MaterialTheme.colorScheme.error
                    DiffLineKind.UNCHANGED -> MaterialTheme.colorScheme.onSurfaceVariant
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(bg)
                        .padding(horizontal = 4.dp, vertical = 1.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${line.lineNumber.toString().padStart(3, ' ')} $prefix ",
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = textColor.copy(alpha = 0.8f)
                    )
                    Text(
                        text = line.text,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        color = if (line.kind == DiffLineKind.UNCHANGED) MaterialTheme.colorScheme.onSurface else textColor
                    )
                }
            }
        }
    }
}

@Composable
private fun RefactorAppliedView(
    state: AiRefactorUiState.Applied,
    onRefactorAgain: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(Color(0xFF10B981).copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = null,
                tint = Color(0xFF10B981),
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Refactoring Applied!",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = "Applied ${state.goal.title} changes to ${state.filePath.substringAfterLast('/')}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(20.dp))

        Button(
            onClick = onRefactorAgain,
            shape = RoundedCornerShape(12.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = accentPalette.primary,
                contentColor = accentPalette.onPrimary
            ),
            modifier = Modifier
                .minimumInteractiveComponentSize()
                .testTag("refactor_another_btn")
        ) {
            Text("Refactor Another Snippet")
        }
    }
}

@Composable
private fun RefactorErrorView(
    errorMessage: String,
    needsApiKey: Boolean,
    onRetry: () -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(64.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.ErrorOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(36.dp)
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        Text(
            text = "Refactoring Failed",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = errorMessage,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 8.dp)
        )

        Spacer(modifier = Modifier.height(20.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            OutlinedButton(
                onClick = onDismiss,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text("Dismiss")
            }

            Button(
                onClick = onRetry,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("retry_refactor_btn")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}
