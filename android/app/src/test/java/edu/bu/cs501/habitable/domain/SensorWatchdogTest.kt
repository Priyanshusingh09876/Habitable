package edu.bu.cs501.habitable.domain

import com.google.common.truth.Truth.assertThat
import edu.bu.cs501.habitable.domain.quality.SensorWatchdog
import org.junit.Test

/** When does a silent thermometer trigger the "not heard" alert? Boundaries per interval. */
class SensorWatchdogTest {

    private val min = 60_000L

    @Test
    fun oneAndFiveMinuteIntervals_useTheFifteenMinuteFloor() {
        assertThat(SensorWatchdog.thresholdMillis(1 * min)).isEqualTo(15 * min)
        assertThat(SensorWatchdog.thresholdMillis(5 * min)).isEqualTo(15 * min)
    }

    @Test
    fun tenMinuteInterval_waitsTwoIntervalsPlusMargin() {
        assertThat(SensorWatchdog.thresholdMillis(10 * min)).isEqualTo(25 * min)
    }

    @Test
    fun alertBoundary_oneMillisecondBeforeAndAtTheThreshold() {
        val last = 1_000_000L
        assertThat(SensorWatchdog.shouldAlert(last, last + 15 * min - 1, 5 * min, alreadyAlerted = false)).isFalse()
        assertThat(SensorWatchdog.shouldAlert(last, last + 15 * min, 5 * min, alreadyAlerted = false)).isTrue()
    }

    @Test
    fun alertsOnlyOncePerSilence() {
        val last = 1_000_000L
        assertThat(SensorWatchdog.shouldAlert(last, last + 60 * min, 5 * min, alreadyAlerted = true)).isFalse()
    }

    @Test
    fun silentMinutes_roundsDown_andNeverNegative() {
        assertThat(SensorWatchdog.silentMinutes(0, 16 * min + 59_000)).isEqualTo(16)
        assertThat(SensorWatchdog.silentMinutes(10 * min, 0)).isEqualTo(0)
    }
}
