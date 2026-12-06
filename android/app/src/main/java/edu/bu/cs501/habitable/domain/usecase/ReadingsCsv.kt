package edu.bu.cs501.habitable.domain.usecase

import edu.bu.cs501.habitable.domain.model.Reading
import edu.bu.cs501.habitable.domain.rules.HeatRules
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Every reading as a CSV file an inspector, lawyer or spreadsheet can open:
 * Boston local time, temperature, humidity, the legal minimum at that moment,
 * whether the reading was below it, and the quality flags (gaps, jumps,
 * simulated). Pure Kotlin so the format is unit-tested (ReadingsCsvTest).
 */
object ReadingsCsv {
    const val HEADER = "time_boston,temp_f,humidity_pct,legal_min_f,below_limit,flags"

    fun build(readings: List<Reading>, zone: ZoneId = HeatRules.BOSTON): String {
        val fmt = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm", Locale.US).withZone(zone)
        return buildString {
            appendLine(HEADER)
            for (r in readings.sortedBy { it.recordedAtMillis }) {
                val limit = HeatRules.requiredMinimumF(r.recordedAtMillis, zone)
                val below = limit != null && r.tempF < limit
                append(fmt.format(Instant.ofEpochMilli(r.recordedAtMillis))).append(',')
                append(one(r.tempF)).append(',')
                append(r.humidityPct?.let(::one) ?: "").append(',')
                append(limit?.toString() ?: "").append(',')
                append(if (below) "yes" else "no").append(',')
                appendLine(quote(r.flags.map { it.name }.sorted().joinToString(" ")))
            }
        }
    }

    private fun one(v: Double) = String.format(Locale.US, "%.1f", v)

    /** RFC 4180: quote a field that contains a comma, quote or line break. */
    fun quote(field: String): String =
        if (field.any { it == ',' || it == '"' || it == '\n' || it == '\r' }) "\"" + field.replace("\"", "\"\"") + "\"" else field
}
