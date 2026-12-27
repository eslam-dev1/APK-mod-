package com.example

import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.PromptTemplate
import com.example.apkgod.data.PromptTemplateCatalog
import com.example.apkgod.data.PromptTemplateCategory
import com.example.apkgod.data.PromptTemplateDifficulty
import com.example.apkgod.data.PromptTemplateStateCodec
import com.example.apkgod.data.TemplatePlaceholder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromptTemplateLibraryTest {

    @Test
    fun builtInCatalogCoversCoreUseCasesWithUniqueIds() {
        val templates = PromptTemplateCatalog.builtInTemplates
        assertTrue(templates.size >= 10)
        assertEquals(templates.size, templates.map { it.id }.toSet().size)

        val categories = templates.map { it.category }.toSet()
        assertTrue(PromptTemplateCategory.PRODUCTIVITY in categories)
        assertTrue(PromptTemplateCategory.ECOMMERCE in categories)
        assertTrue(PromptTemplateCategory.UTILITIES in categories)
        assertTrue(PromptTemplateCategory.CHATBOT in categories)
        assertTrue(PromptTemplateCategory.DASHBOARD in categories)
        assertEquals("AI Chatbots", PromptTemplateCategory.CHATBOT.label)
        assertTrue(templates.any { it.isFeatured })

        templates.forEach { t ->
            assertTrue("Title required for ${t.id}", t.title.isNotBlank())
            assertTrue("Prompt body required for ${t.id}", t.promptBody.length >= 40)
            assertTrue("Estimated minutes positive for ${t.id}", t.estimatedMinutes > 0)
        }
    }

    @Test
    fun multiCategoryFilterAndCategoryCountsStayAccurate() {
        val all = PromptTemplateCatalog.builtInTemplates
        val counts = PromptTemplateCatalog.categoryCounts(all)
        assertEquals(all.size, counts[PromptTemplateCategory.ALL])
        assertTrue((counts[PromptTemplateCategory.UTILITIES] ?: 0) >= 3)
        assertTrue((counts[PromptTemplateCategory.ECOMMERCE] ?: 0) >= 2)
        assertTrue((counts[PromptTemplateCategory.PRODUCTIVITY] ?: 0) >= 2)
        assertTrue((counts[PromptTemplateCategory.CHATBOT] ?: 0) >= 2)

        val selected = setOf(PromptTemplateCategory.UTILITIES, PromptTemplateCategory.CHATBOT)
        val filtered = PromptTemplateCatalog.filterByCategories(all, selected, "")
        assertEquals(
            (counts[PromptTemplateCategory.UTILITIES] ?: 0) + (counts[PromptTemplateCategory.CHATBOT] ?: 0),
            filtered.size
        )
        assertTrue(filtered.all { it.category in selected })

        val androidCounts = PromptTemplateCatalog.categoryCounts(
            all,
            targetFilter = ProjectTargetType.NATIVE_ANDROID
        )
        assertEquals(
            all.count { it.targetType == ProjectTargetType.NATIVE_ANDROID },
            androidCounts[PromptTemplateCategory.ALL]
        )
        assertTrue((androidCounts[PromptTemplateCategory.UTILITIES] ?: 0) == 1)
    }

    @Test
    fun filterSupportsCategoryTargetFavoritesAndSearchQuery() {
        val custom = PromptTemplate(
            id = "custom_crm",
            title = "Mini CRM Leads",
            subtitle = "Pipeline tracker",
            category = PromptTemplateCategory.DASHBOARD,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.PRO,
            estimatedMinutes = 3,
            tags = listOf("Sales", "Leads"),
            promptBody = "Build a CRM pipeline.",
            isCustom = true
        )
        val all = listOf(custom) + PromptTemplateCatalog.builtInTemplates

        assertEquals(all.size, PromptTemplateCatalog.filter(all, PromptTemplateCategory.ALL, "").size)
        assertEquals(
            listOf("custom_crm"),
            PromptTemplateCatalog.filter(all, PromptTemplateCategory.CUSTOM, "").map { it.id }
        )

        val ecommerceOnly = PromptTemplateCatalog.filter(all, PromptTemplateCategory.ECOMMERCE, "")
        assertTrue(ecommerceOnly.isNotEmpty())
        assertTrue(ecommerceOnly.all { it.category == PromptTemplateCategory.ECOMMERCE })

        val androidOnly = PromptTemplateCatalog.filter(
            all,
            PromptTemplateCategory.ALL,
            "",
            targetFilter = ProjectTargetType.NATIVE_ANDROID
        )
        assertTrue(androidOnly.isNotEmpty())
        assertTrue(androidOnly.all { it.targetType == ProjectTargetType.NATIVE_ANDROID })

        val favs = setOf("ecom_modern_storefront", "custom_crm")
        val favFiltered = PromptTemplateCatalog.filter(
            all,
            PromptTemplateCategory.ALL,
            "",
            favoriteIds = favs,
            favoritesOnly = true
        )
        assertEquals(favs, favFiltered.map { it.id }.toSet())

        val searched = PromptTemplateCatalog.filter(all, PromptTemplateCategory.ALL, "kanban")
        assertTrue(searched.any { it.id == "prod_kanban_board" })
    }

    @Test
    fun renderPromptReplacesPlaceholdersWithOverridesOrDefaults() {
        val template = PromptTemplate(
            id = "t1",
            title = "Store",
            subtitle = "Test",
            category = PromptTemplateCategory.ECOMMERCE,
            targetType = ProjectTargetType.WEB_APP,
            difficulty = PromptTemplateDifficulty.STARTER,
            estimatedMinutes = 2,
            tags = emptyList(),
            promptBody = "Build {{APP_NAME}} using {{STYLE}} theme.",
            placeholders = listOf(
                TemplatePlaceholder("APP_NAME", "App name", "ShopMate"),
                TemplatePlaceholder("STYLE", "Style", "dark amber")
            )
        )

        val defaults = PromptTemplateCatalog.renderPrompt(template)
        assertEquals("Build ShopMate using dark amber theme.", defaults)

        val overridden = PromptTemplateCatalog.renderPrompt(
            template,
            mapOf("APP_NAME" to "VeloShop", "STYLE" to "   ")
        )
        assertEquals("Build VeloShop using dark amber theme.", overridden)
    }

    @Test
    fun extractPlaceholdersFindsUniqueValidTokens() {
        val extracted = PromptTemplateCatalog.extractPlaceholders(
            "Build {{APP_NAME}} with {{PRIMARY_COLOR}} and reuse {{APP_NAME}}. Ignore {{bad}}."
        )
        assertEquals(listOf("APP_NAME", "PRIMARY_COLOR"), extracted.map { it.key })
        assertEquals("App Name", extracted.first().label)
    }

    @Test
    fun stateCodecRoundTripsFavoritesAndCustomTemplatesSafely() {
        val favs = setOf("ecom_modern_storefront", "dash_saas_analytics")
        val encodedFavs = PromptTemplateStateCodec.encodeFavoriteIds(favs)
        assertEquals(favs, PromptTemplateStateCodec.decodeFavoriteIds(encodedFavs))
        assertTrue(PromptTemplateStateCodec.decodeFavoriteIds("not-json").isEmpty())

        val custom = listOf(
            PromptTemplate(
                id = "custom_1",
                title = "Booking App",
                subtitle = "Appointments & calendar",
                category = PromptTemplateCategory.PRODUCTIVITY,
                targetType = ProjectTargetType.NATIVE_ANDROID,
                difficulty = PromptTemplateDifficulty.PRO,
                estimatedMinutes = 4,
                tags = listOf("Calendar", "Bookings"),
                promptBody = "Build {{APP_NAME}} appointment scheduler.",
                placeholders = listOf(TemplatePlaceholder("APP_NAME", "App Name", "Slotly")),
                isCustom = true
            )
        )
        val encodedCustom = PromptTemplateStateCodec.encodeCustomTemplates(custom)
        val decoded = PromptTemplateStateCodec.decodeCustomTemplates(encodedCustom)
        assertEquals(1, decoded.size)
        assertEquals("custom_1", decoded[0].id)
        assertEquals("Booking App", decoded[0].title)
        assertEquals(ProjectTargetType.NATIVE_ANDROID, decoded[0].targetType)
        assertEquals(listOf("Calendar", "Bookings"), decoded[0].tags)
        assertEquals(listOf("APP_NAME"), decoded[0].placeholders.map { it.key })
        assertTrue(decoded[0].isCustom)
        assertFalse(decoded[0].isFeatured)
        assertTrue(PromptTemplateStateCodec.decodeCustomTemplates("{bad json").isEmpty())
    }
}
