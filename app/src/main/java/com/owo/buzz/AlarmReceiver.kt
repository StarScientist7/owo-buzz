package com.owo.buzz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        val id = i.getIntExtra(Scheduler.EXTRA_ID, -1)
        val label = i.getStringExtra(Scheduler.EXTRA_LABEL) ?: ""
        // One-shot alarm: switch it off once it has fired (snoozes don't touch it).
        if (!i.getBooleanExtra(Scheduler.EXTRA_SNOOZE, false)) {
            AlarmStore.get(c, id)?.let { AlarmStore.put(c, it.copy(enabled = false)) }
        }
        GuardService.sync(c)
        c.startForegroundService(Intent(c, BuzzService::class.java)
            .putExtra(Scheduler.EXTRA_ID, id).putExtra(Scheduler.EXTRA_LABEL, label))
    }
}
