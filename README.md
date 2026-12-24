# ISKANDER SIGNAL NETWORK — Personal Edition

A privacy-first Android app for finding and evaluating nearby public Wi-Fi and checking the phone's current internet connection.

**Target device:** Samsung Galaxy S21 5G (non-rooted)
**Application ID:** `com.iskander.signal`
**Current version:** `0.6.0`

## What this app does

- Checks whether Android reports the current network as internet-validated.
- Reports the active transport and Android's estimated upstream/downstream link capacity.
- Reports Android's metered/unmetered classification, whether the active network advertises internet capability, and whether a VPN transport is active. An unmetered classification is not proof that a network is free.
- Provides an optional, user-triggered HTTPS reachability check using a tiny response (not a speed test or bulk download).
- Labels nearby Wi-Fi signal strength as a rough guide (Excellent / Good / Fair / Weak).
- Lets the user request a nearby Wi-Fi scan.
- Displays visible SSIDs, signal level (dBm), frequency, and advertised security capabilities.
- Marks networks that appear to be open based on scan metadata. "Open" does not mean free, trustworthy, or free of a captive portal.
- Opens Android's own Internet Connectivity panel so the user can select and authorize a network.
- Matches visible Wi-Fi scan names against the saved official gateway directory and highlights exact matches. This is a name match only, not cryptographic verification of the hotspot.
- Includes a small offline public-gateway directory. The initial Tangier entry is Tanger Med Passenger Port; the port operator states that Wi-Fi is free in all port areas under `TANGER MED FREE WIFI`. This is an official directory lead, not a live check of signal or service availability. [Official source](https://www.tangermed-passagers.com/en/services/public-wifi).
- Provides a shortcut to Android data-usage settings so the user can enable Data Saver and review mobile-data use.
- Refreshes connectivity state when the app resumes.
- Works as a local diagnostic tool; no account, cloud service, or app backend is required.

## What it does not do

This app does **not** generate internet access from radio waves. A usable internet connection requires an upstream gateway that allows access. It does not crack Wi-Fi passwords, bypass captive portals, evade paid access, impersonate subscribers, intercept traffic, or circumvent carrier restrictions.

Android intentionally controls Wi-Fi scanning frequency and network joining. This app does not silently join unknown networks. The user selects the access point in Android's system UI and completes any required sign-in or terms of use.

An open Wi-Fi access point may still:
- require a browser sign-in or voucher,
- have terms of use or usage limits,
- be isolated from other devices,
- have no working internet uplink,
- be unsafe for sensitive activity.

Use HTTPS apps and avoid entering sensitive information on untrusted public Wi-Fi.

## Personal-device design

The app is a client for this phone only. It does not enable hotspot sharing, provide a proxy/VPN gateway to other devices, or relay another person's connection.

## Build

Requirements:
- JDK 17
- Android SDK Platform 35
- Gradle 8.9 (GitHub Actions installs it)

Build locally:

```bash
gradle --no-daemon assembleDebug
```

APK output:

```
app/build/outputs/apk/debug/app-debug.apk
```

GitHub Actions builds a debug APK on pushes to `main`, pull requests, and manual workflow dispatch. Download the artifact named `iskander-signal-debug-apk` from the Actions run.

## Install on Samsung S21 5G

1. Download the APK artifact from a successful GitHub Actions run.
2. Transfer it to the S21 and open it.
3. Allow installation from that source if Android asks.
4. Enable Wi-Fi and Location services.
5. Open ISKANDER SIGNAL and grant location permission when requesting a Wi-Fi scan.
6. Tap **Scan nearby Wi-Fi**.
7. Tap **Review and connect in Android** for an access point, then select it in Android's connectivity panel. Complete any portal sign-in yourself.
8. Return to the app and tap **Refresh** to check whether Android validates internet access.

## Permissions

- `INTERNET`: Android networking capability (the app does not send data to a developer server).
- `ACCESS_NETWORK_STATE`: inspect current connectivity.
- `ACCESS_WIFI_STATE` / `CHANGE_WIFI_STATE`: request and read Wi-Fi scans.
- `ACCESS_FINE_LOCATION`: Android requires location permission to expose nearby Wi-Fi scan results on supported versions. Scan results are processed locally.

## Roadmap

1. Current: Wi-Fi discovery, official directory SSID matching, signal-quality hints, Android connection-panel handoff, Android connectivity validation, optional HTTPS reachability check, metered/transport diagnostics, Android data-usage shortcut, and an offline public-gateway directory seed.
2. Expand the offline directory with additional locations only after verifying official access terms and exact locations; add user-approved updates when a connection is available.
3. Add consent-based local quality history without collecting passwords or transmitting SSIDs/BSSIDs.
4. Evaluate Bluetooth PAN, Wi-Fi Direct, and community mesh only when a reachable upstream internet gateway explicitly permits sharing. These local links do not create internet access by themselves.
5. Add device compatibility tests and release-signing guidance.

## Privacy

No Wi-Fi passwords are collected or stored. Scan results remain in app memory in this MVP. The optional reachability test sends one small HTTPS request to Google's connectivity-check endpoint; it does not send the Wi-Fi name or password. There is no analytics SDK, ad SDK, tracking service, or developer-operated remote backend.
