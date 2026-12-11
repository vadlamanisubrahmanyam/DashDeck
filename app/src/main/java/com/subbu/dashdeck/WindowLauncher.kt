package com.subbu.dashdeck

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.WindowInsets
import android.view.WindowManager
import kotlin.math.roundToInt

/** A tile, as fractions of the usable screen (0..1). */
data class Frac(val l: Float, val t: Float, val r: Float, val b: Float)

/**
 * A layout whose main divider sits at [ratio] (0..1). The floating controls nudge the ratio,
 * so the same layout can be 50/50, 60/40, 70/30 and so on.
 */
class SpikeLayout(
    val id: String,
    val name: String,
    val short: String,
    val defaultRatio: Float,
    private val build: (Float) -> List<Frac>,
) {
    fun fracs(ratio: Float): List<Frac> = build(ratio)
    val count: Int get() = build(defaultRatio).size
}

val LAYOUTS = listOf(
    SpikeLayout("half", "Side by side 50/50", "50/50", .5f) { r -> listOf(Frac(0f, 0f, r, 1f), Frac(r, 0f, 1f, 1f)) },
    SpikeLayout("focus", "Map focus 70/30", "70/30", .7f) { r -> listOf(Frac(0f, 0f, r, 1f), Frac(r, 0f, 1f, 1f)) },
    SpikeLayout("stack", "Stacked", "Stack", .6f) { r -> listOf(Frac(0f, 0f, 1f, r), Frac(0f, r, 1f, 1f)) },
    SpikeLayout("three", "Map + 2 stacked", "1+2", .62f) { r ->
        listOf(Frac(0f, 0f, r, 1f), Frac(r, 0f, 1f, .5f), Frac(r, .5f, 1f, 1f))
    },
    SpikeLayout("cols3", "Three columns", "3 col", .5f) { r ->
        val m = r + (1f - r) / 2f
        listOf(Frac(0f, 0f, r, 1f), Frac(r, 0f, m, 1f), Frac(m, 0f, 1f, 1f))
    },
    SpikeLayout("quad", "2 x 2 grid", "2x2", .5f) { r ->
        listOf(Frac(0f, 0f, r, .5f), Frac(r, 0f, 1f, .5f), Frac(0f, .5f, r, 1f), Frac(r, .5f, 1f, 1f))
    },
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
    fun usableArea(ctx: Context): Rect {
        val m = ctx.getSystemService(WindowManager::class.java).maximumWindowMetrics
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
            area.left + (f.l * w).roundToInt() + (if (f.l > 0f) half else 0),
            area.top + (f.t * h).roundToInt() + (if (f.t > 0f) half else 0),
            area.left + (f.r * w).roundToInt() - (if (f.r < 1f) half else 0),
            area.top + (f.b * h).roundToInt() - (if (f.b < 1f) half else 0),
        )
    }

    fun slotRect(ctx: Context, layout: SpikeLayout, ratio: Float, slot: Int): Rect {
        val gap = (8 * ctx.resources.displayMetrics.density).roundToInt()
        return toRect(layout.fracs(ratio)[slot], usableArea(ctx), gap)
    }

    /** The test button on the main screen. */
    fun run(
        ctx: Context,
        layout: SpikeLayout,
        ratio: Float,
        packages: List<String>,
        strategy: Strategy,
        clearTask: Boolean,
        staggerMs: Long,
        log: (String) -> Unit,
    ) {
        log("▶ ${layout.name} · ${strategy.label} · clearTask=$clearTask · stagger=${staggerMs}ms")
        when (strategy) {
            Strategy.ADJ_BESIDE -> launch(ctx, packages[0], 0, null, true, false, clearTask, log)
            Strategy.ADJ_PAIR -> {
                launch(ctx, packages[0], 0, null, false, false, clearTask, log)
                later(staggerMs) { launch(ctx, packages[1], 1, null, true, false, clearTask, log) }
            }
            Strategy.BOUNDS, Strategy.BOUNDS_FREEFORM -> {
                log("  usable area ${usableArea(ctx)}")
                retileAll(ctx, layout, ratio, packages, strategy == Strategy.BOUNDS_FREEFORM, clearTask, staggerMs, log)
            }
        }
    }

    /** Places every slot of [layout]. An empty package puts DashDeck's empty tile in that slot. */
    fun retileAll(
        ctx: Context,
        layout: SpikeLayout,
        ratio: Float,
        packages: List<String>,
        freeformMode: Boolean,
        clearTask: Boolean,
        staggerMs: Long,
        log: (String) -> Unit,
    ) {
        for (i in 0 until layout.count) {
            val step = { launchSlot(ctx, layout, ratio, i, packages.getOrElse(i) { "" }, freeformMode, clearTask, log) }
            if (i == 0) step() else later(staggerMs * i, step)
        }
    }

    /** Places one slot: the given app, or DashDeck's empty tile when [pkg] is blank. */
    fun launchSlot(
        ctx: Context,
        layout: SpikeLayout,
        ratio: Float,
        slot: Int,
        pkg: String,
        freeformMode: Boolean,
        clearTask: Boolean,
        log: (String) -> Unit,
    ) {
        val rect = slotRect(ctx, layout, ratio, slot)
        if (pkg.isBlank()) {
            val tile = Intent(ctx, TileActivity::class.java)
                .putExtra(TileActivity.EXTRA_SLOT, slot)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
            start(ctx, tile, rect, freeformMode, "slot ${slot + 1}: empty tile", log)
        } else {
            launch(ctx, pkg, slot, rect, false, freeformMode, clearTask, log)
        }
    }

    private fun later(ms: Long, block: () -> Unit) {
        if (ms <= 0) block() else handler.postDelayed(block, ms)
    }

    private fun launch(
        ctx: Context,
        pkg: String,
        slot: Int,
        bounds: Rect?,
        adjacent: Boolean,
        freeformMode: Boolean,
        clearTask: Boolean,
        log: (String) -> Unit,
    ) {
        val intent = ctx.packageManager.getLaunchIntentForPackage(pkg)
        if (intent == null) {
            log("  slot ${slot + 1}: $pkg has no launch intent")
            return
        }
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (clearTask) intent.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
        if (adjacent) intent.addFlags(Intent.FLAG_ACTIVITY_LAUNCH_ADJACENT or Intent.FLAG_ACTIVITY_MULTIPLE_TASK)
        start(ctx, intent, bounds, freeformMode, "slot ${slot + 1}: $pkg", log)
    }

    private fun start(ctx: Context, intent: Intent, bounds: Rect?, freeformMode: Boolean, what: String, log: (String) -> Unit) {
        val opts = ActivityOptions.makeBasic()
        if (bounds != null) opts.setLaunchBounds(bounds)
        val extra = if (freeformMode) " · " + setFreeformMode(opts) else ""
        try {
            ctx.startActivity(intent, opts.toBundle())
            log("  $what${bounds?.let { " at $it" } ?: ""}$extra")
        } catch (t: Throwable) {
            log("  $what FAILED · ${t.javaClass.simpleName}: ${t.message}")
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
