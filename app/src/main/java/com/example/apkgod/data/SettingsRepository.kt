package com.example.apkgod.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.IOException
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.putJsonArray

enum class AppThemeMode(val id: String, val displayName: String) {
    SYSTEM("system", "System"),
    DARK("dark", "Dark"),
    LIGHT("light", "Light");

    companion object {
        fun fromId(id: String?): AppThemeMode =
            entries.firstOrNull { it.id == id } ?: DARK
    }
}

enum class EditorTheme(
    val id: String,
    val displayName: String,
    val subtitle: String,
    val isDarkScheme: Boolean?,
    val modeLabel: String
) {
    AUTO("auto", "Adaptive", "Matches app theme", null, "Auto"),
    MONOKAI("monokai", "Monokai", "Warm classic dark", true, "Dark"),
    DRACULA("dracula", "Dracula", "Vibrant violet dark", true, "Dark"),
    SOLARIZED_LIGHT("solarized_light", "Solarized Light", "Warm cream & teal", false, "Light"),
    SOLARIZED_DARK("solarized_dark", "Solarized Dark", "Deep ocean slate", true, "Dark"),
    ONE_DARK("one_dark", "One Dark", "Balanced Atom dark", true, "Dark"),
    GITHUB_LIGHT("github_light", "GitHub Light", "Crisp high-contrast light", false, "Light"),
    NORD("nord", "Nord", "Arctic frost palette", true, "Dark");

    companion object {
        fun fromId(id: String?): EditorTheme =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class AccentColorOption(
    val id: String,
    val displayName: String,
    val primaryHex: Long,
    val gradientEndHex: Long,
    val softBoxLightHex: Long,
    val softBoxDarkHex: Long,
    val darkTextOnPrimary: Boolean
) {
    SKY("sky", "Sky", 0xFF0EA5E9, 0xFF38BDF8, 0xFFE0F2FE, 0xFF0C2A3E, true),
    BLUE("blue", "Blue", 0xFF3B82F6, 0xFF60A5FA, 0xFFDBEAFE, 0xFF162544, false),
    GREEN("green", "Green", 0xFF10B981, 0xFF34D399, 0xFFD1FAE5, 0xFF0E2B22, true),
    PURPLE("purple", "Purple", 0xFF8B5CF6, 0xFFA78BFA, 0xFFEDE9FE, 0xFF251A42, false);

    companion object {
        fun fromId(id: String?): AccentColorOption =
            entries.firstOrNull { it.id == id } ?: SKY
    }
}

enum class ProjectTargetType(
    val id: String,
    val displayName: String
) {
    WEB_APP("web_app", "Web App"),
    NATIVE_ANDROID("native_android", "Native Android");

    companion object {
        fun fromId(id: String?): ProjectTargetType =
            entries.firstOrNull { it.id == id } ?: WEB_APP
    }
}

data class AiSettings(
    val selectedProvider: ProviderType = ProviderType.GEMINI,
    val geminiApiKey: String = "",
    val groqApiKey: String = "",
    val openRouterApiKey: String = "",
    val openAiApiKey: String = "",
    val modelName: String = ProviderType.GEMINI.defaultModel,
    val autoSelectModel: Boolean = true,
    val temperature: Float = 0.7f,
    val maxTokens: Int = 8192,
    val topP: Float = 0.95f,
    val themeMode: AppThemeMode = AppThemeMode.DARK,
    val accentColor: AccentColorOption = AccentColorOption.SKY,
    val editorTheme: EditorTheme = EditorTheme.AUTO,
    val autoSaveEnabled: Boolean = true,
    val autoApplyAiChanges: Boolean = true,
    val buildNotificationsEnabled: Boolean = false,
    val lowRamMode: LowRamMode = LowRamMode.AUTO,
    val localBuildServerUrl: String = "",
    val localModelPath: String = "",
    val projectTargetType: ProjectTargetType = ProjectTargetType.WEB_APP,
    val failoverPriorities: Map<ProviderType, List<String>> = emptyMap(),
    val backupApiKeys: Map<ProviderType, List<String>> = emptyMap(),
    val customSystemInstructions: String = ""
) {
    fun primaryKeyFor(provider: ProviderType): String = when (provider) {
        ProviderType.GEMINI -> geminiApiKey.trim()
        ProviderType.GROQ -> groqApiKey.trim()
        ProviderType.OPENROUTER -> openRouterApiKey.trim()
        ProviderType.OPENAI -> openAiApiKey.trim()
        ProviderType.LOCAL -> ""
    }

    fun backupKeysFor(provider: ProviderType): List<String> =
        ApiKeyPool.sanitizeBackups(primaryKeyFor(provider), backupApiKeys[provider].orEmpty())

    fun keyPoolFor(provider: ProviderType): List<String> =
        ApiKeyPool.buildPool(primaryKeyFor(provider), backupApiKeys[provider].orEmpty())

    fun withKeyFor(provider: ProviderType, key: String): AiSettings {
        val clean = key.trim()
        return when (provider) {
            ProviderType.GEMINI -> copy(geminiApiKey = clean)
            ProviderType.GROQ -> copy(groqApiKey = clean)
            ProviderType.OPENROUTER -> copy(openRouterApiKey = clean)
            ProviderType.OPENAI -> copy(openAiApiKey = clean)
            ProviderType.LOCAL -> this
        }
    }
}

object ApiKeyPool {
    const val MAX_BACKUP_KEYS_PER_PROVIDER = 5

    fun sanitizeBackups(primaryKey: String, rawBackups: List<String>): List<String> {
        val cleanPrimary = primaryKey.trim()
        return rawBackups
            .map { it.trim() }
            .filter { it.isNotEmpty() && it != cleanPrimary }
            .distinct()
            .take(MAX_BACKUP_KEYS_PER_PROVIDER)
    }

    fun buildPool(primaryKey: String, rawBackups: List<String>): List<String> {
        val cleanPrimary = primaryKey.trim()
        val sanitizedBackups = sanitizeBackups(cleanPrimary, rawBackups)
        return buildList {
            if (cleanPrimary.isNotEmpty()) add(cleanPrimary)
            addAll(sanitizedBackups)
        }
    }

    fun promoteBackup(
        primaryKey: String,
        currentBackups: List<String>,
        backupToPromote: String
    ): Pair<String, List<String>> {
        val cleanTarget = backupToPromote.trim()
        val cleanPrimary = primaryKey.trim()
        if (cleanTarget.isEmpty() || cleanTarget == cleanPrimary) {
            return cleanPrimary to sanitizeBackups(cleanPrimary, currentBackups)
        }
        val nextBackups = buildList {
            if (cleanPrimary.isNotEmpty()) add(cleanPrimary)
            currentBackups.forEach { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty() && clean != cleanTarget && clean != cleanPrimary) {
                    add(clean)
                }
            }
        }.distinct().take(MAX_BACKUP_KEYS_PER_PROVIDER)
        return cleanTarget to nextBackups
    }

    fun maskKey(rawKey: String): String {
        val clean = rawKey.trim()
        if (clean.isEmpty()) return ""
        return when {
            clean.length <= 8 -> "•".repeat(clean.length)
            clean.length <= 12 -> "${clean.take(3)}••••${clean.takeLast(3)}"
            else -> "${clean.take(6)}••••••${clean.takeLast(4)}"
        }
    }
}

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "apkgod_settings",
    corruptionHandler = ReplaceFileCorruptionHandler { emptyPreferences() }
)

class SettingsRepository(private val context: Context) {

    val settingsFlow: Flow<AiSettings> = context.settingsDataStore.data
        .catch { err ->
            if (err is IOException) {
                emit(emptyPreferences())
            } else {
                throw err
            }
        }
        .map { prefs ->
            mapPreferences(prefs)
        }

    suspend fun getSettings(): AiSettings = settingsFlow.first()

    fun loadInitialDefaults(): AiSettings {
        val provider = ProviderType.GEMINI
        return AiSettings(
            selectedProvider = provider,
            geminiApiKey = defaultBuildConfigKey(BuildConfig.GEMINI_API_KEY, "MY_GEMINI_API_KEY"),
            groqApiKey = defaultBuildConfigKey(BuildConfig.GROQ_API_KEY, "MY_GROQ_API_KEY"),
            openRouterApiKey = defaultBuildConfigKey(BuildConfig.OPENROUTER_API_KEY, "MY_OPENROUTER_API_KEY"),
            openAiApiKey = defaultBuildConfigKey(BuildConfig.OPENAI_API_KEY, "MY_OPENAI_API_KEY"),
            modelName = provider.defaultModel,
            autoSelectModel = true,
            temperature = 0.7f,
            maxTokens = 8192,
            topP = 0.95f,
            themeMode = AppThemeMode.DARK,
            accentColor = AccentColorOption.SKY,
            editorTheme = EditorTheme.AUTO,
            autoSaveEnabled = true,
            autoApplyAiChanges = true,
            buildNotificationsEnabled = false,
            lowRamMode = LowRamMode.AUTO,
            localBuildServerUrl = "",
            localModelPath = "",
            projectTargetType = ProjectTargetType.WEB_APP,
            customSystemInstructions = ""
        )
    }

    suspend fun resetToFactoryDefaults(): AiSettings {
        val defaults = loadInitialDefaults()
        saveSettings(defaults)
        clearSigningProguardConfig()
        return defaults
    }

    suspend fun saveSettings(settings: AiSettings) {
        context.settingsDataStore.edit { prefs ->
            writeSettingsToPreferences(prefs, settings)
        }
    }
    suspend fun saveBackupApiKeys(settings: AiSettings, backupApiKeys: Map<ProviderType, List<String>>) {
        context.settingsDataStore.edit { prefs ->
            val encoded = encodeBackupApiKeysStatic(settings.copy(backupApiKeys = backupApiKeys))
            if (encoded == null) {
                prefs.remove(KEY_BACKUP_API_KEYS)
            } else {
                prefs[KEY_BACKUP_API_KEYS] = encoded
            }
        }
    }

    suspend fun saveThemeMode(themeMode: AppThemeMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_THEME_MODE] = themeMode.id
        }
    }

    suspend fun saveAccentColor(accentColor: AccentColorOption) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_ACCENT_COLOR] = accentColor.id
        }
    }

    suspend fun saveAutoSaveEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_SAVE_ENABLED] = enabled
        }
    }

    suspend fun saveAutoApplyAiChanges(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_AUTO_APPLY_AI_CHANGES] = enabled
        }
    }

    suspend fun saveBuildNotificationsEnabled(enabled: Boolean) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_BUILD_NOTIFICATIONS_ENABLED] = enabled
        }
    }

    suspend fun saveLowRamMode(mode: LowRamMode) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_LOW_RAM_MODE] = mode.id
        }
    }

    suspend fun saveEditorTheme(editorTheme: EditorTheme) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_EDITOR_THEME] = editorTheme.id
        }
    }

    suspend fun saveProjectTargetType(targetType: ProjectTargetType) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_PROJECT_TARGET_TYPE] = targetType.id
        }
    }

    suspend fun saveCustomSystemInstructions(instructions: String) {
        context.settingsDataStore.edit { prefs ->
            val clean = instructions.trim().take(4000)
            if (clean.isEmpty()) {
                prefs.remove(KEY_CUSTOM_SYSTEM_INSTRUCTIONS)
            } else {
                prefs[KEY_CUSTOM_SYSTEM_INSTRUCTIONS] = clean
            }
        }
    }

    suspend fun saveSelectedLocalModelPath(path: String) {
        context.settingsDataStore.edit { prefs ->
            val trimmed = path.trim()
            if (trimmed.isEmpty()) {
                prefs.remove(KEY_LOCAL_MODEL_PATH)
            } else {
                prefs[KEY_LOCAL_MODEL_PATH] = trimmed
            }
        }
    }

    suspend fun getApiUsageJson(): String? =
        context.settingsDataStore.data.first()[KEY_API_USAGE_JSON]

    suspend fun saveApiUsageJson(rawJson: String) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_API_USAGE_JSON] = rawJson
        }
    }

    suspend fun getSigningProguardConfig(): SigningProguardConfig =
        SigningConfigManager.decodeFromStorage(context.settingsDataStore.data.first()[KEY_SIGNING_PROGUARD_JSON])

    suspend fun saveSigningProguardConfig(config: SigningProguardConfig) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_SIGNING_PROGUARD_JSON] = SigningConfigManager.encodeForStorage(config)
        }
    }

    suspend fun clearSigningProguardConfig() {
        context.settingsDataStore.edit { prefs ->
            prefs.remove(KEY_SIGNING_PROGUARD_JSON)
        }
    }

    internal fun mapPreferences(prefs: Preferences): AiSettings =
        mapPreferencesToSettings(prefs)

    private fun defaultBuildConfigKey(rawValue: String, placeholder: String): String =
        defaultBuildConfigKeyStatic(rawValue, placeholder)

    companion object {
        private val KEY_SELECTED_PROVIDER = stringPreferencesKey("selected_provider")
        private val KEY_GEMINI_API_KEY = stringPreferencesKey("gemini_api_key")
        private val KEY_GROQ_API_KEY = stringPreferencesKey("groq_api_key")
        private val KEY_OPENROUTER_API_KEY = stringPreferencesKey("openrouter_api_key")
        private val KEY_OPENAI_API_KEY = stringPreferencesKey("openai_api_key")
        private val KEY_MODEL_NAME = stringPreferencesKey("model_name")
        private val KEY_AUTO_SELECT_MODEL = booleanPreferencesKey("auto_select_model")
        private val KEY_TEMPERATURE = floatPreferencesKey("temperature")
        private val KEY_MAX_TOKENS = intPreferencesKey("max_tokens")
        private val KEY_TOP_P = floatPreferencesKey("top_p")
        private val KEY_THEME_MODE = stringPreferencesKey("theme_mode")
        private val KEY_ACCENT_COLOR = stringPreferencesKey("accent_color")
        private val KEY_EDITOR_THEME = stringPreferencesKey("editor_theme")
        private val KEY_AUTO_SAVE_ENABLED = booleanPreferencesKey("auto_save_enabled")
        private val KEY_AUTO_APPLY_AI_CHANGES = booleanPreferencesKey("auto_apply_ai_changes")
        private val KEY_BUILD_NOTIFICATIONS_ENABLED = booleanPreferencesKey("build_notifications_enabled")
        private val KEY_LOW_RAM_MODE = stringPreferencesKey("low_ram_mode")
        private val KEY_LOCAL_BUILD_SERVER_URL = stringPreferencesKey("local_build_server_url")
        private val KEY_LOCAL_MODEL_PATH = stringPreferencesKey("local_model_path")
        private val KEY_PROJECT_TARGET_TYPE = stringPreferencesKey("project_target_type")
        private val KEY_FAILOVER_PRIORITIES = stringPreferencesKey("failover_priorities_json")
        private val KEY_BACKUP_API_KEYS = stringPreferencesKey("backup_api_keys_json")
        private val KEY_API_USAGE_JSON = stringPreferencesKey("api_usage_monitor_json")
        private val KEY_SIGNING_PROGUARD_JSON = stringPreferencesKey("signing_proguard_config_json")
        private val KEY_CUSTOM_SYSTEM_INSTRUCTIONS = stringPreferencesKey("custom_system_instructions")

        internal fun writeSettingsToPreferences(prefs: MutablePreferences, settings: AiSettings) {
            prefs[KEY_SELECTED_PROVIDER] = settings.selectedProvider.id
            prefs[KEY_GEMINI_API_KEY] = settings.geminiApiKey.trim()
            prefs[KEY_GROQ_API_KEY] = settings.groqApiKey.trim()
            prefs[KEY_OPENROUTER_API_KEY] = settings.openRouterApiKey.trim()
            prefs[KEY_OPENAI_API_KEY] = settings.openAiApiKey.trim()
            val cleanModel = settings.modelName.removePrefix("models/").trim()
            val enforcedModel = if (cleanModel.isBlank() ||
                !ModelDiscoveryService.isFreeModel(settings.selectedProvider, cleanModel)
            ) {
                settings.selectedProvider.defaultModel
            } else {
                cleanModel
            }
            prefs[KEY_MODEL_NAME] = enforcedModel
            prefs[KEY_AUTO_SELECT_MODEL] = settings.autoSelectModel
            prefs[KEY_TEMPERATURE] = settings.temperature.coerceIn(0f, 1f)
            prefs[KEY_MAX_TOKENS] = settings.maxTokens.coerceIn(1024, 32768)
            prefs[KEY_TOP_P] = settings.topP.coerceIn(0f, 1f)
            prefs[KEY_THEME_MODE] = settings.themeMode.id
            prefs[KEY_ACCENT_COLOR] = settings.accentColor.id
            prefs[KEY_EDITOR_THEME] = settings.editorTheme.id
            prefs[KEY_AUTO_SAVE_ENABLED] = settings.autoSaveEnabled
            prefs[KEY_AUTO_APPLY_AI_CHANGES] = settings.autoApplyAiChanges
            prefs[KEY_BUILD_NOTIFICATIONS_ENABLED] = settings.buildNotificationsEnabled
            prefs[KEY_LOW_RAM_MODE] = settings.lowRamMode.id
            prefs[KEY_LOCAL_BUILD_SERVER_URL] = settings.localBuildServerUrl.trim()
            prefs[KEY_PROJECT_TARGET_TYPE] = settings.projectTargetType.id
            val trimmedPath = settings.localModelPath.trim()
            if (trimmedPath.isEmpty()) {
                prefs.remove(KEY_LOCAL_MODEL_PATH)
            } else {
                prefs[KEY_LOCAL_MODEL_PATH] = trimmedPath
            }
            if (settings.failoverPriorities.isEmpty()) {
                prefs.remove(KEY_FAILOVER_PRIORITIES)
            } else {
                val json = buildJsonObject {
                    settings.failoverPriorities.forEach { (provider, sequence) ->
                        val sanitized = ModelDiscoveryService.filterFreeModels(provider, sequence)
                        if (sanitized.isNotEmpty()) {
                            putJsonArray(provider.id) {
                                sanitized.forEach { add(it) }
                            }
                        }
                    }
                }
                prefs[KEY_FAILOVER_PRIORITIES] = json.toString()
            }
            val cleanedBackups = encodeBackupApiKeysStatic(settings)
            if (cleanedBackups == null) {
                prefs.remove(KEY_BACKUP_API_KEYS)
            } else {
                prefs[KEY_BACKUP_API_KEYS] = cleanedBackups
            }
            val cleanInstructions = settings.customSystemInstructions.trim().take(4000)
            if (cleanInstructions.isEmpty()) {
                prefs.remove(KEY_CUSTOM_SYSTEM_INSTRUCTIONS)
            } else {
                prefs[KEY_CUSTOM_SYSTEM_INSTRUCTIONS] = cleanInstructions
            }
        }

        internal fun mapPreferencesToSettings(prefs: Preferences): AiSettings {
            val provider = ProviderType.fromId(prefs[KEY_SELECTED_PROVIDER] ?: ProviderType.GEMINI.id)
            val rawSavedModel = prefs[KEY_MODEL_NAME].orEmpty().removePrefix("models/").trim()
            val savedModel = if (rawSavedModel.isBlank() ||
                !ModelDiscoveryService.isFreeModel(provider, rawSavedModel)
            ) {
                provider.defaultModel
            } else {
                rawSavedModel
            }
            val savedGeminiKey = prefs[KEY_GEMINI_API_KEY].orEmpty()
                .ifBlank { defaultBuildConfigKeyStatic(BuildConfig.GEMINI_API_KEY, "MY_GEMINI_API_KEY") }
            val savedGroqKey = prefs[KEY_GROQ_API_KEY].orEmpty()
                .ifBlank { defaultBuildConfigKeyStatic(BuildConfig.GROQ_API_KEY, "MY_GROQ_API_KEY") }
            val savedOpenRouterKey = prefs[KEY_OPENROUTER_API_KEY].orEmpty()
                .ifBlank { defaultBuildConfigKeyStatic(BuildConfig.OPENROUTER_API_KEY, "MY_OPENROUTER_API_KEY") }
            val savedOpenAiKey = prefs[KEY_OPENAI_API_KEY].orEmpty()
                .ifBlank { defaultBuildConfigKeyStatic(BuildConfig.OPENAI_API_KEY, "MY_OPENAI_API_KEY") }

            return AiSettings(
                selectedProvider = provider,
                geminiApiKey = savedGeminiKey,
                groqApiKey = savedGroqKey,
                openRouterApiKey = savedOpenRouterKey,
                openAiApiKey = savedOpenAiKey,
                modelName = savedModel.ifBlank { provider.defaultModel },
                autoSelectModel = prefs[KEY_AUTO_SELECT_MODEL] ?: true,
                temperature = (prefs[KEY_TEMPERATURE] ?: 0.7f).coerceIn(0f, 1f),
                maxTokens = (prefs[KEY_MAX_TOKENS] ?: 8192).coerceIn(1024, 32768),
                topP = (prefs[KEY_TOP_P] ?: 0.95f).coerceIn(0f, 1f),
                themeMode = AppThemeMode.fromId(prefs[KEY_THEME_MODE] ?: AppThemeMode.DARK.id),
                accentColor = AccentColorOption.fromId(prefs[KEY_ACCENT_COLOR]),
                editorTheme = EditorTheme.fromId(prefs[KEY_EDITOR_THEME]),
                autoSaveEnabled = prefs[KEY_AUTO_SAVE_ENABLED] ?: true,
                autoApplyAiChanges = prefs[KEY_AUTO_APPLY_AI_CHANGES] ?: true,
                buildNotificationsEnabled = prefs[KEY_BUILD_NOTIFICATIONS_ENABLED] ?: false,
                lowRamMode = LowRamMode.fromId(prefs[KEY_LOW_RAM_MODE]),
                localBuildServerUrl = prefs[KEY_LOCAL_BUILD_SERVER_URL].orEmpty(),
                localModelPath = prefs[KEY_LOCAL_MODEL_PATH].orEmpty(),
                projectTargetType = ProjectTargetType.fromId(prefs[KEY_PROJECT_TARGET_TYPE]),
                failoverPriorities = decodeFailoverPrioritiesStatic(prefs[KEY_FAILOVER_PRIORITIES]),
                backupApiKeys = decodeBackupApiKeysStatic(prefs[KEY_BACKUP_API_KEYS]),
                customSystemInstructions = prefs[KEY_CUSTOM_SYSTEM_INSTRUCTIONS].orEmpty()
            )
        }

        private fun encodeBackupApiKeysStatic(settings: AiSettings): String? {
            val entries = settings.backupApiKeys.entries
                .filter { it.key != ProviderType.LOCAL }
                .mapNotNull { (provider, keys) ->
                    val sanitized = ApiKeyPool.sanitizeBackups(settings.primaryKeyFor(provider), keys)
                    if (sanitized.isEmpty()) null else provider to sanitized
                }
            if (entries.isEmpty()) return null
            return buildJsonObject {
                entries.forEach { (provider, keys) ->
                    putJsonArray(provider.id) {
                        keys.forEach { add(it) }
                    }
                }
            }.toString()
        }

        private fun decodeBackupApiKeysStatic(rawJson: String?): Map<ProviderType, List<String>> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            val root = runCatching { AppJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
                ?: return emptyMap()
            return buildMap {
                root.forEach { (providerId, element) ->
                    val provider = ProviderType.entries.firstOrNull { it.id == providerId && it != ProviderType.LOCAL }
                        ?: return@forEach
                    val arr = element as? JsonArray ?: return@forEach
                    val rawList = arr.mapNotNull {
                        (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() }
                    }.distinct().take(ApiKeyPool.MAX_BACKUP_KEYS_PER_PROVIDER)
                    if (rawList.isNotEmpty()) {
                        put(provider, rawList)
                    }
                }
            }
        }

        private fun decodeFailoverPrioritiesStatic(rawJson: String?): Map<ProviderType, List<String>> {
            if (rawJson.isNullOrBlank()) return emptyMap()
            val root = runCatching { AppJson.parseToJsonElement(rawJson) as? JsonObject }.getOrNull()
                ?: return emptyMap()
            return buildMap {
                root.forEach { (providerId, element) ->
                    val provider = ProviderType.entries.firstOrNull { it.id == providerId } ?: return@forEach
                    val arr = element as? JsonArray ?: return@forEach
                    val rawList = arr.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
                    if (rawList.isNotEmpty()) {
                        put(provider, ModelDiscoveryService.filterFreeModels(provider, rawList))
                    }
                }
            }
        }

        private fun defaultBuildConfigKeyStatic(rawValue: String, placeholder: String): String =
            rawValue.trim()
                .takeIf {
                    it.isNotEmpty() &&
                        it != placeholder &&
                        it != "dummy" &&
                        it != "dummy_key" &&
                        it != "your_api_key_here"
                }
                .orEmpty()
    }
}
