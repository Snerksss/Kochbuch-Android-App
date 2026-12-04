package com.snerksss.kochbuch.util

import androidx.compose.ui.graphics.Color
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale
import kotlin.math.round

private val germanSymbols = DecimalFormatSymbols(Locale.GERMANY)
private val amountFormatter = DecimalFormat("#.##", germanSymbols)

fun formatAmount(value: Double): String {
    if (!value.isFinite()) return "0"
    val rounded = round(value * 100.0) / 100.0
    return amountFormatter.format(rounded)
}

fun formatDuration(minutes: Int?): String {
    if (minutes == null || minutes <= 0) return "–"
    if (minutes < 60) return "$minutes Min."
    val h = minutes / 60
    val m = minutes % 60
    return if (m > 0) "$h Std. $m Min." else "$h Std."
}

fun difficultyLabel(difficulty: String): String = when (difficulty) {
    "easy" -> "Leicht"
    "hard" -> "Schwer"
    else -> "Mittel"
}

fun parseHexColor(hex: String, fallback: Color = Color(0xFFD97706)): Color {
    return try {
        val clean = hex.removePrefix("#")
        val colorInt = clean.toLong(16)
        when (clean.length) {
            6 -> Color(0xFF000000 or colorInt)
            8 -> Color(colorInt)
            else -> fallback
        }
    } catch (_: Exception) {
        fallback
    }
}
