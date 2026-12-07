import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

function mapScreenToNormalizedCanvas(screenX, screenY, canvasWidth, canvasHeight, zoomScale = 1, panOffsetX = 0, panOffsetY = 0) {
  const safeW = Math.max(1, canvasWidth);
  const safeH = Math.max(1, canvasHeight);
  const safeZoom = Math.min(4.0, Math.max(0.5, zoomScale));
  const cx = (screenX - safeW * 0.5 - panOffsetX) / safeZoom + safeW * 0.5;
  const cy = (screenY - safeH * 0.5 - panOffsetY) / safeZoom + safeH * 0.5;
  return {
    x: Math.min(1, Math.max(0, cx / safeW)),
    y: Math.min(1, Math.max(0, cy / safeH)),
  };
}

test('v1.6.6.5 local notebook media caching & inline ImageBitmap rendering', () => {
  const notesStorage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(notesStorage, /MEDIA_DIR_NAME\s*=\s*"media"/);
  assert.match(notesStorage, /fun mediaDir\(context: Context\)/);
  assert.match(notesStorage, /fun cachePhotoAttachment\(/);
  assert.match(notesStorage, /fun loadDownsampledImageBitmap\(/);
  assert.match(notesStorage, /inJustDecodeBounds\s*=\s*true/);

  assert.match(roomsScreen, /NotesStorage\.cachePhotoAttachment/);
  assert.match(roomsScreen, /NotesStorage\.loadDownsampledImageBitmap/);
  assert.match(roomsScreen, /drawImage\(/);
});

test('v1.6.6.5 zoomed-canvas coordinate mapping & two-finger pinch/pan handoff', () => {
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(wbModel, /fun mapScreenToNormalizedCanvas\(/);
  assert.match(roomsScreen, /awaitEachGesture/);
  assert.match(roomsScreen, /pressedChanges\.size >= 2/);
  assert.match(roomsScreen, /WhiteboardModel\.mapScreenToNormalizedCanvas/);

  // 1x zoom, no pan: center maps to (0.5, 0.5)
  const p1 = mapScreenToNormalizedCanvas(500, 400, 1000, 800, 1, 0, 0);
  assert.equal(p1.x, 0.5);
  assert.equal(p1.y, 0.5);

  // 2x zoom, no pan: screen (750, 600) on 1000x800 maps to canvas (625, 500) => (0.625, 0.625)
  const p2 = mapScreenToNormalizedCanvas(750, 600, 1000, 800, 2, 0, 0);
  assert.equal(p2.x, 0.625);
  assert.equal(p2.y, 0.625);

  // 2x zoom + pan (100, -80): screen (600, 320) maps back to center (0.5, 0.5)
  const p3 = mapScreenToNormalizedCanvas(600, 320, 1000, 800, 2, 100, -80);
  assert.equal(p3.x, 0.5);
  assert.equal(p3.y, 0.5);
});

test('v1.6.6.5 one-tap Google Drive appDataFolder OAuth & Guest mode preservation', () => {
  const gradle = read('android-twa/app/build.gradle');
  const migration = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/AccountMigrationManager.kt');
  const authSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/OnboardingAuthSheet.kt');

  assert.match(gradle, /com\.google\.android\.gms:play-services-auth:21\.3\.0/);
  assert.match(gradle, /androidx\.credentials:credentials:1\.3\.0/);
  assert.match(migration, /DRIVE_APPDATA_SCOPE\s*=\s*"https:\/\/www\.googleapis\.com\/auth\/drive\.appdata"/);
  assert.match(migration, /fun requestDriveAppDataAuthorization\(/);
  assert.match(migration, /fun handleDriveAuthorizationResult\(/);
  assert.match(authSheet, /StartIntentSenderForResult/);
  assert.match(authSheet, /One-Tap Authorize Google Drive/);
  assert.match(authSheet, /Continue as Guest/);
});

test('v1.6.6.5 performance, battery, Mistake Log collapse/resolve & WebRTC/QuotaGuard hardening', () => {
  const hud = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/RadialFocusHud.kt');
  const cal = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const hist = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const webrtc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WebRtcRoomClient.kt');
  const quota = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirestoreQuotaGuard.kt');
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');

  // Radial HUD gates infiniteTransition on active running non-paused timer and caches Path
  assert.match(hud, /if \(!snapshot\.isPaused && snapshot\.isRunning\)/);
  assert.match(hud, /val tracePath = remember \{ Path\(\) \}/);

  // MistakeLogCard collapsible Show all + tap-to-resolve checkoff
  assert.match(hist, /fun toggleMistakeResolved\(/);
  assert.match(hist, /val isResolved: Boolean = false/);
  assert.match(cal, /COLLAPSED_MISTAKE_LIMIT = 3/);
  assert.match(cal, /"Show all \(\$\{summary\.mistakes\.size\}\)"/);
  assert.match(cal, /key\(entry\.key\)/);
  assert.match(cal, /TextDecoration\.LineThrough/);

  // WebRTC ICE retry on transient FAILED/DISCONNECTED & QuotaGuard remote 429 cooldown
  assert.match(webrtc, /entry\.disconnectAttempts >= 2/);
  assert.match(webrtc, /entry\.connection\.restartIce\(\)/);
  assert.match(quota, /fun tripRemoteCooldown\(/);
  assert.match(quota, /fun isCooldownActive\(/);
  assert.match(repo, /quotaGuard\.tripRemoteCooldown\(\)/);
  assert.match(vm, /repository\.lastHttpCode == 429/);
});

test('v1.6.6.5 release alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const appJs = read('src/js/app.js');
  const html = read('src/index.html');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.6.5');
  assert.equal(pkgLock.version, '1.6.6.5');
  assert.match(gradle, /versionCode 202/);
  assert.match(gradle, /versionName "1\.6\.6\.5"/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.6\.5';/);
  assert.match(appJs, /const APP_VERSION_CODE = 200;/);
  assert.match(html, /id="app-version-marker">v1\.6\.6\.5</);
  assert.match(html, /id="about-version-text">v1\.6\.6\.5 \(APK #202\)</);
  assert.match(mainAct, /\\"versionCode\\":200/);
  assert.match(mainAct, /"1\.6\.6\.5"/);
  assert.match(updater, /"1\.6\.6\.5"/);
  assert.ok(changelog.startsWith('# Changelog\n'), 'CHANGELOG.md must keep # Changelog on line 1');
  assert.match(changelog, /## v1\.6\.6\.5/);
});
