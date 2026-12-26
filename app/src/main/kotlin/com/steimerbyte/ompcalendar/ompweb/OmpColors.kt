package com.steimerbyte.ompcalendar.ompweb

import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToInt

object OmpColors {
    const val ACCENT: Int = 0xFF1A73E8.toInt()
    const val SUCCESS: Int = 0xFF188038.toInt()
    const val WARNING: Int = 0xFFE37400.toInt()
    const val DANGER: Int = 0xFFD93025.toInt()
    const val VIOLET: Int = 0xFF9334E6.toInt()

    val PRESETS: List<Int> = listOf(ACCENT, SUCCESS, WARNING, DANGER, VIOLET)

    private val PRESET_NAMES: List<Pair<String, Int>> = listOf(
        "accent" to ACCENT,
        "success" to SUCCESS,
        "warning" to WARNING,
        "danger" to DANGER,
        "violet" to VIOLET
    )

    /** Preset-Name oder Hex-Code -> ARGB; Unbekanntes faellt auf den Akzent zurueck. */
    fun fromServer(value: String?): Int {
        val normalized = value?.trim()?.lowercase(Locale.US).orEmpty()
        if (normalized.isEmpty()) return ACCENT
        PRESET_NAMES.firstOrNull { it.first == normalized }?.let { return it.second }
        return parseHex(normalized) ?: ACCENT
    }

    /** Exakt passendes Preset -> Tokenname, sonst "#rrggbb"; 0 (keine Farbe) -> "accent". */
    fun toServer(argb: Int): String {
        if (argb == 0) return "accent"
        PRESET_NAMES.firstOrNull { it.second == argb }?.let { return it.first }
        return toHex(argb)
    }

    /** Akzeptiert #rgb oder #rrggbb (case-insensitive), sonst null. */
    fun parseHex(text: String): Int? {
        val trimmed = text.trim()
        if (!trimmed.startsWith("#")) return null
        val hex = trimmed.substring(1)
        if (hex.length != 3 && hex.length != 6) return null
        if (!hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) return null
        val expanded = if (hex.length == 3) {
            hex.map { "$it$it" }.joinToString("")
        } else {
            hex
        }
        return (0xFF000000.toInt() or expanded.toLong(16).toInt())
    }

    fun toHex(argb: Int): String = String.format(Locale.US, "#%06x", argb and 0xFFFFFF)

    /** Wie [parseHex], akzeptiert aber zusaetzlich Eingaben ohne fuehrendes '#'. */
    fun parseHexInput(text: String?): Int? {
        val trimmed = text?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        return parseHex(if (trimmed.startsWith("#")) trimmed else "#$trimmed")
    }

    fun argbToRgb(argb: Int): IntArray = intArrayOf(
        (argb shr 16) and 0xFF,
        (argb shr 8) and 0xFF,
        argb and 0xFF
    )

    /** Immer opakes ARGB; Kanaele werden auf 0..255 begrenzt. */
    fun rgbToArgb(red: Int, green: Int, blue: Int): Int {
        val r = red.coerceIn(0, 255)
        val g = green.coerceIn(0, 255)
        val b = blue.coerceIn(0, 255)
        return 0xFF000000.toInt() or (r shl 16) or (g shl 8) or b
    }

    /** Liefert [Hue 0..360, Saettigung 0..1, Helligkeit 0..1]; Graustufen haben Hue 0. */
    fun argbToHsv(argb: Int): FloatArray {
        val red = ((argb shr 16) and 0xFF) / 255f
        val green = ((argb shr 8) and 0xFF) / 255f
        val blue = (argb and 0xFF) / 255f
        val max = maxOf(red, green, blue)
        val min = minOf(red, green, blue)
        val delta = max - min
        var hue = when {
            delta == 0f -> 0f
            max == red -> 60f * (((green - blue) / delta) % 6f)
            max == green -> 60f * ((blue - red) / delta + 2f)
            else -> 60f * ((red - green) / delta + 4f)
        }
        if (hue < 0f) hue += 360f
        val saturation = if (max == 0f) 0f else delta / max
        return floatArrayOf(hue, saturation, max)
    }

    /** HSV -> opakes ARGB; Hue wird auf 0..360 normalisiert, S/V auf 0..1 begrenzt. */
    fun hsvToArgb(hue: Float, saturation: Float, value: Float): Int {
        val h = ((hue % 360f) + 360f) % 360f
        val s = saturation.coerceIn(0f, 1f)
        val v = value.coerceIn(0f, 1f)
        val chroma = v * s
        val x = chroma * (1f - abs((h / 60f) % 2f - 1f))
        val m = v - chroma
        val r: Float
        val g: Float
        val b: Float
        when {
            h < 60f -> {
                r = chroma
                g = x
                b = 0f
            }
            h < 120f -> {
                r = x
                g = chroma
                b = 0f
            }
            h < 180f -> {
                r = 0f
                g = chroma
                b = x
            }
            h < 240f -> {
                r = 0f
                g = x
                b = chroma
            }
            h < 300f -> {
                r = x
                g = 0f
                b = chroma
            }
            else -> {
                r = chroma
                g = 0f
                b = x
            }
        }
        return rgbToArgb(
            ((r + m) * 255f).roundToInt(),
            ((g + m) * 255f).roundToInt(),
            ((b + m) * 255f).roundToInt()
        )
    }

    /** Schwarz oder Weiss passend zur relativen Luminanz (WCAG); immer opak. */
    fun contrastTextColor(argb: Int): Int {
        val (red, green, blue) = argbToRgb(argb)
        val luminance = 0.2126 * linearChannel(red) +
            0.7152 * linearChannel(green) +
            0.0722 * linearChannel(blue)
        return if (luminance > 0.179) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
    }

    private fun linearChannel(channel: Int): Double {
        val srgb = channel / 255.0
        return if (srgb <= 0.03928) srgb / 12.92 else ((srgb + 0.055) / 1.055).pow(2.4)
    }

    /** Macht eine Farbangabe aus dem UI-Eingang servertauglich; leer/ungueltig -> "accent". */
    internal fun normalizeServerColor(value: String?): String {
        val normalized = value?.trim()?.lowercase(Locale.US).orEmpty()
        if (normalized.isEmpty()) return "accent"
        PRESET_NAMES.firstOrNull { it.first == normalized }?.let { return it.first }
        val hex = parseHex(normalized) ?: return "accent"
        return toHex(hex)
    }
}
