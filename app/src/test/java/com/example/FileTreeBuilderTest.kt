package com.example

import com.example.apkgod.ui.FileTreeBuilder
import com.example.apkgod.ui.FileTreeNode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FileTreeBuilderTest {

    @Test
    fun buildsNestedTreeHierarchyAccurately() {
        val paths = setOf(
            "index.html",
            "style.css",
            "js/app.js",
            "js/utils/math.js",
            "app/src/main/java/com/apkgod/notepad/MainActivity.kt",
            "app/src/main/res/values/strings.xml",
            "app/build.gradle.kts"
        )

        val tree = FileTreeBuilder.buildTree(paths)

        // Root items should contain directories: "app", "js" and files: "index.html", "style.css"
        val dirNames = tree.filterIsInstance<FileTreeNode.DirectoryEntry>().map { it.name }
        val fileNames = tree.filterIsInstance<FileTreeNode.FileEntry>().map { it.name }

        assertEquals(listOf("app", "js"), dirNames)
        assertEquals(listOf("index.html", "style.css"), fileNames)

        // Check app directory
        val appDir = tree.first { it is FileTreeNode.DirectoryEntry && it.name == "app" } as FileTreeNode.DirectoryEntry
        assertEquals("app", appDir.path)
        assertEquals(3, appDir.fileCount) // build.gradle.kts, MainActivity.kt, strings.xml

        // Inside app: build.gradle.kts and src directory
        val appChildren = appDir.children
        val appChildDirs = appChildren.filterIsInstance<FileTreeNode.DirectoryEntry>().map { it.name }
        val appChildFiles = appChildren.filterIsInstance<FileTreeNode.FileEntry>().map { it.name }

        assertEquals(listOf("src"), appChildDirs)
        assertEquals(listOf("build.gradle.kts"), appChildFiles)

        // Check full path on file entry
        val buildGradle = appChildren.filterIsInstance<FileTreeNode.FileEntry>().first { it.name == "build.gradle.kts" }
        assertEquals("app/build.gradle.kts", buildGradle.path)
        assertEquals("kts", buildGradle.extension)

        // Check deep nested file MainActivity.kt
        val srcDir = appChildren.first { it is FileTreeNode.DirectoryEntry && it.name == "src" } as FileTreeNode.DirectoryEntry
        val mainDir = srcDir.children.first { it is FileTreeNode.DirectoryEntry && it.name == "main" } as FileTreeNode.DirectoryEntry
        val javaDir = mainDir.children.first { it is FileTreeNode.DirectoryEntry && it.name == "java" } as FileTreeNode.DirectoryEntry
        val comDir = javaDir.children.first { it is FileTreeNode.DirectoryEntry && it.name == "com" } as FileTreeNode.DirectoryEntry
        val apkgodDir = comDir.children.first { it is FileTreeNode.DirectoryEntry && it.name == "apkgod" } as FileTreeNode.DirectoryEntry
        val notepadDir = apkgodDir.children.first { it is FileTreeNode.DirectoryEntry && it.name == "notepad" } as FileTreeNode.DirectoryEntry

        val mainActivity = notepadDir.children.first() as FileTreeNode.FileEntry
        assertEquals("MainActivity.kt", mainActivity.name)
        assertEquals("app/src/main/java/com/apkgod/notepad/MainActivity.kt", mainActivity.path)
        assertEquals("kt", mainActivity.extension)

        // Check js directory with nested utils
        val jsDir = tree.first { it is FileTreeNode.DirectoryEntry && it.name == "js" } as FileTreeNode.DirectoryEntry
        assertEquals(2, jsDir.fileCount) // app.js, math.js
        val jsFiles = jsDir.children.filterIsInstance<FileTreeNode.FileEntry>().map { it.name }
        assertEquals(listOf("app.js"), jsFiles)
        val utilsDir = jsDir.children.first { it is FileTreeNode.DirectoryEntry && it.name == "utils" } as FileTreeNode.DirectoryEntry
        assertEquals(1, utilsDir.fileCount)
        val mathJs = utilsDir.children.first() as FileTreeNode.FileEntry
        assertEquals("math.js", mathJs.name)
        assertEquals("js/utils/math.js", mathJs.path)
    }

    @Test
    fun handlesLeadingSlashesCleanly() {
        val paths = setOf(
            "/src/Main.kt",
            "src/Other.kt"
        )
        val tree = FileTreeBuilder.buildTree(paths)
        assertEquals(1, tree.size)
        val srcDir = tree.first() as FileTreeNode.DirectoryEntry
        assertEquals("src", srcDir.name)
        assertEquals(2, srcDir.fileCount)
    }
}
