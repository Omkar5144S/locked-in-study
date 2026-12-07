import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.7.4 GoodNotes Document Library: Subject Folders -> Chapter Notebooks -> Custom Creator', () => {
  const storage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(storage, /enum class NotebookCanvasFormat/);
  assert.match(storage, /A4_PORTRAIT/);
  assert.match(storage, /LECTURE_16_9/);
  assert.match(storage, /FLASHCARD_COMPACT/);
  assert.match(storage, /INFINITE_BOARD/);
  assert.match(storage, /data class SubjectFolderSummary/);
  assert.match(storage, /fun loadFolderSummaries/);
  assert.match(storage, /fun createDeck/);

  assert.match(vm, /enum class NotesShelfLevel \{ FOLDERS, NOTEBOOKS, CANVAS \}/);
  assert.match(vm, /fun openFolderInShelf/);
  assert.match(vm, /fun openNotebookDeck/);
  assert.match(vm, /fun navigateBackInShelf/);
  assert.match(vm, /fun createCustomNotebook/);

  assert.match(screen, /Document Shelf/);
  assert.match(screen, /New Chapter Notebook/);
  assert.match(screen, /AnimatedContent\(/);
  assert.match(screen, /goodnotes_shelf_transition/);
});

test('v1.6.7.4 Infinite Canvas Board (0.15x-5.0x) & Spatial Bounding-Box Viewport Culling', () => {
  const model = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(model, /data class StrokeBounds/);
  assert.match(model, /fun computeStrokeBounds/);
  assert.match(model, /fun isStrokeVisibleInViewport/);

  assert.match(vm, /val minZ = if \(isInfinite\) 0\.25f else 0\.5f/);
  assert.match(vm, /val maxZ = if \(isInfinite\) 5\.0f else 4\.0f/);

  assert.match(screen, /val minZoom = if \(isInfiniteBoard\) 0\.25f else 0\.5f/);
  assert.match(screen, /val maxZoom = if \(isInfiniteBoard\) 5\.0f else 4\.0f/);
  assert.match(screen, /WhiteboardModel\.isStrokeVisibleInViewport/);
  assert.match(screen, /if \(isInfiniteBoard\)/);
});

test('v1.6.7.4 Persistent NotebookUserPreferences (Smart Ink, Stylus Barrel, Grid, Palm Guard)', () => {
  const storage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(storage, /data class NotebookUserPreferences/);
  assert.match(storage, /barrelPrimaryAction/);
  assert.match(storage, /barrelDoubleTapAction/);
  assert.match(storage, /fun loadNotebookPreferences/);
  assert.match(storage, /fun saveNotebookPreferences/);

  assert.match(vm, /fun updateNotebookPreferences/);
  assert.match(screen, /Notebook Settings ⚙/);
  assert.match(screen, /Stylus Barrel Primary Button/);
  assert.match(screen, /Stylus Double-Tap Action/);
});

test('v1.6.7.4 Portrait/Landscape Desk Optimization, Rough Sheet & Accurate Shape Thumbnails', () => {
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(screen, /Configuration\.ORIENTATION_LANDSCAPE/);
  assert.match(screen, /Back to Shelf/);
  assert.match(screen, /Pinned Formula Strip/);
  assert.match(screen, /Rough Sheet \(Scratchpad\)/);
  assert.match(screen, /"rectangle" ->/);
  assert.match(screen, /"circle" ->/);
  assert.match(screen, /"line", "dashed_line", "arrow" ->/);
});

test('v1.6.7.4 Floating Focus HUD Overlay: Tap Quick-Card vs Long-Press Center Focus Ring', () => {
  const bridge = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/FocusSessionBridge.kt');
  const service = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/FocusOverlayService.kt');
  const hud = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/RadialFocusHud.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');

  assert.match(bridge, /data object AddFiveMinutes : FocusRemoteAction/);
  assert.match(bridge, /data object ToggleStrictBlocker : FocusRemoteAction/);
  assert.match(vm, /is FocusRemoteAction\.AddFiveMinutes/);
  assert.match(vm, /is FocusRemoteAction\.ToggleStrictBlocker/);

  assert.match(service, /enum class FocusOverlayMode \{ DOCKED, QUICK_CARD, CENTER_RING \}/);
  assert.match(service, /FloatingQuickControlCard\(/);
  assert.match(service, /CenterFocusRingOverlay\(/);

  assert.match(hud, /fontFeatureSettings = "tnum"/);
  assert.match(hud, /fun FloatingQuickControlCard/);
  assert.match(hud, /fun CenterFocusRingOverlay/);
  assert.match(hud, /SpringSpec<Float>/);
  assert.match(hud, /\+5m/);
  assert.match(hud, /Mistake Note/);
  assert.match(hud, /Strict ON/);
});

test('v1.6.7.4 Spring Micro-Interactions & Full Release Version Alignment (versionCode 209)', () => {
  const nav = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInNavBar.kt');
  const home = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const changelog = read('CHANGELOG.md');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');

  assert.match(nav, /nav_tab_icon_scale_/);
  assert.match(home, /animateContentSize\(/);

  assert.equal(pkg.version, '1.6.7.6');
  assert.equal(pkgLock.version, '1.6.7.6');
  assert.equal(pkgLock.packages[''].version, '1.6.7.6');
  assert.match(gradle, /versionCode 209/);
  assert.match(gradle, /versionName "1\.6\.7\.6"/);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.6</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.6 \(APK #209\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.6'/);
  assert.match(appJs, /const APP_VERSION_CODE = 209/);
  assert.match(mainAct, /"1\.6\.7\.6"/);
  assert.match(updater, /"1\.6\.7\.6"/);
  assert.ok(changelog.startsWith('# Changelog'));
  assert.match(changelog, /## v1\.6\.7\.6 — /);
});
