# Guardian Filter — Windows install & configuration (Samsung Galaxy A24)

Target: **SM-A245F/DSN · Android 14 · One UI 6.1**

Guardian Filter does **not** factory-reset your phone. Keep your photos, chats, and apps.

## 1. Download the APK

1. Open the download page linked in the project README / PR.
2. Download `GuardianFilter-1.0.0.apk` to your Windows PC.
3. Optionally verify the SHA-256 checksum published next to the file.

## 2. Enable USB debugging (for easiest install)

1. On the phone: **Settings → About phone → Software information**.
2. Tap **Build number** seven times until developer mode is on.
3. **Settings → Developer options → USB debugging → On**.
4. Connect the phone to the PC with a USB cable and allow the RSA prompt.

## 3. Install Android Platform Tools on Windows

1. Download Platform Tools from Google:  
   https://developer.android.com/tools/releases/platform-tools
2. Unzip to e.g. `C:\platform-tools`.
3. Open **Command Prompt** and run:

```bat
cd C:\platform-tools
adb devices
adb install -r path\to\GuardianFilter-1.0.0.apk
```

You should see `Success`.

### Alternative: install without a PC

1. Copy the APK to the phone (Drive, USB storage, email).
2. **Settings → Security / App security → Install unknown apps** → allow your Files app.
3. Open the APK and install **Guardian Filter**.

## 4. First-run parent setup (easy UI)

1. Open **Guardian Filter** once from the app drawer.
2. Create a **4–8 digit parent PIN** and confirm it.
3. **Write down the recovery code** shown once — you need it if the PIN is forgotten.
4. The app drawer icon is then hidden on purpose. Parents open the app from the **Quick Settings tile**.

## 5. Add the Quick Settings tile (same panel as Wi‑Fi / Mobile data)

1. Swipe down twice to open Quick Settings (the grid with Auto rotate, Flight mode, etc.).
2. Tap the **pencil (Edit)** icon at the top.
3. Find **Guardian Filter** in the available tiles and drag it into the active grid (next to tiles like Mobile data / your VPN apps).
4. Tap Done.

**How the tile works**

- Tile **On** (highlighted): protection is running. Tap it → enter parent PIN → protection turns **Off**.
- Tile **Off** (grey): tap it to turn protection **On** (no PIN).
- From the PIN screen you can also open full parent settings after entering the PIN.

## 6. Turn on protections (required)

Default mode is **blacklist** (recommended with your own VPN like v2rayNG):

1. Tap the power button until it shows **CONNECTED**.
2. **Allow Accessibility (required on sideload / Galaxy A24):**
   - Many A24 / One UI builds **have no ⋮ menu** on App info. Do this instead:
     1. **Settings → Accessibility → Installed apps → Guardian Filter → On**
     2. When **App was denied access** appears, tap **Learn how to allow access** (not Close)
     3. Turn **Allow restricted settings** on, then enable Guardian Filter again
   - **Easiest (PC + USB debugging):**
     ```bat
     adb shell appops set com.guardianfilter.app ACCESS_RESTRICTED_SETTINGS allow
     ```
     Then Accessibility → Installed apps → Guardian Filter → On.
3. **Choose apps to block** → select Instagram (etc.), leave Telegram unchecked → Save.
4. **View blocked site list** to browse adult domains; add extras under Website filter list.
5. **Device protection setup** → Activate Device Admin.
6. Optional: hide the app drawer icon after the Quick Settings tile is added.

Only enable **Guardian DNS VPN** if you are *not* using another VPN — Android allows only one VPN at a time.

### Optional strongest mode (Device Owner) — no wipe unless you authorize it

Device Owner can lock the filter VPN and suspend apps at the system level. Android’s ADB method works only when **no accounts** are on the device. QR/NFC provisioning usually wipes the phone — **do not wipe the Galaxy A24 unless you explicitly authorize a factory reset**.

Prefer Device Admin + Accessibility + VPN on a phone that already has your data.

If you later choose ADB Device Owner on a spare/test phone with accounts removed:

```bat
adb shell dpm set-device-owner com.guardianfilter.app/.admin.GuardianDeviceAdminReceiver
```

## 7. Parent checklist

- [ ] PIN + recovery code saved offline  
- [ ] Quick Settings tile added  
- [ ] Web filter VPN running  
- [ ] Accessibility enabled for Guardian Filter  
- [ ] Device Admin activated  
- [ ] Blocked apps selected  
- [ ] Spot-check: blocked app shows “Blocked by Guardian Filter”  
- [ ] Spot-check: adult domain test in Website filter list shows Blocked  

## Troubleshooting (One UI 6.1)

- **VPN keeps stopping:** Disable battery restrictions for Guardian Filter under **Settings → Apps → Guardian Filter → Battery**.
- **No ⋮ / cannot Allow restricted settings on A24:** Use Accessibility deny dialog → **Learn how to allow access**, or run `adb shell appops set com.guardianfilter.app ACCESS_RESTRICTED_SETTINGS allow`.
- **Accessibility turns off:** Re-enable after major One UI updates; keep “Restricted settings” allowed for the app if Android asks.
- **Tile missing:** Edit Quick Settings and search for Guardian Filter.
- **Cannot uninstall:** Disable Device Admin first from the Parent panel / Security settings after PIN authentication path (see recovery doc).
