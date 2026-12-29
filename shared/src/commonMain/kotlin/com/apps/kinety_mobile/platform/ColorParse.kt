package com.apps.kinety_mobile.platform

/**
 * Igual que `android.graphics.Color.parseColor`: `#RRGGBB`, `#AARRGGBB` o un nombre de color.
 * Devuelve el color ARGB o lanza [IllegalArgumentException].
 */
fun parseColorArgb(value: String): Int {
    if (value.startsWith("#")) {
        val hex = value.substring(1)
        val parsed = hex.toLongOrNull(16) ?: throw IllegalArgumentException("Unknown color")
        return when (hex.length) {
            6 -> (parsed or 0xFF000000L).toInt()
            8 -> parsed.toInt()
            else -> throw IllegalArgumentException("Unknown color")
        }
    }
    return NAMED_COLORS[value.lowercase()] ?: throw IllegalArgumentException("Unknown color")
}

private val NAMED_COLORS: Map<String, Int> = mapOf(
    "black" to 0xFF000000.toInt(),
    "darkgray" to 0xFF444444.toInt(),
    "gray" to 0xFF888888.toInt(),
    "lightgray" to 0xFFCCCCCC.toInt(),
    "white" to 0xFFFFFFFF.toInt(),
    "red" to 0xFFFF0000.toInt(),
    "green" to 0xFF00FF00.toInt(),
    "blue" to 0xFF0000FF.toInt(),
    "yellow" to 0xFFFFFF00.toInt(),
    "cyan" to 0xFF00FFFF.toInt(),
    "magenta" to 0xFFFF00FF.toInt(),
    "aqua" to 0xFF00FFFF.toInt(),
    "fuchsia" to 0xFFFF00FF.toInt(),
    "darkgrey" to 0xFF444444.toInt(),
    "grey" to 0xFF888888.toInt(),
    "lightgrey" to 0xFFCCCCCC.toInt(),
    "lime" to 0xFF00FF00.toInt(),
    "maroon" to 0xFF800000.toInt(),
    "navy" to 0xFF000080.toInt(),
    "olive" to 0xFF808000.toInt(),
    "purple" to 0xFF800080.toInt(),
    "silver" to 0xFFC0C0C0.toInt(),
    "teal" to 0xFF008080.toInt()
)
