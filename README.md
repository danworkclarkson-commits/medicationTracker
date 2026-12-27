# Medication Tracker

An Android app and home screen widget for taking exactly one pill a day.

![The widget before and after tapping](docs/widget.png)

<img src="docs/app-taken.png" width="300" alt="Calendar with a tick and time on each day a pill was taken">

<img src="docs/reminder.png" width="300" alt="Reminder notification with a button to record the pill">

- **Widget:** tap it when you take your pill. It records the time and shows a tick until midnight.
- **Calendar:** each day you took it has a tick and the time. Missed days have a red ring.
- **One a day:** the database allows one entry per day, so extra taps are ignored and keep the original time. Once today is ticked, tapping the widget only opens the app.
- **Reminder:** choose a time in the app and turn it on. You get one notification, and only if that day's pill isn't recorded. Its button records the pill.
- **Corrections:** tap any past day, or today, to add a pill, change its time or remove a tick.

## Install

Needs Android 8 or later.

1. On your phone, download `medication-tracker.apk` from the [latest release](../../releases/latest).
2. Open it. Android will ask you to allow installs from your browser the first time.
   Play Protect may offer to scan the app because it hasn't seen it before. Choose **Scan app**; this needs an internet connection.
3. Touch and hold the home screen, choose **Widgets**, then **Medication Tracker**, and drag it into place.

## Good to know

- A day runs from midnight to midnight, local time. A pill at 23:50 and another at 00:10 count as two different days, so check the "Last" time shown on the widget.
- The history is stored on the phone only. The app has no internet permission. Uninstalling it deletes the history.
- It records what you tap, not what you swallow. If you forget to tap, it will say the pill is still due.
- The reminder appears once a day and can be swiped away.

## Build

Open the folder in Android Studio, or run `./gradlew assembleRelease` with JDK 17 and the Android SDK.

GitHub Actions tests every push, including tapping the widget on an emulator. Creating a release on GitHub with a tag such as `v1.0.1` builds the APK and attaches it after a few minutes; raise `versionCode` and `versionName` in `app/build.gradle.kts` first.

The signing key in `app/signing.keystore` is public so that anyone's build can update another in place. Install APKs only from a source you trust, and use a private key if you ever publish to an app store.
