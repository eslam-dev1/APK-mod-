package com.example

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.example.apkgod.data.CodeAutocompleteEngine
import com.example.apkgod.data.CodeContext
import com.example.apkgod.data.SuggestionKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CodeAutocompleteEngineTest {

    @Test
    fun kotlinDotCompletionSuggestsModifierAndMaterialThemeMembers() {
        val code = "val m = Modifier.pad"
        val (context, suggestions) = CodeAutocompleteEngine.getSuggestions(
            code = code,
            cursor = code.length,
            filePath = "HomeScreen.kt"
        )
        assertEquals(CodeContext.KOTLIN, context)
        assertTrue(suggestions.any { it.label.startsWith("padding") && it.kind == SuggestionKind.KOTLIN_MEMBER })

        val applied = CodeAutocompleteEngine.applySuggestion(
            TextFieldValue(code, TextRange(code.length)),
            suggestions.first { it.label == "padding()" }
        )
        assertEquals("val m = Modifier.padding(16.dp)", applied.text)

        val colorCode = "val c = MaterialTheme.colorScheme.pri"
        val (_, colorSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = colorCode,
            cursor = colorCode.length,
            filePath = "HomeScreen.kt"
        )
        assertTrue(colorSuggestions.any { it.label == "primary" && it.kind == SuggestionKind.KOTLIN_MEMBER })
    }

    @Test
    fun kotlinExtractsLocalAndProjectSymbolsAndAnnotationsAndImports() {
        val code = """
            import androidx.compose.material3
            
            data class NoteItem(val id: String)
            fun loadNotes(limit: Int) {}
            
            @Com
            fun Screen() {
                val noteTitle = "Hello"
                note
            }
        """.trimIndent()

        // Annotation completion
        val annCursor = code.indexOf("@Com") + "@Com".length
        val (_, annSuggestions) = CodeAutocompleteEngine.getSuggestions(code, annCursor, "Screen.kt")
        assertTrue(annSuggestions.any { it.label == "@Composable" && it.kind == SuggestionKind.KOTLIN_ANNOTATION })

        // Import completion
        val importEnd = code.indexOf("import androidx.compose.material3") + "import androidx.compose.material3".length
        val (_, importSuggestions) = CodeAutocompleteEngine.getSuggestions(code, importEnd, "Screen.kt")
        assertTrue(importSuggestions.any { it.label == "androidx.compose.material3.*" })

        // Local symbol & project type completion
        val noteCursor = code.lastIndexOf("note") + "note".length
        val (_, symbolSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = code,
            cursor = noteCursor,
            filePath = "Screen.kt",
            projectFiles = mapOf("Repo.kt" to "class NoteRepository {}")
        )
        assertTrue(symbolSuggestions.any { it.label == "noteTitle" && it.kind == SuggestionKind.KOTLIN_SYMBOL })
        assertTrue(symbolSuggestions.any { it.label == "NoteItem" && it.kind == SuggestionKind.KOTLIN_SYMBOL })
        assertTrue(symbolSuggestions.any { it.label == "NoteRepository" && it.kind == SuggestionKind.KOTLIN_SYMBOL })
    }

    @Test
    fun kotlinAutoTriggerRespectsCommentsAndTriggers() {
        assertTrue(CodeAutocompleteEngine.shouldAutoTriggerDropdown("Modifier.", 9, "Main.kt"))
        assertTrue(CodeAutocompleteEngine.shouldAutoTriggerDropdown("@Co", 3, "Main.kt"))
        assertTrue(CodeAutocompleteEngine.shouldAutoTriggerDropdown("val x = Col", 11, "Main.kt"))
        assertFalse(CodeAutocompleteEngine.shouldAutoTriggerDropdown("// Modifier.", 12, "Main.kt"))
        assertFalse(CodeAutocompleteEngine.shouldAutoTriggerDropdown("val x = ", 8, "Main.kt"))
    }

    @Test
    fun xmlContextDetectsTagsAttributesValuesAndPreservesTagCase() {
        val manifestCode = """
            <manifest xmlns:android="http://schemas.android.com/apk/res/android">
                <uses-permission android:name="android.permission.INT
            </manifest>
        """.trimIndent()

        val valCursor = manifestCode.indexOf("INT") + 3
        val (valContext, valSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = manifestCode,
            cursor = valCursor,
            filePath = "AndroidManifest.xml"
        )
        assertEquals(CodeContext.XML_ATTR_VALUE, valContext)
        assertTrue(valSuggestions.any { it.label == "android.permission.INTERNET" && it.kind == SuggestionKind.XML_VALUE })

        val layoutCode = """
            <LinearLayout
                android:layout_width="match_parent"
                android:ori>
                <TextView android:text="@string/ap" />
            </LinearLayout>
        """.trimIndent()

        val attrCursor = layoutCode.indexOf("android:ori") + "android:ori".length
        val (attrContext, attrSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = layoutCode,
            cursor = attrCursor,
            filePath = "activity_main.xml"
        )
        assertEquals(CodeContext.XML_TAG, attrContext)
        assertTrue(attrSuggestions.any { it.label == "android:orientation" && it.kind == SuggestionKind.ATTRIBUTE })
        // Already-present attribute is filtered out
        assertFalse(attrSuggestions.any { it.label == "android:layout_width" })

        // Project string resource suggestion inside android:text=""
        val textValCursor = layoutCode.indexOf("@string/ap") + "@string/ap".length
        val (_, textValSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = layoutCode,
            cursor = textValCursor,
            filePath = "activity_main.xml",
            projectFiles = mapOf("strings.xml" to "<resources><string name=\"app_title\">Demo</string></resources>")
        )
        assertTrue(textValSuggestions.any { it.label == "@string/app_title" })

        // Preserves exact CamelCase when closing XML tags
        val unclosedLayout = "<LinearLayout>\n    </"
        val (bodyContext, bodySuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = unclosedLayout,
            cursor = unclosedLayout.length,
            filePath = "activity_main.xml"
        )
        assertEquals(CodeContext.XML, bodyContext)
        assertTrue(bodySuggestions.any { it.label == "</LinearLayout>" })
    }

    @Test
    fun kotlinSupportsChainedModifierTrailingLambdaAndIconsAutoMirrored() {
        val chainedModifier = "val m = Modifier.fillMaxWidth().pad"
        val (_, modSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = chainedModifier,
            cursor = chainedModifier.length,
            filePath = "ProfileScreen.kt"
        )
        assertTrue(modSuggestions.any { it.label == "padding()" && it.kind == SuggestionKind.KOTLIN_MEMBER })

        val afterLambdaModifier = "val m = Modifier.clickable { }.he"
        val (_, lambdaModSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = afterLambdaModifier,
            cursor = afterLambdaModifier.length,
            filePath = "ProfileScreen.kt"
        )
        assertTrue(lambdaModSuggestions.any { it.label.startsWith("height") && it.kind == SuggestionKind.KOTLIN_MEMBER })

        val autoMirroredCode = "val ic = Icons.AutoMirrored.Filled.Ar"
        val (_, iconSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = autoMirroredCode,
            cursor = autoMirroredCode.length,
            filePath = "ProfileScreen.kt"
        )
        assertTrue(iconSuggestions.any { it.label == "ArrowBack" && it.kind == SuggestionKind.KOTLIN_MEMBER })
    }

    @Test
    fun composeSuggestsNamedParametersInsideParensFiltersUsedAndAutoTriggers() {
        assertTrue(CodeAutocompleteEngine.shouldAutoTriggerDropdown("Column(", 7, "HomeScreen.kt"))
        assertFalse(CodeAutocompleteEngine.shouldAutoTriggerDropdown("println(", 8, "HomeScreen.kt"))

        val textCall = "Text(over"
        val (_, textParamSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = textCall,
            cursor = textCall.length,
            filePath = "HomeScreen.kt"
        )
        assertTrue(textParamSuggestions.any { it.label == "overflow =" && it.kind == SuggestionKind.ATTRIBUTE })

        val columnCallWithExisting = "Column(modifier = Modifier, ver"
        val (_, columnParamSuggestions) = CodeAutocompleteEngine.getSuggestions(
            code = columnCallWithExisting,
            cursor = columnCallWithExisting.length,
            filePath = "HomeScreen.kt"
        )
        assertTrue(columnParamSuggestions.any { it.label == "verticalArrangement =" })
        assertFalse(columnParamSuggestions.any { it.label == "modifier =" })
    }
}
