# Baseline Profiles

## Status (Milestone E / v3.1.3)

**Blocked locally (Option B)**: Baseline Profile generation blocked on coder env (no emulator in Termux). CUJs ready below. Needs a physical device or CI emulator runner to execute `./gradlew :app:generateBaselineProfile`.

## Status (Milestone A / v3.0.7)

**Skipped locally**: Generating a Baseline Profile (`:app:generateBaselineProfile`) requires a connected Android device or emulator (or Gradle Managed Device) running `androidx.benchmark.macro.junit4.BaselineProfileRule`. This Termux build environment has no emulator or managed device attached, so profile generation was deferred to a device/host runner with Android Emulator or physical test hardware.

No APK size delta was introduced in v3.0.7 because no generated `baseline-prof.txt` was added.

## Ready-to-Run Journeys

When generating on a host with an emulator or rooted/debuggable device:

1. Add a `:baselineprofile` `com.android.test` module targeting `:app`.
2. Record two critical user journeys (CUJs):
   - **Startup journey**: `Application.onCreate` → `NativeMainActivity` launch → `FocusHomeScreen` first frame → start Pomodoro timer.
   - **PYQ Practice journey**: Open Study → PYQ Practice → select question → submit answer → `recordAttempt` → wrong-card seeding.
3. Run:
   ```bash
   ./gradlew :app:generateBaselineProfile
   ```
4. Verify `app/src/release/generated/baselineProfiles/baseline-prof.txt` is bundled by `androidx.profileinstaller:profileinstaller:1.4.1` (already a dependency in `app/build.gradle`).
5. Record the release APK size delta and cold-start TTID delta (Macrobenchmark, 5+ iterations).
