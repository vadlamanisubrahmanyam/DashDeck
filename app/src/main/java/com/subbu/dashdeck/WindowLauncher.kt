package com.subbu.dashdeck

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import kotlin.math.roundToInt

/** A tile, as fractions of the usable screen (0..1). */
data class Frac(val l: Float, val t: Float, val r: Float, val b: Float)

data class SpikeLayout(val id: String, val name: String, val slots: List<Frac>)

val LAYOUTS = listOf(
    SpikeLayout("half", "Side by side 50/50", listOf(Frac(0f, 0f, .5f, 1f), Frac(.5f, 0f, 1f, 1f))),
    SpikeLayout("focus", "Map focus 70/30", listOf(Frac(0f, 0f, .7f, 1f), Frac(.7f, 0f, 1f, 1f))),
    SpikeLayout("stack", "Stacked", listOf(Frac(0f, 0f, 1f, .6f), Frac(0f, .6f, 1f, 1f))),
    SpikeLayout(
        "three", "Map + 2 stacked",
        listOf(Frac(0f, 0f, .62f, 1f), Frac(.62f, 0f, 1f, .5f), Frac(.62f, .5f, 1f, 1f)),
    ),
    SpikeLayout(
        "cols3", "Three columns",
        listOf(Frac(0f, 0f, .5f, 1f), Frac(.5f, 0f, .75f, 1f), Frac(.75f, 0f, 1f, 1f)),
    ),
    SpikeLayout(
        "quad", "2 x 2 grid",
        listOf(Frac(0f, 0f, .5f, .5f), Frac(.5f, 0f, 1f, .5f), Frac(0f, .5f, .5f, 1f), Frac(.5f, .5f, 1f, 1f)),
    ),
)

enum class Strategy(val label: String, val help: String) {
    BOUNDS(
        "Freeform: launch bounds",
        "Opens every slot's app at its exact rectangle (ActivityOptions.setLaunchBounds). Works only if freeform windows are on.",
    ),
    BOUNDS_FREEFORM(
        "Freeform: bounds + windowing mode",
        "Same, and also asks for freeform windowing mode through reflection, the way the Taskbar app does. Android may block the reflection; the log says so.",
    ),
    ADJ_BESIDE(
        "Native split: slot 1 beside DashDeck",
        "Opens slot 1 with FLAG_ACTIVITY_LAUNCH_ADJACENT, so One UI should split the screen between DashDeck and that app.",
    ),
    ADJ_PAIR(
        "Native split: slot 1 + slot 2",
        "Opens slot 1 full screen, then slot 2 with FLAG_ACTIVITY_LAUNCH_ADJACENT next to it.",
    ),
}

object WindowLauncher {
    private val handler = Handler(Looper.getMainLooper())

    /** Screen area minus status bar, navigation bar / taskbar and cutouts, in screen pixels. */
    fun usableArea(activity: Activity): Rect {
        val m = activity.windowManager.maximumWindowMetrics
        val ins = m.windowInsets.getInsetsIgnoringVisibility(
            WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout(),
        )
        val b = m.bounds
        return Rect(b.left + ins.left, b.top + ins.top, b.right - ins.right, b.bottom - ins.bottom)
    }

    fun toRect(f: Frac, area: Rect, gap: Int): Rect {
        val w = area.width()
        val h = area.height()
        val half = gap / 2
        return Rect(
            area.left + (f.l * w).roundToInt() + if (f.l > 0f) half else 0,
            area.top + (f.t * h).roundToInt() + if (f.t > 0f) half else 0,
            area.left + (f.r * w).roundToInt() - if (f.r < 1f) half else 0,
            area.top + (f.b * h).roundToInt() - if (f.b < 1f) half else 0,
        )
    }

    fun run(
        activity: Activity,
        layout: SpikeLayout,
        packages: List<String>,
        strategy: Strategy,
        clearTask: Boolean,
        staggerMs: Long,
        log: (String) -> Unit,
    ) {
        log("▶ ${layout.name} · ${strategy.label} · clearTask=$clearTask · stagger=${staggerMs}ms")
        when (strategy) {
            Strategy.ADJ_BESIDE -> launch(activity, packages[0], 0, null, adjacent = true, false, clearTask, log)
            Strategy.ADJ_PAIR -> {
                launch(activity, packages[0], 0, null, adjacent = false, false, clearTask, log)
                later(staggerMs) {
                    launch(activity, packages[1], 1, null, adjacent = true, false, clearTask, log)
                }
            }
            Strategy.BOUNDS, Strategy.BOUNDS_FREEFORM -> {
                val area = usableArea(activity)
                val gap = (8 * activity.resources.displayMetrics.density).roundToInt()
                log("  usable area $area")
                layout.slots.forEachIndexed { i, f ->
                    val rect = toRect(f, area, gap)
                    val step = {
                        launch(
                            activity, packages[i], i, rect, adjacent = false,
                            freeformMode = strategy == Strategy.BOUNDS_FREEFORM, clearTask, log,
                        )
                    }
                    if (i == 0) step() else later(staggerMs * i, step)
                }
            }
        }
    }

    private fun later(ms: Long, block: () -> Unit) {
        if (ms <= 0) block() else handler.postDelayed(block, ms)
    }

    private fun launch(
        activity: Activity,
        pkg: String,
        slot: Int,
        bounds: Rect?,
        adjacent: Boolean,
        freeformMode: Boolean,
        clearTask: Boolean,
        log: (String) -> Unit,
    ) {
        val intent = activity.packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            log("  slot ${slot + 1}: $pkg has no launch intent")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (clearTask) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (adjacent) intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)

        val opts = ActivityOptions.makeBasic()
        var extra = ""
        if (bounds != null) opts.setLaunchBounds(bounds)
        if (freeformMode) extra = " · " + setFreeformMode(opts)
        try {
            activity.startActivity(intent, opts.toBundle())
            log("  slot ${slot + 1}: started $pkg${bounds?.let { " at $it" } ?: ""}$extra")
        } catch (t: Throwable) {
            log("  slot ${slot + 1}: FAILED $pkg · ${t.javaClass.simpleName}: ${t.message}")
        }
    }

    /** WINDOWING_MODE_FREEFORM = 5. A hidden API: newer Android versions may refuse it. */
    private fun setFreeformMode(opts: ActivityOptions): String = try {
        ActivityOptions::class.java
            .getMethod("setLaunchWindowingMode", Int::class.javaPrimitiveType)
            .invoke(opts, 5)
        "windowing mode 5 set"
    } catch (t: Throwable) {
        "windowing mode blocked (${t.javaClass.simpleName})"
    }
}
