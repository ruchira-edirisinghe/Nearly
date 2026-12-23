<div align="center">

<img src="docs/art/hero.jpg" alt="Nearly: sleep through the ride, wake up before your stop" width="100%">

<img src="docs/art/icon.png" alt="Nearly app icon" width="96">

# Nearly

**A location alarm for Android. Pin your stop, fall asleep, wake up before you get there.**

[![Download APK](https://img.shields.io/github/v/release/ruchira-edirisinghe/Nearly?label=Download%20APK&logo=android&color=1F5EFF&style=for-the-badge)](https://github.com/ruchira-edirisinghe/Nearly/releases/latest)

![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3DDC84?logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)
![OpenStreetMap](https://img.shields.io/badge/Maps-OpenStreetMap-7EBC6F?logo=openstreetmap&logoColor=white)
![No accounts](https://img.shields.io/badge/accounts-none-FF5268)
[![License: MIT](https://img.shields.io/badge/license-MIT-8E6CFF)](LICENSE)

</div>

---

## 🚆 The 5:15 to Mirigama

You get on at Colombo Fort. The carriage is warm, the rails go *ka-thunk, ka-thunk*, and your eyes start to close.

A normal alarm can't help here. Will the ride take 1 h 10 or 1 h 40? That depends on signals, crossings and how long the train waits at Ragama. Set it too early and you're awake for half an hour. Set it too late and you're in Polgahawela.

**Nearly doesn't care about the clock. It watches the map.** Tell it where you're getting off, and it rings when you're about **2 km out**, whether that's in 50 minutes or 2 hours. No guessing, no peeking at the window every few stops, no accidental trip to the end of the line.

It works just as well on the bus home, a long taxi ride, a cycle tour, or a walk through a city you don't know.

---

## ✨ How it works

<img src="docs/art/how-it-works.jpg" alt="1. Pin your stop. 2. Lock your phone and sleep. 3. Wake before you arrive." width="100%">

1. **Pin your stop.** Search for a place (stations come first), drop a pin anywhere on the map, paste coordinates, or share a location from another maps app.
2. **Pick when to wake.** Inside a radius (300 m to 10 km), or a set number of minutes (2 to 30) before you arrive.
3. **Lock your phone and sleep.** Nearly tracks you in the background with a small notification showing the distance left.
4. **Wake up.** A full-screen alarm lights up the lock screen, rings even on silent, and won't stop until you swipe up. Need a few more minutes? Snooze it 500 m closer.

---

## 🛤️ However you travel

<img src="docs/art/travel-modes.jpg" alt="Train, bus, car, motorbike, bicycle and walk" width="100%">

Each mode has its own sense of speed, so estimates and tracking fit the way you move.

| Mode | Typical speed | Top speed used for safety | Travel time comes from |
| --- | --- | --- | --- |
| 🚆 Train | 40 km/h | 100 km/h | Your past trips, then a typical speed |
| 🚌 Bus | 25 km/h | 80 km/h | Your past trips, then the road route × 1.6 for stops |
| 🚗 Car | 40 km/h | 120 km/h | Your past trips, then the road route |
| 🏍️ Motorbike | 35 km/h | 100 km/h | Your past trips, then the road route × 0.9 |
| 🚲 Bicycle | 14 km/h | 35 km/h | Your past trips, then the cycling route |
| 🚶 Walk | 4.8 km/h | 8 km/h | Your past trips, then the walking route |

The more you ride, the better it gets: once you've done a trip a few times, Nearly uses the median of your own times instead of a guess.

---

## 📱 A look inside

<img src="docs/screenshots/opening.jpg" alt="Opening animation: the icon pulses, radius rings ripple out, and the Nearly wordmark writes itself in" width="100%">
<p align="center"><sub>The opening: the icon pulses, radius rings ripple out, and <b>Nearly</b> writes itself in over the stars.</sub></p>

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/25-welcome-dark.png" width="200"><br><sub><b>Welcome</b>, the first time you open it</sub></td>
    <td align="center"><img src="docs/screenshots/26-welcome-name-dark.png" width="200"><br><sub><b>Your name</b>, if you like</sub></td>
    <td align="center"><img src="docs/screenshots/27-welcome-travel-dark.png" width="200"><br><sub><b>How you travel</b>, and how early to wake you</sub></td>
    <td align="center"><img src="docs/screenshots/28-welcome-permissions-dark.png" width="200"><br><sub><b>Permissions</b>, so the alarm really rings</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/10-plan-light.png" width="200"><br><sub><b>Plan</b>, pin your stop on the map</sub></td>
    <td align="center"><img src="docs/screenshots/09-live-map-light.png" width="200"><br><sub><b>Live map</b>, you, your stop and the line</sub></td>
    <td align="center"><img src="docs/screenshots/09-live-map-dark.png" width="200"><br><sub><b>Night map</b>, easy on sleepy eyes</sub></td>
    <td align="center"><img src="docs/screenshots/10-plan-dark.png" width="200"><br><sub><b>Plan</b> at night</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/01-home-dark.png" width="200"><br><sub><b>Home</b>, saved places and recent trips</sub></td>
    <td align="center"><img src="docs/screenshots/03-live-trip-dark.png" width="200"><br><sub><b>Live trip</b>, distance, ETA and speed</sub></td>
    <td align="center"><img src="docs/screenshots/04-alarm-dark.png" width="200"><br><sub><b>Alarm</b>, swipe up when you're awake</sub></td>
    <td align="center"><img src="docs/screenshots/06-stats-dark.png" width="200"><br><sub><b>Stats</b>, your week on the move</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/02-home-live-trip-light.png" width="200"><br><sub><b>Home</b> during a trip</sub></td>
    <td align="center"><img src="docs/screenshots/05-trips-light.png" width="200"><br><sub><b>Trips</b>, every ride with "Go again"</sub></td>
    <td align="center"><img src="docs/screenshots/07-settings-light.png" width="200"><br><sub><b>Settings</b>, defaults, alarm and theme</sub></td>
    <td align="center"><img src="docs/screenshots/08-permissions-light.png" width="200"><br><sub><b>Setup</b>, so the alarm really rings</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/11-home-empty-dark.png" width="200"><br><sub><b>First run</b>, illustrated empty states</sub></td>
    <td align="center"><img src="docs/screenshots/12-trips-empty-light.png" width="200"><br><sub><b>Trips</b> before your first ride</sub></td>
    <td align="center"><img src="docs/screenshots/13-stats-empty-dark.png" width="200"><br><sub><b>Stats</b> waiting to wake up</sub></td>
    <td align="center"><img src="docs/screenshots/05-trips-dark.png" width="200"><br><sub><b>Trips</b> at night</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/14-home-usual-light.png" width="200"><br><sub><b>Your usual</b>, one tap to the trip you take at this hour</sub></td>
    <td align="center"><img src="docs/screenshots/15-place-editor-dark.png" width="200"><br><sub><b>Saved places</b> with a name, emoji and wake distance</sub></td>
    <td align="center"><img src="docs/screenshots/19-update-light.png" width="200"><br><sub><b>Updates</b> found and installed from the app</sub></td>
    <td align="center"><img src="docs/screenshots/03-live-trip-light.png" width="200"><br><sub><b>Share ETA</b> and <b>End trip</b> always in reach</sub></td>
  </tr>
  <tr>
    <td align="center"><img src="docs/screenshots/20-alarms-light.png" width="200"><br><sub><b>Alarm clock</b> for set times, once or on chosen days</sub></td>
    <td align="center"><img src="docs/screenshots/21-alarm-editor-dark.png" width="200"><br><sub><b>New alarm</b>: time dial, repeat days, label</sub></td>
    <td align="center"><img src="docs/screenshots/22-clock-alarm-dark.png" width="200"><br><sub><b>Ringing</b>, with snooze and swipe to stop</sub></td>
    <td align="center"><img src="docs/screenshots/24-about-light.png" width="200"><br><sub><b>About</b>, credits and licence</sub></td>
  </tr>
</table>

<table>
  <tr>
    <td align="center" width="50%"><img src="docs/screenshots/17-notification-light.png" width="100%"><br><sub><b>Trip notification</b>: your train riding the line to your stop</sub></td>
    <td align="center" width="50%"><img src="docs/screenshots/18-widget-light.png" width="100%"><br><sub><b>Widget</b> in three sizes: live trip, or where to next</sub></td>
  </tr>
</table>

<details>
<summary>All screens, light and dark</summary>
<br>
<img src="docs/screenshots/all-screens.jpg" alt="Every Nearly screen in light and dark" width="100%">
</details>

---

## 🧳 Everything it packs

<table>
<tr><td width="50%" valign="top">

### ⏰ An alarm that actually wakes you
- Full-screen over the lock screen, even when the phone is asleep
- Plays on the **alarm** audio stream, so it rings even with the phone on silent
- Gentle start that ramps up over about 30 s, plus strong vibration
- **Swipe up to dismiss**, so a sleepy tap can't switch it off
- **Snooze by distance**: rings again 500 m closer, or after 3 minutes if the train is sitting at a station
- An **early heads-up** notification further out (5 km by default)
- **Says your stop out loud**: "Wake up. Mirigama is 2 kilometres away"
- Optional **torch flash** for noisy carriages and deep sleepers
- Pick your own ringtone, or test the alarm from Settings

</td><td width="50%" valign="top">

### 🗺️ Maps without a bill
- Free **OpenStreetMap** maps with detailed coverage across Sri Lanka, plus a navy **night map**
- **Railway lines and stations** drawn on the map for train trips
- Place search with railway stations highlighted
- Tap or long-press anywhere to move the pin
- Paste coordinates in almost any format, or a map link
- **Share to Nearly** or **Open with Nearly** from other map apps, including Google Maps short links
- Live map follows you and your stop, with a Recenter button

</td></tr>
<tr><td valign="top">

### 🛰️ Tracking you can trust
- Keeps watching with the screen off in a foreground service
- If GPS drops in a tunnel or dead zone, it **keeps estimating** and rings if you might have passed your stop
- Warns you when the alarm volume is off or the battery is low
- Walks you through battery and autostart settings on Xiaomi, Samsung, Oppo, Vivo and others

</td><td valign="top">

### 🔋 Easy on the battery
- Checks rarely while you're far away, then every few seconds near your stop
- Timing is based on the fastest you could be moving, so it never checks too late
- Optional battery saver mode for very long trips

</td></tr>
<tr><td valign="top">

### 📊 Your trips, remembered
- Trip log with time, distance, average speed and when the alarm rang
- Time on the move, arrival rate and longest trip
- Last 7 days chart and a breakdown by travel mode
- Typical journey time for each saved place

</td><td valign="top">

### 🧩 Little things
- Saved places with an **emoji**, their own travel mode and wake distance, and one-tap **Go again**
- **Your usual around now**: Home suggests the trip you take at this time of day
- Long-press the app icon for **shortcuts** to your saved places
- **Share ETA** with someone waiting for you, from the trip or the notification
- **Search** your trips, and **Undo** a delete
- **Back up and restore** places, trips and settings to a file
- A **Quick Settings tile**, day, night or follow-the-system themes, and wake by distance or by time

</td></tr>
<tr><td valign="top">

### 🎬 Feels alive
- An **opening animation** that picks up straight from the splash screen
- The planner and live trip **rise like sheets**, and tabs slide the way you move
- **Springy** taps on cards, chips and buttons
- The live ring **breathes**, distances **roll like an odometer**, and the alarm **ripples**
- The map pin **lifts while you drag** and **drops with a bounce**

</td><td valign="top">

### 🔔 Notification and widget
- The ongoing trip notification draws your **train, bus or car riding a line** to your stop, with the alarm zone marked
- Expand it for the sleeping commuter, distance, time left, arrival time and speed, plus **Share ETA** and **End trip**
- A home-screen **widget** that adapts to its size: the live trip on a sky card, or "Where to?" with your usual trip and saved places

</td></tr>
<tr><td valign="top">

### ⏰ A plain alarm clock too
- Set alarms for a **time of day**, once or on the days you choose, with a label
- Rings on time even in deep sleep, over the lock screen, and survives a restart
- Same sound, voice, torch and **swipe to stop** as the trip alarm, with a 10-minute snooze
- The next alarm shows on Home

</td><td valign="top">

### 🔄 Keeps itself up to date
- Checks GitHub for a new version **whenever you open the app**
- Shows what's new, **downloads inside the app** and hands it to Android's installer
- Never installs during a trip, and you can skip a version or turn checks off

</td></tr>
<tr><td valign="top">

### 🎨 Day and night art
- A **sleeping commuter** dozes on the live trip and wakes up when the alarm rings, under a sky that follows the time of day
- A new **app icon**: a crescent moon cradling your stop
- Soft 3D **illustrations** for first-run screens and setup, drifting gently in their night windows
- Light and dark themes throughout, matched down to the map

</td><td valign="top">

### 👋 About
- Made by **[Ruchira Edirisinghe](https://ruchiraedirisinghe.vercel.app)**; tap **Settings → About Nearly** for the portfolio link, source, licence and every credit

</td></tr>
</table>

---

## 🧠 How the alarm decides

The brain is [`TripEngine.kt`](app/src/main/java/app/nearly/engine/TripEngine.kt). It's plain Kotlin with no Android code, so every rule below is covered by unit tests.

```mermaid
flowchart LR
    A[New GPS fix] --> B{Accurate enough?<br/>within 400 m}
    B -- no --> W[Wait for the next fix]
    B -- yes --> C[Distance to stop<br/>minus half the GPS error]
    C --> D{Inside the radius,<br/>or ETA under your minutes?}
    D -- yes --> R[🔔 Ring]
    D -- no --> E[Plan the next check<br/>from the worst-case time<br/>to the boundary]
    E --> W
    G[GPS silent too long] --> H[Dead reckoning<br/>from the last speed]
    H --> I{Could you have<br/>passed the boundary?}
    I -- yes --> R
```

- **It rings early rather than late.** Distance is the straight line to your pin minus half the GPS uncertainty, so a fuzzy fix rings a bit early instead of a bit late.
- **The ETA learns your ride.** It starts from the trip's own average speed (trains stop at stations), blends in the current speed, and multiplies by a route factor that turns a straight line into track or road (1.15 for trains, 1.25 for walking, 1.3 for roads).
- **It checks only as often as needed.** The next location request is timed from the fastest you could reach the boundary at your mode's top speed. Far away that can be minutes; close in it's seconds.
- **It doesn't panic about a quiet GPS.** Signal counts as lost after at least 90 s, or longer when it was deliberately checking rarely. After that it dead-reckons from your last speed and rings if you might have crossed the line.
- **It ignores teleports.** Impossible jumps faster than the mode allows are thrown away.
- **It uses the phone's monotonic clock**, so changing the time or crossing time zones can't confuse it.

---

## 🔒 Private by design

- **No account, no sign-up, no analytics, no ads.**
- Trips, places and settings live in one file on your phone (`nearly.json`) and never leave it.
- The only network calls are for map tiles, place search and routes, all to open OpenStreetMap services, plus a check of this repo's releases on GitHub for updates (you can turn it off). None of them need a key, and none of them know who you are.
- Your location is used only while you plan a trip or one is running.
- The full story is in the **[privacy policy](PRIVACY.md)** and **[terms of use](TERMS.md)**.

| Permission | Why Nearly asks |
| --- | --- |
| Location | Shows where you are while you plan, and follows you to your stop during a trip |
| Notifications | Shows the distance left and rings the alarm |
| Full-screen alarm | Lights the alarm up over the lock screen |
| No battery limits (recommended) | Stops Android from pausing Nearly mid-trip |
| Alarms & reminders | Rings alarm clocks exactly on time |
| Install unknown apps (only if you update) | Lets Nearly install the update you chose to download |

---

## 📥 Install

1. Grab **`Nearly-0.3.1.apk`** from the [latest release](https://github.com/ruchira-edirisinghe/Nearly/releases/latest) on your phone.
2. Open it and allow your browser or file manager to **install unknown apps** when Android asks.
3. Open Nearly and allow location, notifications and the full-screen alarm. Set battery to **No restrictions**.
4. In Settings, tap **Test the alarm** with the phone on silent. If it rings, you're ready to sleep.

From 0.3.0 on, Nearly finds and installs new versions itself. If you're on 0.2.0 or older, install 0.3.0 by hand once; it updates in place and keeps your trips.

Needs Android 8.0 (Oreo) or newer. Play Protect may warn that it doesn't know the app, because it's not on the Play Store. Tap **More details → Install anyway**.

---

## 🛠️ Build it yourself

You need **JDK 17** and the **Android SDK** (Android Studio has both).

```sh
git clone https://github.com/ruchira-edirisinghe/Nearly.git
cd Nearly

./gradlew :app:assembleGithubDebug      # app/build/outputs/apk/github/debug/app-github-debug.apk
./gradlew :app:testGithubDebugUnitTest  # engine, parsing, estimate and stats tests
adb install -r app/build/outputs/apk/github/debug/app-github-debug.apk
```

**Screenshots without a phone.** Every screen in this README is drawn on the JVM with Robolectric. Run this to get fresh PNGs in `app/build/renders/`:

```sh
./gradlew :app:testGithubDebugUnitTest --tests "app.nearly.ui.ScreenRenders"
./gradlew :app:testGithubDebugUnitTest --tests "app.nearly.ui.MapRenders"   # needs internet for map tiles
```

**Signed release builds.** Put a `keystore.properties` in the project root (it's git-ignored) and run `./gradlew :app:assembleGithubRelease` for the APK, or `:app:bundlePlayRelease` for Google Play:

```properties
storeFile=/path/to/your-release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

**Two editions.** `github` finds and installs its own updates from this repo's releases. `play` leaves that to the Play Store, so it has no updater and asks for two fewer permissions. Everything else is the same.

<details>
<summary><b>What's inside</b></summary>

| | |
| --- | --- |
| Language | Kotlin 2.2, JDK 17 |
| UI | Jetpack Compose, Material 3, Plus Jakarta Sans |
| Location | Fused Location Provider in a foreground service |
| Maps | osmdroid with OpenStreetMap tiles, a night colour filter, and OpenRailwayMap for trains |
| Search | Photon (komoot), geocoding from OpenStreetMap data |
| Routes | OSRM on the FOSSGIS servers (car, bike, foot) |
| Motion | Compose animation with shared motion tokens, `core-splashscreen` |
| Widget | Jetpack Glance, plus a Quick Settings tile |
| Storage | One JSON file with kotlinx.serialization |
| Tests | JUnit for the engine, Robolectric for screen renders |

```
app/src/main/java/app/nearly/
├── engine/     TripEngine, distance and ETA maths, coordinate parsing, estimates, stats
├── tracking/   foreground service, live trip state, notifications
├── alarm/      alarm screen and player
├── net/        Photon search, reverse geocoding, OSRM routes, short-link expansion
├── data/       models and the JSON store
├── widget/     home-screen widget and Quick Settings tile
└── ui/         theme, components, map, and every screen
```

</details>

---

## 🧪 Field test checklist

Nearly is new, so a real ride is the best test.

1. Allow location, notifications and the full-screen alarm, and set battery to **No restrictions**.
2. **Settings → Test the alarm** with the phone on silent. It should still ring.
3. Plan a short trip (a stop 2 to 3 km away by bus) with a **1 km** radius, lock the phone, and ride.
4. Check that the alarm rang near 1 km, then look at the trip in **Trips**.

Found something odd? [Open an issue](https://github.com/ruchira-edirisinghe/Nearly/issues) with your phone model, the travel mode, and what happened.

---

## 🙏 Credits

- Maps © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, tiles from the [OpenStreetMap Foundation](https://operations.osmfoundation.org/policies/tiles/)
- Railway layer © [OpenRailwayMap](https://www.openrailwaymap.org) contributors
- Search by [Photon](https://photon.komoot.io) from komoot
- Routes by [OSRM](https://project-osrm.org) on [FOSSGIS](https://routing.openstreetmap.de) servers
- Map view by [osmdroid](https://github.com/osmdroid/osmdroid)
- Font: [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans), SIL Open Font License (see [`third_party/`](third_party/))
- Built with [Jetpack Compose](https://developer.android.com/jetpack), Glance, AndroidX and [Kotlin](https://kotlinlang.org/); location from Google Play services; icons from [Material Symbols](https://fonts.google.com/icons)
- App icon, illustrations and the commuter were made for Nearly

## 📄 License

[MIT](LICENSE) © 2026 [Ruchira Edirisinghe](https://ruchiraedirisinghe.vercel.app) · [Portfolio](https://ruchiraedirisinghe.vercel.app)

<div align="center">
<br>
<sub>Made in Sri Lanka for everyone who has ever woken up one stop too late. 🌙</sub>
</div>
