package com.subbu.dashdeck

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings

data class AppEntry(val label: String, val pkg: String)

/** Apps likely to be wanted in the car, in order of preference. */
private val PREFERRED = listOf(
    "com.google.android.apps.maps",
    "com.waze",
    "com.spotify.music",
    "com.google.android.apps.youtube.music",
    "com.samsung.android.calendar",
    "com.google.android.calendar",
    "com.samsung.android.dialer",
    "com.google.android.dialer",
    "com.sec.android.app.clockpackage",
    "com.android.chrome",
)

fun loadApps(ctx: Context): List<AppEntry> {
    val pm = ctx.packageManager
    val i = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
    @Suppress("DEPRECATION")
    return pm.queryIntentActivities(i, 0)
        .map { AppEntry(it.loadLabel(pm).toString(), it.activityInfo.packageName) }
        .filter { it.pkg != ctx.packageName }
        .distinctBy { it.pkg }
        .sortedBy { it.label.lowercase() }
}

fun defaultSlots(apps: List<AppEntry>): List<String> {
    val installed = apps.map { it.pkg }.toSet()
    val picks = PREFERRED.filter { it in installed }.toMutableList()
    for (a in apps) if (picks.size < 4 && a.pkg !in picks) picks += a.pkg
    while (picks.size < 4) picks += picks.firstOrNull() ?: ""
    return picks.take(4)
}

/** One UI version from Samsung's SEM_PLATFORM_INT (e.g. 130000 -> 4.0), or null elsewhere. */
private fun oneUiVersion(): String? = try {
    val v = Build.VERSION::class.java.getDeclaredField("SEM_PLATFORM_INT").getInt(null) - 90000
    "${v / 10000}.${(v % 10000) / 100}"
} catch (_: Throwable) {
    null
}

private fun global(ctx: Context, key: String): String =
    try {
        Settings.Global.getString(ctx.contentResolver, key) ?: "not set"
    } catch (t: Throwable) {
        "unreadable"
    }

fun deviceReport(activity: Activity): List<Pair<String, String>> {
    val pm = activity.packageManager
    val area = WindowLauncher.usableArea(activity)
    val dm = activity.resources.displayMetrics
    val full = activity.windowManager.maximumWindowMetrics.bounds
    return listOf(
        "Device" to "${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE})",
        "Android" to "${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
        "One UI" to (oneUiVersion() ?: "not Samsung / unknown"),
        "Screen" to "${full.width()} x ${full.height()} px · ${(full.width() / dm.density).toInt()} x ${(full.height() / dm.density).toInt()} dp",
        "Usable area" to "${area.width()} x ${area.height()} px",
        "Freeform feature" to pm.hasSystemFeature(PackageManager.FEATURE_FREEFORM_WINDOW_MANAGEMENT).toString(),
        "Developer options" to global(activity, Settings.Global.DEVELOPMENT_SETTINGS_ENABLED),
        "enable_freeform_support" to global(activity, "enable_freeform_support"),
        "force_resizable_activities" to global(activity, "force_resizable_activities"),
        "Overlay permission" to Settings.canDrawOverlays(activity).toString(),
        "DashDeck in multi-window" to activity.isInMultiWindowMode.toString(),
    )
}
