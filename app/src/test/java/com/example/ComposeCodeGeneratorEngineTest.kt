package com.example

import com.example.apkgod.data.ComposeArchitectureStyle
import com.example.apkgod.data.ComposeCodeGeneratorEngine
import com.example.apkgod.data.ComposeFeatureModule
import com.example.apkgod.data.GeneratedComposeFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposeCodeGeneratorEngineTest {

    @Test
    fun parseResponseHandlesStrictJsonStructure() {
        val raw = """
            ```json
            {
              "appName": "Streakly",
              "packageName": "com.example.streakly",
              "summary": "A clean daily habit tracker built with Material 3.",
              "architectureNotes": "MVVM with StateFlow and modular screens.",
              "dependencies": ["androidx.compose.material3:material3"],
              "suggestions": ["Add streak reminders"],
              "files": [
                {
                  "path": "app/src/main/java/com/example/streakly/MainActivity.kt",
                  "role": "Entry Point",
                  "content": "package com.example.streakly\nclass MainActivity"
                },
                {
                  "path": "app/src/main/java/com/example/streakly/viewmodel/HabitViewModel.kt",
                  "role": "ViewModel",
                  "content": "package com.example.streakly.viewmodel\nclass HabitViewModel"
                }
              ]
            }
            ```
        """.trimIndent()

        val result = ComposeCodeGeneratorEngine.parseResponse(
            rawResponse = raw,
            fallbackAppName = "Fallback",
            fallbackPackageName = "com.example.fallback"
        )

        assertNotNull(result)
        val structure = result!!
        assertEquals("Streakly", structure.appName)
        assertEquals("com.example.streakly", structure.packageName)
        assertEquals(2, structure.kotlinFileCount)
        assertTrue(structure.files.any { it.path.endsWith("AndroidManifest.xml") })
        assertTrue(structure.files.any { it.path.endsWith("strings.xml") })
        assertTrue(structure.files.any { it.path.endsWith("app/build.gradle.kts") })
        assertEquals("Entry Point", structure.files.first().role)
    }

    @Test
    fun parseResponseFallsBackToMarkdownFencedKotlinBlocks() {
        val raw = """
            Here is your starter project:

            app/src/main/java/com/example/demo/MainActivity.kt
            ```kotlin
            package com.example.demo
            import androidx.activity.ComponentActivity
            class MainActivity : ComponentActivity()
            ```
        """.trimIndent()

        val result = ComposeCodeGeneratorEngine.parseResponse(
            rawResponse = raw,
            fallbackAppName = "Demo App",
            fallbackPackageName = "com.example.demo"
        )

        assertNotNull(result)
        assertTrue(result!!.files.any { it.fileName == "MainActivity.kt" })
        assertEquals("Entry Point", result.files.first { it.fileName == "MainActivity.kt" }.role)
    }

    @Test
    fun sanitizePackageNameNormalizesInvalidCharacters() {
        assertEquals("com.example.myapp", ComposeCodeGeneratorEngine.sanitizePackageName("My App!"))
        assertEquals("com.example.app123", ComposeCodeGeneratorEngine.sanitizePackageName("123"))
        assertEquals("org.studio.tracker", ComposeCodeGeneratorEngine.sanitizePackageName("Org.Studio.Tracker"))
    }

    @Test
    fun buildUserPromptIncludesArchitectureFeaturesAndRefinement() {
        val prompt = ComposeCodeGeneratorEngine.buildUserPrompt(
            idea = "Build a recipe organizer",
            appName = "PantryNote",
            packageName = "com.example.pantrynote",
            architecture = ComposeArchitectureStyle.MVVM,
            features = setOf(ComposeFeatureModule.DARK_MODE, ComposeFeatureModule.SEARCH_FILTER),
            refinementInstruction = "Add favorites tab",
            existingFiles = listOf(
                GeneratedComposeFile("app/src/main/java/com/example/pantrynote/MainActivity.kt", "Entry Point", "class MainActivity")
            )
        )

        assertTrue(prompt.contains("PantryNote"))
        assertTrue(prompt.contains("MVVM"))
        assertTrue(prompt.contains("Dark Mode"))
        assertTrue(prompt.contains("Search & Filter"))
        assertTrue(prompt.contains("Refinement request: Add favorites tab"))
        assertTrue(prompt.contains("MainActivity.kt"))
    }

    @Test
    fun inferFileRoleDetectsCommonAndroidRoles() {
        assertEquals("Entry Point", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/MainActivity.kt"))
        assertEquals("ViewModel", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/HomeViewModel.kt"))
        assertEquals("Theme", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/ui/theme/Color.kt"))
        assertEquals("Screen UI", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/ui/screens/HomeScreen.kt"))
        assertEquals("Manifest", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/AndroidManifest.xml"))
        assertEquals("Gradle", ComposeCodeGeneratorEngine.inferFileRole("app/build.gradle.kts"))
        assertEquals("Room Entity", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/data/local/entity/TaskEntity.kt", "@Entity data class TaskEntity"))
        assertEquals("Room DAO", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/data/local/dao/TaskDao.kt", "@Dao interface TaskDao"))
        assertEquals("Room Database", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/data/local/TaskDatabase.kt", "@Database abstract class TaskDatabase"))
        assertEquals("Repository", ComposeCodeGeneratorEngine.inferFileRole("app/src/main/java/com/x/data/local/repository/TaskRepository.kt"))
        assertEquals("Room Schema", ComposeCodeGeneratorEngine.inferFileRole("app/schemas/com.x.TaskDatabase/1.json"))
    }

    @Test
    fun buildUserPromptAndParseResponseWireRoomDatabaseWithKsp() {
        val prompt = ComposeCodeGeneratorEngine.buildUserPrompt(
            idea = "Build an offline habit tracker",
            appName = "Streakly",
            packageName = "com.example.streakly",
            architecture = ComposeArchitectureStyle.MVVM,
            features = setOf(ComposeFeatureModule.ROOM_DATABASE)
        )
        assertTrue(prompt.contains("Room Database + KSP"))
        assertTrue(prompt.contains("HabitEntity"))
        assertTrue(prompt.contains("NEVER KAPT"))

        val aiJsonWithoutRoom = """
            {
              "appName": "Streakly",
              "packageName": "com.example.streakly",
              "summary": "Offline habit tracker.",
              "files": [
                {
                  "path": "app/src/main/java/com/example/streakly/MainActivity.kt",
                  "content": "package com.example.streakly\nclass MainActivity"
                },
                {
                  "path": "build.gradle.kts",
                  "content": "plugins {\n    id(\"com.android.application\") version \"8.7.3\" apply false\n}"
                },
                {
                  "path": "app/build.gradle.kts",
                  "content": "plugins {\n    id(\"com.android.application\")\n}\ndependencies {\n    implementation(\"androidx.compose.material3:material3\")\n}"
                }
              ]
            }
        """.trimIndent()

        val result = ComposeCodeGeneratorEngine.parseResponse(
            rawResponse = aiJsonWithoutRoom,
            fallbackAppName = "Streakly",
            fallbackPackageName = "com.example.streakly",
            includeRoomDatabase = true,
            ideaHint = "Build an offline habit tracker"
        )
        assertNotNull(result)
        val structure = result!!
        assertTrue(structure.files.any { it.role == "Room Database" })
        assertTrue(structure.files.any { it.role == "Room Entity" })
        assertTrue(structure.files.any { it.role == "Room DAO" })
        assertTrue(structure.files.any { it.role == "Repository" })
        assertTrue(structure.files.any { it.role == "Room Schema" })

        val appGradle = structure.files.first { it.path == "app/build.gradle.kts" }.content
        assertTrue(appGradle.contains("com.google.devtools.ksp"))
        assertTrue(appGradle.contains("ksp(\"androidx.room:room-compiler:"))
        assertTrue(structure.dependencies.any { it.contains("androidx.room:room-runtime") })
    }
}
