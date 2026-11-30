# Countdown Clock Android — Version 2.0

A native Android countdown app with multiple saved events, favorites, local storage, and a selectable home-screen widget.

## Version 2 features
- Save multiple countdown events.
- Mark countdowns as favorites; favorites appear first.
- Edit an event's date and time.
- Delete countdowns you no longer need.
- Choose which saved countdown appears on the home-screen widget.
- Live days, hours, minutes, and seconds while the app is open.
- Resizable home-screen widget with days, hours, and minutes.
- Saves locally and works offline.
- Version 1's saved single countdown is imported automatically the first time version 2 opens.

## Build the APK with GitHub Actions
1. Open the **Actions** tab.
2. Select **Build Countdown Clock APK**.
3. Open the latest successful run.
4. Under **Artifacts**, download **CountdownClock-debug-apk**.
5. Extract the artifact ZIP to get `app-debug.apk`.
6. Transfer the APK to your Android device and install it.

No Android Studio, Java, Gradle, Linux, or Android SDK is required on your Chromebook.

## Use the app
1. Tap **Add countdown**, enter an event name, then choose its date and time.
2. Tap the star to mark or unmark a favorite.
3. Use **Edit date** to change a saved event.
4. Use **Show on widget** to select which event the home-screen widget displays.
5. Long-press an empty area on the Android home screen, open **Widgets**, and add or resize **Countdown Clock**.

## Notes
- The app countdowns update once per second while the app is open.
- The home-screen widget is scheduled to refresh about once per minute; Android may delay updates to conserve battery.
- The build produces a debug APK for testing, not a Play Store release-signed package.
