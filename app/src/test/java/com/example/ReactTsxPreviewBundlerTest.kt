package com.example

import com.example.apkgod.data.LivePreviewBundler
import com.example.apkgod.data.ReactTsxPreviewBundler
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReactTsxPreviewBundlerTest {

    @Test
    fun `requiresTsxTranspilation distinguishes React TSX workspaces from plain HTML`() {
        val plainWeb = mapOf(
            "index.html" to "<html><body><h1>Hello</h1></body></html>",
            "app.js" to "console.log('plain');"
        )
        assertFalse(ReactTsxPreviewBundler.requiresTsxTranspilation(plainWeb))

        val reactWorkspace = mapOf(
            "index.html" to "<html><body><div id='root'></div><script type='module' src='/src/main.tsx'></script></body></html>",
            "src/main.tsx" to "import App from './App'; console.log(App);"
        )
        assertTrue(ReactTsxPreviewBundler.requiresTsxTranspilation(reactWorkspace))
    }

    @Test
    fun `detectEntryModule prioritizes HTML script src then standard entry files`() {
        val filesWithScriptSrc = mapOf(
            "index.html" to "<html><body><script type=\"module\" src=\"/index.tsx\"></script></body></html>",
            "index.tsx" to "export default function App() { return <div />; }",
            "src/App.tsx" to "export default function Inner() { return <div />; }"
        )
        assertEquals(
            "index.tsx",
            ReactTsxPreviewBundler.detectEntryModule(filesWithScriptSrc, filesWithScriptSrc["index.html"]!!)
        )

        val fallbackFiles = mapOf(
            "index.html" to "<html><body><div id='root'></div></body></html>",
            "src/main.tsx" to "import './App';",
            "src/App.tsx" to "export default function App() { return <div />; }"
        )
        assertEquals(
            "src/main.tsx",
            ReactTsxPreviewBundler.detectEntryModule(fallbackFiles, fallbackFiles["index.html"]!!)
        )
    }

    @Test
    fun `bundleWebProject compiles AI Studio React TSX Tailwind app into WebView bootstrap`() {
        val files = linkedMapOf(
            "package.json" to """
                {
                  "name": "ai-studio-demo",
                  "dependencies": {
                    "react": "^19.0.0",
                    "react-dom": "^19.0.0",
                    "lucide-react": "^0.460.0"
                  }
                }
            """.trimIndent(),
            "index.html" to """
                <!DOCTYPE html>
                <html>
                  <head><title>AI Studio Demo</title></head>
                  <body>
                    <script type="module" src="/src/main.tsx"></script>
                  </body>
                </html>
            """.trimIndent(),
            "src/main.tsx" to """
                import React from 'react';
                import { createRoot } from 'react-dom/client';
                import App from './App';
                createRoot(document.getElementById('root')!).render(<App />);
            """.trimIndent(),
            "src/App.tsx" to """
                import { Sparkles } from 'lucide-react';
                export default function App() {
                  return <div className="p-4 text-sky-400"><Sparkles /> Hello </script></div>;
                }
            """.trimIndent(),
            "src/index.css" to "@tailwind base;\nbody { background: #0f172a; }"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)

        // Raw .tsx script tag stripped, root mount ensured, Tailwind + importmap + VFS injected
        assertFalse(bundled.contains("<script type=\"module\" src=\"/src/main.tsx\"></script>"))
        assertTrue(bundled.contains("<div id=\"root\"></div>"))
        assertTrue(bundled.contains("cdn.tailwindcss.com"))
        assertTrue(bundled.contains("<script type=\"importmap\">"))
        assertTrue(bundled.contains("https://esm.sh/react@19.0.0"))
        assertTrue(bundled.contains("https://esm.sh/lucide-react@0.460.0?deps=react@19.0.0"))
        assertTrue(bundled.contains("__apkgod_vfs_bundle"))
        assertTrue(bundled.contains("babel.min.js"))
        // Closing </script> literal in TSX payload escaped cleanly
        assertFalse(bundled.contains("Hello </script>"))
    }

    @Test
    fun `bundleWebProject merges existing AI Studio importmap into single head importmap and normalizes semver ranges`() {
        val files = linkedMapOf(
            "package.json" to """
                {
                  "dependencies": {
                    "react": ">=19.0.0",
                    "react-dom": "^19.0.0",
                    "framer-motion": "^11.0.0 || ^12.0.0",
                    "custom-local": "workspace:*"
                  }
                }
            """.trimIndent(),
            "index.html" to """
                <!DOCTYPE html>
                <html>
                  <head>
                    <title>AI Studio Export</title>
                    <script type="importmap">
                    {
                      "imports": {
                        "@google/genai": "https://esm.sh/@google/genai@^1.0.0",
                        "react": "https://esm.sh/react@19.1.0"
                      }
                    }
                    </script>
                  </head>
                  <body>
                    <div id="root"></div>
                    <script type="module" src="/src/main.tsx"></script>
                  </body>
                </html>
            """.trimIndent(),
            "src/main.tsx" to """
                import App from '@/App';
                export default App;
            """.trimIndent(),
            "src/App.tsx" to """
                export default function App() { return <main>Hi</main>; }
            """.trimIndent(),
            "src/index.css" to "@import \"tailwindcss\";\nbody { color: white; }"
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)

        val importMapCount = Regex("<script\\s+type=\"importmap\">", RegexOption.IGNORE_CASE)
            .findAll(bundled)
            .count()
        assertEquals(1, importMapCount)

        val importMapIdx = bundled.indexOf("<script type=\"importmap\">")
        val headCloseIdx = bundled.indexOf("</head>", ignoreCase = true)
        assertTrue(importMapIdx in 0 until headCloseIdx)

        assertTrue(bundled.contains("\"@google/genai\": \"https://esm.sh/@google/genai@^1.0.0\""))
        assertTrue(bundled.contains("\"react\": \"https://esm.sh/react@19.1.0\""))
        assertTrue(bundled.contains("\"framer-motion\": \"https://esm.sh/framer-motion@11.0.0\""))
        assertTrue(bundled.contains("\"custom-local\": \"https://esm.sh/custom-local\""))
        assertTrue(bundled.contains("candidates.push(cleanPath(\"src/\" + trimmed))"))
        assertTrue(bundled.contains("tailwindcss"))
    }

    @Test
    fun `bundleWebProject handles subfolder React apps and injects named export and timeout fallbacks`() {
        val files = linkedMapOf(
            "web-app/index.html" to """
                <!DOCTYPE html>
                <html><body><div id="app"></div><script type="module" src="./src/main.tsx"></script></body></html>
            """.trimIndent(),
            "web-app/src/main.tsx" to """
                export { App } from './App';
            """.trimIndent(),
            "web-app/src/App.tsx" to """
                export function App() { return <div>Subfolder Ready</div>; }
            """.trimIndent()
        )

        val bundled = LivePreviewBundler.bundleWebProject(files)
        assertTrue(bundled.contains("var ENTRY = \"web-app/src/main.tsx\""))
        assertTrue(bundled.contains("var FALLBACK_APP = \"web-app/src/App.tsx\""))
        assertTrue(bundled.contains("var BASE_DIR = \"web-app\""))
        assertTrue(bundled.contains("pickExportedComponent"))
        assertTrue(bundled.contains("document.getElementById(\"app\")"))
        assertTrue(bundled.contains("reactMod.createElement"))
        assertTrue(bundled.contains("Timed out loading "))
    }
}
