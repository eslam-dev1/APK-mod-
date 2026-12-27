package com.example

import com.example.apkgod.data.BuildCheckSeverity
import com.example.apkgod.data.ProjectBuildChecker
import com.example.apkgod.data.SampleProjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProjectBuildCheckerTest {

    @Test
    fun `empty workspace reports error with starter quick fix`() {
        val report = ProjectBuildChecker.analyze(emptyMap())
        assertFalse(report.isReadyToBuild)
        assertEquals(1, report.errorCount)
        val issue = report.issues.first()
        assertEquals("empty_workspace", issue.id)
        assertNotNull(issue.quickFix)
        val fixed = issue.quickFix!!.apply(emptyMap())
        assertTrue(fixed.containsKey("index.html"))
    }

    @Test
    fun `web project missing index html surfaces error and quick fix creates it`() {
        val files = mapOf("style.css" to "body { color: #fff; }")
        val report = ProjectBuildChecker.analyze(files)
        assertFalse(report.isNativeAndroid)
        assertFalse(report.isReadyToBuild)
        val missingIndex = report.issues.firstOrNull { it.id == "missing_index_html" }
        assertNotNull(missingIndex)
        assertEquals(BuildCheckSeverity.ERROR, missingIndex!!.severity)

        val fixedFiles = missingIndex.quickFix!!.apply(files)
        assertTrue(fixedFiles.containsKey("index.html"))
        val recheck = ProjectBuildChecker.analyze(fixedFiles)
        assertTrue(recheck.isReadyToBuild)
    }

    @Test
    fun `native project missing MainActivity and strings xml provides quick fixes`() {
        val files = mapOf(
            "app/src/main/java/com/demo/Helper.kt" to "package com.demo\nclass Helper {}"
        )
        val report = ProjectBuildChecker.analyze(files)
        assertTrue(report.isNativeAndroid)
        assertFalse(report.isReadyToBuild)

        val mainIssue = report.issues.firstOrNull { it.id == "missing_main_activity" }
        val stringsIssue = report.issues.firstOrNull { it.id == "missing_strings_xml" }
        assertNotNull(mainIssue)
        assertNotNull(stringsIssue)
        assertEquals(BuildCheckSeverity.ERROR, mainIssue!!.severity)
        assertEquals(BuildCheckSeverity.WARNING, stringsIssue!!.severity)

        val fixed = stringsIssue.quickFix!!.apply(mainIssue.quickFix!!.apply(files))
        val recheck = ProjectBuildChecker.analyze(fixed)
        assertTrue(recheck.isReadyToBuild)
        assertEquals(0, recheck.errorCount)
    }

    @Test
    fun `unescaped ampersand in strings xml is flagged and fixed`() {
        val files = mapOf(
            "index.html" to "<html><body>Hi</body></html>",
            "app/src/main/res/values/strings.xml" to """
                <resources>
                    <string name="app_name">Fast & Easy Notes</string>
                    <string name="already_ok">A &amp; B</string>
                </resources>
            """.trimIndent()
        )
        val report = ProjectBuildChecker.analyze(files)
        val ampIssue = report.issues.firstOrNull { it.id == "unescaped_xml_amp" }
        assertNotNull(ampIssue)
        assertEquals(BuildCheckSeverity.ERROR, ampIssue!!.severity)

        val fixed = ampIssue.quickFix!!.apply(files)
        val updatedXml = fixed["app/src/main/res/values/strings.xml"]!!
        assertTrue(updatedXml.contains("Fast &amp; Easy Notes"))
        assertTrue(updatedXml.contains("A &amp; B"))
        assertFalse(updatedXml.contains("&amp;amp;"))
    }

    @Test
    fun `invalid custom applicationId produces warning while valid one passes`() {
        val files = SampleProjects.buildNotepadWebProject()
        val badReport = ProjectBuildChecker.analyze(files, applicationIdOverride = "BadPkgName")
        assertTrue(badReport.issues.any { it.id == "invalid_application_id" })

        val goodReport = ProjectBuildChecker.analyze(files, applicationIdOverride = "com.example.demo")
        assertFalse(goodReport.issues.any { it.id == "invalid_application_id" })
    }

    @Test
    fun `countBraceDelta ignores braces inside strings and comments`() {
        val balanced = """
            fun demo() {
                val s = "{{{ ignored in string"
                val c = '}'
                // { ignored line comment
                /* }}} ignored block comment */
                println(s + c)
            }
        """.trimIndent()
        assertEquals(0, ProjectBuildChecker.countBraceDelta(balanced))
        assertEquals(1, ProjectBuildChecker.countBraceDelta("fun open() { val x = 1"))
        assertEquals(-1, ProjectBuildChecker.countBraceDelta("fun close() {}}"))
    }

    @Test
    fun `clean sample web and native projects are ready to build`() {
        val webReport = ProjectBuildChecker.analyze(SampleProjects.buildNotepadWebProject())
        assertTrue(webReport.isReadyToBuild)
        assertEquals(0, webReport.errorCount)

        val nativeReport = ProjectBuildChecker.analyze(SampleProjects.buildNotepadNativeAndroidProject())
        assertTrue(nativeReport.isReadyToBuild)
        assertEquals(0, nativeReport.errorCount)
    }
}
