package com.example

import com.example.apkgod.data.ApiHttpException
import com.example.apkgod.data.ApkBuilder
import com.example.apkgod.data.HuggingFaceStudioClient
import com.example.apkgod.data.StudioAssetExporter
import com.example.apkgod.data.StudioAssetType
import com.example.apkgod.data.StudioGenerationParams
import com.example.apkgod.data.StudioStylePreset
import com.example.apkgod.data.WorkspaceArchiveEngine
import com.example.apkgod.data.formatByteSize
import com.example.apkgod.data.formatCompactCount
import com.example.apkgod.data.inspectLocalImageModelHeader
import com.example.apkgod.data.isModelLimitOrUnavailableError
import com.example.apkgod.data.sanitizeModelFileName
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Base64
import java.util.zip.ZipInputStream

class StudioAssetEngineTest {

    @Test
    fun `roundToMultipleOf64 and normalized clamp diffusion parameters`() {
        assertEquals(64, StudioGenerationParams.roundToMultipleOf64(10))
        assertEquals(512, StudioGenerationParams.roundToMultipleOf64(500))
        assertEquals(576, StudioGenerationParams.roundToMultipleOf64(560))
        assertEquals(1024, StudioGenerationParams.roundToMultipleOf64(1024))

        val raw = StudioGenerationParams(
            assetType = StudioAssetType.APP_ICON,
            prompt = "  geometric fox emblem  ",
            negativePrompt = "  blurry, text  ",
            stylePreset = StudioStylePreset.CYBER_NEON,
            guidanceScale = 25.0f,
            inferenceSteps = 100,
            width = 100,
            height = 3000,
            strength = 0.05f,
            seed = 42L
        )
        val normalized = raw.normalized()
        assertEquals("geometric fox emblem", normalized.prompt)
        assertEquals("blurry, text", normalized.negativePrompt)
        assertEquals(15.0f, normalized.guidanceScale, 0.001f)
        assertEquals(50, normalized.inferenceSteps)
        assertEquals(256, normalized.width)
        assertEquals(2048, normalized.height)
        assertEquals(0.2f, normalized.strength, 0.001f)
        assertEquals(42L, normalized.seed)
    }

    @Test
    fun `buildFullPrompt combines subject style preset and frame guidance`() {
        val iconPrompt = StudioGenerationParams(
            assetType = StudioAssetType.APP_ICON,
            prompt = "minimal rocket",
            stylePreset = StudioStylePreset.MATERIAL_3D
        ).buildFullPrompt()
        assertTrue(iconPrompt.contains("minimal rocket"))
        assertTrue(iconPrompt.contains(StudioStylePreset.MATERIAL_3D.promptSuffix))
        assertTrue(iconPrompt.contains("square composition"))

        val splashPrompt = StudioGenerationParams(
            assetType = StudioAssetType.SPLASH_SCREEN,
            prompt = "",
            stylePreset = StudioStylePreset.LUXURY_DARK
        ).buildFullPrompt()
        assertTrue(splashPrompt.contains("vertical 9:16 mobile splash screen"))
        assertTrue(splashPrompt.contains(StudioStylePreset.LUXURY_DARK.promptSuffix))
    }

    @Test
    fun `buildSearchUrl encodes queries and clamps limit`() {
        val defaultUrl = HuggingFaceStudioClient.buildSearchUrl("   ", limit = 2)
        assertTrue(defaultUrl.contains("pipeline_tag=text-to-image"))
        assertTrue(defaultUrl.contains("limit=5"))
        assertFalse(defaultUrl.contains("search="))

        val searchUrl = HuggingFaceStudioClient.buildSearchUrl("flux app icon", limit = 99)
        assertTrue(searchUrl.contains("limit=50"))
        assertTrue(searchUrl.contains("search=flux+app+icon"))
    }

    @Test
    fun `buildGenerationPayloadJson emits inputs and normalized parameters`() {
        val json = HuggingFaceStudioClient.buildGenerationPayloadJson(
            StudioGenerationParams(
                assetType = StudioAssetType.APP_ICON,
                prompt = "crystal star",
                negativePrompt = "watermark, blurry",
                guidanceScale = 8.5f,
                inferenceSteps = 28,
                width = 768,
                height = 768,
                seed = 123456L
            )
        )
        assertTrue(json.contains("\"inputs\":"))
        assertTrue(json.contains("crystal star"))
        assertTrue(json.contains("\"negative_prompt\":\"watermark, blurry\""))
        assertTrue(json.contains("\"guidance_scale\":8.5"))
        assertTrue(json.contains("\"num_inference_steps\":28"))
        assertTrue(json.contains("\"width\":768"))
        assertTrue(json.contains("\"height\":768"))
        assertTrue(json.contains("\"seed\":123456"))
    }

    @Test
    fun `parseModelsSearchJson parses Hugging Face models safely`() {
        val payload = """
            [
              {
                "id": "black-forest-labs/FLUX.1-schnell",
                "downloads": 1250000,
                "likes": 4300,
                "gated": true,
                "tags": ["diffusers", "text-to-image"]
              },
              {
                "id": "stabilityai/sdxl-turbo",
                "downloads": 890000,
                "likes": 2100,
                "gated": false
              }
            ]
        """.trimIndent()
        val models = HuggingFaceStudioClient.parseModelsSearchJson(payload)
        assertEquals(2, models.size)
        assertEquals("FLUX.1-schnell", models[0].displayName)
        assertEquals("black-forest-labs", models[0].author)
        assertTrue(models[0].isGated)
        assertEquals("1.3M dl · 4.3k ♥", models[0].formattedStats)
        assertFalse(models[1].isGated)
        assertTrue(HuggingFaceStudioClient.parseModelsSearchJson("not-json").isEmpty())
    }

    @Test
    fun `parseRepoDownloadableFilesJson filters supported weights and sorts by format priority`() {
        val repoJson = """
            {
              "siblings": [
                {"rfilename": "README.md", "size": 4096},
                {"rfilename": "weights/model.safetensors", "size": 2000000},
                {"rfilename": "model.gguf", "size": 5000000},
                {"rfilename": "decoder.onnx", "size": 1500000},
                {"rfilename": "mobile.tflite", "size": 900000}
              ]
            }
        """.trimIndent()
        val files = HuggingFaceStudioClient.parseRepoDownloadableFilesJson("org/repo", repoJson)
        assertEquals(4, files.size)
        assertEquals("model.gguf", files[0].fileName)
        assertEquals("decoder.onnx", files[1].fileName)
        assertEquals("mobile.tflite", files[2].fileName)
        assertEquals("weights/model.safetensors", files[3].fileName)
        assertEquals(
            "https://huggingface.co/org/repo/resolve/main/model.gguf",
            files[0].downloadUrl
        )
    }

    @Test
    fun `inspectLocalImageModelHeader validates GGUF SafeTensors TFLite and ONNX`() {
        assertEquals("Empty file", inspectLocalImageModelHeader(ByteArray(0), "gguf"))

        assertEquals(
            "Valid GGUF header",
            inspectLocalImageModelHeader(byteArrayOf('G'.code.toByte(), 'G'.code.toByte(), 'U'.code.toByte(), 'F'.code.toByte()), "gguf")
        )
        assertEquals(
            "Unrecognized GGUF magic",
            inspectLocalImageModelHeader(byteArrayOf(0, 1, 2, 3), "gguf")
        )

        val validSafeTensors = byteArrayOf(16, 0, 0, 0, 0, 0, 0, 0)
        assertEquals("Valid SafeTensors", inspectLocalImageModelHeader(validSafeTensors, "safetensors"))
        val badSafeTensors = byteArrayOf(0, 0, 0, 0, 0, 0, 0, 0)
        assertEquals("Invalid SafeTensors header", inspectLocalImageModelHeader(badSafeTensors, "safetensors"))

        val tfl3 = byteArrayOf(0, 0, 0, 0, 'T'.code.toByte(), 'F'.code.toByte(), 'L'.code.toByte(), '3'.code.toByte())
        assertEquals("Valid TFLite (TFL3)", inspectLocalImageModelHeader(tfl3, "tflite"))
        assertEquals("TFLite model file", inspectLocalImageModelHeader(byteArrayOf(1, 2, 3, 4), "tflite"))
        assertEquals("ONNX model weights", inspectLocalImageModelHeader(byteArrayOf(1, 2, 3), "onnx"))
    }

    @Test
    fun `formatting and filename sanitization helpers behave safely`() {
        assertEquals("950", formatCompactCount(950))
        assertEquals("1.5k", formatCompactCount(1500))
        assertEquals("2.4M", formatCompactCount(2_400_000))

        assertEquals("0 B", formatByteSize(0))
        assertEquals("512 KB", formatByteSize(512L * 1024L))
        assertEquals("2.5 MB", formatByteSize((2.5 * 1024 * 1024).toLong()))
        assertEquals("1.50 GB", formatByteSize((1.5 * 1024 * 1024 * 1024).toLong()))

        assertEquals("sdxl_turbo.safetensors", sanitizeModelFileName("../weird path/sdxl turbo.safetensors"))
        assertTrue(sanitizeModelFileName("...").endsWith(".safetensors"))
    }

    @Test
    fun `exportAssetToProjectFiles handles web favicon injection and native adaptive icon xml`() {
        val samplePng = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

        val webFiles = mapOf(
            "index.html" to "<!DOCTYPE html><html><head><title>App</title></head><body>Hi</body></html>"
        )
        val updatedWebIcon = StudioAssetExporter.exportAssetToProjectFiles(
            assetType = StudioAssetType.APP_ICON,
            pngBytes = samplePng,
            backgroundHex = "#112233",
            existingFiles = webFiles
        )
        assertTrue(updatedWebIcon["assets/app-icon.png"].orEmpty().startsWith("data:image/png;base64,"))
        assertTrue(updatedWebIcon["index.html"].orEmpty().contains("rel=\"icon\""))
        assertTrue(updatedWebIcon["index.html"].orEmpty().contains("assets/app-icon.png"))

        val updatedWebSplash = StudioAssetExporter.exportAssetToProjectFiles(
            assetType = StudioAssetType.SPLASH_SCREEN,
            pngBytes = samplePng,
            backgroundHex = "#112233",
            existingFiles = webFiles
        )
        assertTrue(updatedWebSplash["assets/splash-screen.png"].orEmpty().startsWith("data:image/png;base64,"))

        val nativeFiles = mapOf(
            "app/build.gradle.kts" to "android {}",
            "app/src/main/AndroidManifest.xml" to "<manifest/>",
            "app/src/main/java/com/demo/MainActivity.kt" to "class MainActivity"
        )
        val updatedNativeIcon = StudioAssetExporter.exportAssetToProjectFiles(
            assetType = StudioAssetType.APP_ICON,
            pngBytes = samplePng,
            backgroundHex = "#102030",
            existingFiles = nativeFiles
        )
        assertTrue(updatedNativeIcon.containsKey("app/src/main/res/drawable/ic_studio_icon.png"))
        assertTrue(updatedNativeIcon["app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"].orEmpty().contains("adaptive-icon"))
        assertTrue(updatedNativeIcon["app/src/main/res/drawable/ic_launcher_background.xml"].orEmpty().contains("#102030"))

        val updatedNativeSplash = StudioAssetExporter.exportAssetToProjectFiles(
            assetType = StudioAssetType.SPLASH_SCREEN,
            pngBytes = samplePng,
            backgroundHex = "invalid",
            existingFiles = nativeFiles
        )
        assertTrue(updatedNativeSplash.containsKey("app/src/main/res/drawable/studio_splash_art.png"))
        assertTrue(updatedNativeSplash["app/src/main/res/drawable/launch_background.xml"].orEmpty().contains("#0F172A"))
    }

    @Test
    fun `OpenAI and Gemini Imagen payloads and base64 parsers work correctly`() {
        val sampleBytes = byteArrayOf(1, 2, 3, 4, 5)
        val b64 = Base64.getEncoder().encodeToString(sampleBytes)

        val openAiPayload = HuggingFaceStudioClient.buildOpenAiPayloadJson(
            "dall-e-3",
            StudioGenerationParams(assetType = StudioAssetType.SPLASH_SCREEN, prompt = "nebula")
        )
        assertTrue(openAiPayload.contains("\"1024x1792\""))
        assertTrue(openAiPayload.contains("\"b64_json\""))

        val parsedOpenAi = HuggingFaceStudioClient.parseOpenAiImageResponseJson(
            """{"data":[{"b64_json":"$b64"}]}"""
        )
        assertNotNull(parsedOpenAi)
        assertArrayEquals(sampleBytes, parsedOpenAi)

        val imagenPayload = HuggingFaceStudioClient.buildGeminiImagenPayloadJson(
            StudioGenerationParams(assetType = StudioAssetType.SPLASH_SCREEN, prompt = "aurora")
        )
        assertTrue(imagenPayload.contains("\"aspectRatio\":\"9:16\""))

        val parsedImagen = HuggingFaceStudioClient.parseGeminiImagenResponseJson(
            """{"predictions":[{"bytesBase64Encoded":"$b64"}]}"""
        )
        assertNotNull(parsedImagen)
        assertArrayEquals(sampleBytes, parsedImagen)
    }

    @Test
    fun `workspace ZIP and APK project ZIP decode Studio PNG data URIs into binary files`() {
        val pngMagic = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
        val dataUri = "data:image/png;base64," + Base64.getEncoder().encodeToString(pngMagic)

        assertArrayEquals(pngMagic, StudioAssetExporter.decodeDataUriIfImage("assets/app-icon.png", dataUri))
        assertNull(StudioAssetExporter.decodeDataUriIfImage("index.html", dataUri))
        assertNull(StudioAssetExporter.decodeDataUriIfImage("assets/app-icon.png", "plain text"))

        val webFiles = mapOf(
            "index.html" to "<html><head><title>Demo</title></head><body>Hi</body></html>",
            "assets/app-icon.png" to dataUri,
            "assets/splash-screen.png" to dataUri
        )

        val rawZip = WorkspaceArchiveEngine.buildWorkspaceZip(webFiles, includeRootFolder = false)
        val extracted = mutableMapOf<String, ByteArray>()
        ZipInputStream(rawZip.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                extracted[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertArrayEquals(pngMagic, extracted["assets/app-icon.png"])
        assertArrayEquals(pngMagic, extracted["assets/splash-screen.png"])

        val apkZip = ApkBuilder.buildAndroidProjectZip(webFiles, appTitle = "Demo")
        val apkEntries = mutableMapOf<String, ByteArray>()
        ZipInputStream(apkZip.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                apkEntries[entry.name] = zis.readBytes()
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        assertArrayEquals(pngMagic, apkEntries["app/src/main/assets/assets/app-icon.png"])
        assertArrayEquals(pngMagic, apkEntries["app/src/main/res/drawable/ic_studio_icon.png"])
        assertArrayEquals(pngMagic, apkEntries["app/src/main/res/drawable/studio_splash_art.png"])
        assertTrue(apkEntries.containsKey("app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"))
        assertTrue(apkEntries.containsKey("app/src/main/res/drawable/launch_background.xml"))
    }

    @Test
    fun `isModelLimitOrUnavailableError handles transient gateway errors without failing over auth errors`() {
        assertTrue(ApiHttpException(429, "Too many requests").isModelLimitOrUnavailableError())
        assertTrue(ApiHttpException(502, "Bad gateway").isModelLimitOrUnavailableError())
        assertTrue(ApiHttpException(504, "Gateway timeout").isModelLimitOrUnavailableError())
        assertTrue(RuntimeException("Model is under high demand right now").isModelLimitOrUnavailableError())
        assertFalse(ApiHttpException(401, "Unauthorized").isModelLimitOrUnavailableError())
        assertFalse(ApiHttpException(403, "Forbidden").isModelLimitOrUnavailableError())
    }
}
