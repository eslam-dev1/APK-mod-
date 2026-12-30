package com.example

import com.example.apkgod.data.ProjectMessageParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectMessageParserTest {

    @Test
    fun testParseJsonWithExplicitSummaryAndSuggestions() {
        val json = """
            {
              "summary": "تم بناء آلة حاسبة تفاعلية تدعم العمليات الحسابية المتقدمة.",
              "suggestions": [
                "إضافة الوضع الليلي",
                "إضافة سجل العمليات السابقة",
                "دعم الحسابات العلمية"
              ],
              "files": [
                {"path": "index.html", "content": "<!DOCTYPE html><html><body><h1>Calc</h1></body></html>"},
                {"path": "style.css", "content": "body { background: #111; }"},
                {"path": "script.js", "content": "console.log('calc ready');"}
              ]
            }
        """.trimIndent()

        val parsed = ProjectMessageParser.parse(json)
        assertTrue(parsed.isProject)
        assertEquals("تم بناء آلة حاسبة تفاعلية تدعم العمليات الحسابية المتقدمة.", parsed.summary)
        assertEquals(3, parsed.files.size)
        assertEquals("index.html", parsed.files[0].path)
        assertEquals(3, parsed.suggestions.size)
        assertEquals("إضافة الوضع الليلي", parsed.suggestions[0])
        // Raw code should NOT be in summary
        assertFalse(parsed.summary.contains("<!DOCTYPE html>"))
    }

    @Test
    fun testParseLegacyJsonWithoutSummaryGeneratesSmartSummary() {
        val json = """
            ```json
            {
              "files": [
                {"path": "index.html", "content": "<!DOCTYPE html><html><head><title>Todo Tracker</title></head><body></body></html>"},
                {"path": "style.css", "content": "body { margin: 0; }"},
                {"path": "script.js", "content": "const tasks = [];"}
              ]
            }
            ```
        """.trimIndent()

        val parsed = ProjectMessageParser.parse(json)
        assertTrue(parsed.isProject)
        assertTrue("Smart summary mentions title", parsed.summary.contains("Todo Tracker"))
        assertEquals(3, parsed.files.size)
        assertTrue("Has suggestions", parsed.suggestions.isNotEmpty())
        assertFalse(parsed.summary.contains("<title>"))
    }

    @Test
    fun testParseRawHtmlGeneratesProjectDetailsWithoutRawCode() {
        val rawHtml = "```html\n<!DOCTYPE html><html><head><title>Stopwatch</title></head><body>Timer</body></html>\n```"
        val parsed = ProjectMessageParser.parse(rawHtml)
        assertTrue(parsed.isProject)
        assertEquals(1, parsed.files.size)
        assertEquals("index.html", parsed.files[0].path)
        assertTrue(parsed.suggestions.isNotEmpty())
        assertFalse(parsed.summary.contains("<!DOCTYPE html>"))
    }

    @Test
    fun testParsePlainConversationalText() {
        val text = "مرحباً، كيف يمكنني مساعدتك في تطبيقك اليوم؟"
        val parsed = ProjectMessageParser.parse(text)
        assertFalse(parsed.isProject)
        assertEquals(text, parsed.summary)
        assertTrue(parsed.files.isEmpty())
        assertTrue(parsed.suggestions.isEmpty())
    }

    @Test
    fun testParseNativeAndroidWithPreferFlag() {
        val reply = """
            Built your fitness tracker screen:
            ```kotlin
            @Composable
            fun FitnessScreen() {
                Text("Daily Steps")
            }
            ```
        """.trimIndent()

        val parsed = ProjectMessageParser.parse(reply, preferNativeAndroid = true)
        assertTrue(parsed.isProject)
        assertEquals(1, parsed.files.size)
        assertTrue(parsed.files.first().path.endsWith("MainActivity.kt"))
    }

    @Test
    fun testTruncatedJsonWithNoCompleteFilesHidesRawJson() {
        val truncatedFirstFile = """
            {
              "summary": "Created a mobile-first Todo App tailored for WebView.",
              "suggestions": ["Add recurring tasks", "Add search bar"],
              "files": [
                {"path": "index.html", "content": "<!DOCTYPE html><html><script>const el = document.getElementById('x');\n
        """.trimIndent()

        val parsed = ProjectMessageParser.parse(truncatedFirstFile)
        assertFalse(parsed.isProject)
        assertTrue(parsed.summary.contains("Created a mobile-first Todo App"))
        assertTrue(parsed.summary.contains("cut off"))
        assertFalse(parsed.summary.contains("\"files\""))
        assertFalse(parsed.summary.contains("\\n"))
        assertEquals(listOf("Add recurring tasks", "Add search bar"), parsed.suggestions)
    }

    @Test
    fun testTruncatedJsonWithCompleteFilesShowsRecoveredProject() {
        val truncatedThirdFile = """
            {
              "summary": "Created a mobile Todo App.",
              "suggestions": ["Add dark mode"],
              "files": [
                {"path": "index.html", "content": "<html><body>Todo</body></html>"},
                {"path": "style.css", "content": "body { color: white; }"},
                {"path": "script.js", "content": "const x = 1;\n
        """.trimIndent()

        val parsed = ProjectMessageParser.parse(truncatedThirdFile)
        assertTrue(parsed.isProject)
        assertEquals(2, parsed.files.size)
        assertTrue(parsed.summary.contains("Recovered 2 complete file(s)"))
        assertFalse(parsed.summary.contains("\"files\""))
    }
}
