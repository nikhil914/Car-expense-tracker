# First Google Play release

- Package name: `ae.sayyara.app`. It is permanent once the first bundle is uploaded.
- Version: 0.2.3, version code 10. Do not use the 0.2.2 bundle: it asks for precise location, which Play wants justified and the app does not need.
- Texts: [listing.md](listing.md). Declarations: [app-content.md](app-content.md). Images: [graphics/](graphics/).
- Privacy policy: https://nikhil914.github.io/sayyara/privacy/

## Checked against Play rules on 23 December 2026

| Item | Rule | This app |
|---|---|---|
| Target SDK | New apps must target API 36 or higher since 31 August 2026 | 37 |
| Format | Android App Bundle, signed with an upload key | Built by the Release workflow |
| 16 KB memory pages | 64-bit native libraries must be aligned | All arm64 and x86_64 libraries are 16 KB aligned |
| Launcher icon | Adaptive icon | Added in 0.2.2, with a themed version. Earlier builds showed Android's default icon |
| Version code | Each upload needs a higher number | 10 |
| Privacy policy | Public page, linked in Play Console and in the app | Done |

Sources: [target API](https://support.google.com/googleplay/android-developer/answer/11926878), [graphics](https://support.google.com/googleplay/android-developer/answer/9866151), [user data](https://support.google.com/googleplay/android-developer/answer/10144311), [government information](https://support.google.com/googleplay/android-developer/answer/9514050), [testing for new personal accounts](https://support.google.com/googleplay/android-developer/answer/14151465), [cars](https://developer.android.com/training/cars/distribute).

## Before you start

1. Store the upload keystore and its passwords somewhere safe outside GitHub. GitHub secrets cannot be read back.
2. Install the app on a real phone and try it. It has only been run on an emulator so far.
3. If the release goes out in January 2027 or later, add the new month's prices to `UaeFuelPrices.kt` first. The app has prices up to December 2026 and does not download new ones.

## Build the bundle

1. Merge the pull request.
2. GitHub > Actions > Release > Run workflow. Tag `v0.2.3`, publish on.
3. Download `sayyara-phone-v0.2.3.aab` from the GitHub release.

Upload only the phone bundle. The automotive bundle has the same package name and version code, so Play would reject it next to the phone one.

The workflow stops if the bundle is not signed with the upload key (SHA-256 starting `f5bb3281`). It leaves the APKs out of the GitHub release, because the new key cannot update APKs installed from v0.2.0 or earlier.

## Play Console steps

1. **Create app.** Name from `listing.md`, English (United States), App, Free. Accept the declarations.
2. **App content.** Fill in every section from `app-content.md`.
3. **Store settings.** Category, tags and contact email from `listing.md`.
4. **Main store listing.** Paste the texts and upload the images from `graphics/`.
5. **App signing.** Keep the default, where Google creates the app signing key and yours is the upload key. This choice is fixed after open testing or production.
6. **Internal testing.** Create a release, upload the `.aab`, add your own email as tester and install from the link. Check that the app opens, the map loads and a receipt scan works.
7. **Closed testing** (needed if this is a personal account created after 13 November 2023):
   - Choose countries, including the United Arab Emirates.
   - Add an email list with more than 12 people, so you stay above 12 if someone leaves.
   - Send the release for review. When it is approved, share the opt-in link.
   - At least 12 testers must stay opted in for 14 days in a row. If one leaves and comes back, their 14 days start again.
   - Collect feedback and write down what you changed. The next form asks about it.
8. **Apply for production.** On the Dashboard, answer the questions about the closed test, the app and its readiness. Review usually takes 7 days or less.
9. **Production.** Create the release with the tested bundle, choose countries and send it for review.

If the account is an organisation account, or a personal account created on or before 13 November 2023, skip steps 7 and 8.

## Known risks

- **Android Auto review.** The phone app declares Android Auto support, so Play reviews it against the car quality rules. In closed testing a problem is only a notice. In production it blocks the whole release. If the closed test brings a notice you do not want to fix now, remove `com.google.android.gms.car.application` from the manifest and upload a new version.
- **Tolls in trip cost.** A test trip from Downtown Dubai to Abu Dhabi showed 0 toll gates, because gate positions in `Tolls.kt` are approximate. Correct them before promoting trip cost.
- **Notifications.** The app never asks for the notification permission, so on Android 13 and later reminders do not notify until the user turns notifications on in Android settings.
- **Routing server.** Trip cost uses the public OSRM demo server, limited to one request per second with no heavy use. Move to your own server or a paid service before the app has many users.
- **Older phones.** The map library requires Vulkan, so Play hides the app from phones without it.
- **Installs from GitHub.** The Play version has a different signature. Anyone with a GitHub install must back up, uninstall and install again.

## Next releases

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts` and `automotive/build.gradle.kts`.
2. Merge to `main`. The Release workflow publishes the GitHub release and uploads the phone bundle to internal testing. Setup and manual runs: [automatic-upload.md](automatic-upload.md).
3. If permissions, SDKs or network addresses changed, update `app-content.md` and the hosted privacy policy.
