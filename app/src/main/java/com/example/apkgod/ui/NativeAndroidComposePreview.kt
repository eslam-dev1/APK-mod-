package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Widgets
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.NativeAndroidPreviewDoc
import com.example.apkgod.data.NativeAndroidScreen
import com.example.apkgod.data.NativeButtonStyle
import com.example.apkgod.data.NativeUiNode
import com.example.apkgod.viewmodel.ConsoleLogLevel

@Composable
fun NativeAndroidComposePreview(
    doc: NativeAndroidPreviewDoc,
    refreshKey: Int,
    onLogEvent: (ConsoleLogLevel, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedScreenIndex by remember(doc, refreshKey) { mutableIntStateOf(0) }
    val safeScreenIndex = selectedScreenIndex.coerceIn(0, (doc.screens.size - 1).coerceAtLeast(0))
    val activeScreen: NativeAndroidScreen? = doc.screens.getOrNull(safeScreenIndex)
    val accentColor = remember(doc.accentColorArgb) { Color(doc.accentColorArgb) }
    val onAccentColor = remember(accentColor) {
        if (accentColor.luminance() > 0.55f) Color(0xFF0F172A) else Color.White
    }

    var previewDarkTheme by rememberSaveable { mutableStateOf(true) }
    val canvasBg = if (previewDarkTheme) Color(0xFF0B1220) else Color(0xFFF8FAFC)
    val cardBg = if (previewDarkTheme) Color(0xFF161F33) else Color.White
    val cardBorder = if (previewDarkTheme) Color(0xFF26334D) else Color(0xFFE2E8F0)
    val textPrimary = if (previewDarkTheme) Color(0xFFF8FAFC) else Color(0xFF0F172A)
    val textSecondary = if (previewDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val bodyTextColor = if (previewDarkTheme) Color(0xFFE2E8F0) else Color(0xFF1E293B)

    var lastFeedback by remember(doc, refreshKey) { mutableStateOf<String?>(null) }
    var activeNavTab by remember(doc, refreshKey, safeScreenIndex) { mutableIntStateOf(0) }
    var activeChipIndex by remember(doc, refreshKey, safeScreenIndex) { mutableIntStateOf(0) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0F172A))
            .testTag("native_android_preview_root")
    ) {
        // Header pill strip with mode toggle (Live Compose UI vs Files) & screen tabs
        Surface(
            color = Color(0xFF1E293B),
            border = BorderStroke(1.dp, Color(0xFF334155)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.Android,
                                contentDescription = null,
                                tint = Color(0xFF34D399),
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = doc.appName,
                            color = Color(0xFFF8FAFC),
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${if (doc.isComposeProject) "Compose UI" else "Android XML"} • ${doc.ktFileCount} KT • ${doc.xmlFileCount} XML",
                            color = Color(0xFF94A3B8),
                            fontSize = 10.5.sp,
                            fontFamily = FontFamily.Monospace,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { previewDarkTheme = !previewDarkTheme },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("native_android_theme_toggle_btn")
                    ) {
                        Icon(
                            imageVector = if (previewDarkTheme) Icons.Default.LightMode else Icons.Default.DarkMode,
                            contentDescription = if (previewDarkTheme) "Switch to Light preview" else "Switch to Dark preview",
                            tint = Color(0xFFCBD5E1),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (doc.screens.size > 1) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .testTag("native_android_screen_tabs"),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        doc.screens.forEachIndexed { idx, screen ->
                            val selected = idx == safeScreenIndex
                            Surface(
                                onClick = {
                                    selectedScreenIndex = idx
                                    lastFeedback = "Viewing screen: ${screen.name}"
                                },
                                shape = RoundedCornerShape(999.dp),
                                color = if (selected) accentColor else Color(0xFF0F172A),
                                border = BorderStroke(
                                    1.dp,
                                    if (selected) accentColor else Color(0xFF334155)
                                ),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("native_android_screen_chip_$idx")
                            ) {
                                Text(
                                    text = screen.name,
                                    color = if (selected) onAccentColor else Color(0xFFCBD5E1),
                                    fontSize = 11.sp,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (activeScreen != null) {
            val topBar = activeScreen.nodes.filterIsInstance<NativeUiNode.TopBar>().firstOrNull()
            val fab = activeScreen.nodes.filterIsInstance<NativeUiNode.Fab>().firstOrNull()
            val bottomNav = activeScreen.nodes.filterIsInstance<NativeUiNode.BottomNavBar>().firstOrNull()
            val bodyNodes = remember(activeScreen) {
                activeScreen.nodes.filter {
                    it !is NativeUiNode.TopBar &&
                        it !is NativeUiNode.Fab &&
                        it !is NativeUiNode.BottomNavBar
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(canvasBg)
            ) {
                Column(modifier = Modifier.fillMaxSize()) {
                    // Simulated Material 3 TopAppBar
                    Surface(
                        color = cardBg,
                        border = BorderStroke(1.dp, cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            if (topBar?.hasBack == true) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Back",
                                    tint = bodyTextColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(accentColor)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = topBar?.title ?: activeScreen.name,
                                    color = textPrimary,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = topBar?.subtitle?.ifBlank { activeScreen.sourceFile.substringAfterLast('/') }
                                        ?: activeScreen.sourceFile.substringAfterLast('/'),
                                    color = textSecondary,
                                    fontSize = 10.5.sp,
                                    fontFamily = FontFamily.Monospace,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accentColor.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = if (activeScreen.isXmlLayout) "XML" else "M3",
                                    color = accentColor,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    fontFamily = FontFamily.Monospace,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Body nodes
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(horizontal = 14.dp, vertical = 12.dp)
                            .padding(bottom = if (fab != null) 72.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        bodyNodes.forEachIndexed { idx, node ->
                            when (node) {
                                is NativeUiNode.SearchField -> {
                                    var query by remember(activeScreen.id, idx, refreshKey) { mutableStateOf("") }
                                    OutlinedTextField(
                                        value = query,
                                        onValueChange = {
                                            query = it
                                            lastFeedback = if (it.isBlank()) null else "Search: \"$it\""
                                        },
                                        placeholder = {
                                            Text(node.placeholder, color = Color(0xFF64748B), fontSize = 13.sp)
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Search",
                                                tint = Color(0xFF94A3B8),
                                                modifier = Modifier.size(18.dp)
                                            )
                                        },
                                        trailingIcon = {
                                            if (query.isNotEmpty()) {
                                                IconButton(onClick = { query = "" }) {
                                                    Icon(
                                                        imageVector = Icons.Default.Close,
                                                        contentDescription = "Clear search",
                                                        tint = Color(0xFF94A3B8),
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = cardBorder,
                                            focusedTextColor = textPrimary,
                                            unfocusedTextColor = textPrimary,
                                            focusedContainerColor = cardBg,
                                            unfocusedContainerColor = cardBg
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                is NativeUiNode.ChipRow -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .horizontalScroll(rememberScrollState()),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        node.labels.forEachIndexed { chipIdx, label ->
                                            val isChipSelected = chipIdx == activeChipIndex
                                            FilterChip(
                                                selected = isChipSelected,
                                                onClick = {
                                                    activeChipIndex = chipIdx
                                                    lastFeedback = "Filter selected: $label"
                                                    onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Chip '$label' selected")
                                                },
                                                label = { Text(label, fontSize = 12.sp) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = accentColor.copy(alpha = 0.22f),
                                                    selectedLabelColor = accentColor,
                                                    containerColor = cardBg,
                                                    labelColor = bodyTextColor
                                                )
                                            )
                                        }
                                    }
                                }

                                is NativeUiNode.Heading -> {
                                    Text(
                                        text = node.text,
                                        color = textPrimary,
                                        fontSize = if (node.level <= 1) 20.sp else 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                is NativeUiNode.BodyText -> {
                                    Text(
                                        text = node.text,
                                        color = if (node.isMuted) textSecondary else bodyTextColor,
                                        fontSize = if (node.isMuted) 12.sp else 13.5.sp,
                                        lineHeight = 19.sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                is NativeUiNode.TextInput -> {
                                    var text by remember(activeScreen.id, node.id, refreshKey) { mutableStateOf("") }
                                    OutlinedTextField(
                                        value = text,
                                        onValueChange = { text = it },
                                        label = { Text(node.label, fontSize = 12.sp) },
                                        placeholder = { Text(node.placeholder, color = textSecondary, fontSize = 12.5.sp) },
                                        singleLine = !node.isMultiline,
                                        minLines = if (node.isMultiline) 3 else 1,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = cardBorder,
                                            focusedLabelColor = accentColor,
                                            unfocusedLabelColor = textSecondary,
                                            focusedTextColor = textPrimary,
                                            unfocusedTextColor = textPrimary,
                                            focusedContainerColor = cardBg,
                                            unfocusedContainerColor = cardBg
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                is NativeUiNode.ButtonNode -> {
                                    val triggerClick = {
                                        lastFeedback = "Action tapped: ${node.label}"
                                        onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Button '${node.label}' tapped")
                                    }
                                    when (node.style) {
                                        NativeButtonStyle.FILLED -> Button(
                                            onClick = triggerClick,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = accentColor,
                                                contentColor = onAccentColor
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(node.label, fontWeight = FontWeight.SemiBold)
                                        }

                                        NativeButtonStyle.TONAL -> FilledTonalButton(
                                            onClick = triggerClick,
                                            colors = ButtonDefaults.filledTonalButtonColors(
                                                containerColor = accentColor.copy(alpha = 0.22f),
                                                contentColor = accentColor
                                            ),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(node.label, fontWeight = FontWeight.SemiBold)
                                        }

                                        NativeButtonStyle.OUTLINED -> OutlinedButton(
                                            onClick = triggerClick,
                                            border = BorderStroke(1.dp, cardBorder),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(node.label, color = bodyTextColor, fontWeight = FontWeight.SemiBold)
                                        }

                                        NativeButtonStyle.TEXT -> TextButton(
                                            onClick = triggerClick,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(node.label, color = accentColor, fontWeight = FontWeight.SemiBold)
                                        }
                                    }
                                }

                                is NativeUiNode.SwitchNode -> {
                                    var checked by remember(activeScreen.id, node.id, refreshKey) { mutableStateOf(node.initialChecked) }
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, cardBorder),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 6.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(
                                                text = node.label,
                                                color = bodyTextColor,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Medium
                                            )
                                            Switch(
                                                checked = checked,
                                                onCheckedChange = { next ->
                                                    checked = next
                                                    lastFeedback = "${node.label}: ${if (next) "ON" else "OFF"}"
                                                    onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Switch '${node.label}'=$next")
                                                }
                                            )
                                        }
                                    }
                                }

                                is NativeUiNode.CheckboxNode -> {
                                    var checked by remember(activeScreen.id, node.id, refreshKey) { mutableStateOf(node.initialChecked) }
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .defaultMinSize(minHeight = 48.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable {
                                                checked = !checked
                                                lastFeedback = "${node.label}: ${if (checked) "Checked" else "Unchecked"}"
                                            }
                                            .padding(horizontal = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Checkbox(
                                            checked = checked,
                                            onCheckedChange = { next ->
                                                checked = next
                                                lastFeedback = "${node.label}: ${if (next) "Checked" else "Unchecked"}"
                                            }
                                        )
                                        Text(
                                            text = node.label,
                                            color = bodyTextColor,
                                            fontSize = 13.sp
                                        )
                                    }
                                }

                                is NativeUiNode.SliderNode -> {
                                    val safeInitial = node.initialValue.takeIf { it.isFinite() }?.coerceIn(0f, 1f) ?: 0.5f
                                    var value by remember(activeScreen.id, node.id, safeInitial, refreshKey) { mutableFloatStateOf(safeInitial) }
                                    Column(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(node.label, color = textSecondary, fontSize = 12.sp)
                                            Text(
                                                text = "${(value * 100).toInt()}%",
                                                color = accentColor,
                                                fontSize = 12.sp,
                                                fontFamily = FontFamily.Monospace
                                            )
                                        }
                                        Slider(
                                            value = value.coerceIn(0f, 1f),
                                            onValueChange = { next ->
                                                if (next.isFinite()) {
                                                    val clamped = next.coerceIn(0f, 1f)
                                                    value = clamped
                                                    lastFeedback = "${node.label}: ${(clamped * 100).toInt()}%"
                                                }
                                            }
                                        )
                                    }
                                }

                                is NativeUiNode.ProgressNode -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(node.label, color = textSecondary, fontSize = 11.5.sp)
                                        LinearProgressIndicator(
                                            progress = { node.progress.coerceIn(0f, 1f) },
                                            color = accentColor,
                                            trackColor = cardBorder,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(6.dp)
                                                .clip(RoundedCornerShape(999.dp))
                                        )
                                    }
                                }

                                is NativeUiNode.CardNode -> {
                                    Surface(
                                        onClick = {
                                            lastFeedback = "Opened card: ${node.title}"
                                            onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Card '${node.title}' tapped")
                                        },
                                        shape = RoundedCornerShape(14.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(14.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Row(
                                                    modifier = Modifier.weight(1f),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(accentColor)
                                                    )
                                                    Text(
                                                        text = node.title,
                                                        color = textPrimary,
                                                        fontSize = 14.sp,
                                                        fontWeight = FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                if (node.badge.isNotBlank()) {
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = accentColor.copy(alpha = 0.16f)
                                                    ) {
                                                        Text(
                                                            text = node.badge,
                                                            color = accentColor,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Bold,
                                                            fontFamily = FontFamily.Monospace,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (node.body.isNotBlank()) {
                                                Text(
                                                    text = node.body,
                                                    color = textSecondary,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.ListSection -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        node.sampleItems.forEach { (itemTitle, itemSubtitle) ->
                                            Surface(
                                                onClick = {
                                                    lastFeedback = "Selected item: $itemTitle"
                                                    onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] List item '$itemTitle' tapped")
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                color = cardBg,
                                                border = BorderStroke(1.dp, cardBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .defaultMinSize(minHeight = 48.dp)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(8.dp)
                                                            .clip(CircleShape)
                                                            .background(accentColor)
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = itemTitle,
                                                            color = textPrimary,
                                                            fontSize = 13.sp,
                                                            fontWeight = FontWeight.SemiBold,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = itemSubtitle,
                                                            color = textSecondary,
                                                            fontSize = 11.5.sp,
                                                            maxLines = 2,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                    Icon(
                                                        imageVector = Icons.Default.ChevronRight,
                                                        contentDescription = null,
                                                        tint = textSecondary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.TopBar,
                                is NativeUiNode.Fab,
                                is NativeUiNode.BottomNavBar -> Unit
                            }
                        }

                        lastFeedback?.let { feedback ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF10B981).copy(alpha = 0.16f),
                                border = BorderStroke(1.dp, Color(0xFF10B981).copy(alpha = 0.45f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("native_android_feedback_banner")
                            ) {
                                Text(
                                    text = feedback,
                                    color = if (previewDarkTheme) Color(0xFF6EE7B7) else Color(0xFF065F46),
                                    fontSize = 12.sp,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }

                    if (bottomNav != null && bottomNav.tabs.isNotEmpty()) {
                        Surface(
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                horizontalArrangement = Arrangement.SpaceEvenly,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                bottomNav.tabs.forEachIndexed { tabIdx, tabLabel ->
                                    val selected = tabIdx == activeNavTab
                                    Surface(
                                        onClick = {
                                            activeNavTab = tabIdx
                                            lastFeedback = "Switched tab: $tabLabel"
                                            onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Nav tab '$tabLabel'")
                                        },
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (selected) accentColor.copy(alpha = 0.18f) else Color.Transparent,
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Text(
                                            text = tabLabel,
                                            color = if (selected) accentColor else textSecondary,
                                            fontSize = 11.5.sp,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (fab != null) {
                    val fabIcon = when (fab.iconHint) {
                        "edit" -> Icons.Default.Edit
                        "send" -> Icons.AutoMirrored.Filled.Send
                        "play" -> Icons.Default.PlayArrow
                        else -> Icons.Default.Add
                    }
                    FloatingActionButton(
                        onClick = {
                            val nextIdx = if (doc.screens.size > 1) (safeScreenIndex + 1) % doc.screens.size else 0
                            if (nextIdx != safeScreenIndex) {
                                selectedScreenIndex = nextIdx
                            }
                            lastFeedback = "FAB tapped: ${fab.label}"
                            onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] FAB '${fab.label}' tapped")
                        },
                        containerColor = accentColor,
                        contentColor = onAccentColor,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = if (bottomNav != null) 64.dp else 16.dp)
                            .testTag("native_android_preview_fab")
                    ) {
                        Icon(imageVector = fabIcon, contentDescription = fab.label)
                    }
                }
            }
        }
    }
}
