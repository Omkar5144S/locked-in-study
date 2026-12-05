import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

import { buildLocalMicConstraints } from '../src/js/webrtc-room.js';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('WebRTC local mic constraints apply EC/NS only to mic track without AGC compression', () => {
  const defaultConstraints = buildLocalMicConstraints();
  assert.deepEqual(defaultConstraints, {
    echoCancellation: true,
    noiseSuppression: true,
    autoGainControl: false
  });

  const deviceConstraints = buildLocalMicConstraints('mic-123');
  assert.deepEqual(deviceConstraints, {
    echoCancellation: true,
    noiseSuppression: true,
    autoGainControl: false,
    deviceId: { exact: 'mic-123' }
  });
});

test('WebRTC room & StudyNoise preserve full-spectrum playback whether muted or unmuted', () => {
  const webrtcJs = read('src/js/webrtc-room.js');
  const noiseJs = read('src/js/noise-generator.js');

  assert.match(webrtcJs, /audioEl\.volume\s*=\s*1\.0/);
  assert.match(webrtcJs, /audioEl\.muted\s*=\s*false/);
  assert.match(webrtcJs, /buildLocalMicConstraints\(\)/);
  assert.match(noiseJs, /latencyHint:\s*'playback'/);
});

test('Android WebRtcRoomClient uses USAGE_MEDIA and restores MODE_NORMAL when muted', () => {
  const clientKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WebRtcRoomClient.kt');

  assert.match(clientKt, /JavaAudioDeviceModule\.builder\(appContext\)/);
  assert.match(clientKt, /AudioAttributes\.USAGE_MEDIA/);
  assert.match(clientKt, /AudioAttributes\.CONTENT_TYPE_MUSIC/);
  assert.match(clientKt, /setMicrophoneMute\(true\)/);
  assert.match(clientKt, /trackToDispose\?\.dispose\(\)/);
  assert.match(clientKt, /sourceToDispose\?\.dispose\(\)/);
  assert.match(clientKt, /RoomSessionLogic\.desiredAudioMode\(isMicEnabled\)/);
  assert.match(clientKt, /am\.clearCommunicationDevice\(\)/);
});

test('Hardened Phone-Down, YouTube fullscreen lecture grace, and firestore.rules CI deploy are wired', () => {
  const phoneDownKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/PhoneDownSensorMonitor.kt');
  const a11yJava = read('android-twa/app/src/main/java/app/omkar/lockedin/FocusAccessibilityService.java');
  const allowlistKt = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyAppAllowlistLogic.kt');
  const rulesWorkflow = read('.github/workflows/firestore-rules.yml');

  assert.match(phoneDownKt, /MIN_FLAT_Z_RATIO\s*=\s*0\.82f/);
  assert.match(phoneDownKt, /EMA_ALPHA\s*=\s*0\.35f/);
  assert.match(a11yJava, /lastVerifiedWatchAtMs\s*=\s*now;/);
  assert.match(a11yJava, /120\s*\*\s*60_000L/);
  assert.match(allowlistKt, /120\s*\*\s*60_000L/);
  assert.match(rulesWorkflow, /firestore\.rules/);
  assert.match(rulesWorkflow, /firebase-tools deploy --only firestore:rules/);
});
