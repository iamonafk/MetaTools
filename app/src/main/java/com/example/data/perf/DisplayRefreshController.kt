package com.example.data.perf

import android.app.Activity
import android.content.Context
import android.os.Build
import android.view.Display
import android.view.WindowManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

enum class RefreshRatePreference(val label: String) {
    AUTO_HIGHEST("Adaptive High Refresh (Up to 120Hz+)"),
    MATCH_120HZ("Prefer 120Hz (If Supported)"),
    MATCH_90HZ("Prefer 90Hz (If Supported)"),
    SYSTEM_DEFAULT("System Default (60Hz / Device Policy)")
}

data class DisplayRefreshStatus(
    val activeRefreshHz: Float = 60f,
    val maxSupportedHz: Float = 60f,
    val supportedRatesHz: List<Float> = listOf(60f),
    val preference: RefreshRatePreference = RefreshRatePreference.AUTO_HIGHEST,
    val isHighRefreshActive: Boolean = false
)

/**
 * Hardware-safe display refresh controller supporting 60Hz / 90Hz / 120Hz+ adaptive pacing.
 * Never forces unsupported display modes and preserves system power/thermal fallback.
 */
object DisplayRefreshController {

    private const val PREFS_NAME = "metatools_prefs"
    private const val KEY_REFRESH_PREF = "key_display_refresh_pref"

    private val _status = MutableStateFlow(DisplayRefreshStatus())
    val status: StateFlow<DisplayRefreshStatus> = _status.asStateFlow()

    fun getPreference(context: Context): RefreshRatePreference {
        val raw = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_REFRESH_PREF, RefreshRatePreference.AUTO_HIGHEST.name)
        return runCatching { RefreshRatePreference.valueOf(raw ?: "") }
            .getOrDefault(RefreshRatePreference.AUTO_HIGHEST)
    }

    fun setPreference(activity: Activity?, context: Context, pref: RefreshRatePreference) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_REFRESH_PREF, pref.name)
            .apply()
        if (activity != null) {
            applyOptimalRefreshRate(activity, pref)
        } else {
            _status.value = _status.value.copy(preference = pref)
        }
    }

    fun applyOptimalRefreshRate(
        activity: Activity,
        overridePref: RefreshRatePreference? = null
    ): DisplayRefreshStatus {
        val pref = overridePref ?: getPreference(activity)
        return runCatching {
            val display: Display? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                activity.display
            } else {
                @Suppress("DEPRECATION")
                (activity.getSystemService(Context.WINDOW_SERVICE) as? WindowManager)?.defaultDisplay
            }
            if (display == null) {
                val fallback = DisplayRefreshStatus(preference = pref)
                _status.value = fallback
                return fallback
            }

            val currentMode = display.mode
            val supportedModes = display.supportedModes.orEmpty()
            val sameResolutionModes = supportedModes.filter {
                it.physicalWidth == currentMode.physicalWidth &&
                    it.physicalHeight == currentMode.physicalHeight
            }.ifEmpty { listOf(currentMode) }

            val distinctRates = sameResolutionModes
                .map { it.refreshRate }
                .distinctBy { it.roundToInt() }
                .sorted()

            val targetMode = when (pref) {
                RefreshRatePreference.SYSTEM_DEFAULT -> null
                RefreshRatePreference.AUTO_HIGHEST ->
                    sameResolutionModes.maxByOrNull { it.refreshRate }
                RefreshRatePreference.MATCH_120HZ ->
                    sameResolutionModes.filter { it.refreshRate >= 115f }.maxByOrNull { it.refreshRate }
                        ?: sameResolutionModes.maxByOrNull { it.refreshRate }
                RefreshRatePreference.MATCH_90HZ ->
                    sameResolutionModes.minByOrNull { kotlin.math.abs(it.refreshRate - 90f) }
            }

            val window = activity.window
            if (window != null) {
                val params = window.attributes
                val targetModeId = targetMode?.modeId ?: 0
                if (params.preferredDisplayModeId != targetModeId) {
                    params.preferredDisplayModeId = targetModeId
                    window.attributes = params
                }
            }

            val effectiveHz = targetMode?.refreshRate ?: currentMode.refreshRate
            val maxHz = distinctRates.maxOrNull() ?: currentMode.refreshRate
            val nextStatus = DisplayRefreshStatus(
                activeRefreshHz = effectiveHz,
                maxSupportedHz = maxHz,
                supportedRatesHz = if (distinctRates.isNotEmpty()) distinctRates else listOf(currentMode.refreshRate),
                preference = pref,
                isHighRefreshActive = effectiveHz >= 89f
            )
            _status.value = nextStatus
            nextStatus
        }.getOrElse {
            val fallback = DisplayRefreshStatus(preference = pref)
            _status.value = fallback
            fallback
        }
    }
}
