package com.example.waassistant

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo

class WhatsAppAccessibilityService : AccessibilityService() {

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (!PendingSend.active) return
        val root = rootInActiveWindow ?: return

        val node = findSendButton(root)
        if (node != null) {
            node.performAction(AccessibilityNodeInfo.ACTION_CLICK)
            PendingSend.active = false
            PendingSend.url = null
        }
    }

    // WhatsApp ke Send button ka content-description "Send" hota hai
    private fun findSendButton(node: AccessibilityNodeInfo?): AccessibilityNodeInfo? {
        if (node == null) return null
        val desc = node.contentDescription?.toString()
        if (desc != null && desc.equals("Send", ignoreCase = true) && node.isClickable) {
            return node
        }
        for (i in 0 until node.childCount) {
            val found = findSendButton(node.getChild(i))
            if (found != null) return found
        }
        return null
    }

    override fun onInterrupt() {}
}

// MainActivity aur service ke beech state share karne ke liye
object PendingSend {
    @Volatile var active = false   // true hone par service Send dabayegi
    var url: String? = null        // pending message wala wa.me link
}
