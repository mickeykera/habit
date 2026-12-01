# HabitTracker

An editorial-design habit tracking app for iOS and Android — free to sideload, zero paid developer account required. Built with SwiftUI + SwiftData (iOS), Kotlin + Jetpack Compose + Room (Android), and an optional Supabase backend for privacy-first friend competition.

## Features

- **Build & Quit habits** with daily/weekly schedules and streak tracking
- **Interactive calendar** with monthly success rate visualization
- **Friend leaderboard** — only anonymized completion stats are shared; habit names never leave your device
- **Weekly report matrix** — ruled-ledger table of habits × days
- **Local notifications** for daily reminders
- **Export/Import** data as JSON or CSV

## Sideloading (Free, No Developer Accounts)

GitHub Actions builds both platforms on every push to `main`:

### 🍏 iOS Sideloading (`.ipa`)
1. Go to **Actions** → latest workflow run → **Artifacts**
2. Download `HabitTracker-iOS-IPA` (`HabitTracker.ipa`)
3. Install using one of:
   - [**SideStore**](https://sidestore.io) — on-device, no computer needed
   - [**AltStore**](https://altstore.io) — requires a computer for initial setup
   - [**Sideloadly**](https://sideloadly.io) — cross-platform GUI tool

### 🤖 Android Sideloading (`.apk`)
1. Go to **Actions** → latest workflow run → **Artifacts**
2. Download `HabitTracker-Android-APK` (`HabitTracker.apk`)
3. Transfer or open on any Android device and tap **Install** (enable "Install unknown apps" if prompted).

---

## Quick Start

### iOS (Xcode)
```bash
# 1. Generate Xcode project
xcodegen generate

# 2. Open and run
open HabitTracker.xcodeproj
```

### Android (Android Studio / Gradle)
```bash
cd android
./gradlew assembleDebug
```

---

## Built-in Cloud Database (Supabase)

HabitTracker uses a built-in Supabase database that automatically collects and syncs user profiles, habits, completion logs, daily moods, preferences, and friend leaderboard stats — with zero server configuration required by end users.

### Setup (For Maintainers)
1. Create a free project at [supabase.com](https://supabase.com)
2. Open the **SQL Editor** in your Supabase Dashboard, paste the contents of [`supabase/schema.sql`](supabase/schema.sql), and click **Run** (this creates `profiles`, `friend_connections`, `daily_stats`, `habits`, `habit_logs`, `daily_moods`, and `user_preferences` with Row Level Security enabled)
3. Enable **Anonymous Sign-ins** so users sync automatically before creating an account: **Authentication → Providers → Anonymous Sign-ins → Enable**
4. (Optional) Enable **Email** (and disable "Confirm email" if you want instant sign-up without email verification) under **Authentication → Providers → Email**
5. Copy your **Project URL** and **anon/public key** from **Project Settings → API**
6. Either:
   - Add `SUPABASE_URL` and `SUPABASE_ANON_KEY` in **GitHub Repository → Settings → Secrets and variables → Actions** (the CI workflow injects them automatically into both `.ipa` and `.apk` builds), **OR**
   - Paste them directly into [`Sources/Config/AppConfig.swift`](Sources/Config/AppConfig.swift) and [`android/app/src/main/java/com/habittracker/app/config/AppConfig.kt`](android/app/src/main/java/com/habittracker/app/config/AppConfig.kt)

## On-Device JSON Persistence

Every habit, completion log, mood check-in, and preference is also automatically saved locally on the phone as `habit_tracker_data.json`:
- **iOS**: `Documents/habit_tracker_data.json` (accessible in the iPhone **Files** app under **On My iPhone → HabitTracker**)
- **Android**: `files/habit_tracker_data.json` (plus an accessible copy in `Android/data/com.legacy.HabitTracker/files/habit_tracker_data.json`), with manual **Export Data as JSON** and **Import JSON Backup** in **Settings → Data & Backup**

---

## Architecture

```
├── Sources/                # Native iOS App (SwiftUI + SwiftData)
│   ├── App/                # App entry point, TabView
│   ├── Theme/              # Design tokens (colors, typography)
│   ├── Models/             # SwiftData models (Habit, HabitLog, HabitStore)
│   ├── Services/           # SupabaseSyncService
│   └── Views/              # 5 tabs (Today, Calendar, Friends, Report, Settings)
├── android/                # Native Android App (Kotlin + Jetpack Compose)
│   ├── app/src/main/java/  # Compose screens, Room DB, sync service
│   └── build.gradle.kts    # Android Gradle configuration
├── supabase/
│   └── schema.sql          # Shared PostgreSQL schema & RLS policies
└── .github/workflows/
    └── build-ipa.yml       # Dual CI workflow: macOS (IPA) & Ubuntu (APK)
```

| Layer | iOS Technology | Android Technology |
|---|---|---|
| UI & State | SwiftUI + `@Observable` | Jetpack Compose + State |
| Persistence | SwiftData (local only) | Room Database (local only) |
| Cloud Sync | Supabase Swift | Supabase REST |
| Sideloading Artifact | `.ipa` (unsigned) | `.apk` (debug signed) |

## Design System

- **Editorial ruled-grid aesthetic** with hairline dividers and inset cards
- **Cobalt Blue** `#1E40AF` accent — reserved for primary actions and completion states
- **Warm Paper** `#FBFAF4` background with `#F2F1EC` card surfaces
- High contrast WCAG AA compliance across both platforms

## License

MIT
