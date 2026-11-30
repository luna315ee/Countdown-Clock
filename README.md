# Countdown Clock Android — Version 4.0

A native Android countdown app with a One UI-inspired design, multiple events, per-event widget photos, themes, progress, search, and favorites.

## Version 4
- One UI-inspired layout with larger headings, rounded cards, and clearer actions.
- One UI light theme selected by default, plus Midnight, AMOLED, Ocean, Sunset, Forest, Light, and custom colors.
- Add a personal photo to each countdown's home-screen widget.
- The Android document picker is used for photos; no broad storage permission is requested.
- Widget photos are cropped to a wide 16:9 card with a dark text-readability overlay.
- Multiple countdowns, favorites, event search, sorting, progress bars, and event editing.
- Choose which countdown and matching photo appear on the home-screen widget.
- Existing V2/V3 event records are retained in the same local app data.

## Use a widget photo
1. Open a countdown card and tap **Add widget photo**.
2. Pick a picture from your device.
3. Tap **Widget** on that countdown to select it.
4. The home-screen widget displays the event's photo behind the countdown.

## Build
Open **Actions** → **Build Countdown Clock APK** → latest successful run → download artifact **CountdownClock-v4-debug-apk**. Extract the ZIP to find app-debug.apk.

## Notes
- The widget is scheduled to refresh around once per minute; Android may delay updates to conserve battery.
- Debug builds can use different signing certificates. If Android won't install V4 over an older debug build, uninstall the old build first; uninstalling can erase local app data.
- This is a debug APK for testing, not a Play Store release-signed package.
