package com.owo.buzz

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Alarms are wiped on reboot/update, so put the enabled ones back. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(c: Context, i: Intent) {
        GuardService.sync(c)
        AlarmStore.all(c).filter { it.enabled }.forEach { Scheduler.schedule(c, it) }
    }
}
