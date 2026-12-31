package com.example.service

import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.audio.RideSoundEvent
import com.example.audio.RideSoundManager
import com.example.data.RIDE_REQUEST_TTL_MS
import com.example.data.TaxiRepository
import com.example.data.TaxiType
import com.example.notifications.RideNotificationHelper
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/**
 * Foreground service that keeps approved drivers connected in the background even when the app
 * is swiped away or closed, delivering real-time same-class ride requests and SOS emergency alarms.
 */
class DriverOnlineService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var ridesJob: Job? = null
    private var sosJob: Job? = null

    private var activeUid: String? = null
    private var activeTaxiType: TaxiType? = null

    private var hasLoadedInitialRides = false
    private val alertedRideIds = mutableSetOf<String>()
    private val alertedSosIds = mutableSetOf<String>()

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        RideSoundManager.ensureLoaded(applicationContext)
        RideNotificationHelper.ensureChannel(applicationContext)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP, ACTION_STOP_FROM_NOTIFICATION -> {
                val markOfflineInFirestore = intent.action == ACTION_STOP_FROM_NOTIFICATION ||
                    intent.getBooleanExtra(EXTRA_UPDATE_FIRESTORE_OFFLINE, false)
                val uidToMark = activeUid ?: readSavedUid(this)
                clearSavedState(this)
                if (markOfflineInFirestore && !uidToMark.isNullOrBlank()) {
                    serviceScope.launch {
                        markDriverOfflineBestEffort(uidToMark)
                        stopSelfSafely()
                    }
                } else {
                    stopSelfSafely()
                }
                return START_NOT_STICKY
            }

            else -> {
                val uid = intent?.getStringExtra(EXTRA_DRIVER_UID) ?: readSavedUid(this)
                val typeRaw = intent?.getStringExtra(EXTRA_TAXI_TYPE) ?: readSavedTaxiType(this)
                if (uid.isNullOrBlank()) {
                    stopSelfSafely()
                    return START_NOT_STICKY
                }
                val taxiType = TaxiType.safeValueOf(typeRaw)
                saveState(this, true, uid, taxiType)

                val notification = RideNotificationHelper.buildOnlineServiceNotification(
                    context = this,
                    taxiType = taxiType,
                    stopPendingIntent = buildStopPendingIntent(this)
                )
                val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                } else {
                    0
                }
                runCatching {
                    ServiceCompat.startForeground(
                        this,
                        RideNotificationHelper.ONLINE_NOTIFICATION_ID,
                        notification,
                        fgsType
                    )
                }.onFailure { err ->
                    Log.w(TAG, "Unable to start foreground service", err)
                    stopSelfSafely()
                    return START_NOT_STICKY
                }

                isRunning = true
                if (activeUid != uid || activeTaxiType != taxiType) {
                    activeUid = uid
                    activeTaxiType = taxiType
                    startListeners(uid, taxiType)
                }
                return START_STICKY
            }
        }
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        // Android 15+ dataSync foreground service limit — stop gracefully to avoid ANR/crash
        Log.i(TAG, "Foreground service timeout reached, stopping cleanly")
        stopSelfSafely()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Deliberately keep the service alive when the user swipes the app away while Online
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        isRunning = false
        ridesJob?.cancel()
        sosJob?.cancel()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startListeners(uid: String, taxiType: TaxiType) {
        ridesJob?.cancel()
        sosJob?.cancel()
        hasLoadedInitialRides = false
        alertedRideIds.clear()
        alertedSosIds.clear()

        val db = runCatching {
            FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
        }.getOrNull() ?: return
        val repository = TaxiRepository(db)

        // 1) Background same-class ride requests listener
        ridesJob = serviceScope.launch {
            repository.observeOpenRides(uid, taxiType)
                .catch { e -> Log.w(TAG, "Background ride stream error", e) }
                .collect { rides ->
                    val now = System.currentTimeMillis()
                    val freshOpen = rides.filter { ride ->
                        val created = ride.createdAt?.toDate()?.time ?: now
                        ride.passengerId != uid && (now - created) < RIDE_REQUEST_TTL_MS
                    }
                    if (!hasLoadedInitialRides) {
                        hasLoadedInitialRides = true
                        alertedRideIds.clear()
                        freshOpen.forEach { alertedRideIds.add(it.id) }
                        return@collect
                    }
                    freshOpen.forEach { ride ->
                        if (alertedRideIds.add(ride.id)) {
                            RideNotificationHelper.showNewRideNotification(applicationContext, ride)
                            RideSoundManager.play(applicationContext, RideSoundEvent.NEW_MESSAGE)
                        }
                    }
                }
        }

        // 2) Background same-class SOS emergency distress listener
        sosJob = serviceScope.launch {
            repository.observeActiveSosAlerts(uid, taxiType)
                .catch { e -> Log.w(TAG, "Background SOS stream error", e) }
                .collect { alerts ->
                    val colleagueAlerts = alerts.filter { it.driverId != uid }
                    val activeIds = colleagueAlerts.map { it.id.ifBlank { it.driverId } }.toSet()

                    val resolvedIds = alertedSosIds - activeIds
                    resolvedIds.forEach { id ->
                        RideNotificationHelper.cancelSosNotification(applicationContext, id)
                    }
                    alertedSosIds.retainAll(activeIds)

                    if (colleagueAlerts.isEmpty()) {
                        RideSoundManager.stopSosAlarm()
                        return@collect
                    }

                    val hasNewAlert = colleagueAlerts.any { alert ->
                        val id = alert.id.ifBlank { alert.driverId }
                        if (alertedSosIds.add(id)) {
                            RideNotificationHelper.showSosAlertNotification(applicationContext, alert)
                            true
                        } else {
                            false
                        }
                    }
                    if (hasNewAlert) {
                        RideSoundManager.startSosAlarm(applicationContext)
                    }
                }
        }
    }

    private suspend fun markDriverOfflineBestEffort(uid: String) {
        runCatching {
            val currentAuthUid = Firebase.auth.currentUser?.uid
            if (currentAuthUid != uid) return
            val db = FirebaseFirestore.getInstance(getString(R.string.firestore_database_id))
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "online" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
                .await()
            db.collection("onlineDrivers").document(uid).delete().await()
        }.onFailure { err ->
            Log.w(TAG, "Best-effort offline update skipped", err)
        }
    }

    private fun stopSelfSafely() {
        isRunning = false
        ridesJob?.cancel()
        sosJob?.cancel()
        runCatching {
            ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        }
        stopSelf()
    }

    companion object {
        private const val TAG = "DriverOnlineService"
        private const val PREFS_NAME = "taxi_nador_online_service"
        private const val KEY_ONLINE = "is_online"
        private const val KEY_UID = "driver_uid"
        private const val KEY_TAXI_TYPE = "taxi_type"

        const val ACTION_START = "com.example.service.ACTION_DRIVER_ONLINE_START"
        const val ACTION_STOP = "com.example.service.ACTION_DRIVER_ONLINE_STOP"
        const val ACTION_STOP_FROM_NOTIFICATION = "com.example.service.ACTION_DRIVER_ONLINE_STOP_NOTIF"

        const val EXTRA_DRIVER_UID = "extra_driver_uid"
        const val EXTRA_TAXI_TYPE = "extra_taxi_type"
        const val EXTRA_UPDATE_FIRESTORE_OFFLINE = "extra_update_firestore_offline"

        @Volatile
        var isRunning: Boolean = false
            private set

        fun start(context: Context, driverUid: String, taxiType: TaxiType) {
            saveState(context, true, driverUid, taxiType)
            val intent = Intent(context, DriverOnlineService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_DRIVER_UID, driverUid)
                putExtra(EXTRA_TAXI_TYPE, taxiType.name)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                Log.w(TAG, "Could not start DriverOnlineService", err)
            }
        }

        fun stop(context: Context, updateFirestoreOffline: Boolean = false) {
            clearSavedState(context)
            val intent = Intent(context, DriverOnlineService::class.java).apply {
                action = ACTION_STOP
                putExtra(EXTRA_UPDATE_FIRESTORE_OFFLINE, updateFirestoreOffline)
            }
            if (updateFirestoreOffline) {
                runCatching {
                    context.startService(intent)
                }.onFailure {
                    runCatching { context.stopService(intent) }
                }
            } else {
                runCatching {
                    context.stopService(intent)
                }.onFailure { err ->
                    Log.w(TAG, "Could not stop DriverOnlineService", err)
                }
            }
            isRunning = false
        }

        private fun buildStopPendingIntent(context: Context): PendingIntent {
            val stopIntent = Intent(context, DriverOnlineService::class.java).apply {
                action = ACTION_STOP_FROM_NOTIFICATION
            }
            return PendingIntent.getService(
                context,
                RideNotificationHelper.ONLINE_NOTIFICATION_ID + 1,
                stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }

        private fun saveState(context: Context, online: Boolean, uid: String, taxiType: TaxiType) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ONLINE, online)
                .putString(KEY_UID, uid)
                .putString(KEY_TAXI_TYPE, taxiType.name)
                .apply()
        }

        private fun clearSavedState(context: Context) {
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
                .putBoolean(KEY_ONLINE, false)
                .remove(KEY_UID)
                .apply()
        }

        private fun readSavedUid(context: Context): String? =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .takeIf { it.getBoolean(KEY_ONLINE, false) }
                ?.getString(KEY_UID, null)

        private fun readSavedTaxiType(context: Context): String? =
            context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_TAXI_TYPE, TaxiType.PETIT.name)
    }
}
