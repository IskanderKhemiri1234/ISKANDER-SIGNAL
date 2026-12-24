# ISKANDER SIGNAL NETWORK

Android-first connectivity discovery and diagnostics for the Samsung Galaxy S21 5G.

## What this first build does

- Reports whether Android currently has validated internet connectivity.
- Shows the active transport (Wi-Fi, cellular, Ethernet, or other).
- Lets the user explicitly scan nearby Wi-Fi access points when Android permissions and platform throttling allow it.
- Shows only public scan metadata (SSID/BSSID where Android exposes them, frequency, RSSI, and security capabilities).
- Stores no Wi-Fi passwords and never attempts to bypass captive portals, authentication, or network access controls.
- Keeps the core diagnostics local; no account or backend is required.

## Important limitations

This app does not create free internet from radio waves. Internet access requires an upstream gateway that permits use. It can discover and help select networks the user is authorized to use, but it cannot lawfully or technically convert private encrypted traffic or locked Wi-Fi into free internet. Mesh mode can exchange data locally; global internet requires a participating gateway with an authorized uplink.

Android and device firmware restrict Wi-Fi scanning frequency and visibility. Results vary by Android version, permissions, location settings, and hardware.

## Build

Open this repository in Android Studio (JDK 17, Android SDK 35), or run:

```bash
gradle assembleDebug
```

The APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

GitHub Actions builds the debug APK on pushes and pull requests and uploads it as an artifact.

## Package

`com.iskander.signal`

## Roadmap

1. Connectivity and Wi-Fi diagnostics (current MVP).
2. GNSS satellite status and measurements with explicit runtime permissions.
3. Bluetooth LE discovery with user-initiated scans and privacy safeguards.
4. Offline local peer-to-peer exchange (Wi-Fi Direct / Nearby Connections evaluation).
5. Community gateway directory based on opt-in, published gateway information.
6. Signal-quality history and on-device anomaly analysis.

## Privacy

No credentials are collected. No traffic is intercepted. Network discovery is user initiated. The app does not run a hidden VPN or proxy.
