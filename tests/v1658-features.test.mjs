import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.7.4 tactile spring tab transitions and press-resistance modifiers', () => {
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const tactile = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/TactileModifiers.kt');
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(nativeMain, /AnimatedContent\(/);
  assert.match(nativeMain, /dampingRatio\s*=\s*0\.74f/);
  assert.match(nativeMain, /Spring\.StiffnessMediumLow/);
  assert.match(nativeMain, /slideInHorizontally/);
  assert.match(nativeMain, /slideOutHorizontally/);

  assert.match(tactile, /fun Modifier\.tactilePressResistance\(pressedScale: Float = 0\.97f\)/);
  assert.match(tactile, /spring\(dampingRatio\s*=\s*0\.64f\)/);

  assert.match(focusHome, /\.tactilePressResistance\(\)/);
  assert.match(roomsScreen, /\.tactilePressResistance\(\)/);
});

test('v1.6.7.4 instant room joining loader, duplicate-tap guard, and live connection badge', () => {
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(roomsVm, /val enteringStatusText: String = "Joining room\.\.\."/);
  assert.match(roomsVm, /if \(state\.isEnteringRoom\) return/);
  assert.match(roomsVm, /Creating room • Connecting P2P\.\.\./);
  assert.match(roomsVm, /Joining room • Connecting P2P\.\.\./);

  assert.match(roomsScreen, /uiState\.enteringStatusText/);
  assert.match(roomsScreen, /Connected • P2P/);
  assert.match(roomsScreen, /"Syncing"/);
  assert.match(roomsScreen, /"Offline Fallback"/);
});

test('v1.6.7.4 Mistake Log pace restricts avgSecondsPerQuestion to sessions with questionsSolved > 0', () => {
  const historyStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');

  assert.match(historyStore, /\.filter\s*\{\s*it\.questionsSolved\s*>\s*0\s*\}/);
  assert.match(historyStore, /questionSessionSeconds\s*\/\s*totalQuestions/);
});

test('v1.6.7.4 version alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const appJs = read('src/js/app.js');
  const html = read('src/index.html');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.7.6');
  assert.equal(pkgLock.version, '1.6.7.6');
  assert.match(gradle, /versionCode 209/);
  assert.match(gradle, /versionName "1\.6\.7\.6"/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.6';/);
  assert.match(appJs, /const APP_VERSION_CODE = 209;/);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.6</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.6 \(APK #209\)</);
  assert.match(mainAct, /\\"versionCode\\":209/);
  assert.match(mainAct, /"1\.6\.7\.6"/);
  assert.match(updater, /"1\.6\.7\.6"/);
  assert.ok(changelog.startsWith('# Changelog\n'), 'CHANGELOG.md must keep # Changelog on line 1');
  assert.match(changelog, /## v1\.6\.7\.6/);
});
