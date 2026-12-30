package com.example.apkgod.data

/**
 * Test-only fixture projects for verifying build readiness, diagnostics, archive packaging,
 * and native preview parsing without bundling demo templates in the production APK.
 */
object SampleProjects {

    fun buildNotepadWebProject(): Map<String, String> = linkedMapOf(
        "index.html" to """
            <!DOCTYPE html>
            <html lang="en">
            <head>
              <meta charset="UTF-8" />
              <meta name="viewport" content="width=device-width, initial-scale=1.0" />
              <title>Simple Notepad</title>
              <link rel="stylesheet" href="style.css" />
            </head>
            <body>
              <main id="notes-list"></main>
              <button id="new-note-btn" type="button">New Note</button>
              <script src="script.js"></script>
            </body>
            </html>
        """.trimIndent(),
        "style.css" to """
            :root { --bg: #0e1013; --card: #16191f; --accent: #0ea5e9; }
            body { margin: 0; background: var(--bg); color: #f1f5f9; font-family: sans-serif; }
        """.trimIndent(),
        "script.js" to """
            const btn = document.getElementById('new-note-btn');
            if (btn) {
              btn.addEventListener('click', () => {
                const list = document.getElementById('notes-list');
                if (list) list.textContent = 'Note added';
              });
            }
        """.trimIndent()
    )

    fun buildNotepadNativeAndroidProject(): Map<String, String> = linkedMapOf(
        "app/src/main/java/com/apkgod/notepad/MainActivity.kt" to """
            package com.apkgod.notepad

            import android.os.Bundle
            import androidx.activity.ComponentActivity
            import androidx.activity.compose.setContent
            import androidx.compose.foundation.layout.Column
            import androidx.compose.material3.Button
            import androidx.compose.material3.ExperimentalMaterial3Api
            import androidx.compose.material3.FilterChip
            import androidx.compose.material3.FloatingActionButton
            import androidx.compose.material3.MaterialTheme
            import androidx.compose.material3.OutlinedTextField
            import androidx.compose.material3.Scaffold
            import androidx.compose.material3.Switch
            import androidx.compose.material3.Text
            import androidx.compose.material3.TopAppBar
            import androidx.compose.runtime.Composable
            import androidx.compose.runtime.getValue
            import androidx.compose.runtime.mutableStateOf
            import androidx.compose.runtime.remember
            import androidx.compose.runtime.setValue
            import androidx.compose.ui.graphics.Color

            private val NoteAccent = Color(0xFFF59E0B)

            class MainActivity : ComponentActivity() {
                override fun onCreate(savedInstanceState: Bundle?) {
                    super.onCreate(savedInstanceState)
                    setContent {
                        MaterialTheme {
                            NotepadScreen()
                        }
                    }
                }
            }

            @OptIn(ExperimentalMaterial3Api::class)
            @Composable
            fun NotepadScreen() {
                var query by remember { mutableStateOf("") }
                var pinnedOnly by remember { mutableStateOf(false) }
                Scaffold(
                    topBar = { TopAppBar(title = { Text("Simple Notepad") }) },
                    floatingActionButton = { FloatingActionButton(onClick = {}) { Text("+") } }
                ) {
                    Column {
                        OutlinedTextField(
                            value = query,
                            onValueChange = { query = it },
                            placeholder = { Text("Search notes...") }
                        )
                        FilterChip(selected = !pinnedOnly, onClick = { pinnedOnly = false }, label = { Text("All") })
                        FilterChip(selected = pinnedOnly, onClick = { pinnedOnly = true }, label = { Text("Pinned") })
                    }
                }
            }

            @Composable
            fun NoteEditorDialog() {
                var title by remember { mutableStateOf("") }
                var pinned by remember { mutableStateOf(false) }
                Column {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") })
                    Switch(checked = pinned, onCheckedChange = { pinned = it })
                    Button(onClick = {}) { Text("Save") }
                }
            }
        """.trimIndent(),
        "app/src/main/res/values/strings.xml" to """
            <resources>
                <string name="app_name">Simple Notepad</string>
            </resources>
        """.trimIndent()
    )
}
