package com.trafikchat.app

import android.app.Notification
import android.app.PendingIntent
import android.app.RemoteInput
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import org.json.JSONArray
import org.json.JSONObject

class Msg(val text: String, val fromMe: Boolean, val ts: Long)
class ChatInfo(val key: String, val title: String, val last: String, val unread: Int)

private class Chat(val key: String, var title: String) {
    val msgs = mutableListOf<Msg>()
    var unread = 0
    var ts = 0L
}

/** Хранилище чатов + «пульт» для ответов через уведомления WhatsApp. */
object Store {
    private val chats = LinkedHashMap<String, Chat>()
    private val replies = HashMap<String, Pair<Notification.Action, RemoteInput>>()
    private val main = Handler(Looper.getMainLooper())
    private var prefs: SharedPreferences? = null

    @Volatile
    var onChange: (() -> Unit)? = null

    @Synchronized
    fun init(ctx: Context) {
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("trafikchat", Context.MODE_PRIVATE)
        prefs = p
        try {
            val arr = JSONArray(p.getString("chats", "[]"))
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val c = Chat(o.getString("key"), o.getString("title"))
                c.unread = o.optInt("unread")
                c.ts = o.optLong("ts")
                val ms = o.getJSONArray("msgs")
                for (j in 0 until ms.length()) {
                    val m = ms.getJSONObject(j)
                    c.msgs.add(Msg(m.getString("t"), m.getBoolean("me"), m.getLong("ts")))
                }
                chats[c.key] = c
            }
        } catch (e: Exception) {
            // повреждённое хранилище просто игнорируем
        }
    }

    private fun persist() {
        val arr = JSONArray()
        for (c in chats.values) {
            val ms = JSONArray()
            for (m in c.msgs) ms.put(JSONObject().put("t", m.text).put("me", m.fromMe).put("ts", m.ts))
            arr.put(
                JSONObject().put("key", c.key).put("title", c.title)
                    .put("unread", c.unread).put("ts", c.ts).put("msgs", ms)
            )
        }
        prefs?.edit()?.putString("chats", arr.toString())?.apply()
    }

    private fun changed() {
        persist()
        main.post { onChange?.invoke() }
    }

    @Synchronized
    fun list(): List<ChatInfo> = chats.values.sortedByDescending { it.ts }
        .map { ChatInfo(it.key, it.title, it.msgs.lastOrNull()?.text ?: "", it.unread) }

    @Synchronized
    fun messages(key: String): List<Msg> = chats[key]?.msgs?.toList() ?: emptyList()

    @Synchronized
    fun title(key: String): String = chats[key]?.title ?: key

    @Synchronized
    fun canReply(key: String) = replies.containsKey(key)

    @Synchronized
    fun markRead(key: String) {
        val c = chats[key] ?: return
        if (c.unread != 0) {
            c.unread = 0
            changed()
        }
    }

    @Synchronized
    fun addIncoming(key: String, title: String, text: String, ts: Long, action: Notification.Action?) {
        val c = chats.getOrPut(key) { Chat(key, title) }
        c.title = title
        val ri = action?.remoteInputs?.firstOrNull()
        if (action != null && ri != null) replies[key] = Pair(action, ri)
        // повторные показы одного и того же уведомления и «эхо» наших же ответов пропускаем
        if (c.msgs.takeLast(40).any { !it.fromMe && it.text == text && Math.abs(it.ts - ts) < 2000 }) return
        if (c.msgs.takeLast(40).any { it.fromMe && it.text == text && Math.abs(it.ts - ts) < 60000 }) return
        c.msgs.add(Msg(text, false, ts))
        trim(c)
        c.ts = ts
        c.unread++
        changed()
    }

    private fun trim(c: Chat) {
        while (c.msgs.size > 300) c.msgs.removeAt(0)
    }

    /** Отправить ответ через кнопку «Ответить» из уведомления WhatsApp. */
    @Synchronized
    fun reply(ctx: Context, key: String, text: String): Boolean {
        val pair = replies[key] ?: return false
        val (action, ri) = pair
        val intent = Intent()
        val results = Bundle()
        results.putCharSequence(ri.resultKey, text)
        RemoteInput.addResultsToIntent(arrayOf(ri), intent, results)
        try {
            action.actionIntent.send(ctx, 0, intent)
        } catch (e: PendingIntent.CanceledException) {
            replies.remove(key)
            return false
        }
        val c = chats[key] ?: return false
        val now = System.currentTimeMillis()
        c.msgs.add(Msg(text, true, now))
        trim(c)
        c.ts = now
        changed()
        return true
    }
}
