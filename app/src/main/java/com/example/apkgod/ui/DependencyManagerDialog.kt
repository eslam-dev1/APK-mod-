package com.example.apkgod.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Extension
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

data class LibraryDependencyItem(
    val id: String,
    val name: String,
    val group: String,
    val artifact: String,
    val version: String,
    val description: String,
    val category: String,
    val gradleDependencySnippet: String
)

private val POPULAR_LIBRARY_DEPENDencies = listOf(
    LibraryDependencyItem(
        id = "androidx_core_ktx",
        name = "AndroidX Core KTX",
        group = "androidx.core",
        artifact = "core-ktx",
        version = "1.15.0",
        description = "Core Kotlin extensions for Android framework APIs.",
        category = "AndroidX",
        gradleDependencySnippet = "implementation(\"androidx.core:core-ktx:1.15.0\")"
    ),
    LibraryDependencyItem(
        id = "androidx_lifecycle_viewmodel_compose",
        name = "Lifecycle ViewModel Compose",
        group = "androidx.lifecycle",
        artifact = "lifecycle-viewmodel-compose",
        version = "2.8.7",
        description = "Integration of Jetpack ViewModels with Jetpack Compose.",
        category = "Lifecycle",
        gradleDependencySnippet = "implementation(\"androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7\")"
    ),
    LibraryDependencyItem(
        id = "androidx_navigation_compose",
        name = "Navigation Compose",
        group = "androidx.navigation",
        artifact = "navigation-compose",
        version = "2.8.5",
        description = "Type-safe navigation and routing for Jetpack Compose.",
        category = "Navigation",
        gradleDependencySnippet = "implementation(\"androidx.navigation:navigation-compose:2.8.5\")"
    ),
    LibraryDependencyItem(
        id = "room_runtime",
        name = "Room Database Runtime",
        group = "androidx.room",
        artifact = "room-runtime",
        version = "2.6.1",
        description = "SQLite object mapping library for local database persistence.",
        category = "Database",
        gradleDependencySnippet = "implementation(\"androidx.room:room-runtime:2.6.1\")\n    implementation(\"androidx.room:room-ktx:2.6.1\")\n    ksp(\"androidx.room:room-compiler:2.6.1\")"
    ),
    LibraryDependencyItem(
        id = "retrofit",
        name = "Retrofit HTTP Client",
        group = "com.squareup.retrofit2",
        artifact = "retrofit",
        version = "2.11.0",
        description = "Type-safe HTTP client for Android and Java by Square.",
        category = "Networking",
        gradleDependencySnippet = "implementation(\"com.squareup.retrofit2:retrofit:2.11.0\")\n    implementation(\"com.squareup.retrofit2:converter-kotlinx-serialization:2.11.0\")"
    ),
    LibraryDependencyItem(
        id = "coil_compose",
        name = "Coil Image Loader",
        group = "io.coil-kt.coil3",
        artifact = "coil-compose",
        version = "3.0.4",
        description = "Coroutine-first image loading library for Jetpack Compose.",
        category = "Media",
        gradleDependencySnippet = "implementation(\"io.coil-kt.coil3:coil-compose:3.0.4\")\n    implementation(\"io.coil-kt.coil3:coil-network-okhttp:3.0.4\")"
    ),
    LibraryDependencyItem(
        id = "kotlinx_serialization_json",
        name = "Kotlinx Serialization JSON",
        group = "org.jetbrains.kotlinx",
        artifact = "kotlinx-serialization-json",
        version = "1.7.3",
        description = "Kotlin multiplatform JSON serialization and deserialization.",
        category = "Serialization",
        gradleDependencySnippet = "implementation(\"org.jetbrains.kotlinx:kotlinx-serialization-json:1.7.3\")"
    ),
    LibraryDependencyItem(
        id = "kotlinx_coroutines_android",
        name = "Kotlinx Coroutines Android",
        group = "org.jetbrains.kotlinx",
        artifact = "kotlinx-coroutines-android",
        version = "1.9.0",
        description = "Coroutines support for asynchronous programming on Android.",
        category = "Async",
        gradleDependencySnippet = "implementation(\"org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0\")"
    ),
    LibraryDependencyItem(
        id = "vico_compose",
        name = "Vico Compose Charts",
        group = "com.patrykandpatryk.vico",
        artifact = "compose-m3",
        version = "2.0.0-alpha.1",
        description = "Lightweight, highly customizable chart library for Jetpack Compose.",
        category = "UI / Charts",
        gradleDependencySnippet = "implementation(\"com.patrykandpatryk.vico:compose-m3:2.0.0-alpha.1\")"
    )
)

@Composable
fun DependencyManagerDialog(
    isVisible: Boolean,
    projectFiles: Map<String, String>,
    onAddDependency: (dependencyName: String, snippet: String) -> Unit,
    onDismiss: () -> Unit
) {
    if (!isVisible) return

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("All") }
    val categories = remember { listOf("All", "AndroidX", "Lifecycle", "Navigation", "Database", "Networking", "Media", "Serialization", "Async", "UI / Charts") }

    val filteredLibraries = remember(searchQuery, selectedCategory) {
        POPULAR_LIBRARY_DEPENDencies.filter { lib ->
            val matchCategory = selectedCategory == "All" || lib.category.equals(selectedCategory, ignoreCase = true)
            val matchQuery = searchQuery.isBlank() ||
                lib.name.contains(searchQuery, ignoreCase = true) ||
                lib.group.contains(searchQuery, ignoreCase = true) ||
                lib.artifact.contains(searchQuery, ignoreCase = true) ||
                lib.description.contains(searchQuery, ignoreCase = true)
            matchCategory && matchQuery
        }
    }

    val buildGradleContent = projectFiles.entries.firstOrNull { it.key.endsWith("build.gradle.kts", ignoreCase = true) }?.value ?: ""

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        ResponsiveDialogSurface(
            maxWidth = 640.dp,
            modifier = Modifier.testTag("dependency_manager_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(38.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Extension,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Interactive Dependency Manager",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Search & inject Gradle dependencies into build.gradle.kts",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("close_dependency_dialog_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Search & Filter
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search libraries (e.g. room, retrofit, coil)...") },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("dependency_search_input")
                )

                // Category chips
                ScrollableTabRow(
                    selectedTabIndex = categories.indexOf(selectedCategory).coerceAtLeast(0),
                    edgePadding = 0.dp,
                    containerColor = Color.Transparent,
                    divider = {}
                ) {
                    categories.forEach { cat ->
                        Tab(
                            selected = selectedCategory == cat,
                            onClick = { selectedCategory = cat },
                            text = { Text(cat, fontSize = 12.sp) }
                        )
                    }
                }

                // Library List
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(380.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(filteredLibraries, key = { it.id }) { lib ->
                        val isAlreadyAdded = buildGradleContent.contains(lib.group, ignoreCase = true) ||
                            buildGradleContent.contains(lib.artifact, ignoreCase = true)

                        Card(
                            shape = RoundedCornerShape(12.dp),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = lib.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${lib.group}:${lib.artifact}:${lib.version}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontFamily = androidx.compose.ui.text.font.FontFamily.Monospace
                                        )
                                    }

                                    Button(
                                        onClick = {
                                            onAddDependency(lib.name, lib.gradleDependencySnippet)
                                        },
                                        enabled = !isAlreadyAdded,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                        modifier = Modifier.testTag("add_dep_${lib.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (isAlreadyAdded) Icons.Default.Check else Icons.Default.Add,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(if (isAlreadyAdded) "Added" else "Add Dependency", fontSize = 12.sp)
                                    }
                                }

                                Text(
                                    text = lib.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
