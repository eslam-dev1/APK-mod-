package com.example.apkgod.data

import android.app.ActivityManager
import android.content.Context

enum class LowRamMode(val id: String, val displayName: String) {
    AUTO("auto", "Auto"),
    ON("on", "On"),
    OFF("off", "Off");

    companion object {
        fun fromId(id: String?): LowRamMode =
            entries.firstOrNull { it.id == id } ?: AUTO
    }
}

/**
 * Resolves device RAM tier once and supplies safe memory budgets for caches,
 * logs, undo history, and syntax highlighting on low-RAM Android devices.
 */
object DeviceMemoryProfile {
    private const val LOW_RAM_THRESHOLD_BYTES = 3_500_000_000L // ~3.5 GB

    @Volatile
    var detectedLowRamDevice: Boolean = false
        private set

    @Volatile
    var userOverride: LowRamMode = LowRamMode.AUTO
        private set

    val isLowRamDevice: Boolean
        get() = when (userOverride) {
            LowRamMode.AUTO -> detectedLowRamDevice
            LowRamMode.ON -> true
            LowRamMode.OFF -> false
        }

    fun initialize(context: Context): Boolean {
        val detected = runCatching {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return@runCatching false
            if (am.isLowRamDevice) return@runCatching true
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            info.totalMem in 1L..LOW_RAM_THRESHOLD_BYTES
        }.getOrDefault(false)
        detectedLowRamDevice = detected
        return isLowRamDevice
    }

    fun setDetectedForTest(detected: Boolean) {
        detectedLowRamDevice = detected
    }

    fun setUserOverride(mode: LowRamMode): Boolean {
        userOverride = mode
        return isLowRamDevice
    }

    fun terminalLogCap(lowRam: Boolean = isLowRamDevice): Int = if (lowRam) 200 else 500

    fun buildLogCap(lowRam: Boolean = isLowRamDevice): Int = if (lowRam) 200 else 400

    fun runtimeDiagnosticsCap(lowRam: Boolean = isLowRamDevice): Int = if (lowRam) 20 else 40

    fun syntaxHighlightMaxChars(lowRam: Boolean = isLowRamDevice): Int = if (lowRam) 16_000 else 40_000

    fun syntaxCacheEntries(lowRam: Boolean = isLowRamDevice): Int = if (lowRam) 4 else 8

    fun editorUndoLimit(lowRam: Boolean = isLowRamDevice): Int = if (lowRam) 20 else 50
}
