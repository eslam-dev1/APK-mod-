package com.example

import com.example.apkgod.data.ComponentLabConfig
import com.example.apkgod.data.ComponentLabExporter
import com.example.apkgod.data.HtmlPreviewNode
import com.example.apkgod.data.HtmlPreviewParser
import com.example.apkgod.data.LabComponentCategory
import com.example.apkgod.data.LivePreviewBridge
import com.example.apkgod.data.PreviewPresets
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LivePreviewEngineTest {

    @Test
    fun `injectDiagnostics embeds error and inspector bridge before body close`() {
        val raw = "<!DOCTYPE html><html><body><h1>Hi</h1></body></html>"
        val injected = LivePreviewBridge.injectDiagnostics(raw)

        assertTrue(injected.contains("__apkgod_preview_bridge"))
        assertTrue(injected.contains("__apkgodInspector"))
        assertTrue(injected.contains("__apkgodRunAudit"))
        assertTrue(injected.indexOf("__apkgod_preview_bridge") < injected.indexOf("</body>"))
        assertEquals(injected, LivePreviewBridge.injectDiagnostics(injected))
    }

    @Test
    fun `parseInspectedNode parses valid bridge json`() {
        val json = """
            {"tag":"button","id":"submitBtn","classes":"btn primary","widthPx":240,"heightPx":48,"textSnippet":"Submit"}
        """.trimIndent()
        val parsed = LivePreviewBridge.parseInspectedNode(json)
        assertNotNull(parsed)
        assertEquals("<button#submitBtn.btn.primary>", parsed!!.formattedSelector())
        assertEquals(240, parsed.widthPx)
        assertEquals(48, parsed.heightPx)
    }

    @Test
    fun `auditComponent flags empty label and disabled state`() {
        val config = ComponentLabConfig(
            label = "",
            enabled = false
        )
        val checks = ComponentLabExporter.auditComponent(config)
        val labelCheck = checks.first { it.name == "Accessible Label" }
        val stateCheck = checks.first { it.name == "Interactive State" }
        assertFalse(labelCheck.passed)
        assertFalse(stateCheck.passed)
    }

    @Test
    fun `exportToWebProject creates self contained html css js bundle`() {
        val config = ComponentLabConfig(
            category = LabComponentCategory.BUTTONS,
            label = "Deploy Now",
            cornerRadiusDp = 16
        )
        val files = ComponentLabExporter.exportToWebProject(config)
        assertTrue(files.containsKey("index.html"))
        assertTrue(files.containsKey("style.css"))
        assertTrue(files.containsKey("script.js"))
        assertTrue(files["index.html"]!!.contains("Deploy Now"))
        assertTrue(files["style.css"]!!.contains("border-radius: 16px"))
        assertTrue(files["script.js"]!!.contains("handleLabTap"))
    }

    @Test
    fun `presets contain valid multi-file projects`() {
        assertTrue(PreviewPresets.all.size >= 3)
        PreviewPresets.all.forEach { preset ->
            assertTrue(preset.files.containsKey("index.html"))
            assertTrue(preset.files.containsKey("style.css"))
            assertTrue(preset.files.containsKey("script.js"))
        }
    }

    @Test
    fun `htmlPreviewParser extracts interactive nodes and audit summary`() {
        val html = PreviewPresets.all.first().files["index.html"]!!
        val doc = HtmlPreviewParser.parse(html)
        assertEquals("UI Kit Showcase", doc.title)
        assertTrue(doc.buttonCount >= 4)
        assertTrue(doc.inputCount >= 2)
        assertTrue(doc.nodes.any { it is HtmlPreviewNode.SwitchItem })
        assertTrue(doc.nodes.any { it is HtmlPreviewNode.SliderItem })

        val audit = HtmlPreviewParser.formatAuditLog(doc)
        assertTrue(audit.contains("interactive=${doc.buttonCount}"))
        assertTrue(
            HtmlPreviewParser.evaluateNativeExpression(doc, "document.title", 360, 680)
                .contains("WebView", ignoreCase = true)
        )
    }

    @Test
    fun `isEmulatorBuild detects cuttlefish and sdk emulators without flagging physical devices`() {
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "vsoc_x86_64",
                fingerprint = "google/aosp_cf_x86_64_phone/vsoc_x86_64:14",
                hardware = "cutf_cvm",
                model = "Cuttlefish x86_64 phone",
                manufacturer = "Google",
                product = "aosp_cf_x86_64_phone",
                board = "vsoc_x86_64"
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "emu64x",
                fingerprint = "google/sdk_gphone64_x86_64/emu64x:15",
                hardware = "ranchu",
                model = "sdk_gphone64_x86_64",
                manufacturer = "Google",
                product = "sdk_gphone64_x86_64",
                board = "goldfish_x86_64"
            )
        )
        assertFalse(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "shiba",
                fingerprint = "google/shiba/shiba:15/AP3A",
                hardware = "shiba",
                model = "Pixel 8",
                manufacturer = "Google",
                product = "shiba",
                board = "shiba",
                bootloader = "ripcurrent-15.1",
                host = "r-1234",
                supportedAbis = arrayOf("arm64-v8a")
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "shiba",
                fingerprint = "google/shiba/shiba:15/AP3A",
                hardware = "shiba",
                model = "Pixel 8",
                manufacturer = "Google",
                product = "shiba",
                board = "shiba",
                bootloader = "ripcurrent-15.1",
                host = "r-1234",
                supportedAbis = arrayOf("arm64-v8a"),
                vulkanProp = "pastel"
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "cloud_phone",
                fingerprint = "google/cloud_phone/cloud_phone:15",
                hardware = "crosvm",
                model = "Virtual Phone",
                manufacturer = "Google",
                product = "cloud_phone",
                board = "crosvm",
                bootloader = "crosvm-1",
                supportedAbis = arrayOf("x86_64", "arm64-v8a")
            )
        )
        assertFalse(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "brya",
                fingerprint = "google/brya/brya:13",
                hardware = "brya",
                model = "Chromebook",
                manufacturer = "Google",
                product = "brya",
                board = "brya",
                bootloader = "Google_Brya",
                supportedAbis = arrayOf("x86_64", "x86"),
                isChromeOs = true
            )
        )
    }

    @Test
    fun `isEmulatorBuild detects arm64 cloud and sensor-based emulators without false positives`() {
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "Android",
                device = "emu64a",
                fingerprint = "Android/sdk_phone64_arm64/emu64a:15",
                hardware = "ranchu",
                model = "sdk_phone64_arm64",
                manufacturer = "Google",
                product = "sdk_phone64_arm64",
                board = "arm64",
                supportedAbis = arrayOf("arm64-v8a")
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "redroid",
                device = "redroid_arm64",
                fingerprint = "redroid/redroid_arm64/redroid_arm64:14",
                hardware = "redroid",
                model = "redroid14_arm64",
                manufacturer = "unknown",
                product = "redroid_arm64",
                board = "redroid",
                supportedAbis = arrayOf("arm64-v8a")
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "shiba",
                fingerprint = "google/shiba/shiba:15/AP3A",
                hardware = "shiba",
                model = "Pixel 8",
                manufacturer = "Google",
                product = "shiba",
                board = "shiba",
                bootloader = "ripcurrent-15.1",
                supportedAbis = arrayOf("arm64-v8a"),
                hasEmulatorSensors = true
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "shiba",
                fingerprint = "google/shiba/shiba:15/AP3A",
                hardware = "shiba",
                model = "Pixel 8",
                manufacturer = "Google",
                product = "shiba",
                board = "shiba",
                bootloader = "ripcurrent-15.1",
                supportedAbis = arrayOf("arm64-v8a"),
                grallocProp = "minigbm"
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "shiba",
                fingerprint = "google/shiba/shiba:15/AP3A",
                hardware = "shiba",
                model = "Pixel 8",
                manufacturer = "Google",
                product = "shiba",
                board = "shiba",
                bootloader = "ripcurrent-15.1",
                supportedAbis = arrayOf("arm64-v8a"),
                isUserTestHarness = true
            )
        )
        assertTrue(
            com.example.apkgod.ui.isEmulatorBuild(
                brand = "google",
                device = "shiba",
                fingerprint = "google/shiba/shiba:15/AP3A",
                hardware = "shiba",
                model = "Pixel 8",
                manufacturer = "Google",
                product = "shiba",
                board = "shiba",
                bootloader = "ripcurrent-15.1",
                supportedAbis = arrayOf("arm64-v8a"),
                socManufacturer = "QEMU"
            )
        )
    }

    @Test
    fun `htmlPreviewParser sanitizes non-finite and inverted slider bounds without throwing`() {
        val html = """
            <html><body>
                <input type="range" id="badNan" min="NaN" max="Infinity" value="NaN">
                <input type="range" id="inverted" min="80" max="20" value="500">
            </body></html>
        """.trimIndent()
        val doc = HtmlPreviewParser.parse(html)
        val sliders = doc.nodes.filterIsInstance<HtmlPreviewNode.SliderItem>()
        assertEquals(2, sliders.size)
        sliders.forEach { slider ->
            assertTrue(slider.min.isFinite())
            assertTrue(slider.max.isFinite())
            assertTrue(slider.initialValue.isFinite())
            assertTrue(slider.max > slider.min)
            assertTrue(slider.initialValue in slider.min..slider.max)
        }
    }
}
