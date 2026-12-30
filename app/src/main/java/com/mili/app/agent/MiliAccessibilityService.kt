package com.mili.app.agent

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent

class MiliAccessibilityService : AccessibilityService() {

    override fun onServiceConnected() {
        super.onServiceConnected()
        MiliAccessibility.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        // Mili reads the screen on demand, not on every event, so it stays quiet
        // in the background until it is actually asked something.
    }

    override fun onInterrupt() = Unit

    override fun onUnbind(intent: Intent?): Boolean {
        MiliAccessibility.detach(this)
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        MiliAccessibility.detach(this)
        super.onDestroy()
    }
}
