package com.example.apkgod.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.put
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URLEncoder

private val Context.studioDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "apkgod_studio_prefs"
)

data class StudioPersistedState(
    val aiMode: StudioAiMode = StudioAiMode.CLOUD_HF,
    val cloudProvider: StudioCloudProvider = StudioCloudProvider.HUGGING_FACE,
    val selectedHfModelId: String = StudioPresets.RECOMMENDED_HF_MODELS.first().id,
    val openAiImageModel: String = StudioCloudProvider.OPENAI_IMAGES.defaultModel,
    val geminiImageModel: String = StudioCloudProvider.GEMINI_IMAGEN.defaultModel,
    val selectedLocalModelPath: String = "",
    val hfToken: String = "",
    val openAiKeyOverride: String = "",
    val geminiKeyOverride: String = "",
    val guidanceScale: Float = 7.5f,
    val inferenceSteps: Int = 20,
    val strength: Float = 0.8f,
    val negativePrompt: String = "blurry, low quality, watermark, text, letters, cropped, distorted, noisy",
    val stylePresetId: String = StudioStylePreset.GRADIENT_VECTOR.id,
    val promptHistory: List<String> = emptyList(),
    val savedTemplates: List<StudioPromptTemplate> = emptyList()
)

class StudioPreferencesRepository(private val context: Context) {
    val stateFlow: Flow<StudioPersistedState> = context.studioDataStore.data.map { prefs ->
        val history = decodeStringList(prefs[KEY_PROMPT_HISTORY])
        val templates = decodeTemplates(prefs[KEY_SAVED_TEMPLATES])
        StudioPersistedState(
            aiMode = StudioAiMode.entries.firstOrNull { it.id == prefs[KEY_AI_MODE] } ?: StudioAiMode.CLOUD_HF,
            cloudProvider = StudioCloudProvider.fromId(prefs[KEY_CLOUD_PROVIDER]),
            selectedHfModelId = prefs[KEY_HF_MODEL_ID]?.takeIf { it.isNotBlank() }
                ?: StudioPresets.RECOMMENDED_HF_MODELS.first().id,
            openAiImageModel = prefs[KEY_OPENAI_MODEL]?.takeIf { it.isNotBlank() }
                ?: StudioCloudProvider.OPENAI_IMAGES.defaultModel,
            geminiImageModel = prefs[KEY_GEMINI_MODEL]?.takeIf { it.isNotBlank() }
                ?: StudioCloudProvider.GEMINI_IMAGEN.defaultModel,
            selectedLocalModelPath = prefs[KEY_LOCAL_MODEL_PATH].orEmpty(),
            hfToken = prefs[KEY_HF_TOKEN].orEmpty(),
            openAiKeyOverride = prefs[KEY_OPENAI_KEY_OVERRIDE].orEmpty(),
            geminiKeyOverride = prefs[KEY_GEMINI_KEY_OVERRIDE].orEmpty(),
            guidanceScale = (prefs[KEY_GUIDANCE] ?: 7.5f).coerceIn(1f, 15f),
            inferenceSteps = (prefs[KEY_STEPS] ?: 20).coerceIn(1, 50),
            strength = (prefs[KEY_STRENGTH] ?: 0.8f).coerceIn(0.2f, 1f),
            negativePrompt = prefs[KEY_NEGATIVE_PROMPT]
                ?: "blurry, low quality, watermark, text, letters, cropped, distorted, noisy",
            stylePresetId = prefs[KEY_STYLE_PRESET] ?: StudioStylePreset.GRADIENT_VECTOR.id,
            promptHistory = history,
            savedTemplates = templates
        )
    }

    suspend fun save(state: StudioPersistedState) {
        context.studioDataStore.edit { prefs ->
            prefs[KEY_AI_MODE] = state.aiMode.id
            prefs[KEY_CLOUD_PROVIDER] = state.cloudProvider.id
            prefs[KEY_HF_MODEL_ID] = state.selectedHfModelId.trim()
            prefs[KEY_OPENAI_MODEL] = state.openAiImageModel.trim()
            prefs[KEY_GEMINI_MODEL] = state.geminiImageModel.trim()
            prefs[KEY_LOCAL_MODEL_PATH] = state.selectedLocalModelPath.trim()
            prefs[KEY_HF_TOKEN] = state.hfToken.trim()
            prefs[KEY_OPENAI_KEY_OVERRIDE] = state.openAiKeyOverride.trim()
            prefs[KEY_GEMINI_KEY_OVERRIDE] = state.geminiKeyOverride.trim()
            prefs[KEY_GUIDANCE] = state.guidanceScale.coerceIn(1f, 15f)
            prefs[KEY_STEPS] = state.inferenceSteps.coerceIn(1, 50)
            prefs[KEY_STRENGTH] = state.strength.coerceIn(0.2f, 1f)
            prefs[KEY_NEGATIVE_PROMPT] = state.negativePrompt.trim()
            prefs[KEY_STYLE_PRESET] = state.stylePresetId
            prefs[KEY_PROMPT_HISTORY] = encodeStringList(state.promptHistory.take(15))
            prefs[KEY_SAVED_TEMPLATES] = encodeTemplates(state.savedTemplates.take(20))
        }
    }

    private fun encodeStringList(list: List<String>): String =
        kotlinx.serialization.json.buildJsonArray {
            list.forEach { add(JsonPrimitive(it)) }
        }.toString()

    private fun decodeStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = AppJson.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
            arr.mapNotNull { (it as? JsonPrimitive)?.content?.takeIf { s -> s.isNotBlank() } }
        }.getOrDefault(emptyList())
    }

    private fun encodeTemplates(list: List<StudioPromptTemplate>): String =
        kotlinx.serialization.json.buildJsonArray {
            list.forEach { tpl ->
                add(buildJsonObject {
                    put("id", tpl.id)
                    put("name", tpl.name)
                    put("prompt", tpl.prompt)
                    put("stylePresetId", tpl.stylePresetId)
                    put("assetTypeId", tpl.assetTypeId)
                })
            }
        }.toString()

    private fun decodeTemplates(raw: String?): List<StudioPromptTemplate> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = AppJson.parseToJsonElement(raw) as? JsonArray ?: return emptyList()
            arr.mapNotNull { elem ->
                val obj = elem as? JsonObject ?: return@mapNotNull null
                val prompt = obj["prompt"]?.jsonPrimitive?.content.orEmpty()
                if (prompt.isBlank()) return@mapNotNull null
                StudioPromptTemplate(
                    id = obj["id"]?.jsonPrimitive?.content.orEmpty().ifBlank { "tpl_${prompt.hashCode()}" },
                    name = obj["name"]?.jsonPrimitive?.content.orEmpty().ifBlank { prompt.take(24) },
                    prompt = prompt,
                    stylePresetId = obj["stylePresetId"]?.jsonPrimitive?.content ?: StudioStylePreset.GRADIENT_VECTOR.id,
                    assetTypeId = obj["assetTypeId"]?.jsonPrimitive?.content ?: StudioAssetType.APP_ICON.id
                )
            }
        }.getOrDefault(emptyList())
    }

    companion object {
        private val KEY_AI_MODE = stringPreferencesKey("studio_ai_mode")
        private val KEY_CLOUD_PROVIDER = stringPreferencesKey("studio_cloud_provider")
        private val KEY_HF_MODEL_ID = stringPreferencesKey("studio_hf_model_id")
        private val KEY_OPENAI_MODEL = stringPreferencesKey("studio_openai_image_model")
        private val KEY_GEMINI_MODEL = stringPreferencesKey("studio_gemini_image_model")
        private val KEY_LOCAL_MODEL_PATH = stringPreferencesKey("studio_local_model_path")
        private val KEY_HF_TOKEN = stringPreferencesKey("studio_hf_token")
        private val KEY_OPENAI_KEY_OVERRIDE = stringPreferencesKey("studio_openai_key_override")
        private val KEY_GEMINI_KEY_OVERRIDE = stringPreferencesKey("studio_gemini_key_override")
        private val KEY_GUIDANCE = floatPreferencesKey("studio_guidance")
        private val KEY_STEPS = intPreferencesKey("studio_steps")
        private val KEY_STRENGTH = floatPreferencesKey("studio_strength")
        private val KEY_NEGATIVE_PROMPT = stringPreferencesKey("studio_negative_prompt")
        private val KEY_STYLE_PRESET = stringPreferencesKey("studio_style_preset")
        private val KEY_PROMPT_HISTORY = stringPreferencesKey("studio_prompt_history")
        private val KEY_SAVED_TEMPLATES = stringPreferencesKey("studio_saved_templates")
    }
}

object HuggingFaceStudioClient {

    private const val HF_API_BASE = "https://huggingface.co/api/models"
    private const val HF_INFERENCE_ROUTER_BASE = "https://router.huggingface.co/hf-inference/models"
    private val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()

    fun buildSearchUrl(query: String, limit: Int = 20): String {
        val safeLimit = limit.coerceIn(5, 50)
        val trimmed = query.trim()
        return if (trimmed.isEmpty()) {
            "$HF_API_BASE?pipeline_tag=text-to-image&sort=downloads&direction=-1&limit=$safeLimit"
        } else {
            val encoded = URLEncoder.encode(trimmed, "UTF-8")
            "$HF_API_BASE?pipeline_tag=text-to-image&sort=downloads&direction=-1&limit=$safeLimit&search=$encoded"
        }
    }

    fun buildGenerationPayloadJson(params: StudioGenerationParams): String {
        val safe = params.normalized()
        return buildJsonObject {
            put("inputs", safe.buildFullPrompt())
            put("parameters", buildJsonObject {
                if (safe.negativePrompt.isNotBlank()) {
                    put("negative_prompt", safe.negativePrompt)
                }
                put("guidance_scale", safe.guidanceScale.toDouble())
                put("num_inference_steps", safe.inferenceSteps)
                put("width", safe.width)
                put("height", safe.height)
                safe.seed?.let { put("seed", it) }
            })
        }.toString()
    }

    fun parseModelsSearchJson(jsonString: String): List<HuggingFaceImageModel> {
        val root = runCatching { AppJson.parseToJsonElement(jsonString) }.getOrNull() as? JsonArray
            ?: return emptyList()

        return root.mapNotNull { elem ->
            val obj = elem as? JsonObject ?: return@mapNotNull null
            val id = obj["id"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (id.isBlank()) return@mapNotNull null
            val author = id.substringBefore('/', missingDelimiterValue = "community")
            val name = id.substringAfter('/', missingDelimiterValue = id)
            val downloads = (obj["downloads"] as? JsonPrimitive)?.longOrNull ?: 0L
            val likes = (obj["likes"] as? JsonPrimitive)?.longOrNull ?: 0L
            val gated = (obj["gated"] as? JsonPrimitive)?.booleanOrNull ?: false
            val tags = (obj["tags"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.content }
                ?.take(6)
                .orEmpty()
            HuggingFaceImageModel(
                id = id,
                displayName = name,
                author = author,
                downloads = downloads,
                likes = likes,
                isGated = gated,
                tags = tags
            )
        }
    }

    fun parseRepoDownloadableFilesJson(modelId: String, jsonString: String): List<StudioRepoFile> {
        val obj = runCatching { AppJson.parseToJsonElement(jsonString) }.getOrNull() as? JsonObject
            ?: return emptyList()
        val siblings = obj["siblings"] as? JsonArray ?: return emptyList()
        return siblings.mapNotNull { elem ->
            val item = elem.jsonObject
            val rfilename = item["rfilename"]?.jsonPrimitive?.content?.trim().orEmpty()
            if (rfilename.isBlank()) return@mapNotNull null
            val ext = rfilename.substringAfterLast('.', "").lowercase()
            if (ext !in StudioPresets.SUPPORTED_EXTENSIONS) return@mapNotNull null
            val size = (item["size"] as? JsonPrimitive)?.longOrNull ?: 0L
            StudioRepoFile(
                fileName = rfilename,
                sizeBytes = size,
                formattedSize = if (size > 0L) formatByteSize(size) else "Size unknown",
                downloadUrl = "https://huggingface.co/$modelId/resolve/main/$rfilename"
            )
        }.sortedWith(
            compareBy<StudioRepoFile> {
                when (it.fileName.substringAfterLast('.', "").lowercase()) {
                    "gguf" -> 0
                    "onnx" -> 1
                    "tflite" -> 2
                    "safetensors" -> 3
                    else -> 4
                }
            }.thenBy { if (it.sizeBytes == 0L) Long.MAX_VALUE else it.sizeBytes }
        )
    }

    suspend fun fetchTextToImageModels(
        query: String,
        limit: Int = 20,
        hfToken: String = ""
    ): Result<List<HuggingFaceImageModel>> = withContext(Dispatchers.IO) {
        runCatching {
            val reqBuilder = Request.Builder()
                .url(buildSearchUrl(query, limit))
                .get()
            if (hfToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${hfToken.trim()}")
            }
            AiHttpClient.instance.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Hugging Face Hub returned HTTP ${response.code}: ${extractErrorMessage(body)}")
                }
                parseModelsSearchJson(body)
            }
        }
    }

    suspend fun fetchDownloadableFiles(
        modelId: String,
        hfToken: String = ""
    ): Result<List<StudioRepoFile>> = withContext(Dispatchers.IO) {
        runCatching {
            val safeId = modelId.trim().trim('/')
            val reqBuilder = Request.Builder()
                .url("$HF_API_BASE/$safeId?blobs=true")
                .get()
            if (hfToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${hfToken.trim()}")
            }
            AiHttpClient.instance.newCall(reqBuilder.build()).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Could not inspect '$safeId' (HTTP ${response.code}).")
                }
                parseRepoDownloadableFilesJson(safeId, body)
            }
        }
    }

    suspend fun generateImageCloud(
        modelId: String,
        hfToken: String,
        params: StudioGenerationParams
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanModelId = modelId.trim().trim('/')
            if (cleanModelId.isBlank()) {
                throw IllegalArgumentException("Select a Hugging Face model first.")
            }
            val cleanToken = hfToken.trim()
            if (cleanToken.isBlank()) {
                throw IllegalStateException("Add your Hugging Face access token (hf_...) in the Studio Model card to generate images via Cloud Inference.")
            }

            val payload = buildGenerationPayloadJson(params)
            val request = Request.Builder()
                .url("$HF_INFERENCE_ROUTER_BASE/$cleanModelId")
                .header("Authorization", "Bearer $cleanToken")
                .header("Accept", "image/png")
                .post(payload.toRequestBody(JSON_MEDIA_TYPE))
                .build()

            AiHttpClient.instance.newCall(request).execute().use { response ->
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                val rawBytes = response.body?.bytes() ?: ByteArray(0)
                if (!response.isSuccessful) {
                    val text = rawBytes.toString(Charsets.UTF_8)
                    val detail = extractErrorMessage(text)
                    throw when (response.code) {
                        401, 403 -> IOException("Unauthorized (HTTP ${response.code}). Check your Hugging Face token permissions (Inference Providers).")
                        404, 410 -> IOException("Model '$cleanModelId' is not served on Hugging Face serverless inference. Pick another model from the Hub.")
                        503 -> {
                            val est = parseEstimatedTime(text)
                            IOException("Model is warming up on Hugging Face${est}. Try again in a moment.")
                        }
                        429 -> IOException("Rate limit reached (HTTP 429). Wait briefly or switch to another model.")
                        else -> IOException("Generation failed (HTTP ${response.code}): $detail")
                    }
                }
                if (rawBytes.isEmpty()) {
                    throw IOException("Empty response from Hugging Face.")
                }
                if (contentType.contains("json")) {
                    val text = rawBytes.toString(Charsets.UTF_8)
                    throw IOException(extractErrorMessage(text))
                }
                rawBytes
            }
        }
    }

    fun buildOpenAiPayloadJson(modelId: String, params: StudioGenerationParams): String {
        val safe = params.normalized()
        val size = if (safe.assetType == StudioAssetType.SPLASH_SCREEN) "1024x1536" else "1024x1024"
        return buildJsonObject {
            put("model", modelId.trim().ifBlank { StudioCloudProvider.OPENAI_IMAGES.defaultModel })
            put("prompt", safe.buildFullPrompt())
            put("n", 1)
            put("size", if (modelId.contains("dall-e-3", ignoreCase = true) && safe.assetType == StudioAssetType.SPLASH_SCREEN) "1024x1792" else size)
            if (modelId.contains("dall-e", ignoreCase = true)) {
                put("response_format", "b64_json")
            }
        }.toString()
    }

    fun parseOpenAiImageResponseJson(jsonString: String): ByteArray? {
        val root = runCatching { AppJson.parseToJsonElement(jsonString) }.getOrNull() as? JsonObject
            ?: return null
        val first = (root["data"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val b64 = (first["b64_json"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return null
        return StudioAssetExporter.decodeBase64Safely(b64)
    }

    suspend fun generateImageOpenAi(
        modelId: String,
        apiKey: String,
        params: StudioGenerationParams
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                throw IllegalStateException("Add an OpenAI API key in Studio or Settings → AI to generate images with OpenAI.")
            }
            val request = Request.Builder()
                .url("https://api.openai.com/v1/images/generations")
                .header("Authorization", "Bearer $cleanKey")
                .header("Content-Type", "application/json")
                .post(buildOpenAiPayloadJson(modelId, params).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            AiHttpClient.instance.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("OpenAI Images failed (HTTP ${response.code}): ${extractErrorMessage(body)}")
                }
                parseOpenAiImageResponseJson(body)
                    ?: throw IOException("OpenAI response did not include base64 image data.")
            }
        }
    }

    fun buildGeminiImagenPayloadJson(params: StudioGenerationParams): String {
        val safe = params.normalized()
        val aspect = if (safe.assetType == StudioAssetType.SPLASH_SCREEN) "9:16" else "1:1"
        return buildJsonObject {
            put("instances", kotlinx.serialization.json.buildJsonArray {
                add(buildJsonObject {
                    put("prompt", safe.buildFullPrompt())
                })
            })
            put("parameters", buildJsonObject {
                put("sampleCount", 1)
                put("aspectRatio", aspect)
                if (safe.negativePrompt.isNotBlank()) {
                    put("negativePrompt", safe.negativePrompt)
                }
            })
        }.toString()
    }

    fun parseGeminiImagenResponseJson(jsonString: String): ByteArray? {
        val root = runCatching { AppJson.parseToJsonElement(jsonString) }.getOrNull() as? JsonObject
            ?: return null
        val first = (root["predictions"] as? JsonArray)?.firstOrNull() as? JsonObject ?: return null
        val b64 = (first["bytesBase64Encoded"] as? JsonPrimitive)?.content?.takeIf { it.isNotBlank() } ?: return null
        return StudioAssetExporter.decodeBase64Safely(b64)
    }

    suspend fun generateImageGeminiImagen(
        modelId: String,
        apiKey: String,
        params: StudioGenerationParams
    ): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanKey = apiKey.trim()
            if (cleanKey.isBlank()) {
                throw IllegalStateException("Add a Gemini API key in Studio or Settings → AI to generate images with Imagen.")
            }
            val cleanModel = modelId.trim().ifBlank { StudioCloudProvider.GEMINI_IMAGEN.defaultModel }
            val request = Request.Builder()
                .url("https://generativelanguage.googleapis.com/v1beta/models/$cleanModel:predict?key=$cleanKey")
                .header("Content-Type", "application/json")
                .post(buildGeminiImagenPayloadJson(params).toRequestBody(JSON_MEDIA_TYPE))
                .build()

            AiHttpClient.instance.newCall(request).execute().use { response ->
                val body = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    throw IOException("Gemini Imagen failed (HTTP ${response.code}): ${extractErrorMessage(body)}")
                }
                parseGeminiImagenResponseJson(body)
                    ?: throw IOException("Gemini Imagen response did not contain image bytes.")
            }
        }
    }

    suspend fun downloadModelFile(
        context: Context,
        repoFile: StudioRepoFile,
        hfToken: String = "",
        onProgress: (DownloadProgress) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val dir = StudioAssetExporter.getLocalModelsDir(context)
        val safeName = sanitizeModelFileName(repoFile.fileName)
        val targetFile = File(dir, safeName)
        val tempFile = File(dir, "$safeName.part")

        try {
            onProgress(DownloadProgress(isDownloading = true, progressFraction = 0f, totalBytes = repoFile.sizeBytes))
            val reqBuilder = Request.Builder().url(repoFile.downloadUrl).get()
            if (hfToken.isNotBlank()) {
                reqBuilder.header("Authorization", "Bearer ${hfToken.trim()}")
            }
            AiHttpClient.instance.newCall(reqBuilder.build()).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = when (response.code) {
                        401, 403 -> "Download requires a valid Hugging Face token (HTTP ${response.code})."
                        else -> "Download failed (HTTP ${response.code} ${response.message})."
                    }
                    onProgress(DownloadProgress(error = err))
                    return@withContext Result.failure(IOException(err))
                }
                val body = response.body ?: return@withContext Result.failure(IOException("Empty response body."))
                val total = if (body.contentLength() > 0L) body.contentLength() else repoFile.sizeBytes
                var downloaded = 0L
                val startedAt = System.currentTimeMillis()
                var lastReportAt = 0L

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(64 * 1024)
                        var read: Int
                        while (input.read(buffer).also { read = it } != -1) {
                            currentCoroutineContext().ensureActive()
                            output.write(buffer, 0, read)
                            downloaded += read
                            val now = System.currentTimeMillis()
                            if (now - lastReportAt >= 200L) {
                                lastReportAt = now
                                val elapsedSec = ((now - startedAt) / 1000.0).coerceAtLeast(0.1)
                                val speedMb = (downloaded / (1024.0 * 1024.0)) / elapsedSec
                                val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                                onProgress(
                                    DownloadProgress(
                                        isDownloading = true,
                                        progressFraction = frac,
                                        downloadedBytes = downloaded,
                                        totalBytes = total,
                                        speedText = String.format("%.1f MB/s", speedMb)
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }
            }
            if (targetFile.exists()) targetFile.delete()
            if (!tempFile.renameTo(targetFile)) {
                tempFile.copyTo(targetFile, overwrite = true)
                tempFile.delete()
            }
            onProgress(DownloadProgress(isDownloading = false, progressFraction = 1f, downloadedBytes = targetFile.length(), totalBytes = targetFile.length()))
            Result.success(targetFile)
        } catch (e: Exception) {
            tempFile.delete()
            onProgress(DownloadProgress(error = e.message ?: "Download cancelled"))
            Result.failure(e)
        }
    }

    private fun extractErrorMessage(jsonOrText: String): String {
        val parsed = runCatching { AppJson.parseToJsonElement(jsonOrText) }.getOrNull() as? JsonObject
        val msg = parsed?.get("error")?.jsonPrimitive?.content
            ?: parsed?.get("message")?.jsonPrimitive?.content
        return (msg ?: jsonOrText).trim().take(180).ifBlank { "Unexpected server response" }
    }

    private fun parseEstimatedTime(jsonOrText: String): String {
        val parsed = runCatching { AppJson.parseToJsonElement(jsonOrText) }.getOrNull() as? JsonObject
        val seconds = parsed?.get("estimated_time")?.let {
            (it as? JsonPrimitive)?.doubleOrNull
        } ?: return ""
        return " (~${seconds.toInt().coerceAtLeast(1)}s)"
    }
}
