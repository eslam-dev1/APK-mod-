package com.example

import com.example.apkgod.data.LayoutInspectorEngine
import com.example.apkgod.data.LayoutTreeNode
import com.example.apkgod.data.LivePreviewBridge
import com.example.apkgod.data.SampleProjects
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LayoutInspectorEngineTest {

    private fun flatten(nodes: List<LayoutTreeNode>): List<LayoutTreeNode> = buildList {
        for (node in nodes) {
            add(node)
            addAll(flatten(node.children))
        }
    }

    @Test
    fun `parseHtmlToLayoutTree builds nested hierarchy with spacing and source lines`() {
        val html = """
            <!DOCTYPE html>
            <html>
            <head><title>Nested Demo</title></head>
            <body>
              <main class="shell">
                <section id="heroCard" style="padding: 20px; margin: 8px;">
                  <h1>Welcome</h1>
                  <input id="emailInput" placeholder="Email" />
                  <button id="goBtn" class="btn primary">Continue</button>
                </section>
              </main>
            </body>
            </html>
        """.trimIndent()

        val tree = LayoutInspectorEngine.parseHtmlToLayoutTree(html, "index.html")
        val htmlRoot = tree.first()
        assertEquals("<html>", htmlRoot.tagName)
        assertEquals("index.html", htmlRoot.sourceFile)

        val bodyNode = htmlRoot.children.first { it.tagName == "<body>" }
        val mainNode = bodyNode.children.first { it.tagName == "<main>" }
        val sectionNode = mainNode.children.first { it.tagName == "<section>" }

        assertEquals("20px", sectionNode.padding)
        assertEquals("8px", sectionNode.margin)
        assertEquals("#heroCard", sectionNode.summary)
        assertTrue(sectionNode.sourceLine > 1)
        assertEquals(3, sectionNode.children.size)
        assertEquals(listOf("<h1>", "<input>", "<button>"), sectionNode.children.map { it.tagName })
        assertEquals("#goBtn", sectionNode.children[2].summary)
    }

    @Test
    fun `parseProjectToLayoutTree inspects native android compose project`() {
        val project = SampleProjects.buildNotepadNativeAndroidProject()
        val tree = LayoutInspectorEngine.parseProjectToLayoutTree(project)
        val flat = flatten(tree)

        assertTrue(tree.first().tagName.startsWith("Application("))
        assertTrue(flat.any { it.tagName == "Scaffold" })
        assertTrue(flat.any { it.tagName == "TopAppBar" })
        assertTrue(flat.any { it.tagName == "Column" })
        assertTrue(flat.any { it.tagName == "FloatingActionButton" })
        assertTrue(flat.any { it.sourceFile.endsWith(".kt") })
    }

    @Test
    fun `parseProjectToLayoutTree honors preferredHtmlPath for multi-page web workspaces`() {
        val files = mapOf(
            "index.html" to "<html><body><main><h1>Home Page</h1></main></body></html>",
            "settings.html" to "<html><body><section id=\"prefs\"><h2>Preferences</h2></section></body></html>"
        )

        val settingsTree = LayoutInspectorEngine.parseProjectToLayoutTree(files, preferredHtmlPath = "settings.html")
        val flat = flatten(settingsTree)

        assertEquals("settings.html", settingsTree.first().sourceFile)
        assertTrue(flat.any { it.tagName == "<section>" && it.summary == "#prefs" })
    }

    @Test
    fun `live preview bridge injects layout bounds and parses extended inspector fields`() {
        val html = "<!DOCTYPE html><html><body><button id=\"saveBtn\">Save</button></body></html>"
        val injected = LivePreviewBridge.injectDiagnostics(html)

        assertTrue(injected.contains("__apkgodLayoutBounds"))
        assertTrue(injected.contains("getComputedStyle"))
        assertTrue(injected.contains("buildDomPath"))

        val json = """
            {
              "tag": "button",
              "id": "saveBtn",
              "classes": "btn primary",
              "widthPx": 180,
              "heightPx": 48,
              "textSnippet": "Save",
              "backgroundColor": "rgb(56, 189, 248)",
              "textColor": "rgb(15, 23, 42)",
              "fontSize": "14px",
              "padding": "10px 14px",
              "margin": "0px",
              "domPath": "body > main.container > button#saveBtn",
              "sourceFile": "index.html",
              "sourceLine": 12
            }
        """.trimIndent()

        val parsed = LivePreviewBridge.parseInspectedNode(json)
        assertNotNull(parsed)
        assertEquals("rgb(56, 189, 248)", parsed!!.backgroundColor)
        assertEquals("14px", parsed.fontSize)
        assertEquals("10px 14px", parsed.padding)
        assertEquals("body > main.container > button#saveBtn", parsed.domPath)
        assertEquals("index.html", parsed.sourceFile)
        assertEquals(12, parsed.sourceLine)
    }
}
