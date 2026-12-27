package com.example

import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.ProjectFileExtractor
import com.example.apkgod.data.ProjectTargetType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectFileExtractorTest {

    @Test
    fun inferProjectTargetTypeSwitchesForNativeAndroidAndPreservesWebPrompts() {
        assertEquals(
            ProjectTargetType.NATIVE_ANDROID,
            ProjectFileExtractor.inferProjectTargetType(
                userPrompt = "create a native android calculator with jetpack compose",
                currentTarget = ProjectTargetType.WEB_APP,
                currentFiles = emptyMap()
            )
        )

        assertEquals(
            ProjectTargetType.NATIVE_ANDROID,
            ProjectFileExtractor.inferProjectTargetType(
                userPrompt = "build an Android app in Kotlin with MainActivity",
                currentTarget = ProjectTargetType.WEB_APP,
                currentFiles = emptyMap()
            )
        )

        assertEquals(
            ProjectTargetType.WEB_APP,
            ProjectFileExtractor.inferProjectTargetType(
                userPrompt = "create a responsive HTML5 CSS3 landing page with JavaScript",
                currentTarget = ProjectTargetType.WEB_APP,
                currentFiles = emptyMap()
            )
        )

        // Keeps NATIVE_ANDROID when workspace already contains a Native Android project and prompt doesn't ask for web
        assertEquals(
            ProjectTargetType.NATIVE_ANDROID,
            ProjectFileExtractor.inferProjectTargetType(
                userPrompt = "add a dark mode toggle button",
                currentTarget = ProjectTargetType.WEB_APP,
                currentFiles = mapOf("app/src/main/java/com/apkgod/nativeapp/MainActivity.kt" to "class MainActivity")
            )
        )
    }

    @Test
    fun extractsJsonWithUnescapedNewlinesInContent() {
        val raw = """
            ```json
            {
              "summary": "Created a Compose Counter app",
              "suggestions": ["Add reset button"],
              "files": [
                {
                  "path": "app/src/main/java/com/apkgod/counter/MainActivity.kt",
                  "content": "package com.apkgod.counter

import androidx.activity.ComponentActivity
class MainActivity : ComponentActivity()"
                }
              ]
            }
            ```
        """.trimIndent()

        val extracted = ProjectFileExtractor.extractProjectFiles(raw, preferNativeAndroid = true)
        assertNotNull(extracted)
        assertTrue(extracted!!.containsKey("app/src/main/java/com/apkgod/counter/MainActivity.kt"))
        assertTrue(extracted.containsKey("app/src/main/AndroidManifest.xml"))
        assertTrue(extracted.containsKey("app/src/main/res/values/strings.xml"))
        assertTrue(extracted.containsKey("app/build.gradle.kts"))
        assertTrue(ApkBuilder.isNativeAndroidProject(extracted))
    }

    @Test
    fun extractsFileFenceAndMarkdownLabeledKotlinBlocksAndStripsStrayWebFiles() {
        val fileFenceResponse = """
            Here is your Native Android app:

            ```file:app/src/main/java/com/apkgod/demo/MainActivity.kt
            package com.apkgod.demo
            import androidx.activity.ComponentActivity
            class MainActivity : ComponentActivity()
            ```

            ```file:index.html
            <html><body>stray</body></html>
            ```
        """.trimIndent()

        val fromFence = ProjectFileExtractor.extractProjectFiles(fileFenceResponse, preferNativeAndroid = true)
        assertNotNull(fromFence)
        assertFalse(fromFence!!.containsKey("index.html"))
        assertTrue(fromFence.containsKey("app/src/main/AndroidManifest.xml"))
        assertTrue(ApkBuilder.isNativeAndroidProject(fromFence))

        val markdownLabeled = """
            **app/src/main/java/com/apkgod/calc/MainActivity.kt**
            ```kotlin
            package com.apkgod.calc
            import androidx.compose.runtime.Composable
            class MainActivity
            ```

            ### app/src/main/res/values/strings.xml
            ```xml
            <resources><string name="app_name">Calc</string></resources>
            ```
        """.trimIndent()

        val fromLabeled = ProjectFileExtractor.extractProjectFiles(markdownLabeled, preferNativeAndroid = true)
        assertNotNull(fromLabeled)
        assertTrue(fromLabeled!!.containsKey("app/src/main/java/com/apkgod/calc/MainActivity.kt"))
        assertTrue(fromLabeled.containsKey("app/src/main/res/values/strings.xml"))
        assertTrue(ApkBuilder.isNativeAndroidProject(fromLabeled))
    }

    @Test
    fun extractsUnlabeledKotlinAndAndroidXmlFences() {
        val raw = """
            Sure, here is your Jetpack Compose screen:

            ```kotlin
            package com.apkgod.notes

            import androidx.activity.ComponentActivity
            import androidx.compose.runtime.Composable

            class MainActivity : ComponentActivity()
            ```

            ```xml
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application android:label="Notes" />
            </manifest>
            ```
        """.trimIndent()

        val extracted = ProjectFileExtractor.extractProjectFiles(raw, preferNativeAndroid = true)
        assertNotNull(extracted)
        assertTrue(extracted!!.containsKey("app/src/main/java/com/apkgod/notes/MainActivity.kt"))
        assertTrue(extracted.containsKey("app/src/main/AndroidManifest.xml"))
        assertTrue(ApkBuilder.isNativeAndroidProject(extracted))
    }

    @Test
    fun isNewAppRequestDistinguishesFreshBuildsFromIncrementalEdits() {
        val existingNotepad = mapOf("app/src/main/java/com/apkgod/notepad/MainActivity.kt" to "class MainActivity")

        assertTrue(ProjectFileExtractor.isNewAppRequest("Build a fitness tracker app", emptyMap()))
        assertTrue(ProjectFileExtractor.isNewAppRequest("Build a weather forecast app in Kotlin", existingNotepad))
        assertTrue(ProjectFileExtractor.isNewAppRequest("Create a brand new quiz game from scratch", existingNotepad))
        assertFalse(ProjectFileExtractor.isNewAppRequest("Add a dark mode toggle to this app", existingNotepad))
        assertFalse(ProjectFileExtractor.isNewAppRequest("Fix the button color in the current notepad", existingNotepad))
        assertFalse(ProjectFileExtractor.isNewAppRequest("Update the existing search bar", existingNotepad))
    }

    @Test
    fun normalizeExtractedFilesUsesFallbackAppNameAndPackageNameInsteadOfStaticPlaceholder() {
        val raw = """
            ```kotlin
            package com.example.weatherpulse
            import androidx.activity.ComponentActivity
            class MainActivity : ComponentActivity()
            ```
        """.trimIndent()

        val withExplicitName = ProjectFileExtractor.extractProjectFiles(
            response = raw,
            preferNativeAndroid = true,
            fallbackAppName = "Weather Pulse"
        )
        assertNotNull(withExplicitName)
        assertTrue(withExplicitName!!["app/src/main/res/values/strings.xml"]!!.contains("Weather Pulse"))

        val withDerivedName = ProjectFileExtractor.extractProjectFiles(
            response = raw,
            preferNativeAndroid = true,
            fallbackAppName = null
        )
        assertNotNull(withDerivedName)
        assertTrue(withDerivedName!!["app/src/main/res/values/strings.xml"]!!.contains("Weatherpulse"))
    }

    @Test
    fun mergeExtractedFilesPreservesExistingFilesOnIncrementalSingleFileEdit() {
        val existingWeb = mapOf(
            "index.html" to "<!DOCTYPE html><html><body><h1 id='title'>App</h1></body></html>",
            "style.css" to "body { color: white; }",
            "script.js" to "console.log('v1');"
        )
        val partialUpdate = mapOf("script.js" to "console.log('v2');")

        val merged = ProjectFileExtractor.mergeExtractedFiles(
            currentFiles = existingWeb,
            extractedFiles = partialUpdate,
            isFreshAppRequest = false
        )
        assertEquals(3, merged.size)
        assertTrue(merged.containsKey("index.html"))
        assertTrue(merged.containsKey("style.css"))
        assertEquals("console.log('v2');", merged["script.js"])

        val freshReplacement = mapOf("index.html" to "<!DOCTYPE html><html><body><h1>New App</h1></body></html>")
        val replaced = ProjectFileExtractor.mergeExtractedFiles(
            currentFiles = existingWeb,
            extractedFiles = freshReplacement,
            isFreshAppRequest = true
        )
        assertEquals(1, replaced.size)
        assertEquals(freshReplacement["index.html"], replaced["index.html"])
    }

    @Test
    fun mergeExtractedFilesSkipsPlaceholderScaffoldButKeepsExplicitManifestEdits() {
        val existingNative = mapOf(
            "app/src/main/java/com/example/shop/MainActivity.kt" to "package com.example.shop\nclass MainActivity",
            "app/src/main/AndroidManifest.xml" to "<manifest><uses-permission android:name=\"android.permission.INTERNET\"/><application android:label=\"@string/app_name\"/></manifest>",
            "app/src/main/res/values/strings.xml" to "<resources><string name=\"app_name\">Shop Pro</string></resources>",
            "app/build.gradle.kts" to "android { namespace = \"com.example.shop\" }"
        )
        val partialReply = """
            ```file:app/src/main/java/com/example/shop/SettingsScreen.kt
            package com.example.shop
            @Composable fun SettingsScreen() { Text("Settings") }
            ```
        """.trimIndent()
        val extracted = ProjectFileExtractor.extractProjectFiles(partialReply, preferNativeAndroid = true)!!
        val merged = ProjectFileExtractor.mergeExtractedFiles(
            currentFiles = existingNative,
            extractedFiles = extracted,
            isFreshAppRequest = false
        )
        assertTrue(merged.containsKey("app/src/main/java/com/example/shop/MainActivity.kt"))
        assertTrue(merged.containsKey("app/src/main/java/com/example/shop/SettingsScreen.kt"))
        assertTrue(merged["app/src/main/res/values/strings.xml"]!!.contains("Shop Pro"))
        assertTrue(merged["app/src/main/AndroidManifest.xml"]!!.contains("android.permission.INTERNET"))
    }
}
