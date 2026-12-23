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
    const val EXTRA_AT = "at"          // when the buzz was meant to fire (to spot a late one)
    const val SNOOZE_MIN = 5
    private const val SNOOZE_BASE = 100000

    /** next time this buzz goes off, minding its repeat days */
    fun next(a: Alarm): Long {
        if (a.days == 0) return nextTrigger(a.hour, a.minute)
        val c = Calendar.getInstance().apply { set(Calendar.HOUR_OF_DAY, a.hour); set(Calendar.MINUTE, a.minute); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0) }
        for (i in 0..7) {
            if (c.timeInMillis > System.currentTimeMillis() && a.days and Days.bit(c.get(Calendar.DAY_OF_WEEK)) != 0) return c.timeInMillis
            c.add(Calendar.DAY_OF_YEAR, 1)
        }
        return nextTrigger(a.hour, a.minute)
    }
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
    private fun firePi(c: Context, code: Int, id: Int, label: String, snooze: Boolean, at: Long = 0L): PendingIntent {
        val i = Intent(c, BuzzService::class.java).setAction(BuzzService.ACTION_FIRE)
            .putExtra(EXTRA_ID, id).putExtra(EXTRA_LABEL, label).putExtra(EXTRA_SNOOZE, snooze).putExtra(EXTRA_AT, at)
        return PendingIntent.getForegroundService(c, code, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
    }


    private fun setAt(c: Context, at: Long, pi0: (Long) -> PendingIntent) { val pi = pi0(at)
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
        val at = next(a)
        setAt(c, at) { t -> firePi(c, a.id, a.id, a.label, false, t) }
        Clock.remember(c)
        return at
    }

    fun cancel(c: Context, a: Alarm) {
        c.getSystemService(AlarmManager::class.java).cancel(firePi(c, a.id, a.id, a.label, false))
    }

    fun snooze(c: Context, id: Int, label: String) {
        setAt(c, System.currentTimeMillis() + SNOOZE_MIN * 60_000L) { t -> firePi(c, SNOOZE_BASE + id, id, label, true, t) }
    }
}
