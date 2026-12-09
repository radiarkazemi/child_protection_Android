# Parent recovery & uninstallation — Guardian Filter

## App icon opens phone Settings / App info instead of Guardian Filter

This happened on the first build after setup hid the launcher the wrong way on One UI.

**Fix:** install the latest APK over the old one (`adb install -r …` or reinstall). The new build restores a working app icon that opens the parent PIN screen. You can also use the **Guardian Filter** Quick Settings tile if you already added it.

## Forgot the parent PIN

1. Open the **Guardian Filter** Quick Settings tile (or restore the launcher icon if you still have a way into setup).
2. On the PIN screen tap **Forgot PIN?**
3. Enter the **recovery code** shown at first setup (format like `ABCD-EFGH-IJKL`).
4. Set a new 4–8 digit PIN.
5. If the recovery code is lost and Device Admin is active, you must disable Device Admin from Android Settings (may show a warning), then uninstall, then reinstall and set up again. There is no cloud backdoor by design.

## Temporarily pause protection

1. Quick Settings tile → parent PIN.
2. Turn off **Block adult websites** and/or **Block selected apps**.
3. Protection can be turned back on the same way.

## Show the app drawer icon again

Parent panel → **Show app drawer icon** (confirm). Use **Hide app drawer icon** when finished.

## Uninstall safely (keeps phone data)

1. Parent panel → note status.
2. Stop the web filter VPN (toggle adult websites off, or disconnect VPN from the system VPN notification).
3. **Settings → Accessibility** → disable Guardian Filter.
4. **Settings → Security / Device admin apps** → deactivate **Guardian Filter**.
5. **Settings → Apps → Guardian Filter → Uninstall**.

If the phone is **Device Owner**, uninstall requires removing Device Owner first (ADB `dpm remove-active-admin` / clear device owner) — only a parent with PC access should do this. This path still does **not** wipe user data by itself.

## Factory reset

Guardian Filter **never** initiates a factory reset. Only reset the Galaxy A24 if **you** choose to, knowing it erases the phone.
