package com.trafikchat.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable

object Ui {
    val BLUE = Color.parseColor("#0B4FA0")
    val BG = Color.parseColor("#E7E9EA")
    val INK = Color.parseColor("#14202B")
    val MUTE = Color.parseColor("#5D6B77")
    val SIGN = Color.parseColor("#F2C200")
    val OUT = Color.parseColor("#D6E6FB")

    fun dp(ctx: Context, v: Int) = (v * ctx.resources.displayMetrics.density).toInt()

    fun box(ctx: Context, color: Int, radius: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(ctx, radius).toFloat()
    }
}
