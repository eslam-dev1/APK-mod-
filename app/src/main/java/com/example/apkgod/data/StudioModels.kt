package com.example.apkgod.data

import java.util.Locale

enum class StudioAssetType(
    val id: String,
    val label: String,
    val aspectRatioLabel: String,
    val defaultWidth: Int,
    val defaultHeight: Int
) {
    APP_ICON("app_icon", "App Icon", "1:1", 1024, 1024),
    SPLASH_SCREEN("splash_screen", "Splash", "9:16", 720, 1280);

    val resolutionPresets: List<Pair<Int, Int>>
        get() = when (this) {
            APP_ICON -> listOf(512 to 512, 768 to 768, 1024 to 1024)
            SPLASH_SCREEN -> listOf(576 to 1024, 720 to 1280, 1080 to 1920)
        }
}

enum class StudioAiMode(val id: String, val label: String) {
    CLOUD_HF("cloud_hf", "Cloud AI"),
    LOCAL_MODEL("local_model", "Local Model")
}

enum class StudioCloudProvider(
    val id: String,
    val label: String,
    val shortLabel: String,
    val defaultModel: String,
    val keyHint: String
) {
    HUGGING_FACE(
        id = "huggingface",
        label = "Hugging Face",
        shortLabel = "HF Hub",
        defaultModel = "black-forest-labs/FLUX.1-schnell",
        keyHint = "hf_..."
    ),
    OPENAI_IMAGES(
        id = "openai",
        label = "OpenAI Images",
        shortLabel = "OpenAI",
        defaultModel = "gpt-image-1",
        keyHint = "sk-... (or uses Settings key)"
    ),
    GEMINI_IMAGEN(
        id = "gemini",
        label = "Gemini Imagen",
        shortLabel = "Imagen",
        defaultModel = "imagen-3.0-generate-002",
        keyHint = "AIza... (or uses Settings key)"
    );

    companion object {
        fun fromId(id: String?): StudioCloudProvider =
            entries.firstOrNull { it.id == id } ?: HUGGING_FACE
    }
}

data class StudioPromptTemplate(
    val id: String,
    val name: String,
    val prompt: String,
    val stylePresetId: String,
    val assetTypeId: String
)

data class StudioVariantResult(
    val id: String,
    val pngBytes: ByteArray,
    val seed: Long,
    val label: String
)

enum class IconPreviewMask(val id: String, val label: String) {
    SQUIRCLE("squircle", "Squircle"),
    CIRCLE("circle", "Circle"),
    ROUNDED("rounded", "Rounded"),
    RAW("raw", "Square")
}

enum class StudioStylePreset(
    val id: String,
    val label: String,
    val promptSuffix: String
) {
    MINIMAL_FLAT(
        "minimal",
        "Minimal",
        "minimalist flat vector design, crisp geometric shapes, clean negative space, modern mobile UI icon"
    ),
    MATERIAL_3D(
        "3d_m3",
        "3D Clay",
        "soft 3D clay render, Material Design 3 aesthetic, smooth rounded edges, studio rim lighting, high contrast"
    ),
    GLASSMORPHISM(
        "glass",
        "Glass",
        "frosted glassmorphism, translucent layered crystal shapes, subtle specular highlights, crisp depth"
    ),
    CYBER_NEON(
        "neon",
        "Neon",
        "sleek dark background, luminous electric cyan and amber neon accents, sharp futuristic glow"
    ),
    GRADIENT_VECTOR(
        "gradient",
        "Gradient",
        "vibrant smooth duotone mesh gradient, bold centerpiece emblem, Apple and Android store quality"
    ),
    LUXURY_DARK(
        "luxury",
        "Luxury",
        "matte obsidian dark surface, brushed gold metallic accent, refined minimalist emblem, ultra sharp"
    ),
    PIXEL_ART(
        "pixel",
        "Pixel",
        "crisp 16-bit pixel art icon, bold silhouette, vibrant cohesive palette, clean dark outline"
    ),
    BOTANICAL(
        "organic",
        "Organic",
        "warm organic textures, soft earthy palette, natural lighting, calm editorial composition"
    )
}

data class StudioGenerationParams(
    val assetType: StudioAssetType = StudioAssetType.APP_ICON,
    val prompt: String = "",
    val negativePrompt: String = "blurry, low quality, watermark, text, letters, cropped, distorted, noisy",
    val stylePreset: StudioStylePreset = StudioStylePreset.GRADIENT_VECTOR,
    val guidanceScale: Float = 7.5f,
    val inferenceSteps: Int = 20,
    val width: Int = 1024,
    val height: Int = 1024,
    val strength: Float = 0.8f,
    val seed: Long? = null,
    val iconMask: IconPreviewMask = IconPreviewMask.SQUIRCLE,
    val backgroundHex: String = "#0F172A",
    val backgroundHexEnd: String = "#312E81",
    val useGradientBackground: Boolean = false,
    val foregroundScale: Float = 0.88f,
    val overlayTitle: String = "",
    val overlaySubtitle: String = ""
) {
    fun normalized(): StudioGenerationParams {
        val safeW = roundToMultipleOf64(width).coerceIn(256, 1536)
        val safeH = roundToMultipleOf64(height).coerceIn(256, 2048)
        return copy(
            prompt = prompt.trim(),
            negativePrompt = negativePrompt.trim(),
            guidanceScale = guidanceScale.coerceIn(1.0f, 15.0f),
            inferenceSteps = inferenceSteps.coerceIn(1, 50),
            width = safeW,
            height = safeH,
            strength = strength.coerceIn(0.2f, 1.0f),
            foregroundScale = foregroundScale.coerceIn(0.5f, 1.0f),
            overlayTitle = overlayTitle.trim().take(48),
            overlaySubtitle = overlaySubtitle.trim().take(80)
        )
    }

    fun buildFullPrompt(): String {
        val base = prompt.trim().ifEmpty {
            when (assetType) {
                StudioAssetType.APP_ICON -> "modern mobile app icon emblem"
                StudioAssetType.SPLASH_SCREEN -> "minimalist mobile app splash screen background illustration"
            }
        }
        val frameHint = when (assetType) {
            StudioAssetType.APP_ICON -> "centered standalone app icon artwork, no phone frame, square composition, balanced padding"
            StudioAssetType.SPLASH_SCREEN -> "vertical 9:16 mobile splash screen artwork, clean open center area for logo, atmospheric depth"
        }
        return "$base, ${stylePreset.promptSuffix}, $frameHint"
    }

    companion object {
        fun roundToMultipleOf64(value: Int): Int {
            val rounded = ((value + 31) / 64) * 64
            return rounded.coerceAtLeast(64)
        }
    }
}

data class HuggingFaceImageModel(
    val id: String,
    val displayName: String,
    val author: String,
    val downloads: Long = 0L,
    val likes: Long = 0L,
    val isGated: Boolean = false,
    val tags: List<String> = emptyList(),
    val isRecommended: Boolean = false
) {
    val formattedStats: String
        get() = buildString {
            if (downloads > 0) append("${formatCompactCount(downloads)} dl")
            if (downloads > 0 && likes > 0) append(" · ")
            if (likes > 0) append("${formatCompactCount(likes)} ♥")
            if (isEmpty()) append("Hugging Face Hub")
        }
}

data class StudioLocalModel(
    val id: String,
    val name: String,
    val filePath: String,
    val extension: String,
    val sizeBytes: Long,
    val formattedSize: String,
    val sourceRepoId: String = "",
    val headerStatus: String = "Ready"
)

data class StudioRepoFile(
    val fileName: String,
    val sizeBytes: Long,
    val formattedSize: String,
    val downloadUrl: String
)

data class StudioGalleryItem(
    val id: String,
    val filePath: String,
    val assetType: StudioAssetType,
    val prompt: String,
    val modelLabel: String,
    val createdAtMs: Long,
    val width: Int,
    val height: Int,
    val providerId: String = StudioCloudProvider.HUGGING_FACE.id,
    val stylePresetId: String = StudioStylePreset.GRADIENT_VECTOR.id,
    val seed: Long? = null
)

fun formatCompactCount(count: Long): String = when {
    count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0)
    count >= 1_000L -> String.format(Locale.US, "%.1fk", count / 1_000.0)
    else -> count.toString()
}

fun formatByteSize(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val mb = bytes.toDouble() / (1024.0 * 1024.0)
    return when {
        mb >= 1024.0 -> String.format(Locale.US, "%.2f GB", mb / 1024.0)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", bytes / 1024.0)
    }
}

fun sanitizeModelFileName(rawName: String): String {
    val cleaned = rawName
        .substringAfterLast('/')
        .substringAfterLast('\\')
        .replace(Regex("[^A-Za-z0-9._-]"), "_")
        .trim('.')
        .trim()
    return cleaned.ifBlank { "studio_model_${System.currentTimeMillis()}.safetensors" }
}

/**
 * Performs lightweight header validation on local image model files without loading them into RAM.
 */
fun inspectLocalImageModelHeader(bytes: ByteArray, extension: String): String {
    if (bytes.isEmpty()) return "Empty file"
    return when (extension.lowercase()) {
        "gguf" -> {
            if (bytes.size >= 4 &&
                bytes[0] == 'G'.code.toByte() &&
                bytes[1] == 'G'.code.toByte() &&
                bytes[2] == 'U'.code.toByte() &&
                bytes[3] == 'F'.code.toByte()
            ) {
                "Valid GGUF header"
            } else {
                "Unrecognized GGUF magic"
            }
        }
        "safetensors" -> {
            if (bytes.size >= 8) {
                val headerLen = (bytes[0].toLong() and 0xFFL) or
                    ((bytes[1].toLong() and 0xFFL) shl 8) or
                    ((bytes[2].toLong() and 0xFFL) shl 16) or
                    ((bytes[3].toLong() and 0xFFL) shl 24)
                if (headerLen in 2L..50_000_000L) "Valid SafeTensors" else "Invalid SafeTensors header"
            } else {
                "Header too short"
            }
        }
        "onnx" -> "ONNX model weights"
        "ckpt", "pt", "pth", "bin" -> "PyTorch / Checkpoint weights"
        "tflite" -> {
            if (bytes.size >= 8 &&
                bytes[4] == 'T'.code.toByte() &&
                bytes[5] == 'F'.code.toByte() &&
                bytes[6] == 'L'.code.toByte() &&
                bytes[7] == '3'.code.toByte()
            ) {
                "Valid TFLite (TFL3)"
            } else {
                "TFLite model file"
            }
        }
        else -> "Imported (${extension.uppercase().ifBlank { "FILE" }})"
    }
}

object StudioPresets {
    val SUPPORTED_EXTENSIONS = setOf(
        "safetensors", "ckpt", "gguf", "onnx", "tflite", "pt", "pth", "bin", "zip"
    )

    val RECOMMENDED_HF_MODELS = listOf(
        HuggingFaceImageModel(
            id = "black-forest-labs/FLUX.1-schnell",
            displayName = "FLUX.1 Schnell",
            author = "black-forest-labs",
            tags = listOf("fast", "4-steps", "recommended"),
            isRecommended = true
        ),
        HuggingFaceImageModel(
            id = "stabilityai/stable-diffusion-xl-base-1.0",
            displayName = "SDXL Base 1.0",
            author = "stabilityai",
            tags = listOf("high-res", "1024px"),
            isRecommended = true
        ),
        HuggingFaceImageModel(
            id = "ByteDance/SDXL-Lightning",
            displayName = "SDXL Lightning",
            author = "ByteDance",
            tags = listOf("ultra-fast", "sdxl"),
            isRecommended = true
        ),
        HuggingFaceImageModel(
            id = "playgroundai/playground-v2.5-1024px-aesthetic",
            displayName = "Playground v2.5",
            author = "playgroundai",
            tags = listOf("aesthetic", "icons"),
            isRecommended = true
        ),
        HuggingFaceImageModel(
            id = "stable-diffusion-v1-5/stable-diffusion-v1-5",
            displayName = "Stable Diffusion 1.5",
            author = "stable-diffusion-v1-5",
            tags = listOf("lightweight", "classic"),
            isRecommended = true
        )
    )

    val BACKGROUND_SWATCHES = listOf(
        "#0F172A", "#1E1B4B", "#064E3B", "#450A0A",
        "#F59E0B", "#3B82F6", "#8B5CF6", "#F8FAFC"
    )
}
