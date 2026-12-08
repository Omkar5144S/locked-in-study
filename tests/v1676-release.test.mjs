import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';

const read = (path) => readFileSync(new URL(path, import.meta.url), 'utf8');

test('v1.6.8.1 release identity and merged notebook/focus features stay aligned', () => {
  const pkg = JSON.parse(read('../package.json'));
  const lock = JSON.parse(read('../package-lock.json'));
  const gradle = read('../android-twa/app/build.gradle');
  const html = read('../src/index.html');
  const appJs = read('../src/js/app.js');
  const rooms = read('../android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const model = read('../android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  const focus = read('../android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');

  assert.equal(pkg.version, '1.6.8.1');
  assert.equal(lock.version, '1.6.8.1');
  assert.equal(lock.packages[''].version, '1.6.8.1');
  assert.match(gradle, /versionCode 211/);
  assert.match(gradle, /versionName "1\.6\.8\.1"/);
  assert.match(html, /id="app-version-marker">v1\.6\.8\.1/);
  assert.match(html, /id="about-version-text">v1\.6\.8\.1 \(APK #211\)/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.8\.1'/);
  assert.match(appJs, /const APP_VERSION_CODE = 211/);
  assert.match(rooms, /incrementalAppend/);
  assert.match(model, /classifyHoldToSnapShape/);
  assert.match(rooms, /getHistoricalAxisValue\(MotionEvent\.AXIS_TILT/);
  assert.match(rooms, /liveRawInkPointsBuffer\.toList\(\)/);
  assert.match(model, /rawInkPoints\?\.toList\(\)/);
  assert.match(focus, /landscapeTimerFontSizeSp/);
});
