# Countdown Clock Android — Version 3.0

A native Android countdown app with multiple saved events, favorites, custom themes, event progress, search, sorting, and a matching home-screen widget.

## Version 3 features
- Save multiple countdown events.
- Mark events as favorites; favorites appear first.
- Six theme presets: Midnight, AMOLED, Ocean, Sunset, Forest, and Light.
- Create a custom theme with your own accent and background hex colors.
- The home-screen widget automatically matches the selected theme colors.
- Edit an event's name, date, and time.
- Search saved countdowns by event name.
- Filter to favorites and sort by soonest or newest.
- Progress bar for each event showing elapsed time.
- Choose which event appears on the home-screen widget.
- Live days, hours, minutes, and seconds while the app is open.
- Saves locally and works offline.
- Imports version 1/2 saved countdowns when app data is already on the device.

## Build the APK with GitHub Actions
1. Open the **Actions** tab.
2. Select **Build Countdown Clock APK**.
3. Open the latest successful run.
4. Under **Artifacts**, download **CountdownClock-v3-debug-apk**.
5. Extract the artifact ZIP to get `app-debug.apk`.
6. Transfer the APK to your Android device and install it.

No Android Studio, Java, Gradle, Linux, or Android SDK is required on your Chromebook.

## Use the app
1. Tap **Add countdown**, enter an event name, then choose its date and time.
2. Tap the star to favorite an event.
3. Use **Edit** to change an event name, date, or time.
4. Use **Theme** to select a preset or enter your own accent/background colors such as `#8B7CFF` and `#111322`.
5. Search countdowns by name, filter favorites, or switch the sort order.
6. Use **Widget** to choose which event the home-screen widget displays.
7. Long-press an empty area on the Android home screen, open **Widgets**, and add or resize **Countdown Clock**.

## Notes
- The app countdowns update once per second while the app is open.
- The progress bar shows elapsed time from the event's creation date toward its target date.
- The home-screen widget is scheduled to refresh about once per minute; Android may delay updates to conserve battery.
- The build produces a debug APK for testing, not a Play Store release-signed package.
