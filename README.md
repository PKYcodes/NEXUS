# NEXUS — Attendance Management App

**NEXUS** is a native Android Attendance Management application built with **Kotlin**, **Jetpack Compose**, **Material 3**, **MVVM**, **Room**, and **DataStore**, designed around an **Aurora Liquid Glass** interface with complete **Dark** and **Light** themes.

## Key Features

- **Aurora Liquid Glass UI**: Deep navy (`#080D24`) and violet aurora backdrops with translucent frosted glass cards, luminous edge reflections, floating bottom navigation, and API-aware blur (`Modifier.blur` on Android 12+ background layers only, smooth radial gradient fallback on Android 8–11 so text stays crisp).
- **Complete Screen Suite (10 Screens)**:
  - **Splash Screen**: Animated NEXUS logo and aurora backdrop with automatic session routing.
  - **Login Screen**: Email / Employee ID + password validation, show/hide password, Remember Me, local SHA-256 auth (zero hardcoded credentials), and local password reset dialog.
  - **Dashboard**: Greeting, profile avatar, today's status, large Check-In / Check-Out trigger, KPI cards, monthly progress bar, quick actions, and recent activity.
  - **Attendance / Punch Screen**: Live clock, animated punch ring, check-in/out timestamps, live working duration, confirmation dialog, duplicate-punch protection, and optional foreground-only GPS verification with transparent permission rationale.
  - **Calendar Screen**: Monthly grid with Present, Late, Absent, Leave, Holiday, and Weekly-Off indicators; tap any date for full details.
  - **History Screen**: Full attendance log with keyword search, date/month filters, and status filter chips.
  - **Reports Screen**: Monthly & yearly attendance analytics, native Compose ring & bar charts, working hours summary, and one-tap **PDF** (`PdfDocument`) and **CSV** export via `FileProvider`.
  - **Leave Management**: Apply for leave with type chips, Material 3 DatePicker dialogs, reason validation, leave history, and cancel pending requests.
  - **Profile Screen**: Employee details and validated inline editing persisted in DataStore.
  - **Settings Screen**: Dark / Light / System theme switcher, notification & location permission controls, security lock preference, **Configurable Attendance Rules** editor (office start/end, grace period, late threshold, min working hours, break duration, weekly offs, GPS toggle), opt-in **Demo Mode**, app info, and logout.
- **No Fake Statistics**: Real mode displays strictly saved Room records. Sample data is only populated when **Demo Mode** is explicitly enabled in Settings, and every sample record is tagged (`isDemo = true`) and cleanly removed when Demo Mode is disabled.

## Architecture

```text
app/src/main/java/com/nexus/attendance/
├── app/            # Manual DI container (AppContainer)
├── core/util/      # DateTimeUtils, LocationHelper, NotificationHelper, ReportExporter
├── data/
│   ├── local/      # Room (NexusDatabase, Entities, Daos), DataStore (PreferencesManager), DemoDataSeeder
│   └── repository/ # NexusRepositoryImpl
├── domain/
│   ├── logic/      # AttendanceCalculator, Validators (pure Kotlin, unit-tested)
│   ├── model/      # AttendanceRecord, AttendanceRules, LeaveRequest, Reports, UserProfile
│   └── repository/ # NexusRepository interface
├── feature/        # auth, dashboard, attendance, calendar, history, reports, leave, profile, settings
├── navigation/     # Routes, NexusNavGraph, FloatingGlassBottomBar
└── ui/             # Aurora Liquid Glass Theme (Color, Type, Theme) & AuroraGlassComponents
```

## Tech Stack

- **Language**: Kotlin 2.0.21
- **UI**: Jetpack Compose (BOM `2024.10.01`), Material 3, Navigation Compose `2.8.4`
- **Persistence**: Room `2.6.1` (KSP), DataStore Preferences `1.1.1`
- **SDK Targets**: `minSdk = 26`, `targetSdk = 35`, `compileSdk = 35`, Java 17
- **Build System**: Gradle Kotlin DSL (`gradle/libs.versions.toml`, Gradle `8.9`, AGP `8.7.3`)

## Building the APK

### Option 1: GitHub Actions (Recommended — Zero Local Setup)
1. Push this repository to GitHub on `main` or `master`.
2. Open the **Actions** tab → **NEXUS Android CI & APK Build**.
3. Once the workflow finishes, download **`NEXUS-debug-apk`** from the workflow run's **Artifacts** section.

### Option 2: Android Studio
1. Open the `nexus-attendance` folder in **Android Studio Ladybug (2024.2) or newer** with JDK 17.
2. Allow Gradle Sync to download dependencies.
3. Run **Build → Build Bundle(s) / APK(s) → Build APK(s)** or run directly on an emulator/device.

### Option 3: Command Line (with Gradle 8.9 & Android SDK installed)
```bash
gradle testDebugUnitTest
gradle assembleDebug
```
The Debug APK is output to `app/build/outputs/apk/debug/app-debug.apk`.

### Release Build Signing
Set the following environment variables before running `gradle assembleRelease`:
- `NEXUS_KEYSTORE_PATH`
- `NEXUS_KEYSTORE_PASSWORD`
- `NEXUS_KEY_ALIAS`
- `NEXUS_KEY_PASSWORD`
