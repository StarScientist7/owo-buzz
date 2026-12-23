package com.owo.buzz

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Icon
import android.media.AudioAttributes
import android.os.Build
import android.os.IBinder
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager

/** Keeps the phone vibrating (never any sound) until Stop or Snooze. */
class BuzzService : Service() {
    companion object {
        const val ACTION_STOP = "com.owo.buzz.STOP"
        const val ACTION_SNOOZE = "com.owo.buzz.SNOOZE"
        const val ACTION_FIRE = "com.owo.buzz.FIRE"
        private const val CHANNEL = "buzz"
        private const val NOTIF_ID = 7
        @Volatile var running = false
        var onFinished: (() -> Unit)? = null
        // off, on, off, on, off ... repeats from index 1: "bzz-bzz ... bzz-bzz"
        val PATTERN = longArrayOf(0, 600, 250, 600, 1200)
        // Heartbeat (Gold Crown perk): lub-DUB ... lub-DUB, still firm enough to wake you
        val HEARTBEAT = longArrayOf(0, 260, 140, 560, 900)
        fun pattern(c: android.content.Context): LongArray { Perk.on = Love.friends(c) >= 20; return if (Perk.heartbeat(c)) HEARTBEAT else PATTERN }
    }

    private var vib: Vibrator? = null

    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        val id = i?.getIntExtra(Scheduler.EXTRA_ID, -1) ?: -1
        val label = i?.getStringExtra(Scheduler.EXTRA_LABEL) ?: ""
        when (i?.action) {
            ACTION_STOP -> { Brag.woke(this); TipJar.happy(this); BuzzLog.add(this, label, "stopped"); BuzzLog.setSnoozes(this, id, 0); finishBuzz(); return START_NOT_STICKY }   // stopped = woke up (snooze isn't)
            ACTION_SNOOZE -> {
                val a = AlarmStore.get(this, id); val n = BuzzLog.snoozes(this, id)
                if (a?.firm == true && n >= BuzzLog.MAX_SNOOZES) return START_NOT_STICKY                 // firm stop: no 4th snooze, keep buzzing
                BuzzLog.setSnoozes(this, id, n + 1); BuzzLog.add(this, label, "snoozed")
                Scheduler.snooze(this, id, label); finishBuzz(); return START_NOT_STICKY }
            ACTION_FIRE -> {
                Clock.checkLate(this, i.getLongExtra(Scheduler.EXTRA_AT, 0L), label)
                // one-shot alarm: switch it off once it has fired (snoozes don't touch it)
                // repeating buzzes book their next day instead
                if (!i.getBooleanExtra(Scheduler.EXTRA_SNOOZE, false)) { BuzzLog.setSnoozes(this, id, 0)
                    AlarmStore.get(this, id)?.let { if (it.days == 0) AlarmStore.put(this, it.copy(enabled = false)) else if (it.enabled) Scheduler.schedule(this, it) } }
                Widgets.refresh(this); BuzzLog.add(this, label, "buzzed")
                GuardService.sync(this)
            }
        }
        val n = buildNotification(id, label)
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(NOTIF_ID, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED)
        } else {
            startForeground(NOTIF_ID, n)
        }
        running = true
        startVibration(AlarmStore.get(this, id))
        // with "Display over other apps", put the buzz screen straight on top (the notification also does this)
        if (android.provider.Settings.canDrawOverlays(this)) try {
            startActivity(Intent(this, RingActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_LABEL, label))
        } catch (e: Exception) { android.util.Log.w("OwoBuzz", "ring", e) }
        return START_NOT_STICKY
    }

    private fun buildNotification(id: Int, label: String): Notification {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL, "Buzzing alarms", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Shown while an alarm is vibrating"
                setSound(null, null)          // silent, always
                enableVibration(false)        // the service does the vibrating
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            })
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        val ring = PendingIntent.getActivity(this, 0,
            Intent(this, RingActivity::class.java)
                .putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_LABEL, label)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION), flags)
        fun act(code: Int, action: String) = PendingIntent.getService(this, code,
            Intent(this, BuzzService::class.java).setAction(action)
                .putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_LABEL, label), flags)
        return Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_stat_buzz)
            .setColor(0xFF00E5FF.toInt())
            .setContentTitle(label.ifBlank { "OWO BUZZ" })
            .setContentText("Buzz buzz! Time's up.")
            .setCategory(Notification.CATEGORY_ALARM)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setContentIntent(ring)
            .setFullScreenIntent(ring, true)
            .addAction(Notification.Action.Builder(null as Icon?, if (AlarmStore.get(this, id)?.firm == true) "Open to stop" else "Stop",
                if (AlarmStore.get(this, id)?.firm == true) ring else act(1, ACTION_STOP)).build())
            .addAction(Notification.Action.Builder(null as Icon?, "Snooze ${Scheduler.SNOOZE_MIN} min",
                act(2, ACTION_SNOOZE)).build())
            .build()
    }

    private val ramp = android.os.Handler(android.os.Looper.getMainLooper())
    /** GENTLE START (Buzz feature #3): soft, then stronger every 10 s, full after 30 s (phones without strength control just start full) */
    private fun startVibration(a: Alarm?) {
        val v = if (Build.VERSION.SDK_INT >= 31)
            getSystemService(VibratorManager::class.java).defaultVibrator
        else getSystemService(Vibrator::class.java)
        vib = v
        val pat = Patterns.of(this, a)
        if (a?.gentle == true && v.hasAmplitudeControl()) {
            val steps = floatArrayOf(0.25f, 0.5f, 0.75f, 1f)
            fun stage(k: Int) {
                if (!running) return
                val amp = (255 * steps[k]).toInt().coerceIn(1, 255)
                val amps = IntArray(pat.size) { i -> if (i % 2 == 1) amp else 0 }
                play(v, VibrationEffect.createWaveform(pat, amps, 1))
                if (k < steps.size - 1) ramp.postDelayed({ stage(k + 1) }, 10_000)
            }
            stage(0); return
        }
        play(v, VibrationEffect.createWaveform(pat, 1))
    }
    private fun play(v: Vibrator, effect: VibrationEffect) {
        if (Build.VERSION.SDK_INT >= 33) {
            v.vibrate(effect, VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ALARM))
        } else {
            v.vibrate(effect, AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ALARM)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build())
        }
    }

    private fun finishBuzz() {
        ramp.removeCallbacksAndMessages(null)
        vib?.cancel()
        running = false
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        onFinished?.invoke()
    }

    override fun onDestroy() {
        vib?.cancel()
        running = false
        super.onDestroy()
        BuzzProcess.endSoon()
    }
}
