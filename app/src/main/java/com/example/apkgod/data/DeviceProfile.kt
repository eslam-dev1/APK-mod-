package com.example.apkgod.data

import androidx.compose.ui.graphics.Color

enum class DeviceCutoutType {
    NONE,
    CENTER_PUNCH_HOLE,
    LEFT_PUNCH_HOLE,
    PILL_CUTOUT,
    BEZEL_SPEAKER
}

enum class NavigationStyle(val label: String) {
    GESTURE_PILL("Gesture Nav"),
    THREE_BUTTON("3-Button Nav"),
    HIDDEN("No Nav Bar")
}

enum class FrameChassisColor(
    val displayName: String,
    val bodyColor: Color,
    val rimColor: Color,
    val accentColor: Color
) {
    OBSIDIAN("Obsidian Black", Color(0xFF171E27), Color(0xFF334155), Color(0xFF0F172A)),
    TITANIUM("Titanium Gray", Color(0xFF334155), Color(0xFF64748B), Color(0xFF1E293B)),
    FROST("Frost Silver", Color(0xFFCBD5E1), Color(0xFF94A3B8), Color(0xFFE2E8F0)),
    HAZEL("Sage Hazel", Color(0xFF28362D), Color(0xFF4C6B59), Color(0xFF1B2620))
}

data class DeviceProfile(
    val id: String,
    val name: String,
    val category: String,
    val screenWidthDp: Int,
    val screenHeightDp: Int,
    val cornerRadiusDp: Int = 28,
    val bezelThicknessDp: Int = 10,
    val cutoutType: DeviceCutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
    val cutoutSizeDp: Int = 12,
    val screenDensityLabel: String = "420 dpi (xxhdpi)",
    val aspectRatioLabel: String = "20:9",
    val isTablet: Boolean = false
) {
    val isResponsive: Boolean
        get() = screenWidthDp <= 0 || screenHeightDp <= 0

    val windowSizeClass: String
        get() = when {
            isResponsive -> "Adaptive"
            screenWidthDp < 600 -> "Compact Width"
            screenWidthDp < 840 -> "Medium Width"
            else -> "Expanded Width"
        }

    fun getDimensions(isLandscape: Boolean): Pair<Int, Int> {
        return if (isResponsive) {
            0 to 0
        } else if (isLandscape) {
            screenHeightDp to screenWidthDp
        } else {
            screenWidthDp to screenHeightDp
        }
    }
}

object DeviceProfiles {
    val FIT_CANVAS = DeviceProfile(
        id = "fit_canvas",
        name = "Fit Canvas",
        category = "Responsive",
        screenWidthDp = 0,
        screenHeightDp = 0,
        bezelThicknessDp = 0,
        cornerRadiusDp = 0,
        cutoutType = DeviceCutoutType.NONE,
        aspectRatioLabel = "Auto-Stretch",
        screenDensityLabel = "Adaptive"
    )

    val PIXEL_8 = DeviceProfile(
        id = "pixel_8",
        name = "Pixel 8",
        category = "Modern Phone",
        screenWidthDp = 412,
        screenHeightDp = 892,
        cornerRadiusDp = 28,
        bezelThicknessDp = 10,
        cutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
        cutoutSizeDp = 12,
        aspectRatioLabel = "20:9 (6.2\")",
        screenDensityLabel = "428 dpi (xxhdpi)"
    )

    val GALAXY_S24 = DeviceProfile(
        id = "galaxy_s24",
        name = "Galaxy S24",
        category = "Modern Phone",
        screenWidthDp = 393,
        screenHeightDp = 852,
        cornerRadiusDp = 26,
        bezelThicknessDp = 9,
        cutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
        cutoutSizeDp = 11,
        aspectRatioLabel = "19.5:9 (6.2\")",
        screenDensityLabel = "416 dpi (xxhdpi)"
    )

    val COMPACT_PHONE = DeviceProfile(
        id = "compact_phone",
        name = "Compact Phone",
        category = "Budget / SE",
        screenWidthDp = 360,
        screenHeightDp = 640,
        cornerRadiusDp = 18,
        bezelThicknessDp = 12,
        cutoutType = DeviceCutoutType.BEZEL_SPEAKER,
        cutoutSizeDp = 0,
        aspectRatioLabel = "16:9 (5.0\")",
        screenDensityLabel = "320 dpi (xhdpi)"
    )

    val FLAGSHIP_MAX = DeviceProfile(
        id = "flagship_max",
        name = "Pixel 9 Pro XL",
        category = "Flagship Max",
        screenWidthDp = 412,
        screenHeightDp = 920,
        cornerRadiusDp = 28,
        bezelThicknessDp = 9,
        cutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
        cutoutSizeDp = 12,
        aspectRatioLabel = "20:9 (6.8\")",
        screenDensityLabel = "486 dpi (xxxhdpi)"
    )

    val FOLDABLE_COVER = DeviceProfile(
        id = "foldable_cover",
        name = "Z Fold Cover",
        category = "Foldable",
        screenWidthDp = 320,
        screenHeightDp = 760,
        cornerRadiusDp = 22,
        bezelThicknessDp = 9,
        cutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
        cutoutSizeDp = 10,
        aspectRatioLabel = "23.1:9 (6.2\")",
        screenDensityLabel = "402 dpi (xxhdpi)"
    )

    val TABLET_SCREEN = DeviceProfile(
        id = "tablet_screen",
        name = "Pixel Tablet",
        category = "Tablet",
        screenWidthDp = 640,
        screenHeightDp = 960,
        cornerRadiusDp = 24,
        bezelThicknessDp = 14,
        cutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
        cutoutSizeDp = 10,
        aspectRatioLabel = "16:10 (11.0\")",
        screenDensityLabel = "276 dpi (hdpi)",
        isTablet = true
    )

    val CUSTOM = DeviceProfile(
        id = "custom_device",
        name = "Custom Size",
        category = "Custom",
        screenWidthDp = 390,
        screenHeightDp = 844,
        cornerRadiusDp = 24,
        bezelThicknessDp = 10,
        cutoutType = DeviceCutoutType.CENTER_PUNCH_HOLE,
        cutoutSizeDp = 11,
        aspectRatioLabel = "Custom ratio",
        screenDensityLabel = "Custom dpi"
    )

    val all: List<DeviceProfile> = listOf(
        FIT_CANVAS,
        PIXEL_8,
        GALAXY_S24,
        COMPACT_PHONE,
        FLAGSHIP_MAX,
        FOLDABLE_COVER,
        TABLET_SCREEN,
        CUSTOM
    )

    fun findById(id: String): DeviceProfile {
        return all.firstOrNull { it.id == id } ?: PIXEL_8
    }
}

data class DeviceFrameState(
    val selectedProfile: DeviceProfile = DeviceProfiles.PIXEL_8,
    val isLandscape: Boolean = false,
    val showHardwareBezel: Boolean = true,
    val showStatusBar: Boolean = true,
    val navigationStyle: NavigationStyle = NavigationStyle.GESTURE_PILL,
    val chassisColor: FrameChassisColor = FrameChassisColor.OBSIDIAN,
    val autoFitScale: Boolean = true,
    val zoomPercent: Int = 100, // 50, 75, 90, 100
    val customWidthDp: Int = 390,
    val customHeightDp: Int = 844
) {
    val activeWidthDp: Int
        get() = if (selectedProfile.id == DeviceProfiles.CUSTOM.id) customWidthDp else selectedProfile.screenWidthDp

    val activeHeightDp: Int
        get() = if (selectedProfile.id == DeviceProfiles.CUSTOM.id) customHeightDp else selectedProfile.screenHeightDp

    fun getDimensions(): Pair<Int, Int> {
        val w = activeWidthDp
        val h = activeHeightDp
        return if (selectedProfile.isResponsive) {
            0 to 0
        } else if (isLandscape) {
            h to w
        } else {
            w to h
        }
    }
}
