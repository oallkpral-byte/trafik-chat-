package com.trafikchat.app

import android.app.Activity
import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class ChatActivity : Activity() {
    private lateinit var key: String
    private lateinit var msgs: ListView
    private var items: List<Msg> = emptyList()

    private val adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(i: Int) = items[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, p: ViewGroup?): View {
            val m = items[i]
            val wrap = FrameLayout(this@ChatActivity)
            val tv = TextView(this@ChatActivity).apply {
                text = m.text; textSize = 16f; setTextColor(Ui.INK)
                maxWidth = Ui.dp(context, 280)
                background = Ui.box(context, if (m.fromMe) Ui.OUT else Color.WHITE, 10)
                setPadding(Ui.dp(context, 12), Ui.dp(context, 8), Ui.dp(context, 12), Ui.dp(context, 8))
            }
            wrap.setPadding(Ui.dp(wrap.context, 10), Ui.dp(wrap.context, 3), Ui.dp(wrap.context, 10), Ui.dp(wrap.context, 3))
            wrap.addView(
                tv,
                FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT,
                    if (m.fromMe) Gravity.END else Gravity.START
                )
            )
            return wrap
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Store.init(this)
        window.statusBarColor = Ui.BLUE
        key = intent.getStringExtra("key") ?: run { finish(); return }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Ui.BG)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Ui.BLUE)
            setPadding(Ui.dp(context, 8), Ui.dp(context, 8), Ui.dp(context, 16), Ui.dp(context, 8))
        }
        bar.addView(Button(this).apply { text = "Назад"; setOnClickListener { finish() } })
        bar.addView(TextView(this).apply {
            text = Store.title(key); textSize = 18f; setTextColor(Color.WHITE)
            setTypeface(null, Typeface.BOLD); setPadding(Ui.dp(context, 12), 0, 0, 0); maxLines = 1
        })
        root.addView(bar)

        msgs = ListView(this).apply {
            adapter = this@ChatActivity.adapter
            divider = null
            stackFromBottom = true
            transcriptMode = ListView.TRANSCRIPT_MODE_ALWAYS_SCROLL
        }
        root.addView(msgs, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))

        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Color.WHITE)
            setPadding(Ui.dp(context, 8), Ui.dp(context, 6), Ui.dp(context, 8), Ui.dp(context, 6))
        }
        val input = EditText(this).apply { hint = "Сообщение"; maxLines = 4 }
        row.addView(input, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        row.addView(Button(this).apply {
            text = "Отправить"
            setOnClickListener {
                val t = input.text.toString().trim()
                if (t.isEmpty()) return@setOnClickListener
                if (Store.reply(this@ChatActivity, key, t)) {
                    input.setText("")
                    refresh()
                } else {
                    Toast.makeText(
                        this@ChatActivity,
                        "Ответить можно, пока сообщение не прочитано в WhatsApp. Дождитесь нового сообщения от собеседника.",
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        })
        root.addView(row)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        Store.onChange = { runOnUiThread { Store.markRead(key); refresh() } }
        Store.markRead(key)
        refresh()
    }

    override fun onPause() {
        super.onPause()
        Store.onChange = null
    }

    private fun refresh() {
        items = Store.messages(key)
        adapter.notifyDataSetChanged()
        msgs.setSelection(maxOf(items.size - 1, 0))
    }
}
