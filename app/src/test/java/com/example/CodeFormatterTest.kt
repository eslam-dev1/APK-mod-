package com.example

import androidx.compose.ui.text.TextRange
import com.example.apkgod.data.CodeFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeFormatterTest {

    @Test
    fun testFormatHtmlBasic() {
        val rawHtml = "<div>\n<p>Hello World</p>\n</div>"
        val formatted = CodeFormatter.format(rawHtml, "index.html")
        val expected = "<div>\n  <p>Hello World</p>\n</div>\n"
        assertEquals(expected, formatted)
    }

    @Test
    fun testFormatHtmlWithEmbeddedCssAndJs() {
        val rawHtml = """
            <!DOCTYPE html>
            <html>
            <head>
            <style>
            body {
            margin: 0;
            background: #000;
            }
            </style>
            </head>
            <body>
            <script>
            function test() {
            console.log("ok");
            }
            </script>
            </body>
            </html>
        """.trimIndent()

        val formatted = CodeFormatter.format(rawHtml, "index.html")
        assertTrue("Contains formatted css block", formatted.contains("body {\n        margin: 0;\n        background: #000;\n      }"))
        assertTrue("Contains formatted script block", formatted.contains("function test() {\n        console.log(\"ok\");\n      }"))
    }

    @Test
    fun testFormatCss() {
        val rawCss = """
            .container {
            display: flex;
            justify-content: center;
            padding: 16px;
            }
        """.trimIndent()

        val formatted = CodeFormatter.format(rawCss, "style.css")
        val expected = ".container {\n  display: flex;\n  justify-content: center;\n  padding: 16px;\n}\n"
        assertEquals(expected, formatted)
    }

    @Test
    fun testFormatJavascript() {
        val rawJs = """
            function calculateTotal(items) {
            let sum = 0;
            items.forEach((item) => {
            sum += item.price;
            });
            return sum;
            }
        """.trimIndent()

        val formatted = CodeFormatter.format(rawJs, "script.js")
        assertTrue(formatted.contains("function calculateTotal(items) {"))
        assertTrue(formatted.contains("  let sum = 0;"))
        assertTrue(formatted.contains("    sum += item.price;"))
    }

    @Test
    fun testToggleCommentHtml() {
        val code = "  <div class=\"box\">Test</div>"
        val selection = TextRange(5, 10)
        val (commented, _) = CodeFormatter.toggleComment(code, selection, "index.html")
        assertEquals("  <!-- <div class=\"box\">Test</div> -->", commented)

        val (uncommented, _) = CodeFormatter.toggleComment(commented, selection, "index.html")
        assertEquals("  <div class=\"box\">Test</div>", uncommented)
    }

    @Test
    fun testToggleCommentCss() {
        val code = "  color: red;"
        val selection = TextRange(2, 6)
        val (commented, _) = CodeFormatter.toggleComment(code, selection, "style.css")
        assertEquals("  /* color: red; */", commented)

        val (uncommented, _) = CodeFormatter.toggleComment(commented, selection, "style.css")
        assertEquals("  color: red;", uncommented)
    }

    @Test
    fun testToggleCommentJs() {
        val code = "  const x = 42;"
        val selection = TextRange(4, 8)
        val (commented, _) = CodeFormatter.toggleComment(code, selection, "script.js")
        assertEquals("  // const x = 42;", commented)

        val (uncommented, _) = CodeFormatter.toggleComment(commented, selection, "script.js")
        assertEquals("  const x = 42;", uncommented)
    }

    @Test
    fun testIndentAndOutdent() {
        val code = "const a = 1;\nconst b = 2;"
        val selection = TextRange(0, code.length)

        val (indented, _) = CodeFormatter.indentLines(code, selection, outdent = false)
        assertEquals("  const a = 1;\n  const b = 2;", indented)

        val (outdented, _) = CodeFormatter.indentLines(indented, selection, outdent = true)
        assertEquals("const a = 1;\nconst b = 2;", outdented)
    }
}
