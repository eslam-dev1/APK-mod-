package com.example

import com.example.apkgod.data.LivePreviewBridge
import com.example.apkgod.data.LivePreviewBundler
import com.example.apkgod.data.PreviewPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePreviewBundlerTest {

    @Test
    fun `bundleWebProject preserves dollar signs backslashes and escapes closing script and style tags`() {
        val trickyJs = """
            const price = 42;
            const label = `Total: ${'$'}{price} (${'$'}${'$'}1)`;
            const pattern = /^\d+\s+foo$/g;
            const replaced = "abc".replace(/(a)/, "${'$'}1");
            const htmlSnippet = "<script>alert(1)</script>";
        """.trimIndent()

        val trickyCss = """
            .price::before { content: "${'$'}100 \\ tax"; }
            /* fake closing </style> tag inside comment */
        """.trimIndent()

        val files = linkedMapOf(
            "index.html" to """
                <!DOCTYPE html>
                <html>
                <head><title>Dollar Test</title><link rel="stylesheet" href="app.css"></head>
                <body><div id="out"></div><script src="app.js"></script></body>
                </html>
            """.trimIndent(),
            "app.css" to trickyCss,
            "app.js" to trickyJs
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        val injected = LivePreviewBridge.injectDiagnostics(bundled)

        assertTrue(injected.contains("Total: \${price} ($\$1)"))
        assertTrue(injected.contains("/^\\d+\\s+foo\$/g"))
        assertTrue(injected.contains("\"\$1\""))
        assertTrue(injected.contains("<\\/script>"))
        assertFalse(injected.contains("<script>alert(1)</script>"))
        assertTrue(injected.contains("\"\$100 \\\\ tax\""))
        assertTrue(injected.contains("<\\/style>"))
        assertTrue(injected.contains("__apkgod_preview_bridge"))
    }

    @Test
    fun `bundleWebProject isolates per page css and js in multi page projects`() {
        val files = linkedMapOf(
            "index.html" to """
                <html><head><link rel="stylesheet" href="./home.css"></head>
                <body><h1>Home</h1><script src="./home.js"></script></body></html>
            """.trimIndent(),
            "about.html" to """
                <html><head><link rel="stylesheet" href="about.css"></head>
                <body><h1>About</h1><script src="about.js"></script></body></html>
            """.trimIndent(),
            "home.css" to ".home { color: red; }",
            "home.js" to "console.log('HOME_ONLY');",
            "about.css" to ".about { color: blue; }",
            "about.js" to "console.log('ABOUT_ONLY');"
        )

        val homeBundle = LivePreviewBundler.bundleWebProject(files, preferredHtmlPath = "index.html")
        assertTrue(homeBundle.contains(".home { color: red; }"))
        assertTrue(homeBundle.contains("HOME_ONLY"))
        assertFalse(homeBundle.contains("ABOUT_ONLY"))
        assertFalse(homeBundle.contains(".about { color: blue; }"))

        val aboutBundle = LivePreviewBundler.bundleWebProject(files, preferredHtmlPath = "about.html")
        assertTrue(aboutBundle.contains(".about { color: blue; }"))
        assertTrue(aboutBundle.contains("ABOUT_ONLY"))
        assertFalse(aboutBundle.contains("HOME_ONLY"))
        assertFalse(aboutBundle.contains(".home { color: red; }"))
    }

    @Test
    fun `bundleWebProject resolves nested relative paths and strips query strings`() {
        val files = linkedMapOf(
            "pages/dashboard.html" to """
                <html><head><link rel="stylesheet" href="../shared/theme.css?v=3"></head>
                <body><script src="./dash.js?cache=1#top"></script></body></html>
            """.trimIndent(),
            "shared/theme.css" to "body { background: #111; }",
            "pages/dash.js" to "console.log('DASH_LOADED');"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files, preferredHtmlPath = "pages/dashboard.html")
        assertTrue(bundled.contains("background: #111;"))
        assertTrue(bundled.contains("DASH_LOADED"))
    }

    @Test
    fun `bundleWebProject preserves ES module scripts and external CDN tags`() {
        val files = linkedMapOf(
            "index.html" to """
                <html>
                <head>
                    <link rel="stylesheet" href="https://cdn.example.com/ui.css">
                </head>
                <body>
                    <script src="https://cdn.example.com/lib.js"></script>
                    <script type="module" src="./src/main.js"></script>
                </body>
                </html>
            """.trimIndent(),
            "src/main.js" to "import { greet } from './util.js'; console.log(greet());",
            "src/util.js" to "export function greet() { return 'hello'; }"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue(bundled.contains("https://cdn.example.com/ui.css"))
        assertTrue(bundled.contains("https://cdn.example.com/lib.js"))
        assertTrue(bundled.contains("""<script type="module" src="https://codecraft.local/src/main.js"></script>"""))

        val moduleRes = LivePreviewBundler.resolveLocalResource("https://codecraft.local/src/main.js", files)
        assertNotNull(moduleRes)
        assertEquals("text/javascript", moduleRes!!.mimeType)
        assertEquals("*", moduleRes.headers["Access-Control-Allow-Origin"])
        assertTrue(String(moduleRes.bytes, Charsets.UTF_8).contains("import { greet }"))
    }

    @Test
    fun `bundleWebProject falls back to injecting unreferenced css and js for quick snippets`() {
        val files = linkedMapOf(
            "index.html" to "<html><head></head><body><div id='app'>Hi</div></body></html>",
            "style.css" to "#app { color: lime; }",
            "script.js" to "console.log('FALLBACK_JS');"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue(bundled.contains("color: lime;"))
        assertTrue(bundled.contains("FALLBACK_JS"))
    }

    @Test
    fun `resolveLocalResource serves svg json data uri images html pages and blocks traversal`() {
        val png1x1Base64 = "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII="
        val files = linkedMapOf(
            "index.html" to "<html><body><a href='about.html'>About</a></body></html>",
            "about.html" to "<html><body><h1>About Page</h1></body></html>",
            "assets/logo.svg" to "<svg xmlns='http://www.w3.org/2000/svg'></svg>",
            "data/items.json" to """{"count":2}""",
            "assets/dot.png" to "data:image/png;base64,$png1x1Base64"
        )

        val svg = LivePreviewBundler.resolveLocalResource("https://codecraft.local/assets/logo.svg", files)
        assertNotNull(svg)
        assertEquals("image/svg+xml", svg!!.mimeType)

        val json = LivePreviewBundler.resolveLocalResource("https://codecraft.local/data/items.json", files)
        assertNotNull(json)
        assertEquals("application/json", json!!.mimeType)

        val png = LivePreviewBundler.resolveLocalResource("https://codecraft.local/assets/dot.png", files)
        assertNotNull(png)
        assertEquals("image/png", png!!.mimeType)
        assertNull(png.encoding)
        assertTrue(png.bytes.isNotEmpty())

        val aboutHtml = LivePreviewBundler.resolveLocalResource("https://codecraft.local/about.html", files)
        assertNotNull(aboutHtml)
        assertEquals("text/html", aboutHtml!!.mimeType)
        assertTrue(String(aboutHtml.bytes, Charsets.UTF_8).contains("__apkgod_preview_bridge"))

        assertEquals("about.html", LivePreviewBundler.extractLocalHtmlNavigationTarget("https://codecraft.local/about.html", files))
        assertNull(LivePreviewBundler.extractLocalHtmlNavigationTarget("https://external.example.com/about.html", files))

        // External URLs and traversal attempts must return null
        assertNull(LivePreviewBundler.resolveLocalResource("https://cdn.example.com/assets/logo.svg", files))
        assertNull(LivePreviewBundler.resolveLocalResource("https://codecraft.local/../../etc/passwd", files))
        assertNull(LivePreviewBundler.normalizePath("../../secret.txt"))
    }

    @Test
    fun `injectDiagnostics handles html fragment without body tag`() {
        val fragment = "<div>Price: \$19.99</div>"
        val injected = LivePreviewBridge.injectDiagnostics(fragment)
        assertTrue(injected.contains("Price: \$19.99"))
        assertTrue(injected.contains("__apkgod_preview_bridge"))
        assertTrue(injected.contains("document.body || document.documentElement"))
    }

    @Test
    fun `all preview presets bundle cleanly with diagnostics bridge`() {
        PreviewPresets.all.forEach { preset ->
            val bundled = LivePreviewBundler.bundleWebProject(preset.files)
            val injected = LivePreviewBridge.injectDiagnostics(bundled)
            assertTrue("Preset ${preset.id} missing bridge", injected.contains("__apkgod_preview_bridge"))
            assertTrue("Preset ${preset.id} missing style", injected.contains("<style"))
            assertTrue("Preset ${preset.id} missing script", injected.contains("<script"))
        }
    }

    @Test
    fun `bundleWebProject injects viewport meta and moves deferred head scripts before closing body`() {
        val files = linkedMapOf(
            "index.html" to """
                <!DOCTYPE html>
                <html>
                <head>
                    <title>Calc</title>
                    <link rel="stylesheet" href="style.css">
                    <script src="script.js" defer></script>
                </head>
                <body>
                    <div id="display">0</div>
                </body>
                </html>
            """.trimIndent(),
            "style.css" to "#display { font-size: 24px; }",
            "script.js" to "document.getElementById('display').textContent = '123';"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue(bundled.contains("<meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">"))

        val bodyStartIdx = bundled.indexOf("<body>")
        val scriptIdx = bundled.indexOf("document.getElementById('display')")
        val bodyCloseIdx = bundled.indexOf("</body>")
        assertTrue("Script should appear after <body>", scriptIdx > bodyStartIdx)
        assertTrue("Script should appear before </body>", scriptIdx < bodyCloseIdx)
    }

    @Test
    fun `bundleWebProject resolves subfolder index html and unique basename stylesheet fallback`() {
        val files = linkedMapOf(
            "app/index.html" to """
                <!DOCTYPE html>
                <html>
                <head><link rel="stylesheet" href="/assets/theme.css"></head>
                <body><main id="app">Ready</main><script src="/assets/logic.js"></script></body>
                </html>
            """.trimIndent(),
            "public/theme.css" to "main { color: cyan; }",
            "public/logic.js" to "console.log('BASENAME_OK');"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue(bundled.contains("color: cyan;"))
        assertTrue(bundled.contains("BASENAME_OK"))
    }
}
