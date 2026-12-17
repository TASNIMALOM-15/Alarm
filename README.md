# ⏰ Jhotpot Alarm

Stop creating 10 alarms one by one. Pick a start time, an end time and an interval, and you are done.

> Example: 8:00 to 8:30, every minute = **31 alarms** in one go.

## Features
- **Range alarms:** a whole range in one card; turn it on, off or edit it together
- **Dismiss the rest:** once you are up, silence the remaining alarms in the range with one tap
- Weekday repeat, labels, custom sound, vibration
- Snooze on/off, with adjustable duration while ringing
- Delete after ringing (one-time alarms)
- Long-press to select and delete several alarms
- Tap or swipe to dismiss, custom wallpaper
- Timer, stopwatch and world clock

## Build the APK
1. Upload everything in this folder (including the hidden `.github` folder) to the root of a GitHub repository.
2. Open **Actions → Build APK** (it also runs on every push, except Markdown-only changes).
3. Download `JhotpotAlarm-apk` from **Artifacts**, unzip it and install.

Builds are cached, so later runs should be faster than the first one.

This is a debug APK. The signing key can differ between builds, so you may need to uninstall the old app first (this deletes your alarms).

## Make alarms ring on time
From the `⋯` menu:
1. Allow unrestricted battery
2. Allow full-screen alarms
3. Enable **Autostart** in app settings, if your phone has it

Keep notifications allowed. Some battery savers can still stop apps, so test on your own phone before relying on it.

## Tech
Kotlin with Android Views (UI written in code), no third-party libraries. Android 8.0+ (API 26).
`AlarmManager.setAlarmClock()` with a foreground service.

| File | Purpose |
|---|---|
| `Store.kt` | Alarm data and scheduling |
| `Ring.kt` | Receiver and ringing service |
| `RingActivity.kt` | Ringing screen |
| `MainActivity.kt` | Alarm list and editor |
| `Tabs.kt` | Timer, stopwatch, world clock |
| `Ui.kt` | Shared design components |

## Roadmap
- [ ] Folders (work, exams and so on)
- [ ] Alarms on a specific date
- [ ] Sleep tracking
- [ ] Dismiss with a math problem or QR code
