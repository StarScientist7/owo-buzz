package com.owo.buzz

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent

/** Does nothing on purpose. HiOS "Hiber" (TECNO/Infinix/itel) froze OWO Buzz while the phone was locked and
 *  held its alarm until the screen was turned on. Hiber never freezes apps with an accessibility service on,
 *  so this keeps locked-screen buzzes on time. It reads nothing: no screen content, no typing, no other apps. */
class KeepAlive : AccessibilityService() {
    override fun onServiceConnected() { GuardService.sync(this) }
    override fun onAccessibilityEvent(e: AccessibilityEvent?) {}
    override fun onInterrupt() {}
}
