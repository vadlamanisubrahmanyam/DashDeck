package com.subbu.dashdeck

import android.app.Activity
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout

/**
 * DashDeck's own tile, shown in a slot after its app is closed. Tap "Add app" to pick a new
 * app for this slot right here, without going back to the main screen.
 */
class TileActivity : Activity() {

    companion object {
        const val EXTRA_SLOT = "slot"
    }

    private var slot = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyKeepScreenOn()
        slot = intent.getIntExtra(EXTRA_SLOT, 0)
        showEmpty()
    }

    private fun showEmpty() {
        val col = vColumn(12).apply {
            gravity = Gravity.CENTER
            setBackgroundColor(0xFF1C2024.toInt())
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        col.addView(label("Tile ${slot + 1} is empty", 18f, bold = true).apply { gravity = Gravity.CENTER })
        col.addView(pill("+  Add app", C_ON) { showPicker() })
        col.addView(pill("Close tile") { finishAndRemoveTask() })
        setContentView(col)
    }

    private fun showPicker() {
        val col = vColumn(10).apply {
            setBackgroundColor(0xFF1C2024.toInt())
            setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        col.addView(hRow(
            pill("‹ Back") { showEmpty() },
            label("App for tile ${slot + 1}", 16f, bold = true),
            gapDp = 10,
        ))
        col.addView(appPicker(LinearLayout.LayoutParams.MATCH_PARENT) { app ->
            if (app == null) {
                showEmpty()
                return@appPicker
            }
            Deck.setSlot(this, slot, app.pkg)
            DeckLog.add("Tile ${slot + 1}: added ${app.label}")
            val layout = Deck.layout(this)
            WindowLauncher.launchSlot(
                this, layout, Deck.ratio(this, layout), slot, app.pkg,
                Deck.freeformMode(this), false, DeckLog::add,
            )
            finishAndRemoveTask()
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(col)
    }
}
