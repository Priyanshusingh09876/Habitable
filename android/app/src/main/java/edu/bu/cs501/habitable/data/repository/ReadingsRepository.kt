package edu.bu.cs501.habitable.data.repository

import edu.bu.cs501.habitable.domain.rules.MoldRisk
import androidx.room.withTransaction
import edu.bu.cs501.habitable.data.local.HabitableDatabase
import edu.bu.cs501.habitable.data.local.toDomain
import edu.bu.cs501.habitable.data.local.toEntity
import edu.bu.cs501.habitable.data.sensor.SensorSample
import edu.bu.cs501.habitable.data.sensor.SimulatedSensorSource
import edu.bu.cs501.habitable.domain.model.Issue
import edu.bu.cs501.habitable.domain.model.IssueCategory
import edu.bu.cs501.habitable.domain.model.IssueStatus
import edu.bu.cs501.habitable.domain.model.Reading
import edu.bu.cs501.habitable.domain.model.ReadingFlag
import edu.bu.cs501.habitable.domain.model.TimelineEvent
import edu.bu.cs501.habitable.domain.model.TimelineEventType
import edu.bu.cs501.habitable.domain.model.Violation
import edu.bu.cs501.habitable.domain.quality.DataQualityChecker
import edu.bu.cs501.habitable.domain.rules.ViolationDetector
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/**
 * The heart of the vertical slice.
 *
 * ingest(): sample -> quality flags -> Room insert -> violation step -> auto issue.
 *
 * Everything the Home and Sensors screens show is a Flow from Room, so the UI
 * updates the moment a row lands, whether it came from the simulator, the BLE
 * service, or the "Replay cold night" button.
 */
class ReadingsRepository(
    private val db: HabitableDatabase,
    private val quality: DataQualityChecker = DataQualityChecker(),
    private val detector: ViolationDetector = ViolationDetector(),
    private val clock: () -> Long = System::currentTimeMillis,
) {
    private val readings = db.readingDao()
    private val violations = db.violationDao()
    private val issues = db.issueDao()
    private val timeline = db.timelineDao()
    private val sensors = db.sensorDao()

    // ---------------------------------------------------------------- observe

    fun observeReadings(sensorId: Long, fromMillis: Long, toMillis: Long): Flow<List<Reading>> =
        readings.observeBetween(sensorId, fromMillis, toMillis).map { list -> list.map { it.toDomain() } }

    /** One-shot read for exports (the PDF packet), where a Flow is not needed. */
    suspend fun readingsBetween(sensorId: Long, fromMillis: Long, toMillis: Long): List<Reading> =
        readings.getBetween(sensorId, fromMillis, toMillis).map { it.toDomain() }

    fun observeLatest(sensorId: Long): Flow<Reading?> =
        readings.observeLatest(sensorId).map { it?.toDomain() }

    fun observeViolationsSince(sensorId: Long, fromMillis: Long): Flow<List<Violation>> =
        violations.observeSince(sensorId, fromMillis).map { list -> list.map { it.toDomain() } }

    fun observeCount(sensorId: Long): Flow<Int> = readings.observeCount(sensorId)

    /** Every stored reading, oldest first (CSV export). */
    suspend fun allReadings(): List<Reading> = readings.getAll().map { it.toDomain() }

    // ----------------------------------------------------------------- ingest

    /**
     * Persist one sample and run the rules. Returns what happened so the
     * foreground service can post a notification when an issue opens.
     */
    /** [minIssueMillis] overrides how long the cold must last before an issue opens (demo timing). */
    suspend fun ingest(sensorId: Long, sample: SensorSample, minIssueMillis: Long? = null): IngestResult = db.withTransaction {
        val previous = readings.getLatest(sensorId)?.toDomain()
        val baseFlags = if (sample.simulated) setOf(ReadingFlag.SIMULATED) else emptySet()
        val candidate = Reading(
            sensorId = sensorId,
            tempF = sample.tempF,
            humidityPct = sample.humidityPct,
            recordedAtMillis = sample.recordedAtMillis,
            flags = baseFlags,
        )
        val flagged = candidate.copy(flags = quality.flagsFor(previous, candidate))
        val readingId = readings.insert(flagged.toEntity())
        val stored = flagged.copy(id = readingId)

        var open = violations.getOpen(sensorId)?.toDomain()
        // Readings stopped for a long time (phone off, sensor out of range): end the open
        // period at the last reading we really have, so unmeasured time is never counted.
        detector.closeAtGap(open, previous?.recordedAtMillis, stored.recordedAtMillis)?.let { closed ->
            closeViolation(closed, note = "Readings stopped; period ended at the last reading")
            open = null
        }
        var issueOpened: Issue? = null
        var violationNow: Violation? = open

        when (val step = detector.step(open, stored)) {
            is ViolationDetector.StepResult.Continue -> {
                violations.update(step.violation.toEntity())
                violationNow = step.violation
            }
            is ViolationDetector.StepResult.Opened -> {
                step.closed?.let { closeViolation(it) }
                val id = violations.insert(step.opened.toEntity())
                violationNow = step.opened.copy(id = id)
            }
            is ViolationDetector.StepResult.Closed -> {
                closeViolation(step.violation)
                violationNow = null
            }
            ViolationDetector.StepResult.Nothing -> Unit
        }

        // Open an issue once the cold has lasted long enough to be worth recording.
        val v = violationNow
        val opensIssue = v != null && (if (minIssueMillis != null) detector.shouldOpenIssue(v, stored.recordedAtMillis, minIssueMillis) else detector.shouldOpenIssue(v, stored.recordedAtMillis))
        if (v != null && opensIssue) {
            val (issue, created) = linkOrOpenIssue(sensorId, v, stored.recordedAtMillis)
            if (created) issueOpened = issue
            violationNow = v.copy(issueId = issue.id)
            violations.update(violationNow.toEntity())
        }

        IngestResult(
            reading = stored,
            openViolation = violationNow,
            issueOpened = issueOpened,
            moldIssueOpened = checkMold(sensorId, stored),
        )
    }

    /**
     * Mold risk: after 24 hours of humidity at or above 60 % (MoldRisk), open one
     * automatic mold issue. Checked only when the new reading is itself humid.
     */
    private suspend fun checkMold(sensorId: Long, stored: Reading): Issue? {
        val humidity = stored.humidityPct ?: return null
        if (humidity < MoldRisk.THRESHOLD_PCT) return null
        val now = stored.recordedAtMillis
        val day = readings.getBetween(sensorId, now - MoldRisk.WINDOW_MILLIS, now).map { it.toDomain() }
        if (!MoldRisk.atRisk(day, now)) return null
        val alreadyOpen = issues.getOpen().map { it.toDomain() }.any { it.category == IssueCategory.MOLD && it.openedAutomatically }
        if (alreadyOpen) return null
        val sensor = sensors.getById(sensorId) ?: sensors.getFirst()
        val room = sensor?.room ?: "Living room"
        val issue = Issue(
            apartmentId = sensor?.apartmentId ?: 0L,
            category = IssueCategory.MOLD,
            title = "Mold risk · ${room.lowercase()}",
            description = "Humidity stayed at or above ${MoldRisk.THRESHOLD_PCT.toInt()}% for 24 hours (now ${fmt(humidity)}%). " +
                "Long periods of high humidity let mold grow; ventilate, and photograph any spots.",
            status = IssueStatus.OPEN,
            openedAtMillis = now,
            closedAtMillis = null,
            openedAutomatically = true,
        )
        val id = issues.insert(issue.toEntity())
        timeline.insert(
            TimelineEvent(
                issueId = id,
                type = TimelineEventType.NOTE,
                occurredAtMillis = now,
                note = "Humidity at or above ${MoldRisk.THRESHOLD_PCT.toInt()}% for 24 hours (opened automatically from readings)",
            ).toEntity()
        )
        return issue.copy(id = id)
    }

    private suspend fun closeViolation(v: Violation, note: String = "Temperature back above ${v.requiredTempF}°F") {
        violations.update(v.toEntity())
        val issueId = v.issueId ?: return
        timeline.insert(
            TimelineEvent(
                issueId = issueId,
                type = TimelineEventType.SENSOR_VIOLATION_ENDED,
                occurredAtMillis = v.endedAtMillis ?: clock(),
                note = note,
            ).toEntity()
        )
    }

    /**
     * One cold night can dip, recover briefly when the limit drops to 64 °F at
     * 11 PM, then dip again. That is one problem, not two, so later violations
     * attach to the open automatic heat issue instead of opening another.
     */
    private suspend fun linkOrOpenIssue(sensorId: Long, v: Violation, nowMillis: Long): Pair<Issue, Boolean> {
        issues.getOpenAutoHeatIssue()?.toDomain()?.let { existing ->
            timeline.insert(
                TimelineEvent(
                    issueId = existing.id,
                    type = TimelineEventType.SENSOR_VIOLATION_STARTED,
                    occurredAtMillis = v.startedAtMillis,
                    note = "Below ${v.requiredTempF}°F limit again (${fmt(v.minTempF)}°F)",
                ).toEntity()
            )
            return existing to false
        }
        return openIssueFor(sensorId, v, nowMillis) to true
    }

    private suspend fun openIssueFor(sensorId: Long, v: Violation, nowMillis: Long): Issue {
        val sensor = sensors.getById(sensorId) ?: sensors.getFirst()
        val apartmentId = sensor?.apartmentId ?: 0L
        val room = sensor?.room ?: "Living room"
        val issue = Issue(
            apartmentId = apartmentId,
            category = IssueCategory.HEAT,
            title = "No heat · ${room.lowercase()}",
            description = "Temperature fell to ${fmt(v.minTempF)}°F, below the ${v.requiredTempF}°F limit, starting ${timeLabel(v.startedAtMillis)}.",
            status = IssueStatus.OPEN,
            openedAtMillis = nowMillis,
            closedAtMillis = null,
            openedAutomatically = true,
        )
        val id = issues.insert(issue.toEntity())
        timeline.insert(
            TimelineEvent(
                issueId = id,
                type = TimelineEventType.SENSOR_VIOLATION_STARTED,
                occurredAtMillis = v.startedAtMillis,
                note = "Below ${v.requiredTempF}°F limit (opened automatically from readings)",
            ).toEntity()
        )
        return issue.copy(id = id)
    }

    // ------------------------------------------------------------------- demo

    /**
     * Insert the proposal's cold night ending now. Runs every sample through the
     * same ingest() path, so violations and the auto-issue appear exactly as they
     * would with a real sensor. Used by the "Replay cold night" button and tests.
     */
    suspend fun replayColdNight(sensorId: Long, endMillis: Long = clock()): ReplaySummary {
        val start = endMillis - SimulatedSensorSource.REPLAY_HOURS * 3_600_000L
        val samples = SimulatedSensorSource.coldNight(start)
        var opened = 0
        var alertTempF: Double? = null
        var alertIssueId: Long? = null
        var last: IngestResult? = null
        for (s in samples) {
            val r = ingest(sensorId, s)
            if (r.issueOpened != null) {
                opened++
                alertTempF = r.reading.tempF
                alertIssueId = r.issueOpened.id
            }
            last = r
        }
        return ReplaySummary(samples = samples.size, issuesOpened = opened, lastReading = last?.reading, alertTempF = alertTempF, alertIssueId = alertIssueId)
    }

    /** Demo-only reset so a presentation can start from a clean slate. */
    suspend fun clearAll() = db.withTransaction {
        timeline.deleteAll()
        violations.deleteAll()
        issues.deleteAll()
        readings.deleteAll()
        db.outdoorDao().deleteAll()
    }

    // ------------------------------------------------------------------ stats

    suspend fun qualitySummary(sensorId: Long, fromMillis: Long, toMillis: Long) =
        quality.summarize(readings.getBetween(sensorId, fromMillis, toMillis).map { it.toDomain() })

    fun totalBelowMillis(violationsList: List<Violation>, nowMillis: Long): Long =
        detector.totalBelowMillis(violationsList, nowMillis)

    private fun fmt(v: Double) = String.format(java.util.Locale.US, "%.1f", v)

    private fun timeLabel(millis: Long): String =
        DateTimeFormatter.ofPattern("MMM d, h:mm a").format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))
}

data class IngestResult(
    val reading: Reading,
    val openViolation: Violation?,
    val issueOpened: Issue?,
    /** A mold-risk issue opened by this reading (MoldRisk), or null. */
    val moldIssueOpened: Issue? = null,
)

data class ReplaySummary(
    val samples: Int,
    val issuesOpened: Int,
    val lastReading: Reading?,
    /** Temperature of the reading that opened a new issue, so the caller can alert. Null if none opened. */
    val alertTempF: Double? = null,
    /** The issue that reading opened, for the notification's buttons. */
    val alertIssueId: Long? = null,
)
