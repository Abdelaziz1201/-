package com.example.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.RideRequest
import com.example.data.SosAlert
import com.example.data.TaxiType

object RideNotificationHelper {
    private const val CHANNEL_ID = "taxi_nador_new_rides"
    private const val CHANNEL_NAME = "طلبات الرحلات الجديدة"
    private const val CHANNEL_DESC = "إشعارات فورية للسائق عند تقديم راكب لرحلة جديدة"

    private const val SOS_CHANNEL_ID = "taxi_nador_sos_alarm"
    private const val SOS_CHANNEL_NAME = "إنذار طوارئ السائقين (SOS)"
    private const val SOS_CHANNEL_DESC = "صوت إنذار عالٍ وإشعار فوري عند ضغط زميل من نفس الصنف على زر الطوارئ"

    private const val ONLINE_CHANNEL_ID = "taxi_nador_driver_online"
    private const val ONLINE_CHANNEL_NAME = "حالة الاتصال في الخلفية"
    private const val ONLINE_CHANNEL_DESC = "يبقي السائق متصلاً لاستقبال الطلبات وإنذارات الطوارئ حتى بعد إغلاق التطبيق"
    const val ONLINE_NOTIFICATION_ID = 4201

    const val EXTRA_SOS_ALERT_ID = "extra_sos_alert_id"
    const val EXTRA_SOS_LAT = "extra_sos_lat"
    const val EXTRA_SOS_LNG = "extra_sos_lng"

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(CHANNEL_ID) == null) {
            val soundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = CHANNEL_DESC
                enableVibration(true)
                setSound(
                    soundUri,
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build()
                )
            }
            nm.createNotificationChannel(channel)
        }
        ensureSosChannel(context)
        ensureOnlineChannel(context)
    }

    fun ensureOnlineChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(ONLINE_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            ONLINE_CHANNEL_ID,
            ONLINE_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = ONLINE_CHANNEL_DESC
            setShowBadge(false)
            enableVibration(false)
            setSound(null, null)
        }
        nm.createNotificationChannel(channel)
    }

    fun ensureSosChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val nm = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (nm.getNotificationChannel(SOS_CHANNEL_ID) != null) return
        val alarmUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
        val channel = NotificationChannel(
            SOS_CHANNEL_ID,
            SOS_CHANNEL_NAME,
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = SOS_CHANNEL_DESC
            enableLights(true)
            lightColor = AndroidColor.RED
            enableVibration(true)
            vibrationPattern = longArrayOf(0, 600, 200, 600, 200, 600)
            lockscreenVisibility = android.app.Notification.VISIBILITY_PUBLIC
            setSound(
                alarmUri,
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
        }
        nm.createNotificationChannel(channel)
    }

    fun hasNotificationPermission(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showNewRideNotification(context: Context, ride: RideRequest) {
        if (!hasNotificationPermission(context)) return
        ensureChannel(context)

        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ride.id.hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val typeLabel = TaxiType.safeValueOf(ride.taxiType).labelAr
        val title = "طلب رحلة جديد • ${ride.offeredFareDh} د.م."
        val body = "${ride.pickupArea} ← ${ride.dropoffArea} ($typeLabel)"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\nاضغط لفتح التطبيق وقبول الطلب قبل انتهاء المهلة (5 دقائق)."))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setAutoCancel(true)
            .setDefaults(NotificationCompat.DEFAULT_VIBRATE or NotificationCompat.DEFAULT_SOUND)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(ride.id.hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission may be revoked concurrently by user
        }
    }

    fun showSosAlertNotification(context: Context, alert: SosAlert) {
        if (!hasNotificationPermission(context)) return
        ensureSosChannel(context)

        val alertId = alert.id.ifBlank { alert.driverId }
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_SOS_ALERT_ID, alertId)
            putExtra(EXTRA_SOS_LAT, alert.lat)
            putExtra(EXTRA_SOS_LNG, alert.lng)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            ("sos_$alertId").hashCode(),
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val taxiLabel = if (alert.taxiNumber.isNotBlank()) " #${alert.taxiNumber}" else ""
        val typeLabel = TaxiType.safeValueOf(alert.taxiType).labelAr
        val whereText = alert.area.ifBlank { "${"%.5f".format(alert.lat)}, ${"%.5f".format(alert.lng)}" }
        val noteText = if (alert.note.isNotBlank()) "\nالسبب: ${alert.note}" else ""
        val title = "🚨 طوارئ SOS: زميلك ${alert.driverName}$taxiLabel في خطر!"
        val body = "$typeLabel • $whereText$noteText"

        val notification = NotificationCompat.Builder(context, SOS_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(whereText)
            .setStyle(NotificationCompat.BigTextStyle().bigText("$body\nاضغط فوراً لعرض موقعه الوامض على الخريطة بدقة."))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setColor(AndroidColor.parseColor("#DC2626"))
            .setColorized(true)
            .setVibrate(longArrayOf(0, 600, 200, 600, 200, 600))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        try {
            NotificationManagerCompat.from(context).notify(("sos_$alertId").hashCode(), notification)
        } catch (_: SecurityException) {
            // Permission may be revoked concurrently by user
        }
    }

    fun cancelSosNotification(context: Context, alertId: String) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(("sos_$alertId").hashCode())
        }
    }

    fun buildOnlineServiceNotification(
        context: Context,
        taxiType: TaxiType,
        stopPendingIntent: PendingIntent
    ): android.app.Notification {
        ensureOnlineChannel(context)
        val openIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val openPendingIntent = PendingIntent.getActivity(
            context,
            ONLINE_NOTIFICATION_ID,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, ONLINE_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("متصل الآن • ${taxiType.labelAr}")
            .setContentText("تستقبل طلبات الرحلات وإنذارات الطوارئ SOS في الخلفية")
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setSilent(true)
            .setColor(AndroidColor.parseColor("#16A34A"))
            .setContentIntent(openPendingIntent)
            .addAction(
                android.R.drawable.ic_menu_close_clear_cancel,
                "غير متصل (إيقاف)",
                stopPendingIntent
            )
            .build()
    }
}
