package com.example.apkgod.data

internal data class CompletionCatalogEntry(
    val label: String,
    val insertText: String,
    val detail: String,
    val kind: SuggestionKind,
    val cursorOffset: Int = insertText.length
)

internal object KotlinXmlCompletionCatalog {

    val kotlinAnnotations = listOf(
        CompletionCatalogEntry("@Composable", "@Composable\n", "Compose UI function", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Preview", "@Preview(showBackground = true)\n", "Compose preview", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@OptIn", "@OptIn(ExperimentalMaterial3Api::class)\n", "Opt-in experimental API", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Serializable", "@Serializable\n", "Kotlinx serialization", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Immutable", "@Immutable\n", "Compose stability hint", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Stable", "@Stable\n", "Compose stable type", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Entity", "@Entity(tableName = \"\")\n", "Room database entity", SuggestionKind.KOTLIN_ANNOTATION, 20),
        CompletionCatalogEntry("@Dao", "@Dao\n", "Room DAO interface", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Query", "@Query(\"SELECT * FROM \")\n", "Room SQL query", SuggestionKind.KOTLIN_ANNOTATION, 22),
        CompletionCatalogEntry("@Test", "@Test\n", "JUnit unit test", SuggestionKind.KOTLIN_ANNOTATION),
        CompletionCatalogEntry("@Suppress", "@Suppress(\"\")\n", "Suppress compiler warning", SuggestionKind.KOTLIN_ANNOTATION, 11),
        CompletionCatalogEntry("@JvmStatic", "@JvmStatic\n", "Static JVM method", SuggestionKind.KOTLIN_ANNOTATION)
    )

    val kotlinImports = listOf(
        CompletionCatalogEntry("androidx.compose.material3.*", "androidx.compose.material3.*", "Material 3 components", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.material3.ExperimentalMaterial3Api", "androidx.compose.material3.ExperimentalMaterial3Api", "M3 opt-in annotation", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.runtime.*", "androidx.compose.runtime.*", "Compose state & effects", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.runtime.getValue", "androidx.compose.runtime.getValue", "Compose delegate getter", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.runtime.setValue", "androidx.compose.runtime.setValue", "Compose delegate setter", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.foundation.layout.*", "androidx.compose.foundation.layout.*", "Column, Row, Box, padding", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.foundation.lazy.*", "androidx.compose.foundation.lazy.*", "LazyColumn & LazyRow", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.foundation.shape.RoundedCornerShape", "androidx.compose.foundation.shape.RoundedCornerShape", "Rounded corner shape", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.foundation.BorderStroke", "androidx.compose.foundation.BorderStroke", "Border width & color", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.foundation.clickable", "androidx.compose.foundation.clickable", "Clickable modifier", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.material.icons.Icons", "androidx.compose.material.icons.Icons", "Material Icons root", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.material.icons.filled.*", "androidx.compose.material.icons.filled.*", "Filled Material icons", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.material.icons.automirrored.filled.*", "androidx.compose.material.icons.automirrored.filled.*", "Auto-mirrored RTL icons", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.ui.Modifier", "androidx.compose.ui.Modifier", "Compose layout modifier", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.ui.Alignment", "androidx.compose.ui.Alignment", "Layout alignment", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.ui.graphics.Color", "androidx.compose.ui.graphics.Color", "Compose Color type", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.ui.text.font.FontWeight", "androidx.compose.ui.text.font.FontWeight", "Compose font weight", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.ui.unit.dp", "androidx.compose.ui.unit.dp", "Density-independent pixels", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.compose.ui.unit.sp", "androidx.compose.ui.unit.sp", "Scalable font pixels", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.lifecycle.ViewModel", "androidx.lifecycle.ViewModel", "AndroidX ViewModel", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("androidx.lifecycle.compose.collectAsStateWithLifecycle", "androidx.lifecycle.compose.collectAsStateWithLifecycle", "Lifecycle-aware Flow state", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("kotlinx.coroutines.flow.*", "kotlinx.coroutines.flow.*", "StateFlow & Flow operators", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("kotlinx.coroutines.launch", "kotlinx.coroutines.launch", "Coroutine builder", SuggestionKind.KOTLIN_SNIPPET)
    )

    val kotlinMemberMap: Map<String, List<CompletionCatalogEntry>> = mapOf(
        "Modifier" to listOf(
            CompletionCatalogEntry("fillMaxSize()", "fillMaxSize()", "Fill available width & height", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("fillMaxWidth()", "fillMaxWidth()", "Fill available width", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("fillMaxHeight()", "fillMaxHeight()", "Fill available height", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("padding()", "padding(16.dp)", "Outer/inner spacing", SuggestionKind.KOTLIN_MEMBER, 8),
            CompletionCatalogEntry("padding(horizontal, vertical)", "padding(horizontal = 16.dp, vertical = 8.dp)", "Symmetric padding", SuggestionKind.KOTLIN_MEMBER, 21),
            CompletionCatalogEntry("size()", "size(24.dp)", "Fixed square size", SuggestionKind.KOTLIN_MEMBER, 5),
            CompletionCatalogEntry("width()", "width(120.dp)", "Fixed width", SuggestionKind.KOTLIN_MEMBER, 6),
            CompletionCatalogEntry("height()", "height(48.dp)", "Fixed height", SuggestionKind.KOTLIN_MEMBER, 7),
            CompletionCatalogEntry("heightIn(min = 48.dp)", "heightIn(min = 48.dp)", "Minimum touch target height", SuggestionKind.KOTLIN_MEMBER, 15),
            CompletionCatalogEntry("widthIn(max = 600.dp)", "widthIn(max = 600.dp)", "Responsive max content width", SuggestionKind.KOTLIN_MEMBER, 14),
            CompletionCatalogEntry("minimumInteractiveComponentSize()", "minimumInteractiveComponentSize()", "Enforce 48.dp touch target", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("weight()", "weight(1f)", "Proportional flex weight", SuggestionKind.KOTLIN_MEMBER, 7),
            CompletionCatalogEntry("clickable { }", "clickable {  }", "Click handler with ripple", SuggestionKind.KOTLIN_MEMBER, 12),
            CompletionCatalogEntry("background()", "background(MaterialTheme.colorScheme.surface)", "Background fill", SuggestionKind.KOTLIN_MEMBER, 11),
            CompletionCatalogEntry("border()", "border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(12.dp))", "Outline border & shape", SuggestionKind.KOTLIN_MEMBER, 7),
            CompletionCatalogEntry("clip()", "clip(RoundedCornerShape(12.dp))", "Clip to shape", SuggestionKind.KOTLIN_MEMBER, 5),
            CompletionCatalogEntry("align()", "align(Alignment.Center)", "Align inside Box/Row/Col", SuggestionKind.KOTLIN_MEMBER, 6),
            CompletionCatalogEntry("alpha()", "alpha(0.8f)", "Layer opacity", SuggestionKind.KOTLIN_MEMBER, 6),
            CompletionCatalogEntry("verticalScroll()", "verticalScroll(rememberScrollState())", "Enable vertical scroll", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("horizontalScroll()", "horizontalScroll(rememberScrollState())", "Enable horizontal scroll", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("imePadding()", "imePadding()", "Pad above software keyboard", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("statusBarsPadding()", "statusBarsPadding()", "Pad below status bar", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("testTag()", "testTag(\"\")", "Compose UI test tag", SuggestionKind.KOTLIN_MEMBER, 9)
        ),
        "MaterialTheme" to listOf(
            CompletionCatalogEntry("colorScheme", "colorScheme", "Material 3 color tokens", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("typography", "typography", "Material 3 text styles", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("shapes", "shapes", "Material 3 corner shapes", SuggestionKind.KOTLIN_MEMBER)
        ),
        "MaterialTheme.colorScheme" to listOf(
            CompletionCatalogEntry("primary", "primary", "Brand accent color", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("onPrimary", "onPrimary", "Content on primary", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("primaryContainer", "primaryContainer", "Tonal primary container", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("onPrimaryContainer", "onPrimaryContainer", "Content on primary container", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("secondary", "secondary", "Secondary accent", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("secondaryContainer", "secondaryContainer", "Tonal secondary container", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("surface", "surface", "Card/sheet surface", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("onSurface", "onSurface", "Primary text on surface", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("surfaceVariant", "surfaceVariant", "Subtle surface variant", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("onSurfaceVariant", "onSurfaceVariant", "Muted text on surface", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("background", "background", "Screen background", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("outline", "outline", "Border & divider stroke", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("error", "error", "Error state color", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("errorContainer", "errorContainer", "Tonal error background", SuggestionKind.KOTLIN_MEMBER)
        ),
        "MaterialTheme.typography" to listOf(
            CompletionCatalogEntry("headlineLarge", "headlineLarge", "Hero display headline", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("headlineMedium", "headlineMedium", "Section headline style", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("titleLarge", "titleLarge", "Large screen title", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("titleMedium", "titleMedium", "Card header title", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("titleSmall", "titleSmall", "Compact subheader", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("bodyLarge", "bodyLarge", "Primary body copy", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("bodyMedium", "bodyMedium", "Standard body text", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("bodySmall", "bodySmall", "Caption / metadata", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("labelLarge", "labelLarge", "Primary action button text", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("labelMedium", "labelMedium", "Badge / chip label", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Icons" to listOf(
            CompletionCatalogEntry("AutoMirrored.Filled", "AutoMirrored.Filled", "RTL-aware filled icons", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Default", "Default", "Standard filled icons", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Outlined", "Outlined", "Outlined style icons", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Rounded", "Rounded", "Rounded style icons", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Icons.AutoMirrored.Filled" to listOf(
            CompletionCatalogEntry("ArrowBack", "ArrowBack", "Back navigation arrow", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("ArrowForward", "ArrowForward", "Forward navigation arrow", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Send", "Send", "Send message icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("List", "List", "List view icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("HelpOutline", "HelpOutline", "Help circle icon", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Icons.Default" to listOf(
            CompletionCatalogEntry("Add", "Add", "Plus action icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Close", "Close", "Dismiss / close icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Check", "Check", "Confirm check icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Delete", "Delete", "Trash / remove icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Edit", "Edit", "Pencil edit icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Search", "Search", "Magnifier search icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Settings", "Settings", "Gear settings icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Refresh", "Refresh", "Reload arrow icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Share", "Share", "Share sheet icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Palette", "Palette", "Color theme icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Info", "Info", "Information icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Warning", "Warning", "Warning triangle icon", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Icons.Outlined" to listOf(
            CompletionCatalogEntry("Home", "Home", "Outlined home icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Settings", "Settings", "Outlined gear icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("FavoriteBorder", "FavoriteBorder", "Outlined heart icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Delete", "Delete", "Outlined trash icon", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Info", "Info", "Outlined info icon", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Arrangement" to listOf(
            CompletionCatalogEntry("spacedBy()", "spacedBy(8.dp)", "Uniform spacing between items", SuggestionKind.KOTLIN_MEMBER, 9),
            CompletionCatalogEntry("Center", "Center", "Pack items at center", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("SpaceBetween", "SpaceBetween", "Push edges apart", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("SpaceAround", "SpaceAround", "Equal surrounding space", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("SpaceEvenly", "SpaceEvenly", "Equal gaps everywhere", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Top", "Top", "Align children to top", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Bottom", "Bottom", "Align children to bottom", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Alignment" to listOf(
            CompletionCatalogEntry("Center", "Center", "Center both axes", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("CenterHorizontally", "CenterHorizontally", "Center horizontally in Column", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("CenterVertically", "CenterVertically", "Center vertically in Row", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("TopStart", "TopStart", "Top-start corner", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("TopCenter", "TopCenter", "Top-center edge", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("BottomCenter", "BottomCenter", "Bottom-center edge", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("BottomEnd", "BottomEnd", "Bottom-end corner", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Start", "Start", "Align to start edge", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("End", "End", "Align to end edge", SuggestionKind.KOTLIN_MEMBER)
        ),
        "FontWeight" to listOf(
            CompletionCatalogEntry("Bold", "Bold", "700 weight", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("SemiBold", "SemiBold", "600 weight", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Medium", "Medium", "500 weight", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Normal", "Normal", "400 regular weight", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("ExtraBold", "ExtraBold", "800 heavy weight", SuggestionKind.KOTLIN_MEMBER)
        ),
        "TextAlign" to listOf(
            CompletionCatalogEntry("Start", "Start", "Align text to start", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Center", "Center", "Center-align text", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("End", "End", "Align text to end", SuggestionKind.KOTLIN_MEMBER)
        ),
        "TextOverflow" to listOf(
            CompletionCatalogEntry("Ellipsis", "Ellipsis", "Truncate with ... ellipsis", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Clip", "Clip", "Hard-clip overflowing text", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Visible", "Visible", "Allow overflow drawing", SuggestionKind.KOTLIN_MEMBER)
        ),
        "ContentScale" to listOf(
            CompletionCatalogEntry("Crop", "Crop", "Scale uniformly to fill", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Fit", "Fit", "Scale uniformly inside bounds", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("FillWidth", "FillWidth", "Match container width", SuggestionKind.KOTLIN_MEMBER)
        ),
        "KeyboardType" to listOf(
            CompletionCatalogEntry("Text", "Text", "Default text keyboard", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Email", "Email", "Email keyboard layout", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Number", "Number", "Numeric keypad", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Password", "Password", "Password input keyboard", SuggestionKind.KOTLIN_MEMBER)
        ),
        "ImeAction" to listOf(
            CompletionCatalogEntry("Done", "Done", "Finish editing action", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Search", "Search", "Trigger search action", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Next", "Next", "Move to next field", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Send", "Send", "Submit chat/form action", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Brush" to listOf(
            CompletionCatalogEntry("linearGradient()", "linearGradient(listOf(Color(0xFF38BDF8), Color(0xFF6366F1)))", "Directional color gradient", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("verticalGradient()", "verticalGradient(listOf(Color(0xFF1E293B), Color(0xFF0F172A)))", "Top-to-bottom gradient", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("horizontalGradient()", "horizontalGradient(listOf(Color(0xFFFFA726), Color(0xFFFF7043)))", "Left-to-right gradient", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Color" to listOf(
            CompletionCatalogEntry("Transparent", "Transparent", "0x00000000", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("White", "White", "0xFFFFFFFF", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Black", "Black", "0xFF000000", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Red", "Red", "0xFFFF0000", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Green", "Green", "0xFF00FF00", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Blue", "Blue", "0xFF0000FF", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Dispatchers" to listOf(
            CompletionCatalogEntry("IO", "IO", "Background disk/network pool", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Main", "Main", "Android UI thread", SuggestionKind.KOTLIN_MEMBER),
            CompletionCatalogEntry("Default", "Default", "CPU-bound worker pool", SuggestionKind.KOTLIN_MEMBER)
        ),
        "Log" to listOf(
            CompletionCatalogEntry("d()", "d(TAG, \"\")", "Debug log message", SuggestionKind.KOTLIN_MEMBER, 8),
            CompletionCatalogEntry("i()", "i(TAG, \"\")", "Info log message", SuggestionKind.KOTLIN_MEMBER, 8),
            CompletionCatalogEntry("w()", "w(TAG, \"\")", "Warning log message", SuggestionKind.KOTLIN_MEMBER, 8),
            CompletionCatalogEntry("e()", "e(TAG, \"\", throwable)", "Error log message", SuggestionKind.KOTLIN_MEMBER, 8)
        )
    )

    val composeParameterMap: Map<String, List<CompletionCatalogEntry>> = mapOf(
        "Column" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("verticalArrangement =", "verticalArrangement = Arrangement.spacedBy(8.dp)", "Vertical spacing/alignment", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("horizontalAlignment =", "horizontalAlignment = Alignment.CenterHorizontally", "Horizontal child alignment", SuggestionKind.ATTRIBUTE)
        ),
        "Row" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("horizontalArrangement =", "horizontalArrangement = Arrangement.spacedBy(8.dp)", "Horizontal spacing/alignment", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("verticalAlignment =", "verticalAlignment = Alignment.CenterVertically", "Vertical child alignment", SuggestionKind.ATTRIBUTE)
        ),
        "Box" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("contentAlignment =", "contentAlignment = Alignment.Center", "Overlay alignment inside Box", SuggestionKind.ATTRIBUTE)
        ),
        "LazyColumn" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("state =", "state = rememberLazyListState()", "Scroll state controller", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("contentPadding =", "contentPadding = PaddingValues(16.dp)", "Inner list padding", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("verticalArrangement =", "verticalArrangement = Arrangement.spacedBy(8.dp)", "Item gap spacing", SuggestionKind.ATTRIBUTE)
        ),
        "LazyRow" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("contentPadding =", "contentPadding = PaddingValues(horizontal = 16.dp)", "Horizontal edge padding", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("horizontalArrangement =", "horizontalArrangement = Arrangement.spacedBy(8.dp)", "Horizontal item gap", SuggestionKind.ATTRIBUTE)
        ),
        "Scaffold" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier.fillMaxSize()", "Scaffold root modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("topBar =", "topBar = {  }", "Top app bar slot", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("bottomBar =", "bottomBar = {  }", "Bottom navigation slot", SuggestionKind.ATTRIBUTE, 14),
            CompletionCatalogEntry("floatingActionButton =", "floatingActionButton = {  }", "Primary FAB slot", SuggestionKind.ATTRIBUTE, 25),
            CompletionCatalogEntry("snackbarHost =", "snackbarHost = { SnackbarHost(snackbarHostState) }", "Snackbar overlay slot", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("containerColor =", "containerColor = MaterialTheme.colorScheme.background", "Screen background color", SuggestionKind.ATTRIBUTE)
        ),
        "Surface" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Interactive card tap", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("shape =", "shape = RoundedCornerShape(14.dp)", "Corner shape", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("color =", "color = MaterialTheme.colorScheme.surface", "Surface fill color", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("border =", "border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)", "Outline border stroke", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("tonalElevation =", "tonalElevation = 2.dp", "Material 3 tonal elevation", SuggestionKind.ATTRIBUTE)
        ),
        "Card" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier.fillMaxWidth()", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Card click handler", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("shape =", "shape = RoundedCornerShape(16.dp)", "Card corner radius", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("colors =", "colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)", "Material 3 card colors", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("border =", "border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)", "Card border stroke", SuggestionKind.ATTRIBUTE)
        ),
        "Text" to listOf(
            CompletionCatalogEntry("text =", "text = \"\"", "Displayed string text", SuggestionKind.ATTRIBUTE, 8),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("color =", "color = MaterialTheme.colorScheme.onSurface", "Text color", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("fontSize =", "fontSize = 14.sp", "Font size in sp", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("fontWeight =", "fontWeight = FontWeight.SemiBold", "Font weight", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("style =", "style = MaterialTheme.typography.bodyMedium", "Material 3 text style", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("textAlign =", "textAlign = TextAlign.Start", "Horizontal alignment", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("maxLines =", "maxLines = 1", "Maximum visible lines", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("overflow =", "overflow = TextOverflow.Ellipsis", "Overflow ellipsis behavior", SuggestionKind.ATTRIBUTE)
        ),
        "Button" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Button click callback", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier.heightIn(min = 48.dp)", "Button layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("enabled =", "enabled = true", "Enable/disable control", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("shape =", "shape = RoundedCornerShape(12.dp)", "Button corner shape", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("colors =", "colors = ButtonDefaults.buttonColors()", "Material 3 button colors", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("contentPadding =", "contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp)", "Inner button padding", SuggestionKind.ATTRIBUTE)
        ),
        "OutlinedButton" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Button click callback", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Button layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("enabled =", "enabled = true", "Enable/disable control", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("shape =", "shape = RoundedCornerShape(12.dp)", "Button corner shape", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("border =", "border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)", "Outline stroke", SuggestionKind.ATTRIBUTE)
        ),
        "TextButton" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Action callback", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("enabled =", "enabled = true", "Enable/disable control", SuggestionKind.ATTRIBUTE)
        ),
        "FilledTonalButton" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Action callback", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("enabled =", "enabled = true", "Enable/disable control", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("shape =", "shape = RoundedCornerShape(12.dp)", "Button corner shape", SuggestionKind.ATTRIBUTE)
        ),
        "FloatingActionButton" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Primary FAB action", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Compose layout modifier", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("containerColor =", "containerColor = MaterialTheme.colorScheme.primary", "FAB fill color", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("contentColor =", "contentColor = MaterialTheme.colorScheme.onPrimary", "FAB icon color", SuggestionKind.ATTRIBUTE)
        ),
        "IconButton" to listOf(
            CompletionCatalogEntry("onClick =", "onClick = {  }", "Icon tap handler", SuggestionKind.ATTRIBUTE, 11),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "IconButton modifier (48.dp default)", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("enabled =", "enabled = true", "Enable/disable button", SuggestionKind.ATTRIBUTE)
        ),
        "Icon" to listOf(
            CompletionCatalogEntry("imageVector =", "imageVector = Icons.Default.Add", "Vector icon graphic", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("contentDescription =", "contentDescription = null", "Accessibility label", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("tint =", "tint = MaterialTheme.colorScheme.onSurface", "Icon tint color", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("modifier =", "modifier = Modifier.size(20.dp)", "Icon sizing modifier", SuggestionKind.ATTRIBUTE)
        ),
        "Image" to listOf(
            CompletionCatalogEntry("painter =", "painter = painterResource(id = )", "Image painter resource", SuggestionKind.ATTRIBUTE, 30),
            CompletionCatalogEntry("contentDescription =", "contentDescription = \"\"", "Accessibility description", SuggestionKind.ATTRIBUTE, 22),
            CompletionCatalogEntry("contentScale =", "contentScale = ContentScale.Crop", "Image crop/fit scaling", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("modifier =", "modifier = Modifier", "Image layout modifier", SuggestionKind.ATTRIBUTE)
        ),
        "OutlinedTextField" to listOf(
            CompletionCatalogEntry("value =", "value = text", "Current input string", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("onValueChange =", "onValueChange = { text = it }", "Text update callback", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("label =", "label = { Text(\"\") }", "Floating label slot", SuggestionKind.ATTRIBUTE, 16),
            CompletionCatalogEntry("placeholder =", "placeholder = { Text(\"\") }", "Hint text slot", SuggestionKind.ATTRIBUTE, 22),
            CompletionCatalogEntry("leadingIcon =", "leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) }", "Leading icon slot", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("trailingIcon =", "trailingIcon = {  }", "Trailing icon/clear button", SuggestionKind.ATTRIBUTE, 17),
            CompletionCatalogEntry("singleLine =", "singleLine = true", "Restrict to one line", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("maxLines =", "maxLines = 4", "Max visible lines", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("isError =", "isError = false", "Validation error highlight", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("shape =", "shape = RoundedCornerShape(12.dp)", "Field border radius", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("modifier =", "modifier = Modifier.fillMaxWidth()", "Compose layout modifier", SuggestionKind.ATTRIBUTE)
        ),
        "TextField" to listOf(
            CompletionCatalogEntry("value =", "value = text", "Current input string", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("onValueChange =", "onValueChange = { text = it }", "Text update callback", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("label =", "label = { Text(\"\") }", "Floating label slot", SuggestionKind.ATTRIBUTE, 16),
            CompletionCatalogEntry("singleLine =", "singleLine = true", "Restrict to one line", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("modifier =", "modifier = Modifier.fillMaxWidth()", "Compose layout modifier", SuggestionKind.ATTRIBUTE)
        ),
        "TopAppBar" to listOf(
            CompletionCatalogEntry("title =", "title = { Text(\"\") }", "App bar title slot", SuggestionKind.ATTRIBUTE, 16),
            CompletionCatalogEntry("navigationIcon =", "navigationIcon = { IconButton(onClick = {  }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = \"Back\") } }", "Leading nav button", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("actions =", "actions = {  }", "Trailing action buttons", SuggestionKind.ATTRIBUTE, 12),
            CompletionCatalogEntry("colors =", "colors = TopAppBarDefaults.topAppBarColors()", "Material 3 bar colors", SuggestionKind.ATTRIBUTE)
        ),
        "AlertDialog" to listOf(
            CompletionCatalogEntry("onDismissRequest =", "onDismissRequest = {  }", "Outside tap / back dismiss", SuggestionKind.ATTRIBUTE, 21),
            CompletionCatalogEntry("confirmButton =", "confirmButton = { TextButton(onClick = {  }) { Text(\"OK\") } }", "Primary dialog action", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("dismissButton =", "dismissButton = { TextButton(onClick = {  }) { Text(\"Cancel\") } }", "Secondary cancel action", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("title =", "title = { Text(\"\") }", "Dialog heading", SuggestionKind.ATTRIBUTE, 16),
            CompletionCatalogEntry("text =", "text = { Text(\"\") }", "Dialog body content", SuggestionKind.ATTRIBUTE, 15)
        ),
        "ModalBottomSheet" to listOf(
            CompletionCatalogEntry("onDismissRequest =", "onDismissRequest = {  }", "Dismiss sheet callback", SuggestionKind.ATTRIBUTE, 21),
            CompletionCatalogEntry("sheetState =", "sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)", "Bottom sheet expansion state", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("containerColor =", "containerColor = MaterialTheme.colorScheme.surface", "Sheet background color", SuggestionKind.ATTRIBUTE)
        ),
        "Spacer" to listOf(
            CompletionCatalogEntry("modifier =", "modifier = Modifier.height(12.dp)", "Spacer dimensions", SuggestionKind.ATTRIBUTE)
        ),
        "AnimatedVisibility" to listOf(
            CompletionCatalogEntry("visible =", "visible = ", "Boolean visibility state", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("enter =", "enter = fadeIn() + expandVertically()", "Enter transition", SuggestionKind.ATTRIBUTE),
            CompletionCatalogEntry("exit =", "exit = fadeOut() + shrinkVertically()", "Exit transition", SuggestionKind.ATTRIBUTE)
        )
    )

    val kotlinExtensionMembers = listOf(
        CompletionCatalogEntry("collectAsState()", "collectAsState()", "Observe StateFlow in Compose", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("collectAsStateWithLifecycle()", "collectAsStateWithLifecycle()", "Lifecycle-safe Flow state", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("let { }", "let { it ->\n    \n}", "Scoped null-safe transform", SuggestionKind.KOTLIN_MEMBER, 15),
        CompletionCatalogEntry("apply { }", "apply {\n    \n}", "Configure receiver & return it", SuggestionKind.KOTLIN_MEMBER, 12),
        CompletionCatalogEntry("also { }", "also {\n    \n}", "Side-effect on receiver", SuggestionKind.KOTLIN_MEMBER, 11),
        CompletionCatalogEntry("map { }", "map { it }", "Transform collection items", SuggestionKind.KOTLIN_MEMBER, 8),
        CompletionCatalogEntry("filter { }", "filter { it }", "Filter matching items", SuggestionKind.KOTLIN_MEMBER, 11),
        CompletionCatalogEntry("forEach { }", "forEach { item ->\n    \n}", "Iterate collection items", SuggestionKind.KOTLIN_MEMBER, 22),
        CompletionCatalogEntry("firstOrNull { }", "firstOrNull { it }", "Find first matching item", SuggestionKind.KOTLIN_MEMBER, 16),
        CompletionCatalogEntry("isEmpty()", "isEmpty()", "Check empty string/collection", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("isNotEmpty()", "isNotEmpty()", "Check non-empty", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("orEmpty()", "orEmpty()", "Fallback to empty string/list", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("trim()", "trim()", "Strip leading/trailing space", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("toString()", "toString()", "Convert to String", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("copy()", "copy()", "Clone data class with overrides", SuggestionKind.KOTLIN_MEMBER, 5),
        CompletionCatalogEntry("value", "value", "State / StateFlow current value", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("dp", "dp", "Density-independent pixels", SuggestionKind.KOTLIN_MEMBER),
        CompletionCatalogEntry("sp", "sp", "Scaled font pixels", SuggestionKind.KOTLIN_MEMBER)
    )

    val kotlinGeneralSnippets = listOf(
        CompletionCatalogEntry("@Composable", "@Composable\nfun Screen() {\n    \n}", "Compose UI function", SuggestionKind.KOTLIN_ANNOTATION, 16),
        CompletionCatalogEntry("@Preview", "@Preview(showBackground = true)\n@Composable\nprivate fun ScreenPreview() {\n    \n}", "Compose Android Studio preview", SuggestionKind.KOTLIN_ANNOTATION, 79),
        CompletionCatalogEntry("fun ", "fun name() {\n    \n}", "Function declaration", SuggestionKind.KOTLIN_KEYWORD, 4),
        CompletionCatalogEntry("suspend fun ", "suspend fun fetchData() {\n    \n}", "Coroutine suspend function", SuggestionKind.KOTLIN_KEYWORD, 12),
        CompletionCatalogEntry("val ", "val name = ", "Immutable local property", SuggestionKind.KOTLIN_KEYWORD, 4),
        CompletionCatalogEntry("var ", "var state by remember { mutableStateOf(\"\") }", "Mutable Compose state", SuggestionKind.KOTLIN_KEYWORD, 4),
        CompletionCatalogEntry("private val ", "private val _state = MutableStateFlow()", "Backing StateFlow", SuggestionKind.KOTLIN_KEYWORD, 12),
        CompletionCatalogEntry("data class ", "data class Item(\n    val id: String\n)", "Immutable data model", SuggestionKind.KOTLIN_KEYWORD, 11),
        CompletionCatalogEntry("sealed interface ", "sealed interface UiState {\n    data object Loading : UiState\n}", "Exhaustive UI state hierarchy", SuggestionKind.KOTLIN_KEYWORD, 17),
        CompletionCatalogEntry("enum class ", "enum class Status {\n    IDLE, ACTIVE\n}", "Enumeration type", SuggestionKind.KOTLIN_KEYWORD, 11),
        CompletionCatalogEntry("when ()", "when (value) {\n    else -> Unit\n}", "Pattern matching expression", SuggestionKind.KOTLIN_KEYWORD, 6),
        CompletionCatalogEntry("try / catch", "try {\n    \n} catch (e: Exception) {\n    \n}", "Exception handling block", SuggestionKind.KOTLIN_KEYWORD, 10),
        CompletionCatalogEntry("Scaffold", "Scaffold(\n    topBar = { }\n) { innerPadding ->\n    Column(modifier = Modifier.padding(innerPadding)) {\n        \n    }\n}", "Material 3 screen scaffold", SuggestionKind.KOTLIN_SNIPPET, 93),
        CompletionCatalogEntry("TopAppBar", "TopAppBar(\n    title = { Text(\"Title\") }\n)", "Material 3 top app bar", SuggestionKind.KOTLIN_SNIPPET, 29),
        CompletionCatalogEntry("NavigationBar", "NavigationBar {\n    NavigationBarItem(\n        selected = true,\n        onClick = {  },\n        icon = { Icon(Icons.Default.Home, contentDescription = \"Home\") },\n        label = { Text(\"Home\") }\n    )\n}", "Material 3 bottom bar", SuggestionKind.KOTLIN_SNIPPET, 70),
        CompletionCatalogEntry("Column", "Column(\n    modifier = Modifier.fillMaxSize().padding(16.dp),\n    verticalArrangement = Arrangement.spacedBy(12.dp)\n) {\n    \n}", "Vertical Compose layout", SuggestionKind.KOTLIN_SNIPPET, 118),
        CompletionCatalogEntry("Row", "Row(\n    verticalAlignment = Alignment.CenterVertically,\n    horizontalArrangement = Arrangement.spacedBy(8.dp)\n) {\n    \n}", "Horizontal Compose layout", SuggestionKind.KOTLIN_SNIPPET, 117),
        CompletionCatalogEntry("Box", "Box(\n    modifier = Modifier.fillMaxSize(),\n    contentAlignment = Alignment.Center\n) {\n    \n}", "Layered Compose container", SuggestionKind.KOTLIN_SNIPPET, 88),
        CompletionCatalogEntry("LazyColumn", "LazyColumn(\n    contentPadding = PaddingValues(16.dp),\n    verticalArrangement = Arrangement.spacedBy(8.dp)\n) {\n    items(items) { item ->\n        \n    }\n}", "Scrollable vertical list", SuggestionKind.KOTLIN_SNIPPET, 134),
        CompletionCatalogEntry("LazyRow", "LazyRow(\n    contentPadding = PaddingValues(horizontal = 16.dp),\n    horizontalArrangement = Arrangement.spacedBy(8.dp)\n) {\n    items(items) { item ->\n        \n    }\n}", "Scrollable horizontal list", SuggestionKind.KOTLIN_SNIPPET, 144),
        CompletionCatalogEntry("Surface", "Surface(\n    shape = RoundedCornerShape(12.dp),\n    color = MaterialTheme.colorScheme.surface\n) {\n    \n}", "Material 3 styled container", SuggestionKind.KOTLIN_SNIPPET, 94),
        CompletionCatalogEntry("Card", "Card(\n    modifier = Modifier.fillMaxWidth()\n) {\n    Column(modifier = Modifier.padding(16.dp)) {\n        \n    }\n}", "Material 3 card", SuggestionKind.KOTLIN_SNIPPET, 99),
        CompletionCatalogEntry("Text", "Text(\n    text = \"\",\n    style = MaterialTheme.typography.bodyMedium\n)", "Material 3 text label", SuggestionKind.KOTLIN_SNIPPET, 19),
        CompletionCatalogEntry("Button", "Button(onClick = {  }) {\n    Text(\"Continue\")\n}", "Primary Material 3 button", SuggestionKind.KOTLIN_SNIPPET, 19),
        CompletionCatalogEntry("OutlinedButton", "OutlinedButton(onClick = {  }) {\n    Text(\"Cancel\")\n}", "Secondary outlined button", SuggestionKind.KOTLIN_SNIPPET, 27),
        CompletionCatalogEntry("TextButton", "TextButton(onClick = {  }) {\n    Text(\"Skip\")\n}", "Low-emphasis text button", SuggestionKind.KOTLIN_SNIPPET, 23),
        CompletionCatalogEntry("FloatingActionButton", "FloatingActionButton(onClick = {  }) {\n    Icon(Icons.Default.Add, contentDescription = \"Add\")\n}", "Primary floating action button", SuggestionKind.KOTLIN_SNIPPET, 33),
        CompletionCatalogEntry("OutlinedTextField", "OutlinedTextField(\n    value = text,\n    onValueChange = { text = it },\n    label = { Text(\"Label\") }\n)", "Material 3 text input", SuggestionKind.KOTLIN_SNIPPET, 31),
        CompletionCatalogEntry("IconButton", "IconButton(onClick = {  }) {\n    Icon(Icons.Default.Add, contentDescription = \"Add\")\n}", "Accessible icon button", SuggestionKind.KOTLIN_SNIPPET, 23),
        CompletionCatalogEntry("FilterChip", "FilterChip(\n    selected = isSelected,\n    onClick = { isSelected = !isSelected },\n    label = { Text(\"Filter\") }\n)", "Material 3 filter chip", SuggestionKind.KOTLIN_SNIPPET, 89),
        CompletionCatalogEntry("Switch", "Switch(\n    checked = enabled,\n    onCheckedChange = { enabled = it }\n)", "Material 3 toggle switch", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("Checkbox", "Checkbox(\n    checked = isChecked,\n    onCheckedChange = { isChecked = it }\n)", "Material 3 checkbox", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("CircularProgressIndicator", "CircularProgressIndicator(modifier = Modifier.size(24.dp))", "Indeterminate loading spinner", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("Spacer", "Spacer(modifier = Modifier.height(12.dp))", "Vertical or horizontal gap", SuggestionKind.KOTLIN_SNIPPET, 33),
        CompletionCatalogEntry("HorizontalDivider", "HorizontalDivider(color = MaterialTheme.colorScheme.outline)", "Section divider line", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("AlertDialog", "AlertDialog(\n    onDismissRequest = {  },\n    title = { Text(\"Title\") },\n    text = { Text(\"Message\") },\n    confirmButton = { TextButton(onClick = {  }) { Text(\"OK\") } }\n)", "Material 3 confirmation dialog", SuggestionKind.KOTLIN_SNIPPET, 38),
        CompletionCatalogEntry("ModalBottomSheet", "ModalBottomSheet(onDismissRequest = {  }) {\n    Column(modifier = Modifier.padding(16.dp)) {\n        \n    }\n}", "Material 3 bottom sheet", SuggestionKind.KOTLIN_SNIPPET, 38),
        CompletionCatalogEntry("AnimatedVisibility", "AnimatedVisibility(visible = isVisible) {\n    \n}", "Animated show/hide wrapper", SuggestionKind.KOTLIN_SNIPPET, 46),
        CompletionCatalogEntry("LaunchedEffect", "LaunchedEffect(Unit) {\n    \n}", "Run coroutine on composition", SuggestionKind.KOTLIN_SNIPPET, 27),
        CompletionCatalogEntry("DisposableEffect", "DisposableEffect(Unit) {\n    onDispose {  }\n}", "Lifecycle cleanup side-effect", SuggestionKind.KOTLIN_SNIPPET, 40),
        CompletionCatalogEntry("remember { mutableStateOf() }", "remember { mutableStateOf(\"\") }", "Compose state holder", SuggestionKind.KOTLIN_SNIPPET, 26),
        CompletionCatalogEntry("rememberSaveable { }", "rememberSaveable { mutableStateOf(\"\") }", "State preserved across config changes", SuggestionKind.KOTLIN_SNIPPET, 34),
        CompletionCatalogEntry("rememberCoroutineScope()", "rememberCoroutineScope()", "Composition-scoped coroutine launcher", SuggestionKind.KOTLIN_SNIPPET),
        CompletionCatalogEntry("derivedStateOf { }", "derivedStateOf {  }", "Memoized computed Compose state", SuggestionKind.KOTLIN_SNIPPET, 17),
        CompletionCatalogEntry("Modifier", "Modifier", "Compose layout modifier chain", SuggestionKind.KOTLIN_SNIPPET)
    )

    val xmlManifestTags = listOf(
        CompletionCatalogEntry("<uses-permission>", "<uses-permission android:name=\"android.permission.INTERNET\" />", "Declare app permission", SuggestionKind.TAG, 49),
        CompletionCatalogEntry("<application>", "<application\n    android:label=\"@string/app_name\"\n    android:icon=\"@mipmap/ic_launcher\">\n    \n</application>", "Application manifest block", SuggestionKind.TAG, 99),
        CompletionCatalogEntry("<activity>", "<activity\n    android:name=\".MainActivity\"\n    android:exported=\"true\">\n    \n</activity>", "Declare activity component", SuggestionKind.TAG, 29),
        CompletionCatalogEntry("<intent-filter>", "<intent-filter>\n    <action android:name=\"android.intent.action.MAIN\" />\n    <category android:name=\"android.intent.category.LAUNCHER\" />\n</intent-filter>", "Launcher intent filter", SuggestionKind.TAG),
        CompletionCatalogEntry("<action>", "<action android:name=\"android.intent.action.\" />", "Intent action entry", SuggestionKind.TAG, 44),
        CompletionCatalogEntry("<category>", "<category android:name=\"android.intent.category.\" />", "Intent category entry", SuggestionKind.TAG, 48),
        CompletionCatalogEntry("<service>", "<service\n    android:name=\".MyService\"\n    android:exported=\"false\" />", "Background service", SuggestionKind.TAG, 28),
        CompletionCatalogEntry("<receiver>", "<receiver\n    android:name=\".MyReceiver\"\n    android:exported=\"false\" />", "Broadcast receiver", SuggestionKind.TAG, 29),
        CompletionCatalogEntry("<meta-data>", "<meta-data\n    android:name=\"\"\n    android:value=\"\" />", "Manifest metadata key-value", SuggestionKind.TAG, 29)
    )

    val xmlResourceTags = listOf(
        CompletionCatalogEntry("<string>", "<string name=\"\"></string>", "String resource entry", SuggestionKind.TAG, 14),
        CompletionCatalogEntry("<color>", "<color name=\"\">#FF</color>", "Color resource hex", SuggestionKind.TAG, 13),
        CompletionCatalogEntry("<style>", "<style name=\"\" parent=\"\">\n    <item name=\"\"></item>\n</style>", "Theme or widget style", SuggestionKind.TAG, 13),
        CompletionCatalogEntry("<item>", "<item name=\"\"></item>", "Style or selector item", SuggestionKind.TAG, 12),
        CompletionCatalogEntry("<dimen>", "<dimen name=\"\">16dp</dimen>", "Dimension resource", SuggestionKind.TAG, 13),
        CompletionCatalogEntry("<bool>", "<bool name=\"\">true</bool>", "Boolean resource", SuggestionKind.TAG, 12),
        CompletionCatalogEntry("<integer>", "<integer name=\"\">0</integer>", "Integer resource", SuggestionKind.TAG, 15),
        CompletionCatalogEntry("<string-array>", "<string-array name=\"\">\n    <item></item>\n</string-array>", "Array of strings", SuggestionKind.TAG, 20)
    )

    val xmlLayoutTags = listOf(
        CompletionCatalogEntry("<LinearLayout>", "<LinearLayout\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:orientation=\"vertical\">\n    \n</LinearLayout>", "Linear box layout", SuggestionKind.TAG, 131),
        CompletionCatalogEntry("<androidx.constraintlayout.widget.ConstraintLayout>", "<androidx.constraintlayout.widget.ConstraintLayout\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"match_parent\">\n    \n</androidx.constraintlayout.widget.ConstraintLayout>", "Constraint layout container", SuggestionKind.TAG, 137),
        CompletionCatalogEntry("<FrameLayout>", "<FrameLayout\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"match_parent\">\n    \n</FrameLayout>", "Layered frame container", SuggestionKind.TAG, 97),
        CompletionCatalogEntry("<ScrollView>", "<ScrollView\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"match_parent\">\n    \n</ScrollView>", "Vertically scrollable wrapper", SuggestionKind.TAG, 96),
        CompletionCatalogEntry("<TextView>", "<TextView\n    android:id=\"@+id/\"\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"\" />", "Text label view", SuggestionKind.TAG, 29),
        CompletionCatalogEntry("<Button>", "<Button\n    android:id=\"@+id/\"\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:text=\"Action\" />", "Clickable button view", SuggestionKind.TAG, 27),
        CompletionCatalogEntry("<ImageView>", "<ImageView\n    android:id=\"@+id/\"\n    android:layout_width=\"wrap_content\"\n    android:layout_height=\"wrap_content\"\n    android:contentDescription=\"\" />", "Image view", SuggestionKind.TAG, 30),
        CompletionCatalogEntry("<EditText>", "<EditText\n    android:id=\"@+id/\"\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"wrap_content\"\n    android:hint=\"\" />", "Editable text field", SuggestionKind.TAG, 29),
        CompletionCatalogEntry("<androidx.compose.ui.platform.ComposeView>", "<androidx.compose.ui.platform.ComposeView\n    android:id=\"@+id/compose_view\"\n    android:layout_width=\"match_parent\"\n    android:layout_height=\"match_parent\" />", "Embed Jetpack Compose UI", SuggestionKind.TAG, 60),
        CompletionCatalogEntry("<path>", "<path\n    android:fillColor=\"#FF000000\"\n    android:pathData=\"M0,0 L24,24\" />", "Vector drawable path", SuggestionKind.TAG, 28)
    )

    val xmlManifestAttributes = listOf(
        CompletionCatalogEntry("android:name", "android:name=\"\"", "Component or permission name", SuggestionKind.ATTRIBUTE, 14),
        CompletionCatalogEntry("android:exported", "android:exported=\"true\"", "Allow external launch", SuggestionKind.ATTRIBUTE, 18),
        CompletionCatalogEntry("android:label", "android:label=\"@string/app_name\"", "Human-readable label", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:icon", "android:icon=\"@mipmap/ic_launcher\"", "App launcher icon", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:roundIcon", "android:roundIcon=\"@mipmap/ic_launcher_round\"", "Round launcher icon", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:theme", "android:theme=\"@style/\"", "Theme style reference", SuggestionKind.ATTRIBUTE, 22),
        CompletionCatalogEntry("android:allowBackup", "android:allowBackup=\"true\"", "Enable auto backup", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:supportsRtl", "android:supportsRtl=\"true\"", "Right-to-left layout support", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("xmlns:android", "xmlns:android=\"http://schemas.android.com/apk/res/android\"", "Android XML namespace", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("xmlns:tools", "xmlns:tools=\"http://schemas.android.com/tools\"", "Android Studio tools namespace", SuggestionKind.ATTRIBUTE)
    )

    val xmlResourceAttributes = listOf(
        CompletionCatalogEntry("name", "name=\"\"", "Resource identifier", SuggestionKind.ATTRIBUTE, 6),
        CompletionCatalogEntry("parent", "parent=\"\"", "Parent style name", SuggestionKind.ATTRIBUTE, 8),
        CompletionCatalogEntry("translatable", "translatable=\"false\"", "Mark non-translatable", SuggestionKind.ATTRIBUTE)
    )

    val xmlLayoutAttributes = listOf(
        CompletionCatalogEntry("android:id", "android:id=\"@+id/\"", "Unique view ID", SuggestionKind.ATTRIBUTE, 17),
        CompletionCatalogEntry("android:layout_width", "android:layout_width=\"match_parent\"", "Width constraint", SuggestionKind.ATTRIBUTE, 22),
        CompletionCatalogEntry("android:layout_height", "android:layout_height=\"wrap_content\"", "Height constraint", SuggestionKind.ATTRIBUTE, 23),
        CompletionCatalogEntry("android:orientation", "android:orientation=\"vertical\"", "LinearLayout axis", SuggestionKind.ATTRIBUTE, 21),
        CompletionCatalogEntry("android:padding", "android:padding=\"16dp\"", "Inner padding", SuggestionKind.ATTRIBUTE, 17),
        CompletionCatalogEntry("android:layout_margin", "android:layout_margin=\"8dp\"", "Outer margin", SuggestionKind.ATTRIBUTE, 23),
        CompletionCatalogEntry("android:text", "android:text=\"\"", "Displayed string/literal", SuggestionKind.ATTRIBUTE, 14),
        CompletionCatalogEntry("android:textSize", "android:textSize=\"16sp\"", "Font size", SuggestionKind.ATTRIBUTE, 18),
        CompletionCatalogEntry("android:textColor", "android:textColor=\"@color/\"", "Text color resource", SuggestionKind.ATTRIBUTE, 26),
        CompletionCatalogEntry("android:background", "android:background=\"\"", "View background", SuggestionKind.ATTRIBUTE, 20),
        CompletionCatalogEntry("android:gravity", "android:gravity=\"center\"", "Inner content gravity", SuggestionKind.ATTRIBUTE, 17),
        CompletionCatalogEntry("android:visibility", "android:visibility=\"visible\"", "visible / invisible / gone", SuggestionKind.ATTRIBUTE, 20),
        CompletionCatalogEntry("android:contentDescription", "android:contentDescription=\"\"", "Accessibility description", SuggestionKind.ATTRIBUTE, 28),
        CompletionCatalogEntry("app:layout_constraintTop_toTopOf", "app:layout_constraintTop_toTopOf=\"parent\"", "Constrain top edge", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("app:layout_constraintStart_toStartOf", "app:layout_constraintStart_toStartOf=\"parent\"", "Constrain start edge", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("app:layout_constraintEnd_toEndOf", "app:layout_constraintEnd_toEndOf=\"parent\"", "Constrain end edge", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("xmlns:android", "xmlns:android=\"http://schemas.android.com/apk/res/android\"", "Android namespace", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("xmlns:app", "xmlns:app=\"http://schemas.android.com/apk/res-auto\"", "App/custom attribute namespace", SuggestionKind.ATTRIBUTE)
    )

    val xmlVectorAttributes = listOf(
        CompletionCatalogEntry("android:width", "android:width=\"24dp\"", "Intrinsic vector width", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:height", "android:height=\"24dp\"", "Intrinsic vector height", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:viewportWidth", "android:viewportWidth=\"24\"", "Vector canvas width", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:viewportHeight", "android:viewportHeight=\"24\"", "Vector canvas height", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:fillColor", "android:fillColor=\"#FF000000\"", "Path fill color", SuggestionKind.ATTRIBUTE),
        CompletionCatalogEntry("android:pathData", "android:pathData=\"\"", "SVG path commands", SuggestionKind.ATTRIBUTE, 18)
    )

    fun xmlAttributeValuesFor(
        attributeName: String,
        enclosingTag: String,
        projectStrings: List<String>,
        projectColors: List<String>,
        projectIds: List<String>
    ): List<CompletionCatalogEntry> {
        val attr = attributeName.lowercase()
        val tag = enclosingTag.lowercase()
        return when {
            attr == "android:layout_width" || attr == "android:layout_height" -> listOf(
                CompletionCatalogEntry("match_parent", "match_parent", "Fill parent dimension", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("wrap_content", "wrap_content", "Size to content", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("0dp", "0dp", "Constraint match_constraint", SuggestionKind.XML_VALUE)
            )
            attr == "android:orientation" -> listOf(
                CompletionCatalogEntry("vertical", "vertical", "Stack children vertically", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("horizontal", "horizontal", "Arrange children horizontally", SuggestionKind.XML_VALUE)
            )
            attr == "android:visibility" -> listOf(
                CompletionCatalogEntry("visible", "visible", "Render & occupy space", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("invisible", "invisible", "Hidden, keeps bounds", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("gone", "gone", "Hidden & collapsed", SuggestionKind.XML_VALUE)
            )
            attr == "android:gravity" || attr == "android:layout_gravity" -> listOf(
                CompletionCatalogEntry("center", "center", "Center both axes", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("center_vertical", "center_vertical", "Center vertically", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("center_horizontal", "center_horizontal", "Center horizontally", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("start", "start", "Start edge", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("end", "end", "End edge", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("top", "top", "Top edge", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("bottom", "bottom", "Bottom edge", SuggestionKind.XML_VALUE)
            )
            attr == "android:exported" || attr == "android:enabled" || attr == "android:clickable" ||
                attr == "android:allowbackup" || attr == "android:supportsrtl" || attr == "translatable" -> listOf(
                CompletionCatalogEntry("true", "true", "Enable flag", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("false", "false", "Disable flag", SuggestionKind.XML_VALUE)
            )
            attr == "android:inputtype" -> listOf(
                CompletionCatalogEntry("text", "text", "Standard text", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("textEmailAddress", "textEmailAddress", "Email keyboard", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("textPassword", "textPassword", "Masked password", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("number", "number", "Numeric keypad", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("textMultiLine", "textMultiLine", "Multi-line editor", SuggestionKind.XML_VALUE)
            )
            attr.startsWith("app:layout_constraint") -> buildList {
                add(CompletionCatalogEntry("parent", "parent", "Constrain to parent container", SuggestionKind.XML_VALUE))
                projectIds.forEach { id ->
                    add(CompletionCatalogEntry("@id/$id", "@id/$id", "Project view ID", SuggestionKind.XML_VALUE))
                }
            }
            attr == "android:name" && tag == "uses-permission" -> listOf(
                CompletionCatalogEntry("android.permission.INTERNET", "android.permission.INTERNET", "Network access", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("android.permission.CAMERA", "android.permission.CAMERA", "Camera capture", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("android.permission.ACCESS_FINE_LOCATION", "android.permission.ACCESS_FINE_LOCATION", "Precise GPS location", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("android.permission.POST_NOTIFICATIONS", "android.permission.POST_NOTIFICATIONS", "Show notifications", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("android.permission.VIBRATE", "android.permission.VIBRATE", "Haptic vibration", SuggestionKind.XML_VALUE)
            )
            attr == "android:name" && tag == "action" -> listOf(
                CompletionCatalogEntry("android.intent.action.MAIN", "android.intent.action.MAIN", "App entry action", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("android.intent.action.VIEW", "android.intent.action.VIEW", "Deep link view action", SuggestionKind.XML_VALUE)
            )
            attr == "android:name" && tag == "category" -> listOf(
                CompletionCatalogEntry("android.intent.category.LAUNCHER", "android.intent.category.LAUNCHER", "Home screen launcher", SuggestionKind.XML_VALUE),
                CompletionCatalogEntry("android.intent.category.DEFAULT", "android.intent.category.DEFAULT", "Implicit intent default", SuggestionKind.XML_VALUE)
            )
            attr == "android:id" -> buildList {
                add(CompletionCatalogEntry("@+id/", "@+id/", "Declare new view ID", SuggestionKind.XML_VALUE))
                projectIds.forEach { id ->
                    add(CompletionCatalogEntry("@+id/$id", "@+id/$id", "Existing view ID", SuggestionKind.XML_VALUE))
                }
            }
            attr == "android:text" || attr == "android:label" || attr == "android:hint" || attr == "android:contentdescription" -> buildList {
                projectStrings.forEach { name ->
                    add(CompletionCatalogEntry("@string/$name", "@string/$name", "String resource", SuggestionKind.XML_VALUE))
                }
                if (projectStrings.isEmpty()) {
                    add(CompletionCatalogEntry("@string/app_name", "@string/app_name", "App name string", SuggestionKind.XML_VALUE))
                }
            }
            attr == "android:textcolor" || attr == "android:background" || attr == "android:tint" || attr == "android:fillcolor" -> buildList {
                projectColors.forEach { name ->
                    add(CompletionCatalogEntry("@color/$name", "@color/$name", "Color resource", SuggestionKind.XML_VALUE))
                }
                add(CompletionCatalogEntry("@android:color/transparent", "@android:color/transparent", "Transparent fill", SuggestionKind.XML_VALUE))
                add(CompletionCatalogEntry("#FFFFFF", "#FFFFFF", "White hex color", SuggestionKind.XML_VALUE))
            }
            else -> emptyList()
        }
    }
}
