package com.screentranslator.mlkit

import android.content.Context
import android.content.SharedPreferences
import android.graphics.Color
import java.util.Locale

data class OverlayStyle(
    val textColor: Int = OverlayStylePrefs.DEFAULT_TEXT_COLOR,
    val bgColor: Int = OverlayStylePrefs.DEFAULT_BG_COLOR,
    val bgAlpha: Int = OverlayStylePrefs.DEFAULT_BG_ALPHA,
    val borderColor: Int = OverlayStylePrefs.DEFAULT_BORDER_COLOR,
    val borderAlpha: Int = OverlayStylePrefs.DEFAULT_BORDER_ALPHA,
    val borderWidthDp: Float = OverlayStylePrefs.DEFAULT_BORDER_WIDTH_DP,
    val paddingHDp: Float = OverlayStylePrefs.DEFAULT_PADDING_H_DP,
    val paddingVDp: Float = OverlayStylePrefs.DEFAULT_PADDING_V_DP
) {
    fun bgColorWithAlpha(): Int = Color.argb(
        bgAlpha.coerceIn(0, 255),
        Color.red(bgColor),
        Color.green(bgColor),
        Color.blue(bgColor)
    )

    fun borderColorWithAlpha(): Int = Color.argb(
        borderAlpha.coerceIn(0, 255),
        Color.red(borderColor),
        Color.green(borderColor),
        Color.blue(borderColor)
    )
}

object OverlayStylePrefs {
    private const val PREFS_NAME = "overlay_style_prefs"

    private const val KEY_TEXT_COLOR = "text_color"
    private const val KEY_BG_COLOR = "bg_color"
    private const val KEY_BG_ALPHA = "bg_alpha"
    private const val KEY_BORDER_COLOR = "border_color"
    private const val KEY_BORDER_ALPHA = "border_alpha"
    private const val KEY_BORDER_WIDTH_DP = "border_width_dp"
    private const val KEY_PADDING_H_DP = "padding_h_dp"
    private const val KEY_PADDING_V_DP = "padding_v_dp"

    val DEFAULT_TEXT_COLOR: Int = Color.rgb(255, 255, 255)   // #FFFFFF
    val DEFAULT_BG_COLOR: Int = Color.rgb(22, 24, 28)        // #16181C
    const val DEFAULT_BG_ALPHA: Int = 225                    // 약 88%
    val DEFAULT_BORDER_COLOR: Int = Color.rgb(255, 255, 255) // #FFFFFF
    const val DEFAULT_BORDER_ALPHA: Int = 140                // 약 55%
    const val DEFAULT_BORDER_WIDTH_DP: Float = 1.0f          // 1.0dp
    const val DEFAULT_PADDING_H_DP: Float = 4.0f             // 좌우 4.0dp
    const val DEFAULT_PADDING_V_DP: Float = 2.0f             // 상하 2.0dp

    const val MAX_BORDER_WIDTH_DP: Float = 5.0f
    const val MAX_PADDING_DP: Float = 20.0f

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun load(context: Context): OverlayStyle {
        val p = prefs(context)
        return OverlayStyle(
            textColor = toOpaqueRgb(p.getInt(KEY_TEXT_COLOR, DEFAULT_TEXT_COLOR)),
            bgColor = toOpaqueRgb(p.getInt(KEY_BG_COLOR, DEFAULT_BG_COLOR)),
            bgAlpha = p.getInt(KEY_BG_ALPHA, DEFAULT_BG_ALPHA).coerceIn(0, 255),
            borderColor = toOpaqueRgb(p.getInt(KEY_BORDER_COLOR, DEFAULT_BORDER_COLOR)),
            borderAlpha = p.getInt(KEY_BORDER_ALPHA, DEFAULT_BORDER_ALPHA).coerceIn(0, 255),
            borderWidthDp = p.getFloat(KEY_BORDER_WIDTH_DP, DEFAULT_BORDER_WIDTH_DP)
                .coerceIn(0f, MAX_BORDER_WIDTH_DP),
            paddingHDp = p.getFloat(KEY_PADDING_H_DP, DEFAULT_PADDING_H_DP)
                .coerceIn(0f, MAX_PADDING_DP),
            paddingVDp = p.getFloat(KEY_PADDING_V_DP, DEFAULT_PADDING_V_DP)
                .coerceIn(0f, MAX_PADDING_DP)
        )
    }

    fun save(context: Context, style: OverlayStyle) {
        prefs(context).edit()
            .putInt(KEY_TEXT_COLOR, toOpaqueRgb(style.textColor))
            .putInt(KEY_BG_COLOR, toOpaqueRgb(style.bgColor))
            .putInt(KEY_BG_ALPHA, style.bgAlpha.coerceIn(0, 255))
            .putInt(KEY_BORDER_COLOR, toOpaqueRgb(style.borderColor))
            .putInt(KEY_BORDER_ALPHA, style.borderAlpha.coerceIn(0, 255))
            .putFloat(KEY_BORDER_WIDTH_DP, style.borderWidthDp.coerceIn(0f, MAX_BORDER_WIDTH_DP))
            .putFloat(KEY_PADDING_H_DP, style.paddingHDp.coerceIn(0f, MAX_PADDING_DP))
            .putFloat(KEY_PADDING_V_DP, style.paddingVDp.coerceIn(0f, MAX_PADDING_DP))
            .apply()
    }

    fun reset(context: Context): OverlayStyle {
        val defaultStyle = OverlayStyle()
        save(context, defaultStyle)
        return defaultStyle
    }

    fun registerListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        prefs(context).registerOnSharedPreferenceChangeListener(listener)
    }

    fun unregisterListener(
        context: Context,
        listener: SharedPreferences.OnSharedPreferenceChangeListener
    ) {
        prefs(context).unregisterOnSharedPreferenceChangeListener(listener)
    }

    fun toOpaqueRgb(color: Int): Int =
        Color.rgb(Color.red(color), Color.green(color), Color.blue(color))

    fun toHexRgb(color: Int): String =
        String.format(Locale.US, "#%06X", 0xFFFFFF and color)

    fun parseHexRgb(raw: String): Int? {
        val trimmed = raw.trim()
        val normalized = if (trimmed.startsWith("#")) trimmed else "#$trimmed"
        if (!Regex("^#[0-9A-Fa-f]{6}$").matches(normalized)) return null
        return try {
            toOpaqueRgb(Color.parseColor(normalized))
        } catch (_: IllegalArgumentException) {
            null
        }
    }
}
