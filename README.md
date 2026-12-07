# AKApower: per-app data and battery widget

A personal Android app and home-screen widget for a **TECNO CAMON 30 running stock HiOS**
(it works on any Android 8.0+ phone). It shows:

- **Per-app Wi-Fi and mobile data** (Today / Last 7 days / This month), sortable by Wi-Fi,
  mobile or total, with download and upload shown separately for each app.
- **Battery level and charging state**, plus a **Battery usage** button that opens Android's
  own battery screen. Per-app battery figures stay in that system screen. This app never
  estimates them.
- A resizable **4×2 widget** with battery, today's top 3 apps (Wi-Fi and Mobile columns), the
  last refresh time, a refresh button, a Battery usage shortcut, and a setup button when
  permission is missing.

It uses only public Android APIs. It needs no root, ADB, Shizuku, hidden APIs, or
Accessibility access. It has **no internet permission**, no account, no backend, and no analytics.
All records stay in the app's private storage on the phone, and cloud backup is disabled.

## Screenshots

Rendered from the real code with sample data (see "Automated tests" below). On your phone,
colours follow your wallpaper (Material You), and real app icons replace the "#" placeholders.

| Widget 4×2 (light) | Widget 4×2 (dark) | Widget at minimum size |
|---|---|---|
| ![](docs/screenshots/widget_4x2_light.png) | ![](docs/screenshots/widget_4x2_dark.png) | ![](docs/screenshots/widget_min_250x110.png) |

| Main list | Dark mode | App detail | Usage Access off |
|---|---|---|---|
| ![](docs/screenshots/app_main_light.png) | ![](docs/screenshots/app_main_dark.png) | ![](docs/screenshots/app_detail.png) | ![](docs/screenshots/app_permission_off.png) |

More renders are in `docs/screenshots/`: narrow and 4×3 widget sizes, the setup-needed and
stale/failed widget states, and the onboarding screen.

---

## Requirements

| Item | Value |
|---|---|
| Minimum Android | **8.0 (API 26)**. The CAMON 30 ships with Android 14 (API 34). |
| Target / compile SDK | 35 (Android 15) |
| Language / UI | Kotlin 2.1.21, Jetpack Compose (BOM 2024.12.01, Material 3) |
| Widget | Jetpack Glance 1.1.1 (`glance-appwidget`, `glance-material3`) |
| Background work | WorkManager 2.10.0 |
| Build tools | Android Gradle Plugin 8.9.3, Gradle 8.14.3 (wrapper included), **JDK 17 or newer** |
| IDE (optional) | Android Studio Ladybug Feature Drop (2024.2.2) or newer |

The app reads the Android version at runtime (`Build.VERSION.SDK_INT`). If HiOS updates your
phone to a newer Android version, it uses the matching API paths automatically. The version it
detects is printed at the bottom of the main screen.

These library versions are stable and were verified to build together. Android Studio may offer
newer versions. You can ignore that, or upgrade one library at a time and rebuild after each.

---

## 1. Build the APK

### Option A: Android Studio (easiest)

1. Install [Android Studio](https://developer.android.com/studio).
2. **File › Open** and select this project folder (`AKApower`).
3. Wait for "Gradle sync" to finish. The first time, it downloads several hundred MB.
4. Menu **Build › Build App Bundle(s) / APK(s) › Build APK(s)**.
5. When it finishes, click **locate**. The file is
   `app/build/outputs/apk/debug/app-debug.apk`.

### Option B: Command line

Install JDK 17+ and the Android SDK (Studio installs both). Then, in the project folder:

```bash
# Tell Gradle where the SDK is (Studio writes this file for you)
echo "sdk.dir=/path/to/Android/Sdk" > local.properties     # Windows: sdk.dir=C\:\\Users\\YOU\\AppData\\Local\\Android\\Sdk

./gradlew assembleDebug           # Windows: gradlew.bat assembleDebug
./gradlew testDebugUnitTest       # optional: run the unit tests
```

The output is `app/build/outputs/apk/debug/app-debug.apk`.

A prebuilt debug APK is included at **`apk/AKApower-debug.apk`**. It is signed with a different
debug key than your own build. If you switch between the prebuilt APK and your own build,
uninstall the app first, or Android will report "App not installed".

---

## 2. Install on the phone (no ADB needed)

1. Copy `app-debug.apk` to the phone (USB file transfer, Google Drive, Bluetooth, or a
   message to yourself).
2. On the phone, open **Files** (or File Manager) and tap the APK.
3. HiOS asks you to allow installs from this source. Tap **Settings**, turn on
   **Allow from this source** for the Files app, then press Back.
4. Tap **Install**. If Play Protect warns about an unknown app, tap **More details ›
   Install anyway**. This warning is normal for a personal debug build.
5. Open **AKApower**.

## 3. Grant Usage Access

On first launch the app explains why it needs Usage Access.

1. Tap **Open Usage Access settings**.
2. Find **AKApower** in the list and tap it. On some HiOS versions the app's page opens directly.
3. Turn on **Permit usage access**. The wording may differ slightly.
4. Press **Back**. The app rechecks the permission and loads your data.

### If you see "App was denied access" or "Restricted setting"

This is expected on Android 13 and newer. Android blocks sensitive permissions such as Usage
Access for apps installed from an APK file until you allow them once:

1. Tap **Close** on the dialog.
2. Open **Settings › Apps › AKApower**. You can also long-press the app icon and tap **App info**,
   or use the app's **Open App info** button.
3. Tap **⋮** (top-right), then **Allow restricted settings**, and confirm with your PIN or fingerprint.
   The ⋮ option only appears after Android has denied access once.
4. Go back to **Usage access › AKApower** and turn it on.

You only need to do this once per install. If you uninstall and reinstall, repeat it.

If HiOS opens the main Settings screen instead, search Settings for **Usage access**.
Without the permission, the battery card still works, and the app and widget show a
**Set up** button.

## 4. Add the widget on the HiOS launcher

1. Go to the home screen and **long-press an empty spot**.
2. Tap **Widgets**.
3. Scroll to **AKApower** (or search for it) and find **Data & battery**.
4. Long-press it and drag it onto the home screen. It targets **4×2**.
5. To resize it, long-press the widget and drag the handles. Larger sizes use bigger text.

Widget controls:

| Tap | Action |
|---|---|
| ⚡ battery icon | Opens Android's Battery usage screen. If HiOS has none, it opens Settings and tells you to search for "Battery usage". |
| ↻ | Refreshes now. The footer shows "refreshing…". |
| Anywhere else | Opens the full data list in the app |
| **Set up** (only when permission is missing) | Opens the app's Usage Access setup |

### Make background refresh reliable on HiOS

The widget refreshes itself about every 30 minutes on a best-effort schedule, and only while a
widget is on the home screen. HiOS battery management can delay or block that. Menu names vary between HiOS versions. If the
"Updated" time on the widget often goes stale, do any of these:

- **Settings › Battery › App battery management** (or **Power saving › App launch**):
  set AKApower to **Manual** and allow **Auto-launch** and **Run in background**.
- Open **Phone Master** and exclude AKApower from cleanup and "Lock screen cleanup".
- In the recent-apps screen, lock AKApower (swipe down on its card, or tap the lock icon).

The ↻ button and opening the app always refresh immediately. The footer shows
"may be out of date" when data is more than 90 minutes old.

---

## How the numbers work

- Data comes from Android's **`NetworkStatsManager.querySummary()`**, which is the same source as
  Settings › Data usage. Wi-Fi and mobile are queried separately, off the main thread.
- **Mobile data = all SIMs combined.** The subscriber ID is passed as `null`, which on Android
  10+ means "all mobile networks", so the app needs no phone-state permission.
- **Per UID, counted once.** Android records traffic per app UID. The app sums every bucket of a
  UID exactly once and never mixes in device-level or per-tag queries, which would overlap.
  Packages that share a UID (for example, some system packages) appear as **one grouped row**,
  because Android can't split their traffic. You can see the package list on the detail screen.
- **Rows that can't be named are kept**, labelled as *System · UID n*, *Name unavailable ·
  UID n*, **Removed apps** (uninstalled apps), or **Hotspot & tethering**. Their bytes count
  toward the totals.
- **0 B vs —**: "0 B" means Android reported zero. "—" means that network's statistics
  couldn't be read. A refresh that fails keeps the previous data and shows the error and time.
  Missing permission shows a separate setup card.
- **Statistics can arrive late.** Android often publishes recent traffic after a delay (it can
  take up to about 2 hours on some builds). A download you just finished may not show yet.
- Ranges use your phone's time zone. **Today** starts at midnight. **Last 7 days** is today plus
  the previous 6 days. **This month** starts on the 1st. Android stores history in time buckets,
  so range edges are approximate, as they are in Settings.
- Sizes use decimal units (1 MB = 1,000,000 bytes), like Android's own screens.

---

## Automated tests

`./gradlew testDebugUnitTest` runs 46 JVM tests (Robolectric, simulating Android 14 / API 34):

- **Data query:** Wi-Fi and mobile are queried separately with a `null` subscriber ID. A failure
  on one network marks only that network "unavailable", and its partial numbers are discarded.
  Both failing counts as a failed refresh. Missing or mid-query-revoked permission is reported as
  a permission problem, not as a failure. No traffic gives a real zero.
- **Per-UID totals:** buckets are summed exactly once, and special UIDs (removed apps, tethering,
  root) are preserved.
- **App names:** single app, shared UID (grouped), system, removed, tethering and unknown UIDs.
- **Usage Access check:** follows AppOps allowed, ignored and default modes, including revocation.
- **Battery:** level and charging state parsing. The Battery usage button opens the system screen,
  or falls back to Settings with a "search for Battery usage" hint.
- **Cache:** JSON save/load round trip.
- **Widget:** content and button wiring (Battery usage, Refresh, open app, Set up). It also checks
  "0 B" vs "—", the stale and failed flags, yesterday's data not being labelled Today, and that the
  110 dp compact layout fits all 3 rows.
- **Background work:** the first widget schedules the ~30-minute work, and removing the last one
  cancels it. A revoked permission is recorded. A failed refresh keeps the old data and retries.
- **Screenshots:** the real screens and real widget `RemoteViews` are rendered to `docs/screenshots/`.

These tests can't stand in for the phone: Robolectric has no real network statistics, HiOS
launcher, or HiOS Settings. That's what the checklist below is for.

---

## Phone test checklist

Use the app's **Today** view. After each step, tap ↻ in the app or on the widget. If a number
hasn't changed yet, wait 15–30 minutes and refresh again, because Android publishes stats with a delay.

### Wi-Fi attribution
- [ ] Write down a test app's (for example, Chrome's) **Wi-Fi** and **Mobile** values.
- [ ] With **Wi-Fi on**, use that app to download something large (about 100 MB or more).
- [ ] Refresh. That app's **Wi-Fi** value rises by roughly the download size, and its **Mobile**
      value doesn't change.
- [ ] Open the app's detail screen. **Download** under Wi-Fi accounts for most of the increase.

### Mobile-data attribution
- [ ] **Turn Wi-Fi off** and keep mobile data on.
- [ ] Download something with the same app (about 20–50 MB is enough).
- [ ] Refresh. Its **Mobile** value rises and its **Wi-Fi** value doesn't change.
- [ ] Compare with **Settings › Network › Data usage › Mobile data usage** for that app. The
      numbers should be close. Settings may round, or cover a different billing-cycle window.
- [ ] If you use two SIMs, repeat on SIM 2. The app's Mobile number includes both SIMs.

### Permission revocation
- [ ] Open **Settings › Usage access › AKApower** and turn it **off**.
- [ ] Return to the app. The "Usage Access is off" card with a button appears.
- [ ] The widget shows **Set up** after you tap ↻, or within about 30 minutes.
- [ ] Turn access back on through the app's button and press Back. Data loads again, and the
      widget returns to the list after ↻.
- [ ] On a fresh install, turning on Usage Access shows "App was denied access". Follow the
      app's **Open App info** steps (⋮ › Allow restricted settings), then turning it on succeeds.
- [ ] On the first-launch screen, deny once (return without turning access on). The app says
      "Usage Access is still off".

### Manual refresh and widget
- [ ] Tap ↻ on the widget. The footer briefly shows "refreshing…" and then a new "Updated" time.
- [ ] Tap the app's top-bar ↻. "Last successful refresh" updates.
- [ ] Put the phone in airplane mode and refresh. Data still loads, because it's read from
      Android, not the internet.
- [ ] Resize the widget to 3×2, 4×2 and 4×3. The text stays readable and nothing overlaps.
- [ ] Switch the system to **dark mode** and back. The widget and app change theme.
- [ ] Leave the widget overnight. The next day, the title reads "Today" again after a refresh.
      If it shows "From <date>", the data is from an earlier day and needs ↻.
- [ ] Remove the widget, then add it again. It draws the last data immediately and refreshes on its own.

### Battery
- [ ] Plug in a charger. The app's battery card shows "Charging · USB" or "Charging · AC"
      within seconds. The widget updates on its next refresh or when you tap ↻.
- [ ] Tap **Battery usage** in the app, then the ⚡ icon on the widget. Android/HiOS's battery
      usage screen opens. If a "search for Battery usage" message appears instead, write it down,
      because it means HiOS doesn't handle `ACTION_POWER_USAGE_SUMMARY`.

---

## Project layout

```
app/src/main/java/com/akapower/monitor/
  AkaPowerApp.kt            app start: keeps widget refresh schedule in sync
  MainActivity.kt           Compose host
  DeviceInfo.kt             runtime Android version / device info
  data/
    NetworkUsageQuery.kt    NetworkStatsManager queries (Wi-Fi, mobile, null subscriber)
    UsageAccumulator.kt     per-UID summing without double counting (unit-tested)
    UidLabelResolver.kt     UID -> app name / grouped / system / removed / tethering
    UsageAccess.kt          permission check (AppOps) + opening Usage Access settings
    UsageCache.kt           on-phone JSON cache for instant widget rendering
    Models.kt, TimeRanges.kt, Formatters.kt
  battery/
    BatteryReader.kt        level + charging state (ACTION_BATTERY_CHANGED, BatteryManager)
    BatteryUsageLauncher.kt ACTION_POWER_USAGE_SUMMARY with Settings fallback + hint
    BatteryUsageActivity.kt invisible trampoline for the widget button
  widget/
    UsageWidget.kt          Glance UI (responsive, light/dark)
    UsageWidgetReceiver.kt  schedules on first widget, cancels on last removal
    RefreshAction.kt        ↻ button
  work/
    UsageRefreshWorker.kt   refreshes today's data + battery, redraws widgets
    RefreshScheduler.kt     30-minute periodic + on-demand work
  ui/                       Compose screens (onboarding, list, detail)
```

## Permissions used

| Permission | Why |
|---|---|
| `PACKAGE_USAGE_STATS` (Usage access, granted by you in Settings) | Read per-app network statistics |
| `QUERY_ALL_PACKAGES` | Turn each UID into an app name on Android 11+ (personal sideload build) |

WorkManager (Google's background-job library) also adds `WAKE_LOCK`, `RECEIVE_BOOT_COMPLETED`,
`ACCESS_NETWORK_STATE` and `FOREGROUND_SERVICE` so scheduled refreshes survive reboots. None of
them allows sending data anywhere. There is no `INTERNET` permission.
