# App content answers

Play Console > Monitor and improve > Policy and programs > App content. Each answer is based on the code of version 0.2.3 (10). Rules checked on 23 December 2026.

## Short answers

| Section | Answer | Basis |
|---|---|---|
| Privacy policy | https://nikhil914.github.io/sayyara/privacy/ | Also linked in the app: More > About |
| Ads | No, my app does not contain ads | No ad SDK in `app/build.gradle.kts` |
| App access | All functionality is available without special access | No sign-in, no paid parts |
| Content rating | See below. Expected result: lowest rating | No user content, chat, violence, gambling or purchases |
| Target audience | 18 and over only | The app is for drivers |
| Appeals to children | No | Nothing in the app is aimed at children |
| Data safety | See below | |
| Advertising ID | No | No `AD_ID` permission in the merged manifest |
| Government apps | No | Independent app. It shows public price announcements and says so |
| Financial features | My app doesn't provide any financial features | It records costs you type in. No payments, loans, accounts, insurance sales or advice |
| Health | My app doesn't provide any health features | None in the app |
| News | No | It is not a news app |

### Government information

The app shows fuel prices set by the UAE Fuel Price Committee. Play asks unaffiliated apps that show government information to name the source and to say they do not represent a government. Both are in the full description and in More > About. Keep them there if you edit the text.

## Content rating questionnaire

- Email: your contact address.
- Category: All other app types.
- Violence, sexual content, language, controlled substances, gambling: No.
- Users can interact or exchange content: No.
- Shares the user's current location with other users: No.
- Digital purchases: No.
- Web browser or search engine: No.

## Data safety

**Does your app collect or share any of the required user data types?** Yes. The developer receives nothing, but Play counts data that a library or a map service receives.

**Is all of the user data collected by your app encrypted in transit?** Yes. Every address in the code uses HTTPS, and Google states the same for ML Kit.

**Account creation:** My app does not allow users to create an account.

**Do you provide a way for users to request that their data is deleted?** No. The developer holds no data.

| Data type | Collected | Shared | Ephemeral | Required or optional | Purpose |
|---|---|---|---|---|---|
| Location > Precise location | Yes | No | No | Optional | App functionality |
| App info and performance > Diagnostics | Yes | No | No | Required | Analytics |
| Device or other IDs | Yes | No | No | Required | Analytics |

Leave every other type unticked.

### Basis

- **Precise location.** The trip screen sends the start and destination the user picked to `router.project-osrm.org` (`OsrmRouteProvider.kt`), which logs requests. The phone app does not read GPS for this. The points are chosen by the user and may not be their location, so this answer is the cautious one. "Shared" is No because the user starts the request and expects it, which Play exempts.
- **Diagnostics and IDs.** ML Kit text recognition, used for receipt scan, sends Google device and app information, performance figures, error codes and a per-installation identifier. Source: https://developers.google.com/ml-kit/android-data-disclosure
- **Not collected: records.** Vehicles, plate, fill-ups, costs and notes stay in the app's database. Android's own backup and the encrypted backups go to the user's own storage.
- **Not collected: photos.** The receipt photo is read on the phone and not stored or uploaded.
- **Not collected: car data and GPS in the car.** Android Auto screens use them on the phone only.
- **Not declared: IP address.** Map and routing servers see it, as with any web request. The app does not use it.

## Permissions

None of these needs a declaration form. Precise location (`ACCESS_FINE_LOCATION`) does, so version 0.2.3 no longer requests it. The only use was sorting stations in Android Auto, where approximate location is enough.

| Permission | Used for |
|---|---|
| Internet, network state, Wi-Fi state | Trip map, routing, price check |
| Notifications | Reminders and price news |
| Run at startup, wake lock, foreground service | Added for scheduled reminder checks (WorkManager) |
| Approximate location | Nearby stations in Android Auto, only while in use |
| Car fuel, mileage, speed | Refuel detection in Android Auto |

Version 0.2.2 drops camera, Bluetooth and exact alarm, because no screen used them. Receipt scan uses the system photo picker, which needs no permission.
