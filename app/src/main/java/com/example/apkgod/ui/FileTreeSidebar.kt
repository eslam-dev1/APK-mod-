package com.example.apkgod.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

sealed interface FileTreeNode {
    data class FileEntry(
        val name: String,
        val path: String,
        val extension: String
    ) : FileTreeNode

    data class DirectoryEntry(
        val name: String,
        val path: String,
        val children: List<FileTreeNode>,
        val fileCount: Int
    ) : FileTreeNode
}

object FileTreeBuilder {

    /**
     * Builds a nested file hierarchy tree from a set of file paths (e.g., "app/src/main/MainActivity.kt").
     * Preserves the exact original path in FileEntry.path for dictionary lookups.
     */
    fun buildTree(paths: Set<String>): List<FileTreeNode> {
        val pathPairs = paths.map { original ->
            val clean = original.trimStart('/')
            clean to original
        }
        return buildSubTree(pathPairs, "")
    }

    private fun buildSubTree(
        items: List<Pair<String, String>>,
        currentPrefix: String
    ): List<FileTreeNode> {
        val directFiles = mutableListOf<Pair<String, String>>()
        val subDirectories = mutableMapOf<String, MutableList<Pair<String, String>>>()

        items.forEach { (relPath, originalPath) ->
            val slashIndex = relPath.indexOf('/')
            if (slashIndex == -1) {
                directFiles.add(relPath to originalPath)
            } else {
                val dirName = relPath.substring(0, slashIndex)
                val remaining = relPath.substring(slashIndex + 1)
                subDirectories.getOrPut(dirName) { mutableListOf() }.add(remaining to originalPath)
            }
        }

        val result = mutableListOf<FileTreeNode>()

        // 1. Sub-directories sorted alphabetically
        subDirectories.entries.sortedBy { it.key.lowercase() }.forEach { (dirName, subItems) ->
            val dirFullPath = if (currentPrefix.isEmpty()) dirName else "$currentPrefix/$dirName"
            val children = buildSubTree(subItems, dirFullPath)
            val count = countFiles(children)
            result.add(
                FileTreeNode.DirectoryEntry(
                    name = dirName,
                    path = dirFullPath,
                    children = children,
                    fileCount = count
                )
            )
        }

        // 2. Direct files sorted alphabetically
        directFiles.sortedBy { it.first.lowercase() }.forEach { (fileName, originalPath) ->
            result.add(
                FileTreeNode.FileEntry(
                    name = fileName,
                    path = originalPath,
                    extension = fileName.substringAfterLast('.', "").lowercase()
                )
            )
        }

        return result
    }

    fun countFiles(nodes: List<FileTreeNode>): Int {
        var count = 0
        nodes.forEach { node ->
            when (node) {
                is FileTreeNode.FileEntry -> count++
                is FileTreeNode.DirectoryEntry -> count += node.fileCount
            }
        }
        return count
    }
}

@Composable
fun FileTreeSidebar(
    projectFiles: Map<String, String>,
    activeFilePath: String,
    onSelectFile: (String) -> Unit,
    onCreateFile: (String) -> Unit = {},
    onRenameFile: (oldPath: String, newPath: String) -> Unit = { _, _ -> },
    onDeleteFile: (String) -> Unit = {},
    onExportZip: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val treeNodes = remember(projectFiles.keys) {
        FileTreeBuilder.buildTree(projectFiles.keys)
    }

    var showCreateDialog by remember { mutableStateOf(false) }
    var newFilePathInput by remember { mutableStateOf("") }
    var fileToRename by remember { mutableStateOf<String?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var fileToDelete by remember { mutableStateOf<String?>(null) }

    if (showCreateDialog) {
        AlertDialog(
            onDismissRequest = {
                showCreateDialog = false
                newFilePathInput = ""
            },
            title = { Text("Create New File", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Enter relative file path (e.g. src/utils.js, styles.css):",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newFilePathInput,
                        onValueChange = { newFilePathInput = it },
                        placeholder = { Text("newFile.js") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("create_file_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val clean = newFilePathInput.trim().trimStart('/')
                        if (clean.isNotBlank()) {
                            onCreateFile(clean)
                            showCreateDialog = false
                            newFilePathInput = ""
                        }
                    },
                    enabled = newFilePathInput.isNotBlank(),
                    modifier = Modifier.testTag("confirm_create_file_button")
                ) {
                    Text("Create")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    showCreateDialog = false
                    newFilePathInput = ""
                }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (fileToRename != null) {
        val targetOld = fileToRename!!
        AlertDialog(
            onDismissRequest = { fileToRename = null },
            title = { Text("Rename File", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Rename '$targetOld' to:",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = renameInput,
                        onValueChange = { renameInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("rename_file_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanNew = renameInput.trim().trimStart('/')
                        if (cleanNew.isNotBlank()) {
                            onRenameFile(targetOld, cleanNew)
                            fileToRename = null
                        }
                    },
                    enabled = renameInput.isNotBlank() && renameInput.trim().trimStart('/') != targetOld,
                    modifier = Modifier.testTag("confirm_rename_file_button")
                ) {
                    Text("Rename")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToRename = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (fileToDelete != null) {
        val targetDelete = fileToDelete!!
        AlertDialog(
            onDismissRequest = { fileToDelete = null },
            title = { Text("Delete File", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "Are you sure you want to delete '$targetDelete'? This action cannot be undone.",
                    fontSize = 13.sp
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        onDeleteFile(targetDelete)
                        fileToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_file_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { fileToDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
        modifier = modifier.testTag("file_tree_sidebar")
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .padding(vertical = 8.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "PROJECT FILES",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "(${projectFiles.size})",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Medium,
                        fontFamily = FontFamily.Monospace,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    if (onExportZip != null) {
                        IconButton(
                            onClick = onExportZip,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("file_tree_export_zip_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Archive,
                                contentDescription = "Export or Share Workspace ZIP",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            newFilePathInput = ""
                            showCreateDialog = true
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("sidebar_create_file_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Create New File",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                modifier = Modifier.padding(bottom = 4.dp)
            )

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                items(treeNodes, key = { node ->
                    when (node) {
                        is FileTreeNode.FileEntry -> "file_${node.path}"
                        is FileTreeNode.DirectoryEntry -> "dir_${node.path}"
                    }
                }) { node ->
                    FileTreeNodeItem(
                        node = node,
                        activeFilePath = activeFilePath,
                        depth = 0,
                        onSelectFile = onSelectFile,
                        onInitiateRename = { path ->
                            renameInput = path
                            fileToRename = path
                        },
                        onInitiateDelete = { path ->
                            fileToDelete = path
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun FileTreeNodeItem(
    node: FileTreeNode,
    activeFilePath: String,
    depth: Int,
    onSelectFile: (String) -> Unit,
    onInitiateRename: (String) -> Unit = {},
    onInitiateDelete: (String) -> Unit = {}
) {
    when (node) {
        is FileTreeNode.FileEntry -> {
            val isSelected = node.path == activeFilePath || node.path.trimStart('/') == activeFilePath.trimStart('/')
            val accent = when (node.extension) {
                "html", "htm" -> Color(0xFFF97316)
                "css" -> Color(0xFF38BDF8)
                "js", "mjs" -> Color(0xFFFACC15)
                "kt", "java" -> Color(0xFFA855F7)
                "xml" -> Color(0xFF34D399)
                "kts", "gradle" -> Color(0xFF22D3EE)
                "json" -> Color(0xFFEC4899)
                "md" -> Color(0xFF64748B)
                else -> Color(0xFFA78BFA)
            }

            Surface(
                onClick = { onSelectFile(node.path) },
                shape = RoundedCornerShape(8.dp),
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f) else Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = (depth * 10).dp)
                    .testTag("file_tree_item_${node.path}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Description,
                        contentDescription = null,
                        tint = accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = node.name,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.5.sp,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { onInitiateRename(node.path) },
                        modifier = Modifier
                            .size(22.dp)
                            .testTag("sidebar_rename_file_${node.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Rename ${node.name}",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    IconButton(
                        onClick = { onInitiateDelete(node.path) },
                        modifier = Modifier
                            .size(22.dp)
                            .testTag("sidebar_delete_file_${node.name}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Delete ${node.name}",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                }
            }
        }

        is FileTreeNode.DirectoryEntry -> {
            var expanded by remember { mutableStateOf(true) }

            Column(modifier = Modifier.fillMaxWidth().padding(start = (depth * 10).dp)) {
                Surface(
                    onClick = { expanded = !expanded },
                    shape = RoundedCornerShape(8.dp),
                    color = Color.Transparent,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("file_tree_dir_${node.path}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 4.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.KeyboardArrowDown else Icons.AutoMirrored.Filled.KeyboardArrowRight,
                            contentDescription = if (expanded) "Collapse" else "Expand",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Icon(
                            imageVector = if (expanded) Icons.Default.FolderOpen else Icons.Default.Folder,
                            contentDescription = null,
                            tint = Color(0xFFF59E0B),
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = node.name,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${node.fileCount}",
                            fontSize = 9.5.sp,
                            fontFamily = FontFamily.Monospace,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }

                AnimatedVisibility(visible = expanded) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        node.children.forEach { child ->
                            FileTreeNodeItem(
                                node = child,
                                activeFilePath = activeFilePath,
                                depth = depth + 1,
                                onSelectFile = onSelectFile,
                                onInitiateRename = onInitiateRename,
                                onInitiateDelete = onInitiateDelete
                            )
                        }
                    }
                }
            }
        }
    }
}
