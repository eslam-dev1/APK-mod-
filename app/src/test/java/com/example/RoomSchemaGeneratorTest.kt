package com.example

import com.example.apkgod.data.AppJson
import com.example.apkgod.data.RoomColumnType
import com.example.apkgod.data.RoomSchemaGenerator
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RoomSchemaGeneratorTest {

    @Test
    fun parseRoomEntitiesFromIdeaGeneratesTailoredHabitSchemaWithForeignKey() {
        val schema = RoomSchemaGenerator.parseRoomEntitiesFromIdea(
            idea = "Build a daily habit tracker with streaks and offline storage",
            appName = "Streakly",
            packageName = "com.example.streakly"
        )

        assertEquals("StreaklyDatabase", schema.databaseName)
        assertEquals(2, schema.entities.size)
        assertEquals("HabitEntity", schema.entities[0].className)
        assertEquals("HabitLogEntity", schema.entities[1].className)
        assertEquals("habits", schema.entities[1].foreignKeys.first().parentTable)
        assertTrue(schema.exportSchema)
    }

    @Test
    fun parseRoomEntitiesFromIdeaGeneratesTailoredExpenseAndRecipeSchemas() {
        val expenseSchema = RoomSchemaGenerator.parseRoomEntitiesFromIdea(
            idea = "Create a monthly budget and expense ledger",
            appName = "LedgerLite",
            packageName = "com.example.ledgerlite"
        )
        assertTrue(expenseSchema.entities.any { it.tableName == "categories" })
        assertTrue(expenseSchema.entities.any { it.tableName == "transactions" })

        val recipeSchema = RoomSchemaGenerator.parseRoomEntitiesFromIdea(
            idea = "Create a recipe book with ingredients",
            appName = "PantryNote",
            packageName = "com.example.pantrynote"
        )
        assertTrue(recipeSchema.entities.any { it.tableName == "recipes" })
        assertTrue(recipeSchema.entities.any { it.tableName == "ingredients" })
    }

    @Test
    fun generateRoomSchemaFilesCreatesKspCompliantRoomArchitectureAndValidSchemaJson() {
        val schema = RoomSchemaGenerator.parseRoomEntitiesFromIdea(
            idea = "Daily habit tracker",
            appName = "Streakly",
            packageName = "com.example.streakly"
        )
        val files = RoomSchemaGenerator.generateRoomSchemaFiles(schema)

        val entityPath = "app/src/main/java/com/example/streakly/data/local/entity/HabitLogEntity.kt"
        val daoPath = "app/src/main/java/com/example/streakly/data/local/dao/HabitDao.kt"
        val repoPath = "app/src/main/java/com/example/streakly/data/local/repository/HabitRepository.kt"
        val dbPath = "app/src/main/java/com/example/streakly/data/local/StreaklyDatabase.kt"
        val schemaJsonPath = "app/schemas/com.example.streakly.data.local.StreaklyDatabase/1.json"

        assertTrue(files.containsKey(entityPath))
        assertTrue(files.containsKey(daoPath))
        assertTrue(files.containsKey(repoPath))
        assertTrue(files.containsKey(dbPath))
        assertTrue(files.containsKey(schemaJsonPath))

        val entityCode = files[entityPath]!!
        assertTrue(entityCode.contains("@Entity("))
        assertTrue(entityCode.contains("foreignKeys = ["))
        assertTrue(entityCode.contains("ForeignKey.CASCADE"))
        assertTrue(entityCode.contains("Index(value = [\"habit_id\"])"))
        assertTrue(entityCode.contains("@ColumnInfo(name = \"completed_epoch_day\")"))

        val daoCode = files[daoPath]!!
        assertTrue(daoCode.contains("fun getAll(): Flow<List<HabitEntity>>"))
        assertTrue(daoCode.contains("suspend fun insert("))
        assertTrue(daoCode.contains("suspend fun update("))
        assertTrue(daoCode.contains("suspend fun deleteById("))
        assertTrue(daoCode.contains("fun search(query: String): Flow<List<HabitEntity>>"))

        val dbCode = files[dbPath]!!
        assertTrue(dbCode.contains("@Database("))
        assertTrue(dbCode.contains("@Volatile"))
        assertTrue(dbCode.contains("Room.databaseBuilder("))
        assertFalse(dbCode.contains("kapt("))

        // Verify exported Room schema JSON parses cleanly with required metadata
        val parsed = AppJson.parseToJsonElement(files[schemaJsonPath]!!) as JsonObject
        assertEquals(1, parsed["formatVersion"]!!.jsonPrimitive.int)
        val dbObj = parsed["database"] as JsonObject
        assertEquals(1, dbObj["version"]!!.jsonPrimitive.int)
        assertTrue(dbObj["identityHash"]!!.jsonPrimitive.content.length == 32)
        val entities = dbObj["entities"] as JsonArray
        assertEquals(2, entities.size)
        val logTable = entities[1] as JsonObject
        assertEquals("habit_logs", logTable["tableName"]!!.jsonPrimitive.content)
        assertTrue(logTable["createSql"]!!.jsonPrimitive.content.contains("FOREIGN KEY(`habit_id`)"))
    }

    @Test
    fun ensureRoomGradleSupportAddsKspAndRoomWithoutDuplicatesOrKapt() {
        val initialFiles = mapOf(
            "build.gradle.kts" to """
                plugins {
                    id("com.android.application") version "8.7.3" apply false
                    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
                }
            """.trimIndent(),
            "app/build.gradle.kts" to """
                plugins {
                    id("com.android.application")
                    id("org.jetbrains.kotlin.android")
                }

                dependencies {
                    implementation("androidx.compose.material3:material3")
                }
            """.trimIndent()
        )

        val once = RoomSchemaGenerator.ensureRoomGradleSupport(initialFiles)
        val twice = RoomSchemaGenerator.ensureRoomGradleSupport(once)

        val rootGradle = twice["build.gradle.kts"]!!
        val appGradle = twice["app/build.gradle.kts"]!!

        assertEquals(1, Regex("com\\.google\\.devtools\\.ksp").findAll(rootGradle).count())
        assertEquals(1, Regex("com\\.google\\.devtools\\.ksp").findAll(appGradle).count())
        assertEquals(1, Regex("room-runtime").findAll(appGradle).count())
        assertEquals(1, Regex("room-ktx").findAll(appGradle).count())
        assertEquals(1, Regex("ksp\\(\"androidx\\.room:room-compiler:").findAll(appGradle).count())
        assertFalse(appGradle.contains("kapt("))
    }

    @Test
    fun isRoomRequestedInPromptDistinguishesLocalRoomFromCloudOnly() {
        assertTrue(RoomSchemaGenerator.isRoomRequestedInPrompt("Add Room database for offline storage"))
        assertTrue(RoomSchemaGenerator.isRoomRequestedInPrompt("Persist tasks locally with SQLite"))
        assertTrue(RoomSchemaGenerator.isRoomRequestedInPrompt("Store workouts in a local database"))
        assertFalse(RoomSchemaGenerator.isRoomRequestedInPrompt("Sync messages across devices with Firestore cloud only"))
        assertFalse(RoomSchemaGenerator.isRoomRequestedInPrompt("Build a simple calculator with dark mode"))
    }

    @Test
    fun toSnakeCaseHandlesCamelCaseAndAcronyms() {
        assertEquals("streak_count", RoomSchemaGenerator.toSnakeCase("streakCount"))
        assertEquals("completed_epoch_day", RoomSchemaGenerator.toSnakeCase("completedEpochDay"))
        assertEquals("user_id", RoomSchemaGenerator.toSnakeCase("userID"))
        assertEquals(RoomColumnType.LONG.sqliteAffinity, "INTEGER")
    }
}
