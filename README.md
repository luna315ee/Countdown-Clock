# Countdown Clock Android

Native Android countdown app with a resizable home-screen widget. It stores one event locally and works offline after installation.

## Features
- Set an event title, date, and time.
- Live days, hours, minutes, and seconds countdown while the app is open.
- Resizable home-screen widget showing event name and remaining days, hours, and minutes.
- Tap the widget to open the app.
- Saves the event locally on the device.

## Build the APK with GitHub Actions
The repository includes an automated cloud build workflow.

1. Open the **Actions** tab.
2. Select **Build Countdown Clock APK**.
3. Open the latest successful run.
4. Under **Artifacts**, download **CountdownClock-debug-apk**.
5. Extract the artifact ZIP to get `app-debug.apk`.
6. Transfer the APK to your Android device and install it.

No Android Studio, Java, Gradle, Linux, or Android SDK is required on your Chromebook.

## Add the widget
1. Open Countdown Clock, enter an event title, and choose the date/time.
2. Tap **Save countdown**.
3. Long-press an empty area on your Android home screen.
4. Open **Widgets**, find **Countdown Clock**, and add/resize it.

## Notes
- The app countdown updates every second while the activity is open.
- Android may delay home-screen widget refreshes to conserve battery; it is scheduled for roughly once per minute while active.
- This is a debug APK for testing, not a Play Store release-signed package.
