package com.trafikchat.app

import android.app.Notification
import android.os.Bundle
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

/** Читает уведомления WhatsApp и складывает сообщения в Store. */
class WaListener : NotificationListenerService() {

    private val service = Regex("^\\d+\\s+(new messages?|нов\\S*\\s+сообщ\\S*)", RegexOption.IGNORE_CASE)

    override fun onCreate() {
        super.onCreate()
        Store.init(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != "com.whatsapp" && sbn.packageName != "com.whatsapp.w4b") return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return
        val ex = n.extras ?: return

        val rawTitle = (ex.getCharSequence("android.conversationTitle")
            ?: ex.getCharSequence(Notification.EXTRA_TITLE))?.toString()?.trim() ?: return
        val title = rawTitle.replace(Regex("\\s*\\(\\d+[^)]*\\)$"), "")
        if (title.isEmpty() || title == "WhatsApp") return

        val action = n.actions?.firstOrNull { a -> !a.remoteInputs.isNullOrEmpty() }
        val key = title.lowercase()
        var got = false

        @Suppress("DEPRECATION")
        val arr = ex.getParcelableArray("android.messages")
        if (arr != null) {
            for (p in arr) {
                val b = p as? Bundle ?: continue
                val t = b.getCharSequence("text")?.toString() ?: continue
                if (isService(t)) continue
                Store.addIncoming(key, title, t, b.getLong("time", sbn.postTime), action)
                got = true
            }
        }
        if (!got) {
            val t = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString() ?: return
            if (isService(t)) return
            Store.addIncoming(key, title, t, sbn.postTime, action)
        }
    }

    private fun isService(t: String) =
        t.contains("Checking for new messages", true) ||
            t.contains("Проверка новых", true) ||
            service.containsMatchIn(t)
}
