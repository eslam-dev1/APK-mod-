package com.example.apkgod.data

object ProGuardGeneratorEngine {

    data class DetectedLibrary(
        val name: String,
        val identifier: String,
        val description: String,
        val proguardRules: String
    )

    private val KNOWN_LIBRARIES = listOf(
        DetectedLibrary(
            name = "Retrofit",
            identifier = "retrofit",
            description = "Type-safe HTTP client",
            proguardRules = "# Retrofit\n-keepattributes *Annotation*, Signature, InnerClasses, EnclosingMethod\n-keepclasseswithmembernames class * {\n    @retrofit2.http.* <methods>;\n}\n-dontwarn retrofit2.Platform\n-dontwarn retrofit2.Platform${'$'}Java8"
        ),
        DetectedLibrary(
            name = "Room Database",
            identifier = "room",
            description = "SQLite object mapping library",
            proguardRules = "# Room Database\n-keep class * extends androidx.room.RoomDatabase\n-keep class androidx.room.** { *; }\n-dontwarn androidx.room.**\n-keepattributes *Annotation*, Signature, InnerClasses"
        ),
        DetectedLibrary(
            name = "Kotlinx Serialization",
            identifier = "kotlinx-serialization",
            description = "JSON serialization & deserialization",
            proguardRules = "# Kotlinx Serialization\n-keepattributes *Annotation*, InnerClasses, Signature\n-keepclassmembers class * {\n    @kotlinx.serialization.Serializable <fields>;\n}\n-keep,allowaccessmodification class * implements kotlinx.serialization.KSerializer"
        ),
        DetectedLibrary(
            name = "OkHttp",
            identifier = "okhttp",
            description = "HTTP & HTTP/2 client for Java and Android",
            proguardRules = "# OkHttp\n-dontwarn okhttp3.**\n-dontwarn okio.**\n-keepattributes Signature, InnerClasses, EnclosingMethod\n-removenamespacedclasses\n-keep class okhttp3.** { *; }"
        ),
        DetectedLibrary(
            name = "Coil Image Loader",
            identifier = "coil",
            description = "Image loading library for Compose",
            proguardRules = "# Coil\n-dontwarn coil3.**\n-keep class coil3.** { *; }"
        ),
        DetectedLibrary(
            name = "Coroutines",
            identifier = "kotlinx-coroutines",
            description = "Asynchronous programming",
            proguardRules = "# Coroutines\n-keepattributes InnerClasses, Signature, DataSource\n-dontwarn kotlinx.coroutines.**\n-keep class kotlinx.coroutines.internal.MainDispatcherFactory { *; }\n-keep class kotlinx.coroutines.CoroutineExceptionHandler { *; }"
        ),
        DetectedLibrary(
            name = "Gson / JSON",
            identifier = "gson",
            description = "Java serialization library",
            proguardRules = "# Gson\n-keepattributes Signature\n-keepattributes *Annotation*\n-keepclassmembers class * { @com.google.gson.annotations.SerializedName <fields>; }"
        )
    )

    fun analyzeAndGenerateRules(projectFiles: Map<String, String>): Pair<List<DetectedLibrary>, String> {
        val allContent = projectFiles.values.joinToString("\n") { it.lowercase() }
        val detected = mutableListOf<DetectedLibrary>()
        val sb = StringBuilder()

        sb.append("# AI-Generated ProGuard / R8 Rules for Release Build\n")
        sb.append("# Auto-inspected from project dependencies & source code\n\n")

        // Standard recommended attributes
        sb.append("# Recommended Standard Rules\n")
        sb.append("-keepattributes SourceFile, LineNumberTable\n")
        sb.append("-renamesourcefileattribute SourceFile\n")
        sb.append("-dontwarn sun.misc.Unsafe\n\n")

        KNOWN_LIBRARIES.forEach { lib ->
            if (allContent.contains(lib.identifier) || allContent.contains(lib.name.lowercase())) {
                detected.add(lib)
                sb.append("${lib.proguardRules}\n\n")
            }
        }

        // If no specific libraries detected, add standard compose/kotlin keep rules
        if (detected.isEmpty()) {
            sb.append("# Standard Kotlin & Jetpack Compose Keeps\n")
            sb.append("-keep class androidx.compose.** { *; }\n")
            sb.append("-keepattributes *Annotation*, Signature, InnerClasses\n")
        }

        return detected to sb.toString().trim()
    }
}
