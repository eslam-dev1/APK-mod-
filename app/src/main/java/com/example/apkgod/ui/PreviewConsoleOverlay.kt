package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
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
import com.example.apkgod.viewmodel.ConsoleLogEntry
import com.example.apkgod.viewmodel.ConsoleLogLevel

@Composable
fun PreviewConsoleOverlay(
    logs: List<ConsoleLogEntry>,
    onClear: () -> Unit,
    onClose: () -> Unit,
    onFixError: (ConsoleLogEntry) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var errorsOnly by remember { mutableStateOf(false) }
    val errorCount = remember(logs) { logs.count { it.level == ConsoleLogLevel.ERROR } }
    val visibleLogs = remember(logs, errorsOnly) {
        if (errorsOnly) logs.filter { it.level == ConsoleLogLevel.ERROR } else logs
    }
    val listState = rememberLazyListState()

    LaunchedEffect(visibleLogs.size) {
        if (visibleLogs.isNotEmpty()) {
            listState.animateScrollToItem(visibleLogs.lastIndex)
        }
    }

    Surface(
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
        color = Color(0xFF0F172A),
        border = BorderStroke(1.dp, Color(0xFF334155)),
        shadowElevation = 12.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("preview_console_overlay")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 12.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Terminal,
                    contentDescription = null,
                    tint = Color(0xFF38BDF8),
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = "Console",
                    color = Color(0xFFF8FAFC),
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )

                Surface(
                    onClick = { errorsOnly = false },
                    shape = RoundedCornerShape(999.dp),
                    color = if (!errorsOnly) Color(0xFF38BDF8).copy(alpha = 0.2f) else Color(0xFF1E293B),
                    border = BorderStroke(1.dp, if (!errorsOnly) Color(0xFF38BDF8) else Color(0xFF334155)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_console_filter_all")
                ) {
                    Text(
                        text = "All (${logs.size})",
                        color = if (!errorsOnly) Color(0xFF7DD3FC) else Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Surface(
                    onClick = { errorsOnly = true },
                    shape = RoundedCornerShape(999.dp),
                    color = if (errorsOnly) Color(0xFFEF4444).copy(alpha = 0.22f) else Color(0xFF1E293B),
                    border = BorderStroke(
                        1.dp,
                        when {
                            errorsOnly -> Color(0xFFEF4444)
                            errorCount > 0 -> Color(0xFFEF4444).copy(alpha = 0.6f)
                            else -> Color(0xFF334155)
                        }
                    ),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_console_filter_errors")
                ) {
                    Text(
                        text = "Errors ($errorCount)",
                        color = if (errorsOnly || errorCount > 0) Color(0xFFFCA5A5) else Color(0xFF94A3B8),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }

                Box(modifier = Modifier.weight(1f))

                IconButton(
                    onClick = onClear,
                    enabled = logs.isNotEmpty(),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_console_clear_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Clear console logs",
                        tint = if (logs.isNotEmpty()) Color(0xFFCBD5E1) else Color(0xFF475569),
                        modifier = Modifier.size(18.dp)
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("preview_console_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close console overlay",
                        tint = Color(0xFFCBD5E1),
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            HorizontalDivider(color = Color(0xFF1E293B))

            if (visibleLogs.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (errorsOnly) "No runtime errors reported." else "Interact with the preview to see console events.",
                        color = Color(0xFF64748B),
                        fontSize = 12.sp,
                        fontFamily = FontFamily.Monospace
                    )
                }
            } else {
                LazyColumn(
                    state = listState,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp, max = 220.dp)
                ) {
                    items(visibleLogs, key = { it.id }) { entry ->
                        val (dotColor, textColor) = when (entry.level) {
                            ConsoleLogLevel.ERROR -> Color(0xFFEF4444) to Color(0xFFFCA5A5)
                            ConsoleLogLevel.WARNING -> Color(0xFFF59E0B) to Color(0xFFFDE68A)
                            ConsoleLogLevel.DEBUG -> Color(0xFF818CF8) to Color(0xFFC7D2FE)
                            ConsoleLogLevel.TIP -> Color(0xFF34D399) to Color(0xFFA7F3D0)
                            ConsoleLogLevel.LOG -> Color(0xFF38BDF8) to Color(0xFFE2E8F0)
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFF1E293B).copy(alpha = 0.55f))
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(top = 5.dp)
                                    .size(7.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = entry.message,
                                    color = textColor,
                                    fontSize = 11.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    lineHeight = 16.sp
                                )
                                if (entry.sourceId.isNotBlank()) {
                                    Text(
                                        text = "${entry.sourceId.substringAfterLast('/')}:${entry.lineNumber.coerceAtLeast(1)}",
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                        fontSize = 10.sp,
                                        fontFamily = FontFamily.Monospace,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            if (entry.level == ConsoleLogLevel.ERROR) {
                                Surface(
                                    onClick = { onFixError(entry) },
                                    shape = RoundedCornerShape(8.dp),
                                    color = Color(0xFFEF4444).copy(alpha = 0.18f),
                                    border = BorderStroke(1.dp, Color(0xFFEF4444).copy(alpha = 0.55f)),
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("preview_console_ai_fix_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoFixHigh,
                                            contentDescription = "Fix error with AI",
                                            tint = Color(0xFFFCA5A5),
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Text(
                                            text = "AI Fix",
                                            color = Color(0xFFFCA5A5),
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold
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
}
