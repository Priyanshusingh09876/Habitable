package edu.bu.cs501.habitable.domain

import com.google.common.truth.Truth.assertThat
import edu.bu.cs501.habitable.domain.model.Reading
import edu.bu.cs501.habitable.domain.rules.MoldRisk
import org.junit.Test

/** When does humidity count as a mold risk? Boundaries of the 60 % / 24 h rule. */
class MoldRiskTest {

    private val now = 1_794_322_800_000L
    private val min = 60_000L

    /** One reading every [stepMin] minutes over the last [hours] hours, all at [humidity]. */
    private fun day(humidity: Double, hours: Int = 24, stepMin: Int = 10) =
        (0..hours * 60 / stepMin).map { i ->
            Reading(sensorId = 1, tempF = 66.0, humidityPct = humidity, recordedAtMillis = now - i * stepMin * min)
        }

    @Test
    fun humidAllDay_isARisk() {
        assertThat(MoldRisk.atRisk(day(72.0), now)).isTrue()
    }

    @Test
    fun boundary_exactly60IsARisk_justBelowIsNot() {
        assertThat(MoldRisk.atRisk(day(60.0), now)).isTrue()
        assertThat(MoldRisk.atRisk(day(59.9), now)).isFalse()
    }

    @Test
    fun oneDryReading_breaksTheRun() {
        val readings = day(75.0).toMutableList()
        readings[50] = readings[50].copy(humidityPct = 45.0) // a dry hour in the middle
        assertThat(MoldRisk.atRisk(readings, now)).isFalse()
    }

    @Test
    fun lessThanADayOfReadings_isNotEnough() {
        assertThat(MoldRisk.atRisk(day(80.0, hours = 20), now)).isFalse()
    }

    @Test
    fun aLongGap_meansWeDoNotKnow() {
        val withHole = day(80.0).filterNot { it.recordedAtMillis in (now - 10 * 60 * min)..(now - 8 * 60 * min) }
        assertThat(MoldRisk.atRisk(withHole, now)).isFalse()
    }

    @Test
    fun noHumidity_isNeverARisk() {
        val noHumidity = day(80.0).map { it.copy(humidityPct = null) }
        assertThat(MoldRisk.atRisk(noHumidity, now)).isFalse()
        assertThat(MoldRisk.atRisk(emptyList(), now)).isFalse()
    }
}
