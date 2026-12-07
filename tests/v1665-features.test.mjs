import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (rel) => fs.readFileSync(new URL(`../${rel}`, import.meta.url), 'utf8');

test('v1.6.6.5 Phase A: permanent .agents/ rules & skills pack and AGENTS.md references', () => {
  const rule = read('.agents/rules/complete-and-verify.md');
  const architectSkill = read('.agents/skills/jee-product-architect/SKILL.md');
  const releaseSkill = read('.agents/skills/release-builder/SKILL.md');
  const agentsMd = read('AGENTS.md');

  assert.match(rule, /^---[\s\S]*trigger:\s*always_on[\s\S]*---/);
  assert.match(rule, /Zero Midway Truncation/);
  assert.match(rule, /com\.google\.mlkit\.vision\.digitalink\.recognition\.\*/);
  assert.match(rule, /\.tmp/);
  assert.match(rule, /360dp/);
  assert.match(rule, /720dp/);

  assert.match(architectSkill, /^---[\s\S]*name:\s*jee-product-architect[\s\S]*---/);
  assert.match(releaseSkill, /^---[\s\S]*name:\s*release-builder[\s\S]*---/);

  assert.match(agentsMd, /\.agents\/rules\/complete-and-verify\.md/);
  assert.match(agentsMd, /\.agents\/skills\/jee-product-architect\/SKILL\.md/);
  assert.match(agentsMd, /\.agents\/skills\/release-builder\/SKILL\.md/);
});

test('v1.6.6.5 unbreakable strict-mode monotonic deadline & surgical Shorts/Reels blocker', () => {
  const configStore = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusConfigStore.java');
  const a11yService = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusAccessibilityService.java');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const focusScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');

  assert.match(configStore, /KEY_STRICT_DEADLINE_ELAPSED_MS/);
  assert.match(configStore, /SystemClock\.elapsedRealtime\(\)/);
  assert.match(configStore, /isStrictSessionLocked/);

  assert.match(a11yService, /MAX_TRAVERSAL_NODES\s*=\s*450/);
  assert.match(a11yService, /SCAN_DEBOUNCE_MS\s*=\s*450L/);
  assert.match(a11yService, /INSTAGRAM_PACKAGES/);
  assert.match(a11yService, /handleInstagramWindow/);
  assert.match(a11yService, /isPhysicsWallahPackage\(pkg\)/);

  assert.match(focusVm, /strictLockActive/);
  assert.match(focusVm, /emergencyExitStrictSession/);
  assert.match(focusScreen, /Strict Focus Commitment/);
  assert.match(focusScreen, /Emergency Strict Exit/);
});

test('v1.6.6.5 YPT-style 144-bucket 24h timeline & subject color/shape indicators', () => {
  const historyStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const calendarScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const usageScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageScreen.kt');

  assert.match(historyStore, /TIMELINE_BUCKET_COUNT\s*=\s*144/);
  assert.match(historyStore, /enum class TimelineBucketKind/);
  assert.match(historyStore, /POWER_BREAK/);
  assert.match(historyStore, /fun build24HourTimeline\(/);
  assert.match(historyStore, /fun subjectVisualToken\(/);

  assert.match(calendarScreen, /Timeline24HourCard/);
  assert.match(calendarScreen, /24-Hour 10m Timeline/);
  assert.match(usageScreen, /UsageTimelineBarCard/);
  assert.match(usageScreen, /Today's 24h Study vs\. Break Timeline/);
});

test('v1.6.6.5 lecture checkpoints, 10m power-break return ramp & mistake-to-repair loop', () => {
  const historyStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const focusScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');

  assert.match(historyStore, /enum class MistakeErrorClass/);
  assert.match(historyStore, /"Concept"/);
  assert.match(historyStore, /"Algebra"/);
  assert.match(historyStore, /"Units"/);
  assert.match(historyStore, /"Misread"/);
  assert.match(historyStore, /"Time Pressure"/);
  assert.match(historyStore, /recordPowerBreak/);
  assert.match(historyStore, /recordLectureCheckpoint/);

  assert.match(focusVm, /fun logLectureCheckpoint\(/);
  assert.match(focusVm, /fun startPowerBreak\(/);
  assert.match(focusVm, /fun resumeSameSubjectFromBreak\(/);
  assert.match(focusVm, /RevisionDeckStore\.syncMistakeRevisionDeck/);

  assert.match(focusScreen, /What can I derive without replay\?/);
  assert.match(focusScreen, /Resume Same Subject/);
  assert.match(focusScreen, /Flag Mistake & Error Class/);
});

test('v1.6.6.5 4 curated OLED/eye-comfort themes & adaptive window-width breakpoints', () => {
  const economyStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/EconomyAndPetStore.kt');
  const colorKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/Color.kt');
  const themeKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/Theme.kt');
  const profileSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const navBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInNavBar.kt');
  const focusScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(economyStore, /OBSIDIAN_TACTICAL/);
  assert.match(economyStore, /E_INK_PAPER/);
  assert.match(economyStore, /NORDIC_SLATE/);
  assert.match(economyStore, /AMBER_TERMINAL/);

  assert.match(colorKt, /0xFF090B10/);
  assert.match(colorKt, /0xFFF6F4EE/);
  assert.match(colorKt, /0xFF0D1520/);
  assert.match(colorKt, /0xFF0C0907/);
  assert.match(colorKt, /0xFFFFB74D/);

  assert.match(themeKt, /enum class WindowWidthTier/);
  assert.match(themeKt, /STUDY_DECK_720/);
  assert.match(themeKt, /lightColorScheme/);

  assert.match(profileSheet, /OLED & Eye-Comfort Theme/);
  assert.match(navBar, /WindowWidthTier\.COMPACT_360/);
  assert.match(focusScreen, /WindowWidthTier\.STUDY_DECK_720/);
  assert.match(roomsScreen, /WindowWidthTier\.STUDY_DECK_720/);
  assert.match(mainActivity, /WindowWidthTier\.STUDY_DECK_720/);
});

test('v1.6.6.5 PDF export parity for plot, cloze, mindmap_hub & mindmap_branch', () => {
  const notesStorage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  assert.match(notesStorage, /s\.shape == "plot"/);
  assert.match(notesStorage, /s\.shape == "cloze"/);
  assert.match(notesStorage, /s\.shape == "mindmap_hub"/);
  assert.match(notesStorage, /s\.shape == "mindmap_branch"/);
  assert.match(notesStorage, /FunctionExpressionEvaluator\.compile/);
});

test('v1.6.6.5 release alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.6.5');
  assert.equal(pkgLock.version, '1.6.6.5');
  assert.match(gradle, /versionCode 202/);
  assert.match(gradle, /versionName "1\.6\.6\.5"/);
  assert.match(updater, /"1\.6\.6\.5"/);
  assert.match(mainAct, /"1\.6\.6\.5"/);
  assert.match(html, /v1\.6\.6\.5/);
  assert.match(html, /APK #202/);
  assert.match(appJs, /APP_VERSION = '1\.6\.6\.5'/);
  assert.ok(changelog.startsWith('# Changelog\n'), 'CHANGELOG.md must keep # Changelog on line 1');
  assert.match(changelog, /^## v1\.6\.6\.5/m);
});
