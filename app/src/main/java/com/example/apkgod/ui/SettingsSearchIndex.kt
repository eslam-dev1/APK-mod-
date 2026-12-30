package com.example.apkgod.ui

internal data class SettingsSearchEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val subPage: SettingsSubPage,
    val keywords: List<String>,
    val expandsAiAdvanced: Boolean = false,
    val expandsBuildAdvanced: Boolean = false
)

internal object SettingsSearchCatalog {

    val entries: List<SettingsSearchEntry> = listOf(
        SettingsSearchEntry(
            id = "ai_system_instructions",
            title = "AI Instructions & Prompt Templates",
            subtitle = "Pick reusable prompt templates or set custom rules for every build",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("ai", "instructions", "system", "prompt", "template", "templates", "rules", "persona", "custom", "style", "guidelines")
        ),
        SettingsSearchEntry(
            id = "ai_provider",
            title = "Active AI Provider",
            subtitle = "Switch between Gemini, OpenRouter, Groq, OpenAI, or Local LLM",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("provider", "gemini", "openrouter", "groq", "openai", "local", "engine", "llm")
        ),
        SettingsSearchEntry(
            id = "ai_model_picker",
            title = "Model Selection & Auto-Best Free",
            subtitle = "Pick a free model, enable auto-select, or refresh discovered models",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("model", "free", "auto", "select", "refresh", "discover", "best")
        ),
        SettingsSearchEntry(
            id = "ai_api_keys_ping",
            title = "API Keys & Network Ping Verification",
            subtitle = "Enter provider API keys and run live HTTP test pings",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("api", "key", "secret", "token", "verify", "ping", "test", "network", "auth", "gemini", "groq", "openrouter", "openai")
        ),
        SettingsSearchEntry(
            id = "ai_backup_keys",
            title = "Backup API Keys & Auto-Rotation",
            subtitle = "Add up to 5 backup keys per provider to rotate on 401/403/429 or quota errors",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("backup", "secondary", "fallback", "rotate", "rotation", "keys", "multiple", "api key", "429", "quota", "promote", "swap")
        ),
        SettingsSearchEntry(
            id = "ai_sampling_params",
            title = "Sampling Parameters (Temperature, Tokens, Top P)",
            subtitle = "Tune temperature, max tokens, top-p, or auto-optimize for phone",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("temperature", "tokens", "max tokens", "top p", "sampling", "auto-tune", "optimize", "parameters", "slider", "advanced"),
            expandsAiAdvanced = true
        ),
        SettingsSearchEntry(
            id = "ai_override_failover",
            title = "Manual Model Override & Other Keys",
            subtitle = "Override model ID and manage inactive provider API keys",
            subPage = SettingsSubPage.AI_MODELS,
            keywords = listOf("override", "manual", "other keys", "api keys", "advanced"),
            expandsAiAdvanced = true
        ),
        SettingsSearchEntry(
            id = "api_usage_rate_limiter",
            title = "Usage, Rate Limiter & Token Monitor",
            subtitle = "Real-time RPM, TPM, tok/s, cooldowns & auto-refresh for Gemini, Groq & OpenRouter",
            subPage = SettingsSubPage.API_USAGE,
            keywords = listOf("usage", "rate", "limit", "limiter", "rpm", "tpm", "tokens", "monitor", "live", "refresh", "auto refresh", "429", "quota", "gemini", "groq", "openrouter")
        ),
        SettingsSearchEntry(
            id = "api_usage_cost_estimator",
            title = "API Cost Estimator & Monthly Budget",
            subtitle = "Estimate per-request, daily & 30-day USD spend across Gemini, Groq & OpenRouter",
            subPage = SettingsSubPage.API_USAGE,
            keywords = listOf("cost", "price", "pricing", "estimator", "budget", "usd", "spend", "billing", "calculator", "monthly", "gemini", "groq", "openrouter")
        ),
        SettingsSearchEntry(
            id = "appearance_theme_mode",
            title = "Theme Mode (System / Light / Dark)",
            subtitle = "Switch between System default, Light mode, or Dark mode",
            subPage = SettingsSubPage.APPEARANCE,
            keywords = listOf("theme", "dark", "light", "system", "night", "mode", "appearance")
        ),
        SettingsSearchEntry(
            id = "appearance_accent",
            title = "Accent Color Palette",
            subtitle = "Customize primary accent color swatches across the IDE",
            subPage = SettingsSubPage.APPEARANCE,
            keywords = listOf("accent", "color", "palette", "tint", "swatch", "primary")
        ),
        SettingsSearchEntry(
            id = "appearance_editor_scheme",
            title = "Code Editor Color Scheme",
            subtitle = "Choose syntax highlighting theme for the integrated code editor",
            subPage = SettingsSubPage.APPEARANCE,
            keywords = listOf("editor", "code", "syntax", "highlight", "scheme", "color")
        ),
        SettingsSearchEntry(
            id = "build_autosave",
            title = "Auto Save Workspace",
            subtitle = "Automatically persist edited project files to device storage",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("auto save", "autosave", "workspace", "persist", "files", "storage")
        ),
        SettingsSearchEntry(
            id = "build_notifications",
            title = "Build Notifications",
            subtitle = "Receive alerts when APK compilation finishes or fails",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("notifications", "alerts", "build", "apk", "permission", "post_notifications")
        ),
        SettingsSearchEntry(
            id = "build_low_ram_mode",
            title = "Low-RAM Mode",
            subtitle = "Tune caches, build log caps, syntax highlighting, and editor undo limits",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("low ram", "memory", "ram", "performance", "speed", "smooth", "undo", "cache")
        ),
        SettingsSearchEntry(
            id = "build_server_url",
            title = "Termux & Remote Build Server URL",
            subtitle = "Termux local server (127.0.0.1:8080) or external Gradle build endpoint",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("server", "url", "remote", "termux", "local server", "127.0.0.1", "localhost", "aapt2", "gradle", "build", "endpoint", "http")
        ),
        SettingsSearchEntry(
            id = "build_embedded_toolchain",
            title = "Embedded Gradle & SDK Files",
            subtitle = "Inspect, extract, or plant bundled Gradle wrapper, version catalog, and SDK config files",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("sdk", "gradle", "wrapper", "gradlew", "toml", "proguard", "embedded", "plant", "extract", "toolchain", "build.gradle")
        ),
        SettingsSearchEntry(
            id = "build_import_workspace",
            title = "Import Workspace (ZIP or GitHub)",
            subtitle = "Import a project from a ZIP archive or GitHub repository URL",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("import", "zip", "archive", "github", "repo", "repository", "clone")
        ),
        SettingsSearchEntry(
            id = "build_export_apk",
            title = "Export Compiled Project APK",
            subtitle = "Save latest compiled project APK to Downloads or choose a folder",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("export", "apk", "compiled", "downloads", "save as", "folder", "share")
        ),
        SettingsSearchEntry(
            id = "build_advanced_storage",
            title = "Local Storage Profile & Base IDE APK Export",
            subtitle = "View Room local storage status or export the base IDE APK",
            subPage = SettingsSubPage.BUILD_STORAGE,
            keywords = listOf("base apk", "room", "database", "profile", "storage", "diagnostics", "advanced"),
            expandsBuildAdvanced = true
        ),
        SettingsSearchEntry(
            id = "signing_custom_keystore",
            title = "Custom Keystore & Release Signing",
            subtitle = "Import .jks/.keystore/.p12 files, key alias, and encrypted signing passwords",
            subPage = SettingsSubPage.SIGNING_PROGUARD,
            keywords = listOf("keystore", "signing", "jks", "p12", "pkcs12", "alias", "password", "release", "certificate", "sha256", "v1", "v2", "v3", "v4")
        ),
        SettingsSearchEntry(
            id = "signing_proguard_r8",
            title = "ProGuard / R8 Rules & Shrinking",
            subtitle = "Configure isMinifyEnabled, shrinkResources, auto-detected keep rules & proguard-rules.pro",
            subPage = SettingsSubPage.SIGNING_PROGUARD,
            keywords = listOf("proguard", "r8", "minify", "shrink", "obfuscate", "keep", "rules", "optimize", "release", "proguard-rules")
        ),
        SettingsSearchEntry(
            id = "local_llm_ram",
            title = "Device RAM & Memory Telemetry",
            subtitle = "Inspect available device RAM and low-memory warnings for GGUF & LiteRT-LM models",
            subPage = SettingsSubPage.LOCAL_LLM,
            keywords = listOf("ram", "memory", "telemetry", "gb", "warning", "device", "litertlm")
        ),
        SettingsSearchEntry(
            id = "local_llm_active",
            title = "Load or Unload Model in RAM",
            subtitle = "Load a selected GGUF or LiteRT-LM model into memory or unload it to free RAM",
            subPage = SettingsSubPage.LOCAL_LLM,
            keywords = listOf("load", "unload", "ram", "offline", "llama", "litert", "litertlm", "active")
        ),
        SettingsSearchEntry(
            id = "local_llm_download",
            title = "Download Recommended Local Model",
            subtitle = "Download Qwen 1.5B GGUF or LiteRT-LM models with live progress & cancel",
            subPage = SettingsSubPage.LOCAL_LLM,
            keywords = listOf("download", "recommended", "qwen", "gguf", "litertlm", "offline", "model")
        ),
        SettingsSearchEntry(
            id = "local_llm_manage",
            title = "Import .gguf / .litertlm File & Manage Models",
            subtitle = "Pick a .gguf or .litertlm file from storage or delete stored offline models",
            subPage = SettingsSubPage.LOCAL_LLM,
            keywords = listOf("pick", "gguf", "litertlm", "file", "import", "delete", "stored", "local")
        )
    )

    fun filter(query: String): List<SettingsSearchEntry> {
        val tokens = query.trim().lowercase()
            .split(Regex("\\s+"))
            .filter { it.isNotEmpty() }
        if (tokens.isEmpty()) return emptyList()

        return entries.mapNotNull { entry ->
            val titleLower = entry.title.lowercase()
            val subtitleLower = entry.subtitle.lowercase()
            val pageLower = entry.subPage.title.lowercase()
            val keywordsLower = entry.keywords.joinToString(" ").lowercase()
            val combined = "$titleLower $subtitleLower $pageLower $keywordsLower"

            val matchesAll = tokens.all { token -> combined.contains(token) }
            if (!matchesAll) return@mapNotNull null

            val score = tokens.sumOf { token ->
                var s = 0
                if (titleLower.contains(token)) s += 10
                if (keywordsLower.contains(token)) s += 6
                if (pageLower.contains(token)) s += 4
                if (subtitleLower.contains(token)) s += 2
                s
            }
            entry to score
        }
            .sortedByDescending { it.second }
            .map { it.first }
    }
}
