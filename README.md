# Countdown Clock Android — Version 5.0

A native Android countdown app with a One UI-inspired layout, multiple countdowns, personal widget photos, quick countdown presets, sharing, themes, progress, search, favorites, and sorting.

## Version 5 features
- Refined rounded-button UI and One UI-inspired spacing and colors.
- Quick-add countdowns: 1 hour, tomorrow, 7 days, and 30 days.
- Share countdown details using Android's share sheet.
- One UI light theme default, plus Midnight, AMOLED, Ocean, Sunset, Forest, Light, and custom colors.
- Per-countdown widget photo, selection, and photo removal.
- Multiple countdowns, search, favorites, sorting, editing, and progress bars.
- Existing V4 countdown records remain stored locally.

## Build
GitHub Actions → **Build Countdown Clock APK** → latest run → artifact **CountdownClock-v5-debug-apk**. Extract the ZIP to find app-debug.apk.

## Notes
- Widget updates are scheduled about once per minute; Android may delay them to conserve battery.
- Debug APKs may use different signing certificates. Replacing older versions may require uninstalling first, which clears local app data.
