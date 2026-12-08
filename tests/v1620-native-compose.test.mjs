import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.2.1 Gradle and Compose toolchain invariants', () => {
  const rootGradle = read('android-twa/build.gradle');
  const appGradle = read('android-twa/app/build.gradle');
  const manifest = read('android-twa/app/src/main/AndroidManifest.xml');

  assert.match(rootGradle, /kotlin-gradle-plugin/);
  assert.match(rootGradle, /compose-compiler-gradle-plugin/);
  assert.match(appGradle, /id 'org.jetbrains\.kotlin\.android'/);
  assert.match(appGradle, /id 'org.jetbrains\.kotlin\.plugin\.compose'/);
  assert.match(appGradle, /compose true/);
  assert.match(appGradle, /minSdkVersion 26/);
  assert.match(appGradle, /targetSdkVersion 35/);
  assert.match(appGradle, /versionCode 211/);
  assert.match(appGradle, /versionName "1\.6\.8\.1"/);
  assert.match(appGradle, /minifyEnabled true/);
  assert.match(appGradle, /shrinkResources true/);
  assert.match(appGradle, /androidx\.profileinstaller:profileinstaller/);

  for (const perm of [
    'SYSTEM_ALERT_WINDOW',
    'PACKAGE_USAGE_STATS',
    'BIND_ACCESSIBILITY_SERVICE',
    'REQUEST_INSTALL_PACKAGES',
    'INTERNET',
    'FOREGROUND_SERVICE',
    'POST_NOTIFICATIONS'
  ]) {
    assert.match(manifest, new RegExp(perm));
  }
  assert.match(manifest, /android:name="\.nativeui\.NativeMainActivity"/);
  assert.match(manifest, /androidx\.core\.content\.FileProvider/);
});

test('v1.6.2.1 Native Compose theme, 3-anchor bar, 4-tab nav, Home Focus & Arluna', () => {
  const colorKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/Color.kt');
  const topBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInTopBar.kt');
  const navBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInDestinations.kt');
  const homeScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const viewModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const arluna = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/ArlunaCanvasPet.kt');
  const entryGate = read('android-twa/app/src/main/java/app/omkar/lockedin/EntryGateActivity.java');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const settings = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');

  assert.match(colorKt, /0xFF090A0F/);
  assert.match(colorKt, /0xFF6366F1/);
  assert.match(topBar, /LOCKED-IN/);
  assert.match(navBar, /Focus\("focus"/);
  assert.match(navBar, /Usage\("usage"/);
  assert.match(navBar, /Rooms\("rooms"/);
  assert.match(navBar, /Calendar\("calendar"/);
  assert.match(homeScreen, /Strict Focus Mode/);
  assert.match(viewModel, /Pomodoro 25m/);
  assert.match(viewModel, /Deep Work 50m/);
  assert.match(viewModel, /FocusAccessibilityService/);
  assert.match(arluna, /detectDragGestures/);
  assert.match(arluna, /MAX_VELOCITY = 2400f/);
  assert.match(arluna, /isFinite\(\)/);
  assert.match(entryGate, /NativeMainActivity\.class/);
  assert.doesNotMatch(settings, /Legacy Web View \(Fallback\)/);
  assert.match(nativeMain, /StreamingApkUpdater/);
});
