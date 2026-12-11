# Nearly

A location alarm for Android. Pin where you're going, pick a radius, and sleep:
Nearly wakes you when you're close, no matter how long the trip takes.

Built for trips like Colombo Fort → Mirigama by train, where the travel time is never the same.

## Features

- **Wake by distance or by time**: ring inside a radius (300 m – 10 km), or a set number of minutes before the estimated arrival.
- **Early heads-up**: a quiet notification further out, before the real alarm.
- **Alarm that actually wakes you**: full-screen over the lock screen, alarm audio stream (rings in silent mode), gentle volume ramp, strong vibration, swipe up to dismiss, snooze by distance.
- **Map picker**: OpenStreetMap with light and dark styles, place search (stations highlighted), drop a pin anywhere, paste coordinates or map links, "Share to Nearly" / "Open with Nearly" from other map apps (including Google Maps short links).
- **Travel times per mode**: train, bus, car, motorbike, bicycle and walking, from real road routes where possible, and learned from your own past trips (great for trains and buses).
- **Live trip screen**: distance left, ETA, speed, distance travelled, GPS accuracy, map with your position and the alarm circle, Share ETA.
- **Safety nets**: rings on an estimate if GPS drops (tunnels, dead zones), warns when alarm volume is off or battery is low, guides you through battery/autostart settings on Xiaomi, Samsung, Oppo, Vivo and others.
- **Battery-aware tracking**: checks rarely while far away and every few seconds near the boundary, based on the fastest you could be moving.
- **History and stats**: trip log, time on the move, last-7-days chart, travel modes, typical time per place.
- **Saved places**, "Go again", home-screen widget, Quick Settings tile, day/night themes.

No accounts, no API keys, no billing. Trips are stored only on the phone.

## How the alarm decides

The engine lives in `app/src/main/java/app/nearly/engine/TripEngine.kt` and is plain Kotlin with unit tests.

- Distance is the straight line to the pin, minus half the GPS uncertainty, so a fuzzy fix rings a little early rather than late.
- The ETA uses the trip's own average speed once there's enough data (trains stop at stations), blended with the current speed, times a route factor that turns the straight line into track or road distance.
- The next location request is timed from the worst-case time to the boundary at the mode's top speed.
- If GPS goes silent for 90 s, it keeps estimating from the last speed and rings if you may have passed the boundary.

## Build

Requirements: JDK 17 and the Android SDK (Android Studio works too).

```sh
./gradlew :app:assembleDebug       # app/build/outputs/apk/debug/app-debug.apk
./gradlew :app:testDebugUnitTest   # engine, parsing and stats tests
```

Install on a phone with USB debugging on:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

## Field test checklist

1. Open Nearly, allow location, notifications and the full-screen alarm; set battery to "No restrictions".
2. Settings → Test the alarm, with the phone on silent. It should still ring.
3. Plan a short trip (e.g. a stop 2–3 km away by bus) with a 1 km radius, lock the phone, and ride.
4. Check the alarm rang near 1 km, then look at the trip in Trips.

## Credits

Maps © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors, map styles © [CARTO](https://carto.com/attributions).
Search by [Photon](https://photon.komoot.io) (komoot). Routes by [OSRM](https://project-osrm.org) on [FOSSGIS](https://routing.openstreetmap.de) servers.
Font: [Plus Jakarta Sans](https://github.com/tokotype/PlusJakartaSans), SIL Open Font License (see `third_party/`).
