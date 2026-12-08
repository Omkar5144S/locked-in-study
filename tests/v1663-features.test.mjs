import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.6.5 Compose phase deferral & LazyColumn optimizations across nav, home, usage, calendar, rooms', () => {
  const modifiers = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/TactileModifiers.kt');
  const navBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInNavBar.kt');
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const usage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageScreen.kt');
  const calendar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(modifiers, /scaleState\.value/);
  assert.match(modifiers, /fun Modifier\.tactileSheetEntrance\(/);
  assert.match(modifiers, /fun Modifier\.tactileStaggeredEntrance\(/);

  assert.match(navBar, /animatedPillState\.value/);
  assert.match(navBar, /scrubScaleState\.value/);
  assert.match(navBar, /\.graphicsLayer\s*\{/);
  assert.match(navBar, /\.offset\s*\{/);

  assert.match(focusHome, /animatedProgressState\.value/);
  assert.match(focusHome, /tactileStaggeredEntrance\(/);

  assert.match(usage, /derivedStateOf/);
  assert.match(usage, /contentType\s*=\s*\{?\s*"app_usage_row"/);
  assert.match(calendar, /derivedStateOf/);
  assert.match(calendar, /contentType\s*=\s*"calendar_header"/);
  assert.match(rooms, /contentType\s*=\s*\{\s*_,\s*_\s*->\s*"public_room_row"\s*\}/);
  assert.match(rooms, /tactileStaggeredEntrance\(/);
});

test('v1.6.6.5 spatial physics transitions for tabs, sheets, and active room morph', () => {
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const profile = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const onboarding = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/OnboardingAuthSheet.kt');
  const placeholders = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(mainAct, /scaleIn\(initialScale = 0\.94f/);
  assert.match(mainAct, /scaleOut\(targetScale = 0\.94f/);
  assert.match(mainAct, /dampingRatio = 0\.74f/);
  assert.match(profile, /tactileSheetEntrance\(\)/);
  assert.match(onboarding, /tactileSheetEntrance\(\)/);
  assert.match(placeholders, /tactileSheetEntrance\(\)/);
  assert.match(rooms, /label = "active_room_morph"/);
  assert.match(rooms, /scaleIn\(initialScale = 0\.95f/);
});

test('v1.6.6.5 NotesStorage orphaned media GC, A4 2x PDF export & PdfRenderer DPP import + ML Kit imports', () => {
  const storage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  // Keep ML Kit Digital Ink 19.0.0 imports intact
  assert.match(storage, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.DigitalInkRecognition/);
  assert.match(storage, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.Ink/);

  // Orphaned media garbage collection
  assert.match(storage, /fun pruneOrphanedMedia\(/);
  assert.match(storage, /fun deleteDeck\([\s\S]*?pruneOrphanedMedia\(context\)/);

  // Offline PDF export & DPP PDF import
  assert.match(storage, /android\.graphics\.pdf\.PdfDocument/);
  assert.match(storage, /android\.graphics\.pdf\.PdfRenderer/);
  assert.match(storage, /fun exportDeckToPdf\(/);
  assert.match(storage, /595/);
  assert.match(storage, /842/);
  assert.match(storage, /exports/);
  assert.match(storage, /FileProvider\.getUriForFile/);
  assert.match(storage, /fun getPdfPageCount\(/);
  assert.match(storage, /fun importPdfPageAsMedia\(/);

  assert.match(rooms, /Share PDF/);
  assert.match(rooms, /Import PDF/);
  assert.match(rooms, /Import DPP \/ PDF Page/);
});

test('v1.6.6.5 Pro Whiteboard parity in active rooms & landscape split view', () => {
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(mainAct, /onWbUpdateStroke = roomsViewModel::updateWhiteboardStroke/);
  assert.match(rooms, /private fun DualModeWhiteboardPanel\([\s\S]*?onUpdateStroke: \(SharedStroke\) -> Unit/);
  assert.match(rooms, /WhiteboardModel\.hitTestSelectionHandle\(startPt, selectedBounds, zoomScale = latestZoom\)/);
  assert.match(rooms, /WhiteboardModel\.transformStrokeByHandle\(/);
  assert.match(rooms, /private fun ActiveRoomContent\([\s\S]*?WindowWidthTier\.STUDY_DECK_720/);
});

test('v1.6.6.5 release alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.8.1');
  assert.equal(pkgLock.version, '1.6.8.1');
  assert.match(gradle, /versionCode 211/);
  assert.match(gradle, /versionName "1\.6\.8\.1"/);
  assert.match(mainAct, /"1\.6\.8\.1"/);
  assert.match(mainAct, /\\"versionCode\\":211/);
  assert.match(updater, /"1\.6\.8\.1"/);
  assert.match(html, /v1\.6\.8\.1/);
  assert.match(html, /APK #211/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.8\.1';/);
  assert.ok(changelog.startsWith('# Changelog\n'), 'CHANGELOG.md must start with # Changelog on line 1');
  assert.match(changelog, /## v1\.6\.8\.1/);
});
