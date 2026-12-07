import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('v1.6.7.4 hides floating mascot on Notes, active Rooms, notebook dialog, and CBT Mock', () => {
  const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const pet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/ArlunaCanvasPet.kt');

  assert.match(mainActivity, /val hideMascotOverlay = currentDestination == LockedInDestination\.Notes/);
  assert.match(mainActivity, /globalRoomsState\.activeRoom != null/);
  assert.match(mainActivity, /globalRoomsState\.isNotebookOpen/);
  assert.match(mainActivity, /showCbtSimulator/);
  assert.match(mainActivity, /if \(!hideMascotOverlay && !uiState\.isPhoneDownActive\)/);

  assert.match(pet, /var isCollapsed by rememberSaveable/);
  assert.match(pet, /104\.dp\.toPx\(\)/);
  assert.match(pet, /detectTapGestures\(onTap = \{ isCollapsed = true \}\)/);
});

test('v1.6.7.4 ProNotebookStudio uses edge-to-edge canvas and clean two-tier toolbar without duplicate Zoom 2.5x', () => {
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const studioStart = rooms.indexOf('internal fun ProNotebookStudio(');
  const studioBody = rooms.slice(studioStart);

  assert.match(studioBody, /RoundedCornerShape\(16\.dp\)/);
  assert.match(studioBody, /text = "P\$pageNum\/\$pageCount"/);
  assert.match(studioBody, /text = "\+Pg"/);
  assert.match(studioBody, /contentDescription = "Undo"/);
  assert.match(studioBody, /contentDescription = "Redo"/);
  assert.match(studioBody, /contentDescription = "Tools"/);
  assert.match(studioBody, /text = "Shapes"/);
  assert.match(studioBody, /text = strokeSizeLabel/);

  // Only one Zoom 2.5× toggle in the portrait two-tier studio (landscape has its own branch)
  const portraitBranch = studioBody.slice(studioBody.indexOf('var toolsMenuExpanded'));
  const zoomMatches = portraitBranch.match(/"Zoom 2\.5×"/g) || [];
  assert.equal(zoomMatches.length, 1, 'Portrait ProNotebookStudio should have exactly one Zoom 2.5x toggle');
});

test('v1.6.7.4 Rooms Study Lounge uses 3 segmented pills, hides self-cheers, and aligns 3-column controls', () => {
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const activeStart = rooms.indexOf('private fun ActiveRoomContent(');
  const activeEnd = rooms.indexOf('private fun FocusOrb(');
  const activeBody = rooms.slice(activeStart, activeEnd);

  assert.match(activeBody, /listOf\("Desk & Timer", "Board & Notes", "Peers & Chat"\)/);
  assert.match(activeBody, /"Open for Doubts"/);
  assert.match(activeBody, /text = "Switch cam"/);
  assert.match(activeBody, /text = "Focus sound"/);
  assert.match(activeBody, /text = "Save goal"/);
  assert.match(activeBody, /Open Full-Screen Notebook/);

  const cardStart = rooms.indexOf('private fun ParticipantCard(');
  const cardEnd = rooms.indexOf('private fun ChatMessageBubble(');
  const cardBody = rooms.slice(cardStart, cardEnd);
  assert.match(cardBody, /if \(!peer\.isSelf\)/);
});

test('v1.6.7.4 unifies daily study minutes across CalendarScreen, UsageScreen, and StudyHistoryStore + CBT safeDrawing insets', () => {
  const store = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const calendar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const usage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageScreen.kt');
  const cbt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/cbt/CbtScreen.kt');

  assert.match(store, /fun getUnifiedDailyStudyMinutes\(/);
  assert.match(calendar, /totalStudyMinutes = uiState\.selectedDaySummary\.totalMinutes/);
  assert.match(calendar, /\$\{totalStudyMinutes\}m study/);
  assert.match(usage, /StudyHistoryStore\.getUnifiedDailyStudyMinutes\(context\)/);
  assert.match(usage, /\$\{totalStudyMinutes\}m \/ \$\{breakMins\}m brk/);
  assert.match(cbt, /windowInsetsPadding\(WindowInsets\.safeDrawing\)/);
});

test('v1.6.7.4 deduplicates Profile vs Settings, updates presets to JEE 2028, and gates experimental Gemini models', () => {
  const profile = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const settings = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');

  assert.match(profile, /"Class 11 • JEE 2028"/);
  assert.match(profile, /"Class 12 • JEE 2027"/);
  assert.match(profile, /"JEE 2028"/);

  assert.doesNotMatch(settings, /label = \{ Text\("Display Name"\) \}/);
  assert.doesNotMatch(settings, /label = \{ Text\("Initials"\) \}/);
  assert.match(settings, /Edit Profile, Exam Target & Drive Backup/);
  assert.match(settings, /Advanced \/ Custom Model IDs/);
  assert.match(settings, /EXPERIMENTAL_GEMINI_MODELS/);
});

test('v1.6.7.4 full release version alignment across web, Android, updater & CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const mainJava = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updaterJava = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.7.4');
  assert.equal(pkgLock.version, '1.6.7.4');
  assert.equal(pkgLock.packages[''].version, '1.6.7.4');
  assert.match(gradle, /versionCode 207/);
  assert.match(gradle, /versionName "1\.6\.7\.4"/);
  assert.match(mainJava, /"1\.6\.7\.4"/);
  assert.match(updaterJava, /"1\.6\.7\.4"/);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.4</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.4 \(APK #207\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.4'/);
  assert.match(appJs, /const APP_VERSION_CODE = 207/);
  assert.ok(changelog.startsWith('# Changelog\n'), 'CHANGELOG.md must start with # Changelog on line 1');
  assert.match(changelog, /^## v1\.6\.7\.4 /m);
});
