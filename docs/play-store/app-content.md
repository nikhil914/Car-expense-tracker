# App content answers

Play Console > Monitor and improve > Policy and programs > App content. Based on the code of version 0.2.4 (11). Rules checked on 24 December 2026.

## Short answers

| Section | Answer | Proof |
|---|---|---|
| Privacy policy | https://nikhil914.github.io/sayyara/privacy/ | Also linked in the app, More > About (`MoreScreens.kt`) |
| Ads | No, my app does not contain ads | No ad SDK in `app/build.gradle.kts` |
| App access / Sign-in details | All functionality is available without special access | No sign-in code, no billing library |
| Content rating | See below. Expected result: lowest rating | No user content, chat, violence, gambling or purchases |
| Target audience | 18 and over only | The app is for drivers |
| Appeals to children | No | Nothing in the app is aimed at children |
| Data safety | See below | |
| Advertising ID | No | No `AD_ID` permission in the merged manifest. The Release workflow prints the full list |
| Government apps | No | Independent app. It shows public price announcements and says so |
| Financial features | My app doesn't provide any financial features | It records costs the user types in (`ExpenseCategoryKey`). No payments, loans, accounts, insurance sales or advice |
| Health | My app doesn't provide any health features | None in the app |
| News | No | It is not a news app |
| Account deletion | Not applicable | The app has no accounts |
| Permissions declaration | Should not appear | No location, SMS, call log, all-files or exact alarm permission. "Pay by SMS" only opens the messages app |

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
| App info and performance > Diagnostics | Yes | No | No | Required | Analytics, App functionality |
| Device or other IDs | Yes | No | No | Required | Analytics |

Leave every other type unticked.

### Proof

| Answer | File or SDK |
|---|---|
| Precise location: collected, optional | `OsrmRouteProvider.kt` sends the start and destination the user picked to `router.project-osrm.org`, which logs requests. The app never reads GPS. The points may not be the user's location, so this is the cautious answer |
| Precise location: not shared | The user starts the request and expects it, which Play exempts |
| Diagnostics, device IDs | `com.google.mlkit:text-recognition` (receipt scan) sends Google device and app information, performance figures, error codes and an installation identifier. [Google's disclosure](https://developers.google.com/ml-kit/android-data-disclosure) |
| Diagnostics, App functionality | `com.google.android.play:app-update` sends Google Play device details and the app version to find an update. [Google's disclosure](https://developer.android.com/guide/playcore/in-app-updates) |
| Records not collected | Vehicles, plate, fill-ups, costs and notes stay in the Room database `sayyara.db`. Android backup and the encrypted backups go to the user's own storage |
| Photos not collected | The receipt photo is read on the phone and not stored or uploaded |
| IP address not declared | Map (`RouteMap.kt`, tiles.openfreemap.org), routing and fuel price (raw.githubusercontent.com, fares.net) servers see it, as with any web request. The app does not use it |

## Permissions

None of these needs a declaration form.

| Permission | Used for |
|---|---|
| Internet, network state, Wi-Fi state | Trip map, routing and monthly fuel prices |
| Notifications | Reminders. Asked for when the user saves a reminder |
| Run at startup, wake lock, foreground service | Daily reminder check (WorkManager) |

Location and car permissions are removed in `AndroidManifest.xml`, and the Release workflow stops if a library brings them back.
