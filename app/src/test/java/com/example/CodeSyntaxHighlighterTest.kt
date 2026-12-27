package com.example

import androidx.compose.ui.text.AnnotatedString
import com.example.apkgod.data.EditorTheme
import com.example.apkgod.ui.CodeSyntaxHighlighter
import com.example.apkgod.ui.DarkSyntaxPalette
import com.example.apkgod.ui.DraculaSyntaxPalette
import com.example.apkgod.ui.LightSyntaxPalette
import com.example.apkgod.ui.MonokaiSyntaxPalette
import com.example.apkgod.ui.SolarizedLightSyntaxPalette
import com.example.apkgod.ui.resolveEditorColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeSyntaxHighlighterTest {

    @Test
    fun highlightsKotlinKeywordsAnnotationsStringsCommentsAndTypes() {
        val ktCode = """
            package com.apkgod.notepad

            // Single-line comment with val and class inside
            /* Block comment */
            @Composable
            fun Greeting(name: String, count: Int = 3) {
                val accent = 0xFF38BDF8
                val msg = "Hello, world"
                Text(text = msg)
                renderNote()
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(ktCode, "MainActivity.kt", isDark = true)
        assertEquals(ktCode, result.text)

        val spans = result.spanStyles
        fun hasColorAt(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = ktCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { span ->
                span.start <= idx && span.end >= idx + token.length && span.item.color == expectedColor
            }
        }

        assertTrue(hasColorAt("// Single-line comment with val and class inside", DarkSyntaxPalette.comment))
        assertTrue(hasColorAt("/* Block comment */", DarkSyntaxPalette.comment))
        assertTrue(hasColorAt("@Composable", DarkSyntaxPalette.literal))
        assertTrue(hasColorAt("package", DarkSyntaxPalette.keyword))
        assertTrue(hasColorAt("fun", DarkSyntaxPalette.keyword))
        val valIdx = ktCode.indexOf("val accent")
        assertTrue(spans.any { it.start == valIdx && it.end == valIdx + 3 && it.item.color == DarkSyntaxPalette.keyword })
        assertTrue(hasColorAt("String", DarkSyntaxPalette.builtIn))
        assertTrue(hasColorAt("0xFF38BDF8", DarkSyntaxPalette.colorHex))
        assertTrue(hasColorAt("\"Hello, world\"", DarkSyntaxPalette.string))
        assertTrue(hasColorAt("renderNote", DarkSyntaxPalette.method))

        // Ensure 'val' inside comment does not receive keyword color
        val commentValIdx = ktCode.indexOf("val and class")
        val valKeywordInsideComment = spans.any { span ->
            span.start == commentValIdx && span.item.color == DarkSyntaxPalette.keyword
        }
        assertTrue(!valKeywordInsideComment)
    }

    @Test
    fun highlightsGradleKotlinDslBlocks() {
        val ktsCode = """
            plugins {
                id("com.android.application")
            }
            android {
                compileSdk = 36
            }
        """.trimIndent()

        val transformed = CodeSyntaxHighlighter("app/build.gradle.kts", isDark = false)
            .filter(AnnotatedString(ktsCode))
        assertEquals(ktsCode, transformed.text.text)

        val spans = transformed.text.spanStyles
        val pluginsIdx = ktsCode.indexOf("plugins")
        assertTrue(spans.any { it.start == pluginsIdx && it.item.color == LightSyntaxPalette.property })
    }

    @Test
    fun highlightsXmlTagsNamespacesAttributesStringsAndComments() {
        val xmlCode = """
            <?xml version="1.0" encoding="utf-8"?>
            <!-- App manifest <fake attr="x"> -->
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <application android:label="@string/app_name">
                    <activity android:name=".MainActivity" android:exported="true" />
                </application>
            </manifest>
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(xmlCode, "AndroidManifest.xml", isDark = true)
        assertEquals(xmlCode, result.text)

        val spans = result.spanStyles
        fun hasColorAt(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = xmlCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { span ->
                span.start <= idx && span.end >= idx + token.length && span.item.color == expectedColor
            }
        }

        assertTrue(hasColorAt("<!-- App manifest <fake attr=\"x\"> -->", DarkSyntaxPalette.comment))
        val manifestTagIdx = xmlCode.indexOf("<manifest") + 1
        assertTrue(spans.any { it.start == manifestTagIdx && it.end == manifestTagIdx + "manifest".length && it.item.color == DarkSyntaxPalette.tag })
        assertTrue(hasColorAt("application", DarkSyntaxPalette.tag))
        assertTrue(hasColorAt("android:", DarkSyntaxPalette.property))
        assertTrue(hasColorAt("exported", DarkSyntaxPalette.attribute))
        assertTrue(hasColorAt("\"@string/app_name\"", DarkSyntaxPalette.string))
    }

    @Test
    fun highlightsJsonKeysStringsNumbersAndLiterals() {
        val jsonCode = """
            {
                "name": "My App",
                "version": 42,
                "enabled": true,
                "data": null
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(jsonCode, "metadata.json", isDark = true)
        assertEquals(jsonCode, result.text)

        val spans = result.spanStyles
        fun hasColorAt(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = jsonCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { span ->
                span.start <= idx && span.end >= idx + token.length && span.item.color == expectedColor
            }
        }

        assertTrue(hasColorAt("\"name\"", DarkSyntaxPalette.property))
        assertTrue(hasColorAt("\"My App\"", DarkSyntaxPalette.string))
        assertTrue(hasColorAt("42", DarkSyntaxPalette.number))
        assertTrue(hasColorAt("true", DarkSyntaxPalette.literal))
        assertTrue(hasColorAt("null", DarkSyntaxPalette.literal))
        assertTrue(hasColorAt("{", DarkSyntaxPalette.punctuation))
    }

    @Test
    fun highlightsJavaKeywordsAnnotationsAndMethods() {
        val javaCode = """
            package com.example;
            public class MainActivity extends Activity {
                @Override
                protected void onCreate(Bundle savedInstanceState) {
                    super.onCreate(savedInstanceState);
                    initView();
                }
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(javaCode, "MainActivity.java", isDark = true)
        assertEquals(javaCode, result.text)

        val spans = result.spanStyles
        fun hasColorAt(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = javaCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { span ->
                span.start <= idx && span.end >= idx + token.length && span.item.color == expectedColor
            }
        }

        assertTrue(hasColorAt("public", DarkSyntaxPalette.keyword))
        assertTrue(hasColorAt("class", DarkSyntaxPalette.keyword))
        assertTrue(hasColorAt("@Override", DarkSyntaxPalette.literal))
        assertTrue(hasColorAt("Activity", DarkSyntaxPalette.builtIn))
        assertTrue(hasColorAt("initView", DarkSyntaxPalette.method))
    }

    @Test
    fun kotlinHandlesUrlsInStringsNestedCommentsTemplatesAndConstants() {
        val ktCode = """
            /**
             * @param name user name
             */
            const val MAX_RETRY = 3
            /* outer /* inner */ still comment */
            fun buildUrl(name: String): String {
                val url = "https://example.com/api"
                val greeting = "Hi ${'$'}name (${'$'}{name.length})"
                return url + greeting
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(ktCode, "ApiClient.kt", isDark = true)
        val spans = result.spanStyles
        fun hasExactSpan(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = ktCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { it.start == idx && it.end == idx + token.length && it.item.color == expectedColor }
        }
        fun hasSpanCovering(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = ktCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { it.start <= idx && it.end >= idx + token.length && it.item.color == expectedColor }
        }

        assertTrue(hasExactSpan("@param", DarkSyntaxPalette.property))
        assertTrue(hasExactSpan("MAX_RETRY", DarkSyntaxPalette.literal))
        assertTrue(hasExactSpan("/* outer /* inner */ still comment */", DarkSyntaxPalette.comment))
        assertTrue(hasSpanCovering("https://example.com/api", DarkSyntaxPalette.string))
        // Ensure // inside URL string was NOT treated as a comment
        val urlCommentIdx = ktCode.indexOf("//example.com")
        assertTrue(spans.none { it.start == urlCommentIdx && it.item.color == DarkSyntaxPalette.comment })
        assertTrue(hasExactSpan("\$name", DarkSyntaxPalette.literal))
        assertTrue(hasExactSpan("\${name.length}", DarkSyntaxPalette.literal))
    }

    @Test
    fun javaHandlesUrlsInStringsTextBlocksAndModernKeywords() {
        val javaCode = """
            public record User(String name) {
                private static final int MAX_USERS = 10;
                public String info() {
                    var url = "https://developer.android.com";
                    var block = ""${'"'}
                        {"hello": "world"}
                        ""${'"'};
                    return url + block;
                }
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(javaCode, "User.java", isDark = true)
        val spans = result.spanStyles
        fun hasExactSpan(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = javaCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { it.start == idx && it.end == idx + token.length && it.item.color == expectedColor }
        }

        assertTrue(hasExactSpan("record", DarkSyntaxPalette.keyword))
        assertTrue(hasExactSpan("var", DarkSyntaxPalette.keyword))
        assertTrue(hasExactSpan("MAX_USERS", DarkSyntaxPalette.literal))
        assertTrue(hasExactSpan("\"https://developer.android.com\"", DarkSyntaxPalette.string))
        val urlCommentIdx = javaCode.indexOf("//developer.android.com")
        assertTrue(spans.none { it.start == urlCommentIdx && it.item.color == DarkSyntaxPalette.comment })
        assertTrue(spans.any { it.item.color == DarkSyntaxPalette.string && it.end - it.start > 20 })
    }

    @Test
    fun xmlDoesNotHighlightAttributeSyntaxInsideElementTextAndHighlightsEntities() {
        val xmlCode = """
            <!DOCTYPE resources>
            <resources>
                <string name="hint">Use x="1" &amp; y="2"</string>
            </resources>
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(xmlCode, "strings.xml", isDark = true)
        val spans = result.spanStyles

        val doctypeIdx = xmlCode.indexOf("<!DOCTYPE")
        assertTrue(spans.any { it.start == doctypeIdx && it.item.color == DarkSyntaxPalette.keyword })

        val ampIdx = xmlCode.indexOf("&amp;")
        assertTrue(spans.any { it.start == ampIdx && it.end == ampIdx + 5 && it.item.color == DarkSyntaxPalette.literal })

        // x="1" inside <string> text body must NOT be colored as an XML attribute
        val bodyAttrIdx = xmlCode.indexOf("x=\"1\"")
        assertTrue(spans.none { it.start == bodyAttrIdx && it.item.color == DarkSyntaxPalette.attribute })
    }

    @Test
    fun autocompleteDetectsKotlinJavaAndXmlContexts() {
        assertEquals(
            com.example.apkgod.data.CodeContext.KOTLIN,
            com.example.apkgod.data.CodeAutocompleteEngine.detectContext("fun main() {}", 0, "MainActivity.kt")
        )
        assertEquals(
            com.example.apkgod.data.CodeContext.JAVA,
            com.example.apkgod.data.CodeAutocompleteEngine.detectContext("class Main {}", 0, "MainActivity.java")
        )
        assertEquals(
            com.example.apkgod.data.CodeContext.XML,
            com.example.apkgod.data.CodeAutocompleteEngine.detectContext("<resources/>", 0, "strings.xml")
        )
        assertEquals(
            com.example.apkgod.data.CodeContext.GRADLE,
            com.example.apkgod.data.CodeAutocompleteEngine.detectContext("plugins {}", 0, "app/build.gradle.kts")
        )
    }

    @Test
    fun editorThemeResolutionSupportsMonokaiDraculaSolarizedLightAndAdaptive() {
        assertEquals(EditorTheme.MONOKAI, EditorTheme.fromId("monokai"))
        assertEquals(EditorTheme.DRACULA, EditorTheme.fromId("dracula"))
        assertEquals(EditorTheme.SOLARIZED_LIGHT, EditorTheme.fromId("solarized_light"))
        assertEquals(EditorTheme.AUTO, EditorTheme.fromId("unknown_theme_id"))

        val monokai = resolveEditorColorScheme(EditorTheme.MONOKAI, isAppDark = false)
        assertTrue(monokai.isDark)
        assertEquals(MonokaiSyntaxPalette, monokai.syntaxPalette)

        val dracula = resolveEditorColorScheme(EditorTheme.DRACULA, isAppDark = false)
        assertTrue(dracula.isDark)
        assertEquals(DraculaSyntaxPalette, dracula.syntaxPalette)
        assertNotEquals(monokai.editorBackground, dracula.editorBackground)

        val solarizedLight = resolveEditorColorScheme(EditorTheme.SOLARIZED_LIGHT, isAppDark = true)
        assertFalse(solarizedLight.isDark)
        assertEquals(SolarizedLightSyntaxPalette, solarizedLight.syntaxPalette)

        val autoDark = resolveEditorColorScheme(EditorTheme.AUTO, isAppDark = true)
        assertTrue(autoDark.isDark)
        assertEquals(DarkSyntaxPalette, autoDark.syntaxPalette)

        val autoLight = resolveEditorColorScheme(EditorTheme.AUTO, isAppDark = false)
        assertFalse(autoLight.isDark)
        assertEquals(LightSyntaxPalette, autoLight.syntaxPalette)
    }

    @Test
    fun highlighterAppliesCustomEditorThemePalettes() {
        val code = """
            fun greet(): String {
                return "hello"
            }
        """.trimIndent()

        val draculaScheme = resolveEditorColorScheme(EditorTheme.DRACULA, isAppDark = true)
        val draculaTransformed = CodeSyntaxHighlighter(
            filePath = "Main.kt",
            isDark = draculaScheme.isDark,
            colors = draculaScheme.syntaxPalette
        ).filter(AnnotatedString(code))

        val funIdx = code.indexOf("fun")
        val strIdx = code.indexOf("\"hello\"")
        assertTrue(
            draculaTransformed.text.spanStyles.any {
                it.start == funIdx && it.item.color == DraculaSyntaxPalette.keyword
            }
        )
        assertTrue(
            draculaTransformed.text.spanStyles.any {
                it.start == strIdx && it.item.color == DraculaSyntaxPalette.string
            }
        )

        val solarizedScheme = resolveEditorColorScheme(EditorTheme.SOLARIZED_LIGHT, isAppDark = true)
        val solarizedTransformed = CodeSyntaxHighlighter(
            filePath = "Main.kt",
            isDark = solarizedScheme.isDark,
            colors = solarizedScheme.syntaxPalette
        ).filter(AnnotatedString(code))

        assertTrue(
            solarizedTransformed.text.spanStyles.any {
                it.start == funIdx && it.item.color == SolarizedLightSyntaxPalette.keyword
            }
        )
        assertTrue(
            solarizedTransformed.text.spanStyles.any {
                it.start == strIdx && it.item.color == SolarizedLightSyntaxPalette.string
            }
        )
    }

    @Test
    fun darkSyntaxPaletteMatchesDesignHexColors() {
        assertEquals(androidx.compose.ui.graphics.Color(0xFFC792EA), DarkSyntaxPalette.keyword)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFC3E88D), DarkSyntaxPalette.string)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF7A7A7A), DarkSyntaxPalette.comment)
    }

    @Test
    fun aiSettingsDefaultsAndStarterCodeMatchSpec() {
        val defaults = com.example.apkgod.data.AiSettings()
        assertEquals(0.7f, defaults.temperature)
        assertEquals(8192, defaults.maxTokens)
        assertEquals(com.example.apkgod.data.AccentColorOption.AMBER, defaults.accentColor)
        assertTrue(defaults.autoSaveEnabled)
        assertFalse(defaults.buildNotificationsEnabled)

        val starter = com.example.apkgod.viewmodel.MainViewModel.STARTER_MAIN_ACTIVITY_KT
        assertTrue(starter.contains("package com.aiapkbuild.app"))
        assertTrue(starter.contains("import android.util.Log"))
        assertTrue(starter.contains("private fun setupUI()"))
    }

    @Test
    fun highlightsJetpackComposeSymbolsHooksUnitsAndTrailingLambdas() {
        val composeCode = """
            @Composable
            fun CounterCard(modifier: Modifier = Modifier) {
                var count by remember { mutableStateOf(0) }
                LaunchedEffect(count) { }
                Column(
                    modifier = modifier
                        .padding(16.dp)
                        .clickable { count++ }
                ) {
                    Text(text = "Count", fontSize = 14.sp)
                }
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(composeCode, "CounterCard.kt", isDark = true)
        assertEquals(composeCode, result.text)
        val spans = result.spanStyles

        fun hasExactSpan(token: String, expectedColor: androidx.compose.ui.graphics.Color): Boolean {
            val idx = composeCode.indexOf(token)
            assertTrue("Token '$token' not found", idx >= 0)
            return spans.any { it.start == idx && it.end == idx + token.length && it.item.color == expectedColor }
        }

        assertTrue(hasExactSpan("@Composable", DarkSyntaxPalette.literal))
        assertTrue(hasExactSpan("Modifier", DarkSyntaxPalette.tag))
        assertTrue(hasExactSpan("Column", DarkSyntaxPalette.tag))
        assertTrue(hasExactSpan("Text", DarkSyntaxPalette.tag))
        assertTrue(hasExactSpan("remember", DarkSyntaxPalette.method))
        assertTrue(hasExactSpan("mutableStateOf", DarkSyntaxPalette.method))
        assertTrue(hasExactSpan("LaunchedEffect", DarkSyntaxPalette.method))
        assertTrue(hasExactSpan("clickable", DarkSyntaxPalette.method))
        assertTrue(hasExactSpan("16", DarkSyntaxPalette.number))
        assertTrue(hasExactSpan("dp", DarkSyntaxPalette.attribute))
        assertTrue(hasExactSpan("14", DarkSyntaxPalette.number))
        assertTrue(hasExactSpan("sp", DarkSyntaxPalette.attribute))
        assertTrue(hasExactSpan("fontSize", DarkSyntaxPalette.property))
    }

    @Test
    fun highlightsTsxFilesUsingJavascriptHighlighter() {
        val tsxCode = """
            export function App() {
                const label = "Ready";
                return label;
            }
        """.trimIndent()

        val result = CodeSyntaxHighlighter.highlight(tsxCode, "src/App.tsx", isDark = true)
        val spans = result.spanStyles
        val constIdx = tsxCode.indexOf("const")
        val strIdx = tsxCode.indexOf("\"Ready\"")
        assertTrue(spans.any { it.start == constIdx && it.item.color == DarkSyntaxPalette.keyword })
        assertTrue(spans.any { it.start == strIdx && it.item.color == DarkSyntaxPalette.string })
    }
}
