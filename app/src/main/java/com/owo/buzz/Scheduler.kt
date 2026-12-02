package com.owo.buzz

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

object Scheduler {
    const val EXTRA_ID = "id"
    const val EXTRA_LABEL = "label"
    const val EXTRA_SNOOZE = "snooze"
    const val SNOOZE_MIN = 5
    private const val SNOOZE_BASE = 100000

    fun nextTrigger(h: Int, m: Int): Long {
        val c = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, h); set(Calendar.MINUTE, m)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        if (c.timeInMillis <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_YEAR, 1)
        return c.timeInMillis
    }

    /** The alarm starts the buzz service directly. HiOS "Hiber" holds BROADCASTS to a frozen app until the
     *  screen is woken (that's what broke locked buzzes), but a service start makes it unfreeze the app. */
    private fun firePi(c: Context, code: Int, id: Int, label: String, snooze: Boolean): PendingIntent {
        val i = Intent(c, BuzzService::class.java).setAction(BuzzService.ACTION_FIRE)
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_LABEL, label).putExtra(EXTRA_SNOOZE, snooze)
        return PendingIntent.getForegroundService(c, code, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }

    /** the old broadcast-style alarm (v1.4 and before): cancel it so nothing fires twice */
    private fun legacyPi(c: Context, code: Int): PendingIntent? = PendingIntent.getBroadcast(c, code,
        Intent(c, AlarmReceiver::class.java), PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE)
    fun cancelLegacy(c: Context, code: Int) { legacyPi(c, code)?.let { c.getSystemService(AlarmManager::class.java).cancel(it); it.cancel() } }

    private fun setAt(c: Context, at: Long, pi: PendingIntent) {
        val am = c.getSystemService(AlarmManager::class.java)
        val show = PendingIntent.getActivity(c, 0, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE)
        if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi)
        } else {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), pi)
        }
    }

    /** Schedules the alarm and returns the trigger time. */
    fun schedule(c: Context, a: Alarm): Long {
        val at = nextTrigger(a.hour, a.minute)
        cancelLegacy(c, a.id)
        setAt(c, at, firePi(c, a.id, a.id, a.label, false))
        return at
    }

    fun cancel(c: Context, a: Alarm) {
        cancelLegacy(c, a.id)
        c.getSystemService(AlarmManager::class.java).cancel(firePi(c, a.id, a.id, a.label, false))
    }

    fun snooze(c: Context, id: Int, label: String) {
        setAt(c, System.currentTimeMillis() + SNOOZE_MIN * 60_000L,
            firePi(c, SNOOZE_BASE + id, id, label, true))
    }
}
