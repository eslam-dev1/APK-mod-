package com.example.apkgod.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import java.util.Locale

enum class PromptTemplateCategory(val id: String, val label: String) {
    ALL("all", "All"),
    PRODUCTIVITY("productivity", "Productivity"),
    ECOMMERCE("ecommerce", "E-Commerce"),
    UTILITIES("utilities", "Utilities"),
    CHATBOT("chatbot", "AI Chatbots"),
    DASHBOARD("dashboard", "Dashboards"),
    MEDIA_SOCIAL("media_social", "Social & Media"),
    GAMES_TOOLS("games_tools", "Games"),
    CUSTOM("custom", "My Saved");

    companion object {
        fun fromId(id: String?): PromptTemplateCategory =
            entries.firstOrNull { it.id == id } ?: PRODUCTIVITY
    }
}

enum class PromptTemplateDifficulty(val id: String, val label: String) {
    STARTER("starter", "Starter"),
    PRO("pro", "Pro"),
    FULL_APP("full_app", "Full App");

    companion object {
        fun fromId(id: String?): PromptTemplateDifficulty =
            entries.firstOrNull { it.id == id } ?: STARTER
    }
}

data class TemplatePlaceholder(
    val key: String,
    val label: String,
    val defaultValue: String
)

data class PromptTemplate(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: PromptTemplateCategory,
    val targetType: ProjectTargetType,
    val difficulty: PromptTemplateDifficulty,
    val estimatedMinutes: Int,
    val tags: List<String>,
    val promptBody: String,
    val placeholders: List<TemplatePlaceholder> = emptyList(),
    val isFeatured: Boolean = false,
    val isCustom: Boolean = false
)

object PromptTemplateCatalog {

    private val PLACEHOLDER_REGEX = Regex("""\{\{([A-Z0-9_]{2,32})\}\}""")

    val builtInTemplates: List<PromptTemplate> = listOf(
        PromptTemplate(
            id = "ecom_modern_storefront",
            title = "Modern Storefront & Cart",
            subtitle = "Product grid, category filters, quick-view sheet, and slide-over shopping bag.",
            category = PromptTemplateCategory.ECOMMERCE,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.FULL_APP,
            estimatedMinutes = 4,
            tags = listOf("Cart", "Filters", "Checkout"),
            isFeatured = true,
            placeholders = listOf(
                TemplatePlaceholder("STORE_NAME", "Store name", "Atelier Goods"),
                TemplatePlaceholder("NICHE", "Product niche", "minimal homewares and ceramics"),
                TemplatePlaceholder("ACCENT_STYLE", "Visual accent", "warm terracotta and cream")
            ),
            promptBody = """
                Build a polished, mobile-first e-commerce storefront web app called "{{STORE_NAME}}" selling {{NICHE}} with a {{ACCENT_STYLE}} aesthetic.
                Include:
                - Sticky header with brand wordmark, live search input, and cart icon showing item count badge.
                - Featured hero banner with primary CTA and smooth scroll to catalog.
                - Horizontal category filter chips (All, New Arrivals, Bestsellers, Sale) and price sort toggle.
                - Responsive product card grid with crisp SVG/CSS product artwork, star ratings, stock badge, and quick Add to Cart button.
                - Product detail modal with variant selector (size/finish), quantity stepper, and full description.
                - Slide-over shopping cart drawer with subtotal, shipping estimate, promo code field (e.g. SAVE10), and instant mock checkout confirmation state.
                - Persist cart contents in localStorage and keep all UI interactive with clean micro-animations.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "ecom_sneaker_drop_android",
            title = "Drop Store & Checkout App",
            subtitle = "Native Android product feed, wishlist toggles, size picker, and order tracker.",
            category = PromptTemplateCategory.ECOMMERCE,
            targetType = ProjectTargetType.NATIVE_ANDROID,
            difficulty = PromptTemplateDifficulty.FULL_APP,
            estimatedMinutes = 5,
            tags = listOf("Android", "Wishlist", "Orders"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "SoleDrop"),
                TemplatePlaceholder("PRODUCT_TYPE", "Product focus", "limited-edition sneakers")
            ),
            promptBody = """
                Build a native Android Material 3 app called "{{APP_NAME}}" for browsing and ordering {{PRODUCT_TYPE}}.
                Include:
                - Home drop feed with countdown banner, horizontal brand filter chips, and crisp cards.
                - Product detail screen with size selector grid, favorite/wishlist toggle, and Add to Bag button.
                - Bag screen with item quantity controls, tax/shipping calculation, and order confirmation screen.
                - Clean MainActivity and helper Kotlin files using modern Android UI patterns with dark and light contrast.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "chat_support_concierge",
            title = "AI Support Concierge Chat",
            subtitle = "Streaming-style chat bubbles, suggested replies, typing indicator, and feedback.",
            category = PromptTemplateCategory.CHATBOT,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 3,
            tags = listOf("Streaming", "Quick Replies", "History"),
            isFeatured = true,
            placeholders = listOf(
                TemplatePlaceholder("BOT_NAME", "Assistant name", "Nova Desk"),
                TemplatePlaceholder("DOMAIN", "Support domain", "SaaS billing, setup, and troubleshooting")
            ),
            promptBody = """
                Build a sleek, responsive chatbot web app called "{{BOT_NAME}}" specialized in {{DOMAIN}}.
                Include:
                - Clean conversation thread with distinct user and assistant bubbles, avatars, timestamps, and markdown-style code/list rendering.
                - Typing animation and simulated token-by-token streaming replies powered by smart local intent matching.
                - Quick-reply starter chips above the composer (e.g., Check Plan, Reset Password, Contact Human, API Docs).
                - Copy response button, thumbs-up/down feedback state, and a sidebar/drawer for switching or clearing conversation threads.
                - Sticky composer with auto-growing textarea, Enter-to-send, Stop generating toggle, and localStorage history persistence.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "chat_companion_android",
            title = "Study & Prompt Bot App",
            subtitle = "Native Android chat assistant with persona switcher, saved prompts, and voice-ready bar.",
            category = PromptTemplateCategory.CHATBOT,
            targetType = ProjectTargetType.NATIVE_ANDROID,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 4,
            tags = listOf("Android", "Personas", "Bookmarks"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "TutorChat"),
                TemplatePlaceholder("TOPIC", "Main topic", "coding, math, and exam prep")
            ),
            promptBody = """
                Build a native Android chatbot app called "{{APP_NAME}}" focused on {{TOPIC}}.
                Include:
                - Top bar with persona selector chips (Concise, Tutor, Reviewer) that adapt response tone.
                - Scrollable message list with rounded chat bubbles, timestamps, and bookmark/star actions.
                - Input bar with send button, quick prompt chips, and clear-chat confirmation dialog.
                - Local persistence of recent messages and bookmarked answers.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "dash_saas_analytics",
            title = "SaaS Revenue & KPI Dashboard",
            subtitle = "Interactive metric cards, revenue chart, cohort table, and timeframe switcher.",
            category = PromptTemplateCategory.DASHBOARD,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.FULL_APP,
            estimatedMinutes = 4,
            tags = listOf("Charts", "KPIs", "Filters"),
            isFeatured = true,
            placeholders = listOf(
                TemplatePlaceholder("PRODUCT_NAME", "Dashboard title", "PulseMetrics"),
                TemplatePlaceholder("PRIMARY_METRIC", "Headline metric", "Monthly Recurring Revenue (MRR)"),
                TemplatePlaceholder("THEME_TONE", "Color palette", "deep slate with emerald and amber accents")
            ),
            promptBody = """
                Build a high-clarity analytics dashboard web app called "{{PRODUCT_NAME}}" focused on {{PRIMARY_METRIC}} using a {{THEME_TONE}} visual system.
                Include:
                - Collapsible navigation sidebar (Overview, Revenue, Customers, Alerts) adapted cleanly to a mobile drawer.
                - Timeframe segmented control (7D, 30D, 90D, 1Y) that dynamically updates every chart and KPI card.
                - 4 KPI stat cards with delta percentage pills and mini SVG sparklines.
                - Main interactive revenue line/area chart and channel breakdown donut chart rendered with crisp SVG and hover/tap tooltips.
                - Searchable, sortable recent transactions table with status badges (Paid, Pending, Refunded) and CSV export button.
                - Dark/light mode toggle persisted in localStorage.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "dash_personal_finance_android",
            title = "Personal Finance Tracker",
            subtitle = "Native Android expense log, monthly budget rings, category totals, and quick add sheet.",
            category = PromptTemplateCategory.DASHBOARD,
            targetType = ProjectTargetType.NATIVE_ANDROID,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 4,
            tags = listOf("Android", "Budget", "Expenses"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "LedgerFlow"),
                TemplatePlaceholder("CURRENCY", "Currency symbol", "USD ($)")
            ),
            promptBody = """
                Build a native Android personal finance dashboard app called "{{APP_NAME}}" using {{CURRENCY}}.
                Include:
                - Summary card displaying current balance, monthly income vs. spending bar, and savings rate.
                - Category budget breakdown cards (Food, Transit, Bills, Fun) with progress indicators.
                - Quick-add transaction modal supporting income/expense toggle, amount, category, and note.
                - Recent activity list with swipe/button delete and instant totals recalculation.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "prod_kanban_board",
            title = "Kanban Sprint Board",
            subtitle = "Multi-column task workflow, priority badges, inline edit, search, and progress summary.",
            category = PromptTemplateCategory.PRODUCTIVITY,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 3,
            tags = listOf("Tasks", "Kanban", "Drag/Move"),
            placeholders = listOf(
                TemplatePlaceholder("BOARD_NAME", "Board name", "Launch Sprint"),
                TemplatePlaceholder("WORKFLOW", "Columns", "Backlog, In Progress, Review, Done")
            ),
            promptBody = """
                Build a polished Kanban task board web app called "{{BOARD_NAME}}" with columns: {{WORKFLOW}}.
                Include:
                - Compact header with completion progress bar, search box, priority filter chips, and New Task button.
                - Task cards showing title, short description, priority pill (Low/Med/High), due date tag, and quick Move Left/Right buttons plus drag-and-drop on desktop.
                - Create/Edit task modal with validation and delete confirmation.
                - Full localStorage persistence and sample starter tasks on first launch.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "prod_habit_streak_android",
            title = "Habit Streak & Focus Timer",
            subtitle = "Daily habit check-ins, streak counter cards, and built-in Pomodoro focus countdown.",
            category = PromptTemplateCategory.PRODUCTIVITY,
            targetType = ProjectTargetType.NATIVE_ANDROID,
            difficulty = PromptTemplateDifficulty.STARTER,
            estimatedMinutes = 3,
            tags = listOf("Android", "Habits", "Timer"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "Cadence"),
                TemplatePlaceholder("FOCUS_MINUTES", "Default focus mins", "25")
            ),
            promptBody = """
                Build a native Android habit tracker and focus app called "{{APP_NAME}}".
                Include:
                - Daily completion progress header and active streak badge.
                - Checkable habit list with ability to add new custom habits and delete existing ones.
                - Built-in {{FOCUS_MINUTES}}-minute Pomodoro countdown timer with Start, Pause, and Reset controls.
                - Calm, high-contrast Material 3 aesthetic with generous spacing and tactile status states.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "media_music_player",
            title = "Ambient Music & Podcast Player",
            subtitle = "Curated playlists, animated waveform visualizer, queue drawer, and playback controls.",
            category = PromptTemplateCategory.MEDIA_SOCIAL,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 3,
            tags = listOf("Audio", "Visualizer", "Queue"),
            placeholders = listOf(
                TemplatePlaceholder("BRAND_NAME", "Player name", "WaveDeck"),
                TemplatePlaceholder("MOOD", "Audio theme", "lo-fi beats, coding ambient, and tech podcasts")
            ),
            promptBody = """
                Build a sleek audio player web app called "{{BRAND_NAME}}" tailored for {{MOOD}}.
                Include:
                - Now Playing hero card with generated gradient cover art, live Canvas/Web Audio API soundwave visualizer (using gentle synthesized ambient audio so play actually works offline!), scrubber bar, and elapsed/remaining time.
                - Play/Pause, Next/Previous, Shuffle, Repeat, and Volume controls.
                - Switchable playlist grid and interactive Up Next queue list with favorite toggles.
                - Mini sticky bottom player bar when browsing playlists.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "media_recipe_planner",
            title = "Recipe Feed & Meal Planner",
            subtitle = "Visual recipe cards, dietary tags, serving scaler, and weekly grocery checklist.",
            category = PromptTemplateCategory.MEDIA_SOCIAL,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.FULL_APP,
            estimatedMinutes = 4,
            tags = listOf("Recipes", "Scaler", "Groceries"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "TableCraft"),
                TemplatePlaceholder("CUISINE_FOCUS", "Cuisine focus", "quick Mediterranean and weeknight bowls")
            ),
            promptBody = """
                Build a bright, inviting recipe & meal planner web app called "{{APP_NAME}}" specializing in {{CUISINE_FOCUS}}.
                Include:
                - Search bar and dietary filter chips (All, High-Protein, Vegan, Under 20m, Gluten-Free).
                - Recipe cards with prep time, calories, rating, and Save to Favorites heart button.
                - Recipe detail drawer with dynamic serving size stepper that recalculates all ingredient quantities live, step-by-step cook checklist, and Add Missing Ingredients to Grocery List button.
                - Dedicated Grocery List view with grouped checkable items and localStorage persistence.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "game_trivia_arena",
            title = "Trivia Quiz Arena",
            subtitle = "Category picker, countdown timer, combo streaks, instant feedback, and scoreboard.",
            category = PromptTemplateCategory.GAMES_TOOLS,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.STARTER,
            estimatedMinutes = 3,
            tags = listOf("Quiz", "Timer", "Leaderboard"),
            placeholders = listOf(
                TemplatePlaceholder("GAME_TITLE", "Game title", "QuizPulse"),
                TemplatePlaceholder("TOPICS", "Quiz topics", "Science, History, Tech, and Pop Culture")
            ),
            promptBody = """
                Build an energetic trivia quiz game web app called "{{GAME_TITLE}}" covering {{TOPICS}}.
                Include:
                - Topic selector screen with difficulty pills (Easy, Medium, Hard) and personal best badge.
                - Active question view with animated 15-second countdown ring, score & streak multiplier, and clear green/red answer reveal feedback with short explanations.
                - Results summary screen with accuracy percentage, missed-question review list, local high-score leaderboard, and instant Play Again button.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "tool_unit_converter_android",
            title = "Unit & Currency Converter Pro",
            subtitle = "Instant two-way calculator across length, weight, temp, data, and offline rates.",
            category = PromptTemplateCategory.UTILITIES,
            targetType = ProjectTargetType.NATIVE_ANDROID,
            difficulty = PromptTemplateDifficulty.STARTER,
            estimatedMinutes = 2,
            tags = listOf("Android", "Utility", "Calculator"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "QuickConvert"),
                TemplatePlaceholder("CATEGORIES", "Unit categories", "Length, Weight, Temperature, Speed, and Storage")
            ),
            promptBody = """
                Build a clean, fast native Android utility app called "{{APP_NAME}}" supporting {{CATEGORIES}}.
                Include:
                - Horizontal category selector tabs with Material icons.
                - Large numeric input card, From/To unit pickers, and one-tap Swap Units button.
                - Live conversion result card with Copy Value button and a quick-reference comparison list below.
                - Recent conversion history saved locally with clear button.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "util_json_regex_lab",
            title = "JSON Formatter & Regex Lab",
            subtitle = "Prettify, validate, diff JSON payloads, and live-test regex patterns with highlights.",
            category = PromptTemplateCategory.UTILITIES,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 3,
            tags = listOf("JSON", "Regex", "DevTools"),
            placeholders = listOf(
                TemplatePlaceholder("TOOL_NAME", "Tool name", "DevKit Lab"),
                TemplatePlaceholder("DEFAULT_MODE", "Default tab", "JSON Formatter")
            ),
            promptBody = """
                Build a crisp, dark-first developer utility web app called "{{TOOL_NAME}}" opening on the {{DEFAULT_MODE}} tab.
                Include:
                - Segmented tool switcher: JSON Formatter/Validator, Regex Tester, Base64/URL Encoder, and Timestamp Converter.
                - Split-pane responsive editor with syntax highlighting, exact error line indicator, minify/prettify buttons, and one-click Copy.
                - Live Regex tester with flag toggles (g, i, m), highlighted match preview, and capture-group breakdown list.
                - Sample payload buttons and localStorage auto-save so snippets survive refresh.
            """.trimIndent()
        ),
        PromptTemplate(
            id = "util_qr_clipboard_suite",
            title = "QR Generator & Clipboard Vault",
            subtitle = "Generate custom QR codes, save reusable snippets, and export PNG cards instantly.",
            category = PromptTemplateCategory.UTILITIES,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.STARTER,
            estimatedMinutes = 2,
            tags = listOf("QR Code", "Clipboard", "Utility"),
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "SnapUtils"),
                TemplatePlaceholder("ACCENT_COLOR", "Accent color", "emerald teal")
            ),
            promptBody = """
                Build a fast, mobile-first utility web app called "{{APP_NAME}}" styled with {{ACCENT_COLOR}} accents.
                Include:
                - QR Code generator for URLs, Wi-Fi credentials, plain text, and contact vCards with color picker, margin control, and Download PNG button using pure Canvas/JS.
                - Saved Clipboard Vault where users can store, tag, search, pin, and one-tap copy frequent text snippets.
                - Quick character/word counter and URL slug generator drawer.
                - All data persisted locally in localStorage with zero external network dependency.
            """.trimIndent()
        )
    )

    fun filter(
        templates: List<PromptTemplate>,
        category: PromptTemplateCategory,
        query: String,
        targetFilter: ProjectTargetType? = null,
        favoriteIds: Set<String> = emptySet(),
        favoritesOnly: Boolean = false
    ): List<PromptTemplate> {
        val selectedSet = if (category == PromptTemplateCategory.ALL) emptySet() else setOf(category)
        return filterByCategories(
            templates = templates,
            categories = selectedSet,
            query = query,
            targetFilter = targetFilter,
            favoriteIds = favoriteIds,
            favoritesOnly = favoritesOnly
        )
    }

    fun filterByCategories(
        templates: List<PromptTemplate>,
        categories: Set<PromptTemplateCategory>,
        query: String,
        targetFilter: ProjectTargetType? = null,
        favoriteIds: Set<String> = emptySet(),
        favoritesOnly: Boolean = false
    ): List<PromptTemplate> {
        val activeCategories = categories.filter { it != PromptTemplateCategory.ALL }.toSet()
        val trimmedQuery = query.trim().lowercase(Locale.US)
        return templates.filter { template ->
            val matchesCategory = if (activeCategories.isEmpty()) {
                true
            } else {
                activeCategories.any { cat ->
                    if (cat == PromptTemplateCategory.CUSTOM) template.isCustom
                    else template.category == cat
                }
            }
            val matchesTarget = targetFilter == null || template.targetType == targetFilter
            val matchesFavorite = !favoritesOnly || template.id in favoriteIds
            val matchesQuery = matchesSearchQuery(template, trimmedQuery)
            matchesCategory && matchesTarget && matchesFavorite && matchesQuery
        }
    }

    fun categoryCounts(
        templates: List<PromptTemplate>,
        query: String = "",
        targetFilter: ProjectTargetType? = null,
        favoriteIds: Set<String> = emptySet(),
        favoritesOnly: Boolean = false
    ): Map<PromptTemplateCategory, Int> {
        val trimmedQuery = query.trim().lowercase(Locale.US)
        val scoped = templates.filter { template ->
            val matchesTarget = targetFilter == null || template.targetType == targetFilter
            val matchesFavorite = !favoritesOnly || template.id in favoriteIds
            matchesTarget && matchesFavorite && matchesSearchQuery(template, trimmedQuery)
        }
        return PromptTemplateCategory.entries.associateWith { category ->
            when (category) {
                PromptTemplateCategory.ALL -> scoped.size
                PromptTemplateCategory.CUSTOM -> scoped.count { it.isCustom }
                else -> scoped.count { it.category == category }
            }
        }
    }

    private fun matchesSearchQuery(template: PromptTemplate, trimmedQuery: String): Boolean {
        if (trimmedQuery.isEmpty()) return true
        return template.title.lowercase(Locale.US).contains(trimmedQuery) ||
            template.subtitle.lowercase(Locale.US).contains(trimmedQuery) ||
            template.category.label.lowercase(Locale.US).contains(trimmedQuery) ||
            template.tags.any { it.lowercase(Locale.US).contains(trimmedQuery) } ||
            template.promptBody.lowercase(Locale.US).contains(trimmedQuery)
    }

    fun renderPrompt(
        template: PromptTemplate,
        overrides: Map<String, String> = emptyMap()
    ): String {
        var result = template.promptBody
        template.placeholders.forEach { placeholder ->
            val replacement = overrides[placeholder.key]?.trim()?.takeIf { it.isNotEmpty() }
                ?: placeholder.defaultValue
            result = result.replace("{{${placeholder.key}}}", replacement)
        }
        return result.trim()
    }

    fun extractPlaceholders(rawPrompt: String): List<TemplatePlaceholder> {
        val seen = LinkedHashSet<String>()
        return PLACEHOLDER_REGEX.findAll(rawPrompt).mapNotNull { match ->
            val key = match.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
            if (!seen.add(key)) return@mapNotNull null
            val prettyLabel = key.split('_')
                .filter { it.isNotEmpty() }
                .joinToString(" ") { part ->
                    part.lowercase(Locale.US).replaceFirstChar { it.titlecase(Locale.US) }
                }
            TemplatePlaceholder(
                key = key,
                label = prettyLabel,
                defaultValue = prettyLabel
            )
        }.toList()
    }
}

object PromptTemplateStateCodec {

    fun encodeFavoriteIds(ids: Set<String>): String {
        val arr = buildJsonArray {
            ids.sorted().forEach { id ->
                val clean = id.trim()
                if (clean.isNotEmpty()) add(clean)
            }
        }
        return arr.toString()
    }

    fun decodeFavoriteIds(rawJson: String?): Set<String> {
        if (rawJson.isNullOrBlank()) return emptySet()
        val arr = runCatching { AppJson.parseToJsonElement(rawJson) as? JsonArray }.getOrNull()
            ?: return emptySet()
        return arr.mapNotNull {
            (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() }
        }.toSet()
    }

    fun encodeCustomTemplates(templates: List<PromptTemplate>): String {
        val arr = buildJsonArray {
            templates.forEach { template ->
                add(
                    buildJsonObject {
                        put("id", template.id)
                        put("title", template.title)
                        put("subtitle", template.subtitle)
                        put("category", template.category.id)
                        put("targetType", template.targetType.id)
                        put("difficulty", template.difficulty.id)
                        put("estimatedMinutes", template.estimatedMinutes)
                        putJsonArray("tags") {
                            template.tags.forEach { add(it) }
                        }
                        put("promptBody", template.promptBody)
                        putJsonArray("placeholders") {
                            template.placeholders.forEach { ph ->
                                add(
                                    buildJsonObject {
                                        put("key", ph.key)
                                        put("label", ph.label)
                                        put("defaultValue", ph.defaultValue)
                                    }
                                )
                            }
                        }
                    }
                )
            }
        }
        return arr.toString()
    }

    fun decodeCustomTemplates(rawJson: String?): List<PromptTemplate> {
        if (rawJson.isNullOrBlank()) return emptyList()
        val arr = runCatching { AppJson.parseToJsonElement(rawJson) as? JsonArray }.getOrNull()
            ?: return emptyList()
        return arr.mapNotNull { element ->
            val obj = element as? JsonObject ?: return@mapNotNull null
            val id = (obj["id"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val title = (obj["title"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val promptBody = (obj["promptBody"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            if (id.isEmpty() || title.isEmpty() || promptBody.isEmpty()) return@mapNotNull null

            val subtitle = (obj["subtitle"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
            val category = PromptTemplateCategory.fromId((obj["category"] as? JsonPrimitive)?.contentOrNull)
            val targetType = ProjectTargetType.fromId((obj["targetType"] as? JsonPrimitive)?.contentOrNull)
            val difficulty = PromptTemplateDifficulty.fromId((obj["difficulty"] as? JsonPrimitive)?.contentOrNull)
            val estimatedMinutes = ((obj["estimatedMinutes"] as? JsonPrimitive)?.intOrNull ?: 3).coerceIn(1, 30)
            val tags = (obj["tags"] as? JsonArray)
                ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull?.trim()?.takeIf { s -> s.isNotEmpty() } }
                ?.take(5)
                .orEmpty()
            val placeholders = (obj["placeholders"] as? JsonArray)
                ?.mapNotNull { phEl ->
                    val phObj = phEl as? JsonObject ?: return@mapNotNull null
                    val key = (phObj["key"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty()
                    if (key.isEmpty()) return@mapNotNull null
                    val label = (phObj["label"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifEmpty { key }
                    val defaultVal = (phObj["defaultValue"] as? JsonPrimitive)?.contentOrNull?.trim().orEmpty().ifEmpty { label }
                    TemplatePlaceholder(key = key, label = label, defaultValue = defaultVal)
                }
                .orEmpty()

            PromptTemplate(
                id = id,
                title = title,
                subtitle = subtitle,
                category = category,
                targetType = targetType,
                difficulty = difficulty,
                estimatedMinutes = estimatedMinutes,
                tags = tags,
                promptBody = promptBody,
                placeholders = placeholders,
                isFeatured = false,
                isCustom = true
            )
        }
    }
}
