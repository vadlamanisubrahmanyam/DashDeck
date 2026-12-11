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
6. Tap **Copy report** and paste it to Claude. That decides how the real app is built.

Notes: the restart option clears the app's current screen (e.g. an active Maps route). Swipe the test
apps away between runs for clean results.

## Build details

Kotlin + Jetpack Compose, minSdk 31, built by GitHub Actions (`.github/workflows/build.yml`) on every
push to `main`. Release signing uses the committed self-signed keystore `app/release.keystore`
(alias `dashdeck`, password inlined in `app/build.gradle.kts`, as in the other personal apps).
