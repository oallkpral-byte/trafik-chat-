package com.trafikchat.app

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {
    private lateinit var list: ListView
    private lateinit var hint: TextView
    private lateinit var access: Button
    private var items: List<ChatInfo> = emptyList()

    private val adapter = object : BaseAdapter() {
        override fun getCount() = items.size
        override fun getItem(i: Int) = items[i]
        override fun getItemId(i: Int) = i.toLong()
        override fun getView(i: Int, v: View?, p: ViewGroup?): View {
            val c = items[i]
            val row = LinearLayout(this@MainActivity).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(Ui.dp(context, 16), Ui.dp(context, 12), Ui.dp(context, 16), Ui.dp(context, 12))
            }
            val col = LinearLayout(this@MainActivity).apply { orientation = LinearLayout.VERTICAL }
            col.addView(TextView(this@MainActivity).apply {
                text = c.title; textSize = 16f; setTypeface(null, Typeface.BOLD)
                setTextColor(Ui.INK); maxLines = 1
            })
            col.addView(TextView(this@MainActivity).apply {
                text = c.last; textSize = 14f; setTextColor(Ui.MUTE); maxLines = 1
            })
            row.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            if (c.unread > 0) {
                row.addView(TextView(this@MainActivity).apply {
                    text = c.unread.toString(); textSize = 13f; setTypeface(null, Typeface.BOLD)
                    setTextColor(Ui.INK); gravity = Gravity.CENTER
                    background = Ui.box(context, Ui.SIGN, 12)
                    setPadding(Ui.dp(context, 8), Ui.dp(context, 2), Ui.dp(context, 8), Ui.dp(context, 2))
                })
            }
            return row
        }
    }

    override fun onCreate(s: Bundle?) {
        super.onCreate(s)
        Store.init(this)
        window.statusBarColor = Ui.BLUE

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(Color.WHITE)
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setBackgroundColor(Ui.BLUE)
            setPadding(Ui.dp(context, 16), Ui.dp(context, 12), Ui.dp(context, 12), Ui.dp(context, 12))
        }
        bar.addView(TextView(this).apply {
            text = "Trafik Chat"; textSize = 20f; setTextColor(Color.WHITE); setTypeface(null, Typeface.BOLD)
        }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        bar.addView(Button(this).apply {
            text = "Новый номер"
            setOnClickListener { newNumber() }
        })
        root.addView(bar)

        access = Button(this).apply {
            text = "Включить доступ к уведомлениям"
            setOnClickListener { startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
        }
        root.addView(access)

        hint = TextView(this).apply {
            textSize = 14f; setTextColor(Ui.MUTE)
            setPadding(Ui.dp(context, 16), Ui.dp(context, 16), Ui.dp(context, 16), Ui.dp(context, 16))
        }
        root.addView(hint)

        list = ListView(this).apply {
            adapter = this@MainActivity.adapter
            setOnItemClickListener { _, _, i, _ ->
                startActivity(Intent(this@MainActivity, ChatActivity::class.java).putExtra("key", items[i].key))
            }
        }
        root.addView(list, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        Store.onChange = { runOnUiThread { refresh() } }
        refresh()
    }

    override fun onPause() {
        super.onPause()
        Store.onChange = null
    }

    private fun accessOn(): Boolean {
        val s = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: return false
        return s.contains(packageName)
    }

    private fun refresh() {
        val on = accessOn()
        access.visibility = if (on) View.GONE else View.VISIBLE
        items = Store.list()
        adapter.notifyDataSetChanged()
        hint.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        hint.text = if (!on)
            "Чтобы сообщения из WhatsApp приходили сюда, включите доступ к уведомлениям для Trafik Chat."
        else
            "Пока пусто. Когда вам напишут в WhatsApp, сообщение появится здесь."
    }

    private fun newNumber() {
        val input = EditText(this).apply {
            hint = "79991234567"
            inputType = InputType.TYPE_CLASS_PHONE
        }
        AlertDialog.Builder(this)
            .setTitle("Номер с кодом страны")
            .setView(input)
            .setPositiveButton("Открыть в WhatsApp") { _, _ ->
                val d = input.text.toString().filter { it.isDigit() }
                if (d.length < 7) {
                    Toast.makeText(this, "Слишком короткий номер", Toast.LENGTH_SHORT).show()
                } else {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$d")))
                }
            }
            .setNegativeButton("Отмена", null)
            .show()
    }
}
