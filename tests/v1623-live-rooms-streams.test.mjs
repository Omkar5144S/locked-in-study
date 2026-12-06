import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('v1.6.5.6 Live Online Firebase Rooms & Timer Auto-Sync invariants', () => {
  const auth = read('android-twa/app/src/main/java/app/omkar/lockedin/PresenceAuth.java');
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  // Token invalidation & 401/403 auto-refresh
  assert.match(auth, /invalidateToken/);
  assert.match(auth, /accounts:signUp/);
  assert.match(repo, /PresenceAuth\.invalidateToken/);
  assert.match(repo, /code == 401 \|\| code == 403/);
  assert.match(repo, /Authorization/);

  // Main Study Hall seeding & Firestore rules-compliant timerState
  assert.match(repo, /seedMainStudyHall/);
  assert.match(repo, /MAIN-STUDY-HALL/);
  assert.match(repo, /timerState/);
  assert.match(repo, /updatedAt/);
  assert.match(repo, /joinedAt/);
  assert.match(repo, /lastSeen/);

  // 2-3.5s peer timer auto-sync (both running & paused) with 429 backoff
  assert.match(vm, /2000L/);
  assert.match(vm, /lastLocalTimerActionMs/);
  assert.match(vm, /lastSyncedRemoteUpdatedAtMs/);
  assert.match(vm, /remoteRoom\.isRunning/);

  // Live Cloud Sync vs Offline Fallback badge, Retry Sync, and maxLines = 2 title fix
  assert.match(screen, /Live Cloud Sync/);
  assert.match(screen, /Offline Fallback/);
  assert.match(screen, /Retry Sync/);
  assert.match(screen, /text = room\.name[\s\S]*?maxLines = 2/);
});

test('v1.6.5.6 Multi-Stream Academics & Subject Presets invariants', () => {
  const streams = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/AcademicStreams.kt');
  const profile = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const calendar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const calendarVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarViewModel.kt');
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');

  // 5 Academic Streams
  assert.match(streams, /Science \(JEE \/ NEET\)/);
  assert.match(streams, /Commerce/);
  assert.match(streams, /Arts \/ Humanities/);
  assert.match(streams, /Coding \/ CS \/ IP/);
  assert.match(streams, /Custom Stream/);
  assert.match(streams, /KEY_CUSTOM_STREAM_NAME/);
  assert.match(streams, /KEY_CUSTOM_SUBJECTS/);

  // ProfileSheet stream selector + custom stream inputs
  assert.match(profile, /Academic Stream/);
  assert.match(profile, /Custom Stream Name/);
  assert.match(profile, /Custom Subject Tags/);

  // FocusHomeScreen quick subject chips
  assert.match(focusVm, /streamSubjects/);
  assert.match(focusHome, /uiState\.streamSubjects/);

  // CalendarScreen dynamic Quick-Log subject chips
  assert.match(calendarVm, /streamSubjects/);
  assert.match(calendar, /streamSubjects = uiState\.streamSubjects/);

  // RoomsScreen CreateRoomDialog stream filter
  assert.match(rooms, /Academic Stream/);
  assert.match(rooms, /listOf\("JEE 2027", "NEET", "Boards", "Coding", "General"\)\.forEach/);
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
  assert.match(gradle, /versionCode 194/);
  assert.match(gradle, /versionName "1\.6\.5\.7"/);
  assert.match(html, /v1\.6\.5\.7/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.5\.7';/);
  assert.match(appJs, /const APP_VERSION_CODE = 194;/);
  assert.match(mainActivity, /1\.6\.5\.7/);
  assert.match(updater, /1\.6\.5\.7/);
  assert.match(changelog, /## v1\.6\.5\.7/);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
