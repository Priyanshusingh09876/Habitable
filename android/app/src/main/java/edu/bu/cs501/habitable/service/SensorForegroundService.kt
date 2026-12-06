package edu.bu.cs501.habitable.service

import kotlinx.coroutines.flow.onCompletion
import kotlinx.coroutines.isActive
import kotlinx.coroutines.delay
import edu.bu.cs501.habitable.domain.quality.SensorWatchdog
import android.app.Notification
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.lifecycleScope
import edu.bu.cs501.habitable.HabitableApp
import edu.bu.cs501.habitable.MainActivity
import edu.bu.cs501.habitable.R
import edu.bu.cs501.habitable.data.sensor.BleSensorSource
import edu.bu.cs501.habitable.data.sensor.BleSupport
import edu.bu.cs501.habitable.data.sensor.SensorSource
import edu.bu.cs501.habitable.data.sensor.SimulatedSensorSource
import edu.bu.cs501.habitable.data.settings.usesBluetooth
import edu.bu.cs501.habitable.di.AppContainer
import edu.bu.cs501.habitable.domain.rules.HeatRules
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * Keeps the thermometer sampling while the app is in the background.
 *
 * Android 12+ kills silent background Bluetooth scanning, so a foreground
 * service with a persistent low-priority notification is the supported way to
 * log temperature overnight. In simulated mode the same service runs the
 * simulator, so the pipeline we demo is the pipeline we ship.
 *
 * Start/stop from the Sensors screen. The service reads settings once at start:
 * changing sensor mode restarts it.
 */
class SensorForegroundService : LifecycleService() {

    private var job: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
        }
        startAsForeground(buildMonitoringNotification(null, null))
        if (job == null) job = lifecycleScope.launch { run() }
        return START_STICKY
    }

    private suspend fun run() {
        val container = HabitableApp.container(this)
        val settings = container.settings.settings.first()
        val apartment = container.apartments.getApartment()
        if (apartment == null) {
            Log.w(TAG, "No apartment configured; stopping")
            stopSelf(); return
        }

        val bluetooth = settings.usesBluetooth
        if (bluetooth) {
            // Tell the user exactly what is missing instead of silently recording nothing.
            BleSupport.problem(this)?.let { reason -> fail(container, reason); return }
            promoteForBluetooth()
        }
        val source: SensorSource = if (bluetooth) {
            BleSensorSource(
                this,
                settings.bleAddress.orEmpty(),
                model = settings.bleName ?: BleSensorSource.MODEL,
                intervalMillis = settings.readingInterval.millis,
            )
        } else {
            SimulatedSensorSource(SimulatedSensorSource.Mode.Live(), intervalMillis = LIVE_INTERVAL_MILLIS)
        }
        val sensorId = container.apartments.ensureSensor(apartment.id, source.address, source.model)
        container.settings.setSensorError(null)
        container.settings.setMonitoring(true)

        // K2: in Bluetooth mode, warn once if the thermometer goes quiet (out of range, battery, fridge).
        val interval = settings.readingInterval.millis
        var lastReadingAt = System.currentTimeMillis()
        var lostAlerted = false
        val watchdog = if (bluetooth) lifecycleScope.launch {
            while (isActive) {
                delay(WATCHDOG_CHECK_MILLIS)
                val now = System.currentTimeMillis()
                if (SensorWatchdog.shouldAlert(lastReadingAt, now, interval, lostAlerted)) {
                    lostAlerted = true
                    SensorLostAlert.post(this@SensorForegroundService, SensorWatchdog.silentMinutes(lastReadingAt, now))
                }
            }
        } else null

        source.samples()
            .onCompletion { watchdog?.cancel() }
            .catch { e ->
                Log.e(TAG, "Sensor stream failed: ${e.message}")
                fail(container, e.message ?: "The sensor stopped unexpectedly.")
            }
            .collect { sample ->
                lastReadingAt = System.currentTimeMillis()
                if (lostAlerted) {
                    lostAlerted = false
                    SensorLostAlert.cancel(this@SensorForegroundService)
                }
                val result = container.readings.ingest(sensorId, sample)
                val limit = HeatRules.requiredMinimumF(sample.recordedAtMillis)
                updateNotification(buildMonitoringNotification(sample.tempF, limit))
                result.issueOpened?.let { postViolationNotification(sample.tempF, it.id) }
                result.moldIssueOpened?.let { MoldAlert.post(this@SensorForegroundService, sample.humidityPct ?: 0.0, it.id) }
            }
    }

    /** Stops monitoring and leaves the reason where the Sensors screen will show it. */
    private suspend fun fail(container: AppContainer, reason: String) {
        container.settings.setSensorError(reason)
        container.settings.setMonitoring(false)
        stopSelf()
    }

    /**
     * Foreground-service types, by Android version and sensor:
     *  - Android 14+ checks that a type's requirement is met when the service starts.
     *    "connectedDevice" needs a granted Bluetooth permission, which the simulator
     *    never asks for, so the service first starts as "specialUse" (declared in the
     *    manifest for the simulated sensor) and is promoted once we know Bluetooth is in use.
     *  - Before Android 14 the types are not checked, so it starts as "connectedDevice".
     */
    private fun startAsForeground(notification: Notification) {
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        } else {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE
        }
        startForeground(NOTIF_ID, notification, type)
    }

    /**
     * Bluetooth mode: run as a connected-device service that may also use location,
     * because Android ties Bluetooth scan results to the location permission.
     * If the phone refuses a type (for example the service was restarted in the
     * background), fall back step by step rather than crash.
     */
    private fun promoteForBluetooth() {
        val notification = buildMonitoringNotification(null, null)
        val attempts = listOf(
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE or ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_CONNECTED_DEVICE,
        )
        for (type in attempts) {
            try {
                startForeground(NOTIF_ID, notification, type)
                return
            } catch (e: SecurityException) {
                Log.w(TAG, "Foreground type $type refused: ${e.message}")
            } catch (e: IllegalStateException) { // ForegroundServiceStartNotAllowedException on Android 12+
                Log.w(TAG, "Foreground type $type not allowed now: ${e.message}")
            }
        }
        // Keep running with the type we already have.
    }

    private fun updateNotification(n: Notification) {
        try {
            NotificationManagerCompat.from(this).notify(NOTIF_ID, n)
        } catch (_: SecurityException) {
            // POST_NOTIFICATIONS denied: the foreground notification still shows; nothing else to do.
        }
    }

    private fun buildMonitoringNotification(tempF: Double?, limitF: Int?): Notification {
        val open = PendingIntent.getActivity(
            this, 0, Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1, Intent(this, SensorForegroundService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val text = if (tempF != null && limitF != null) getString(R.string.notif_text, tempF, limitF) else getString(R.string.notif_channel_desc)
        return NotificationCompat.Builder(this, HabitableApp.CHANNEL_MONITORING)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(getString(R.string.notif_title))
            .setContentText(text)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, getString(R.string.sensors_stop), stop)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    private fun postViolationNotification(tempF: Double, issueId: Long) = ViolationAlert.post(this, tempF, issueId)

    override fun onDestroy() {
        job?.cancel()
        job = null
        SensorLostAlert.cancel(this)
        // Not lifecycleScope: super.onDestroy() cancels it before the DataStore write
        // finishes, which left "monitoring" stuck on and the Stop button never went away.
        val settings = HabitableApp.container(this).settings
        cleanupScope.launch { settings.setMonitoring(false) }
        super.onDestroy()
    }

    companion object {
        /** How often the silence check runs. */
        private const val WATCHDOG_CHECK_MILLIS = 60_000L

        private const val TAG = "SensorService"
        const val ACTION_STOP = "edu.bu.cs501.habitable.STOP_MONITORING"
        const val NOTIF_ID = 1001
        const val NOTIF_VIOLATION_ID = ViolationAlert.NOTIF_ID

        /** Outlives the service, so the "monitoring off" write in onDestroy always completes. */
        private val cleanupScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /** The simulator's pace: fast enough that a live demo shows motion. The real thermometer stores one reading a minute. */
        const val LIVE_INTERVAL_MILLIS = 30_000L

        fun start(context: Context) {
            context.startForegroundService(Intent(context, SensorForegroundService::class.java))
        }

        fun stop(context: Context) {
            context.startService(Intent(context, SensorForegroundService::class.java).setAction(ACTION_STOP))
        }
    }
}
