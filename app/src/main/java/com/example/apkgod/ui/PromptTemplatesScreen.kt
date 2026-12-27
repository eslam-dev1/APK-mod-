package com.example.apkgod.ui

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.apkgod.data.ProjectTargetType
import com.example.apkgod.data.PromptTemplate
import com.example.apkgod.data.PromptTemplateCatalog
import com.example.apkgod.data.PromptTemplateCategory
import com.example.apkgod.data.PromptTemplateDifficulty
import com.example.apkgod.ui.theme.LocalAppAccentPalette
import com.example.apkgod.viewmodel.MainViewModel
import java.util.UUID

@Composable
fun PromptTemplatesScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val favoriteIds by viewModel.favoriteTemplateIds.collectAsStateWithLifecycle()
    val customTemplates by viewModel.customPromptTemplates.collectAsStateWithLifecycle()
    val activeTargetType by viewModel.projectTargetType.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val accentPalette = LocalAppAccentPalette.current
    val isLightMode = MaterialTheme.colorScheme.background.luminance() > 0.5f

    var selectedCategoryNamesCsv by rememberSaveable { mutableStateOf("") }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var favoritesOnly by rememberSaveable { mutableStateOf(false) }
    var selectedTargetFilterName by rememberSaveable { mutableStateOf<String?>(null) }
    var previewingTemplate by remember { mutableStateOf<PromptTemplate?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }
    var pendingDeleteTemplate by remember { mutableStateOf<PromptTemplate?>(null) }

    val selectedCategories = remember(selectedCategoryNamesCsv) {
        if (selectedCategoryNamesCsv.isBlank()) {
            emptySet()
        } else {
            selectedCategoryNamesCsv.split(',')
                .mapNotNull { name ->
                    PromptTemplateCategory.entries.firstOrNull {
                        it.name == name && it != PromptTemplateCategory.ALL
                    }
                }
                .toSet()
        }
    }
    val selectedTargetFilter = remember(selectedTargetFilterName) {
        selectedTargetFilterName?.let { name ->
            ProjectTargetType.entries.firstOrNull { it.name == name }
        }
    }

    val allTemplates = remember(customTemplates) {
        customTemplates + PromptTemplateCatalog.builtInTemplates
    }
    val categoryCounts = remember(
        allTemplates,
        searchQuery,
        selectedTargetFilter,
        favoriteIds,
        favoritesOnly
    ) {
        PromptTemplateCatalog.categoryCounts(
            templates = allTemplates,
            query = searchQuery,
            targetFilter = selectedTargetFilter,
            favoriteIds = favoriteIds,
            favoritesOnly = favoritesOnly
        )
    }
    val filteredTemplates = remember(
        allTemplates,
        selectedCategories,
        searchQuery,
        selectedTargetFilter,
        favoriteIds,
        favoritesOnly
    ) {
        PromptTemplateCatalog.filterByCategories(
            templates = allTemplates,
            categories = selectedCategories,
            query = searchQuery,
            targetFilter = selectedTargetFilter,
            favoriteIds = favoriteIds,
            favoritesOnly = favoritesOnly
        )
    }
    val featuredTemplates = remember(allTemplates) {
        allTemplates.filter { it.isFeatured }
    }
    val isCustomOnlySelected = selectedCategories == setOf(PromptTemplateCategory.CUSTOM)
    val hasActiveFilter = selectedCategories.isNotEmpty() ||
        searchQuery.isNotBlank() ||
        favoritesOnly ||
        selectedTargetFilter != null

    fun setCategories(next: Set<PromptTemplateCategory>) {
        selectedCategoryNamesCsv = next
            .filter { it != PromptTemplateCategory.ALL }
            .joinToString(",") { it.name }
    }

    fun clearAllFilters() {
        selectedCategoryNamesCsv = ""
        searchQuery = ""
        favoritesOnly = false
        selectedTargetFilterName = null
    }

    val cardBorder = if (isLightMode) {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.85f))
    }
    val cardShadow = if (isLightMode) 4.dp else 0.dp

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        val isWide = maxWidth >= 660.dp
        val isCompact = maxWidth < 360.dp
        val horizontalPadding = if (isCompact) 12.dp else 16.dp

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = horizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Hero Header Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(
                    1.dp,
                    accentPalette.primary.copy(alpha = if (isLightMode) 0.28f else 0.35f)
                ),
                shadowElevation = if (isLightMode) 6.dp else 0.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                colors = listOf(
                                    accentPalette.primary.copy(alpha = if (isLightMode) 0.14f else 0.18f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(16.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accentPalette.primary.copy(alpha = 0.18f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Prompt templates",
                                    tint = accentPalette.primary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Prompt Starter Library",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Launch e-commerce, chatbots, dashboards & more in one tap.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            HeroStatPill(
                                label = "${allTemplates.size} templates",
                                icon = Icons.Default.AutoAwesome,
                                modifier = Modifier.weight(1f)
                            )
                            HeroStatPill(
                                label = "${favoriteIds.size} saved",
                                icon = Icons.Default.Bookmark,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = { showCreateDialog = true },
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accentPalette.primary,
                                    contentColor = accentPalette.onPrimary
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("create_custom_template_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (isCompact) "New" else "Create",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        text = "Search e-commerce, chatbot, KPI, quiz...",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = "Search templates",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { searchQuery = "" },
                            modifier = Modifier.testTag("clear_template_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Clear search",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                    focusedBorderColor = accentPalette.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("template_search_input")
            )

            // Category Filter Chips (Multi-select with live counts)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter by category",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (selectedCategories.isEmpty()) {
                            "Tap to select one or more"
                        } else {
                            "${selectedCategories.size} selected"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (selectedCategories.isEmpty()) {
                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        } else {
                            accentPalette.primary
                        },
                        fontWeight = if (selectedCategories.isEmpty()) FontWeight.Normal else FontWeight.SemiBold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PromptTemplateCategory.entries.forEach { category ->
                        val isAll = category == PromptTemplateCategory.ALL
                        val isSelected = if (isAll) {
                            selectedCategories.isEmpty()
                        } else {
                            category in selectedCategories
                        }
                        val count = categoryCounts[category] ?: 0
                        val tint = categoryTint(category, accentPalette.primary)
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                if (isAll) {
                                    setCategories(emptySet())
                                } else {
                                    val next = selectedCategories.toMutableSet().apply {
                                        if (!add(category)) remove(category)
                                    }
                                    setCategories(next)
                                }
                            },
                            label = {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = category.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                    Surface(
                                        shape = CircleShape,
                                        color = if (isSelected) {
                                            tint.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)
                                        }
                                    ) {
                                        Text(
                                            text = "$count",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isSelected) tint else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                        )
                                    }
                                }
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(category),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                selectedContainerColor = tint.copy(alpha = if (isLightMode) 0.14f else 0.18f),
                                selectedLabelColor = tint,
                                selectedLeadingIconColor = tint
                            ),
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.65f),
                                selectedBorderColor = tint.copy(alpha = 0.7f),
                                selectedBorderWidth = 1.25.dp
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("template_category_${category.id}")
                        )
                    }
                }

                // Secondary quick filter pills: Favorites + Platform target
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = favoritesOnly,
                        onClick = { favoritesOnly = !favoritesOnly },
                        label = { Text("Saved Only", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = if (favoritesOnly) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accentPalette.primary.copy(alpha = 0.16f),
                            selectedLabelColor = accentPalette.primary,
                            selectedLeadingIconColor = accentPalette.primary
                        ),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("template_filter_favorites")
                    )
                    FilterChip(
                        selected = selectedTargetFilter == ProjectTargetType.WEB_APP,
                        onClick = {
                            selectedTargetFilterName =
                                if (selectedTargetFilter == ProjectTargetType.WEB_APP) null else ProjectTargetType.WEB_APP.name
                        },
                        label = { Text("Web App", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Language,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("template_filter_web")
                    )
                    FilterChip(
                        selected = selectedTargetFilter == ProjectTargetType.NATIVE_ANDROID,
                        onClick = {
                            selectedTargetFilterName =
                                if (selectedTargetFilter == ProjectTargetType.NATIVE_ANDROID) null else ProjectTargetType.NATIVE_ANDROID.name
                        },
                        label = { Text("Native Android", maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Android,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("template_filter_android")
                    )
                    if (hasActiveFilter) {
                        TextButton(
                            onClick = { clearAllFilters() },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("reset_template_filters_button")
                        ) {
                            Text("Clear all", fontWeight = FontWeight.SemiBold)
                        }
                    }
                }

                // Active category removal pills when one or more categories are active
                AnimatedVisibility(visible = selectedCategories.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Active:",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        selectedCategories.forEach { cat ->
                            val tint = categoryTint(cat, accentPalette.primary)
                            Surface(
                                onClick = { setCategories(selectedCategories - cat) },
                                shape = CircleShape,
                                color = tint.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, tint.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("remove_active_category_${cat.id}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = cat.label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = tint,
                                        maxLines = 1
                                    )
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove ${cat.label} filter",
                                        tint = tint,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Featured Quick-Start Spotlight (shown when browsing unfiltered All)
            AnimatedVisibility(visible = !hasActiveFilter && featuredTemplates.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Most Popular Starters",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "1-tap build",
                            style = MaterialTheme.typography.labelSmall,
                            color = accentPalette.primary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        featuredTemplates.forEach { featured ->
                            FeaturedStarterTile(
                                template = featured,
                                onQuickBuild = {
                                    viewModel.launchPromptTemplate(featured, autoSend = true)
                                },
                                onCustomize = { previewingTemplate = featured }
                            )
                        }
                    }
                }
            }

            // Section Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = when {
                        selectedCategories.isEmpty() -> "All Templates (${filteredTemplates.size})"
                        selectedCategories.size == 1 -> "${selectedCategories.first().label} (${filteredTemplates.size})"
                        else -> "Filtered (${filteredTemplates.size})"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Active: ${activeTargetType.displayName}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Empty State or Responsive Cards
            if (filteredTemplates.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = cardBorder,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (isCustomOnlySelected) {
                                Icons.Default.EditNote
                            } else {
                                Icons.Default.Search
                            },
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Text(
                            text = if (isCustomOnlySelected && customTemplates.isEmpty()) {
                                "No saved custom templates yet"
                            } else {
                                "No matching templates"
                            },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isCustomOnlySelected && customTemplates.isEmpty()) {
                                "Create reusable prompts with {{PLACEHOLDERS}} for your favorite app patterns."
                            } else {
                                "Try clearing search or toggling category chips."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (isCustomOnlySelected && customTemplates.isEmpty()) {
                            Button(
                                onClick = { showCreateDialog = true },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Create Template")
                            }
                        } else {
                            OutlinedButton(
                                onClick = { clearAllFilters() },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) {
                                Text("Clear Filters")
                            }
                        }
                    }
                }
            } else if (isWide) {
                filteredTemplates.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        pair.forEach { template ->
                            PromptTemplateCard(
                                template = template,
                                isFavorite = template.id in favoriteIds,
                                cardBorder = cardBorder,
                                cardShadow = cardShadow,
                                onToggleFavorite = { viewModel.toggleFavoriteTemplate(template.id) },
                                onCustomize = { previewingTemplate = template },
                                onQuickBuild = { viewModel.launchPromptTemplate(template, autoSend = true) },
                                onDelete = if (template.isCustom) {
                                    { pendingDeleteTemplate = template }
                                } else null,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (pair.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                filteredTemplates.forEach { template ->
                    PromptTemplateCard(
                        template = template,
                        isFavorite = template.id in favoriteIds,
                        cardBorder = cardBorder,
                        cardShadow = cardShadow,
                        onToggleFavorite = { viewModel.toggleFavoriteTemplate(template.id) },
                        onCustomize = { previewingTemplate = template },
                        onQuickBuild = { viewModel.launchPromptTemplate(template, autoSend = true) },
                        onDelete = if (template.isCustom) {
                            { pendingDeleteTemplate = template }
                        } else null,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }

    // Customize & Preview Modal
    previewingTemplate?.let { template ->
        TemplateCustomizeDialog(
            template = template,
            activeTargetType = activeTargetType,
            onDismiss = { previewingTemplate = null },
            onCopy = { rendered ->
                copyPromptToClipboard(context, template.title, rendered)
                viewModel.showToast("Prompt copied to clipboard")
            },
            onLoadIntoChat = { rendered ->
                previewingTemplate = null
                viewModel.launchPromptTemplate(template, renderedPrompt = rendered, autoSend = false)
            },
            onGenerateNow = { rendered ->
                previewingTemplate = null
                viewModel.launchPromptTemplate(template, renderedPrompt = rendered, autoSend = true)
            }
        )
    }

    // Create Custom Template Modal
    if (showCreateDialog) {
        CreateCustomTemplateDialog(
            defaultTargetType = activeTargetType,
            onDismiss = { showCreateDialog = false },
            onSave = { newTemplate ->
                showCreateDialog = false
                viewModel.saveCustomPromptTemplate(newTemplate)
            }
        )
    }

    // Delete Confirmation Dialog
    pendingDeleteTemplate?.let { target ->
        AlertDialog(
            onDismissRequest = { pendingDeleteTemplate = null },
            title = { Text("Delete Template?") },
            text = { Text("Remove \"${target.title}\" from your saved templates?") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteCustomPromptTemplate(target.id)
                        pendingDeleteTemplate = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingDeleteTemplate = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
        modifier = modifier.heightIn(min = 40.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun FeaturedStarterTile(
    template: PromptTemplate,
    onQuickBuild: () -> Unit,
    onCustomize: () -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    Surface(
        onClick = onCustomize,
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentPalette.primary.copy(alpha = 0.35f)),
        modifier = Modifier
            .width(232.dp)
            .testTag("featured_template_${template.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(categoryTint(template.category, accentPalette.primary).copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(template.category),
                        contentDescription = null,
                        tint = categoryTint(template.category, accentPalette.primary),
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.category.label.uppercase(),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = categoryTint(template.category, accentPalette.primary),
                        maxLines = 1
                    )
                    Text(
                        text = template.targetType.displayName,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = template.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = template.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Button(
                onClick = onQuickBuild,
                shape = RoundedCornerShape(10.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = accentPalette.primary,
                    contentColor = accentPalette.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
            ) {
                Icon(Icons.Default.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Quick Start", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

@Composable
private fun PromptTemplateCard(
    template: PromptTemplate,
    isFavorite: Boolean,
    cardBorder: BorderStroke,
    cardShadow: androidx.compose.ui.unit.Dp,
    onToggleFavorite: () -> Unit,
    onCustomize: () -> Unit,
    onQuickBuild: () -> Unit,
    onDelete: (() -> Unit)?,
    modifier: Modifier = Modifier
) {
    val accentPalette = LocalAppAccentPalette.current
    val tintColor = categoryTint(template.category, accentPalette.primary)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = cardBorder,
        shadowElevation = cardShadow,
        modifier = modifier.testTag("template_card_${template.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(tintColor.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = categoryIcon(template.category),
                        contentDescription = template.category.label,
                        tint = tintColor,
                        modifier = Modifier.size(20.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = template.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MetaBadge(
                            text = if (template.targetType == ProjectTargetType.WEB_APP) "Web" else "Android",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            bg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                        )
                        MetaBadge(
                            text = template.difficulty.label,
                            color = tintColor,
                            bg = tintColor.copy(alpha = 0.12f)
                        )
                        if (template.isCustom) {
                            MetaBadge(
                                text = "Custom",
                                color = accentPalette.primary,
                                bg = accentPalette.primary.copy(alpha = 0.14f)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_template_${template.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Delete ${template.title}",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("favorite_template_${template.id}")
                    ) {
                        Icon(
                            imageVector = if (isFavorite) Icons.Default.Bookmark else Icons.Default.BookmarkBorder,
                            contentDescription = if (isFavorite) "Remove bookmark" else "Bookmark template",
                            tint = if (isFavorite) accentPalette.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Text(
                text = template.subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Schedule,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                    Text(
                        text = "~${template.estimatedMinutes}m",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                template.tags.take(3).forEach { tag ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = tag,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onCustomize,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("customize_template_${template.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Customize", fontSize = 12.sp, maxLines = 1)
                }
                Button(
                    onClick = onQuickBuild,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentPalette.primary,
                        contentColor = accentPalette.onPrimary
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("build_template_${template.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Build", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun MetaBadge(text: String, color: Color, bg: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = bg
    ) {
        Text(
            text = text,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            color = color,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
private fun TemplateCustomizeDialog(
    template: PromptTemplate,
    activeTargetType: ProjectTargetType,
    onDismiss: () -> Unit,
    onCopy: (String) -> Unit,
    onLoadIntoChat: (String) -> Unit,
    onGenerateNow: (String) -> Unit
) {
    val accentPalette = LocalAppAccentPalette.current
    val placeholderValues = remember(template.id) {
        mutableStateMapOf<String, String>().apply {
            template.placeholders.forEach { put(it.key, it.defaultValue) }
        }
    }
    val renderedPrompt = PromptTemplateCatalog.renderPrompt(template, placeholderValues)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = template.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = if (activeTargetType != template.targetType) {
                        "Switches target to ${template.targetType.displayName}"
                    } else {
                        "Target: ${template.targetType.displayName}"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = accentPalette.primary
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (template.placeholders.isNotEmpty()) {
                    Text(
                        text = "Customize details",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    template.placeholders.forEach { ph ->
                        OutlinedTextField(
                            value = placeholderValues[ph.key].orEmpty(),
                            onValueChange = { placeholderValues[ph.key] = it },
                            label = { Text(ph.label) },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prompt Preview",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    TextButton(
                        onClick = { onCopy(renderedPrompt) },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Copy", fontSize = 12.sp)
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = renderedPrompt,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 16.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onLoadIntoChat(renderedPrompt) },
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("template_edit_in_chat_button")
                ) {
                    Text("Edit in Chat", maxLines = 1, fontSize = 12.sp)
                }
                Button(
                    onClick = { onGenerateNow(renderedPrompt) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accentPalette.primary,
                        contentColor = accentPalette.onPrimary
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("template_generate_now_button")
                ) {
                    Text("Generate", maxLines = 1, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Close")
            }
        }
    )
}

@Composable
private fun CreateCustomTemplateDialog(
    defaultTargetType: ProjectTargetType,
    onDismiss: () -> Unit,
    onSave: (PromptTemplate) -> Unit
) {
    val creatableCategories = remember {
        PromptTemplateCategory.entries.filter {
            it != PromptTemplateCategory.ALL && it != PromptTemplateCategory.CUSTOM
        }
    }
    var title by remember { mutableStateOf("") }
    var subtitle by remember { mutableStateOf("") }
    var promptBody by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(PromptTemplateCategory.ECOMMERCE) }
    var selectedTarget by remember { mutableStateOf(defaultTargetType) }
    var tagsInput by remember { mutableStateOf("") }
    val detectedPlaceholders = remember(promptBody) {
        PromptTemplateCatalog.extractPlaceholders(promptBody)
    }
    val canSave = title.trim().isNotEmpty() && promptBody.trim().length >= 10

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "Create Reusable Template",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 440.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Template Title *") },
                    placeholder = { Text("e.g., Fitness Booking App") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_template_title_input")
                )
                OutlinedTextField(
                    value = subtitle,
                    onValueChange = { subtitle = it },
                    label = { Text("Short Summary") },
                    placeholder = { Text("What screens & features it creates") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    creatableCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            label = { Text(cat.label, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                Text(
                    text = "Target Platform",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ProjectTargetType.entries.forEach { target ->
                        FilterChip(
                            selected = selectedTarget == target,
                            onClick = { selectedTarget = target },
                            label = { Text(target.displayName, maxLines = 1) },
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsInput,
                    onValueChange = { tagsInput = it },
                    label = { Text("Tags (comma separated)") },
                    placeholder = { Text("Booking, Calendar, Dark") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = promptBody,
                    onValueChange = { promptBody = it },
                    label = { Text("Prompt Body *") },
                    placeholder = { Text("Build {{APP_NAME}} with a dashboard, search, and...") },
                    minLines = 4,
                    maxLines = 8,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("custom_template_body_input")
                )
                if (detectedPlaceholders.isNotEmpty()) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Detected variables: ${detectedPlaceholders.joinToString { "{{${it.key}}}" }}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                } else {
                    Text(
                        text = "Tip: wrap dynamic fields in {{APP_NAME}} to customize before generating.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        confirmButton = {
            Button(
                enabled = canSave,
                onClick = {
                    val tags = tagsInput.split(',')
                        .map { it.trim() }
                        .filter { it.isNotEmpty() }
                        .take(4)
                    val newTemplate = PromptTemplate(
                        id = "custom_${UUID.randomUUID().toString().take(8)}",
                        title = title.trim(),
                        subtitle = subtitle.trim().ifEmpty { "Custom reusable app generation prompt" },
                        category = selectedCategory,
                        targetType = selectedTarget,
                        difficulty = PromptTemplateDifficulty.PRO,
                        estimatedMinutes = 3,
                        tags = if (tags.isEmpty()) listOf(selectedCategory.label) else tags,
                        promptBody = promptBody.trim(),
                        placeholders = detectedPlaceholders,
                        isFeatured = false,
                        isCustom = true
                    )
                    onSave(newTemplate)
                },
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag("save_custom_template_button")
            ) {
                Text("Save Template")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}

private fun categoryIcon(category: PromptTemplateCategory): ImageVector = when (category) {
    PromptTemplateCategory.ALL -> Icons.Default.AutoAwesome
    PromptTemplateCategory.PRODUCTIVITY -> Icons.Default.TaskAlt
    PromptTemplateCategory.ECOMMERCE -> Icons.Default.ShoppingBag
    PromptTemplateCategory.UTILITIES -> Icons.Default.Build
    PromptTemplateCategory.CHATBOT -> Icons.Default.SmartToy
    PromptTemplateCategory.DASHBOARD -> Icons.Default.Dashboard
    PromptTemplateCategory.MEDIA_SOCIAL -> Icons.Default.Restaurant
    PromptTemplateCategory.GAMES_TOOLS -> Icons.Default.SportsEsports
    PromptTemplateCategory.CUSTOM -> Icons.Default.Bookmark
}

private fun categoryTint(category: PromptTemplateCategory, fallback: Color): Color = when (category) {
    PromptTemplateCategory.PRODUCTIVITY -> Color(0xFF8B5CF6)
    PromptTemplateCategory.ECOMMERCE -> Color(0xFFF59E0B)
    PromptTemplateCategory.UTILITIES -> Color(0xFF14B8A6)
    PromptTemplateCategory.CHATBOT -> Color(0xFF3B82F6)
    PromptTemplateCategory.DASHBOARD -> Color(0xFF10B981)
    PromptTemplateCategory.MEDIA_SOCIAL -> Color(0xFFEC4899)
    PromptTemplateCategory.GAMES_TOOLS -> Color(0xFF06B6D4)
    else -> fallback
}

private fun copyPromptToClipboard(context: Context, label: String, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    clipboard?.setPrimaryClip(ClipData.newPlainText(label, text))
}
