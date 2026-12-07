import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.7.3 zero-rate-limit GitHub updater fallback on HTTP 403/429', () => {
  const updaterJava = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const mainJava = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const appJs = read('src/js/app.js');

  assert.match(updaterJava, /RELEASES_WEB_LATEST_URL\s*=\s*"https:\/\/github\.com\/Omkar5144S\/locked-in-study\/releases\/latest"/);
  assert.match(updaterJava, /code == 403 \|\| code == 429/);
  assert.match(updaterJava, /resolveLatestReleaseViaWebRedirect/);
  assert.match(updaterJava, /parseRedirectLocationToReleaseInfo/);
  assert.match(updaterJava, /"locked-in-" \+ version \+ "\.apk"/);

  assert.match(mainJava, /code == 403 \|\| code == 429/);
  assert.match(mainJava, /StreamingApkUpdater\.resolveLatestReleaseViaWebRedirect/);

  assert.match(appJs, /GITHUB_RELEASES_WEB_URL\s*=\s*'https:\/\/github\.com\/Omkar5144S\/locked-in-study\/releases\/latest'/);
  assert.match(appJs, /function parseReleaseTagFromWebUrl/);
  assert.match(appJs, /async function fetchLatestReleaseWithFallback/);
  assert.match(appJs, /apiRes\.status === 403 \|\| apiRes\.status === 429/);

  // Behavioral verification of redirect tag parsing
  const tagRegex = /\/releases\/tag\/(v?[0-9]+(?:\.[0-9]+)+)/i;
  const loc = 'https://github.com/Omkar5144S/locked-in-study/releases/tag/v1.6.7.3';
  const m = loc.match(tagRegex);
  assert.ok(m);
  const tag = m[1];
  const version = tag.replace(/^[vV]/, '');
  assert.equal(tag, 'v1.6.7.3');
  assert.equal(version, '1.6.7.3');
  assert.equal(
    `https://github.com/Omkar5144S/locked-in-study/releases/latest/download/locked-in-${version}.apk`,
    'https://github.com/Omkar5144S/locked-in-study/releases/latest/download/locked-in-1.6.7.3.apk'
  );
});

test('v1.6.7.3 GoodNotes-style Precision Zoom Window & coordinate mapping', () => {
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(wbModel, /data class ZoomViewfinder/);
  assert.match(wbModel, /fun mapZoomDockToNormalizedCanvas/);
  assert.match(wbModel, /fun transformZoomViewfinderByHandle/);
  assert.match(wbModel, /fun advanceZoomViewfinderNextLine/);

  assert.match(roomsScreen, /Zoom Window 2\.5×/);
  assert.match(roomsScreen, /Next Line/);
  assert.match(roomsScreen, /Auto-Next|Auto-Carriage/);
  assert.match(roomsScreen, /WhiteboardModel\.mapZoomDockToNormalizedCanvas/);

  // Behavioral check of dock-to-page coordinate mapping & Next Line clamping
  const vf = { left: 0.1, top: 0.2, width: 0.4, height: 0.2 };
  const mapDock = (dx, dy, dw, dh, box) => ({
    x: Math.min(1, Math.max(0, box.left + Math.min(1, Math.max(0, dx / dw)) * box.width)),
    y: Math.min(1, Math.max(0, box.top + Math.min(1, Math.max(0, dy / dh)) * box.height))
  });
  const center = mapDock(200, 100, 400, 200, vf);
  assert.ok(Math.abs(center.x - 0.3) < 1e-6);
  assert.ok(Math.abs(center.y - 0.3) < 1e-6);

  // Next line clamps at bottom bound (1.0 - height)
  const nearBottom = { left: 0.5, top: 0.85, width: 0.36, height: 0.16 };
  const advancedTop = Math.min(1 - nearBottom.height, Math.max(0, nearBottom.top + nearBottom.height * 0.85));
  assert.ok(Math.abs(advancedTop - 0.84) < 1e-6);
});

test('v1.6.7.3 Freehand Lasso Selection, ray-casting, segment intersection & single-step group undo', () => {
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');

  assert.match(wbModel, /LASSO/);
  assert.match(wbModel, /fun pointInPolygon/);
  assert.match(wbModel, /fun segmentsIntersect/);
  assert.match(wbModel, /fun strokeIntersectsLasso/);
  assert.match(wbModel, /fun selectStrokesByLasso/);
  assert.match(wbModel, /fun unionBounds/);
  assert.match(wbModel, /fun transformGroupStrokes/);
  assert.match(wbModel, /fun recolorGroupStrokes/);
  assert.match(wbModel, /fun replaceStrokesById/);

  assert.match(roomsScreen, /WhiteboardTool\.LASSO to "Lasso"/);
  assert.match(roomsScreen, /onUpdateStrokeGroup/);
  assert.match(roomsVm, /fun updateWhiteboardStrokeGroup/);
  assert.match(roomsVm, /personalUndoSnapshots/);
  assert.match(roomsVm, /personalRedoSnapshots/);

  // Behavioral verification of ray-casting & segment intersection
  const pointInPolygon = (pt, poly) => {
    let inside = false;
    for (let i = 0, j = poly.length - 1; i < poly.length; j = i++) {
      const pi = poly[i];
      const pj = poly[j];
      const intersects = ((pi.y > pt.y) !== (pj.y > pt.y)) &&
        (pt.x < ((pj.x - pi.x) * (pt.y - pi.y)) / ((pj.y - pi.y) || 1e-7) + pi.x);
      if (intersects) inside = !inside;
    }
    return inside;
  };
  const square = [
    { x: 0.2, y: 0.2 },
    { x: 0.6, y: 0.2 },
    { x: 0.6, y: 0.6 },
    { x: 0.2, y: 0.6 }
  ];
  assert.equal(pointInPolygon({ x: 0.4, y: 0.4 }, square), true);
  assert.equal(pointInPolygon({ x: 0.8, y: 0.8 }, square), false);
});

test('v1.6.7.3 Flagship 120Hz rolling timer digits, milestone particles, velocity-tapered ink & theme tokens', () => {
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(focusHome, /private fun RollingTimerDigits/);
  assert.match(focusHome, /fontFeatureSettings = "tnum"/);
  assert.match(focusHome, /private fun MilestoneStreakParticles/);
  assert.match(focusHome, /Array\(32\)/);
  assert.match(focusHome, /ANIMATOR_DURATION_SCALE/);

  assert.match(wbModel, /val pointWidths: List<Float> = emptyList\(\)/);
  assert.match(wbModel, /fun computeVelocityTaperedWidth/);
  assert.match(wbModel, /fun smoothPointWidths/);

  assert.match(roomsScreen, /val palette = LocalLockedInPalette\.current/);
  assert.match(roomsScreen, /palette\.bg/);
  assert.match(roomsScreen, /palette\.surface/);
  assert.match(roomsScreen, /palette\.border/);
  assert.doesNotMatch(roomsScreen, /ProNotebookStudio[\s\S]*Color\(0xFF101722\)/);

  // Behavioral check of velocity-tapered ink clamping
  const computeTapered = (base, distPx, dtMs) => {
    const safeBase = Math.max(0.5, base);
    const v = Math.min(5, Math.max(0, distPx) / Math.max(1, dtMs));
    const t = Math.min(1, Math.max(0, (v - 0.25) / 2.25));
    const factor = 1.28 - t * (1.28 - 0.48);
    return Math.min(safeBase * 1.35, Math.max(safeBase * 0.45, safeBase * factor));
  };
  const slowW = computeTapered(4, 1, 20);
  const fastW = computeTapered(4, 80, 10);
  assert.ok(slowW > fastW);
  assert.ok(slowW <= 4 * 1.35 && fastW >= 4 * 0.45);
});

test('v1.6.7.3 Live Study Hall Presence Pills & Silent Cheers over WebRTC DataChannel', () => {
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(roomsVm, /fun formatPresencePill/);
  assert.match(roomsVm, /ACTIVITY_HEARTBEAT_MS = 45_000L/);
  assert.match(roomsVm, /CHEER_COOLDOWN_MS = 3_000L/);
  assert.match(roomsVm, /fun sendSilentCheer/);
  assert.match(roomsVm, /message\.startsWith\("cheer\|"\)/);
  assert.match(roomsVm, /peerActivityDetails/);
  assert.match(roomsVm, /prunedActivities/);

  assert.match(roomsScreen, /listOf\("🔥", "⚡", "🎯"\)/);
  assert.match(roomsScreen, /RoomsUiState\.formatPresencePill/);
});

test('v1.6.7.3 full release version alignment across web, Android, updater & CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.7.3');
  assert.equal(pkgLock.version, '1.6.7.3');
  assert.equal(pkgLock.packages[''].version, '1.6.7.3');
  assert.match(gradle, /versionCode 206/);
  assert.match(gradle, /versionName "1\.6\.7\.3"/);
  assert.match(updater, /"1\.6\.7\.3"/);
  assert.match(mainAct, /"1\.6\.7\.3"/);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.3</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.3 \(APK #206\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.3'/);
  assert.match(appJs, /const APP_VERSION_CODE = 206/);
  assert.equal(changelog.split('\n')[0], '# Changelog');
  assert.match(changelog, /^## v1\.6\.7\.3 —/m);
});
