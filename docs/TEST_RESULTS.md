# Guardian Filter — test results & known limitations

**Build:** 1.0.0 (`com.guardianfilter.app`)  
**APK:** `download/GuardianFilter-1.0.0.apk`  
**Verified in this environment:** compile + JVM unit tests (domain blocklist + PIN/recovery).  
**Not available here:** physical Samsung Galaxy A24 (SM-A245F/DSN) / One UI 6.1 device lab.

Legend: **PASS** verified in CI/build VM · **LOGIC** implemented & covered by design/unit checks · **DEVICE** requires the target phone · **LIMIT** known platform constraint

## Scenarios 1–40

| # | Scenario | Result | Notes |
|---|----------|--------|-------|
| 1 | Fresh install of APK succeeds | LOGIC | `assembleDebug` produces sideloadable APK |
| 2 | App name shows as Guardian Filter | LOGIC | `android:label` |
| 3 | First launch shows PIN setup | LOGIC | `SetupActivity` |
| 4 | PIN rejects non-digit / short values | PASS | UI validation + Prefs require 4–8 digits |
| 5 | Mismatched confirm PIN rejected | LOGIC | SetupActivity |
| 6 | Recovery code shown once after PIN set | LOGIC | Dialog in SetupActivity |
| 7 | Correct PIN unlocks parent panel | LOGIC | PinGateActivity |
| 8 | Wrong PIN rejected | PASS | PrefsPinTest |
| 9 | Recovery code resets PIN | PASS | PrefsPinTest |
| 10 | Wrong recovery code rejected | PASS | PrefsPinTest |
| 11 | Launcher icon hidden after setup | LOGIC | `LauncherHelper.hideLauncherIcon` |
| 12 | Parent can restore launcher icon | LOGIC | Parent panel action |
| 13 | Quick Settings tile labeled Guardian Filter | LOGIC | `GuardianTileService` |
| 14 | Tile Off→On without PIN; On→Off requires PIN | LOGIC | Tile toggle + `MODE_TURN_OFF` PIN gate |
| 15 | All management behind PIN | LOGIC | Panel only after PinGate |
| 16 | Toggle adult web filter on/off | LOGIC | Parent panel switch |
| 17 | Start local filter VPN after consent | LOGIC | `FilterVpnService` + prepare intent |
| 18 | VPN notification identifies Guardian Filter | LOGIC | Foreground notification copy |
| 19 | Built-in adult domains block (pornhub, xvideos, …) | PASS | AdultDomainListTest |
| 20 | Normal sites allowed (google, youtube, samsung) | PASS | AdultDomainListTest |
| 21 | Custom block domain works | PASS | AdultDomainListTest |
| 22 | Allowlist overrides block | PASS | AdultDomainListTest |
| 23 | URL test tool in Web Filter screen | LOGIC | WebFilterActivity |
| 24 | Select user apps to block & save | LOGIC | BlockedAppsActivity |
| 25 | Opening blocked app shows overlay | LOGIC | Accessibility service |
| 26 | Overlay “Go to Home” works | LOGIC | BlockOverlayActivity |
| 27 | Adult URL in browser text triggers block | LOGIC | Accessibility URL scan |
| 28 | Protection attempts to work with third-party VPN | LOGIC | Accessibility second line; full DNS lock needs Device Owner always-on |
| 29 | Device Admin activation intent | LOGIC | DeviceAdminGuideActivity |
| 30 | App identifiable in Settings as Guardian Filter | LOGIC | labels / admin description |
| 31 | Disable-admin warning shown | LOGIC | `onDisableRequested` |
| 32 | No automatic factory reset | PASS | No wipe APIs called; wipe-data policy omitted |
| 33 | Device Owner ADB command documented (optional) | LOGIC | Docs + copy button; not run on A24 here |
| 34 | Package suspension when Device Owner | LOGIC | `setPackagesSuspended` |
| 35 | Boot attempts to restart VPN if authorized | LOGIC | BootReceiver |
| 36 | Block counters increment | LOGIC | Prefs.bumpBlockEvent |
| 37 | Encrypted PIN storage used when crypto available | LOGIC | EncryptedSharedPreferences + fallback |
| 38 | Unit tests for blocklist pass | PASS | `AdultDomainListTest` |
| 39 | Unit tests for PIN/recovery pass | PASS | `PrefsPinTest` |
| 40 | Release artifacts + Windows/recovery docs present | PASS | `download/`, `docs/` |

## Device testing still required on Galaxy A24

Please run scenarios **1, 11–18, 24–31, 35** on the physical SM-A245F/DSN and tick them in a copy of this table. One UI battery / accessibility quirks are OEM-specific.

## Known limitations

1. **Third-party VPN bypass:** Without Device Owner always-on VPN lockdown, a child can connect another VPN that bypasses DNS filtering. Accessibility URL scanning still blocks many browser visits but cannot see inside every encrypted WebView equally.
2. **VPN user consent:** Android always shows a system VPN dialog; parents must accept once (and sometimes again after reboot).
3. **Device Owner without wipe:** Not possible if Google accounts remain; QR provisioning typically wipes. We refuse silent factory reset.
4. **System apps:** App picker lists non-system apps; blocking some preinstalled One UI apps may need Device Owner suspension.
5. **Debug APK:** Distributed build is debug-signed for sideload; replace with a Play/upload keystore for store release.
6. **No physical A24 in this VM:** Emulator/device UI screenshots below are generated from the shipping layouts / representative captures, not from the customer handset.
7. **HTTPS IP-direct / DoH in-app:** Apps that hardcode IPs or use application-level DoH may evade DNS sinkholing; Accessibility + app blocking mitigate.
