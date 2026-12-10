import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');
const exists = (rel) => fs.existsSync(path.join(root, rel));

test('R0 Step 4: vite.config.js uses env-driven BASE_PATH', () => {
  const vite = read('vite.config.js');
  assert.match(vite, /process\.env\.BASE_PATH\s*\|\|\s*'\/locked-in-study\/'/);
  assert.match(vite, /base:\s*BASE/);
});

test('R0 Step 5: Android WebView/TWA shell is completely removed', () => {
  assert.equal(exists('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java'), false);
  assert.equal(exists('android-twa/app/src/main/java/app/omkar/lockedin/LauncherActivity.java'), false);
  assert.equal(exists('android-twa/app/src/main/java/app/omkar/lockedin/DelegationService.java'), false);
  assert.equal(exists('android-twa/app/src/main/assets/locked-in-study'), false);

  const manifest = read('android-twa/app/src/main/AndroidManifest.xml');
  assert.doesNotMatch(manifest, /\bLauncherActivity\b|\bMainActivity\b|\bDelegationService\b|\bWebViewFallbackActivity\b|\bManageDataLauncherActivity\b/);

  const gradle = read('android-twa/app/build.gradle');
  assert.doesNotMatch(gradle, /androidbrowserhelper|androidx\.webkit:webkit|twaManifest/);

  for (const rel of [
    'android-twa/app/src/main/java/app/omkar/lockedin/AppPickerActivity.java',
    'android-twa/app/src/main/java/app/omkar/lockedin/FocusBridgeActivity.java',
    'android-twa/app/src/main/java/app/omkar/lockedin/FocusMonitorService.java',
    'android-twa/app/src/main/java/app/omkar/lockedin/OnboardingActivity.java',
    'android-twa/app/src/main/java/app/omkar/lockedin/FocusOverlayActivity.java',
    'android-twa/app/src/main/java/app/omkar/lockedin/FocusTimerWidgetProvider.java'
  ]) {
    const src = read(rel);
    assert.doesNotMatch(src, /\bLauncherActivity\.class|\bMainActivity\.class/);
    assert.match(src, /NativeMainActivity\.class/);
  }
});

test('R0 Step 6: APK size reduction invariants (ABI splits & material-icons-core)', () => {
  const gradle = read('android-twa/app/build.gradle');
  assert.match(gradle, /splits\s*\{\s*abi\s*\{[\s\S]*?include\s+'arm64-v8a',\s*'armeabi-v7a'/);
  assert.doesNotMatch(gradle, /material-icons-extended/);
  assert.match(gradle, /material-icons-core/);
});

test('R0 Step 7: Offline-first CrashLogger & ProfileSheet crash visibility', () => {
  const crashLogger = read('android-twa/app/src/main/java/app/omkar/lockedin/CrashLogger.java');
  assert.match(crashLogger, /Thread\.setDefaultUncaughtExceptionHandler/);
  assert.match(crashLogger, /MAX_CRASH_FILES\s*=\s*20/);
  assert.match(crashLogger, /getLastCrashDateWithinDays/);

  const app = read('android-twa/app/src/main/java/app/omkar/lockedin/Application.java');
  assert.match(app, /CrashLogger\.install\(this\)/);

  const filepaths = read('android-twa/app/src/main/res/xml/filepaths.xml');
  assert.match(filepaths, /path="crash\/"/);

  const profileSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  assert.match(profileSheet, /Share crash log/);
  assert.match(profileSheet, /Last crash:/);
});

test('R0 Step 3: StreamingApkUpdater & android-release.yml use static latest.json + SHA-256 verification', () => {
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  assert.match(updater, /https:\/\/github\.com\/Omkar5144S\/locked-in-study\/releases\/latest\/download\/latest\.json/);
  assert.match(updater, /parseLatestManifestJson/);
  assert.match(updater, /verifyFileSha256/);
  assert.match(updater, /SHA-256/);

  const releaseYml = read('.github/workflows/android-release.yml');
  assert.match(releaseYml, /app-arm64-v8a-release\.apk/);
  assert.match(releaseYml, /cat > latest\.json/);
  assert.match(releaseYml, /latest\.json/);
});
