package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.example.apkgod.data.EditorTheme
import com.example.apkgod.ui.theme.DarkOnSurface
import com.example.apkgod.ui.theme.DarkOnSurfaceVariant
import com.example.apkgod.ui.theme.DarkOutline
import com.example.apkgod.ui.theme.DarkSurface
import com.example.apkgod.ui.theme.DarkSurfaceVariant
import com.example.apkgod.ui.theme.LightOnSurface
import com.example.apkgod.ui.theme.LightOnSurfaceVariant
import com.example.apkgod.ui.theme.LightOutline
import com.example.apkgod.ui.theme.LightPrimary
import com.example.apkgod.ui.theme.LightSurface
import com.example.apkgod.ui.theme.LightSurfaceVariant
import com.example.apkgod.ui.theme.SkyPrimary

data class EditorColorScheme(
    val theme: EditorTheme,
    val isDark: Boolean,
    val editorBackground: Color,
    val editorText: Color,
    val gutterBackground: Color,
    val gutterText: Color,
    val gutterCurrentLineText: Color,
    val gutterCurrentLineBackground: Color,
    val gutterDivider: Color,
    val borderColor: Color,
    val cursorColor: Color,
    val syntaxPalette: SyntaxPalette
)

val MonokaiSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFF92672),
    tag = Color(0xFFF92672),
    attribute = Color(0xFFA6E22E),
    property = Color(0xFF66D9EF),
    string = Color(0xFFE6DB74),
    number = Color(0xFFAE81FF),
    literal = Color(0xFFAE81FF),
    comment = Color(0xFF75715E),
    punctuation = Color(0xFFF8F8F2),
    builtIn = Color(0xFF66D9EF),
    method = Color(0xFFA6E22E),
    colorHex = Color(0xFFFD971F)
)

val DraculaSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFFF79C6),
    tag = Color(0xFFFF79C6),
    attribute = Color(0xFF50FA7B),
    property = Color(0xFF8BE9FD),
    string = Color(0xFFF1FA8C),
    number = Color(0xFFBD93F9),
    literal = Color(0xFFBD93F9),
    comment = Color(0xFF6272A4),
    punctuation = Color(0xFFF8F8F2),
    builtIn = Color(0xFF8BE9FD),
    method = Color(0xFF50FA7B),
    colorHex = Color(0xFFFFB86C)
)

val SolarizedLightSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFF859900),
    tag = Color(0xFF268BD2),
    attribute = Color(0xFFB58900),
    property = Color(0xFF268BD2),
    string = Color(0xFF2AA198),
    number = Color(0xFFD33682),
    literal = Color(0xFFCB4B16),
    comment = Color(0xFF93A1A1),
    punctuation = Color(0xFF657B83),
    builtIn = Color(0xFFB58900),
    method = Color(0xFF268BD2),
    colorHex = Color(0xFFDC322F)
)

val SolarizedDarkSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFF859900),
    tag = Color(0xFF268BD2),
    attribute = Color(0xFFB58900),
    property = Color(0xFF268BD2),
    string = Color(0xFF2AA198),
    number = Color(0xFFD33682),
    literal = Color(0xFFCB4B16),
    comment = Color(0xFF586E75),
    punctuation = Color(0xFF839496),
    builtIn = Color(0xFFB58900),
    method = Color(0xFF268BD2),
    colorHex = Color(0xFFDC322F)
)

val OneDarkSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFC678DD),
    tag = Color(0xFFE06C75),
    attribute = Color(0xFFD19A66),
    property = Color(0xFFE06C75),
    string = Color(0xFF98C379),
    number = Color(0xFFD19A66),
    literal = Color(0xFF56B6C2),
    comment = Color(0xFF5C6370),
    punctuation = Color(0xFFABB2BF),
    builtIn = Color(0xFFE5C07B),
    method = Color(0xFF61AFEF),
    colorHex = Color(0xFF56B6C2)
)

val GitHubLightSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFFCF222E),
    tag = Color(0xFF116329),
    attribute = Color(0xFF0550AE),
    property = Color(0xFF0550AE),
    string = Color(0xFF0A3069),
    number = Color(0xFF0550AE),
    literal = Color(0xFF0550AE),
    comment = Color(0xFF6E7781),
    punctuation = Color(0xFF24292F),
    builtIn = Color(0xFF953800),
    method = Color(0xFF8250DF),
    colorHex = Color(0xFFCF222E)
)

val NordSyntaxPalette = SyntaxPalette(
    keyword = Color(0xFF81A1C1),
    tag = Color(0xFF81A1C1),
    attribute = Color(0xFF8FBCBB),
    property = Color(0xFF88C0D0),
    string = Color(0xFFA3BE8C),
    number = Color(0xFFB48EAD),
    literal = Color(0xFFD08770),
    comment = Color(0xFF616E88),
    punctuation = Color(0xFFECEFF4),
    builtIn = Color(0xFF8FBCBB),
    method = Color(0xFF88C0D0),
    colorHex = Color(0xFFBF616A)
)

fun resolveEditorColorScheme(
    theme: EditorTheme,
    isAppDark: Boolean,
    adaptiveSurface: Color = if (isAppDark) DarkSurface else LightSurface,
    adaptiveOnSurface: Color = if (isAppDark) DarkOnSurface else LightOnSurface,
    adaptiveSurfaceVariant: Color = if (isAppDark) DarkSurfaceVariant else LightSurfaceVariant,
    adaptiveOnSurfaceVariant: Color = if (isAppDark) DarkOnSurfaceVariant else LightOnSurfaceVariant,
    adaptiveOutline: Color = if (isAppDark) DarkOutline else LightOutline,
    adaptivePrimary: Color = if (isAppDark) SkyPrimary else LightPrimary
): EditorColorScheme = when (theme) {
    EditorTheme.AUTO -> EditorColorScheme(
        theme = EditorTheme.AUTO,
        isDark = isAppDark,
        editorBackground = adaptiveSurface,
        editorText = if (isAppDark) Color(0xFFE6E6E6) else Color(0xFF111111),
        gutterBackground = adaptiveSurfaceVariant.copy(alpha = 0.35f),
        gutterText = Color(0xFF666666),
        gutterCurrentLineText = adaptivePrimary,
        gutterCurrentLineBackground = adaptivePrimary.copy(alpha = 0.12f),
        gutterDivider = adaptiveOutline.copy(alpha = 0.6f),
        borderColor = adaptiveOutline,
        cursorColor = adaptivePrimary,
        syntaxPalette = if (isAppDark) DarkSyntaxPalette else LightSyntaxPalette
    )

    EditorTheme.MONOKAI -> EditorColorScheme(
        theme = EditorTheme.MONOKAI,
        isDark = true,
        editorBackground = Color(0xFF272822),
        editorText = Color(0xFFF8F8F2),
        gutterBackground = Color(0xFF20211C),
        gutterText = Color(0xFF90908A),
        gutterCurrentLineText = Color(0xFFF8F8F2),
        gutterCurrentLineBackground = Color(0xFF3E3D32),
        gutterDivider = Color(0xFF3E3D32),
        borderColor = Color(0xFF49483E),
        cursorColor = Color(0xFFF8F8F0),
        syntaxPalette = MonokaiSyntaxPalette
    )

    EditorTheme.DRACULA -> EditorColorScheme(
        theme = EditorTheme.DRACULA,
        isDark = true,
        editorBackground = Color(0xFF282A36),
        editorText = Color(0xFFF8F8F2),
        gutterBackground = Color(0xFF21222C),
        gutterText = Color(0xFF6272A4),
        gutterCurrentLineText = Color(0xFFF8F8F2),
        gutterCurrentLineBackground = Color(0xFF44475A),
        gutterDivider = Color(0xFF44475A),
        borderColor = Color(0xFF44475A),
        cursorColor = Color(0xFFFF79C6),
        syntaxPalette = DraculaSyntaxPalette
    )

    EditorTheme.SOLARIZED_LIGHT -> EditorColorScheme(
        theme = EditorTheme.SOLARIZED_LIGHT,
        isDark = false,
        editorBackground = Color(0xFFFDF6E3),
        editorText = Color(0xFF586E75),
        gutterBackground = Color(0xFFEEE8D5),
        gutterText = Color(0xFF93A1A1),
        gutterCurrentLineText = Color(0xFF073642),
        gutterCurrentLineBackground = Color(0xFFE4DEC9),
        gutterDivider = Color(0xFFD5CCB6),
        borderColor = Color(0xFFD5CCB6),
        cursorColor = Color(0xFFD33682),
        syntaxPalette = SolarizedLightSyntaxPalette
    )

    EditorTheme.SOLARIZED_DARK -> EditorColorScheme(
        theme = EditorTheme.SOLARIZED_DARK,
        isDark = true,
        editorBackground = Color(0xFF002B36),
        editorText = Color(0xFF93A1A1),
        gutterBackground = Color(0xFF073642),
        gutterText = Color(0xFF586E75),
        gutterCurrentLineText = Color(0xFFFDF6E3),
        gutterCurrentLineBackground = Color(0xFF0D4452),
        gutterDivider = Color(0xFF1A4B57),
        borderColor = Color(0xFF1A4B57),
        cursorColor = Color(0xFF2AA198),
        syntaxPalette = SolarizedDarkSyntaxPalette
    )

    EditorTheme.ONE_DARK -> EditorColorScheme(
        theme = EditorTheme.ONE_DARK,
        isDark = true,
        editorBackground = Color(0xFF282C34),
        editorText = Color(0xFFABB2BF),
        gutterBackground = Color(0xFF21252B),
        gutterText = Color(0xFF5C6370),
        gutterCurrentLineText = Color(0xFFD7DAE0),
        gutterCurrentLineBackground = Color(0xFF2C313C),
        gutterDivider = Color(0xFF3A404D),
        borderColor = Color(0xFF3A404D),
        cursorColor = Color(0xFF528BFF),
        syntaxPalette = OneDarkSyntaxPalette
    )

    EditorTheme.GITHUB_LIGHT -> EditorColorScheme(
        theme = EditorTheme.GITHUB_LIGHT,
        isDark = false,
        editorBackground = Color(0xFFFFFFFF),
        editorText = Color(0xFF24292F),
        gutterBackground = Color(0xFFF6F8FA),
        gutterText = Color(0xFF8C959F),
        gutterCurrentLineText = Color(0xFF24292F),
        gutterCurrentLineBackground = Color(0xFFEAEFF5),
        gutterDivider = Color(0xFFD0D7DE),
        borderColor = Color(0xFFD0D7DE),
        cursorColor = Color(0xFF0969DA),
        syntaxPalette = GitHubLightSyntaxPalette
    )

    EditorTheme.NORD -> EditorColorScheme(
        theme = EditorTheme.NORD,
        isDark = true,
        editorBackground = Color(0xFF2E3440),
        editorText = Color(0xFFD8DEE9),
        gutterBackground = Color(0xFF272C36),
        gutterText = Color(0xFF616E88),
        gutterCurrentLineText = Color(0xFFECEFF4),
        gutterCurrentLineBackground = Color(0xFF3B4252),
        gutterDivider = Color(0xFF3B4252),
        borderColor = Color(0xFF434C5E),
        cursorColor = Color(0xFF88C0D0),
        syntaxPalette = NordSyntaxPalette
    )
}

private enum class ThemeFilter(val label: String) {
    ALL("All"),
    DARK("Dark"),
    LIGHT("Light")
}

private val SAMPLE_PREVIEW_CODE = """
    // Live syntax & color scheme preview
    @Composable
    fun ThemeCard(name: String, count: Int = 3) {
        val accent = 0xFF38BDF8
        renderBadge(label = "Theme: ${'$'}name", max = count)
    }
""".trimIndent()

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EditorThemePickerSheet(
    selectedTheme: EditorTheme,
    isAppDark: Boolean,
    onSelectTheme: (EditorTheme) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeFilter by remember { mutableStateOf(ThemeFilter.ALL) }

    val previewScheme = resolveEditorColorScheme(
        theme = selectedTheme,
        isAppDark = isAppDark,
        adaptiveSurface = MaterialTheme.colorScheme.surface,
        adaptiveOnSurface = MaterialTheme.colorScheme.onSurface,
        adaptiveSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant,
        adaptiveOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant,
        adaptiveOutline = MaterialTheme.colorScheme.outline,
        adaptivePrimary = MaterialTheme.colorScheme.primary
    )

    val filteredThemes = remember(activeFilter) {
        when (activeFilter) {
            ThemeFilter.ALL -> EditorTheme.entries
            ThemeFilter.DARK -> EditorTheme.entries.filter { it.isDarkScheme == true }
            ThemeFilter.LIGHT -> EditorTheme.entries.filter { it.isDarkScheme == false }
        }
    }

    val adaptiveSpec = LocalAdaptiveDisplaySpec.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        modifier = Modifier.testTag("editor_theme_picker_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = adaptiveSpec.horizontalPadding)
                .padding(bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .padding(8.dp)
                                .size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Editor Color Theme",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Active: ${selectedTheme.displayName} · ${selectedTheme.subtitle}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("close_theme_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Close theme picker",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Live miniature code preview rendered in the currently active editor scheme
            EditorThemeLivePreviewCard(scheme = previewScheme)

            // Filter chips (All / Dark / Light)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                ThemeFilter.entries.forEach { filter ->
                    val isSelected = activeFilter == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = { activeFilter = filter },
                        label = {
                            Text(
                                text = filter.label,
                                fontSize = 12.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        leadingIcon = when (filter) {
                            ThemeFilter.DARK -> {
                                {
                                    Icon(
                                        imageVector = Icons.Default.DarkMode,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            ThemeFilter.LIGHT -> {
                                {
                                    Icon(
                                        imageVector = Icons.Default.LightMode,
                                        contentDescription = null,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                            ThemeFilter.ALL -> null
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("theme_filter_${filter.name.lowercase()}")
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 120.dp, max = adaptiveSpec.maxSheetListHeightDp.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredThemes, key = { it.id }) { theme ->
                    val scheme = resolveEditorColorScheme(
                        theme = theme,
                        isAppDark = isAppDark,
                        adaptiveSurface = MaterialTheme.colorScheme.surface,
                        adaptiveOnSurface = MaterialTheme.colorScheme.onSurface,
                        adaptiveSurfaceVariant = MaterialTheme.colorScheme.surfaceVariant,
                        adaptiveOnSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant,
                        adaptiveOutline = MaterialTheme.colorScheme.outline,
                        adaptivePrimary = MaterialTheme.colorScheme.primary
                    )
                    EditorThemeOptionCard(
                        theme = theme,
                        scheme = scheme,
                        isSelected = theme == selectedTheme,
                        onClick = { onSelectTheme(theme) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EditorThemeLivePreviewCard(scheme: EditorColorScheme) {
    val previewLines = remember { SAMPLE_PREVIEW_CODE.lines() }
    val highlighted = remember(scheme) {
        CodeSyntaxHighlighter.highlight(
            raw = SAMPLE_PREVIEW_CODE,
            filePath = "Preview.kt",
            isDark = scheme.isDark,
            palette = scheme.syntaxPalette
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = scheme.editorBackground,
        border = BorderStroke(1.dp, scheme.borderColor),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("editor_theme_live_preview")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp)
        ) {
            Column(
                modifier = Modifier
                    .background(scheme.gutterBackground)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalAlignment = Alignment.End
            ) {
                previewLines.indices.forEach { idx ->
                    val lineNum = idx + 1
                    Text(
                        text = lineNum.toString(),
                        color = if (lineNum == 3) scheme.gutterCurrentLineText else scheme.gutterText,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        fontWeight = if (lineNum == 3) FontWeight.Bold else FontWeight.Normal
                    )
                }
            }
            Box(
                modifier = Modifier
                    .width(1.dp)
                    .height((previewLines.size * 16 + 4).dp)
                    .background(scheme.gutterDivider)
            )
            Text(
                text = highlighted,
                color = scheme.editorText,
                fontFamily = FontFamily.Monospace,
                fontSize = 11.sp,
                lineHeight = 16.sp,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 10.dp, vertical = 2.dp)
            )
        }
    }
}

@Composable
private fun EditorThemeOptionCard(
    theme: EditorTheme,
    scheme: EditorColorScheme,
    isSelected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (isSelected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
        },
        border = BorderStroke(
            width = if (isSelected) 1.5.dp else 1.dp,
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("editor_theme_option_${theme.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Miniature canvas + syntax swatch preview badge
            Box(
                modifier = Modifier
                    .size(width = 54.dp, height = 38.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(scheme.editorBackground)
                    .border(1.dp, scheme.borderColor, RoundedCornerShape(8.dp))
                    .padding(5.dp)
            ) {
                Column(
                    verticalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.matchParentSize()
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(width = 18.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(scheme.syntaxPalette.keyword)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 14.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(scheme.syntaxPalette.builtIn)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(width = 12.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(scheme.syntaxPalette.method)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 20.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(scheme.syntaxPalette.string)
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(width = 16.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(scheme.syntaxPalette.number)
                        )
                        Box(
                            modifier = Modifier
                                .size(width = 10.dp, height = 4.dp)
                                .clip(CircleShape)
                                .background(scheme.syntaxPalette.comment)
                        )
                    }
                }
            }

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = theme.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Surface(
                        shape = RoundedCornerShape(4.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = theme.modeLabel,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = theme.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.CheckCircle,
                    contentDescription = "Selected theme",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}
