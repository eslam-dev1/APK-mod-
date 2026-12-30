package com.example.apkgod.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException

object StudioAssetExporter {

    private const val LOCAL_MODELS_FOLDER = "studio_models"
    private const val GALLERY_FOLDER = "studio_gallery"
    private const val GALLERY_INDEX_FILE = "gallery_index.json"

    fun getLocalModelsDir(context: Context): File =
        File(context.filesDir, LOCAL_MODELS_FOLDER).apply { if (!exists()) mkdirs() }

    fun getGalleryDir(context: Context): File =
        File(context.filesDir, GALLERY_FOLDER).apply { if (!exists()) mkdirs() }

    fun listLocalModels(context: Context): List<StudioLocalModel> {
        val dir = getLocalModelsDir(context)
        val files = dir.listFiles { f -> f.isFile && !f.name.endsWith(".part") }?.toList().orEmpty()
        return files.map { file ->
            val ext = file.name.substringAfterLast('.', "").lowercase()
            val headerBytes = readHeaderBytes(file, 64)
            StudioLocalModel(
                id = file.absolutePath,
                name = file.name,
                filePath = file.absolutePath,
                extension = ext,
                sizeBytes = file.length(),
                formattedSize = formatByteSize(file.length()),
                headerStatus = inspectLocalImageModelHeader(headerBytes, ext)
            )
        }.sortedByDescending { it.sizeBytes }
    }

    suspend fun importModelFromUri(context: Context, uri: Uri): Result<StudioLocalModel> =
        withContext(Dispatchers.IO) {
            runCatching {
                var displayName = "imported_image_model_${System.currentTimeMillis()}.safetensors"
                context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx != -1 && cursor.moveToFirst()) {
                        cursor.getString(nameIdx)?.takeIf { it.isNotBlank() }?.let { displayName = it }
                    }
                }
                val safeName = sanitizeModelFileName(displayName)
                val targetFile = File(getLocalModelsDir(context), safeName)
                context.contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            output.write(buffer, 0, read)
                        }
                        output.flush()
                    }
                } ?: throw IOException("Unable to read selected file from phone storage.")

                val ext = targetFile.name.substringAfterLast('.', "").lowercase()
                val headerBytes = readHeaderBytes(targetFile, 64)
                StudioLocalModel(
                    id = targetFile.absolutePath,
                    name = targetFile.name,
                    filePath = targetFile.absolutePath,
                    extension = ext,
                    sizeBytes = targetFile.length(),
                    formattedSize = formatByteSize(targetFile.length()),
                    headerStatus = inspectLocalImageModelHeader(headerBytes, ext)
                )
            }
        }

    fun deleteLocalModel(model: StudioLocalModel): Boolean {
        return runCatching { File(model.filePath).delete() }.getOrDefault(false)
    }

    suspend fun saveImageToGallery(
        context: Context,
        pngBytes: ByteArray,
        assetType: StudioAssetType,
        prompt: String,
        modelLabel: String,
        width: Int,
        height: Int,
        providerId: String = StudioCloudProvider.HUGGING_FACE.id,
        stylePresetId: String = StudioStylePreset.GRADIENT_VECTOR.id,
        seed: Long? = null
    ): StudioGalleryItem = withContext(Dispatchers.IO) {
        val id = "${assetType.id}_${System.currentTimeMillis()}"
        val file = File(getGalleryDir(context), "$id.png")
        file.writeBytes(pngBytes)

        val item = StudioGalleryItem(
            id = id,
            filePath = file.absolutePath,
            assetType = assetType,
            prompt = prompt.trim().take(200),
            modelLabel = modelLabel,
            createdAtMs = System.currentTimeMillis(),
            width = width,
            height = height,
            providerId = providerId,
            stylePresetId = stylePresetId,
            seed = seed
        )
        val updated = (listOf(item) + loadGalleryItems(context)).take(40)
        persistGalleryIndex(context, updated)
        item
    }

    fun loadGalleryItems(context: Context): List<StudioGalleryItem> {
        val indexFile = File(getGalleryDir(context), GALLERY_INDEX_FILE)
        if (!indexFile.exists()) return emptyList()
        return runCatching {
            val arr = AppJson.parseToJsonElement(indexFile.readText()) as? JsonArray ?: return emptyList()
            arr.mapNotNull { elem ->
                val obj = elem.jsonObject
                val path = obj["filePath"]?.jsonPrimitive?.content.orEmpty()
                if (path.isBlank() || !File(path).exists()) return@mapNotNull null
                val typeId = obj["assetType"]?.jsonPrimitive?.content
                StudioGalleryItem(
                    id = obj["id"]?.jsonPrimitive?.content.orEmpty(),
                    filePath = path,
                    assetType = StudioAssetType.entries.firstOrNull { it.id == typeId } ?: StudioAssetType.APP_ICON,
                    prompt = obj["prompt"]?.jsonPrimitive?.content.orEmpty(),
                    modelLabel = obj["modelLabel"]?.jsonPrimitive?.content.orEmpty(),
                    createdAtMs = obj["createdAtMs"]?.jsonPrimitive?.longOrNull ?: 0L,
                    width = obj["width"]?.jsonPrimitive?.intOrNull ?: 1024,
                    height = obj["height"]?.jsonPrimitive?.intOrNull ?: 1024,
                    providerId = obj["providerId"]?.jsonPrimitive?.content ?: StudioCloudProvider.HUGGING_FACE.id,
                    stylePresetId = obj["stylePresetId"]?.jsonPrimitive?.content ?: StudioStylePreset.GRADIENT_VECTOR.id,
                    seed = obj["seed"]?.jsonPrimitive?.longOrNull
                )
            }
        }.getOrDefault(emptyList())
    }

    fun deleteGalleryItem(context: Context, item: StudioGalleryItem): List<StudioGalleryItem> {
        runCatching { File(item.filePath).delete() }
        val remaining = loadGalleryItems(context).filterNot { it.id == item.id }
        persistGalleryIndex(context, remaining)
        return remaining
    }

    fun decodeBitmap(bytes: ByteArray): Bitmap? =
        runCatching { BitmapFactory.decodeByteArray(bytes, 0, bytes.size) }.getOrNull()

    fun normalizeToPngBytes(rawBytes: ByteArray): ByteArray {
        val bitmap = decodeBitmap(rawBytes) ?: return rawBytes
        return try {
            ByteArrayOutputStream().use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } catch (_: OutOfMemoryError) {
            rawBytes
        } finally {
            if (!bitmap.isRecycled) bitmap.recycle()
        }
    }

    /**
     * Composites adaptive-icon background (solid or linear gradient) + foreground scaling,
     * or splash screen title/subtitle overlay onto the raw image bytes.
     */
    fun compositeStudioAssetPng(
        rawBytes: ByteArray,
        params: StudioGenerationParams
    ): ByteArray {
        val source = decodeBitmap(rawBytes) ?: return rawBytes
        val outW = if (params.assetType == StudioAssetType.APP_ICON) 1024 else 1080
        val outH = if (params.assetType == StudioAssetType.APP_ICON) 1024 else 1920
        var bitmap: Bitmap? = null
        return try {
            val target = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            bitmap = target
            val canvas = android.graphics.Canvas(target)

            val bgStart = parseHexColorInt(params.backgroundHex, 0xFF0F172A.toInt())
            val bgEnd = parseHexColorInt(params.backgroundHexEnd, 0xFF312E81.toInt())
            val bgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
            if (params.useGradientBackground) {
                bgPaint.shader = android.graphics.LinearGradient(
                    0f, 0f, outW.toFloat(), outH.toFloat(),
                    bgStart, bgEnd, android.graphics.Shader.TileMode.CLAMP
                )
            } else {
                bgPaint.color = bgStart
            }
            canvas.drawRect(0f, 0f, outW.toFloat(), outH.toFloat(), bgPaint)

            val fgPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            if (params.assetType == StudioAssetType.APP_ICON) {
                val scale = params.foregroundScale.coerceIn(0.5f, 1.0f)
                val targetSize = (outW * scale).toInt()
                val left = (outW - targetSize) / 2
                val top = (outH - targetSize) / 2
                val srcRect = android.graphics.Rect(0, 0, source.width, source.height)
                val dstRect = android.graphics.Rect(left, top, left + targetSize, top + targetSize)
                canvas.drawBitmap(source, srcRect, dstRect, fgPaint)
            } else {
                val srcRatio = source.width.toFloat() / source.height.coerceAtLeast(1).toFloat()
                val dstRatio = outW.toFloat() / outH.toFloat()
                val srcRect = if (srcRatio > dstRatio) {
                    val cropW = (source.height * dstRatio).toInt().coerceIn(1, source.width)
                    val x = (source.width - cropW) / 2
                    android.graphics.Rect(x, 0, x + cropW, source.height)
                } else {
                    val cropH = (source.width / dstRatio).toInt().coerceIn(1, source.height)
                    val y = (source.height - cropH) / 2
                    android.graphics.Rect(0, y, source.width, y + cropH)
                }
                val dstRect = android.graphics.Rect(0, 0, outW, outH)
                canvas.drawBitmap(source, srcRect, dstRect, fgPaint)

                if (params.overlayTitle.isNotBlank() || params.overlaySubtitle.isNotBlank()) {
                    val scrimPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                        shader = android.graphics.LinearGradient(
                            0f, outH * 0.55f, 0f, outH.toFloat(),
                            0x00000000, 0xCC000000.toInt(),
                            android.graphics.Shader.TileMode.CLAMP
                        )
                    }
                    canvas.drawRect(0f, outH * 0.55f, outW.toFloat(), outH.toFloat(), scrimPaint)

                    if (params.overlayTitle.isNotBlank()) {
                        val titlePaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = 0xFFFFFFFF.toInt()
                            textSize = 92f
                            textAlign = android.graphics.Paint.Align.CENTER
                            typeface = android.graphics.Typeface.create(android.graphics.Typeface.DEFAULT, android.graphics.Typeface.BOLD)
                            setShadowLayer(12f, 0f, 4f, 0x99000000.toInt())
                        }
                        canvas.drawText(params.overlayTitle.trim(), outW / 2f, outH * 0.78f, titlePaint)
                    }
                    if (params.overlaySubtitle.isNotBlank()) {
                        val subPaint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
                            color = 0xFFE2E8F0.toInt()
                            textSize = 44f
                            textAlign = android.graphics.Paint.Align.CENTER
                            setShadowLayer(8f, 0f, 2f, 0x99000000.toInt())
                        }
                        canvas.drawText(params.overlaySubtitle.trim(), outW / 2f, outH * 0.835f, subPaint)
                    }
                }
            }

            ByteArrayOutputStream().use { out ->
                target.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.toByteArray()
            }
        } catch (_: OutOfMemoryError) {
            rawBytes
        } finally {
            bitmap?.let { if (!it.isRecycled) it.recycle() }
            if (!source.isRecycled) source.recycle()
        }
    }

    private fun parseHexColorInt(hex: String, fallback: Int): Int {
        val cleaned = hex.trim().removePrefix("#")
        return runCatching {
            when (cleaned.length) {
                6 -> (0xFF000000L or cleaned.toLong(16)).toInt()
                8 -> cleaned.toLong(16).toInt()
                else -> fallback
            }
        }.getOrDefault(fallback)
    }

    /**
     * Exports a generated icon or splash image into the active project's files map.
     * Supports both Web App projects (assets/app-icon.png and splash-screen.png as data URI + HTML favicon) and
     * Native Android projects (drawable XML wrappers + base64 PNG asset).
     */
    fun exportAssetToProjectFiles(
        assetType: StudioAssetType,
        pngBytes: ByteArray,
        backgroundHex: String,
        existingFiles: Map<String, String>
    ): Map<String, String> {
        val updated = existingFiles.toMutableMap()
        val isNative = ApkBuilder.isNativeAndroidProject(existingFiles)
        val b64 = encodeBase64Safely(pngBytes)
        val dataUri = "data:image/png;base64,$b64"
        val safeBg = if (backgroundHex.startsWith("#") && (backgroundHex.length == 7 || backgroundHex.length == 9)) {
            backgroundHex
        } else {
            "#0F172A"
        }

        if (isNative) {
            when (assetType) {
                StudioAssetType.APP_ICON -> {
                    updated["app/src/main/res/drawable/ic_studio_icon.png"] = dataUri
                    updated["app/src/main/res/drawable/ic_launcher_background.xml"] =
                        AppIconGeneratorEngine.generateBackgroundXml(safeBg)
                    val adaptiveIconXml = """
                        <?xml version="1.0" encoding="utf-8"?>
                        <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                            <background android:drawable="@drawable/ic_launcher_background" />
                            <foreground android:drawable="@drawable/ic_studio_icon" />
                        </adaptive-icon>
                    """.trimIndent()
                    updated["app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"] = adaptiveIconXml
                    updated["app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml"] = adaptiveIconXml
                }
                StudioAssetType.SPLASH_SCREEN -> {
                    updated["app/src/main/res/drawable/studio_splash_art.png"] = dataUri
                    updated["app/src/main/res/drawable/launch_background.xml"] = """
                        <?xml version="1.0" encoding="utf-8"?>
                        <layer-list xmlns:android="http://schemas.android.com/apk/res/android">
                            <item>
                                <color android:color="$safeBg" />
                            </item>
                            <item>
                                <bitmap
                                    android:gravity="center"
                                    android:src="@drawable/studio_splash_art" />
                            </item>
                        </layer-list>
                    """.trimIndent()
                }
            }
        } else {
            when (assetType) {
                StudioAssetType.APP_ICON -> {
                    updated["assets/app-icon.png"] = dataUri
                    val htmlKey = updated.keys.firstOrNull { it.equals("index.html", ignoreCase = true) }
                    if (htmlKey != null) {
                        val html = updated[htmlKey].orEmpty()
                        if (!html.contains("assets/app-icon.png")) {
                            updated[htmlKey] = LivePreviewBundler.insertBeforeTagLiteral(
                                html = html,
                                tagRegex = "</head\\s*>".toRegex(RegexOption.IGNORE_CASE),
                                snippet = "<link rel=\"icon\" type=\"image/png\" href=\"assets/app-icon.png\">",
                                appendIfMissing = false
                            )
                        }
                    }
                }
                StudioAssetType.SPLASH_SCREEN -> {
                    updated["assets/splash-screen.png"] = dataUri
                }
            }
        }
        return updated
    }

    private fun readHeaderBytes(file: File, maxBytes: Int): ByteArray = runCatching {
        FileInputStream(file).use { input ->
            val buf = ByteArray(maxBytes)
            val n = input.read(buf)
            if (n <= 0) ByteArray(0) else buf.copyOf(n)
        }
    }.getOrDefault(ByteArray(0))

    private fun persistGalleryIndex(context: Context, items: List<StudioGalleryItem>) {
        runCatching {
            val json = buildJsonArray {
                items.forEach { item ->
                    add(buildJsonObject {
                        put("id", item.id)
                        put("filePath", item.filePath)
                        put("assetType", item.assetType.id)
                        put("prompt", item.prompt)
                        put("modelLabel", item.modelLabel)
                        put("createdAtMs", item.createdAtMs)
                        put("width", item.width)
                        put("height", item.height)
                        put("providerId", item.providerId)
                        put("stylePresetId", item.stylePresetId)
                        item.seed?.let { put("seed", it) }
                    })
                }
            }.toString()
            File(getGalleryDir(context), GALLERY_INDEX_FILE).writeText(json)
        }
    }

    /**
     * Decodes a `data:image/...;base64,...` string into raw binary image bytes for ZIP/APK packaging.
     * Returns null for non-image files or plain text contents.
     */
    fun decodeDataUriIfImage(path: String, content: String): ByteArray? {
        val lowerPath = path.lowercase()
        val isImageExt = lowerPath.endsWith(".png") ||
            lowerPath.endsWith(".jpg") ||
            lowerPath.endsWith(".jpeg") ||
            lowerPath.endsWith(".webp")
        if (!isImageExt) return null
        val trimmed = content.trim()
        if (!trimmed.startsWith("data:image/", ignoreCase = true)) return null
        val commaIdx = trimmed.indexOf(',')
        if (commaIdx == -1 || !trimmed.substring(0, commaIdx).contains(";base64", ignoreCase = true)) return null
        val b64 = trimmed.substring(commaIdx + 1)
        return decodeBase64Safely(b64)
    }

    internal fun decodeBase64Safely(b64: String): ByteArray? {
        val cleaned = b64.trim()
        if (cleaned.isEmpty()) return null
        return runCatching { Base64.decode(cleaned, Base64.DEFAULT) }.getOrNull()
            ?: runCatching { java.util.Base64.getDecoder().decode(cleaned.replace(Regex("\\s+"), "")) }.getOrNull()
    }

    private fun encodeBase64Safely(bytes: ByteArray): String {
        return runCatching { Base64.encodeToString(bytes, Base64.NO_WRAP) }.getOrNull()
            ?: java.util.Base64.getEncoder().encodeToString(bytes)
    }
}
