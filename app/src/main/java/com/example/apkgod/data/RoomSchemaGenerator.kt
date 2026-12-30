package com.example.apkgod.data

import java.security.MessageDigest
import java.util.Locale

enum class RoomColumnType(
    val kotlinType: String,
    val sqliteAffinity: String,
    val defaultKotlinExpr: String
) {
    STRING(kotlinType = "String", sqliteAffinity = "TEXT", defaultKotlinExpr = "\"\""),
    INT(kotlinType = "Int", sqliteAffinity = "INTEGER", defaultKotlinExpr = "0"),
    LONG(kotlinType = "Long", sqliteAffinity = "INTEGER", defaultKotlinExpr = "0L"),
    DOUBLE(kotlinType = "Double", sqliteAffinity = "REAL", defaultKotlinExpr = "0.0"),
    BOOLEAN(kotlinType = "Boolean", sqliteAffinity = "INTEGER", defaultKotlinExpr = "false")
}

data class RoomColumnSpec(
    val name: String,
    val type: RoomColumnType,
    val isPrimaryKey: Boolean = false,
    val autoGenerate: Boolean = false,
    val isNullable: Boolean = false,
    val isIndexed: Boolean = false,
    val defaultValue: String? = null
) {
    val columnNameSnake: String
        get() = RoomSchemaGenerator.toSnakeCase(name)
}

data class RoomForeignKeySpec(
    val childColumn: String,
    val parentEntityClass: String,
    val parentTable: String,
    val parentColumn: String = "id",
    val onDelete: String = "CASCADE"
)

data class RoomEntitySpec(
    val className: String,
    val tableName: String,
    val columns: List<RoomColumnSpec>,
    val foreignKeys: List<RoomForeignKeySpec> = emptyList()
)

data class RoomDatabaseSchema(
    val databaseName: String,
    val version: Int = 1,
    val packageName: String,
    val entities: List<RoomEntitySpec>,
    val exportSchema: Boolean = false
)

object RoomSchemaGenerator {

    const val ROOM_VERSION = "2.6.1"
    const val KSP_PLUGIN_VERSION = "2.0.21-1.0.28"

    private val ROOM_CODE_REGEX = Regex(
        """(@Entity\b|@Dao\b|@Database\b|import\s+androidx\.room\.|:\s*RoomDatabase\s*\()"""
    )

    private val ROOM_REQUEST_REGEX = Regex(
        """\b(room\s*(db|database)?|sqlite|offline\s+(local\s+)?(data|storage|db|database|persistence)|local\s+(database|db|storage|persistence)|persist\s+(data\s+)?locally)\b""",
        RegexOption.IGNORE_CASE
    )

    private val CLOUD_ONLY_EXCLUSION_REGEX = Regex(
        """\b(firestore|firebase\s+database|supabase|cloud\s+only)\b""",
        RegexOption.IGNORE_CASE
    )

    fun detectRoomUsage(files: Map<String, String>): Boolean =
        files.entries.any { (path, content) ->
            path.endsWith(".kt", ignoreCase = true) && ROOM_CODE_REGEX.containsMatchIn(content)
        }

    fun hasRoomDatabaseDefinition(files: Map<String, String>): Boolean =
        files.entries.any { (path, content) ->
            path.endsWith(".kt", ignoreCase = true) &&
                content.contains("@Database") &&
                content.contains("RoomDatabase")
        }

    fun isRoomRequestedInPrompt(prompt: String): Boolean {
        if (prompt.isBlank()) return false
        val matchesRoom = ROOM_REQUEST_REGEX.containsMatchIn(prompt)
        if (!matchesRoom) return false
        // Respect explicit cloud-only phrasing unless user also explicitly wrote "room" or "sqlite"
        val explicitRoomOrSqlite = Regex("""\b(room|sqlite)\b""", RegexOption.IGNORE_CASE).containsMatchIn(prompt)
        return explicitRoomOrSqlite || !CLOUD_ONLY_EXCLUSION_REGEX.containsMatchIn(prompt)
    }

    fun buildPromptGuidance(schema: RoomDatabaseSchema? = null): String = buildString {
        appendLine("Offline Local Persistence (Room Database + KSP):")
        appendLine("- ALWAYS use KSP (`id(\"com.google.devtools.ksp\") version \"$KSP_PLUGIN_VERSION\"`), NEVER KAPT.")
        appendLine("- In root `build.gradle.kts`, declare `id(\"com.google.devtools.ksp\") version \"$KSP_PLUGIN_VERSION\" apply false`.")
        appendLine("- In `app/build.gradle.kts`, apply `id(\"com.google.devtools.ksp\")` and add:")
        appendLine("  - `implementation(\"androidx.room:room-runtime:$ROOM_VERSION\")`")
        appendLine("  - `implementation(\"androidx.room:room-ktx:$ROOM_VERSION\")`")
        appendLine("  - `ksp(\"androidx.room:room-compiler:$ROOM_VERSION\")`")
        appendLine("- Place Room files under `data/local/`:")
        appendLine("  - `@Entity` data classes with explicit `tableName`, `@PrimaryKey(autoGenerate = true)`, `@ColumnInfo`, and `ForeignKey`/`Index` where relational.")
        appendLine("  - `@Dao` interfaces returning `Flow<List<T>>` / `Flow<T?>` for reads and marking `insert`/`upsert`/`update`/`delete` as `suspend` functions.")
        appendLine("  - Abstract `@Database` extending `RoomDatabase` with `exportSchema = false` (or `true` only if `schemas/` JSON is included) and a thread-safe `@Volatile` singleton `getInstance(context: Context)`.")
        appendLine("  - Repository classes wrapping DAOs (never call a DAO directly from a Composable).")
        appendLine("  - ViewModel exposing immutable `StateFlow` via `.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())`, observed in Compose via `collectAsStateWithLifecycle()`.")
        if (schema != null && schema.entities.isNotEmpty()) {
            appendLine("- Suggested schema tailored to this app (`${schema.databaseName}`, version ${schema.version}):")
            schema.entities.forEach { entity ->
                val cols = entity.columns.joinToString(", ") { col ->
                    val pk = if (col.isPrimaryKey) " PK" else ""
                    val nullable = if (col.isNullable) "?" else ""
                    "${col.name}: ${col.type.kotlinType}$nullable$pk"
                }
                appendLine("  - `${entity.className}` (table `${entity.tableName}`): $cols")
            }
        }
    }.trim()

    fun parseRoomEntitiesFromIdea(
        idea: String,
        appName: String,
        packageName: String
    ): RoomDatabaseSchema {
        val safePkg = ComposeCodeGeneratorEngine.sanitizePackageName(packageName)
        val cleanDbBase = appName.replace(Regex("[^A-Za-z0-9]"), "")
            .ifBlank { "App" }
            .replaceFirstChar { it.uppercaseChar() }
        val dbName = "${cleanDbBase}Database"
        val lower = "$appName $idea".lowercase(Locale.US)

        val entities = when {
            lower.containsAny("habit", "streak", "routine") -> listOf(
                RoomEntitySpec(
                    className = "HabitEntity",
                    tableName = "habits",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("category", RoomColumnType.STRING, defaultValue = "\"General\""),
                        RoomColumnSpec("streakCount", RoomColumnType.INT, defaultValue = "0"),
                        RoomColumnSpec("targetDaysPerWeek", RoomColumnType.INT, defaultValue = "7"),
                        RoomColumnSpec("isArchived", RoomColumnType.BOOLEAN, defaultValue = "false"),
                        RoomColumnSpec("createdAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    )
                ),
                RoomEntitySpec(
                    className = "HabitLogEntity",
                    tableName = "habit_logs",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("habitId", RoomColumnType.LONG, isIndexed = true),
                        RoomColumnSpec("completedEpochDay", RoomColumnType.LONG, isIndexed = true),
                        RoomColumnSpec("note", RoomColumnType.STRING, isNullable = true),
                        RoomColumnSpec("completedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    ),
                    foreignKeys = listOf(
                        RoomForeignKeySpec(
                            childColumn = "habitId",
                            parentEntityClass = "HabitEntity",
                            parentTable = "habits",
                            parentColumn = "id"
                        )
                    )
                )
            )
            lower.containsAny("expense", "budget", "finance", "transaction", "ledger", "money", "wallet") -> listOf(
                RoomEntitySpec(
                    className = "CategoryEntity",
                    tableName = "categories",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("name", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("monthlyLimit", RoomColumnType.DOUBLE, defaultValue = "0.0"),
                        RoomColumnSpec("colorHex", RoomColumnType.STRING, defaultValue = "\"#4F46E5\"")
                    )
                ),
                RoomEntitySpec(
                    className = "TransactionEntity",
                    tableName = "transactions",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("categoryId", RoomColumnType.LONG, isIndexed = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("amount", RoomColumnType.DOUBLE, defaultValue = "0.0"),
                        RoomColumnSpec("isExpense", RoomColumnType.BOOLEAN, defaultValue = "true"),
                        RoomColumnSpec("occurredAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()"),
                        RoomColumnSpec("notes", RoomColumnType.STRING, isNullable = true)
                    ),
                    foreignKeys = listOf(
                        RoomForeignKeySpec(
                            childColumn = "categoryId",
                            parentEntityClass = "CategoryEntity",
                            parentTable = "categories",
                            parentColumn = "id"
                        )
                    )
                )
            )
            lower.containsAny("recipe", "meal", "cook", "pantry", "food", "kitchen") -> listOf(
                RoomEntitySpec(
                    className = "RecipeEntity",
                    tableName = "recipes",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("cuisine", RoomColumnType.STRING, defaultValue = "\"Home\""),
                        RoomColumnSpec("prepMinutes", RoomColumnType.INT, defaultValue = "20"),
                        RoomColumnSpec("servings", RoomColumnType.INT, defaultValue = "2"),
                        RoomColumnSpec("instructions", RoomColumnType.STRING, defaultValue = "\"\""),
                        RoomColumnSpec("isFavorite", RoomColumnType.BOOLEAN, defaultValue = "false"),
                        RoomColumnSpec("updatedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    )
                ),
                RoomEntitySpec(
                    className = "IngredientEntity",
                    tableName = "ingredients",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("recipeId", RoomColumnType.LONG, isIndexed = true),
                        RoomColumnSpec("name", RoomColumnType.STRING),
                        RoomColumnSpec("quantity", RoomColumnType.STRING, defaultValue = "\"1\""),
                        RoomColumnSpec("isChecked", RoomColumnType.BOOLEAN, defaultValue = "false")
                    ),
                    foreignKeys = listOf(
                        RoomForeignKeySpec(
                            childColumn = "recipeId",
                            parentEntityClass = "RecipeEntity",
                            parentTable = "recipes",
                            parentColumn = "id"
                        )
                    )
                )
            )
            lower.containsAny("workout", "gym", "fitness", "exercise", "run") -> listOf(
                RoomEntitySpec(
                    className = "WorkoutSessionEntity",
                    tableName = "workout_sessions",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("durationMinutes", RoomColumnType.INT, defaultValue = "30"),
                        RoomColumnSpec("performedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()"),
                        RoomColumnSpec("notes", RoomColumnType.STRING, isNullable = true)
                    )
                ),
                RoomEntitySpec(
                    className = "ExerciseSetEntity",
                    tableName = "exercise_sets",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("sessionId", RoomColumnType.LONG, isIndexed = true),
                        RoomColumnSpec("exerciseName", RoomColumnType.STRING),
                        RoomColumnSpec("reps", RoomColumnType.INT, defaultValue = "10"),
                        RoomColumnSpec("weightKg", RoomColumnType.DOUBLE, defaultValue = "0.0")
                    ),
                    foreignKeys = listOf(
                        RoomForeignKeySpec(
                            childColumn = "sessionId",
                            parentEntityClass = "WorkoutSessionEntity",
                            parentTable = "workout_sessions",
                            parentColumn = "id"
                        )
                    )
                )
            )
            lower.containsAny("task", "todo", "checklist", "planner", "kanban") -> listOf(
                RoomEntitySpec(
                    className = "TaskEntity",
                    tableName = "tasks",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("details", RoomColumnType.STRING, defaultValue = "\"\""),
                        RoomColumnSpec("priority", RoomColumnType.INT, defaultValue = "1"),
                        RoomColumnSpec("dueAt", RoomColumnType.LONG, isNullable = true),
                        RoomColumnSpec("isCompleted", RoomColumnType.BOOLEAN, defaultValue = "false"),
                        RoomColumnSpec("createdAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    )
                )
            )
            lower.containsAny("book", "reading", "library", "article", "study", "flashcard", "quiz") -> listOf(
                RoomEntitySpec(
                    className = "StudyItemEntity",
                    tableName = "study_items",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("subtitle", RoomColumnType.STRING, defaultValue = "\"\""),
                        RoomColumnSpec("category", RoomColumnType.STRING, defaultValue = "\"General\""),
                        RoomColumnSpec("progressPercent", RoomColumnType.INT, defaultValue = "0"),
                        RoomColumnSpec("isBookmarked", RoomColumnType.BOOLEAN, defaultValue = "false"),
                        RoomColumnSpec("updatedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    )
                )
            )
            lower.containsAny("timer", "pomodoro", "focus", "meditat") -> listOf(
                RoomEntitySpec(
                    className = "FocusSessionEntity",
                    tableName = "focus_sessions",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("label", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("mode", RoomColumnType.STRING, defaultValue = "\"Focus\""),
                        RoomColumnSpec("durationSeconds", RoomColumnType.INT, defaultValue = "1500"),
                        RoomColumnSpec("completedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    )
                )
            )
            lower.containsAny("note", "journal", "diary", "memo") -> listOf(
                RoomEntitySpec(
                    className = "NoteEntity",
                    tableName = "notes",
                    columns = listOf(
                        RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                        RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                        RoomColumnSpec("body", RoomColumnType.STRING, defaultValue = "\"\""),
                        RoomColumnSpec("tag", RoomColumnType.STRING, defaultValue = "\"General\""),
                        RoomColumnSpec("isPinned", RoomColumnType.BOOLEAN, defaultValue = "false"),
                        RoomColumnSpec("updatedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                    )
                )
            )
            else -> {
                val base = deriveEntityBaseName(appName, idea)
                listOf(
                    RoomEntitySpec(
                        className = "${base}Entity",
                        tableName = "${toSnakeCase(base)}s",
                        columns = listOf(
                            RoomColumnSpec("id", RoomColumnType.LONG, isPrimaryKey = true, autoGenerate = true),
                            RoomColumnSpec("title", RoomColumnType.STRING, isIndexed = true),
                            RoomColumnSpec("description", RoomColumnType.STRING, defaultValue = "\"\""),
                            RoomColumnSpec("category", RoomColumnType.STRING, defaultValue = "\"Default\""),
                            RoomColumnSpec("isFavorite", RoomColumnType.BOOLEAN, defaultValue = "false"),
                            RoomColumnSpec("updatedAt", RoomColumnType.LONG, defaultValue = "System.currentTimeMillis()")
                        )
                    )
                )
            }
        }

        return RoomDatabaseSchema(
            databaseName = dbName,
            version = 1,
            packageName = safePkg,
            entities = entities,
            exportSchema = true
        )
    }

    fun generateRoomSchemaFiles(schema: RoomDatabaseSchema): LinkedHashMap<String, String> {
        val out = linkedMapOf<String, String>()
        val pkgPath = schema.packageName.replace('.', '/')
        val localRoot = "app/src/main/java/$pkgPath/data/local"

        schema.entities.forEach { entity ->
            out["$localRoot/entity/${entity.className}.kt"] =
                generateEntityKotlin(schema.packageName, entity)
            out["$localRoot/dao/${entityBaseName(entity.className)}Dao.kt"] =
                generateDaoKotlin(schema.packageName, entity)
            out["$localRoot/repository/${entityBaseName(entity.className)}Repository.kt"] =
                generateRepositoryKotlin(schema.packageName, entity)
        }
        out["$localRoot/${schema.databaseName}.kt"] = generateDatabaseKotlin(schema)

        if (schema.exportSchema) {
            out["app/schemas/${schema.packageName}.data.local.${schema.databaseName}/${schema.version}.json"] =
                generateSchemaJson(schema)
        }
        return out
    }

    fun generateEntityKotlin(packageName: String, entity: RoomEntitySpec): String {
        val hasForeignKeys = entity.foreignKeys.isNotEmpty()
        val indexedCols = entity.columns.filter { it.isIndexed && !it.isPrimaryKey }
        val hasIndices = indexedCols.isNotEmpty()

        val imports = linkedSetOf(
            "androidx.room.ColumnInfo",
            "androidx.room.Entity",
            "androidx.room.PrimaryKey"
        )
        if (hasForeignKeys) imports.add("androidx.room.ForeignKey")
        if (hasIndices) imports.add("androidx.room.Index")

        val entityArgs = mutableListOf("tableName = \"${entity.tableName}\"")
        if (hasIndices) {
            val idxList = indexedCols.joinToString(", ") { "Index(value = [\"${it.columnNameSnake}\"])" }
            entityArgs.add("indices = [$idxList]")
        }
        if (hasForeignKeys) {
            val fkList = entity.foreignKeys.joinToString(",\n        ") { fk ->
                val childSnake = toSnakeCase(fk.childColumn)
                val parentSnake = toSnakeCase(fk.parentColumn)
                "ForeignKey(entity = ${fk.parentEntityClass}::class, parentColumns = [\"$parentSnake\"], childColumns = [\"$childSnake\"], onDelete = ForeignKey.${fk.onDelete})"
            }
            entityArgs.add("foreignKeys = [\n        $fkList\n    ]")
        }

        val props = entity.columns.joinToString(",\n") { col ->
            val nullSuffix = if (col.isNullable) "?" else ""
            val defaultExpr = when {
                col.isPrimaryKey && col.autoGenerate -> col.type.defaultKotlinExpr
                col.defaultValue != null -> col.defaultValue
                col.isNullable -> "null"
                else -> null
            }
            val defaultSuffix = defaultExpr?.let { " = $it" }.orEmpty()
            val annotations = buildString {
                if (col.isPrimaryKey) {
                    append("    @PrimaryKey(autoGenerate = ${col.autoGenerate})\n")
                }
                append("    @ColumnInfo(name = \"${col.columnNameSnake}\")\n")
            }
            "$annotations    val ${col.name}: ${col.type.kotlinType}$nullSuffix$defaultSuffix"
        }

        return buildString {
            appendLine("package $packageName.data.local.entity")
            appendLine()
            imports.sorted().forEach { appendLine("import $it") }
            appendLine()
            if (entityArgs.size == 1) {
                appendLine("@Entity(${entityArgs.first()})")
            } else {
                appendLine("@Entity(")
                entityArgs.forEachIndexed { i, arg ->
                    val comma = if (i < entityArgs.lastIndex) "," else ""
                    appendLine("    $arg$comma")
                }
                appendLine(")")
            }
            appendLine("data class ${entity.className}(")
            appendLine(props)
            appendLine(")")
        }.trimEnd() + "\n"
    }

    fun generateDaoKotlin(packageName: String, entity: RoomEntitySpec): String {
        val base = entityBaseName(entity.className)
        val daoName = "${base}Dao"
        val pk = entity.columns.firstOrNull { it.isPrimaryKey } ?: entity.columns.first()
        val sortCol = entity.columns.firstOrNull {
            it.type == RoomColumnType.LONG && !it.isPrimaryKey
        } ?: pk
        val searchableCol = entity.columns.firstOrNull {
            it.type == RoomColumnType.STRING && !it.isPrimaryKey
        }

        return buildString {
            appendLine("package $packageName.data.local.dao")
            appendLine()
            appendLine("import androidx.room.Dao")
            appendLine("import androidx.room.Delete")
            appendLine("import androidx.room.Insert")
            appendLine("import androidx.room.OnConflictStrategy")
            appendLine("import androidx.room.Query")
            appendLine("import androidx.room.Update")
            appendLine("import $packageName.data.local.entity.${entity.className}")
            appendLine("import kotlinx.coroutines.flow.Flow")
            appendLine()
            appendLine("@Dao")
            appendLine("interface $daoName {")
            appendLine()
            appendLine("    @Query(\"SELECT * FROM ${entity.tableName} ORDER BY ${sortCol.columnNameSnake} DESC\")")
            appendLine("    fun getAll(): Flow<List<${entity.className}>>")
            appendLine()
            appendLine("    @Query(\"SELECT * FROM ${entity.tableName} WHERE ${pk.columnNameSnake} = :id LIMIT 1\")")
            appendLine("    fun getById(id: ${pk.type.kotlinType}): Flow<${entity.className}?>")
            if (searchableCol != null) {
                appendLine()
                appendLine("    @Query(\"SELECT * FROM ${entity.tableName} WHERE ${searchableCol.columnNameSnake} LIKE '%' || :query || '%' ORDER BY ${sortCol.columnNameSnake} DESC\")")
                appendLine("    fun search(query: String): Flow<List<${entity.className}>>")
            }
            appendLine()
            appendLine("    @Insert(onConflict = OnConflictStrategy.REPLACE)")
            appendLine("    suspend fun insert(item: ${entity.className}): Long")
            appendLine()
            appendLine("    @Insert(onConflict = OnConflictStrategy.REPLACE)")
            appendLine("    suspend fun insertAll(items: List<${entity.className}>)")
            appendLine()
            appendLine("    @Update")
            appendLine("    suspend fun update(item: ${entity.className})")
            appendLine()
            appendLine("    @Delete")
            appendLine("    suspend fun delete(item: ${entity.className})")
            appendLine()
            appendLine("    @Query(\"DELETE FROM ${entity.tableName} WHERE ${pk.columnNameSnake} = :id\")")
            appendLine("    suspend fun deleteById(id: ${pk.type.kotlinType})")
            appendLine("}")
        }.trimEnd() + "\n"
    }

    fun generateRepositoryKotlin(packageName: String, entity: RoomEntitySpec): String {
        val base = entityBaseName(entity.className)
        val daoName = "${base}Dao"
        val repoName = "${base}Repository"
        val pk = entity.columns.firstOrNull { it.isPrimaryKey } ?: entity.columns.first()
        val hasSearch = entity.columns.any { it.type == RoomColumnType.STRING && !it.isPrimaryKey }

        return buildString {
            appendLine("package $packageName.data.local.repository")
            appendLine()
            appendLine("import $packageName.data.local.dao.$daoName")
            appendLine("import $packageName.data.local.entity.${entity.className}")
            appendLine("import kotlinx.coroutines.flow.Flow")
            appendLine()
            appendLine("class $repoName(private val dao: $daoName) {")
            appendLine("    val allItems: Flow<List<${entity.className}>> = dao.getAll()")
            appendLine()
            appendLine("    fun observeById(id: ${pk.type.kotlinType}): Flow<${entity.className}?> = dao.getById(id)")
            if (hasSearch) {
                appendLine()
                appendLine("    fun search(query: String): Flow<List<${entity.className}>> = dao.search(query)")
            }
            appendLine()
            appendLine("    suspend fun save(item: ${entity.className}): Long = dao.insert(item)")
            appendLine()
            appendLine("    suspend fun update(item: ${entity.className}) = dao.update(item)")
            appendLine()
            appendLine("    suspend fun delete(item: ${entity.className}) = dao.delete(item)")
            appendLine()
            appendLine("    suspend fun deleteById(id: ${pk.type.kotlinType}) = dao.deleteById(id)")
            appendLine("}")
        }.trimEnd() + "\n"
    }

    fun generateDatabaseKotlin(schema: RoomDatabaseSchema): String {
        val entitiesList = schema.entities.joinToString(",\n        ") { "${it.className}::class" }
        val dbFileName = "${toSnakeCase(schema.databaseName)}.db"

        return buildString {
            appendLine("package ${schema.packageName}.data.local")
            appendLine()
            appendLine("import android.content.Context")
            appendLine("import androidx.room.Database")
            appendLine("import androidx.room.Room")
            appendLine("import androidx.room.RoomDatabase")
            schema.entities.forEach { entity ->
                val base = entityBaseName(entity.className)
                appendLine("import ${schema.packageName}.data.local.dao.${base}Dao")
                appendLine("import ${schema.packageName}.data.local.entity.${entity.className}")
            }
            appendLine()
            appendLine("@Database(")
            appendLine("    entities = [")
            appendLine("        $entitiesList")
            appendLine("    ],")
            appendLine("    version = ${schema.version},")
            appendLine("    exportSchema = ${schema.exportSchema}")
            appendLine(")")
            appendLine("abstract class ${schema.databaseName} : RoomDatabase() {")
            appendLine()
            schema.entities.forEach { entity ->
                val base = entityBaseName(entity.className)
                val fnName = "${base.replaceFirstChar { it.lowercaseChar() }}Dao"
                appendLine("    abstract fun $fnName(): ${base}Dao")
            }
            appendLine()
            appendLine("    companion object {")
            appendLine("        @Volatile")
            appendLine("        private var instance: ${schema.databaseName}? = null")
            appendLine()
            appendLine("        fun getInstance(context: Context): ${schema.databaseName} {")
            appendLine("            return instance ?: synchronized(this) {")
            appendLine("                instance ?: Room.databaseBuilder(")
            appendLine("                    context.applicationContext,")
            appendLine("                    ${schema.databaseName}::class.java,")
            appendLine("                    \"$dbFileName\"")
            appendLine("                ).fallbackToDestructiveMigration()")
            appendLine("                    .build()")
            appendLine("                    .also { instance = it }")
            appendLine("            }")
            appendLine("        }")
            appendLine("    }")
            appendLine("}")
        }.trimEnd() + "\n"
    }

    fun generateSchemaJson(schema: RoomDatabaseSchema): String {
        val entitiesJson = schema.entities.joinToString(",\n") { entity ->
            val colDefs = entity.columns.joinToString(", ") { col ->
                val notNull = if (col.isNullable) "" else " NOT NULL"
                val pk = when {
                    col.isPrimaryKey && col.autoGenerate && col.type.sqliteAffinity == "INTEGER" ->
                        " PRIMARY KEY AUTOINCREMENT"
                    col.isPrimaryKey -> " PRIMARY KEY"
                    else -> ""
                }
                "`${col.columnNameSnake}` ${col.type.sqliteAffinity}$pk$notNull"
            }
            val fkSql = entity.foreignKeys.joinToString("") { fk ->
                ", FOREIGN KEY(`${toSnakeCase(fk.childColumn)}`) REFERENCES `${fk.parentTable}`(`${toSnakeCase(fk.parentColumn)}`) ON UPDATE NO ACTION ON DELETE ${fk.onDelete}"
            }
            val createSql = "CREATE TABLE IF NOT EXISTS `\${TABLE_NAME}` ($colDefs$fkSql)"

            val fieldsJson = entity.columns.joinToString(",\n") { col ->
                """
                |          {
                |            "fieldPath": "${col.name}",
                |            "columnName": "${col.columnNameSnake}",
                |            "affinity": "${col.type.sqliteAffinity}",
                |            "notNull": ${!col.isNullable}
                |          }""".trimMargin()
            }
            val pkCols = entity.columns.filter { it.isPrimaryKey }
            val pkAuto = pkCols.any { it.autoGenerate }
            val pkNames = pkCols.joinToString(", ") { "\"${it.columnNameSnake}\"" }

            val indicesJson = entity.columns.filter { it.isIndexed && !it.isPrimaryKey }.joinToString(",\n") { col ->
                val idxName = "index_${entity.tableName}_${col.columnNameSnake}"
                """
                |          {
                |            "name": "$idxName",
                |            "unique": false,
                |            "columnNames": ["${col.columnNameSnake}"],
                |            "orders": [],
                |            "createSql": "CREATE INDEX IF NOT EXISTS `$idxName` ON `${'$'}{TABLE_NAME}` (`${col.columnNameSnake}`)"
                |          }""".trimMargin()
            }

            val fksJson = entity.foreignKeys.joinToString(",\n") { fk ->
                """
                |          {
                |            "table": "${fk.parentTable}",
                |            "onDelete": "${fk.onDelete}",
                |            "onUpdate": "NO ACTION",
                |            "columns": ["${toSnakeCase(fk.childColumn)}"],
                |            "referencedColumns": ["${toSnakeCase(fk.parentColumn)}"]
                |          }""".trimMargin()
            }

            """
            |      {
            |        "tableName": "${entity.tableName}",
            |        "createSql": "${escapeJson(createSql)}",
            |        "fields": [
            |$fieldsJson
            |        ],
            |        "primaryKey": {
            |          "autoGenerate": $pkAuto,
            |          "columnNames": [$pkNames]
            |        },
            |        "indices": [
            |$indicesJson
            |        ],
            |        "foreignKeys": [
            |$fksJson
            |        ]
            |      }""".trimMargin()
        }

        val identityHash = sha256Hex(
            schema.entities.joinToString("|") { e ->
                "${e.tableName}:${e.columns.joinToString(",") { "${it.columnNameSnake}:${it.type.sqliteAffinity}:${it.isPrimaryKey}:${it.isNullable}" }}"
            }
        ).take(32)

        return """
        |{
        |  "formatVersion": 1,
        |  "database": {
        |    "version": ${schema.version},
        |    "identityHash": "$identityHash",
        |    "entities": [
        |$entitiesJson
        |    ],
        |    "views": [],
        |    "setupQueries": [
        |      "CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)",
        |      "INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '$identityHash')"
        |    ]
        |  }
        |}
        """.trimMargin() + "\n"
    }

    fun ensureRoomGradleSupport(
        files: Map<String, String>,
        fallbackPackage: String = "com.example.composeapp"
    ): LinkedHashMap<String, String> {
        val result = LinkedHashMap<String, String>(files)

        // Ensure root build.gradle.kts declares KSP plugin with apply false
        val rootKey = result.keys.firstOrNull {
            it.equals("build.gradle.kts", ignoreCase = true)
        }
        if (rootKey != null) {
            val existing = result[rootKey].orEmpty()
            if (!existing.contains("com.google.devtools.ksp") && existing.contains("plugins {")) {
                val updated = existing.replaceFirst(
                    Regex("""(plugins\s*\{)"""),
                    "$1\n    id(\"com.google.devtools.ksp\") version \"$KSP_PLUGIN_VERSION\" apply false"
                )
                result[rootKey] = updated
            }
        }

        // Ensure app/build.gradle.kts applies KSP (not KAPT) and declares Room runtime/ktx/compiler
        val appKey = result.keys.firstOrNull {
            it.equals("app/build.gradle.kts", ignoreCase = true)
        }
        if (appKey != null) {
            var gradle = result[appKey].orEmpty()
            // Avoid mixing deprecated kapt() with ksp()
            if (!gradle.contains("com.google.devtools.ksp")) {
                gradle = if (gradle.contains("plugins {")) {
                    gradle.replaceFirst(
                        Regex("""(plugins\s*\{)"""),
                        "$1\n    id(\"com.google.devtools.ksp\")"
                    )
                } else {
                    "plugins {\n    id(\"com.google.devtools.ksp\")\n}\n\n$gradle"
                }
            }
            val missingDeps = buildList {
                if (!gradle.contains("room-runtime")) {
                    add("    implementation(\"androidx.room:room-runtime:$ROOM_VERSION\")")
                }
                if (!gradle.contains("room-ktx")) {
                    add("    implementation(\"androidx.room:room-ktx:$ROOM_VERSION\")")
                }
                if (!gradle.contains("room-compiler")) {
                    add("    ksp(\"androidx.room:room-compiler:$ROOM_VERSION\")")
                }
            }
            if (missingDeps.isNotEmpty()) {
                val depsBlock = missingDeps.joinToString("\n")
                gradle = if (gradle.contains(Regex("""dependencies\s*\{"""))) {
                    gradle.replaceFirst(
                        Regex("""(dependencies\s*\{)"""),
                        "$1\n$depsBlock"
                    )
                } else {
                    "$gradle\n\ndependencies {\n$depsBlock\n}\n"
                }
            }
            result[appKey] = gradle
        }

        return result
    }

    internal fun toSnakeCase(input: String): String {
        val cleaned = input.trim().replace(Regex("[^A-Za-z0-9_]"), "_")
        if (cleaned.isBlank()) return "item"
        return cleaned
            .replace(Regex("([a-z0-9])([A-Z])"), "$1_$2")
            .replace(Regex("([A-Z]+)([A-Z][a-z])"), "$1_$2")
            .replace(Regex("_+"), "_")
            .trim('_')
            .lowercase(Locale.US)
    }

    private fun entityBaseName(entityClassName: String): String =
        entityClassName.removeSuffix("Entity").ifBlank { entityClassName }

    private fun deriveEntityBaseName(appName: String, idea: String): String {
        val stopWords = setOf("app", "my", "the", "a", "an", "build", "create", "make", "design", "android", "compose", "offline", "local", "room", "database", "with", "for", "and")
        val tokens = "$appName $idea"
            .replace(Regex("[^A-Za-z0-9\\s]"), " ")
            .split(Regex("\\s+"))
            .map { it.trim() }
            .filter { it.length >= 3 && it.lowercase(Locale.US) !in stopWords }
        val chosen = tokens.firstOrNull() ?: "Item"
        return chosen.lowercase(Locale.US).replaceFirstChar { it.uppercaseChar() }.removeSuffix("s")
            .ifBlank { "Item" }
    }

    private fun String.containsAny(vararg keywords: String): Boolean =
        keywords.any { this.contains(it) }

    private fun escapeJson(value: String): String =
        value.replace("\\", "\\\\").replace("\"", "\\\"")

    private fun sha256Hex(value: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(value.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
