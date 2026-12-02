package com.owo.buzz

import android.os.Handler
import android.os.Looper
import android.os.Process

/**
 * HiOS "Hiber" freezes idle cached processes; an alarm sent to a frozen process
 * waits until the screen is unlocked. So the :buzz process never stays cached:
 * it exits after every buzz and each alarm starts a fresh one.
 */
object BuzzProcess {
    fun endSoon() {
        Handler(Looper.getMainLooper()).postDelayed({
            if (!BuzzService.running) Process.killProcess(Process.myPid())
        }, 1500)
    }
}
