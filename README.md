# meater-android

Native Android (Kotlin + Jetpack Compose) app that reads a MEATER temperature
probe through the ESP32 BLE-to-TCP bridge over WiFi/Ethernet — no cloud. Shows
tip (meat) and ambient (cook) temperatures, the bridge connection, the probe
link and probe RSSI.

The bridge firmware (`meater-golang/firmware/`) holds the BLE link to the probe
and forwards the raw payload over TCP port 9000 as newline-terminated ASCII
lines (`T <hex>`, `S connected`/`S disconnected`, `R <dBm>`, `#` banners). This
app is the TCP client and decodes `T` payloads with the same ported
`MeaterProtocol` decoder from [awlx/meater-golang](https://github.com/awlx/meater-golang)
(`internal/meater/meater.go`). The protocol is unofficial, based on community
reverse-engineering.

## Connecting

1. Power the ESP32 bridge and make sure it is on the same network as the phone.
2. Read the bridge's IP address from its OLED display (`NET 192.168.1.42`) or
   your router's DHCP lease list (hostname `meater-bridge`).
3. Open the app, enter the address (port defaults to 9000, so `192.168.1.42` or
   `192.168.1.42:9000` both work), and tap **Connect**.
4. While the TCP connection is attached the bridge scans for the probe. The UI
   shows `Bridge: connected`, `Probe: searching…` then `Probe: connected` and
   `Probe signal: <dBm>` once the probe is found; `S disconnected` clears any
   stale temperature until a new reading arrives.

The address is remembered between launches. Only one client can attach at a
time, and the bridge only scans while a client is connected — close the Go
host/`nc` session if it is holding the bridge.

## Build

Requires JDK 17 and the Android SDK. Open in Android Studio, or:

```sh
gradle :app:testDebugUnitTest :app:assembleDebug
```

(Run `gradle wrapper` once to generate the Gradle wrapper if you prefer `./gradlew`.)

## Layout

- `MeaterProtocol.kt` – MEATER BLE UUIDs and temperature decoder (unit tested).
- `BridgeProtocol.kt` – bridge line protocol parser and address parser (unit tested).
- `BridgeClient.kt` – background TCP socket client, bridge/probe state.
- `MainActivity.kt` – Compose UI, address field and status display.

## Roadmap

Cook history/graph, target-temperature alerts, ETA, foreground service,
mDNS discovery (`_meater-bridge._tcp`).
