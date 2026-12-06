package edu.bu.cs501.habitable.domain

import com.google.common.truth.Truth.assertThat
import edu.bu.cs501.habitable.domain.model.Reading
import edu.bu.cs501.habitable.domain.model.ReadingFlag
import edu.bu.cs501.habitable.domain.usecase.ReadingsCsv
import org.junit.Test

/** The readings CSV export: columns, Boston time, the legal limit per row, flags, escaping. */
class ReadingsCsvTest {

    private val tenAm = 1_794_322_800_000L // 2026-11-10 10:00 America/New_York
    private val h = 3_600_000L

    @Test
    fun headerAndOneRowPerReading_oldestFirst() {
        val csv = ReadingsCsv.build(
            listOf(
                Reading(sensorId = 1, tempF = 66.04, humidityPct = 41.0, recordedAtMillis = tenAm),
                Reading(sensorId = 1, tempF = 63.0, humidityPct = null, recordedAtMillis = tenAm - 8 * h),
            )
        ).lines().filter { it.isNotEmpty() }
        assertThat(csv[0]).isEqualTo(ReadingsCsv.HEADER)
        assertThat(csv[1]).isEqualTo("2026-11-10 02:00,63.0,,64,yes,")   // night: limit 64, below
        assertThat(csv[2]).isEqualTo("2026-11-10 10:00,66.0,41.0,68,yes,") // day: limit 68, below
        assertThat(csv).hasSize(3)
    }

    @Test
    fun atTheLimit_isNotBelow() {
        val row = ReadingsCsv.build(listOf(Reading(sensorId = 1, tempF = 68.0, humidityPct = 40.0, recordedAtMillis = tenAm))).lines()[1]
        assertThat(row).endsWith(",68,no,")
    }

    @Test
    fun outsideTheHeatingSeason_hasNoLimit() {
        val july = 1_783_872_000_000L // 2026-07-12, outside Sept 15 - May 31
        val row = ReadingsCsv.build(listOf(Reading(sensorId = 1, tempF = 75.0, humidityPct = 55.0, recordedAtMillis = july))).lines()[1]
        assertThat(row).contains(",75.0,55.0,,no,")
    }

    @Test
    fun flagsAreListed_andSortedForStableOutput() {
        val r = Reading(sensorId = 1, tempF = 60.0, humidityPct = 40.0, recordedAtMillis = tenAm,
            flags = setOf(ReadingFlag.SIMULATED, ReadingFlag.GAP_BEFORE))
        assertThat(ReadingsCsv.build(listOf(r)).lines()[1]).endsWith(",GAP_BEFORE SIMULATED")
    }

    @Test
    fun quote_escapesCommasQuotesAndLineBreaks() {
        assertThat(ReadingsCsv.quote("plain")).isEqualTo("plain")
        assertThat(ReadingsCsv.quote("a,b")).isEqualTo("\"a,b\"")
        assertThat(ReadingsCsv.quote("say \"hi\"")).isEqualTo("\"say \"\"hi\"\"\"")
        assertThat(ReadingsCsv.quote("two\nlines")).isEqualTo("\"two\nlines\"")
    }

    @Test
    fun noReadings_isJustTheHeader() {
        assertThat(ReadingsCsv.build(emptyList()).trim()).isEqualTo(ReadingsCsv.HEADER)
    }
}
