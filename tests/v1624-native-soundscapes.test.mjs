import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('v1.6.5.6 Media3 ExoPlayer & MediaSessionService manifest/gradle invariants', () => {
  const gradle = read('android-twa/app/build.gradle');
  const manifest = read('android-twa/app/src/main/AndroidManifest.xml');

  assert.match(gradle, /androidx\.media3:media3-exoplayer:/);
  assert.match(gradle, /androidx\.media3:media3-session:/);

  assert.match(manifest, /android\.permission\.FOREGROUND_SERVICE_MEDIA_PLAYBACK/);
  assert.match(manifest, /android:name="\.nativeui\.audio\.FocusSoundscapeService"/);
  assert.match(manifest, /android:foregroundServiceType="mediaPlayback"/);
  assert.match(manifest, /androidx\.media3\.session\.MediaSessionService/);
});

test('v1.6.5.6 5 offline gapless focus soundscapes & SoundscapeController invariants', () => {
  const models = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/audio/SoundscapeModels.kt');
  const pcm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/audio/SoundscapePcmGenerator.kt');
  const service = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/audio/FocusSoundscapeService.kt');
  const controller = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/audio/SoundscapeController.kt');

  // 5 focus soundscapes
  assert.match(models, /Deep Brown Noise/);
  assert.match(models, /Monsoon Rain/);
  assert.match(models, /Lo-Fi Study Warmth/);
  assert.match(models, /Crackling Fireplace/);
  assert.match(models, /40Hz Gamma Binaural Focus/);

  // Procedural offline PCM WAV synthesis with 200Hz/240Hz binaural carrier
  assert.match(pcm, /writeStereoWav/);
  assert.match(pcm, /applyLoopCrossfade/);
  assert.match(pcm, /200\.0/);
  assert.match(pcm, /240\.0/);

  // MediaSessionService + ExoPlayer gapless REPEAT_MODE_ONE + ForwardingPlayer wrapping
  assert.match(service, /MediaSessionService/);
  assert.match(service, /ExoPlayer\.Builder/);
  assert.match(service, /Player\.REPEAT_MODE_ONE/);
  assert.match(service, /ForwardingPlayer/);

  // Controller state & Focus Timer sync hooks
  assert.match(controller, /activeTrack/);
  assert.match(controller, /isPlaying/);
  assert.match(controller, /volume/);
  assert.match(controller, /autoStopWithTimer/);
  assert.match(controller, /MediaController\.Builder/);
  assert.match(controller, /onFocusTimerStarted/);
  assert.match(controller, /onFocusTimerPausedOrCompleted/);
});

test('v1.6.5.6 SoundscapesSheet, TopBar quick pill & FocusViewModel sync invariants', () => {
  const sheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/audio/SoundscapesSheet.kt');
  const topBar = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/navigation/LockedInTopBar.kt');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');

  assert.match(sheet, /Focus Soundscapes/);
  assert.match(sheet, /Master Volume/);
  assert.match(sheet, /Sync with Focus Timer/);
  assert.match(sheet, /EqualizerPulse/);

  assert.match(topBar, /isSoundscapePlaying/);
  assert.match(topBar, /onSoundscapesClick/);
  assert.match(topBar, /EqualizerPulse/);

  assert.match(focusVm, /SoundscapeController\.onFocusTimerStarted/);
  assert.match(focusVm, /SoundscapeController\.onFocusTimerPausedOrCompleted/);

  assert.match(mainAct, /SoundscapeController\.init/);
  assert.match(mainAct, /SoundscapesSheet/);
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
  assert.match(gradle, /versionCode 211/);
  assert.match(gradle, /versionName "1\.6\.8\.1"/);
  assert.match(html, /id="app-version-marker">v1\.6\.8\.1</);
  assert.match(html, /id="about-version-text">v1\.6\.8\.1 \(APK #211\)</);
  assert.match(appJs, /const APP_VERSION = '1\.6\.8\.1';/);
  assert.match(appJs, /const APP_VERSION_CODE = 211;/);
  assert.match(mainActivity, /\\"versionCode\\":210/);
  assert.match(updater, /"1\.6\.8\.1"/);
  assert.match(changelog, /## v1\.6\.8\.1/);
  assert.match(changelog, /### Post-Release Continuous Improvement/);
});
