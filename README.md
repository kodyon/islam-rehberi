# İslam Rehberi 1.4.0

- Kotlin native Android application; minSdk 28, targetSdk 35, JDK 17.
- Updated animated/typewriter welcome sequence with large, high-contrast text.
- Home screen now places the next-prayer countdown before the daily prayer list.
- Removed the manual prayer refresh and permission-check buttons and removed the location explainer card.
- Added a separate holy-days calendar tab.
- Dua entries now expand when tapped.
- Added Turkish speech read-out, voice commands for main sections, nearest-mosque search through OpenStreetMap data, and walking navigation handoff to Google Maps.
- Current weather is retrieved from Open-Meteo when the home page opens.
- Prayer times continue to be fetched from AlAdhan based on the last known device location.

## Important limitations

- The welcome screen uses an original text animation. No third-party ilahi recording is bundled; add only audio that you own or are licensed to use.
- Google Play Protect warnings cannot responsibly be bypassed or hidden. For distribution, sign with a stable private release key and use Google Play's testing/review process. A debug APK may still show an unfamiliar-developer warning.
- Nearest-mosque lookup uses OpenStreetMap/Overpass coverage and availability. Walking turn-by-turn voice guidance is handed off to Google Maps; it is not generated independently inside this app.
- Holy-day dates require verification against the official religious calendar. A precise kandil/bayram/Ramadan seconds countdown and persistent notification countdown service are not yet implemented in this source revision.
- Runtime permissions are requested by Android when the related feature needs them. The user remains in control of granting or denying access.

## Build

`gradle assembleDebug`

Output: `app/build/outputs/apk/debug/app-debug.apk`
