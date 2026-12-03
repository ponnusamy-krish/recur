# Recur

An Android app for tracking subscriptions (Claude, ChatGPT, Netflix, anything) and prepaid AI credits, and seeing how much you really spend on them.

<p>
  <img src="screenshots/1_overview.png" width="240" alt="Overview">
  <img src="screenshots/4_subscriptions.png" width="240" alt="Subscriptions">
  <img src="screenshots/6_credits.png" width="240" alt="Credits">
</p>

## Features

- **Subscriptions** — weekly, monthly, quarterly or yearly billing, free trials, cancelled plans, multiple currencies, and quick-pick presets for popular AI and streaming plans.
- **Spending** — monthly and yearly totals, AI share, a category donut, the last 6 months as bars (including what's still to come this month), and full payment history per plan.
- **AI credits** — track balances such as API dollars, Cursor requests or Midjourney fast hours. Recur works out your daily burn rate, warns when a pool is low or will run out before it refills, and refills it on the reset date.
- **Reminders** — notifications before renewals, before a trial ends, and when credits run low.
- **Feel** — Material 3 with dynamic colour and dark mode, shared-element transitions, animated numbers and charts, swipe to delete with undo, predictive back.

Everything is stored on the device. There are no accounts, no network calls and no analytics.

## Tech

Kotlin, Jetpack Compose, Material 3, Navigation Compose (type-safe routes), kotlinx.serialization (JSON file storage), WorkManager. minSdk 26, targetSdk 36. Release builds use R8 full mode (about 1.7 MB APK).

## Build

Requires JDK 21 and the Android SDK.

```sh
./gradlew assembleDebug          # debug APK
./gradlew assembleRelease        # minified release APK (signed with the debug key, for local use only)
./gradlew testDebugUnitTest      # unit tests
./gradlew connectedDebugAndroidTest   # UI tests on a connected device or emulator
```

## Notes

- Credit balances are entered by hand; the app doesn't connect to any provider.
- Preset prices are typical US prices and exchange rates are approximate; both can be edited in the app.
