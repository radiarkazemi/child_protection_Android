# Guardian Filter

Android parental-control app for **Samsung Galaxy A24** (SM-A245F/DSN, Android 14 / One UI 6.1).

Blocks adult websites and parent-selected apps, protects settings with a parent PIN, and opens from a **Quick Settings tile** (drawer icon hidden after setup). Uses Device Admin / Device Policy Manager where available. **Never factory-resets the phone.**

## Download

- APK: [`download/GuardianFilter-1.0.0.apk`](download/GuardianFilter-1.0.0.apk)
- Web download page: open the published **guardian-filter** app from this agent chat after publish, or serve `website/` locally.
- SHA-256: `500c489dcb70e58262f9363eab21d23d27c5f6075dc6835f5310a1bda60d0349`

## Parent docs

| Doc | Purpose |
|-----|---------|
| [docs/WINDOWS_INSTALL.md](docs/WINDOWS_INSTALL.md) | Windows → phone install & configuration |
| [docs/PARENT_RECOVERY_AND_UNINSTALL.md](docs/PARENT_RECOVERY_AND_UNINSTALL.md) | PIN recovery & uninstall |
| [docs/TEST_RESULTS.md](docs/TEST_RESULTS.md) | 40 scenarios, results, limitations |
| [docs/TECHNICAL_SPEC.md](docs/TECHNICAL_SPEC.md) | Architecture baseline |

## Build

```bash
export ANDROID_HOME=/path/to/android-sdk
./gradlew :app:assembleDebug :app:testDebugUnitTest
```

Output: `app/build/outputs/apk/debug/app-debug.apk`

## How protection works

1. **Adult domain blocklist** — ~165k built-in adult sites plus keyword catch-alls (and custom parent domains).
2. **Accessibility guard** — blocks selected apps and scans browser UI for adult URLs even when another VPN is used.
3. **Device Admin** — identifiable in Settings; optional Device Owner for package suspension / stronger VPN lockdown **without** wiping unless you authorize it.

## Screenshots

See `screenshots/` (layout-faithful UI captures from v1.0.1; physical A24 device photos still recommended).
