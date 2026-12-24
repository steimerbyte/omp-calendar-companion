package com.steimerbyte.ompcalendar.ompweb

import java.util.Locale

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

    /** Macht eine Farbangabe aus dem UI-Eingang servertauglich; leer/ungueltig -> "accent". */
    internal fun normalizeServerColor(value: String?): String {
        val normalized = value?.trim()?.lowercase(Locale.US).orEmpty()
        if (normalized.isEmpty()) return "accent"
        PRESET_NAMES.firstOrNull { it.first == normalized }?.let { return it.first }
        val hex = parseHex(normalized) ?: return "accent"
        return toHex(hex)
    }
}
