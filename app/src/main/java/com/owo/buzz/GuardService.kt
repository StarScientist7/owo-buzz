package com.owo.buzz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.text.format.DateFormat
import java.util.Calendar

/**
 * Runs only while at least one buzz is set. On HiOS, Hiber only treats an app as "important"
 * (never frozen) when it has an accessibility service AND a running foreground service; without this,
 * a locked phone held the alarm until the screen was woken. Silent, minimal notification, does nothing else.
 */
class GuardService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        val next = AlarmStore.all(this).filter { it.enabled }.minByOrNull { Scheduler.next(it) }
        val n = note(next?.let { Scheduler.next(it) })
        try {
            if (Build.VERSION.SDK_INT >= 34) startForeground(ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
            else startForeground(ID, n)
        } catch (_: IllegalStateException) { stopSelf(); return START_NOT_STICKY }   // Android 12+ restarted us in the background and won't allow it: the alarms are set without us
        if (next == null) { stopForeground(STOP_FOREGROUND_REMOVE); stopSelf() }
        return START_STICKY
    }

    private fun note(at: Long?): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, "Ready to buzz (keeps alarms on time)", NotificationManager.IMPORTANCE_MIN).apply {
            setSound(null, null); enableVibration(false); setShowBadge(false) })
        val time = at?.let { DateFormat.getTimeFormat(this).format(Calendar.getInstance().apply { timeInMillis = it }.time) } ?: ""
        return Notification.Builder(this, CH).setSmallIcon(R.drawable.ic_stat_buzz)
            .setContentTitle("Ready · next buzz $time").setContentText("Keeps your silent alarms on time while the phone is locked")
            .setOngoing(true).setShowWhen(false)
            .setContentIntent(PendingIntent.getActivity(this, 0, Intent(this, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE))
            .build()
    }

    companion object {
        private const val CH = "guard"; private const val ID = 11
        /** start or refresh while any buzz is set; stop when none is */
        fun sync(c: Context) {
            val any = AlarmStore.all(c).any { it.enabled }
            try {
                if (any) c.startForegroundService(Intent(c, GuardService::class.java))
                else c.stopService(Intent(c, GuardService::class.java))
            } catch (e: Exception) { android.util.Log.w("OwoBuzz", "guard", e) }
        }
    }
}
