import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const ROOT = process.cwd();
const read = (rel) => fs.readFileSync(path.join(ROOT, rel), 'utf8');

test('v1.6.6.5 fixes ML Kit Digital Ink 19.0.0 recognition package imports in NotesStorage.kt', () => {
  const notes = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  assert.match(notes, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.DigitalInkRecognition/);
  assert.match(notes, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.DigitalInkRecognitionModel/);
  assert.match(notes, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.DigitalInkRecognitionModelIdentifier/);
  assert.match(notes, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.DigitalInkRecognizerOptions/);
  assert.match(notes, /import com\.google\.mlkit\.vision\.digitalink\.recognition\.Ink/);
  assert.doesNotMatch(notes, /import com\.google\.mlkit\.vision\.digitalink\.(DigitalInk|Ink)/);
});

test('v1.6.6.5 surfaces Account & Cloud Backup in ProfileSheet and OnboardingAuthSheet on demand', () => {
  const profileSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/profile/ProfileSheet.kt');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  assert.match(profileSheet, /Icons\.Rounded\.CloudSync/);
  assert.match(profileSheet, /Google Drive appDataFolder/);
  assert.match(profileSheet, /OnboardingAuthSheet/);
  assert.match(nativeMain, /OnboardingAuthSheet\(/);
});

test('v1.6.6.5 surfaces Subject Notebooks & Rough-Work Pad in RoomsScreen and FullScreenNotebookDialog', () => {
  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const nativeMain = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(rooms, /Subject Notebooks & Rough-Work Pad/);
  assert.match(rooms, /internal fun FullScreenNotebookDialog/);
  assert.match(nativeMain, /onOpenNotebook\s*=\s*roomsViewModel::openNotebookMode/);
  assert.match(nativeMain, /FullScreenNotebookDialog\(/);
});

test('v1.6.6.5 hardens StreamingApkUpdater to query releases?per_page=5 and filter non-draft APK releases', () => {
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  assert.match(updater, /releases\?per_page=5/);
  assert.match(updater, /optBoolean\("draft",\s*false\)/);
  assert.match(updater, /new JSONArray\(body\.toString\(\)\)/);
});

test('v1.6.6.5 release alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const html = read('src/index.html');
  const appJs = read('src/js/app.js');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/MainActivity.java');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.7.0');
  assert.equal(pkgLock.version, '1.6.7.0');
  assert.match(gradle, /versionCode 203/);
  assert.match(gradle, /versionName "1\.6\.7\.0"/);
  assert.match(appJs, /const APP_VERSION = '1\.6\.7\.0';/);
  assert.match(appJs, /const APP_VERSION_CODE = 203;/);
  assert.match(html, /id="about-version-text">v1\.6\.7\.0 \(APK #203\)</);
  assert.match(mainAct, /\\"versionCode\\":200/);
  assert.match(updater, /1\.6\.7\.0/);
  assert.match(changelog, /^# Changelog\r?\n\r?\n## v1\.6\.7\.0/);
});
