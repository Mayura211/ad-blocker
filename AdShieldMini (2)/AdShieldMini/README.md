# AdShield Mini – Milestone 1 (core prototype)

Quick Settings tile that switches Android's system **Private DNS** to a filtering
DNS-over-TLS hostname and restores the user's previous setting when turned off.
No VPN, no background service, no DNS engine, no dependencies except the Kotlin stdlib.

## Build on Windows
Prerequisites (verified against the official AGP 8.7 release notes: Gradle 8.9 minimum, JDK 17 minimum, Build Tools 34.0.0, max API 35):
1. **JDK 17 or newer** (Android Studio's bundled JBR 17/21 works). Set `JAVA_HOME`, or have `java` on PATH.
2. **Android SDK** with *Platform 35* and *Build-Tools 34.0.0* (Android Studio SDK Manager, or `sdkmanager "platforms;android-35" "build-tools;34.0.0" "platform-tools"`). Accept licences: `sdkmanager --licenses`.
3. Tell Gradle where the SDK is: create `local.properties` (see `local.properties.example`) or set `ANDROID_HOME`.
   Default location: `%LOCALAPPDATA%\Android\Sdk`.
4. Internet access on first build (downloads Gradle 8.9, AGP 8.7.3, Kotlin 2.0.21 plugin, JUnit 4.13.2).

Build (cmd or PowerShell, in this folder):
```
build-debug.bat
```
or manually: `gradlew.bat testDebugUnitTest assembleDebug`
Output: `app\build\outputs\apk\debug\app-debug.apk`

Install and grant the one-time permission (phone: Developer options + USB debugging on):
```
adb devices
adb install -r app\build\outputs\apk\debug\app-debug.apk
adb shell pm grant com.adshield.mini android.permission.WRITE_SECURE_SETTINGS
```
Then swipe down twice -> Edit -> drag the "AdShield" tile into the active tiles.
Smaller APK: `gradlew.bat assembleRelease` (R8 on; needs your own signing config).

## Behaviour / design decisions
- Tile state is derived from the live system settings (`private_dns_mode`, `private_dns_specifier`),
  never from a stored flag. ON = mode `hostname` AND specifier equals the configured hostname.
- Before enabling, the original raw mode + hostname are saved (committed to disk first).
  Disable restores exactly that. If no original was saved (user had already set our hostname
  by hand) it falls back to **Automatic**, never to Off.
- A saved original is dropped if the system setting is found changed externally, so a stale
  snapshot can never be restored later.
- Every write is read back; on mismatch the original is written back and an error is shown.
- Write order avoids ever sitting in hostname mode with a wrong/empty hostname.
- Tile is not an "active tile": Android binds it only while the panel is open, and a
  ContentObserver is registered only then (also only while the app screen is visible).
- VPN active + enabled: tile shows "On · VPN may override" (we cannot know whether the VPN's DNS bypasses Private DNS).
- ON means "the system setting is configured", NOT "the DNS server was verified reachable".
  If the provider is down or port 853 is blocked, strict mode makes lookups fail. Reachability
  checks are not in Milestone 1.
- `private_dns_*` keys are not public SDK constants; they are the Settings.Global keys the
  system Private DNS screen uses. Behaviour on OEM builds must be checked on real devices.
- Default hostname `dns.adguard-dns.com` is a placeholder: confirm its DoT support and privacy terms yourself.
- `allowBackup=false` so a saved DNS snapshot is never restored onto a different device.

## Device test plan (all NOT yet run – see status below)
Read state any time: `adb shell settings get global private_dns_mode` and `... private_dns_specifier`
1. Install; app launches; onboarding card visible; permission "not granted".
2. Tile appears in Edit list; add it; shows "Setup needed"; tapping opens the app.
3. Grant permission; "Verify permission" → granted; tile shows Off.
4. With Private DNS set to Automatic / Off / a custom host (run three times): tap tile → ON;
   `settings get` shows `hostname` + filtering host; tap again → original mode/host restored exactly.
5. Change Private DNS in system Settings while tile panel is open → tile updates live.
6. While ON, change DNS externally to Off, then tap tile → turns ON, then OFF restores "Off" (the newer original).
7. `adb shell pm revoke com.adshield.mini android.permission.WRITE_SECURE_SETTINGS` (may need app restart) → tile/app show setup state, no crash.
8. Settings: invalid hostname (`1.1.1.1`, `foo`) rejected; valid hostname while ON switches live.
9. Reboot while ON → tile still ON; toggle OFF restores original.
10. Start a VPN while ON → warning shown.
11. Test on Android 9, a current Pixel, and Samsung/Xiaomi.

## Build without installing anything (GitHub Actions)
1. Create a GitHub repository and push this whole folder (including `gradle/wrapper/gradle-wrapper.jar` and `.github/`).
2. Open the repo's **Actions** tab -> "Build debug APK" -> it runs on every push, or press **Run workflow**.
3. When the run is green, open it and download **app-debug-apk** under *Artifacts* (a zip containing `app-debug.apk`).
4. Unzip, then on the phone side: `adb install -r app-debug.apk` and
   `adb shell pm grant com.adshield.mini android.permission.WRITE_SECURE_SETTINGS`
