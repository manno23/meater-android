# meater-android

Native Android (Kotlin + Jetpack Compose) app that reads a MEATER Bluetooth LE
temperature probe directly — no cloud. Shows tip (meat) and ambient (cook)
temperatures.

The BLE UUIDs and payload decoder are ported to Kotlin from the open-source Go
library [awlx/meater-golang](https://github.com/awlx/meater-golang)
(`internal/meater/meater.go`). The protocol is unofficial, based on community
reverse-engineering.

## Build

Requires JDK 17 and the Android SDK. Open in Android Studio, or:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

(Run `gradle wrapper` once to generate the Gradle wrapper if you prefer `./gradlew`.)

## Layout

- `MeaterProtocol.kt` – UUIDs and temperature decoder (unit tested).
- `MeaterBleClient.kt` – scan, GATT connect, notifications.
- `MainActivity.kt` – Compose UI and runtime permissions.

## Roadmap

Cook history/graph, target-temperature alerts, ETA, foreground service.
