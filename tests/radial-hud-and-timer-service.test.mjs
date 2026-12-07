import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('Radial HUD floating overlay files and 6-node rotary wheel invariants', () => {
  const bridge = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/FocusSessionBridge.kt');
  const hud = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/RadialFocusHud.kt');
  const overlaySvc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/FocusOverlayService.kt');
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const settingsSheet = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/placeholders/PlaceholderScreens.kt');
  const activity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const manifest = read('android-twa/app/src/main/AndroidManifest.xml');

  // Bridge
  assert.match(bridge, /object FocusSessionBridge/);
  assert.match(bridge, /TogglePauseResume/);
  assert.match(bridge, /IncrementQuestionLap/);
  assert.match(bridge, /FlagMistake/);
  assert.match(bridge, /ToggleSoundscape/);
  assert.match(bridge, /ShowOverlayBubble/);
  assert.match(bridge, /HideOverlayBubble/);

  // Radial HUD Compose UI (Premium Cyberpunk Tactical HUD)
  assert.match(hud, /0xFF070911/);
  assert.match(hud, /0xFF0B0E1A/);
  assert.match(hud, /0xFF1E293B/);
  assert.match(hud, /0xFF00F5D4/);
  assert.match(hud, /0xFF00E5FF/);
  assert.match(hud, /0xFFFACC15/);
  assert.match(hud, /0xFFFF2A85/);
  assert.match(hud, /0xFFA855F7/);
  assert.match(hud, /0xFF38BDF8/);
  assert.match(hud, /0xFFF59E0B/);
  assert.match(hud, /44\.dp/);
  assert.match(hud, /drawSegmentedProgressArc/);
  assert.match(hud, /rememberInfiniteTransition/);
  assert.match(hud, /durationMillis = 18000/);
  assert.match(hud, /DRAG TO SELECT \/\/ TAP OUTSIDE TO DOCK/);
  assert.match(hud, /fontFeatureSettings = "tnum"/);
  assert.match(hud, /1\.18f/);
  assert.match(hud, /HapticFeedbackConstants\.CLOCK_TICK/);
  assert.match(hud, /computeRadialNodeOffsets/);
  assert.match(hud, /findNearestRadialNodeIndex/);
  assert.match(hud, /PAUSE_RESUME/);
  assert.match(hud, /INCREMENT_QUESTION/);
  assert.match(hud, /FLAG_MISTAKE/);
  assert.match(hud, /TOGGLE_SOUNDSCAPE/);
  assert.match(hud, /OPEN_APP/);
  assert.match(hud, /HIDE_BUBBLE/);

  // Overlay service
  assert.match(overlaySvc, /Settings\.canDrawOverlays/);
  assert.match(overlaySvc, /snapToHorizontalEdge/);
  assert.match(overlaySvc, /!snap\.isAppInForeground/);
  assert.match(overlaySvc, /OverlayLifecycleOwner/);

  // Permission & Toggle wiring
  assert.match(focusHome, /Floating HUD Bubble/);
  assert.match(focusHome, /ACTION_MANAGE_OVERLAY_PERMISSION/);
  assert.match(settingsSheet, /Floating HUD Bubble/);
  assert.match(activity, /focusViewModel\.setAppForeground/);
  assert.match(activity, /focusViewModel::setFloatingHudEnabled/);
  assert.match(manifest, /\.nativeui\.focus\.FocusOverlayService/);
});

test('Upgraded FocusTimerService live notification & bidirectional actions invariants', () => {
  const timerSvc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/focus/FocusTimerService.kt');
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const manifest = read('android-twa/app/src/main/AndroidManifest.xml');

  assert.match(timerSvc, /NotificationManager\.IMPORTANCE_LOW/);
  assert.match(timerSvc, /setOnlyAlertOnce\(true\)/);
  assert.match(timerSvc, /setProgress\(progressMax, if \(snap\.isPowerBreak\) 0 else progressCurrent, indeterminate && !snap\.isPowerBreak\)/);
  assert.match(timerSvc, /Break: \$breakLabel remaining/);
  assert.match(timerSvc, /snap\.isPowerBreak/);
  assert.match(timerSvc, /setUsesChronometer\(true\)/);
  assert.match(timerSvc, /Qs solved/);
  assert.match(timerSvc, /ACTION_TOGGLE_PAUSE/);
  assert.match(timerSvc, /ACTION_INCREMENT_Q/);
  assert.match(timerSvc, /ACTION_SHOW_BUBBLE_OR_OPEN/);
  assert.match(timerSvc, /Show Bubble/);

  assert.match(focusVm, /FocusTimerService\.sync/);
  assert.match(focusVm, /FocusOverlayService\.sync/);
  assert.match(focusVm, /FocusSessionBridge\.actions\.collect/);
  assert.match(manifest, /\.nativeui\.focus\.FocusTimerService/);
});

test('Firestore quota micro-optimizations: documents:commit batching & collapsed whiteboard skip', () => {
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');

  assert.match(repo, /fun upsertWhiteboardStrokesBatch/);
  assert.match(repo, /"\$BASE_URL:commit"/);
  assert.match(repo, /JSONObject\(\)\.put\("writes", writes\)/);
  assert.match(roomsVm, /repository\.upsertWhiteboardStrokesBatch\(roomId, batch, epoch\)/);
  assert.match(roomsVm, /wbSnapshot\.isCollapsed && wbSnapshot\.mode == WhiteboardMode\.PERSONAL/);
  assert.match(roomsVm, /if \(shouldPollWhiteboard\) repository\.fetchWhiteboardState\(roomId\)/);
});
