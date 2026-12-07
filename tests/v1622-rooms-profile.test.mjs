import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('v1.6.5.6 Native Co-Study Rooms & FirebaseRoomsRepository invariants', () => {
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  assert.match(repo, /fun normalizeRoomCode/);
  assert.match(repo, /fun generateRoomCode/);
  assert.match(repo, /suspend fun fetchPublicRooms/);
  assert.match(repo, /suspend fun createRoom/);
  assert.match(repo, /suspend fun joinRoomByCode/);
  assert.match(repo, /suspend fun syncRoomState/);
  assert.match(repo, /suspend fun sendMessage/);
  assert.match(repo, /isOfflineFallback/);

  assert.match(vm, /fun createRoom/);
  assert.match(vm, /fun joinByCode/);
  assert.match(vm, /fun joinPublicRoom/);
  assert.match(vm, /fun toggleRoomTimer/);
  assert.match(vm, /fun sendChatMessage/);
  assert.match(vm, /fun leaveActiveRoom/);

  assert.match(screen, /Join by Room Code/);
  assert.match(screen, /Public Study Rooms/);
  assert.match(screen, /CreateRoomDialog/);
  assert.match(screen, /Copy room code/);
  assert.match(screen, /Participants \(/);
  assert.match(screen, /Room Chat/);
});

test('v1.6.5.6 Native Student Profile Sheet invariants', () => {
  const sheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const store = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const activity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(sheet, /fun ProfileSheet/);
  assert.match(sheet, /Display Name/);
  assert.match(sheet, /Class & Exam Target/);
  assert.match(sheet, /Total Focus/);
  assert.match(sheet, /Current Streak/);
  assert.match(store, /fun getTotalFocusMinutes/);
  assert.match(focusVm, /KEY_STUDENT_NAME/);
  assert.match(focusVm, /KEY_STUDENT_TARGET/);
  assert.match(activity, /ProfileSheet\(/);
});

test('v1.6.5.6 UI polish & complete WebView retirement invariants', () => {
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const calendar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const activity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const settings = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');
  const entryGate = read('android-twa/app/src/main/java/app/omkar/lockedin/EntryGateActivity.java');
  const launcher = read('android-twa/app/src/main/java/app/omkar/lockedin/LauncherActivity.java');

  assert.match(focusHome, /Custom \(\$\{uiState\.customMinutes\}m\)[\s\S]*maxLines = 1/);
  assert.match(calendar, /"Quick Log"[\s\S]*maxLines = 1/);

  assert.doesNotMatch(activity, /openLegacyWebView/);
  assert.doesNotMatch(activity, /useLegacyWebView/);
  assert.doesNotMatch(activity, /RoomsPlaceholderScreen/);
  assert.doesNotMatch(settings, /Legacy Web View \(Fallback\)/);
  assert.doesNotMatch(settings, /Open in Web Fallback/);
  assert.doesNotMatch(entryGate, /\bMainActivity\.class/);
  assert.match(entryGate, /NativeMainActivity\.class/);
  assert.match(launcher, /EntryGateActivity\.class/);
});

test('v1.6.5.6 version alignment across web, Android and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(gradle, /versionCode 200/);
  assert.match(gradle, /versionName "1\.6\.6\.3"/);
  assert.match(html, /v1\.6\.6\.3/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.6\.3';/);
  assert.match(appJs, /const APP_VERSION_CODE = 200;/);
  assert.match(mainActivity, /1\.6\.6\.3/);
  assert.match(updater, /1\.6\.6\.3/);
  assert.match(changelog, /## v1\.6\.6\.3/);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
