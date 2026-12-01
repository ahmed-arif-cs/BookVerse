package com.agcompanies.bookverse.core.performance

import android.app.Activity
import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import androidx.core.content.getSystemService

data class PerformanceAssessment(
    val isLowRamDevice: Boolean,
    val totalMemoryMb: Long,
    val slowFrameCount: Int,
    val shouldSuggestReduceEffects: Boolean,
)

class DevicePerformanceMonitor(private val context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isReduceEffectsEnabled(): Boolean = prefs.getBoolean(KEY_REDUCE_EFFECTS, false)

    fun setReduceEffectsEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_REDUCE_EFFECTS, enabled).apply()
    }

    fun isSuggestionDismissed(): Boolean = prefs.getBoolean(KEY_SUGGESTION_DISMISSED, false)

    fun markSuggestionDismissed() {
        prefs.edit().putBoolean(KEY_SUGGESTION_DISMISSED, true).apply()
    }

    fun assessDeviceCapability(slowFrameCount: Int = 0): PerformanceAssessment {
        val am = context.getSystemService<ActivityManager>()
        val isLowRam = am?.isLowRamDevice ?: false
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalMb = memInfo.totalMem / (1024L * 1024L)
        val lowMemoryTier = totalMb in 1L..LOW_MEMORY_THRESHOLD_MB
        val shouldSuggest = !isReduceEffectsEnabled() &&
            !isSuggestionDismissed() &&
            (isLowRam || lowMemoryTier || slowFrameCount >= SLOW_FRAME_THRESHOLD)
        return PerformanceAssessment(
            isLowRamDevice = isLowRam,
            totalMemoryMb = totalMb,
            slowFrameCount = slowFrameCount,
            shouldSuggestReduceEffects = shouldSuggest,
        )
    }

    fun attachFrameMetricsObserver(
        activity: Activity,
        onSlowFramesDetected: () -> Unit,
    ): (() -> Unit)? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.N) return null
        val window: Window = activity.window ?: return null
        var slowFrames = 0
        var notified = false
        val listener = Window.OnFrameMetricsAvailableListener { _, frameMetrics, _ ->
            if (notified) return@OnFrameMetricsAvailableListener
            val totalDurationNs = frameMetrics.getMetric(FrameMetrics.TOTAL_DURATION)
            if (totalDurationNs > SLOW_FRAME_DURATION_NS) {
                slowFrames++
                if (slowFrames >= SLOW_FRAME_THRESHOLD &&
                    !isReduceEffectsEnabled() &&
                    !isSuggestionDismissed()
                ) {
                    notified = true
                    onSlowFramesDetected()
                }
            }
        }
        val handler = Handler(Looper.getMainLooper())
        window.addOnFrameMetricsAvailableListener(listener, handler)
        return {
            runCatching { window.removeOnFrameMetricsAvailableListener(listener) }
        }
    }

    companion object {
        private const val PREFS_NAME = "bookverse_settings"
        private const val KEY_REDUCE_EFFECTS = "reduce_effects"
        private const val KEY_SUGGESTION_DISMISSED = "reduce_effects_suggestion_dismissed"
        private const val LOW_MEMORY_THRESHOLD_MB = 3072L
        private const val SLOW_FRAME_DURATION_NS = 32_000_000L
        const val SLOW_FRAME_THRESHOLD = 12
    }
}
