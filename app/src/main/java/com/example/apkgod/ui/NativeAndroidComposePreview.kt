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
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Layers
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.apkgod.data.NativeAndroidPreviewDoc
import com.example.apkgod.data.NativeAndroidScreen
import com.example.apkgod.data.NativeButtonStyle
import com.example.apkgod.data.NativeUiNode
import com.example.apkgod.viewmodel.ConsoleLogLevel
import kotlin.math.PI
import kotlin.math.E
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.round
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tan

@Composable
fun NativeAndroidComposePreview(
    doc: NativeAndroidPreviewDoc,
    refreshKey: Int,
    dimensionPreset: PreviewDimensionPreset = PreviewDimensionPreset.PHONE,
    isLandscape: Boolean = false,
    previewDarkTheme: Boolean = true,
    backTrigger: Int = 0,
    homeTrigger: Int = 0,
    onCanGoBackChange: (Boolean) -> Unit = {},
    onLogEvent: (ConsoleLogLevel, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedScreenIndex by remember(doc, refreshKey) { mutableIntStateOf(0) }
    val screenBackStack = remember(doc, refreshKey) { mutableStateListOf<Int>() }
    val safeScreenIndex = selectedScreenIndex.coerceIn(0, (doc.screens.size - 1).coerceAtLeast(0))
    val activeScreen: NativeAndroidScreen? = doc.screens.getOrNull(safeScreenIndex)
    val screenIndexById = remember(doc) {
        doc.screens.mapIndexed { idx, screen -> screen.id to idx }.toMap()
    }
    val screenNameById = remember(doc) {
        doc.screens.associate { it.id to it.name }
    }
    val accentColor = remember(doc.accentColorArgb) { Color(doc.accentColorArgb) }
    val onAccentColor = remember(accentColor) {
        if (accentColor.luminance() > 0.55f) Color(0xFF06131C) else Color.White
    }

    val canvasBg = if (previewDarkTheme) Color(0xFF0E1013) else Color(0xFFF6F8FA)
    val cardBg = if (previewDarkTheme) Color(0xFF16191F) else Color.White
    val cardBorder = if (previewDarkTheme) Color.White.copy(alpha = 0.10f) else Color(0xFFE2E8F0)
    val textPrimary = if (previewDarkTheme) Color(0xFFF1F5F9) else Color(0xFF0F172A)
    val textSecondary = if (previewDarkTheme) Color(0xFF94A3B8) else Color(0xFF475569)
    val bodyTextColor = if (previewDarkTheme) Color(0xFFE2E8F0) else Color(0xFF1E293B)

    var lastFeedback by remember(doc, refreshKey) { mutableStateOf<String?>(null) }
    var activeNavTab by remember(doc, refreshKey, safeScreenIndex) { mutableIntStateOf(0) }
    var activeChipIndex by remember(doc, refreshKey, safeScreenIndex) { mutableIntStateOf(0) }
    var openDialogNode by remember(doc, refreshKey, safeScreenIndex) { mutableStateOf<NativeUiNode.DialogNode?>(null) }
    var openSheetNode by remember(doc, refreshKey, safeScreenIndex) { mutableStateOf<NativeUiNode.BottomSheetNode?>(null) }

    fun navigateToScreenId(targetId: String?, sourceLabel: String): Boolean {
        if (targetId == null) return false
        val targetIdx = screenIndexById[targetId] ?: return false
        if (targetIdx == safeScreenIndex) return false
        if (screenBackStack.size >= 12) screenBackStack.removeAt(0)
        screenBackStack.add(safeScreenIndex)
        selectedScreenIndex = targetIdx
        val targetName = doc.screens.getOrNull(targetIdx)?.name ?: "Screen"
        lastFeedback = "Navigated to $targetName"
        onLogEvent(ConsoleLogLevel.LOG, "[ComposeNav] $sourceLabel -> $targetName")
        return true
    }

    fun navigateBack() {
        if (screenBackStack.isNotEmpty()) {
            val prevIdx = screenBackStack.removeAt(screenBackStack.lastIndex)
                .coerceIn(0, (doc.screens.size - 1).coerceAtLeast(0))
            selectedScreenIndex = prevIdx
            val prevName = doc.screens.getOrNull(prevIdx)?.name ?: "Screen"
            lastFeedback = "Back to $prevName"
            onLogEvent(ConsoleLogLevel.LOG, "[ComposeNav] Back -> $prevName")
        }
    }

    LaunchedEffect(screenBackStack.size) {
        onCanGoBackChange(screenBackStack.isNotEmpty())
    }

    var lastHandledBack by remember(doc, refreshKey) { mutableIntStateOf(backTrigger) }
    LaunchedEffect(backTrigger) {
        if (backTrigger != lastHandledBack) {
            lastHandledBack = backTrigger
            navigateBack()
        }
    }

    var lastHandledHome by remember(doc, refreshKey) { mutableIntStateOf(homeTrigger) }
    LaunchedEffect(homeTrigger) {
        if (homeTrigger != lastHandledHome) {
            lastHandledHome = homeTrigger
            screenBackStack.clear()
            selectedScreenIndex = 0
            openDialogNode = null
            openSheetNode = null
            lastFeedback = "Returned home"
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0E1013))
            .testTag("native_android_preview_root")
    ) {
        if (doc.screens.size > 1) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0E1013))
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 12.dp, vertical = 6.dp)
                    .testTag("native_android_screen_tabs"),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                doc.screens.forEachIndexed { idx, screen ->
                    val selected = idx == safeScreenIndex
                    Surface(
                        onClick = {
                            if (idx != safeScreenIndex) {
                                screenBackStack.clear()
                                selectedScreenIndex = idx
                                lastFeedback = "Viewing screen: ${screen.name}"
                            }
                        },
                        shape = RoundedCornerShape(999.dp),
                        color = if (selected) Color(0xFF0EA5E9) else Color(0xFF16191F),
                        border = BorderStroke(
                            1.dp,
                            if (selected) Color(0xFF0EA5E9) else Color.White.copy(alpha = 0.10f)
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("native_android_screen_chip_$idx")
                    ) {
                        Text(
                            text = screen.name,
                            color = if (selected) Color(0xFF06131C) else Color(0xFFCBD5E1),
                            fontSize = 11.5.sp,
                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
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
            val primaryDisplay = remember(bodyNodes) {
                bodyNodes.filterIsInstance<NativeUiNode.DisplayPanel>().firstOrNull()
            }
            val primarySheet = remember(bodyNodes) {
                bodyNodes.filterIsInstance<NativeUiNode.BottomSheetNode>().firstOrNull()
            }
            var calcExpr by remember(activeScreen.id, refreshKey, primaryDisplay) {
                mutableStateOf(primaryDisplay?.expression.orEmpty())
            }
            var calcResult by remember(activeScreen.id, refreshKey, primaryDisplay) {
                mutableStateOf(primaryDisplay?.result?.ifBlank { "0" } ?: "0")
            }
            var calcIsDegrees by remember(activeScreen.id, refreshKey, primaryDisplay) {
                mutableStateOf(primaryDisplay?.modeBadge != "RAD")
            }
            var calcMemory by remember(activeScreen.id, refreshKey) { mutableDoubleStateOf(0.0) }
            val calcHistory = remember(activeScreen.id, refreshKey) { mutableStateListOf<Pair<String, String>>() }

            ResponsiveViewportFrame(
                preset = dimensionPreset,
                isLandscape = isLandscape,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(canvasBg)
                ) {
                    val isMediumOrWider = maxWidth >= 600.dp
                    val isExpanded = maxWidth >= 840.dp
                    val useNavRail = isExpanded && bottomNav != null && bottomNav.tabs.isNotEmpty()
                    val bodyPadH = when {
                        isExpanded -> 24.dp
                        isMediumOrWider -> 20.dp
                        else -> 14.dp
                    }

                    Row(modifier = Modifier.fillMaxSize()) {
                        if (useNavRail && bottomNav != null) {
                            Surface(
                                color = cardBg,
                                border = BorderStroke(1.dp, cardBorder),
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .width(88.dp)
                                    .testTag("native_android_nav_rail")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(vertical = 16.dp, horizontal = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(accentColor)
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    bottomNav.tabs.forEachIndexed { tabIdx, tabLabel ->
                                        val selected = tabIdx == activeNavTab
                                        Surface(
                                            onClick = {
                                                activeNavTab = tabIdx
                                                if (!navigateToScreenId(bottomNav.tabTargets[tabIdx], "NavRail '$tabLabel'")) {
                                                    lastFeedback = "Switched tab: $tabLabel"
                                                    onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Nav rail '$tabLabel'")
                                                }
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            color = if (selected) accentColor.copy(alpha = 0.2f) else Color.Transparent,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .minimumInteractiveComponentSize()
                                        ) {
                                            Text(
                                                text = tabLabel,
                                                color = if (selected) accentColor else textSecondary,
                                                fontSize = 11.5.sp,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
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
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accentColor)
                            )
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
                            .padding(horizontal = bodyPadH, vertical = 14.dp)
                            .padding(bottom = if (fab != null) 72.dp else 12.dp),
                        verticalArrangement = Arrangement.spacedBy(if (isMediumOrWider) 14.dp else 10.dp)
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
                                        text = formatPreviewDisplayText(node.text),
                                        color = textPrimary,
                                        fontSize = if (node.level <= 1) 20.sp else 16.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }

                                is NativeUiNode.BodyText -> {
                                    Text(
                                        text = formatPreviewDisplayText(node.text),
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
                                    val navTargetName = node.navTargetScreenId?.let { screenNameById[it] }
                                    val displayLabel = if (navTargetName != null) "${node.label} →" else node.label
                                    val triggerClick = {
                                        if (!navigateToScreenId(node.navTargetScreenId, "Button '${node.label}'")) {
                                            lastFeedback = "Action tapped: ${node.label}"
                                            onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Button '${node.label}' tapped")
                                        }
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
                                            Text(displayLabel, fontWeight = FontWeight.SemiBold)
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
                                            Text(displayLabel, fontWeight = FontWeight.SemiBold)
                                        }

                                        NativeButtonStyle.OUTLINED -> OutlinedButton(
                                            onClick = triggerClick,
                                            border = BorderStroke(1.dp, cardBorder),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .heightIn(min = 48.dp)
                                        ) {
                                            Text(displayLabel, color = bodyTextColor, fontWeight = FontWeight.SemiBold)
                                        }

                                        NativeButtonStyle.TEXT -> TextButton(
                                            onClick = triggerClick,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        ) {
                                            Text(displayLabel, color = accentColor, fontWeight = FontWeight.SemiBold)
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
                                        Text(formatPreviewDisplayText(node.label), color = textSecondary, fontSize = 11.5.sp)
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
                                            if (!navigateToScreenId(node.navTargetScreenId, "Card '${node.title}'")) {
                                                lastFeedback = "Opened card: ${formatPreviewDisplayText(node.title)}"
                                                onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Card '${node.title}' tapped")
                                            }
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
                                                        text = formatPreviewDisplayText(node.title),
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
                                                            text = formatPreviewDisplayText(node.badge),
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
                                                    text = formatPreviewDisplayText(node.body),
                                                    color = textSecondary,
                                                    fontSize = 12.sp,
                                                    lineHeight = 17.sp
                                                )
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.ListSection -> {
                                    if (isMediumOrWider && node.sampleItems.size >= 2) {
                                        Column(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            node.sampleItems.chunked(2).forEach { rowItems ->
                                                Row(
                                                    modifier = Modifier.fillMaxWidth(),
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    rowItems.forEach { (itemTitle, itemSubtitle) ->
                                                        Surface(
                                                            onClick = {
                                                                lastFeedback = "Selected item: $itemTitle"
                                                                onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] List item '$itemTitle' tapped")
                                                            },
                                                            shape = RoundedCornerShape(12.dp),
                                                            color = cardBg,
                                                            border = BorderStroke(1.dp, cardBorder),
                                                            modifier = Modifier
                                                                .weight(1f)
                                                                .defaultMinSize(minHeight = 56.dp)
                                                        ) {
                                                            Row(
                                                                modifier = Modifier
                                                                    .fillMaxWidth()
                                                                    .padding(horizontal = 12.dp, vertical = 12.dp),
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
                                                                        text = formatPreviewDisplayText(itemTitle),
                                                                        color = textPrimary,
                                                                        fontSize = 13.sp,
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        maxLines = 1,
                                                                        overflow = TextOverflow.Ellipsis
                                                                    )
                                                                    Text(
                                                                        text = formatPreviewDisplayText(itemSubtitle),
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
                                                    if (rowItems.size == 1) {
                                                        Spacer(modifier = Modifier.weight(1f))
                                                    }
                                                }
                                            }
                                        }
                                    } else {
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
                                                                text = formatPreviewDisplayText(itemTitle),
                                                                color = textPrimary,
                                                                fontSize = 13.sp,
                                                                fontWeight = FontWeight.SemiBold,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Text(
                                                                text = formatPreviewDisplayText(itemSubtitle),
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
                                }

                                is NativeUiNode.DialogNode -> {
                                    Surface(
                                        onClick = { openDialogNode = node },
                                        shape = RoundedCornerShape(14.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("native_preview_dialog_trigger")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Layers,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = node.title,
                                                    color = textPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Tap to open dialog preview",
                                                    color = textSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = accentColor.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "DIALOG",
                                                    color = accentColor,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.BottomSheetNode -> {
                                    Surface(
                                        onClick = { openSheetNode = node },
                                        shape = RoundedCornerShape(14.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.5f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("native_preview_sheet_trigger")
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Widgets,
                                                contentDescription = null,
                                                tint = accentColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = node.title,
                                                    color = textPrimary,
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "Tap to open sheet preview",
                                                    color = textSecondary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            Surface(
                                                shape = RoundedCornerShape(8.dp),
                                                color = accentColor.copy(alpha = 0.16f)
                                            ) {
                                                Text(
                                                    text = "SHEET",
                                                    color = accentColor,
                                                    fontSize = 9.5.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    fontFamily = FontFamily.Monospace,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.GridSection -> {
                                    val effectiveCols = if (isMediumOrWider) maxOf(node.columns, 3).coerceAtMost(4) else node.columns
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        node.items.chunked(effectiveCols).forEach { rowItems ->
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                rowItems.forEach { label ->
                                                    Surface(
                                                        onClick = {
                                                            lastFeedback = "Grid item tapped: $label"
                                                            onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Grid item '$label' tapped")
                                                        },
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = cardBg,
                                                        border = BorderStroke(1.dp, cardBorder),
                                                        modifier = Modifier
                                                            .weight(1f)
                                                            .heightIn(min = 64.dp)
                                                    ) {
                                                        Box(
                                                            contentAlignment = Alignment.Center,
                                                            modifier = Modifier.padding(10.dp)
                                                        ) {
                                                            Text(
                                                                text = label,
                                                                color = textPrimary,
                                                                fontSize = 12.sp,
                                                                fontWeight = FontWeight.Medium,
                                                                maxLines = 2,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                        }
                                                    }
                                                }
                                                repeat(effectiveCols - rowItems.size) {
                                                    Spacer(modifier = Modifier.weight(1f))
                                                }
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.ImagePlaceholder -> {
                                    if (node.isCircular) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Surface(
                                                shape = CircleShape,
                                                color = accentColor.copy(alpha = 0.14f),
                                                border = BorderStroke(1.dp, accentColor.copy(alpha = 0.45f)),
                                                modifier = Modifier.size(56.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Default.Image,
                                                        contentDescription = node.description,
                                                        tint = accentColor,
                                                        modifier = Modifier.size(24.dp)
                                                    )
                                                }
                                            }
                                            Text(
                                                text = node.description,
                                                color = textSecondary,
                                                fontSize = 12.sp,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = cardBg,
                                            border = BorderStroke(1.dp, cardBorder),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(110.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.fillMaxSize(),
                                                verticalArrangement = Arrangement.Center,
                                                horizontalAlignment = Alignment.CenterHorizontally
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Image,
                                                    contentDescription = node.description,
                                                    tint = accentColor.copy(alpha = 0.85f),
                                                    modifier = Modifier.size(28.dp)
                                                )
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = node.description,
                                                    color = textSecondary,
                                                    fontSize = 11.5.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.padding(horizontal = 12.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                is NativeUiNode.DisplayPanel -> {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = cardBg,
                                        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.35f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("native_preview_display_panel")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 12.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    if (node.modeBadge.isNotBlank()) {
                                                        Surface(
                                                            onClick = {
                                                                calcIsDegrees = !calcIsDegrees
                                                                val nextMode = if (calcIsDegrees) "DEG" else "RAD"
                                                                calcResult = PreviewCalculatorEvaluator.tryLiveEvaluate(calcExpr, calcIsDegrees)
                                                                    ?: calcResult
                                                                lastFeedback = "Angle mode: $nextMode"
                                                            },
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = accentColor.copy(alpha = 0.16f),
                                                            modifier = Modifier.minimumInteractiveComponentSize()
                                                        ) {
                                                            Text(
                                                                text = if (calcIsDegrees) "DEG" else "RAD",
                                                                color = accentColor,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = FontFamily.Monospace,
                                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                            )
                                                        }
                                                    }
                                                    if (calcMemory != 0.0) {
                                                        Surface(
                                                            shape = RoundedCornerShape(999.dp),
                                                            color = Color(0xFF10B981).copy(alpha = 0.18f)
                                                        ) {
                                                            Text(
                                                                text = "M",
                                                                color = Color(0xFF34D399),
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                fontFamily = FontFamily.Monospace,
                                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                                if (primarySheet != null) {
                                                    Surface(
                                                        onClick = { openSheetNode = primarySheet },
                                                        shape = RoundedCornerShape(999.dp),
                                                        color = cardBorder.copy(alpha = 0.45f),
                                                        modifier = Modifier.minimumInteractiveComponentSize()
                                                    ) {
                                                        Text(
                                                            text = if (calcHistory.isEmpty()) "History" else "History (${calcHistory.size})",
                                                            color = textSecondary,
                                                            fontSize = 10.sp,
                                                            fontWeight = FontWeight.Medium,
                                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = calcExpr.ifBlank { " " },
                                                color = textSecondary,
                                                fontSize = 14.sp,
                                                fontFamily = FontFamily.Monospace,
                                                textAlign = TextAlign.End,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("native_preview_display_expression")
                                            )
                                            Text(
                                                text = calcResult,
                                                color = textPrimary,
                                                fontSize = 30.sp,
                                                fontWeight = FontWeight.Bold,
                                                textAlign = TextAlign.End,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("native_preview_display_result")
                                            )
                                        }
                                    }
                                }

                                is NativeUiNode.ButtonRow -> {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("native_preview_button_row_$idx"),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        node.buttons.forEach { btn ->
                                            val trimmed = btn.label.trim()
                                            val isEquals = trimmed == "="
                                            val btnBg = when {
                                                isEquals -> accentColor
                                                btn.isAccent -> accentColor.copy(alpha = 0.22f)
                                                btn.isSecondary -> if (previewDarkTheme) Color(0xFF1E293B) else Color(0xFFE2E8F0)
                                                else -> cardBg
                                            }
                                            val btnTextColor = when {
                                                isEquals -> onAccentColor
                                                btn.isAccent -> accentColor
                                                btn.isSecondary -> bodyTextColor
                                                else -> textPrimary
                                            }
                                            val btnBorder = if (!isEquals && !btn.isAccent && !btn.isSecondary) {
                                                BorderStroke(1.dp, cardBorder)
                                            } else {
                                                null
                                            }
                                            Surface(
                                                onClick = {
                                                    if (primaryDisplay != null && PreviewCalculatorEvaluator.isCalculatorKey(trimmed)) {
                                                        val update = PreviewCalculatorEvaluator.handleKeyPress(
                                                            currentExpr = calcExpr,
                                                            currentResult = calcResult,
                                                            key = trimmed,
                                                            isDegrees = calcIsDegrees,
                                                            memory = calcMemory
                                                        )
                                                        calcExpr = update.expression
                                                        calcResult = update.result
                                                        calcIsDegrees = update.isDegrees
                                                        calcMemory = update.memory
                                                        update.historyEntry?.let { entry ->
                                                            calcHistory.add(0, entry)
                                                            if (calcHistory.size > 20) {
                                                                calcHistory.removeAt(calcHistory.lastIndex)
                                                            }
                                                        }
                                                        update.feedback?.let { lastFeedback = it }
                                                    } else if (trimmed.contains("History", ignoreCase = true) && primarySheet != null) {
                                                        openSheetNode = primarySheet
                                                    } else {
                                                        lastFeedback = "Action tapped: ${btn.label}"
                                                        onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Button '${btn.label}' tapped")
                                                    }
                                                },
                                                shape = RoundedCornerShape(14.dp),
                                                color = btnBg,
                                                border = btnBorder,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize()
                                                    .heightIn(min = 48.dp)
                                            ) {
                                                Box(
                                                    contentAlignment = Alignment.Center,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 4.dp, vertical = 10.dp)
                                                ) {
                                                    Text(
                                                        text = btn.label,
                                                        color = btnTextColor,
                                                        fontSize = if (trimmed.length >= 3) 12.sp else 16.sp,
                                                        fontWeight = if (isEquals || btn.isAccent) FontWeight.Bold else FontWeight.SemiBold,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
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

                    if (!useNavRail && bottomNav != null && bottomNav.tabs.isNotEmpty()) {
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
                                            if (!navigateToScreenId(bottomNav.tabTargets[tabIdx], "BottomNav '$tabLabel'")) {
                                                lastFeedback = "Switched tab: $tabLabel"
                                                onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Nav tab '$tabLabel'")
                                            }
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
                            if (!navigateToScreenId(fab.navTargetScreenId, "FAB '${fab.label}'")) {
                                val firstSheet = bodyNodes.filterIsInstance<NativeUiNode.BottomSheetNode>().firstOrNull()
                                val firstDialog = bodyNodes.filterIsInstance<NativeUiNode.DialogNode>().firstOrNull()
                                when {
                                    firstSheet != null -> {
                                        openSheetNode = firstSheet
                                        onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] FAB opened sheet '${firstSheet.title}'")
                                    }
                                    firstDialog != null -> {
                                        openDialogNode = firstDialog
                                        onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] FAB opened dialog '${firstDialog.title}'")
                                    }
                                    else -> {
                                        lastFeedback = "FAB tapped: ${fab.label}"
                                        onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] FAB '${fab.label}' tapped")
                                    }
                                }
                            }
                        },
                        containerColor = accentColor,
                        contentColor = onAccentColor,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = if (!useNavRail && bottomNav != null) 64.dp else 16.dp)
                            .testTag("native_android_preview_fab")
                    ) {
                        Icon(imageVector = fabIcon, contentDescription = fab.label)
                    }
                }

                // In-viewport simulated AlertDialog overlay
                openDialogNode?.let { dlg ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.55f))
                            .clickable { openDialogNode = null }
                            .padding(20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            shadowElevation = 10.dp,
                            modifier = Modifier
                                .widthIn(max = 320.dp)
                                .fillMaxWidth()
                                .clickable(enabled = false) {}
                        ) {
                            Column(
                                modifier = Modifier.padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(dlg.title, color = textPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(dlg.body, color = textSecondary, fontSize = 13.sp, lineHeight = 19.sp)
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    TextButton(onClick = {
                                        lastFeedback = "Dialog dismissed: ${dlg.dismissLabel}"
                                        openDialogNode = null
                                    }) {
                                        Text(dlg.dismissLabel, color = textSecondary)
                                    }
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Button(
                                        onClick = {
                                            lastFeedback = "Dialog confirmed: ${dlg.confirmLabel}"
                                            onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Dialog '${dlg.title}' -> ${dlg.confirmLabel}")
                                            openDialogNode = null
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor)
                                    ) {
                                        Text(dlg.confirmLabel)
                                    }
                                }
                            }
                        }
                    }
                }

                // In-viewport simulated ModalBottomSheet overlay
                openSheetNode?.let { sheet ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.5f))
                            .clickable { openSheetNode = null },
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp),
                            color = cardBg,
                            border = BorderStroke(1.dp, cardBorder),
                            shadowElevation = 12.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = false) {}
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(36.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(999.dp))
                                        .background(cardBorder)
                                )
                                Text(
                                    text = formatPreviewDisplayText(sheet.title),
                                    color = textPrimary,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                val isHistorySheet = sheet.title.contains("History", ignoreCase = true)
                                if (isHistorySheet && calcHistory.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 180.dp)
                                            .verticalScroll(rememberScrollState()),
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        calcHistory.forEach { (histExpr, histRes) ->
                                            Surface(
                                                onClick = {
                                                    calcExpr = histExpr
                                                    calcResult = histRes
                                                    openSheetNode = null
                                                },
                                                shape = RoundedCornerShape(10.dp),
                                                color = canvasBg,
                                                border = BorderStroke(1.dp, cardBorder),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Text(
                                                        text = histExpr,
                                                        color = textSecondary,
                                                        fontSize = 12.sp,
                                                        fontFamily = FontFamily.Monospace,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.weight(1f)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = "= $histRes",
                                                        color = textPrimary,
                                                        fontSize = 13.sp,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                }
                                            }
                                        }
                                    }
                                } else {
                                    Text(
                                        text = formatPreviewDisplayText(sheet.body),
                                        color = textSecondary,
                                        fontSize = 13.sp,
                                        lineHeight = 19.sp,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                sheet.inputLabels.forEachIndexed { inputIdx, inputLabel ->
                                    var fieldValue by remember(sheet.title, inputIdx, refreshKey) { mutableStateOf("") }
                                    OutlinedTextField(
                                        value = fieldValue,
                                        onValueChange = { fieldValue = it },
                                        label = { Text(inputLabel, fontSize = 12.sp) },
                                        singleLine = true,
                                        shape = RoundedCornerShape(10.dp),
                                        colors = OutlinedTextFieldDefaults.colors(
                                            focusedBorderColor = accentColor,
                                            unfocusedBorderColor = cardBorder,
                                            focusedLabelColor = accentColor,
                                            unfocusedLabelColor = textSecondary,
                                            focusedTextColor = textPrimary,
                                            unfocusedTextColor = textPrimary
                                        ),
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                Button(
                                    onClick = {
                                        if (isHistorySheet && sheet.actionLabel.equals("Clear", ignoreCase = true)) {
                                            calcHistory.clear()
                                            lastFeedback = "History cleared"
                                        } else {
                                            lastFeedback = "Sheet action: ${sheet.actionLabel}"
                                        }
                                        onLogEvent(ConsoleLogLevel.LOG, "[ComposePreview] Sheet '${sheet.title}' -> ${sheet.actionLabel}")
                                        openSheetNode = null
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = accentColor, contentColor = onAccentColor),
                                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                                ) {
                                    Text(formatPreviewDisplayText(sheet.actionLabel), fontWeight = FontWeight.SemiBold)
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
    }
}

private val PREVIEW_PLACEHOLDER_REGEX = Regex("""\{([^{}]+)\}""")

internal fun formatPreviewDisplayText(raw: String): String {
    if (!raw.contains('{')) return raw
    return PREVIEW_PLACEHOLDER_REGEX.replace(raw) { match ->
        val expr = match.groupValues[1].trim()
        val lower = expr.lowercase()
        when {
            lower.contains("completed") || lower.contains("done") || lower.contains("checked") -> "3"
            lower.contains("total") || lower.contains("size") || lower.contains("max") -> "5"
            lower.contains("count") -> "3"
            lower.contains("streak") || lower.contains("days") -> "7"
            lower.contains("percent") || lower.contains("pct") || lower.contains("progress") -> "60"
            lower.contains("score") || lower.contains("points") -> "120"
            lower.contains("price") || lower.contains("amount") || lower.contains("totalusd") -> "24.50"
            lower.contains("title") || lower.contains("name") -> "Sample Item"
            lower.contains("subtitle") || lower.contains("desc") -> "Daily progress"
            lower.contains("date") || lower.contains("day") -> "Today"
            lower.contains("time") -> "09:30 AM"
            lower.contains("mode") -> "DEG"
            lower.contains("result") || lower.contains("value") -> "0"
            else -> expr.substringAfterLast('.').replace(Regex("([a-z])([A-Z])"), "$1 $2").replaceFirstChar { it.uppercase() }
        }
    }
}

internal data class CalcKeyUpdate(
    val expression: String,
    val result: String,
    val isDegrees: Boolean,
    val memory: Double,
    val historyEntry: Pair<String, String>? = null,
    val feedback: String? = null
)

internal object PreviewCalculatorEvaluator {
    private val CALC_KEYS = setOf(
        "0", "1", "2", "3", "4", "5", "6", "7", "8", "9", ".", "00",
        "+", "-", "×", "÷", "*", "/", "%", "(", ")", "^", "!",
        "sin", "cos", "tan", "asin", "acos", "atan", "log", "ln", "√", "sqrt",
        "π", "pi", "e", "c", "ac", "ce", "del", "⌫", "=",
        "mc", "mr", "m+", "m-", "ms", "deg", "rad", "+/-", "±"
    )

    fun isCalculatorKey(label: String): Boolean = label.trim().lowercase() in CALC_KEYS

    fun handleKeyPress(
        currentExpr: String,
        currentResult: String,
        key: String,
        isDegrees: Boolean,
        memory: Double
    ): CalcKeyUpdate {
        val trimmed = key.trim()
        val lower = trimmed.lowercase()
        when (lower) {
            "deg", "rad" -> {
                val nextDeg = !isDegrees
                val eval = tryLiveEvaluate(currentExpr, nextDeg) ?: currentResult
                return CalcKeyUpdate(
                    expression = currentExpr,
                    result = eval,
                    isDegrees = nextDeg,
                    memory = memory,
                    feedback = "Angle mode: ${if (nextDeg) "DEG" else "RAD"}"
                )
            }
            "c", "ac", "ce" -> return CalcKeyUpdate("", "0", isDegrees, memory)
            "⌫", "del" -> {
                val nextExpr = when {
                    currentExpr.endsWith("sin(") || currentExpr.endsWith("cos(") ||
                        currentExpr.endsWith("tan(") || currentExpr.endsWith("log(") ->
                        currentExpr.dropLast(4)
                    currentExpr.endsWith("ln(") -> currentExpr.dropLast(3)
                    currentExpr.endsWith("√(") -> currentExpr.dropLast(2)
                    else -> currentExpr.dropLast(1)
                }
                val live = if (nextExpr.isBlank()) "0" else (tryLiveEvaluate(nextExpr, isDegrees) ?: currentResult)
                return CalcKeyUpdate(nextExpr, live, isDegrees, memory)
            }
            "mc" -> return CalcKeyUpdate(currentExpr, currentResult, isDegrees, 0.0, feedback = "Memory cleared")
            "mr" -> {
                val memStr = formatNumber(memory)
                val nextExpr = currentExpr + memStr
                val live = tryLiveEvaluate(nextExpr, isDegrees) ?: memStr
                return CalcKeyUpdate(nextExpr, live, isDegrees, memory, feedback = "Recalled $memStr")
            }
            "m+" -> {
                val v = currentResult.toDoubleOrNull() ?: (tryEvaluate(currentExpr, isDegrees) ?: 0.0)
                val nextMem = memory + v
                return CalcKeyUpdate(currentExpr, currentResult, isDegrees, nextMem, feedback = "Memory: ${formatNumber(nextMem)}")
            }
            "m-" -> {
                val v = currentResult.toDoubleOrNull() ?: (tryEvaluate(currentExpr, isDegrees) ?: 0.0)
                val nextMem = memory - v
                return CalcKeyUpdate(currentExpr, currentResult, isDegrees, nextMem, feedback = "Memory: ${formatNumber(nextMem)}")
            }
            "=" -> {
                if (currentExpr.isBlank()) return CalcKeyUpdate(currentExpr, currentResult, isDegrees, memory)
                val computed = tryEvaluate(currentExpr, isDegrees)
                return if (computed != null && computed.isFinite()) {
                    val formatted = formatNumber(computed)
                    CalcKeyUpdate(
                        expression = currentExpr,
                        result = formatted,
                        isDegrees = isDegrees,
                        memory = memory,
                        historyEntry = currentExpr to formatted
                    )
                } else {
                    CalcKeyUpdate(currentExpr, "Error", isDegrees, memory)
                }
            }
            "+/-", "±" -> {
                val nextExpr = if (currentExpr.startsWith("-")) currentExpr.drop(1) else "-$currentExpr"
                val live = tryLiveEvaluate(nextExpr, isDegrees) ?: currentResult
                return CalcKeyUpdate(nextExpr, live, isDegrees, memory)
            }
        }

        val token = when (lower) {
            "sin", "cos", "tan", "asin", "acos", "atan", "log", "ln" -> "$lower("
            "√", "sqrt" -> "√("
            "pi" -> "π"
            "*" -> "×"
            "/" -> "÷"
            else -> trimmed
        }
        val nextExpr = currentExpr + token
        val live = tryLiveEvaluate(nextExpr, isDegrees) ?: currentResult
        return CalcKeyUpdate(nextExpr, live, isDegrees, memory)
    }

    fun tryLiveEvaluate(expr: String, isDegrees: Boolean): String? {
        if (expr.isBlank()) return null
        val balanced = buildString {
            append(expr)
            val openCount = expr.count { it == '(' }
            val closeCount = expr.count { it == ')' }
            repeat((openCount - closeCount).coerceAtLeast(0)) { append(')') }
        }
        val value = tryEvaluate(balanced, isDegrees) ?: return null
        return if (value.isFinite()) formatNumber(value) else null
    }

    fun tryEvaluate(expr: String, isDegrees: Boolean): Double? {
        if (expr.isBlank()) return null
        return runCatching {
            val parser = ExprParser(expr, isDegrees)
            val result = parser.parseExpression()
            if (parser.hasRemaining()) return null
            result
        }.getOrNull()
    }

    internal fun formatNumber(value: Double): String {
        if (!value.isFinite()) return "Error"
        val clean = if (abs(value) < 1e-12) 0.0 else value
        val rounded = round(clean * 1e10) / 1e10
        return if (rounded == floor(rounded) && abs(rounded) < 1e12) {
            rounded.toLong().toString()
        } else {
            rounded.toBigDecimal().stripTrailingZeros().toPlainString()
        }
    }

    private class ExprParser(raw: String, private val isDegrees: Boolean) {
        private val s = raw.replace(" ", "")
        private var pos = 0

        fun hasRemaining(): Boolean = pos < s.length

        fun parseExpression(): Double {
            var x = parseTerm()
            while (pos < s.length) {
                x = when (s[pos]) {
                    '+' -> {
                        pos++
                        x + parseTerm()
                    }
                    '-' -> {
                        pos++
                        x - parseTerm()
                    }
                    else -> return x
                }
            }
            return x
        }

        private fun parseTerm(): Double {
            var x = parsePower()
            while (pos < s.length) {
                when (s[pos]) {
                    '×', '*' -> {
                        pos++
                        x *= parsePower()
                    }
                    '÷', '/' -> {
                        pos++
                        val d = parsePower()
                        if (d == 0.0) error("Division by zero")
                        x /= d
                    }
                    '%' -> {
                        pos++
                        x /= 100.0
                    }
                    '(', 'π', 'e', '√' -> {
                        x *= parsePower()
                    }
                    else -> return x
                }
            }
            return x
        }

        private fun parsePower(): Double {
            var x = parseFactorial()
            if (pos < s.length && s[pos] == '^') {
                pos++
                val exp = parsePower()
                x = x.pow(exp)
            }
            return x
        }

        private fun parseFactorial(): Double {
            var x = parseUnary()
            while (pos < s.length && s[pos] == '!') {
                pos++
                val n = x.toInt()
                if (n < 0 || n > 20 || x != n.toDouble()) error("Invalid factorial")
                var f = 1L
                for (k in 2..n) f *= k
                x = f.toDouble()
            }
            return x
        }

        private fun parseUnary(): Double {
            if (pos < s.length) {
                if (s[pos] == '+') {
                    pos++
                    return parseUnary()
                }
                if (s[pos] == '-') {
                    pos++
                    return -parseUnary()
                }
            }
            return parsePrimary()
        }

        private fun parsePrimary(): Double {
            if (pos >= s.length) error("Unexpected end")
            if (s[pos] == '(') {
                pos++
                val x = parseExpression()
                if (pos >= s.length || s[pos] != ')') error("Missing ')'")
                pos++
                return x
            }
            if (s[pos] == 'π') {
                pos++
                return PI
            }
            if (s[pos] == 'e') {
                pos++
                return E
            }
            if (s[pos] == '√') {
                pos++
                val arg = parseUnary()
                if (arg < 0.0) error("Negative sqrt")
                return sqrt(arg)
            }
            if (s[pos].isDigit() || s[pos] == '.') {
                val start = pos
                while (pos < s.length && (s[pos].isDigit() || s[pos] == '.')) pos++
                return s.substring(start, pos).toDouble()
            }
            if (s[pos].isLetter()) {
                val start = pos
                while (pos < s.length && s[pos].isLetter()) pos++
                val func = s.substring(start, pos).lowercase()
                val arg = if (pos < s.length && s[pos] == '(') {
                    pos++
                    val inner = parseExpression()
                    if (pos >= s.length || s[pos] != ')') error("Missing ')'")
                    pos++
                    inner
                } else {
                    parseUnary()
                }
                val rad = if (isDegrees) Math.toRadians(arg) else arg
                return when (func) {
                    "sin" -> sin(rad)
                    "cos" -> cos(rad)
                    "tan" -> tan(rad)
                    "asin" -> if (isDegrees) Math.toDegrees(asin(arg)) else asin(arg)
                    "acos" -> if (isDegrees) Math.toDegrees(acos(arg)) else acos(arg)
                    "atan" -> if (isDegrees) Math.toDegrees(atan(arg)) else atan(arg)
                    "log" -> log10(arg)
                    "ln" -> ln(arg)
                    "sqrt" -> sqrt(arg)
                    else -> error("Unknown function $func")
                }
            }
            error("Unexpected character ${s[pos]}")
        }
    }
}

