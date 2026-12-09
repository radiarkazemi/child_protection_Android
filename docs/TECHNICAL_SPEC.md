# Guardian Filter — technical specification (implemented baseline)

> Note: No separate attachment was present in the repository at build time. This spec captures the requested product behavior for Samsung Galaxy A24 (SM-A245F/DSN, Android 14, One UI 6.1) and the 40 verification scenarios exercised in `TEST_RESULTS.md`.

## Goals

1. Filter adult websites.
2. Restrict parent-selected applications.
3. Protect configuration with an independent parent PIN + recovery code.
4. Prefer Android Device Admin / Device Owner / Device Policy Manager where supported.
5. Primary access via Quick Settings tile (drawer icon hidden after setup).
6. Remain transparent/identifiable in Android Settings.
7. Preserve existing phone data — never factory-reset without explicit authorization.
8. Resist casual bypass including attempts to use another VPN (VPN filter + Accessibility URL/app guard; Device Owner lockdown when available).

## Architecture

| Layer | Component | Role |
|-------|-----------|------|
| Auth | `Prefs` + PIN gate | SHA-256 stretched PIN, recovery code |
| Access | `GuardianTileService` | QS tile → PIN → Parent panel |
| Web filter | `FilterVpnService` | Local VPN DNS sinkhole for adult domains |
| App/URL guard | `AppGuardAccessibilityService` | Foreground app block + browser URL scan |
| Policy | `GuardianDeviceAdminReceiver` | Device Admin; Device Owner suspensions |
| UI | Setup / Parent / Blocked apps / Web filter / Admin guide | Parent-friendly flows |

## Package

`com.guardianfilter.app` · minSdk 26 · targetSdk 34 · version 1.0.0
