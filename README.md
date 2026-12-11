# DashDeck Spike

**Developed by Subrahmanyam**

A small test app for the Samsung Galaxy Tab (Android 12, One UI 4). It answers one question before
the real DashDeck car app is built: **can an app place other apps on screen side by side, stacked,
or in a 3- or 4-tile grid?**

Product brief and wireframes: https://claude.ai/artifact/2A6xWrZRQEj5SzTfx5hxGJ

## What it tests

| Method | What it does |
|---|---|
| Freeform: launch bounds | Opens each slot's app at an exact rectangle (`ActivityOptions.setLaunchBounds`). Needs freeform windows on. |
| Freeform: bounds + windowing mode | Same, plus asks for freeform mode by reflection (as the Taskbar app does). Android may block it; the log says so. |
| Native split: slot 1 beside DashDeck | `FLAG_ACTIVITY_LAUNCH_ADJACENT`: One UI's own 2-app split. |
| Native split: slot 1 + slot 2 | Opens slot 1, then slot 2 adjacent to it. |

Layouts: 50/50, 70/30, stacked, map + 2 stacked, three columns, 2 × 2.

## Floating controls (no need to go back to the main screen)

After **Run test**, a small blue **◫** button floats over the tiled apps (drag it up or down).
Tap it for a panel:

- **Layout:** switch between 50/50, 70/30, Stack, 1+2, 3 col and 2x2. Every tile is placed again.
- **Main split ◀ 5% / 5% ▶:** moves the main divider (25% to 80%) and re-tiles.
- **Each tile:** **Swap** picks a different app for just that tile. **Front** brings that tile's app back
  to its place. **✕** closes the tile.
- **Re-tile all**, **Open DashDeck**, **Hide**, **Stop floating controls**.

About **✕ close:** Android doesn't let one app close another app's window. DashDeck covers the tile
with its own *empty tile*, which has **+ Add app** to fill it again. The closed app stays in Recents.
In freeform mode, each window's own title bar also has One UI's close button.

## Screen always on

On by default, so the tablet never sleeps while you drive. It works while DashDeck's main screen,
an empty tile, or the floating **◫** button is showing. Because the ◫ button sits above the tiled
apps, the screen stays awake whatever apps are in the tiles. Turn it on or off with the *Screen always on*
switch at the top of the main screen or the *Screen always on* button in the floating panel. If you stop the
floating controls and leave DashDeck, the tablet's normal sleep timeout applies again.

The floating controls need **Overlay permission** ("Display over other apps"). A notification shows
while they are on; its **Stop** button turns them off.

The left side of the app shows what the tablet reports: One UI version, whether the freeform
feature and settings are on, screen size and the overlay permission.

## Getting the APK

1. Open **GitHub Desktop** → File → Add local repository → choose `D:\SubbuCode\MobileApps\DashDeck`.
2. Click **Publish repository** (keep it private if you like).
3. On github.com open the repo → **Actions** → the latest "Build signed APK" run (about 5 minutes).
4. Download **dashdeck-spike-apk** under Artifacts, unzip, copy the APK to the tablet and install it.

## How to run the test (about 10 minutes)

1. Open **DashDeck Spike** with the tablet in landscape.
2. **First pass, no setup:** pick *Side by side 50/50*, method *Native split: slot 1 beside DashDeck*, tap
   **Run test**. Then tap the button under "What did you see?" that matches. Repeat with *slot 1 + slot 2*.
3. Try *Map + 2 stacked* with *Freeform: launch bounds*. Without setup this will most likely give a
   single full-screen app. Record that too.
4. **Turn on freeform:** use the buttons in the app: About tablet → Software information → tap
   *Build number* 7 times; Developer options → turn on **Enable freeform windows** and
   **Force activities to be resizable**; restart the tablet.
5. Run *Map + 2 stacked* and *2 × 2 grid* with both freeform methods. Try again with
   **Stagger launches** on (allow *Overlay permission* first) and with **Restart each app's task** on.
   Record each result.
6. Use the **◫** floating button to swap one tile, close one, and nudge the split. Note whether
   apps that are already open move to their new place (if not, try again with **Restart each app's task** on).
7. Tap **Copy report** and paste it to Claude. That decides how the real app is built.

Notes: the restart option clears the app's current screen (e.g. an active Maps route). Swipe the test
apps away between runs for clean results.

## Build details

Kotlin + Jetpack Compose, minSdk 31, built by GitHub Actions (`.github/workflows/build.yml`) on every
push to `main`. Release signing uses the committed self-signed keystore `app/release.keystore`
(alias `dashdeck`, password inlined in `app/build.gradle.kts`, as in the other personal apps).
