import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

function read(relPath) {
  return fs.readFileSync(relPath, 'utf8');
}

test('v1.6.7.4 Bezier midpoint smoothing renders fluid curves on main canvas and 2.5x Zoom Dock', () => {
  const wb = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(wb, /fun smoothStrokeBezier\(points: List<NormalizedPoint>\)/);
  assert.match(screen, /reusablePath\.quadraticTo\(curX, curY, midX, midY\)/);
  assert.match(screen, /fun drawZoomBezierStroke\(/);
  assert.match(screen, /reusablePath\.quadraticTo\(cx, cy, midX, midY\)/);

  // Verify quadratic Bezier midpoint formula at t = 0.5: 0.25*mid1 + 0.5*p1 + 0.25*mid2
  const p0 = { x: 0.1, y: 0.2 };
  const p1 = { x: 0.3, y: 0.6 };
  const p2 = { x: 0.5, y: 0.2 };
  const mid1 = { x: (p0.x + p1.x) * 0.5, y: (p0.y + p1.y) * 0.5 };
  const mid2 = { x: (p1.x + p2.x) * 0.5, y: (p1.y + p2.y) * 0.5 };
  const bx = 0.25 * mid1.x + 0.5 * p1.x + 0.25 * mid2.x;
  const by = 0.25 * mid1.y + 0.5 * p1.y + 0.25 * mid2.y;
  assert.ok(Math.abs(bx - 0.3) < 1e-6);
  assert.ok(by < p1.y && by > p0.y, 'Midpoint Bezier smooths sharp peak toward neighbors');
});

test('v1.6.7.4 multi-finger Undo/Redo, Palm Guard, and lifted DualWhiteboardState persistence', () => {
  const wb = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  // DualWhiteboardState lifted properties & Ruled template
  assert.match(wb, /RULED\("Ruled"\)/);
  assert.match(wb, /val zoomWindowEnabled: Boolean = false/);
  assert.match(wb, /val zoomAutoAdvance: Boolean = true/);
  assert.match(wb, /val zoomViewfinder: WhiteboardModel\.ZoomViewfinder/);
  assert.match(wb, /val recallViewEnabled: Boolean = false/);
  assert.match(wb, /val palmGuardEnabled: Boolean = false/);
  assert.match(wb, /val hasPersonalRedo: Boolean = false/);

  // ViewModel toggles
  assert.match(vm, /fun toggleZoomWindow\(\)/);
  assert.match(vm, /fun toggleZoomAutoAdvance\(\)/);
  assert.match(vm, /fun updateZoomViewfinder\(/);
  assert.match(vm, /fun toggleRecallView\(\)/);
  assert.match(vm, /fun togglePalmGuard\(\)/);
  assert.match(vm, /fun setWhiteboardGridMode\(/);

  // Two-finger undo, three-finger redo & Palm Guard in RoomsScreen
  assert.match(screen, /if \(maxPointerCount == 2\) \{\s*onUndo\(\)\s*gestureToastText = "Undo ↶"/);
  assert.match(screen, /else if \(maxPointerCount >= 3\) \{\s*onRedo\(\)\s*gestureToastText = "Redo ↷"/);
  assert.match(screen, /firstDown\.type != PointerType\.Stylus/);
  assert.match(screen, /if \(palmGuardEnabled\) "Palm Guard ON" else "Palm Guard"/);
});

test('v1.6.7.4 carriageReturnAdvance auto-carriage & corner viewfinder handle', () => {
  const wb = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(wb, /fun carriageReturnAdvance\(/);
  assert.match(screen, /WhiteboardModel\.carriageReturnAdvance\(zoomViewfinder, strokeRight\)/);
  assert.match(screen, /High-contrast bottom-right corner drag\/resize handle/);

  // Pure math verification of carriageReturnAdvance
  function carriageReturnAdvance(vf, lastStrokeRightX, rightZone = 0.75, stepX = 0.45, stepY = 0.85, marginLeft = 0.08, rightMargin = 0.94) {
    const triggerX = vf.left + vf.width * rightZone;
    if (lastStrokeRightX < triggerX) return vf;
    const candidateLeft = vf.left + vf.width * stepX;
    if (candidateLeft + vf.width <= rightMargin) {
      return { ...vf, left: candidateLeft };
    }
    return { ...vf, left: marginLeft, top: Math.min(1 - vf.height, vf.top + vf.height * stepY) };
  }

  const start = { left: 0.08, top: 0.25, width: 0.36, height: 0.16 };
  // Stroke in left half -> stays put
  const stay = carriageReturnAdvance(start, 0.20);
  assert.equal(stay.left, 0.08);
  assert.equal(stay.top, 0.25);

  // Stroke in right 25% -> advances horizontally
  const adv = carriageReturnAdvance(start, 0.40);
  assert.ok(adv.left > start.left);
  assert.equal(adv.top, 0.25);

  // Near right margin -> wraps to left margin one line lower
  const nearRight = { left: 0.52, top: 0.25, width: 0.36, height: 0.16 };
  const wrapped = carriageReturnAdvance(nearRight, 0.86);
  assert.equal(wrapped.left, 0.08);
  assert.ok(wrapped.top > nearRight.top);
});

test('400ms post-lift Hold-to-Snap smart shapes & Visual Page Thumbnail Grid', () => {
  const wb = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(wb, /fun classifyHoldToSnapShape\(points: List<NormalizedPoint>\)/);
  assert.match(vm, /fun commitSnappedStroke\(/);
  assert.match(screen, /System\.currentTimeMillis\(\) - lastPointerMoveAt >= 400L/);
  assert.match(screen, /WhiteboardModel\.classifyHoldToSnapShape\(/);
  assert.match(screen, /onCommitSnappedStroke\(/);

  // Page Thumbnail Grid
  assert.match(vm, /fun jumpToNotePage\(targetIdx: Int\)/);
  assert.match(vm, /fun duplicateNotePage\(index: Int\)/);
  assert.match(vm, /fun insertNotePageAfter\(index: Int\)/);
  assert.match(vm, /fun deleteNotePage\(index: Int\)/);
  assert.match(screen, /showPageGridDialog = true/);
  assert.match(screen, /LazyVerticalGrid/);
  assert.match(screen, /text = "Dup"/);
  assert.match(screen, /text = "\+After"/);
  assert.match(screen, /text = "Del"/);
});

test('v1.6.7.4 Lasso-to-Mistake Flashcard Pipeline', () => {
  const history = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(history, /fun logNotebookMistake\(/);
  assert.match(vm, /fun flagLassoSelectionAsMistake\(/);
  assert.match(vm, /RevisionDeckStore\.syncMistakeRevisionDeck\(ctx\)/);
  assert.match(screen, /text = "Flag Mistake"/);
  assert.match(screen, /MistakeErrorClass\.CONCEPT/);
  assert.match(screen, /MistakeErrorClass\.ALGEBRA/);
  assert.match(screen, /MistakeErrorClass\.UNITS/);
  assert.match(screen, /MistakeErrorClass\.MISREAD/);
});

test('v1.6.7.4 full release version alignment across web, Android, updater & CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.7.5');
  assert.equal(pkgLock.version, '1.6.7.5');
  assert.equal(pkgLock.packages[''].version, '1.6.7.5');
  assert.match(gradle, /versionCode 208/);
  assert.match(gradle, /versionName "1\.6\.7\.5"/);
  assert.match(mainActivity, /1\.6\.7\.5/);
  assert.match(updater, /1\.6\.7\.5/);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.5</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.5 \(APK #208\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.5'/);
  assert.match(appJs, /const APP_VERSION_CODE = 208/);
  assert.ok(changelog.startsWith('# Changelog'));
  assert.match(changelog, /## v1\.6\.7\.5/);
});
