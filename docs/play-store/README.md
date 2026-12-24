# First Google Play release

- Package name: `ae.sayyara.app`. **It can never change after the first upload.** A different name would be a new app with a new listing, new installs and no reviews. Be sure before step 6.
- Version: 0.2.4, version code 11. Every upload needs a higher code.
- Texts: [listing.md](listing.md). Declarations: [app-content.md](app-content.md). Tester texts and production answers: [testing.md](testing.md). Images: [graphics/](graphics/).
- Privacy policy: https://nikhil914.github.io/sayyara/privacy/

## Checked against Play rules on 24 December 2026

| Item | Rule | This app |
|---|---|---|
| Target SDK | New apps and updates must target API 36 or higher since 31 August 2026 | 37 |
| Format | Android App Bundle, signed with an upload key | Built by the Release workflow. Without the key the build stays unsigned, it never uses the debug key |
| 16 KB memory pages | 64-bit native libraries must be aligned | All arm64 and x86_64 libraries are 16 KB aligned |
| Privacy policy | Public page, linked in Play Console and in the app | Done |
| Account deletion | Needed if users can create an account | No accounts |
| Code shrinking | mapping.txt is needed only with R8 | R8 is off, so there is no mapping file |

Sources: [target API](https://support.google.com/googleplay/android-developer/answer/11926878), [graphics](https://support.google.com/googleplay/android-developer/answer/9866151), [user data](https://support.google.com/googleplay/android-developer/answer/10144311), [government information](https://support.google.com/googleplay/android-developer/answer/9514050), [testing for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465), [staged rollouts](https://support.google.com/googleplay/android-developer/answer/6346149).

## Before you start

1. Store the upload keystore and its passwords somewhere safe outside GitHub. GitHub secrets cannot be read back.
2. If the release goes out in January 2027 or later, add the new month's prices to `UaeFuelPrices.kt` first. Without them the app shows the last known price as provisional.

## Get the bundle

Merge the pull request with **Create a merge commit**. The push to `main` publishes the GitHub release v0.2.4 and, if the Google Cloud variables are set, uploads the phone bundle to internal testing. Do not squash: the squash text can contain `[skip ci]` from an older commit, and GitHub then skips the release.

To upload by hand, take `sayyara-phone-v0.2.4.aab` from the GitHub release. Never upload the automotive bundle: it has the same package name and version code.

## Play Console steps

1. **Create app.** Skip if it exists. Name `Sayyara: UAE Car & Fuel Costs`, English (United States), App, Free. Accept the declarations.
2. **App content.** Answer every section from [app-content.md](app-content.md). Privacy policy: `https://nikhil914.github.io/sayyara/privacy/`
3. **Store settings.** Category `Auto & Vehicles`, tags and contact email from [listing.md](listing.md).
4. **Main store listing.** Paste the name, short and full description. Upload `graphics/icon-512.png`, `graphics/feature-graphic-1024x500.png` and screenshots 01 to 08 in order.
5. **App signing.** Keep the default, where Google creates the app signing key and yours is the upload key. This choice is fixed after open testing or production.
6. **Internal testing.** Create a release with the 0.2.4 bundle and paste the release notes from [listing.md](listing.md). Add your own email as tester and install from the link on a real phone. Check that the app opens, the map loads, a receipt scan works and a reminder notifies you.
7. **Closed testing** (needed for a personal account created after 13 November 2023):
   - Choose the United Arab Emirates and any other country your testers' accounts belong to.
   - Add an email list with 15 to 20 people.
   - Promote the tested release and send it for review. When it is approved, send the invite from [testing.md](testing.md) with the opt-in link.
   - Wait until at least 12 testers have been opted in for 14 days in a row. Internal testing does not count.
   - Write down feedback and what you changed. You need both in step 8.
8. **Apply for production.** On the Dashboard, use the answers in [testing.md](testing.md) and fill in every [FILL IN]. Review usually takes 7 days or less.
9. **Production.** Create the release with the tested bundle, choose the United Arab Emirates and send it for review. Play has no staged rollout for a first release. Use 10 to 20% for each update after that.

An organisation account, or a personal account created on or before 13 November 2023, can skip steps 7 and 8.

## Known risks

- **Not tried on a real phone.** Checks of the main screens, small screens (320 and 360 dp), text at 130% and 200%, rotation, back button, past dates and offline use ran on an emulator with a debug build. Receipt scan, map speed and the Play update prompt need a real phone and a Play install.
- **Estimated odometer.** If a fill-up is saved without correcting the estimated odometer, Home can show a wrong km/L for that tank until the entry is edited.
- **Tolls in trip cost.** Gate positions are approximate and gates are missed. The app says so under the estimate. Correct `Tolls.kt` before promoting this feature.
- **Routing server.** Trip cost uses the public OSRM demo server, limited to one request per second with no heavy use and no uptime promise. Move to your own server or a paid service before the app has many users.
- **Fuel prices.** Bundled up to December 2026. Each new month needs an app update until there is a price server.
- **Government information.** Play can ask about the fuel prices. The source link and the "does not represent any government entity" text answer it.
- **Older phones.** The map library requires Vulkan, so Play hides the app from phones without it.
- **Installs from GitHub.** The Play version has a different signature. Anyone with a GitHub install must back up, uninstall and install again.

## Android Auto

Left out of the phone app for the first release. Declaring it adds a separate car review that blocks production, the app never asks for the car permissions, and it has not been tried in a car. The code is still in `app/.../car`. To bring it back, revert the commit "Leave Android Auto out of the phone app for the first Play release", and update [app-content.md](app-content.md) and the privacy policy.

## Next releases

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and `automotive/build.gradle.kts`.
2. Merge to `main`. Setup and manual runs: [automatic-upload.md](automatic-upload.md).
3. If permissions, SDKs or network addresses changed, update [app-content.md](app-content.md) and the hosted privacy policy.
