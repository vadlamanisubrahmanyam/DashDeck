package com.subbu.dashdeck

import android.content.Context
import androidx.compose.runtime.mutableStateListOf
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Settings shared by the main screen, the floating controls and the empty tile. */
object Deck {
    const val SLOTS = 4
    const val MIN_RATIO = .25f
    const val MAX_RATIO = .8f

    private fun p(ctx: Context) = ctx.getSharedPreferences("spike", Context.MODE_PRIVATE)

    fun slots(ctx: Context): MutableList<String> {
        val p = p(ctx)
        val defaults by lazy { defaultSlots(loadApps(ctx)) }
        return MutableList(SLOTS) { i -> p.getString("slot$i", null) ?: defaults[i] }
    }

    fun setSlot(ctx: Context, i: Int, pkg: String) = p(ctx).edit().putString("slot$i", pkg).apply()

    fun layout(ctx: Context): SpikeLayout {
        val id = p(ctx).getString("layout", "three")
        return LAYOUTS.firstOrNull { it.id == id } ?: LAYOUTS[3]
    }

    fun setLayout(ctx: Context, id: String) = p(ctx).edit().putString("layout", id).apply()

    fun ratio(ctx: Context, l: SpikeLayout): Float = p(ctx).getFloat("ratio_${l.id}", l.defaultRatio)

    fun setRatio(ctx: Context, l: SpikeLayout, r: Float) =
        p(ctx).edit().putFloat("ratio_${l.id}", r.coerceIn(MIN_RATIO, MAX_RATIO)).apply()

    fun strategy(ctx: Context): Strategy =
        runCatching { Strategy.valueOf(p(ctx).getString("strategy", "BOUNDS")!!) }.getOrDefault(Strategy.BOUNDS)

    fun setStrategy(ctx: Context, s: Strategy) = p(ctx).edit().putString("strategy", s.name).apply()

    fun clearTask(ctx: Context) = p(ctx).getBoolean("clearTask", false)
    fun setClearTask(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("clearTask", v).apply()

    fun stagger(ctx: Context) = p(ctx).getBoolean("stagger", false)
    fun setStagger(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("stagger", v).apply()

    /** Keep the tablet awake while DashDeck or its floating button is on screen. On by default. */
    fun keepScreenOn(ctx: Context) = p(ctx).getBoolean("keepScreenOn", true)
    fun setKeepScreenOn(ctx: Context, v: Boolean) = p(ctx).edit().putBoolean("keepScreenOn", v).apply()

    fun bubbleY(ctx: Context, def: Int) = p(ctx).getInt("bubbleY", def)
    fun setBubbleY(ctx: Context, y: Int) = p(ctx).edit().putInt("bubbleY", y).apply()

    /** The floating controls always place windows with launch bounds (native split can't resize one tile). */
    fun freeformMode(ctx: Context) = strategy(ctx) == Strategy.BOUNDS_FREEFORM
}

/** One log for the whole app, so actions from the floating controls appear in the copied report. */
object DeckLog {
    val lines = mutableStateListOf<String>()
    private val time = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    fun add(s: String) {
        lines.add(0, "${time.format(Date())} $s")
        if (lines.size > 200) lines.removeAt(lines.lastIndex)
    }
}
