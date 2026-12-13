package com.apexdex.app.core.util

import java.util.Locale
import kotlin.math.roundToInt

private val PT_LOCALE = Locale("pt", "PT")

/**
 * Formata uma distância (em km) de forma precisa para a interface:
 * - < 1000 m -> "450 m"
 * - >= 1000 m -> "12,4 km"
 */
fun formatDistance(distanceKm: Double): String {
    val safeKm = distanceKm.coerceAtLeast(0.0)
    val meters = (safeKm * 1000.0).roundToInt()
    return if (meters < 1000) {
        "$meters m"
    } else {
        String.format(PT_LOCALE, "%.1f km", safeKm)
    }
}
