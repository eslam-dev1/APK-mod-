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
}
