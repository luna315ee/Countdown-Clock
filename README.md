# Countdown Clock Android (native starter project)

A small native Android app with a countdown display and a resizable home-screen widget.

## Build/install
1. Install Android Studio on a computer.
2. Open this folder (`CountdownClockAndroid`) in Android Studio.
3. Let Gradle sync. Ensure Android SDK Platform 35 is installed.
4. Choose Build > Build APK(s), then install the APK on your Android device.

## Use the widget
1. Open Countdown Clock and choose event date/time.
2. Enter an event title and tap Save countdown.
3. On Android home screen, long-press an empty area > Widgets > Countdown Clock.
4. Add and resize the widget.

## Notes
- Countdown screen refreshes every second while the app is open.
- Home widget refreshes about once per minute when Android allows; Doze/battery restrictions may delay refresh.
- This first version stores one countdown locally and works offline.
- Widget shows days/hours/minutes (seconds are shown in the app).
