# Nearly privacy policy

**Effective 23 December 2026**

Nearly is a location alarm for Android (package `app.nearly`), made by **Ruchira Edirisinghe** and published on Google Play under the developer name **ZENITRON**. This policy covers the app from Google Play and the one from [GitHub](https://github.com/ruchira-edirisinghe/Nearly/releases).

## In short

- There is no account, no sign-up, no ads, no analytics and no tracking.
- The developer runs no server and receives none of your data.
- Your places, trips and alarms are stored on your phone.
- To draw the map, find places and work out routes, Nearly asks public OpenStreetMap-based services. Those requests include locations, as explained below.

## Location

Nearly needs your **precise location** to do its job: ringing before you reach your stop. It is read at two times only:

1. **While you plan a trip.** Opening the planner, or tapping "My location", reads your position to centre the map, search nearby and estimate travel times.
2. **While a trip is running.** From the moment you tap Start until the trip ends, Nearly follows your position **even when the app is closed or the screen is off**. A notification stays visible the whole time, and you can end the trip from it.

Nearly does not read your location at any other time, and never uses it for advertising. Your position during a trip is compared with your stop on the phone itself. The path you travelled is not saved.

## What stays on your phone

Nearly keeps these in its private storage:

- saved places and their settings
- your trip history: the destination, start and end times, distance, top speed and when the alarm rang
- the trip that is running now, including where you planned it from
- alarm clocks and app settings
- the name you ask to be called by, if you give one. It is only used to greet you in the app, and you can change or clear it in Settings
- map images you have already looked at, so the map loads faster

## What is sent, and to whom

Nearly contacts these services directly from your phone, over encrypted HTTPS connections. None of them need an account or a key, and Nearly sends no name, email, advertising ID or device ID. Like any internet request, each one shows the service your IP address, along with the app's name and version.

| Service | What is sent | Why | Their policy |
| --- | --- | --- | --- |
| [Photon](https://photon.komoot.io/) by komoot | The words you search for, your position or the map's position to rank nearby results, and the coordinates of the spot under the pin (when the planner opens, that is your own position) | Place search and place names | [komoot](https://www.komoot.com/privacy) |
| [OSRM](https://routing.openstreetmap.de/about.html) on FOSSGIS servers | Your position and the spot under the pin | Routes and travel times | [FOSSGIS](https://www.fossgis.de/datenschutzerkl%C3%A4rung/) |
| [OpenStreetMap](https://www.openstreetmap.org/) map tiles | Which map squares are on screen, which shows the area you are looking at | Drawing the map | [OpenStreetMap Foundation](https://osmfoundation.org/wiki/Privacy_Policy) |
| [OpenRailwayMap](https://www.openrailwaymap.org/) map tiles | The same, on train trips | Drawing railway lines | [OpenRailwayMap](https://www.openrailwaymap.org/) |
| A short map link's own website | The link you shared to Nearly | Finding the coordinates behind it | That website's policy |
| GitHub, only in the edition from GitHub | A request for the latest release (can be turned off in Settings) | Updates | [GitHub](https://docs.github.com/en/site-policy/privacy-policies/github-general-privacy-statement) |

These services are run by other organisations. They may keep request logs for a time under their own policies, which the developer does not control.

Nearly does not sell your data, and does not share it with anyone else.

### When you choose to share

**Share ETA** opens Android's share sheet with a message containing your destination, your arrival time and a link to your current position. It goes only to the app and person you pick.

### Parts of Android that Nearly uses

- **Google Play services** works out your position on the phone.
- **Your phone's text-to-speech engine** reads the name of your stop aloud, if "Say the stop out loud" is on.
- **Android backup**, if you have it turned on, may include Nearly's data in the backup kept in your Google account.
- **Google Play** may give the developer combined install and crash statistics, which do not identify you.

These are covered by [Google's privacy policy](https://policies.google.com/privacy) or that of the maker of your phone or speech engine.

## Permissions

| Permission | Why |
| --- | --- |
| Location | Showing where you are and following you to your stop during a trip |
| Notifications | Showing the distance left, and ringing the alarm |
| Full-screen notifications | Showing the alarm over the lock screen |
| Alarms and reminders | Ringing alarm clocks at the exact time |
| Foreground service | Keeping a running trip or a ringing alarm alive with the screen off |
| Run at startup | Setting your alarm clocks again after a restart |
| Vibration, keep awake | Making sure the alarm wakes you |
| Internet | The services listed above |
| Ignore battery limits, install updates | Only in the edition from GitHub |

## Keeping and deleting your data

Your data stays on the phone until you remove it.

- **One trip or place:** delete it in the app.
- **Everything:** open Android Settings → Apps → Nearly → Storage → **Clear storage**, or uninstall Nearly.
- **Android backup:** manage it in your Google account's backup settings.
- **Backup files** you exported from Nearly are yours to delete.

The developer holds no copy, so there is nothing to request or erase on the developer's side. For logs kept by one of the services above, contact that service.

## Security

Nearly's data sits in storage that other apps cannot read, and every service it contacts is reached over HTTPS. No method is perfect, so keep your phone locked and up to date.

## Children

Nearly is a general travel tool. It is not directed at children under 13 and does not knowingly collect information from them.

## Changes

If this policy changes, the new version will appear on this page with a new date. Earlier versions stay visible in the [history of this file](https://github.com/ruchira-edirisinghe/Nearly/commits/main/PRIVACY.md).

## Contact

Ruchira Edirisinghe, developer of Nearly
Email: [ruchira.ed@proton.me](mailto:ruchira.ed@proton.me)
