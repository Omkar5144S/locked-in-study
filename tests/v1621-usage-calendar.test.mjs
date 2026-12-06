import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('v1.6.2.1 UsageScreen & UsageViewModel invariants', () => {
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/usage/UsageScreen.kt');

  assert.match(vm, /UsageStatsCalculator\.lookbackStartMs/);
  assert.match(vm, /UsageStatsCalculator\.computeDailyTotals/);
  assert.match(vm, /getApplicationIcon/);
  assert.match(vm, /FocusConfigStore\.setPackageBlocked/);
  assert.match(vm, /FocusConfigStore\.setAppDailyLimit/);
  assert.match(vm, /FocusConfigStore\.setStrictFocusMode/);

  assert.match(screen, /LifecycleEventEffect\(Lifecycle\.Event\.ON_RESUME\)/);
  assert.match(screen, /Settings\.ACTION_USAGE_ACCESS_SETTINGS/);
  assert.match(screen, /Strict Focus Mode/);
  assert.match(screen, /Strict Focus Mode/);
  assert.match(screen, /DailyLimitDialog/);
});

test('v1.6.2.1 FocusConfigStore & FocusAccessibilityService immediate app blocking invariants', () => {
  const store = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusConfigStore.java');
  const a11y = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusAccessibilityService.java');

  assert.match(store, /KEY_BLOCKED_PACKAGES\s*=\s*"blocked_packages_csv"/);
  assert.match(store, /KEY_APP_LIMITS_JSON\s*=\s*"app_daily_limits_json"/);
  assert.match(store, /KEY_STRICT_FOCUS_MODE\s*=\s*"strict_focus_mode"/);
  assert.match(store, /shouldBlockPackageImmediately\(/);

  assert.match(a11y, /FocusConfigStore\.shouldBlockPackageImmediately\(this,\s*pkg\)/);
  assert.match(a11y, /launchBlockedAppOverlay\(now,\s*pkg\)/);
  assert.match(a11y, /FocusOverlayActivity\.class/);
});

test('v1.6.2.1 CalendarScreen, CalendarViewModel & StudyHistoryStore invariants', () => {
  const store = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const vm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarViewModel.kt');
  const screen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');

  assert.match(store, /daily_focus_minutes_json/);
  assert.match(store, /study_sessions_json/);
  assert.match(store, /computeCurrentStreak/);
  assert.match(store, /computeLongestStreak/);
  assert.match(focusVm, /StudyHistoryStore\.recordSession/);

  assert.match(vm, /CalendarViewMode\.Heatmap12Weeks/);
  assert.match(vm, /Monthly/);
  assert.match(vm, /fun logManualSession/);

  assert.match(screen, /12-Week Study Heatmap/);
  assert.match(screen, /SelectedDayDetailCard/);
  assert.match(screen, /QuickLogSessionDialog/);
  assert.match(screen, /LifecycleEventEffect\(Lifecycle\.Event\.ON_RESUME\)/);
});

test('v1.6.2.1 NativeMainActivity navigation invariants', () => {
  const activity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const placeholders = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');

  assert.match(activity, /UsageScreen\(/);
  assert.match(activity, /CalendarScreen\(/);
  assert.match(activity, /RoomsScreen\(/);
  assert.doesNotMatch(activity, /UsagePlaceholderScreen\(/);
  assert.doesNotMatch(activity, /CalendarPlaceholderScreen\(/);
  assert.doesNotMatch(activity, /RoomsPlaceholderScreen\(/);
  assert.doesNotMatch(placeholders, /Legacy Web View \(Fallback\)/);
});

test('v1.6.2.1 version alignment across web, Android and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(gradle, /versionCode 195/);
  assert.match(gradle, /versionName "1\.6\.5\.8"/);
  assert.match(html, /v1\.6\.5\.8/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.5\.8';/);
  assert.match(appJs, /const APP_VERSION_CODE = 195;/);
  assert.match(mainActivity, /1\.6\.5\.8/);
  assert.match(updater, /1\.6\.5\.8/);
  assert.match(changelog, /## v1\.6\.5\.8/);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
