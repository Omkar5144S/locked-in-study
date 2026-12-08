import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('v1.6.6.5 6-tab scrubbable floating glass dock & Notes spoke in Tactical HUD', () => {
  const dest = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInDestinations.kt');
  const navBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInNavBar.kt');
  const hud = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/RadialFocusHud.kt');
  const overlaySvc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/FocusOverlayService.kt');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(dest, /Focus\("focus"/);
  assert.match(dest, /Rooms\("rooms"/);
  assert.match(dest, /Notes\("notes"/);
  assert.match(dest, /Ai\("ai"/);
  assert.match(dest, /Usage\("usage"/);
  assert.match(dest, /Calendar\("calendar"/);

  assert.match(navBar, /detectHorizontalDragGestures/);
  assert.match(navBar, /detectTapGestures/);
  assert.match(navBar, /dampingRatio = 0\.72f/);
  assert.match(navBar, /Spring\.StiffnessMedium/);
  assert.match(navBar, /HapticFeedbackType\.TextHandleMove/);

  assert.match(hud, /OPEN_NOTES/);
  assert.match(overlaySvc, /RadialHudAction\.OPEN_NOTES/);
  assert.match(overlaySvc, /EXTRA_OPEN_DESTINATION/);
  assert.match(nativeMain, /LockedInDestination\.Notes ->/);
});

test('v1.6.6.5 de-cluttered FocusHome, 3-icon TopBar, ProfileSheet Drive Backup & non-truncating room code', () => {
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const topBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInTopBar.kt');
  const profileSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.doesNotMatch(focusHome, /Subject Notebooks & Rough-Work Pad/);
  assert.doesNotMatch(topBar, /Icons\.Rounded\.CloudSync/);
  assert.match(topBar, /Icons\.Rounded\.EmojiEvents/);
  assert.match(topBar, /Icons\.Rounded\.Headphones/);
  assert.match(topBar, /NotesTabSettingsTrigger/);
  assert.match(topBar, /onOpenGlobalSettings = onSettingsClick/);

  assert.match(profileSheet, /Icons\.Rounded\.CloudSync/);
  assert.match(profileSheet, /Google Drive appDataFolder/);
  assert.match(profileSheet, /OnboardingAuthSheet/);

  assert.match(rooms, /FlowRow\(/);
  assert.match(rooms, /text = room\.code/);
});

test('v1.6.6.5 Pro Canvas rubber-band shapes, 4-corner resize handles & smooth dot-grid zoom', () => {
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(wbModel, /enum class SelectionHandle/);
  assert.match(wbModel, /fun strokeBounds\(/);
  assert.match(wbModel, /fun hitTestSelectionHandle\(/);
  assert.match(wbModel, /fun transformStrokeByHandle\(/);
  assert.match(wbModel, /fun updateStrokeInState\(/);
  assert.match(roomsVm, /fun updateWhiteboardStroke\(/);

  assert.match(rooms, /renderStudioStroke\(/);
  assert.match(rooms, /hitTestSelectionHandle\(/);
  assert.match(rooms, /transformStrokeByHandle\(/);
  assert.match(rooms, /onZoomPan\(2\.0f, 0f, 0f\)/);
  assert.match(rooms, /onZoomPan\(1\.0f, 0f, 0f\)/);
});

test('v1.6.6.5 SteamOS-style Study-Deck landscape mode across rail, Focus & Notes', () => {
  const navBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInNavBar.kt');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(navBar, /fun LockedInLandscapeRail\(/);
  assert.match(navBar, /\.width\(60\.dp\)/);
  assert.match(navBar, /detectVerticalDragGestures/);
  assert.match(nativeMain, /WindowWidthTier\.STUDY_DECK_720/);
  assert.match(nativeMain, /LockedInLandscapeRail\(/);
  assert.match(focusHome, /WindowWidthTier\.STUDY_DECK_720/);
  assert.match(rooms, /WindowWidthTier\.STUDY_DECK_720/);
});

test('v1.6.6.5 release alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.8.0');
  assert.equal(pkgLock.version, '1.6.8.0');
  assert.match(gradle, /versionCode 210/);
  assert.match(gradle, /versionName "1\.6\.8\.0"/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.8\.0';/);
  assert.match(appJs, /const APP_VERSION_CODE = 210;/);
  assert.match(html, /id="about-version-text">v1\.6\.8\.0 \(APK #210\)</);
  assert.match(mainAct, /\\"versionCode\\":210/);
  assert.match(updater, /1\.6\.8\.0/);
  assert.match(changelog, /^## v1\.6\.8\.0/m);
});
