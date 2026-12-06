package edu.bu.cs501.habitable.domain.rules

import edu.bu.cs501.habitable.domain.model.Reading

/**
 * Mold risk from the thermometer's humidity readings.
 *
 * Mold grows when indoor relative humidity stays high for long periods; the US EPA
 * recommends keeping it below 60 %. Habitable flags a risk only when **every**
 * humidity reading of the last 24 hours is at or above [THRESHOLD_PCT] and the
 * readings really cover the day (no stretch longer than [MAX_GAP_MILLIS] without
 * one), so a short shower or a sensor dropout never raises it.
 * Pure Kotlin so the rule is unit-tested (MoldRiskTest).
 */
object MoldRisk {
    const val THRESHOLD_PCT = 60.0
    const val WINDOW_MILLIS: Long = 24L * 60 * 60 * 1000
    const val MAX_GAP_MILLIS: Long = 60L * 60 * 1000

    /** True when the last 24 hours before [nowMillis] were humid all the time. */
    fun atRisk(readings: List<Reading>, nowMillis: Long): Boolean {
        val from = nowMillis - WINDOW_MILLIS
        val humid = readings
            .filter { it.recordedAtMillis in from..nowMillis && it.humidityPct != null }
            .sortedBy { it.recordedAtMillis }
        if (humid.isEmpty()) return false
        if (humid.any { it.humidityPct!! < THRESHOLD_PCT }) return false
        // Coverage: starts near the beginning of the window, ends near now, no long holes.
        if (humid.first().recordedAtMillis - from > MAX_GAP_MILLIS) return false
        if (nowMillis - humid.last().recordedAtMillis > MAX_GAP_MILLIS) return false
        return humid.zipWithNext().none { (a, b) -> b.recordedAtMillis - a.recordedAtMillis > MAX_GAP_MILLIS }
    }
}
