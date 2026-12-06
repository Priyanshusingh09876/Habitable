package edu.bu.cs501.habitable.domain.quality

/**
 * Decides when a real thermometer has gone quiet for too long (known issue K2).
 *
 * The phone stores one reading per interval (1, 5 or 10 minutes), and a batched
 * scan can deliver a few minutes late, so "silent" means: nothing for at least
 * [MIN_SILENCE_MILLIS] and at least two intervals plus a five-minute margin.
 * The alert is posted once per silence and re-armed by the next reading.
 * Pure Kotlin so the thresholds are unit-tested (SensorWatchdogTest).
 */
object SensorWatchdog {
    const val MIN_SILENCE_MILLIS: Long = 15 * 60_000L
    private const val MARGIN_MILLIS: Long = 5 * 60_000L

    /** How long without a reading counts as "lost" for this reading interval. */
    fun thresholdMillis(intervalMillis: Long): Long =
        maxOf(MIN_SILENCE_MILLIS, 2 * intervalMillis + MARGIN_MILLIS)

    /** True when the alert should be posted now. */
    fun shouldAlert(lastReadingAtMillis: Long, nowMillis: Long, intervalMillis: Long, alreadyAlerted: Boolean): Boolean =
        !alreadyAlerted && nowMillis - lastReadingAtMillis >= thresholdMillis(intervalMillis)

    /** Whole minutes of silence, for the notification text. */
    fun silentMinutes(lastReadingAtMillis: Long, nowMillis: Long): Int =
        ((nowMillis - lastReadingAtMillis).coerceAtLeast(0) / 60_000L).toInt()
}
