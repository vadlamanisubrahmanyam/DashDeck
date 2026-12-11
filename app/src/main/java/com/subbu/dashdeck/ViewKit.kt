package com.subbu.dashdeck

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import kotlin.math.roundToInt

// Plain Android views for the overlay and the empty tile: they run outside the Compose activity.

val C_PANEL = 0xF01C2024.toInt()
val C_BTN = 0xFF2B3138.toInt()
val C_ON = 0xFF2C4EA8.toInt()
val C_DANGER = 0xFF7A2A26.toInt()
val C_TEXT = 0xFFE8EAEC.toInt()
val C_MUTED = 0xFF9AA1A8.toInt()

/** Applies or clears FLAG_KEEP_SCREEN_ON on an activity window, following the setting. */
fun android.app.Activity.applyKeepScreenOn() {
    val flag = android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
    if (Deck.keepScreenOn(this)) window.addFlags(flag) else window.clearFlags(flag)
}

fun Context.dp(v: Int): Int = (v * resources.displayMetrics.density).roundToInt()

fun Context.rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
    setColor(color)
    cornerRadius = dp(radiusDp).toFloat()
}

fun Context.label(text: String, sizeSp: Float = 14f, color: Int = C_TEXT, bold: Boolean = false) =
    TextView(this).apply {
        this.text = text
        textSize = sizeSp
        setTextColor(color)
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

/** A pill button at least 44dp tall, big enough to hit in a moving car. */
fun Context.pill(text: String, color: Int = C_BTN, onClick: () -> Unit) = TextView(this).apply {
    this.text = text
    textSize = 15f
    setTextColor(Color.WHITE)
    gravity = Gravity.CENTER
    minHeight = dp(44)
    minWidth = dp(44)
    setPadding(dp(12), 0, dp(12), 0)
    background = rounded(color, 10)
    setOnClickListener { onClick() }
}

fun Context.hRow(vararg views: View, gapDp: Int = 6) = LinearLayout(this).apply {
    orientation = LinearLayout.HORIZONTAL
    gravity = Gravity.CENTER_VERTICAL
    views.forEachIndexed { i, v ->
        addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
            if (i > 0) marginStart = dp(gapDp)
        })
    }
}

fun Context.vColumn(gapDp: Int = 8) = LinearLayout(this).apply {
    orientation = LinearLayout.VERTICAL
    showDividers = LinearLayout.SHOW_DIVIDER_MIDDLE
    dividerDrawable = GradientDrawable().apply { setSize(1, dp(gapDp)) }
}

/** Scrollable list of installed apps, plus "Leave empty". */
fun Context.appPicker(heightPx: Int, onPick: (AppEntry?) -> Unit): ScrollView {
    val list = vColumn(4)
    list.addView(pill("Leave this tile empty", C_BTN) { onPick(null) }, matchWidth())
    loadApps(this).forEach { a ->
        list.addView(pill(a.label, C_BTN) { onPick(a) }.apply { gravity = Gravity.CENTER_VERTICAL or Gravity.START }, matchWidth())
    }
    return ScrollView(this).apply {
        addView(list)
        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, heightPx)
    }
}

fun matchWidth() = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
