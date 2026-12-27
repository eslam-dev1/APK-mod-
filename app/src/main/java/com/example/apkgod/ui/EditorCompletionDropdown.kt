package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.example.apkgod.data.CodeContext
import com.example.apkgod.data.CodeSuggestion
import com.example.apkgod.data.SuggestionKind

@Composable
fun EditorCompletionDropdown(
    visible: Boolean,
    context: CodeContext,
    suggestions: List<CodeSuggestion>,
    typedPrefix: String,
    isAiLoading: Boolean,
    offset: IntOffset,
    dropdownWidthDp: Int,
    editorScheme: EditorColorScheme,
    onSelectSuggestion: (CodeSuggestion) -> Unit,
    onRequestAi: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    maxListHeightDp: Int = 220
) {
    AnimatedVisibility(
        visible = visible && (suggestions.isNotEmpty() || isAiLoading),
        enter = fadeIn() + scaleIn(initialScale = 0.96f),
        exit = fadeOut() + scaleOut(targetScale = 0.96f),
        modifier = modifier
            .offset { offset }
            .zIndex(10f)
    ) {
        val containerColor = if (editorScheme.isDark) {
            Color(0xFF161B26)
        } else {
            Color(0xFFFFFFFF)
        }
        val headerColor = if (editorScheme.isDark) {
            Color(0xFF1E2636)
        } else {
            Color(0xFFF1F5F9)
        }
        val titleColor = if (editorScheme.isDark) Color(0xFFF8FAFC) else Color(0xFF0F172A)
        val mutedColor = if (editorScheme.isDark) Color(0xFF94A3B8) else Color(0xFF475569)
        val borderColor = if (editorScheme.isDark) {
            editorScheme.borderColor.copy(alpha = 0.95f)
        } else {
            Color(0xFFCBD5E1)
        }

        Surface(
            shape = RoundedCornerShape(12.dp),
            color = containerColor,
            border = BorderStroke(1.dp, borderColor),
            shadowElevation = 10.dp,
            tonalElevation = 6.dp,
            modifier = Modifier
                .width(dropdownWidthDp.dp)
                .testTag("editor_completion_dropdown")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Header strip
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(headerColor)
                        .padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = context.displayName,
                                color = MaterialTheme.colorScheme.primary,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = if (isAiLoading) {
                                "Fetching AI suggestions..."
                            } else {
                                "${suggestions.size} suggestions"
                            },
                            color = mutedColor,
                            fontSize = 10.5.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(enabled = !isAiLoading, onClick = onRequestAi)
                                .testTag("dropdown_ai_suggest_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                if (isAiLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(11.dp),
                                        strokeWidth = 1.5.dp,
                                        color = MaterialTheme.colorScheme.secondary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = "Request AI completions",
                                        tint = MaterialTheme.colorScheme.secondary,
                                        modifier = Modifier.size(12.dp)
                                    )
                                }
                                Text(
                                    text = "AI",
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .size(30.dp)
                                .testTag("close_completion_dropdown_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Dismiss code completions",
                                tint = mutedColor,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }

                HorizontalDivider(color = borderColor.copy(alpha = 0.6f))

                if (suggestions.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = maxListHeightDp.coerceAtLeast(100).dp),
                        contentPadding = PaddingValues(vertical = 4.dp)
                    ) {
                        itemsIndexed(
                            items = suggestions,
                            key = { index, item -> "${item.kind.name}_${item.label}_$index" }
                        ) { index, suggestion ->
                            CompletionDropdownRow(
                                suggestion = suggestion,
                                typedPrefix = typedPrefix,
                                isTopMatch = index == 0,
                                titleColor = titleColor,
                                mutedColor = mutedColor,
                                accentHighlight = MaterialTheme.colorScheme.primary,
                                onClick = { onSelectSuggestion(suggestion) },
                                modifier = Modifier.testTag("completion_dropdown_item_$index")
                            )
                            if (index < suggestions.lastIndex) {
                                HorizontalDivider(
                                    color = borderColor.copy(alpha = 0.28f),
                                    modifier = Modifier.padding(horizontal = 10.dp)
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
private fun CompletionDropdownRow(
    suggestion: CodeSuggestion,
    typedPrefix: String,
    isTopMatch: Boolean,
    titleColor: Color,
    mutedColor: Color,
    accentHighlight: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val badgeColor = suggestionKindColor(suggestion.kind)
    val highlightedLabel = remember(suggestion.label, typedPrefix, titleColor, accentHighlight) {
        val cleanPrefix = typedPrefix.removePrefix("<")
        val matchIdx = if (cleanPrefix.isNotEmpty()) {
            suggestion.label.indexOf(cleanPrefix, ignoreCase = true)
        } else {
            -1
        }
        buildAnnotatedString {
            if (matchIdx >= 0 && cleanPrefix.isNotEmpty()) {
                val end = (matchIdx + cleanPrefix.length).coerceAtMost(suggestion.label.length)
                withStyle(SpanStyle(color = titleColor)) {
                    append(suggestion.label.substring(0, matchIdx))
                }
                withStyle(SpanStyle(color = accentHighlight, fontWeight = FontWeight.Bold)) {
                    append(suggestion.label.substring(matchIdx, end))
                }
                withStyle(SpanStyle(color = titleColor)) {
                    append(suggestion.label.substring(end))
                }
            } else {
                withStyle(SpanStyle(color = titleColor)) {
                    append(suggestion.label)
                }
            }
        }
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .background(
                if (isTopMatch) accentHighlight.copy(alpha = 0.09f) else Color.Transparent
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(5.dp),
            color = badgeColor.copy(alpha = 0.16f),
            border = BorderStroke(0.75.dp, badgeColor.copy(alpha = 0.4f))
        ) {
            Text(
                text = suggestion.kind.badge,
                color = badgeColor,
                fontSize = 9.5.sp,
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace,
                modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = highlightedLabel,
                fontSize = 12.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = if (isTopMatch) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = suggestion.detail,
                color = mutedColor,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (isTopMatch) {
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = "Tap",
                color = accentHighlight.copy(alpha = 0.85f),
                fontSize = 9.5.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

fun suggestionKindColor(kind: SuggestionKind): Color = when (kind) {
    SuggestionKind.TAG -> Color(0xFF0EA5E9)
    SuggestionKind.ATTRIBUTE -> Color(0xFFD97706)
    SuggestionKind.CSS_PROPERTY -> Color(0xFF10B981)
    SuggestionKind.CSS_VALUE -> Color(0xFF8B5CF6)
    SuggestionKind.JS_SNIPPET -> Color(0xFFEC4899)
    SuggestionKind.KOTLIN_SNIPPET -> Color(0xFFA855F7)
    SuggestionKind.KOTLIN_KEYWORD -> Color(0xFFF472B6)
    SuggestionKind.KOTLIN_SYMBOL -> Color(0xFF38BDF8)
    SuggestionKind.KOTLIN_MEMBER -> Color(0xFF60A5FA)
    SuggestionKind.KOTLIN_ANNOTATION -> Color(0xFFFB923C)
    SuggestionKind.JAVA_SNIPPET -> Color(0xFFF97316)
    SuggestionKind.XML_SNIPPET -> Color(0xFF34D399)
    SuggestionKind.XML_VALUE -> Color(0xFF2DD4BF)
    SuggestionKind.AI -> Color(0xFF6366F1)
}
