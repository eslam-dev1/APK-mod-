package com.example

import com.example.apkgod.data.NativeAndroidPreviewParser
import com.example.apkgod.data.NativeButtonStyle
import com.example.apkgod.data.NativeUiNode
import com.example.apkgod.data.SampleProjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeAndroidPreviewEngineTest {

    @Test
    fun `parses sample native android notepad project into interactive screens`() {
        val project = SampleProjects.buildNotepadNativeAndroidProject()
        val doc = NativeAndroidPreviewParser.parse(project)

        assertEquals("Simple Notepad", doc.appName)
        assertEquals("com.apkgod.notepad", doc.packageName)
        assertTrue(doc.isComposeProject)
        assertEquals(0xFFF59E0BL, doc.accentColorArgb)
        assertTrue("Expected at least 2 screens (Notepad & Note Editor)", doc.screens.size >= 2)

        val mainScreen = doc.screens.first()
        assertTrue(mainScreen.nodes.any { it is NativeUiNode.TopBar && it.title == "Simple Notepad" })
        assertTrue(mainScreen.nodes.any { it is NativeUiNode.SearchField })
        assertTrue(mainScreen.nodes.any { it is NativeUiNode.ChipRow })
        assertTrue(mainScreen.nodes.any { it is NativeUiNode.Fab })

        val editorScreen = doc.screens[1]
        assertTrue(editorScreen.nodes.any { it is NativeUiNode.TextInput })
        assertTrue(editorScreen.nodes.any { it is NativeUiNode.SwitchNode })
        assertTrue(editorScreen.nodes.any { it is NativeUiNode.ButtonNode && it.style == NativeButtonStyle.FILLED })
    }

    @Test
    fun `parses android xml layout files when compose blocks are absent`() {
        val xmlProject = mapOf(
            "app/src/main/java/com/demo/MainActivity.kt" to """
                package com.demo.tracker
                class MainActivity
            """.trimIndent(),
            "app/src/main/res/values/strings.xml" to """
                <resources><string name="app_name">Habit Pulse</string></resources>
            """.trimIndent(),
            "app/src/main/res/values/colors.xml" to """
                <resources><color name="colorPrimary">#10B981</color></resources>
            """.trimIndent(),
            "app/src/main/res/layout/activity_main.xml" to """
                <LinearLayout xmlns:android="http://schemas.android.com/apk/res/android">
                    <androidx.appcompat.widget.Toolbar android:title="Daily Habits" />
                    <EditText android:id="@+id/habit_input" android:hint="New habit" />
                    <Switch android:id="@+id/reminder_switch" android:text="Daily reminder" />
                    <Button android:id="@+id/add_btn" android:text="Add Habit" />
                    <androidx.recyclerview.widget.RecyclerView android:id="@+id/habits_list" />
                </LinearLayout>
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(xmlProject)

        assertEquals("Habit Pulse", doc.appName)
        assertEquals("com.demo.tracker", doc.packageName)
        assertFalse(doc.isComposeProject)
        assertEquals(0xFF10B981L, doc.accentColorArgb)
        assertEquals(1, doc.screens.size)

        val screen = doc.screens.first()
        assertTrue(screen.isXmlLayout)
        assertTrue(screen.nodes.any { it is NativeUiNode.TopBar && it.title == "Daily Habits" })
        assertTrue(screen.nodes.any { it is NativeUiNode.TextInput && it.placeholder == "New habit" })
        assertTrue(screen.nodes.any { it is NativeUiNode.SwitchNode && it.label == "Daily reminder" })
        assertTrue(screen.nodes.any { it is NativeUiNode.ButtonNode && it.label == "Add Habit" })
        assertTrue(screen.nodes.any { it is NativeUiNode.ListSection })
    }

    @Test
    fun `parses bottom navigation bar and slider controls from compose screen`() {
        val composeProject = mapOf(
            "app/src/main/java/com/fit/FitnessScreen.kt" to """
                package com.fit.app

                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                fun WorkoutScreen() {
                    Scaffold(
                        topBar = { TopAppBar(title = { Text("Workout Tracker") }) },
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(label = { Text("Today") })
                                NavigationBarItem(label = { Text("History") })
                                NavigationBarItem(label = { Text("Stats") })
                            }
                        }
                    ) {
                        Text("Intensity")
                        Slider(value = 0.7f, onValueChange = {})
                        OutlinedButton(onClick = {}) { Text("Reset") }
                    }
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(composeProject)
        assertEquals(1, doc.screens.size)
        val screen = doc.screens.first()
        assertTrue(screen.nodes.any { it is NativeUiNode.TopBar && it.title == "Workout Tracker" })
        assertTrue(screen.nodes.any { it is NativeUiNode.SliderNode })
        assertTrue(screen.nodes.any { it is NativeUiNode.ButtonNode && it.style == NativeButtonStyle.OUTLINED && it.label == "Reset" })
        val nav = screen.nodes.filterIsInstance<NativeUiNode.BottomNavBar>().firstOrNull()
        assertTrue(nav != null && nav.tabs == listOf("Today", "History", "Stats"))
    }

    @Test
    fun `handles empty and malformed kotlin and xml inputs safely without throwing`() {
        val doc = NativeAndroidPreviewParser.parse(
            mapOf(
                "MainActivity.kt" to "@Composable fun Broken( { { Color(0xGGGGGGGG) Slider(value = NaN",
                "res/layout/activity_broken.xml" to "<BrokenLayout><TextView android:text=\"Hi\"",
                "res/values/strings.xml" to "<resources></resources>"
            )
        )
        assertTrue(doc.screens.isNotEmpty())
        assertTrue(doc.screens.first().nodes.isNotEmpty())
    }

    @Test
    fun `parses compose screens with trailing comments optIn annotations and parenthesized text`() {
        val project = mapOf(
            "app/src/main/java/com/shop/CartScreen.kt" to """
                package com.shop.app

                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                @OptIn(ExperimentalMaterial3Api::class)
                public fun CartScreen(label: String = "Cart (2)") {
                    // Comment with stray { brace
                    Scaffold(
                        topBar = { TopAppBar(title = { Text("My Cart") }) }, // end topbar
                        floatingActionButton = { FloatingActionButton(onClick = {}) { Text("+") } } // end fab
                    ) { padding ->
                        Text("Total (USD): $19.99")
                        val note = "Keep } brace safe"
                        content = { Button(onClick = {}) { Text("Checkout (Now)") } }
                    }
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        assertEquals(1, doc.screens.size)
        val screen = doc.screens.first()
        assertTrue("Expected TopBar", screen.nodes.any { it is NativeUiNode.TopBar && it.title == "My Cart" })
        assertTrue("Expected FAB", screen.nodes.any { it is NativeUiNode.Fab })
        assertTrue("Expected Total text after commented TopAppBar", screen.nodes.any {
            it is NativeUiNode.BodyText && it.text.contains("Total (USD)")
        })
        assertTrue("Expected Checkout button", screen.nodes.any {
            it is NativeUiNode.ButtonNode && it.label == "Checkout (Now)"
        })
    }

    @Test
    fun `extracts real labels and values while ignoring metadata strings and helper composables`() {
        val project = mapOf(
            "app/src/main/java/com/demo/Theme.kt" to """
                package com.demo.app
                @Composable
                fun DemoTheme(content: @Composable () -> Unit) {
                    Text("Ignored theme text")
                    content()
                }
            """.trimIndent(),
            "app/src/main/java/com/demo/SettingsScreen.kt" to """
                package com.demo.app
                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                fun SettingsScreen() {
                    Scaffold(
                        topBar = {
                            TopAppBar(
                                navigationIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") },
                                title = { Text("App Settings") }
                            )
                        },
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(
                                    selected = true,
                                    icon = { Icon(Icons.Default.Home, contentDescription = "Home Icon") },
                                    label = { Text("Home") },
                                    modifier = Modifier.testTag("nav_home_tag")
                                )
                                NavigationBarItem(
                                    selected = false,
                                    icon = { Icon(Icons.Default.Settings, contentDescription = "Settings Icon") },
                                    label = { Text("Prefs") },
                                    modifier = Modifier.testTag("nav_prefs_tag")
                                )
                            }
                        }
                    ) {
                        Row {
                            Text("Dark Mode")
                            Switch(checked = true, onCheckedChange = {})
                        }
                        Row {
                            Text("Enable Alerts")
                            Checkbox(checked = true, onCheckedChange = {})
                        }
                        Text("Volume")
                        Slider(value = 75f, valueRange = 0f..100f, onValueChange = {})
                        LinearProgressIndicator(progress = { 0.4f })
                        Button(onClick = {}, modifier = Modifier.testTag("apply_settings_btn")) {
                            Text("Apply")
                        }
                        Text("Items: ${'$'}{items.size} (${'$'}status)")
                        LazyColumn {
                            items(items) { item ->
                                Text(item.title)
                            }
                        }
                    }
                }

                @Composable
                fun SettingsScreenPreview() {
                    Text("Preview wrapper")
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        assertEquals(1, doc.screens.size)
        val screen = doc.screens.first()
        assertEquals("Settings", screen.name)
        assertTrue(screen.nodes.any { it is NativeUiNode.TopBar && it.title == "App Settings" && it.hasBack })
        assertTrue(screen.nodes.any { it is NativeUiNode.BottomNavBar && it.tabs == listOf("Home", "Prefs") })
        assertTrue(screen.nodes.any { it is NativeUiNode.SwitchNode && it.label == "Dark Mode" && it.initialChecked })
        assertTrue(screen.nodes.any { it is NativeUiNode.CheckboxNode && it.label == "Enable Alerts" && it.initialChecked })
        val slider = screen.nodes.filterIsInstance<NativeUiNode.SliderNode>().firstOrNull()
        assertTrue(slider != null && slider.label == "Volume" && kotlin.math.abs(slider.initialValue - 0.75f) < 0.01f)
        val progress = screen.nodes.filterIsInstance<NativeUiNode.ProgressNode>().firstOrNull()
        assertTrue(progress != null && progress.label == "Progress (40%)" && kotlin.math.abs(progress.progress - 0.4f) < 0.01f)
        assertTrue(screen.nodes.any { it is NativeUiNode.ButtonNode && it.label == "Apply" })
        assertTrue(screen.nodes.any { it is NativeUiNode.BodyText && it.text == "Items: {items.size} ({status})" })
        val list = screen.nodes.filterIsInstance<NativeUiNode.ListSection>().firstOrNull()
        assertTrue(list != null && list.sampleItems.size == 1 && list.sampleItems.first().first == "Dynamic LazyColumn")
    }

    @Test
    fun `resolves real navHost routes and screen targets for buttons fab and bottom nav`() {
        val project = mapOf(
            "app/src/main/java/com/nav/AppNav.kt" to """
                package com.nav.app
                @Composable
                fun AppNav() {
                    NavHost(startDestination = "home") {
                        composable("home") { HomeScreen() }
                        composable("settings") { SettingsScreen() }
                        composable("editor") { NoteEditorScreen() }
                    }
                }
            """.trimIndent(),
            "app/src/main/java/com/nav/Screens.kt" to """
                package com.nav.app
                @Composable
                fun HomeScreen() {
                    Scaffold(
                        floatingActionButton = {
                            FloatingActionButton(onClick = { navController.navigate("editor") }) {
                                Text("Add Note")
                            }
                        },
                        bottomBar = {
                            NavigationBar {
                                NavigationBarItem(label = { Text("Home") })
                                NavigationBarItem(label = { Text("Settings") })
                            }
                        }
                    ) {
                        Button(onClick = { navController.navigate("settings") }) {
                            Text("Open Prefs")
                        }
                    }
                }

                @Composable
                fun SettingsScreen() {
                    TopAppBar(title = { Text("Settings") })
                    Text("Preferences")
                }

                @Composable
                fun NoteEditorScreen() {
                    TopAppBar(title = { Text("Edit Note") })
                    Text("Body")
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        val home = doc.screens.firstOrNull { it.name == "Home" }
        val settings = doc.screens.firstOrNull { it.name == "Settings" }
        val editor = doc.screens.firstOrNull { it.name == "Note Editor" }
        assertTrue(home != null && settings != null && editor != null)

        val button = home!!.nodes.filterIsInstance<NativeUiNode.ButtonNode>().firstOrNull()
        assertEquals(settings!!.id, button?.navTargetScreenId)

        val fab = home.nodes.filterIsInstance<NativeUiNode.Fab>().firstOrNull()
        assertEquals(editor!!.id, fab?.navTargetScreenId)

        val bottomNav = home.nodes.filterIsInstance<NativeUiNode.BottomNavBar>().firstOrNull()
        assertEquals(settings.id, bottomNav?.tabTargets?.get(1))
    }

    @Test
    fun `parses dialogs bottom sheets grids and image placeholders from compose source`() {
        val project = mapOf(
            "app/src/main/java/com/rich/GalleryScreen.kt" to """
                package com.rich.app
                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                fun GalleryScreen() {
                    TopAppBar(title = { Text("Gallery") })
                    Image(
                        painter = painterResource(R.drawable.avatar),
                        contentDescription = "User avatar",
                        modifier = Modifier.clip(CircleShape)
                    )
                    LazyVerticalGrid(columns = GridCells.Fixed(3)) {
                        items(listOf("Photos", "Videos", "Docs")) { label ->
                            Text(label)
                        }
                    }
                    AlertDialog(
                        onDismissRequest = {},
                        title = { Text("Delete item?") },
                        text = { Text("This action cannot be undone.") },
                        confirmButton = { TextButton(onClick = {}) { Text("Delete") } },
                        dismissButton = { TextButton(onClick = {}) { Text("Cancel") } }
                    )
                    ModalBottomSheet(onDismissRequest = {}) {
                        Text("Filter Options")
                        Text("Sort by date or size")
                        Button(onClick = {}) { Text("Apply Filters") }
                    }
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        val screen = doc.screens.first()

        val image = screen.nodes.filterIsInstance<NativeUiNode.ImagePlaceholder>().firstOrNull()
        assertTrue(image != null && image.description == "User avatar" && image.isCircular)

        val grid = screen.nodes.filterIsInstance<NativeUiNode.GridSection>().firstOrNull()
        assertTrue(grid != null && grid.columns == 3 && grid.items == listOf("Photos", "Videos", "Docs"))

        val dialog = screen.nodes.filterIsInstance<NativeUiNode.DialogNode>().firstOrNull()
        assertTrue(dialog != null && dialog.title == "Delete item?" && dialog.confirmLabel == "Delete" && dialog.dismissLabel == "Cancel")

        val sheet = screen.nodes.filterIsInstance<NativeUiNode.BottomSheetNode>().firstOrNull()
        assertTrue(sheet != null && sheet.title == "Filter Options" && sheet.actionLabel == "Apply Filters")
    }

    @Test
    fun `parses scientific calculator compose file with template expressions without falling back`() {
        val project = mapOf(
            "app/src/main/res/values/strings.xml" to """
                <resources><string name="app_name">SciCalc</string></resources>
            """.trimIndent(),
            "app/src/main/java/com/example/scicalc/MainActivity.kt" to """
                package com.example.scicalc
                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                fun CalculatorScreen() {
                    val mode = "DEG"
                    val result = "0"
                    TopAppBar(title = { Text("SciCalc Pro") })
                    Text("Mode: ${'$'}{mode} • Result: ${'$'}result")
                    Button(onClick = {}) { Text("Calculate") }
                    TextButton(onClick = {}) { Text("Clear") }
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        assertEquals("SciCalc", doc.appName)
        assertEquals("com.example.scicalc", doc.packageName)
        val screen = doc.screens.first()
        assertTrue(
            "Should not fall back to parser error card, got: ${screen.nodes}",
            screen.nodes.none { it is NativeUiNode.CardNode && (it.title == "Preview Parser Error" || it.title == "Native Preview Ready") }
        )
        assertTrue(screen.nodes.any { it is NativeUiNode.BodyText && it.text.contains("{mode}") && it.text.contains("{result}") })
        assertTrue(screen.nodes.any { it is NativeUiNode.ButtonNode && it.label == "Calculate" })
    }

    @Test
    fun `inlines card and bottom sheet helper composables into single main screen without splitting into tabs`() {
        val project = mapOf(
            "app/src/main/res/values/strings.xml" to """
                <resources><string name="app_name">HabitPulse</string></resources>
            """.trimIndent(),
            "app/src/main/java/com/example/habitpulse/HabitModels.kt" to """
                package com.example.habitpulse
                data class Habit(val id: Int, val title: String, val schedule: String)
                val initialHabits = listOf(
                    Habit(1, "Morning Run", "20 min cardio • 7d streak"),
                    Habit(2, "Drink Water", "2L daily hydration"),
                    Habit(3, "Read 20 Mins", "Evening wind-down")
                )
            """.trimIndent(),
            "app/src/main/java/com/example/habitpulse/MainActivity.kt" to """
                package com.example.habitpulse
                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                fun HabitTrackerApp() {
                    Scaffold(
                        topBar = { TopAppBar(title = { Text("HabitPulse") }) },
                        floatingActionButton = {
                            FloatingActionButton(onClick = {}) { Text("+") }
                        }
                    ) {
                        LazyColumn {
                            item {
                                OverviewCard(completedTodayCount = 2, totalHabitsCount = 3)
                            }
                            item {
                                Text("Today's Habits")
                            }
                            items(initialHabits) { habit ->
                                HabitCard(habit = habit)
                            }
                        }
                        if (true) {
                            AddHabitBottomSheet(onDismiss = {})
                        }
                    }
                }

                @Composable
                fun OverviewCard(completedTodayCount: Int, totalHabitsCount: Int) {
                    Card {
                        Text("Daily Overview")
                        Text("${'$'}{completedTodayCount}/${'$'}{totalHabitsCount} Done")
                        LinearProgressIndicator(progress = { 0.67f })
                    }
                }

                @Composable
                fun HabitCard(habit: Habit) {
                    Card {
                        Text(habit.title)
                        Text(habit.schedule)
                    }
                }

                @Composable
                fun AddHabitBottomSheet(onDismiss: () -> Unit) {
                    ModalBottomSheet(onDismissRequest = onDismiss) {
                        Text("New Habit")
                        OutlinedTextField(value = "", onValueChange = {}, label = { Text("Habit Title") })
                        Button(onClick = {}) { Text("Create Habit") }
                    }
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        assertEquals("Helper cards and sheets should compose into 1 unified app screen", 1, doc.screens.size)

        val screen = doc.screens.first()
        assertTrue(screen.nodes.any { it is NativeUiNode.TopBar && it.title == "HabitPulse" })
        assertTrue("OverviewCard should be inlined", screen.nodes.any { it is NativeUiNode.ProgressNode })
        assertTrue("Today's Habits heading should be present", screen.nodes.any {
            (it is NativeUiNode.BodyText && it.text.contains("Today's Habits")) ||
                (it is NativeUiNode.Heading && it.text.contains("Today's Habits"))
        })

        val listSection = screen.nodes.filterIsInstance<NativeUiNode.ListSection>().firstOrNull()
        assertTrue("Expected populated seed items in LazyColumn", listSection != null && listSection.sampleItems.size == 3)
        assertEquals("Morning Run", listSection!!.sampleItems[0].first)
        assertEquals("Drink Water", listSection.sampleItems[1].first)

        val sheet = screen.nodes.filterIsInstance<NativeUiNode.BottomSheetNode>().firstOrNull()
        assertTrue("AddHabitBottomSheet should be attached to main screen", sheet != null && sheet.title == "New Habit")
        assertTrue("Expected bottom sheet input label", sheet!!.inputLabels.contains("Habit Title"))
        assertEquals("3/5 Done", com.example.apkgod.ui.formatPreviewDisplayText("{completedTodayCount}/{totalHabitsCount} Done"))
    }

    @Test
    fun `parses scientific calculator keypad display panel and tall modal bottom sheet cleanly`() {
        val project = mapOf(
            "app/src/main/res/values/strings.xml" to """
                <resources><string name="app_name">SciCalculator Pro</string></resources>
            """.trimIndent(),
            "app/src/main/java/com/example/scicalcpro/MainActivity.kt" to """
                package com.example.scicalcpro
                import androidx.compose.foundation.layout.*
                import androidx.compose.foundation.lazy.LazyColumn
                import androidx.compose.foundation.lazy.items
                import androidx.compose.material3.*
                import androidx.compose.runtime.*
                import androidx.compose.ui.Modifier
                import androidx.compose.ui.text.style.TextAlign

                @Composable
                fun CalculatorApp() {
                    var expression by remember { mutableStateOf("") }
                    var result by remember { mutableStateOf("0") }
                    var isDegrees by remember { mutableStateOf(true) }
                    var showHistory by remember { mutableStateOf(false) }
                    val history = remember { mutableStateListOf<String>() }

                    val memoryButtons = listOf("MC", "MR", "M+", "M-")
                    val scientificButtons = listOf(
                        listOf("sin", "cos", "tan", "log", "ln"),
                        listOf("(", ")", "√", "^", "!"),
                        listOf("π", "e", "%", "÷")
                    )
                    val standardRows = listOf(
                        listOf("C", "⌫", "(", "÷"),
                        listOf("7", "8", "9", "×"),
                        listOf("4", "5", "6", "-"),
                        listOf("1", "2", "3", "+"),
                        listOf("0", ".", "=")
                    )

                    Scaffold(
                        topBar = { TopAppBar(title = { Text("SciCalculator Pro") }) }
                    ) { padding ->
                        Column(modifier = Modifier.padding(padding)) {
                            Surface {
                                Column {
                                    Text(
                                        text = expression,
                                        textAlign = TextAlign.End
                                    )
                                    Text(
                                        text = result,
                                        style = MaterialTheme.typography.displaySmall,
                                        textAlign = TextAlign.End
                                    )
                                }
                            }
                            Row {
                                memoryButtons.forEach { label ->
                                    CalcKeyButton(label = label, onClick = {})
                                }
                            }
                            scientificButtons.forEach { row ->
                                Row {
                                    row.forEach { label ->
                                        CalcKeyButton(label = label, onClick = {})
                                    }
                                }
                            }
                            standardRows.forEach { row ->
                                Row {
                                    row.forEach { label ->
                                        CalcKeyButton(label = label, onClick = {})
                                    }
                                }
                            }
                        }

                        if (showHistory) {
                            ModalBottomSheet(onDismissRequest = { showHistory = false }) {
                                Column {
                                    Row {
                                        Text("Calculation History")
                                        TextButton(onClick = { history.clear() }) {
                                            Text("Clear")
                                        }
                                    }
                                    HorizontalDivider()
                                    if (history.isEmpty()) {
                                        Box {
                                            Text("No history yet")
                                        }
                                    } else {
                                        LazyColumn {
                                            items(history) { item ->
                                                Card {
                                                    Column {
                                                        Text(item)
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Result")
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Tap to reuse")
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Copy")
                                                        Spacer(modifier = Modifier.height(4.dp))
                                                        Text("Delete")
                                                        Spacer(modifier = Modifier.height(4.dp))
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

                @Composable
                fun CalcKeyButton(label: String, onClick: () -> Unit) {
                    Button(onClick = onClick) {
                        Text(label)
                    }
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        assertEquals(1, doc.screens.size)
        val screen = doc.screens.first()

        val display = screen.nodes.filterIsInstance<NativeUiNode.DisplayPanel>().firstOrNull()
        assertTrue("Expected DisplayPanel node, got: ${screen.nodes}", display != null && display.result == "0")

        val buttonLabels = screen.nodes
            .filterIsInstance<NativeUiNode.ButtonRow>()
            .flatMap { row -> row.buttons.map { it.label } }
        assertTrue("Expected memory keys in ButtonRow: $buttonLabels", buttonLabels.containsAll(listOf("MC", "MR", "M+", "M-")))
        assertTrue("Expected trig keys in ButtonRow: $buttonLabels", buttonLabels.containsAll(listOf("sin", "cos", "tan")))
        assertTrue("Expected digit/operator keys in ButtonRow: $buttonLabels", buttonLabels.containsAll(listOf("7", "8", "9", "÷", "=")))

        val sheet = screen.nodes.filterIsInstance<NativeUiNode.BottomSheetNode>().firstOrNull()
        assertTrue("Expected Calculation History BottomSheetNode", sheet != null && sheet.title == "Calculation History")
        assertFalse(
            "ModalBottomSheet inner text must not leak onto main screen",
            screen.nodes.any { it is NativeUiNode.BodyText && it.text.contains("No history yet") }
        )
        assertFalse(
            "Calculator keypad labels must not populate ListSection",
            screen.nodes.filterIsInstance<NativeUiNode.ListSection>().any { list ->
                list.sampleItems.any { it.first == "MC" || it.first == "sin" }
            }
        )
    }

    @Test
    fun `preview calculator evaluator handles arithmetic trig factorial and memory`() {
        val afterTwo = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress("", "0", "2", true, 0.0)
        val afterPlus = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress(afterTwo.expression, afterTwo.result, "+", true, 0.0)
        val afterThree = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress(afterPlus.expression, afterPlus.result, "3", true, 0.0)
        val afterMul = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress(afterThree.expression, afterThree.result, "×", true, 0.0)
        val afterFour = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress(afterMul.expression, afterMul.result, "4", true, 0.0)
        val equalsUpdate = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress(afterFour.expression, afterFour.result, "=", true, 0.0)
        assertEquals("2+3×4", equalsUpdate.expression)
        assertEquals("14", equalsUpdate.result)
        assertEquals("2+3×4" to "14", equalsUpdate.historyEntry)

        assertEquals("0.5", com.example.apkgod.ui.PreviewCalculatorEvaluator.tryLiveEvaluate("sin(30)", isDegrees = true))
        assertEquals("4", com.example.apkgod.ui.PreviewCalculatorEvaluator.tryLiveEvaluate("√(16)", isDegrees = true))
        assertEquals("120", com.example.apkgod.ui.PreviewCalculatorEvaluator.tryLiveEvaluate("5!", isDegrees = true))

        val sinKey = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress("", "0", "sin", true, 0.0)
        assertEquals("sin(", sinKey.expression)
        val backspace = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress(sinKey.expression, sinKey.result, "⌫", true, 0.0)
        assertEquals("", backspace.expression)
        assertEquals("0", backspace.result)

        val memAdd = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress("14", "14", "M+", true, 0.0)
        assertEquals(14.0, memAdd.memory, 0.001)
        val cleared = com.example.apkgod.ui.PreviewCalculatorEvaluator.handleKeyPress("14", "14", "C", true, memAdd.memory)
        assertEquals("", cleared.expression)
        assertEquals("0", cleared.result)
    }

    @Test
    fun `parses expression body composables single line wrappers deep helpers and typed nav routes`() {
        val project = mapOf(
            "app/src/main/java/com/example/wrapped/MainActivity.kt" to """
                package com.example.wrapped
                import androidx.compose.material3.*
                import androidx.compose.runtime.Composable

                @Composable
                fun WrappedApp() = Surface {
                    Scaffold(
                        topBar = { TopAppBar(title = { Text("Wrapped App") }) }
                    ) {
                        NavHost {
                            composable<DetailsRoute> { DetailsScreen() }
                        }
                        LazyColumn {
                            item { LevelOneSection() }
                        }
                        if (true) { Button(onClick = { navController.navigate("DetailsRoute") }) { Text("Inspect") } }
                    }
                }

                @Composable
                fun LevelOneSection() {
                    Box(modifier = Modifier) { LevelTwoCard() }
                }

                @Composable
                fun LevelTwoCard() {
                    LevelThreeInner()
                }

                @Composable
                fun LevelThreeInner() {
                    LevelFourLeaf()
                }

                @Composable
                fun LevelFourLeaf() {
                    Text("Deep Leaf Ready")
                }

                @Composable
                fun DetailsScreen() = Column {
                    TopAppBar(title = { Text("Details") })
                    Text("Detail Body")
                }
            """.trimIndent()
        )

        val doc = NativeAndroidPreviewParser.parse(project)
        val mainScreen = doc.screens.firstOrNull { it.name == "Wrapped App" }
        val detailsScreen = doc.screens.firstOrNull { it.name == "Details" }
        assertTrue(mainScreen != null && detailsScreen != null)
        assertTrue(
            "Expected deeply nested expression-body helper text, got: ${mainScreen!!.nodes}",
            mainScreen.nodes.any { it is NativeUiNode.BodyText && it.text.contains("Deep Leaf Ready") }
        )
        val btn = mainScreen.nodes.filterIsInstance<NativeUiNode.ButtonNode>().firstOrNull { it.label == "Inspect" }
        assertEquals(detailsScreen!!.id, btn?.navTargetScreenId)
    }
}
