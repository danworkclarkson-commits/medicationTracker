# Medication Tracker

An Android app and home screen widget for taking exactly one pill a day.

![The widget before and after tapping](docs/widget.png)

<img src="docs/app-taken.png" width="300" alt="Calendar with a tick and time on each day a pill was taken">

- **Widget:** tap it when you take your pill. It records the time and shows a tick until midnight.
- **Calendar:** each day you took it has a tick and the time. Missed days have a red ring.
- **One a day:** the database allows one entry per day, so extra taps are ignored and keep the original time. Once today is ticked, tapping the widget only opens the app.
- **Corrections:** tap any past day, or today, to add a pill, change its time or remove a tick.

## Install

Needs Android 8 or later.

1. On your phone, download `medication-tracker.apk` from the [latest release](../../releases/latest).
2. Open it. Android will ask you to allow installs from your browser the first time.
3. Touch and hold the home screen, choose **Widgets**, then **Medication Tracker**, and drag it into place.

## Good to know

- A day runs from midnight to midnight, local time. A pill at 23:50 and another at 00:10 count as two different days, so check the "Last" time shown on the widget.
- The history is stored on the phone only. The app has no internet permission. Uninstalling it deletes the history.
- It records what you tap; it does not send reminders.

## Build

Open the folder in Android Studio, or run `./gradlew assembleDebug` with JDK 17 and the Android SDK.

GitHub Actions tests every push, including tapping the widget on an emulator. Creating a release on GitHub with a tag such as `v1.0.1` builds the APK and attaches it after a few minutes; raise `versionCode` and `versionName` in `app/build.gradle.kts` first.

The signing key in `app/debug.keystore` is public so that anyone's build can update another in place. Install APKs only from a source you trust, and use a private key if you ever publish to an app store.
