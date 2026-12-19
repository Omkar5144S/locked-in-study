# Android Observability

LockedIn / Focus uses three complementary tools, each with a single responsibility:

| Tool | Build variants | Problem it solves | Storage / Destination |
| --- | --- | --- | --- |
| `CrashLogger` | Debug + Release | Offline-first local crash reports users can share manually | On-device `filesDir/crash/` (last 20 files) |
| Firebase Crashlytics | Release (+ Debug when configured) | Aggregated crash/ANR reports, non-fatals, custom study context | Firebase Console |
| LeakCanary | Debug only | Activity, Fragment, View, and Compose memory leak detection | On-device LeakCanary notification/UI |

## Firebase Setup & Secrets

- `android-twa/app/google-services.json` is git-ignored and **never** committed or hardcoded.
- For local or CI builds with Crashlytics enabled, set the `FIREBASE_GOOGLE_SERVICES_JSON` environment variable to the raw JSON contents. `app/build.gradle` materializes it to `android-twa/app/google-services.json` and applies `com.google.gms.google-services` + `com.google.firebase.crashlytics`.
- When `google-services.json` is absent, builds still succeed and `CrashlyticsReporter` operates as a safe no-op while `CrashLogger` stays active.
- Release builds set `mappingFileUploadEnabled true` when Crashlytics is active so R8 stack traces are deobfuscated automatically.

## Firebase Project Details

- **Project ID**: Configured per environment via `FIREBASE_GOOGLE_SERVICES_JSON` (not hardcoded in source).
- **Retention**: 90 days (Firebase Crashlytics default).
- **Access**: Project owners and maintainers via Firebase Console.

## Custom Keys

`CrashlyticsReporter.updateStudyContext(...)` records 6 low-cardinality keys during active sessions:

- `currentScreen` — active navigation route
- `sessionSubject` — selected subject tag
- `activeDeck` — open revision deck ID (empty when closed)
- `streakDays` — current study streak length
- `daysToExam` — days remaining to configured exam (`-1` if unset)
- `isFocusing` — whether the Pomodoro timer is currently running

## LeakCanary Policy

- Declared via `debugImplementation 'com.squareup.leakcanary:leakcanary-android:2.14'` only.
- Configured in `app/src/debug/java/app/omkar/lockedin/DebugApplication.java` and wired via `app/src/debug/AndroidManifest.xml`.
- Not compiled into release APKs.
