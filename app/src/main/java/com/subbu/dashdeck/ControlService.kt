package com.subbu.dashdeck

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.LinearLayout
import android.widget.ScrollView
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Floating controls that sit on top of the tiled apps: a small bubble that opens a panel to
 * close a tile, swap the app in one tile, nudge the split, change layout or re-tile everything,
 * without going back to DashDeck's main screen.
 */
class ControlService : Service() {

    companion object {
        private const val ACTION_STOP = "com.subbu.dashdeck.STOP_CONTROLS"
        private const val CHANNEL = "controls"

        fun start(ctx: Context) {
            if (!Settings.canDrawOverlays(ctx)) return
            ctx.startForegroundService(Intent(ctx, ControlService::class.java))
        }

        private const val ACTION_KEEP_ON = "com.subbu.dashdeck.KEEP_ON_CHANGED"

        /** Tells a running service to re-read the keep-screen-on setting. Does nothing if it isn't running. */
        fun refreshKeepScreenOn(ctx: Context) {
            if (running) ctx.startService(Intent(ctx, ControlService::class.java).setAction(ACTION_KEEP_ON))
        }

        @Volatile private var running = false

        fun stop(ctx: Context) {
            ctx.stopService(Intent(ctx, ControlService::class.java))
        }
    }

    private lateinit var wm: WindowManager
    private var bubble: View? = null
    private var panel: View? = null

    /** Which slot is being swapped, or null for the main panel. */
    private var pickingSlot: Int? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        wm = getSystemService(WindowManager::class.java)
        running = true
        goForeground()
        showBubble()
        DeckLog.add("Floating controls on")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> stopSelf()
            ACTION_KEEP_ON -> applyKeepOnToBubble()
        }
        return START_NOT_STICKY
    }

    override fun onDestroy() {
        running = false
        removeSafely(panel)
        removeSafely(bubble)
        panel = null
        bubble = null
        DeckLog.add("Floating controls off")
        super.onDestroy()
    }

    private fun removeSafely(v: View?) {
        if (v != null) runCatching { wm.removeView(v) }
    }

    // ---- foreground notification ----

    private fun goForeground() {
        val nm = getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CHANNEL, "Floating controls", NotificationManager.IMPORTANCE_LOW))
        val stop = PendingIntent.getService(
            this, 1, Intent(this, ControlService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val open = PendingIntent.getActivity(
            this, 2, Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val n = Notification.Builder(this, CHANNEL)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("DashDeck controls are on")
            .setContentText("Tap the floating button to close, swap or resize tiles.")
            .setContentIntent(open)
            .addAction(Notification.Action.Builder(null, "Stop", stop).build())
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= 34) {
            startForeground(7, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(7, n)
        }
    }

    // ---- bubble ----

    /**
     * The bubble is always on screen above the tiled apps, so its window carries
     * FLAG_KEEP_SCREEN_ON: the tablet stays awake whatever apps are in the tiles.
     */
    private fun keepOnFlags(lp: WindowManager.LayoutParams) {
        val flag = WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        lp.flags = if (Deck.keepScreenOn(this)) lp.flags or flag else lp.flags and flag.inv()
    }

    private fun applyKeepOnToBubble() {
        val b = bubble ?: return
        val lp = b.layoutParams as WindowManager.LayoutParams
        keepOnFlags(lp)
        runCatching { wm.updateViewLayout(b, lp) }
        DeckLog.add("Keep screen on: ${Deck.keepScreenOn(this)}")
    }

    private fun overlayParams(w: Int, h: Int) = WindowManager.LayoutParams(
        w, h,
        WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
        WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
        PixelFormat.TRANSLUCENT,
    ).apply { gravity = Gravity.TOP or Gravity.END }

    @SuppressLint("ClickableViewAccessibility")
    private fun showBubble() {
        val size = dp(56)
        val v = label("◫", 26f, bold = true).apply {
            gravity = Gravity.CENTER
            background = rounded(C_ON, 28)
            alpha = .92f
            contentDescription = "DashDeck controls"
        }
        val lp = overlayParams(size, size).apply {
            x = dp(8)
            y = Deck.bubbleY(this@ControlService, dp(120))
        }
        keepOnFlags(lp)
        var downY = 0f
        var startY = 0
        var moved = false
        v.setOnTouchListener { _, e ->
            when (e.action) {
                MotionEvent.ACTION_DOWN -> {
                    downY = e.rawY; startY = lp.y; moved = false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dy = (e.rawY - downY).roundToInt()
                    if (abs(dy) > dp(6)) moved = true
                    if (moved) {
                        lp.y = (startY + dy).coerceAtLeast(0)
                        runCatching { wm.updateViewLayout(v, lp) }
                    }
                }
                MotionEvent.ACTION_UP -> {
                    if (moved) Deck.setBubbleY(this, lp.y) else togglePanel()
                }
            }
            true
        }
        wm.addView(v, lp)
        bubble = v
    }

    // ---- panel ----

    private fun togglePanel() {
        if (panel != null) closePanel() else { pickingSlot = null; renderPanel() }
    }

    private fun closePanel() {
        removeSafely(panel)
        panel = null
    }

    private fun renderPanel() {
        removeSafely(panel)
        val content = if (pickingSlot != null) pickerView(pickingSlot!!) else mainView()
        val root = ScrollView(this).apply {
            background = rounded(C_PANEL, 16)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            addView(content)
        }
        val screenH = WindowLauncher.usableArea(this).height()
        val lp = overlayParams(dp(360), WindowManager.LayoutParams.WRAP_CONTENT).apply {
            x = dp(72)
            y = dp(16)
        }
        // Keep the panel inside the screen on short displays.
        root.post {
            if (root.height > screenH - dp(32)) {
                lp.height = screenH - dp(32)
                runCatching { wm.updateViewLayout(root, lp) }
            }
        }
        wm.addView(root, lp)
        panel = root
    }

    private fun mainView(): View {
        val col = vColumn(10)
        val layout = Deck.layout(this)
        val ratio = Deck.ratio(this, layout)
        val slots = Deck.slots(this)
        val labels = loadApps(this).associate { it.pkg to it.label }

        col.addView(hRow(
            label("DashDeck", 18f, bold = true),
            label("by Subrahmanyam", 12f, C_MUTED),
        ))

        // Layout switcher
        col.addView(label("Layout", 12f, C_MUTED))
        val layouts = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        LAYOUTS.forEachIndexed { i, l ->
            layouts.addView(pill(l.short, if (l.id == layout.id) C_ON else C_BTN) {
                Deck.setLayout(this, l.id)
                DeckLog.add("Controls: layout → ${l.name}")
                retile()
                renderPanel()
            }.apply { setPadding(dp(8), 0, dp(8), 0) }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply {
                if (i > 0) marginStart = dp(4)
            })
        }
        col.addView(layouts, matchWidth())

        // Split nudge
        col.addView(hRow(
            label("Main split", 14f),
            pill("◀ 5%") { nudge(-.05f) },
            label("${(ratio * 100).roundToInt()}%", 16f, bold = true),
            pill("5% ▶") { nudge(.05f) },
            gapDp = 10,
        ))

        // One row per tile
        col.addView(label("Tiles", 12f, C_MUTED))
        for (i in 0 until layout.count) {
            val pkg = slots[i]
            val name = if (pkg.isBlank()) "Empty" else labels[pkg] ?: pkg
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            row.addView(label("${i + 1}  $name", 15f).apply { maxLines = 1 },
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
            row.addView(pill("Swap") { pickingSlot = i; renderPanel() })
            row.addView(pill("Front") { placeSlot(i, slots[i]) }.also { it.layoutParams = gapLp() })
            row.addView(pill("✕", C_DANGER) { closeTile(i) }.also { it.layoutParams = gapLp() })
            col.addView(row, matchWidth())
        }

        // Footer
        col.addView(hRow(
            pill("Re-tile all", C_ON) { retile() },
            pill("Open DashDeck") {
                startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                closePanel()
            },
            pill("Hide") { closePanel() },
        ))
        val keepOn = Deck.keepScreenOn(this)
        col.addView(pill(if (keepOn) "Screen always on: ON" else "Screen always on: OFF", if (keepOn) C_ON else C_BTN) {
            Deck.setKeepScreenOn(this, !keepOn)
            applyKeepOnToBubble()
            renderPanel()
        }, matchWidth())
        col.addView(pill("Stop floating controls", C_DANGER) { stopSelf() }, matchWidth())
        return col
    }

    private fun gapLp() = LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT)
        .apply { marginStart = dp(6) }

    private fun pickerView(slot: Int): View {
        val col = vColumn(10)
        col.addView(hRow(
            pill("‹ Back") { pickingSlot = null; renderPanel() },
            label("Swap app in tile ${slot + 1}", 16f, bold = true),
            gapDp = 10,
        ))
        col.addView(appPicker(dp(380)) { app ->
            val pkg = app?.pkg ?: ""
            Deck.setSlot(this, slot, pkg)
            DeckLog.add("Controls: tile ${slot + 1} → ${app?.label ?: "empty"}")
            placeSlot(slot, pkg)
            pickingSlot = null
            renderPanel()
        }, matchWidth())
        return col
    }

    // ---- actions ----

    private fun placeSlot(slot: Int, pkg: String) {
        val layout = Deck.layout(this)
        WindowLauncher.launchSlot(
            this, layout, Deck.ratio(this, layout), slot, pkg,
            Deck.freeformMode(this), Deck.clearTask(this), DeckLog::add,
        )
    }

    /**
     * Android doesn't let one app close another app's window, so "close" covers the tile with
     * DashDeck's own empty tile (which offers "Add app"). The old app stays in Recents.
     */
    private fun closeTile(slot: Int) {
        Deck.setSlot(this, slot, "")
        DeckLog.add("Controls: closed tile ${slot + 1}")
        placeSlot(slot, "")
        renderPanel()
    }

    private fun nudge(delta: Float) {
        val layout = Deck.layout(this)
        Deck.setRatio(this, layout, Deck.ratio(this, layout) + delta)
        DeckLog.add("Controls: split → ${(Deck.ratio(this, layout) * 100).roundToInt()}%")
        retile()
        renderPanel()
    }

    private fun retile() {
        val layout = Deck.layout(this)
        WindowLauncher.retileAll(
            this, layout, Deck.ratio(this, layout), Deck.slots(this),
            Deck.freeformMode(this), Deck.clearTask(this), if (Deck.stagger(this)) 700L else 0L, DeckLog::add,
        )
    }
}
