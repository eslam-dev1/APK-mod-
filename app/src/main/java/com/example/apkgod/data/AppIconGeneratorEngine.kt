package com.example.apkgod.data

object AppIconGeneratorEngine {

    data class IconTemplate(
        val id: String,
        val name: String,
        val svgPath: String,
        val description: String
    )

    val templates = listOf(
        IconTemplate(
            id = "rocket",
            name = "Rocket Ship",
            svgPath = "M12 2.5s-4 4-4 10a4 4 0 008 0c0-6-4-10-4-10z M12 16.5v5 M9.5 19.5h5",
            description = "High velocity launch & speed"
        ),
        IconTemplate(
            id = "code",
            name = "Code Brackets",
            svgPath = "M9 8L5 12l4 4 M15 8l4 4-4 4 M10.5 17l3-10",
            description = "Developer syntax & IDE icon"
        ),
        IconTemplate(
            id = "shield",
            name = "Security Shield",
            svgPath = "M12 2L4 5v6c0 5.5 3.8 10.7 8 12 4.2-1.3 8-6.5 8-12V5l-8-3z M9 12l2 2 4-4",
            description = "Robust security & pro-guard"
        ),
        IconTemplate(
            id = "sparkle",
            name = "AI Sparkle",
            svgPath = "M12 2v4 M12 18v4 M2 12h4 M18 12h4 M5.3 5.3l2.8 2.8 M15.9 15.9l2.8 2.8 M5.3 18.7l2.8-2.8 M15.9 8.1l2.8-2.8",
            description = "Artificial intelligence & magic"
        ),
        IconTemplate(
            id = "android",
            name = "Android Mascot",
            svgPath = "M6 10h12v10H6z M8 6l-1.5-2.5 M16 6l1.5-2.5 M6 12h12v8H6z",
            description = "Classic Android robot silhouette"
        )
    )

    fun generateForegroundXml(templateId: String, foregroundColorHex: String = "#FFFFFF"): String {
        val template = templates.firstOrNull { it.id == templateId } ?: templates[0]
        return """
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="108dp"
                android:height="108dp"
                android:viewportWidth="24"
                android:viewportHeight="24">
                <path
                    android:fillColor="$foregroundColorHex"
                    android:pathData="${template.svgPath}" />
            </vector>
        """.trimIndent()
    }

    fun generateBackgroundXml(backgroundColorHex: String = "#3B82F6"): String {
        return """
            <vector xmlns:android="http://schemas.android.com/apk/res/android"
                android:width="108dp"
                android:height="108dp"
                android:viewportWidth="108"
                android:viewportHeight="108">
                <path
                    android:fillColor="$backgroundColorHex"
                    android:pathData="M0,0h108v108h-108z" />
            </vector>
        """.trimIndent()
    }

    fun generateMipmapLauncherXml(): String {
        return """
            <?xml version="1.0" encoding="utf-8"?>
            <adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
                <background android:drawable="@drawable/ic_launcher_background" />
                <foreground android:drawable="@drawable/ic_launcher_foreground" />
            </adaptive-icon>
        """.trimIndent()
    }

    fun exportAppIconFiles(
        templateId: String,
        foregroundColorHex: String,
        backgroundColorHex: String,
        existingFiles: Map<String, String>
    ): Map<String, String> {
        val updated = existingFiles.toMutableMap()
        updated["app/src/main/res/drawable/ic_launcher_foreground.xml"] = generateForegroundXml(templateId, foregroundColorHex)
        updated["app/src/main/res/drawable/ic_launcher_background.xml"] = generateBackgroundXml(backgroundColorHex)
        updated["app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml"] = generateMipmapLauncherXml()
        updated["app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml"] = generateMipmapLauncherXml()
        return updated
    }
}
