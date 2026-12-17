# SMS Guard (محافظ پیامک)

SMS Guard is an offline Android app that recognises Persian promotional and advertising SMS and
dismisses **only their notifications**. The SMS itself is never deleted, changed or moved. The app
works next to Samsung Messages and Google Messages and never becomes the default SMS app.

> Guiding principle: missing an advertising message is better than wrongly hiding an important one.

## What it does

* Listens to notifications from the selected messaging apps through a `NotificationListenerService`.
* Normalises Persian text (Arabic/Persian letters, digits, ZWNJ, diacritics, stretched letters,
  emoji, links) and scores it with weighted, explainable rules.
* Protects essential messages first: one-time passwords, banking, payments, security alerts,
  emergencies, delivery, orders, medical, government, bills and personal messages.
* Three modes: **Disabled**, **Monitor** (default, records only) and **Active** (dismisses).
* Four sensitivity levels: Conservative (90), Balanced (70, default), Strict (50), Very strict (35).
* Persian RTL interface with Vazirmatn, Persian digits and Jalali dates, light and dark themes.
* Dashboard, blocked notifications, full history, message details with the reasons for each
  decision, a detection lab, allowed/blocked senders, custom rules with JSON import and export,
  reports with CSV/JSON export, settings and onboarding.

## Privacy

There is no `INTERNET` permission, no analytics, no ads, no crash reporting, no cloud sync and no AI
service. Data stays in an app-private Room database that is excluded from backups. Storing message
text can be turned off, and OTP/banking/payment text is not stored by default. See
[docs/PRIVACY.md](docs/PRIVACY.md).

## Installation and setup

1. Install the APK (`app-debug.apk` for testing, or your own signed release build).
2. Open the app and follow the onboarding pages.
3. Grant **notification access** when asked. On Android 13+ a sideloaded app may show
   "Restricted setting". Open *Settings → Apps → SMS Guard → ⋮ → Allow restricted settings*,
   then grant notification access again.
4. Start in **Monitor** mode for a few days. Check the history and the detection lab. Switch to
   **Active** only when you trust the results.
5. Samsung Messages (`com.samsung.android.messaging`) and Google Messages
   (`com.google.android.apps.messaging`) are enabled by default. Other apps can be added by package
   name in Settings.

Samsung and some Android versions hide message text on the lock screen or for sensitive
notifications. When the text is not available, SMS Guard classifies the message as *unknown* and
keeps the notification.

## Building

Requirements: JDK 17 or newer (built and tested with JDK 21) and the Android SDK with platform 36
and build-tools 36.0.0.

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew assembleDebug              # app/build/outputs/apk/debug/app-debug.apk
./gradlew test testDebugUnitTest     # JVM, Robolectric and Compose UI tests
./gradlew lintDebug
./gradlew assembleRelease            # minified; configure your own signing first
```

The Compose UI tests in `app/src/test` run on Robolectric with native graphics. They also write
screenshots of the main screens to `app/build/screenshots/`.

## Project layout

| Module | Purpose |
| --- | --- |
| `app` | Application, activity, navigation and Hilt entry point |
| `core/common` | Persian digits, Jalali calendar, dispatchers, time provider |
| `core/database` | Room entities, DAOs and migrations |
| `core/datastore` | Settings stored with DataStore |
| `core/designsystem` | Theme, Vazirmatn font and shared Compose components |
| `core/localization` | Persian strings and formatters |
| `domain` | Models, repository interfaces and use cases |
| `data` | Repository implementations and DI |
| `detection` | Pure Kotlin detection engine (normalisation, rules, protection, reputation) |
| `notification` | Notification listener, extraction and duplicate tracking |
| `features/*` | One module per screen |

More detail: [Architecture](docs/ARCHITECTURE.md) · [Detection engine](docs/DETECTION_ENGINE.md) ·
[Privacy](docs/PRIVACY.md).

## Licences

The Vazirmatn font is distributed under the SIL Open Font License; see
`core/designsystem/VAZIRMATN_OFL.txt`.
