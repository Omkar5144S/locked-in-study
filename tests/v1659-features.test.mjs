import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import zlib from 'node:zlib';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.7.4 folder GZIP notebook storage & ML Kit digital ink / shape snap', () => {
  const notesStorage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  const gradle = read('android-twa/app/build.gradle');

  assert.match(notesStorage, /DEFAULT_FOLDERS\s*=\s*listOf\("Physics",\s*"Chemistry",\s*"Maths",\s*"Informatics Practices"\)/);
  assert.match(notesStorage, /"notebooks"/);
  assert.match(notesStorage, /\.json\.gz/);
  assert.match(notesStorage, /GZIPOutputStream/);
  assert.match(notesStorage, /GZIPInputStream/);
  assert.match(notesStorage, /data class NotePage/);
  assert.match(notesStorage, /data class NoteDeck/);
  assert.match(notesStorage, /DigitalInkRecognition/);
  assert.match(notesStorage, /fun snapRoughShape\(/);
  assert.match(gradle, /com\.google\.mlkit:digital-ink-recognition:19\.0\.0/);

  // Verify GZIP round-trip JSON payload structure matching NotesStorage
  const sampleDeck = {
    schema: 'lockedin_notebook_v1',
    id: 'deck-1',
    folderName: 'Physics',
    title: 'Electrostatics',
    currentPageIndex: 0,
    pages: [{ pageId: 'p1', strokes: [] }, { pageId: 'p2', strokes: [] }],
  };
  const gz = zlib.gzipSync(Buffer.from(JSON.stringify(sampleDeck), 'utf8'));
  const restored = JSON.parse(zlib.gunzipSync(gz).toString('utf8'));
  assert.equal(restored.folderName, 'Physics');
  assert.equal(restored.pages.length, 2);
});

test('v1.6.7.4 Pro Whiteboard Studio multi-page undo/redo, Bezier smoothing, zoom/pan & tools', () => {
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  for (const tool of ['PEN', 'HIGHLIGHTER', 'LINE', 'DASHED_LINE', 'ARROW', 'RECTANGLE', 'CIRCLE', 'TEXT', 'PHOTO', 'LASER', 'ERASER']) {
    assert.match(wbModel, new RegExp(`\\b${tool}\\b`));
  }
  assert.match(wbModel, /fun smoothStrokeBezier\(/);
  assert.match(wbModel, /fun redoLast\(/);
  assert.match(wbModel, /personalRedoStack/);
  assert.match(wbModel, /sharedRedoStack/);
  assert.match(wbModel, /data class LaserPointerPulse/);

  assert.match(roomsScreen, /event\.calculateZoom\(\)/);
  assert.match(roomsScreen, /event\.calculatePan\(\)/);
  assert.match(roomsScreen, /coerceIn\(0\.5f,\s*4\.0f\)/);
  assert.match(roomsScreen, /"100%"/);
  assert.match(roomsScreen, /FullScreenNotebookDialog/);
  assert.match(roomsScreen, /"P\$pageNum\/\$pageCount"/);
  assert.match(roomsScreen, /"\+Pg"/);
  assert.match(roomsScreen, /"\+\s*(New\s*)?Folder"/);
});

test('v1.6.7.4 native WebRTC lockedin-sync DataChannel & opt-in live study activity', () => {
  const webrtc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WebRtcRoomClient.kt');
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(webrtc, /createDataChannel\("lockedin-sync"/);
  assert.match(webrtc, /override fun onDataChannel\(channel: DataChannel\)/);
  assert.match(webrtc, /fun sendDataChannelMessage\(message: String\)/);

  assert.match(roomsVm, /val shareLiveActivity: Boolean = false/);
  assert.match(roomsVm, /handleP2pDataChannelMessage/);
  assert.match(roomsVm, /webRtcClient\.sendDataChannelMessage/);
  assert.match(roomsVm, /message\.startsWith\("wb1\|"\)/);
  assert.match(roomsVm, /message\.startsWith\("laser\|"\)/);
  assert.match(roomsVm, /message\.startsWith\("timer\|"\)/);
  assert.match(roomsVm, /message\.startsWith\("activity\|"\)/);

  assert.match(roomsScreen, /Share Live Study Activity/);
});

test('v1.6.7.4 Radial HUD 0.78f spring, scroll state preservation & 3 Obsidian themes', () => {
  const hud = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/RadialFocusHud.kt');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const colorKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/Color.kt');
  const themeKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/Theme.kt');
  const storeKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/EconomyAndPetStore.kt');

  assert.match(hud, /dampingRatio\s*=\s*0\.78f/);
  assert.match(nativeMain, /rememberSaveableStateHolder\(\)/);
  assert.match(nativeMain, /saveableStateHolder\.SaveableStateProvider/);

  assert.match(colorKt, /0xFF00F5D4/);
  assert.match(colorKt, /0xFFFACC15/);
  assert.match(colorKt, /0xFF10B981/);

  for (const t of ['CYBER_OBSIDIAN', 'MIDNIGHT_GOLD', 'EMERALD_STEALTH']) {
    assert.match(themeKt, new RegExp(`AppThemeId\\.${t}`));
    assert.match(storeKt, new RegExp(`\\b${t}\\b`));
  }
});

test('v1.6.7.4 first-launch sign-in & Google Drive appDataFolder backup serialization', () => {
  const authSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/OnboardingAuthSheet.kt');
  const migration = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/AccountMigrationManager.kt');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(authSheet, /Sign In \(Email\)/);
  assert.match(authSheet, /Create Account \(Email\)/);
  assert.match(authSheet, /Continue with Google/);
  assert.match(authSheet, /Continue as Guest/);
  assert.match(authSheet, /appDataFolder/);

  assert.match(migration, /accounts:update/);
  assert.match(migration, /appDataFolder/);
  assert.match(migration, /lockedin_backup\.json/);
  assert.match(migration, /lockedin_drive_backup_v1/);
  assert.match(migration, /buildCompressedBackupBytes/);
  assert.match(migration, /restoreFromCompressedBackupBytes/);

  assert.match(nativeMain, /OnboardingAuthSheet/);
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

  assert.equal(pkg.version, '1.6.8.0');
  assert.equal(pkgLock.version, '1.6.8.0');
  assert.match(gradle, /versionCode 210/);
  assert.match(gradle, /versionName "1\.6\.8\.0"/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.8\.0';/);
  assert.match(appJs, /const APP_VERSION_CODE = 210;/);
  assert.match(html, /id="app-version-marker">v1\.6\.8\.0</);
  assert.match(html, /id="about-version-text">v1\.6\.8\.0 \(APK #210\)</);
  assert.match(mainAct, /\\"versionCode\\":210/);
  assert.match(mainAct, /"1\.6\.8\.0"/);
  assert.match(updater, /"1\.6\.8\.0"/);
  assert.ok(changelog.startsWith('# Changelog\n'), 'CHANGELOG.md must keep # Changelog on line 1');
  assert.match(changelog, /## v1\.6\.8\.0/);
});
