package com.example.apkgod.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive

enum class ComposeArchitectureStyle(
    val id: String,
    val label: String,
    val shortDescription: String,
    val promptGuidance: String
) {
    SINGLE_SCREEN(
        id = "single_screen",
        label = "Single Screen",
        shortDescription = "Clean composable prototype",
        promptGuidance = "Organize cleanly with MainActivity.kt, a dedicated ui/theme package, and a focused primary screen composable using remember/mutableStateOf state."
    ),
    MVVM(
        id = "mvvm",
        label = "MVVM",
        shortDescription = "ViewModel + StateFlow",
        promptGuidance = "Use MVVM architecture with data/ models, ui/state or ViewModel exposing immutable StateFlow UI state, ui/screens composables collecting state with collectAsStateWithLifecycle(), ui/components reusable widgets, and ui/theme Material 3 theme."
    ),
    MULTI_SCREEN(
        id = "multi_screen",
        label = "Multi-Screen",
        shortDescription = "Modular nav + screens",
        promptGuidance = "Organize as a multi-screen Material 3 app with MainActivity.kt hosting navigation state (or Navigation Compose routes), separate screen files under ui/screens/, shared UI components under ui/components/, ViewModel + data models under viewmodel/ and data/, and ui/theme/."
    )
}

enum class ComposeFeatureModule(
    val id: String,
    val label: String,
    val promptHint: String
) {
    MATERIAL3_THEME(
        id = "m3_theme",
        label = "M3 Theme",
        promptHint = "Custom Material 3 ColorScheme, Typography, and Shapes in ui/theme/"
    ),
    STATE_FLOW(
        id = "state_flow",
        label = "StateFlow",
        promptHint = "Unidirectional data flow using ViewModel and MutableStateFlow/StateFlow"
    ),
    DARK_MODE(
        id = "dark_mode",
        label = "Dark Mode",
        promptHint = "Light and dark color scheme support with an in-app theme toggle"
    ),
    ANIMATIONS(
        id = "animations",
        label = "Animations",
        promptHint = "Smooth AnimatedVisibility, Crossfade, or spring-based Compose transitions"
    ),
    SEARCH_FILTER(
        id = "search_filter",
        label = "Search & Filter",
        promptHint = "Search input and FilterChip controls for filtering list items"
    ),
    BOTTOM_NAV(
        id = "bottom_nav",
        label = "Bottom Nav",
        promptHint = "Material 3 NavigationBar with active indicator pills across destinations"
    ),
    ROOM_DATABASE(
        id = "room_db",
        label = "Room DB",
        promptHint = "Offline local persistence using Room (@Entity, @Dao returning Flow, suspend writes, @Database singleton, Repository pattern) with KSP (never KAPT) in Gradle"
    )
}

data class ComposeBlueprintPreset(
    val id: String,
    val title: String,
    val idea: String,
    val appName: String,
    val packageSuffix: String,
    val architecture: ComposeArchitectureStyle,
    val features: Set<ComposeFeatureModule>
)

data class GeneratedComposeFile(
    val path: String,
    val role: String,
    val content: String
) {
    val fileName: String
        get() = path.substringAfterLast('/')

    val extension: String
        get() = fileName.substringAfterLast('.', "").lowercase()

    val lineCount: Int
        get() = if (content.isEmpty()) 0 else content.count { it == '\n' } + 1

    val isKotlin: Boolean
        get() = extension == "kt" || extension == "kts"
}

data class GeneratedComposeStructure(
    val appName: String,
    val packageName: String,
    val summary: String,
    val architectureNotes: String,
    val dependencies: List<String>,
    val files: List<GeneratedComposeFile>,
    val suggestions: List<String>
) {
    val totalLines: Int
        get() = files.sumOf { it.lineCount }

    val kotlinFileCount: Int
        get() = files.count { it.extension == "kt" }

    val filesAsMap: Map<String, String>
        get() = linkedMapOf<String, String>().apply {
            files.forEach { put(it.path, it.content) }
        }
}

sealed interface ComposeGenUiState {
    data object Idle : ComposeGenUiState
    data class Generating(
        val stageLabel: String,
        val elapsedSeconds: Int,
        val progressPercent: Int = 1,
        val receivedChars: Int = 0,
        val estimatedTokens: Int = 0,
        val partialPreview: String = ""
    ) : ComposeGenUiState
    data class Success(
        val structure: GeneratedComposeStructure,
        val providerName: String,
        val modelName: String,
        val durationSeconds: Int,
        val appliedToWorkspace: Boolean = false
    ) : ComposeGenUiState
    data class Error(
        val message: String,
        val isMissingApiKey: Boolean = false,
        val rawOutput: String? = null
    ) : ComposeGenUiState
}

object ComposeCodeGeneratorEngine {

    val presets: List<ComposeBlueprintPreset> = listOf(
        ComposeBlueprintPreset(
            id = "habit_tracker",
            title = "Habit Tracker",
            idea = "Build a daily habit tracker with streak counters, completion ring progress, category filters, and a quick-add dialog for new habits.",
            appName = "Streakly",
            packageSuffix = "streakly",
            architecture = ComposeArchitectureStyle.MVVM,
            features = setOf(
                ComposeFeatureModule.MATERIAL3_THEME,
                ComposeFeatureModule.STATE_FLOW,
                ComposeFeatureModule.ANIMATIONS,
                ComposeFeatureModule.SEARCH_FILTER
            )
        ),
        ComposeBlueprintPreset(
            id = "expense_split",
            title = "Expense Log",
            idea = "Create a clean personal expense tracker showing monthly budget progress, spending categories, recent transactions, and an add expense bottom sheet.",
            appName = "LedgerLite",
            packageSuffix = "ledgerlite",
            architecture = ComposeArchitectureStyle.MULTI_SCREEN,
            features = setOf(
                ComposeFeatureModule.MATERIAL3_THEME,
                ComposeFeatureModule.STATE_FLOW,
                ComposeFeatureModule.BOTTOM_NAV,
                ComposeFeatureModule.DARK_MODE
            )
        ),
        ComposeBlueprintPreset(
            id = "focus_timer",
            title = "Focus Timer",
            idea = "Design a Pomodoro focus timer with a circular countdown ring, work/break mode selector, session history list, and haptic-ready start/pause/reset controls.",
            appName = "FocusPulse",
            packageSuffix = "focuspulse",
            architecture = ComposeArchitectureStyle.SINGLE_SCREEN,
            features = setOf(
                ComposeFeatureModule.MATERIAL3_THEME,
                ComposeFeatureModule.ANIMATIONS,
                ComposeFeatureModule.DARK_MODE
            )
        ),
        ComposeBlueprintPreset(
            id = "recipe_book",
            title = "Recipe Book",
            idea = "Create a recipe organizer app with featured meal cards, prep time badges, ingredient checklists, search bar, and favorite bookmarking.",
            appName = "PantryNote",
            packageSuffix = "pantrynote",
            architecture = ComposeArchitectureStyle.MULTI_SCREEN,
            features = setOf(
                ComposeFeatureModule.MATERIAL3_THEME,
                ComposeFeatureModule.SEARCH_FILTER,
                ComposeFeatureModule.BOTTOM_NAV,
                ComposeFeatureModule.STATE_FLOW
            )
        )
    )

    val generationStages: List<String> = listOf(
        "Analyzing app requirements…",
        "Designing Jetpack Compose architecture…",
        "Generating Material 3 screens & state…",
        "Writing theme, Gradle & manifest files…"
    )

    fun stageForElapsed(seconds: Int): String {
        val idx = when {
            seconds < 3 -> 0
            seconds < 8 -> 1
            seconds < 16 -> 2
            else -> 3
        }
        return generationStages[idx]
    }

    fun buildSystemInstruction(): String = """
        You are an expert Android architect specializing in Kotlin and Jetpack Compose Material 3.
        Generate a complete, clean, idiomatic Jetpack Compose Android source code structure based on the user's app idea.
        ALWAYS respond with a SINGLE valid JSON object (no conversational prose outside JSON) matching this exact schema:
        ```json
        {
          "appName": "Short App Name",
          "packageName": "com.example.myapp",
          "summary": "2-3 sentence summary of the generated app and user flows.",
          "architectureNotes": "Brief explanation of how packages, state, and screens are organized.",
          "dependencies": [
            "androidx.compose.material3:material3",
            "androidx.lifecycle:lifecycle-viewmodel-compose"
          ],
          "suggestions": [
            "First helpful refinement prompt",
            "Second helpful refinement prompt",
            "Third helpful refinement prompt"
          ],
          "files": [
            {
              "path": "app/src/main/java/com/example/myapp/MainActivity.kt",
              "role": "Entry Point",
              "content": "..."
            }
          ]
        }
        ```
        Engineering rules:
        - Every Kotlin file must be valid, compilable Jetpack Compose Material 3 code with accurate imports and matching package declarations.
        - Use `ComponentActivity`, `enableEdgeToEdge()`, `Scaffold`, proper `WindowInsets`/padding, and accessible `contentDescription` attributes.
        - Enforce at least 48.dp touch targets for interactive controls and use `MaterialTheme.colorScheme` semantic tokens instead of hardcoded hex inside composables (define colors in `ui/theme/Color.kt` and `Theme.kt`).
        - Include `app/src/main/AndroidManifest.xml`, `app/src/main/res/values/strings.xml`, and `app/build.gradle.kts`.
        - When offline local storage or Room DB is requested, ALWAYS use KSP (`com.google.devtools.ksp` version `${RoomSchemaGenerator.KSP_PLUGIN_VERSION}`), NEVER KAPT, add Room runtime/ktx/compiler `${RoomSchemaGenerator.ROOM_VERSION}`, define `@Entity` tables, `@Dao` interfaces returning `Flow<List<T>>` with `suspend` writes, a `@Database` singleton, and Repository classes (never call DAOs directly from Composables).
        - Do NOT generate `index.html`, `style.css`, or `script.js`.
        - Do NOT recycle generic starter, counter, hello-world, or notepad boilerplate. Every screen, data model, color palette, icon, package name, and interactive flow MUST be uniquely tailored to the user's exact app idea.
        - Escape JSON strings properly (`\n`, `\"`, `\\`).
    """.trimIndent()

    fun buildUserPrompt(
        idea: String,
        appName: String,
        packageName: String,
        architecture: ComposeArchitectureStyle,
        features: Set<ComposeFeatureModule>,
        refinementInstruction: String? = null,
        existingFiles: List<GeneratedComposeFile> = emptyList()
    ): String = buildString {
        val safeName = appName.trim().ifBlank { extractAppNameFallback(idea) }
        val safePkg = sanitizePackageName(packageName.ifBlank { "com.example.${safeName.lowercase()}" })

        appendLine("App idea: ${idea.trim()}")
        appendLine("App name: $safeName")
        appendLine("Package name: $safePkg")
        appendLine("Architecture: ${architecture.label} — ${architecture.promptGuidance}")
        if (features.isNotEmpty()) {
            appendLine("Required capabilities:")
            features.forEach { feature ->
                appendLine("- ${feature.label}: ${feature.promptHint}")
            }
        }
        if (features.contains(ComposeFeatureModule.ROOM_DATABASE) || RoomSchemaGenerator.isRoomRequestedInPrompt(idea)) {
            val suggestedSchema = RoomSchemaGenerator.parseRoomEntitiesFromIdea(
                idea = idea,
                appName = safeName,
                packageName = safePkg
            )
            appendLine()
            appendLine(RoomSchemaGenerator.buildPromptGuidance(suggestedSchema))
        }
        if (!refinementInstruction.isNullOrBlank() && existingFiles.isNotEmpty()) {
            appendLine()
            appendLine("Refinement request: ${refinementInstruction.trim()}")
            appendLine("Existing project files to preserve and extend:")
            existingFiles.take(12).forEach { file ->
                appendLine("- ${file.path} (${file.role}, ${file.lineCount} lines)")
            }
            appendLine("Return the FULL updated JSON structure containing all retained and updated files.")
        } else {
            appendLine()
            appendLine("Generate a cohesive, ready-to-compile Jetpack Compose source structure with realistic interactive UI and clean modular Kotlin files.")
        }
    }.trim()

    fun sanitizePackageName(raw: String): String {
        val segments = raw.lowercase()
            .replace(Regex("[^a-z0-9._]"), "")
            .split('.')
            .map { seg ->
                val trimmed = seg.trim('_')
                when {
                    trimmed.isEmpty() -> ""
                    trimmed.first().isDigit() -> "app$trimmed"
                    else -> trimmed
                }
            }
            .filter { it.isNotBlank() }

        return when {
            segments.isEmpty() -> "com.example.composeapp"
            segments.size == 1 -> "com.example.${segments[0]}"
            else -> segments.joinToString(".")
        }
    }

    fun extractAppNameFallback(idea: String): String {
        val cleaned = idea.trim()
            .replace(Regex("^(build|create|design|make)\\s+(an?|the|me\\s+an?)\\s+", RegexOption.IGNORE_CASE), "")
            .replace(Regex("[^a-zA-Z0-9\\s]"), " ")
            .trim()
        val words = cleaned.split(Regex("\\s+")).filter { it.length > 1 }.take(2)
        return if (words.isEmpty()) {
            "ComposeApp"
        } else {
            words.joinToString(" ") { w -> w.replaceFirstChar { it.uppercaseChar() } }
        }
    }

    fun parseResponse(
        rawResponse: String,
        fallbackAppName: String,
        fallbackPackageName: String,
        includeRoomDatabase: Boolean = false,
        ideaHint: String = ""
    ): GeneratedComposeStructure? {
        val clean = rawResponse.trim()
        if (clean.isBlank()) return null

        val safeFallbackName = fallbackAppName.trim().ifBlank { "ComposeApp" }
        val safeFallbackPkg = sanitizePackageName(fallbackPackageName)

        // 1. Strict JSON parsing with rich metadata fields
        parseStructuredJson(
            clean = clean,
            fallbackAppName = safeFallbackName,
            fallbackPackageName = safeFallbackPkg,
            includeRoomDatabase = includeRoomDatabase,
            ideaHint = ideaHint
        )?.let { return it }

        // 2. Fallback to existing ProjectFileExtractor (supports fenced code blocks, ```file:path, etc.)
        val extracted = ProjectFileExtractor.extractDetailed(clean, preferNativeAndroid = true)
            ?: return null
        val normalizedMap = ProjectFileExtractor.normalizeExtractedFiles(
            rawFiles = extracted.files,
            preferNativeAndroid = true
        )
        if (normalizedMap.isEmpty()) return null

        val detectedPkg = ApkBuilder.detectMainActivityPackage(normalizedMap)
            .takeIf { it.isNotBlank() } ?: safeFallbackPkg
        val finalPkg = sanitizePackageName(detectedPkg)
        val enrichedMap = enrichWithRoomIfNeeded(
            files = normalizedMap,
            appName = safeFallbackName,
            packageName = finalPkg,
            includeRoomDatabase = includeRoomDatabase,
            ideaHint = ideaHint
        )

        val fileSpecs = enrichedMap.map { (path, content) ->
            GeneratedComposeFile(
                path = path,
                role = inferFileRole(path, content),
                content = content
            )
        }.sortedWith(compareBy({ fileSortWeight(it.path) }, { it.path.lowercase() }))

        return GeneratedComposeStructure(
            appName = safeFallbackName,
            packageName = finalPkg,
            summary = extracted.summary?.takeIf { it.isNotBlank() }
                ?: "Generated a Jetpack Compose Material 3 source structure with ${fileSpecs.size} project files.",
            architectureNotes = if (RoomSchemaGenerator.detectRoomUsage(enrichedMap)) {
                "Organized with Kotlin Compose UI, Room offline SQLite database (KSP), Repository layer, and Material 3 theme."
            } else {
                "Organized with Kotlin Compose UI, Material 3 theming, and Gradle/Manifest configuration."
            },
            dependencies = extractDependenciesFromGradle(enrichedMap),
            files = fileSpecs,
            suggestions = extracted.suggestions.ifEmpty { defaultRefinementSuggestions() }.take(4)
        )
    }

    private fun parseStructuredJson(
        clean: String,
        fallbackAppName: String,
        fallbackPackageName: String,
        includeRoomDatabase: Boolean = false,
        ideaHint: String = ""
    ): GeneratedComposeStructure? {
        val jsonCandidate = ProjectFileExtractor.extractJsonObject(clean)
        if (jsonCandidate.isBlank()) return null

        val attempts = listOf(jsonCandidate, sanitizeControlCharsInJsonStrings(jsonCandidate))
        for (candidate in attempts) {
            val result = runCatching {
                val root = AppJson.parseToJsonElement(candidate) as? JsonObject ?: return@runCatching null
                val filesArray = root["files"] as? JsonArray ?: return@runCatching null

                val rawMap = linkedMapOf<String, String>()
                val explicitRoles = mutableMapOf<String, String>()
                filesArray.forEach { el ->
                    val obj = el as? JsonObject ?: return@forEach
                    val path = obj.optCleanString("path").trim().trimStart('/').replace('\\', '/')
                    if (path.isNotBlank() && obj.containsKey("content")) {
                        val content = obj.optCleanString("content")
                        rawMap[path] = content
                        val role = obj.optCleanString("role").trim()
                        if (role.isNotBlank()) explicitRoles[path] = role
                    }
                }
                if (rawMap.isEmpty()) return@runCatching null

                val normalizedMap = ProjectFileExtractor.normalizeExtractedFiles(
                    rawFiles = rawMap,
                    preferNativeAndroid = true
                )

                val appName = root.optCleanString("appName").trim().ifBlank { fallbackAppName }
                val packageName = sanitizePackageName(
                    root.optCleanString("packageName").trim().ifBlank { fallbackPackageName }
                )
                val enrichedMap = enrichWithRoomIfNeeded(
                    files = normalizedMap,
                    appName = appName,
                    packageName = packageName,
                    includeRoomDatabase = includeRoomDatabase,
                    ideaHint = ideaHint
                )

                val fileSpecs = enrichedMap.map { (path, content) ->
                    GeneratedComposeFile(
                        path = path,
                        role = explicitRoles[path] ?: inferFileRole(path, content),
                        content = content
                    )
                }.sortedWith(compareBy({ fileSortWeight(it.path) }, { it.path.lowercase() }))

                val summary = root.optCleanString("summary").trim().ifBlank {
                    "Generated $appName with ${fileSpecs.size} Jetpack Compose project files."
                }
                val architectureNotes = root.optCleanString("architectureNotes").trim().ifBlank {
                    if (RoomSchemaGenerator.detectRoomUsage(enrichedMap)) {
                        "Clean Jetpack Compose Material 3 structure with Room offline storage (KSP), DAOs, Repositories, UI, and theme packages."
                    } else {
                        "Clean Jetpack Compose Material 3 structure with separated UI, state, and theme packages."
                    }
                }
                val parsedDeps = (root["dependencies"] as? JsonArray)?.mapNotNull { item ->
                    runCatching { item.jsonPrimitive.content.trim() }.getOrNull()?.takeIf { it.isNotBlank() }
                }.orEmpty()
                val gradleDeps = extractDependenciesFromGradle(enrichedMap)
                val dependencies = (parsedDeps + gradleDeps).distinct().ifEmpty { gradleDeps }

                val suggestions = (root["suggestions"] as? JsonArray)?.mapNotNull { item ->
                    runCatching { item.jsonPrimitive.content.trim() }.getOrNull()?.takeIf { it.isNotBlank() }
                }.orEmpty().ifEmpty { defaultRefinementSuggestions() }.take(4)

                GeneratedComposeStructure(
                    appName = appName,
                    packageName = packageName,
                    summary = summary,
                    architectureNotes = architectureNotes,
                    dependencies = dependencies,
                    files = fileSpecs,
                    suggestions = suggestions
                )
            }.getOrNull()
            if (result != null) return result
        }
        return null
    }

    private fun enrichWithRoomIfNeeded(
        files: Map<String, String>,
        appName: String,
        packageName: String,
        includeRoomDatabase: Boolean,
        ideaHint: String
    ): LinkedHashMap<String, String> {
        val working = LinkedHashMap<String, String>(files)
        val hasRoom = RoomSchemaGenerator.detectRoomUsage(working)
        val hasDatabaseClass = RoomSchemaGenerator.hasRoomDatabaseDefinition(working)
        if (includeRoomDatabase && !hasDatabaseClass) {
            val schema = RoomSchemaGenerator.parseRoomEntitiesFromIdea(
                idea = ideaHint.ifBlank { appName },
                appName = appName,
                packageName = packageName
            )
            RoomSchemaGenerator.generateRoomSchemaFiles(schema).forEach { (path, content) ->
                if (!working.containsKey(path)) {
                    working[path] = content
                }
            }
        }
        return if (includeRoomDatabase || hasRoom) {
            RoomSchemaGenerator.ensureRoomGradleSupport(working, fallbackPackage = packageName)
        } else {
            working
        }
    }

    fun inferFileRole(path: String, content: String = ""): String {
        val lower = path.lowercase()
        return when {
            lower.endsWith("mainactivity.kt") -> "Entry Point"
            lower.endsWith("androidmanifest.xml") -> "Manifest"
            lower.endsWith("strings.xml") -> "Resources"
            lower.endsWith("build.gradle.kts") || lower.endsWith("build.gradle") -> "Gradle"
            lower.endsWith("settings.gradle.kts") -> "Gradle"
            lower.contains("/theme/") || lower.endsWith("theme.kt") || lower.endsWith("color.kt") || lower.endsWith("type.kt") -> "Theme"
            lower.endsWith("viewmodel.kt") || content.contains(": ViewModel(") -> "ViewModel"
            lower.contains("/nav") || lower.endsWith("navigation.kt") -> "Navigation"
            lower.contains("/screen") || lower.endsWith("screen.kt") -> "Screen UI"
            lower.contains("/component") -> "Component"
            lower.endsWith("database.kt") && content.contains("@Database") -> "Room Database"
            lower.endsWith("dao.kt") || content.contains("@Dao") -> "Room DAO"
            lower.contains("/entity/") || content.contains("@Entity") -> "Room Entity"
            lower.endsWith("repository.kt") -> "Repository"
            lower.contains("/schemas/") && lower.endsWith(".json") -> "Room Schema"
            lower.contains("/data/") || lower.contains("/model/") -> "Data Layer"
            lower.endsWith(".xml") -> "XML Resource"
            lower.endsWith(".kt") && content.contains("@Composable") -> "Composable UI"
            lower.endsWith(".kt") -> "Kotlin Source"
            else -> "Config"
        }
    }

    private fun fileSortWeight(path: String): Int {
        val lower = path.lowercase()
        return when {
            lower.endsWith("mainactivity.kt") -> 0
            lower.endsWith("viewmodel.kt") -> 1
            lower.contains("/screens/") || lower.endsWith("screen.kt") -> 2
            lower.contains("/components/") -> 3
            lower.endsWith("database.kt") -> 4
            lower.contains("/entity/") || lower.endsWith("entity.kt") -> 5
            lower.contains("/dao/") || lower.endsWith("dao.kt") -> 6
            lower.endsWith("repository.kt") -> 7
            lower.contains("/data/") || lower.contains("/model/") -> 8
            lower.contains("/theme/") -> 9
            lower.endsWith(".kt") -> 10
            lower.contains("/schemas/") && lower.endsWith(".json") -> 11
            lower.endsWith("androidmanifest.xml") -> 12
            lower.endsWith("strings.xml") -> 13
            lower.endsWith(".kts") -> 14
            else -> 15
        }
    }

    private fun extractDependenciesFromGradle(files: Map<String, String>): List<String> {
        val gradle = files.entries.firstOrNull {
            it.key.equals("app/build.gradle.kts", ignoreCase = true) ||
                it.key.equals("app/build.gradle", ignoreCase = true)
        }?.value.orEmpty()
        if (gradle.isBlank()) return emptyList()
        val regex = Regex("""implementation\(\s*"([^"]+)"\s*\)""")
        return regex.findAll(gradle).map { it.groupValues[1] }.distinct().take(8).toList()
    }

    private fun defaultRefinementSuggestions(): List<String> = listOf(
        "Add a Material 3 dark mode toggle in the top bar",
        "Add smooth AnimatedVisibility state transitions",
        "Extract reusable cards into ui/components/",
        "Add search and filter chips for the main list"
    )

    private fun sanitizeControlCharsInJsonStrings(input: String): String {
        val sb = StringBuilder(input.length + 32)
        var inString = false
        var escaped = false
        for (ch in input) {
            if (!inString) {
                if (ch == '"') inString = true
                sb.append(ch)
            } else {
                if (escaped) {
                    sb.append(ch)
                    escaped = false
                } else {
                    when (ch) {
                        '\\' -> {
                            sb.append(ch)
                            escaped = true
                        }
                        '"' -> {
                            inString = false
                            sb.append(ch)
                        }
                        '\n' -> sb.append("\\n")
                        '\r' -> sb.append("\\r")
                        '\t' -> sb.append("\\t")
                        else -> sb.append(ch)
                    }
                }
            }
        }
        return sb.toString()
    }
}
