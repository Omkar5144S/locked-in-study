import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';
import {
  STUDENT_PROFILE_KEY,
  DEFAULT_STUDENT_PROFILE,
  normalizeStudentProfile,
  normalizeProfileList,
  initialsFromName,
  buildProfileSummary,
  computeFocusEfficiencyPct,
  compareSemver,
  isNewerVersion
} from '../src/js/student-profile.js';

const root = path.resolve(import.meta.dirname, '..');
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');
const html = read('src/index.html');
const css = read('src/styles/main.css');
const appJs = read('src/js/app.js');
const firebaseJs = read('src/js/firebase-config.js');
const webrtcJs = read('src/js/webrtc-room.js');
const mainActivity = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
const buildGradle = read('android-twa/app/build.gradle');
const changelog = read('CHANGELOG.md');
const pkg = JSON.parse(read('package.json'));

test('v1.6.1.9 Android streaming APK updater replaces DownloadManager and never opens Chrome', () => {
  assert.match(mainActivity, /private void startStreamingApkUpdate\(final String apkUrl, final String versionLabel\)/);
  assert.match(mainActivity, /HttpURLConnection/);
  assert.match(mainActivity, /setInstanceFollowRedirects\(false\)/);
  assert.match(mainActivity, /code == 301 \|\| code == 302 \|\| code == 307 \|\| code == 308/);
  assert.match(mainActivity, /"User-Agent", "LOCKED-IN-Android\/" \+ getAppVersionName\(\)/);
  assert.match(mainActivity, /"Accept", "application\/octet-stream"/);
  assert.match(mainActivity, /new byte\[8192\]/);
  assert.match(mainActivity, /pct >= lastPct \+ 2 \|\| pct >= 100/);
  assert.match(mainActivity, /now - lastUiMs >= 250L/);
  assert.match(mainActivity, /FileProvider\.getUriForFile/);
  assert.match(mainActivity, /application\/vnd\.android\.package-archive/);
  assert.match(mainActivity, /onNativeUpdateProgress/);
  assert.match(mainActivity, /onNativeUpdateError/);
  assert.match(mainActivity, /checkLatestReleaseNative/);
  assert.match(mainActivity, /onNativeReleaseChecked/);
  assert.match(mainActivity, /downloadAndInstallUpdate\(String apkUrl, String versionLabel\)/);

  // The old stalled DownloadManager path and external browser fallback are gone from MainActivity.
  assert.doesNotMatch(mainActivity, /android\.app\.DownloadManager|DownloadManager\.Request/);
  assert.doesNotMatch(mainActivity, /https:\/\/github\.com\/Omkar5144S\/locked-in-study\/releases/);
});

test('v1.6.1.9 student profile normalization, initials, summaries, and semver helpers', () => {
  assert.equal(STUDENT_PROFILE_KEY, 'lockedin_student_profile');

  const defaults = normalizeStudentProfile(null);
  assert.equal(defaults.displayName, DEFAULT_STUDENT_PROFILE.displayName);
  assert.equal(defaults.targetExam, DEFAULT_STUDENT_PROFILE.targetExam);
  assert.deepEqual(defaults.interests, DEFAULT_STUDENT_PROFILE.interests);
  assert.deepEqual(defaults.hobbies, DEFAULT_STUDENT_PROFILE.hobbies);

  const normalized = normalizeStudentProfile({
    displayName: '  Ada Lovelace  ',
    targetExam: 'JEE 2027',
    institution: 'Home Lab',
    bio: 'x'.repeat(300),
    interests: 'Physics, Maths, Physics',
    hobbies: ['Chess', 'Coding'],
    subjects: ['Physics', 'Maths']
  });
  assert.equal(normalized.displayName, 'Ada Lovelace');
  assert.equal(normalized.targetExam, 'JEE 2027');
  assert.equal(normalized.institution, 'Home Lab');
  assert.equal(normalized.bio.length, 220);
  assert.deepEqual(normalized.interests, ['Physics', 'Maths']);
  assert.deepEqual(normalized.hobbies, ['Chess', 'Coding']);
  assert.deepEqual(normalized.subjects, ['Physics', 'Maths']);

  assert.deepEqual(normalizeProfileList(' A, B, a ', ['fallback']), ['A', 'B']);
  assert.deepEqual(normalizeProfileList([], ['fallback']), ['fallback']);
  assert.equal(initialsFromName('Ada Lovelace'), 'AL');
  assert.equal(initialsFromName('Scholar'), 'S');

  const summary = buildProfileSummary(normalized, { streak: 4.6, petLabel: 'Pixel Cat' });
  assert.deepEqual(summary, {
    targetExam: 'JEE 2027',
    institution: 'Home Lab',
    bio: normalized.bio,
    interests: ['Physics', 'Maths'],
    hobbies: ['Chess', 'Coding'],
    streak: 5,
    petLabel: 'Pixel Cat'
  });

  assert.equal(computeFocusEfficiencyPct(75, 25), 75);
  assert.equal(computeFocusEfficiencyPct(0, 0), null);
  assert.equal(computeFocusEfficiencyPct(-5, 0), null);
  assert.equal(compareSemver('1.6.2.0', '1.6.1.9'), 1);
  assert.equal(compareSemver('v1.6.1.9', '1.6.1.9'), 0);
  assert.equal(compareSemver('1.6.1.8', '1.6.1.9'), -1);
  assert.equal(isNewerVersion('1.7.0.0', '1.6.1.9'), true);
  assert.equal(isNewerVersion('1.6.1.9', '1.6.1.9'), false);
});

test('v1.6.1.9 student profile sheet, edit pane, and live metric markup exist', () => {
  assert.match(html, /id="student-profile-modal"/);
  assert.match(html, /id="btn-close-student-profile"/);
  assert.match(html, /id="btn-toggle-edit-profile"/);
  assert.match(html, /id="profile-view-pane"/);
  assert.match(html, /id="profile-edit-pane"/);
  assert.match(html, /id="profile-avatar-large"/);
  assert.match(html, /id="profile-display-name"/);
  assert.match(html, /id="profile-exam-badge"/);
  assert.match(html, /id="profile-institution"/);
  assert.match(html, /id="profile-stat-streak"/);
  assert.match(html, /id="profile-stat-hours"/);
  assert.match(html, /id="profile-stat-efficiency"/);
  assert.match(html, /id="profile-stat-pet"/);
  assert.match(html, /id="profile-bio-text"/);
  assert.match(html, /id="profile-interests-chips"/);
  assert.match(html, /id="profile-hobbies-chips"/);
  assert.match(html, /id="profile-input-name"/);
  assert.match(html, /id="profile-input-exam"/);
  assert.match(html, /id="profile-input-institution"/);
  assert.match(html, /id="profile-input-bio"/);
  assert.match(html, /id="profile-input-interests"/);
  assert.match(html, /id="profile-input-hobbies"/);
  assert.match(html, /id="btn-save-student-profile"/);
  assert.match(html, /id="btn-open-student-profile"/);
  assert.match(html, /View &amp; Edit Student Profile/);
  assert.match(html, /id="header-avatar-initials"/);

  assert.match(appJs, /window\.LockedInProfile/);
  assert.match(appJs, /function saveStudentProfileFromForm/);
  assert.match(appJs, /lockedin_callsign/);
  assert.match(appJs, /updateParticipantProfile/);
  assert.match(appJs, /function getStudentProfileMetrics/);
  assert.match(css, /#student-profile-modal/);
  assert.match(css, /\.profile-metrics-grid/);
  assert.match(css, /\.profile-chip/);
});

test('v1.6.1.9 peer profile cards carry profileSummary and open a read-only sheet', () => {
  assert.match(firebaseJs, /profileSummary: sanitizeProfileSummary\(data\.profileSummary \|\| readLocalProfileSummary\(\)\)/);
  assert.match(firebaseJs, /async updateParticipantProfile\(roomId, peerId, profileSummary\)/);
  assert.match(webrtcJs, /profileSummary: window\.LockedInProfile\?\.getProfileSummary\?\.\(\) \|\| null/);
  assert.match(webrtcJs, /data-peer-uid/);
  assert.match(webrtcJs, /openPeerProfile/);
  assert.match(appJs, /function openPeerProfile\(participant, peerUid\)/);
  assert.match(appJs, /peer-profile-sheet/);
  assert.match(html, /id="peer-profile-sheet"/);
  assert.match(html, /id="peer-profile-avatar"/);
  assert.match(html, /id="peer-profile-name"/);
  assert.match(html, /id="peer-profile-exam"/);
  assert.match(html, /id="peer-profile-bio"/);
  assert.match(html, /id="peer-profile-interests"/);
  assert.match(html, /id="peer-profile-hobbies"/);
  assert.match(html, /id="peer-profile-streak"/);
  assert.match(css, /\.peer-profile-sheet/);
  assert.match(css, /\.peer-profile-card/);
});

test('v1.6.1.9 in-app update callbacks and banner wiring remove external release links', () => {
  assert.match(appJs, /window\.onNativeUpdateProgress/);
  assert.match(appJs, /window\.onNativeUpdateError/);
  assert.match(appJs, /window\.onNativeReleaseChecked/);
  assert.match(appJs, /checkLatestReleaseNative/);
  assert.match(appJs, /downloadAndInstallUpdate/);
  assert.match(appJs, /UPDATE_SESSION_KEY/);
  assert.match(appJs, /requestAnimationFrame/);
  assert.match(html, /Update Available:/);
  assert.match(html, /id="update-available-banner"/);
  assert.match(html, /id="btn-update-install-now"/);
  assert.match(html, /id="btn-update-later"/);
  assert.match(html, /id="update-progress-fill"/);
  assert.match(html, /id="update-progress-text"/);
  assert.match(css, /\.update-available-banner/);
  assert.match(css, /\.update-progress-fill/);

  // Settings must never fall back to opening GitHub Releases in a browser.
  assert.doesNotMatch(appJs, /window\.open\('https:\/\/github\.com\/Omkar5144S\/locked-in-study\/releases/);
});

test('v1.6.1.9 silent startup release-check errors stay quiet unless manual', () => {
  const releaseCheckedStart = appJs.indexOf('window.onNativeReleaseChecked');
  const releaseCheckedEnd = appJs.indexOf("document.addEventListener('DOMContentLoaded'");
  assert.ok(releaseCheckedStart > -1 && releaseCheckedEnd > releaseCheckedStart);
  const releaseCheckedFn = appJs.slice(releaseCheckedStart, releaseCheckedEnd);

  // Every failure branch must be gated by manualUpdateRequested and must never open the update banner.
  assert.match(releaseCheckedFn, /if \(!data \|\| typeof data !== 'object'\) \{\s*if \(manualUpdateRequested && window\.showToast\)/);
  assert.match(releaseCheckedFn, /if \(data\.error\) \{[\s\S]*if \(manualUpdateRequested && window\.showToast\)/);
  assert.match(releaseCheckedFn, /if \(!version \|\| !apkUrl\) \{\s*if \(manualUpdateRequested && window\.showToast\)/);

  const errorBlock = releaseCheckedFn.slice(
    releaseCheckedFn.indexOf('if (data.error)'),
    releaseCheckedFn.indexOf('const version =')
  );
  assert.doesNotMatch(errorBlock, /setUpdateBannerVisible/);

  // The native release check reports failures through onNativeReleaseChecked, not the download error banner.
  const nativeCheckStart = mainActivity.indexOf('private void checkLatestReleaseNative()');
  const nativeCheckEnd = mainActivity.indexOf('private final class LockedInNativeBridge');
  assert.ok(nativeCheckStart > -1 && nativeCheckEnd > nativeCheckStart);
  const nativeCheck = mainActivity.slice(nativeCheckStart, nativeCheckEnd);
  assert.match(nativeCheck, /dispatchReleaseChecked\(err\.toString\(\)\)/);
  assert.doesNotMatch(nativeCheck, /dispatchUpdateError/);
});

test('v1.6.1.9 release alignment across web, Android and changelog', () => {
  assert.equal(pkg.version, JSON.parse(read('package.json')).version);
  assert.match(html, /id="app-version-marker">v1\.6\.7\.2</);
  assert.match(html, /id="about-version-text">v1\.6\.7\.2 \(APK #205\)</);
  assert.match(appJs, /const displayVer = `v\$\{APP_VERSION\}`;/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.2';/);
  assert.match(mainActivity, /"1\.6\.7\.2"/);
  assert.match(mainActivity, /\\"versionCode\\":200/);
  assert.match(buildGradle, /versionCode 205/);
  assert.match(buildGradle, /versionName "1\.6\.7\.2"/);
  assert.match(changelog, /^# Changelog\s+## v1\.6\.7\.2/m);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
