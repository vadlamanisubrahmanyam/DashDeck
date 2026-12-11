package com.subbu.dashdeck

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect

private val Blue = Color(0xFF6F9BFF)
private val Muted = Color(0xFF9AA1A8)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        applyKeepScreenOn()
        setContent {
            MaterialTheme(colorScheme = darkColorScheme(primary = Blue)) {
                Surface(Modifier.fillMaxSize(), color = Color(0xFF15181B)) { SpikeScreen(this) }
            }
        }
    }
}

@Composable
private fun SpikeScreen(activity: Activity) {
    val ctx = LocalContext.current
    val apps = remember { loadApps(ctx) }
    val labels = remember(apps) { apps.associate { it.pkg to it.label } }
    val slots = remember { mutableStateListOf<String>().apply { addAll(Deck.slots(ctx)) } }
    var layoutId by remember { mutableStateOf(Deck.layout(ctx).id) }
    var strategy by remember { mutableStateOf(Deck.strategy(ctx)) }
    var clearTask by remember { mutableStateOf(Deck.clearTask(ctx)) }
    var stagger by remember { mutableStateOf(Deck.stagger(ctx)) }
    var keepOn by remember { mutableStateOf(Deck.keepScreenOn(ctx)) }
    var tick by remember { mutableIntStateOf(0) }
    val log = DeckLog.lines
    // The floating controls can change slots and layout while this screen is hidden: reload on return.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        tick++
        val fresh = Deck.slots(ctx)
        for (i in fresh.indices) if (slots[i] != fresh[i]) slots[i] = fresh[i]
        layoutId = Deck.layout(ctx).id
        keepOn = Deck.keepScreenOn(ctx)
        activity.applyKeepScreenOn()
    }

    val layout = LAYOUTS.firstOrNull { it.id == layoutId } ?: LAYOUTS[3]
    val info = remember(tick) { deviceReport(activity) }
    fun addLog(s: String) = DeckLog.add(s)

    fun open(intent: Intent) = try {
        activity.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (t: Throwable) {
        Toast.makeText(ctx, "Couldn't open: ${t.message}", Toast.LENGTH_LONG).show()
    }

    fun report(): String = buildString {
        appendLine("DashDeck spike report · developed by Subrahmanyam")
        info.forEach { (k, v) -> appendLine("$k: $v") }
        appendLine("Slots: " + slots.take(layout.count).joinToString { labels[it] ?: it })
        appendLine("--- log (newest first) ---")
        log.forEach { appendLine(it) }
    }

    Row(Modifier.fillMaxSize().padding(12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        // Left column: what the tablet allows, and the settings to change it.
        Column(
            Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("DashDeck spike", fontSize = 26.sp, fontWeight = FontWeight.Bold)
            Text("Developed by Subrahmanyam", color = Blue, fontSize = 13.sp)
            Text(
                "Tests whether this tablet lets an app place other apps side by side, stacked or in a grid. " +
                    "Pick a layout and apps, tap Run test, then record what you saw.",
                color = Muted, fontSize = 14.sp,
            )
            Card {
                Column(Modifier.padding(12.dp)) {
                    Text("This tablet", fontWeight = FontWeight.SemiBold)
                    info.forEach { (k, v) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(k, color = Muted, fontSize = 13.sp, modifier = Modifier.weight(1f))
                            Text(v, fontSize = 13.sp, modifier = Modifier.weight(1.2f))
                        }
                    }
                }
            }
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Setup for 3 and 4 tiles", fontWeight = FontWeight.SemiBold)
                    Text(
                        "1. Settings › About tablet › Software information › tap Build number 7 times.\n" +
                            "2. Developer options › turn on \"Enable freeform windows\" and \"Force activities to be resizable\".\n" +
                            "3. Restart the tablet, then come back here.\n" +
                            "4. For staggered launches, allow \"Display over other apps\".",
                        fontSize = 13.sp, color = Muted,
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(onClick = { open(Intent(Settings.ACTION_DEVICE_INFO_SETTINGS)) }) { Text("About tablet") }
                        OutlinedButton(onClick = { open(Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)) }) {
                            Text("Developer options")
                        }
                        OutlinedButton(onClick = {
                            open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                        }) { Text("Overlay permission") }
                    }
                }
            }
            Card {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Results log", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            val cm = ctx.getSystemService(ClipboardManager::class.java)
                            cm.setPrimaryClip(ClipData.newPlainText("DashDeck report", report()))
                            Toast.makeText(ctx, "Report copied. Paste it to Claude.", Toast.LENGTH_SHORT).show()
                        }) { Text("Copy report") }
                        TextButton(onClick = { log.clear() }) { Text("Clear") }
                    }
                    if (log.isEmpty()) Text("Nothing yet.", color = Muted, fontSize = 13.sp)
                    log.take(60).forEach {
                        Text(it, fontSize = 12.sp, fontFamily = FontFamily.Monospace, color = Color(0xFFCFD5DB))
                    }
                }
            }
        }

        // Right column: the test itself.
        Column(
            Modifier.weight(1.15f).fillMaxHeight().verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text("1 · Layout", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LAYOUTS.forEach { l ->
                    FilterChip(
                        selected = l.id == layoutId,
                        onClick = { layoutId = l.id; Deck.setLayout(ctx, l.id) },
                        label = { Text(l.name) },
                        leadingIcon = { LayoutThumb(l, Modifier.size(width = 32.dp, height = 20.dp)) },
                    )
                }
            }

            Text("2 · App in each slot", fontWeight = FontWeight.SemiBold)
            (0 until layout.count).forEach { i ->
                SlotPicker(i, slots[i], apps, labels) { pkg ->
                    slots[i] = pkg
                    Deck.setSlot(ctx, i, pkg)
                }
            }

            Text("3 · Method", fontWeight = FontWeight.SemiBold)
            Strategy.entries.forEach { s ->
                val sel = s == strategy
                Column(
                    Modifier.fillMaxWidth()
                        .background(if (sel) Color(0xFF1E2A47) else Color(0xFF1B1F23), RoundedCornerShape(10.dp))
                        .padding(10.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(s.label, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f))
                        Switch(checked = sel, onCheckedChange = {
                            strategy = s; Deck.setStrategy(ctx, s)
                        })
                    }
                    Text(s.help, fontSize = 12.sp, color = Muted)
                }
            }

            OptionRow("Restart each app's task (clears its screen, but moves an already-open app)", clearTask) { clearTask = it; Deck.setClearTask(ctx, it) }
            OptionRow("Keep screen on (never sleep while DashDeck or its ◫ button is showing)", keepOn) {
                keepOn = it
                Deck.setKeepScreenOn(ctx, it)
                activity.applyKeepScreenOn()
                ControlService.refreshKeepScreenOn(ctx)
            }
            OptionRow("Stagger launches by 700 ms (needs overlay permission)", stagger) { stagger = it; Deck.setStagger(ctx, it) }

            Button(
                onClick = {
                    WindowLauncher.run(
                        activity, layout, Deck.ratio(ctx, layout), slots.toList(), strategy, clearTask,
                        if (stagger) 700L else 0L, ::addLog,
                    )
                    // Floating controls let you close, swap and resize tiles without coming back here.
                    ControlService.start(ctx)
                },
                modifier = Modifier.fillMaxWidth().height(56.dp),
            ) { Text("Run test", fontSize = 18.sp) }

            Text("Floating controls", fontWeight = FontWeight.SemiBold)
            Text(
                "A small ◫ button stays on top of the tiled apps. Tap it to close a tile, swap the app in one tile, " +
                    "move the main split by 5%, change layout or re-tile everything. Needs \"Overlay permission\". " +
                    "It starts by itself with Run test.",
                fontSize = 12.sp, color = Muted,
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = {
                    if (Settings.canDrawOverlays(ctx)) {
                        ControlService.start(ctx)
                    } else {
                        Toast.makeText(ctx, "Allow DashDeck to display over other apps first.", Toast.LENGTH_LONG).show()
                        open(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${ctx.packageName}")))
                    }
                }) { Text("Show floating controls") }
                OutlinedButton(onClick = { ControlService.stop(ctx) }) { Text("Hide them") }
            }

            Text("4 · What did you see?", fontWeight = FontWeight.SemiBold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(
                    "Tiles in the right places",
                    "Wrong size or position",
                    "Floating pop-up windows",
                    "Only one app, full screen",
                    "Native split, 2 apps",
                    "Nothing happened",
                ).forEach { r ->
                    OutlinedButton(onClick = { addLog("RESULT: $r") }) { Text(r, fontSize = 13.sp) }
                }
            }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SlotPicker(
    index: Int,
    pkg: String,
    apps: List<AppEntry>,
    labels: Map<String, String>,
    onPick: (String) -> Unit,
) {
    var open by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text("Slot ${index + 1}", color = Muted, modifier = Modifier.width(56.dp))
            Text(labels[pkg] ?: pkg.ifEmpty { "Choose an app" }, modifier = Modifier.weight(1f))
            Text("▾")
        }
        DropdownMenu(expanded = open, onDismissRequest = { open = false }) {
            apps.forEach { a ->
                DropdownMenuItem(text = { Text(a.label) }, onClick = { onPick(a.pkg); open = false })
            }
        }
    }
}

@Composable
private fun OptionRow(text: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
        Text(text, fontSize = 14.sp, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
    HorizontalDivider(color = Color(0xFF2B3035))
}

@Composable
private fun LayoutThumb(l: SpikeLayout, modifier: Modifier) {
    Canvas(modifier) {
        val g = 1.5f
        l.fracs(l.defaultRatio).forEachIndexed { i, f ->
            drawRect(
                color = if (i == 0) Blue else Muted,
                topLeft = Offset(f.l * size.width + g, f.t * size.height + g),
                size = Size((f.r - f.l) * size.width - 2 * g, (f.b - f.t) * size.height - 2 * g),
            )
        }
    }
}
