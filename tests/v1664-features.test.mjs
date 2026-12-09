import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import path from 'node:path';

const root = process.cwd();
const read = (rel) => fs.readFileSync(path.join(root, rel), 'utf8');

test('v1.6.6.5 pre-flight hardening: atomic GZIP writes, 401 Drive clear, WebRTC DataChannel backpressure', () => {
  const notesStorage = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/NotesStorage.kt');
  assert.match(notesStorage, /\.tmp/);
  assert.match(notesStorage, /\.bak/);
  assert.match(notesStorage, /fos\.fd\.sync\(\)/);
  assert.match(notesStorage, /if \(loaded\.isNotEmpty\(\)\) return loaded[\s\S]*?val starter = NoteDeck\([\s\S]*?saveDeck\(context, starter\)/);
  assert.match(notesStorage, /onFailure\s*\{\s*if \(destFile\.exists\(\)\) destFile\.delete\(\)/);

  const accountMgr = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/AccountMigrationManager.kt');
  assert.match(accountMgr, /clearDriveAccessToken\(context\)/);
  assert.match(accountMgr, /Re-authorize Google Drive/);
  assert.match(accountMgr, /conn\.disconnect\(\)/);
  assert.match(accountMgr, /listConn\.disconnect\(\)/);
  assert.match(accountMgr, /dlConn\.disconnect\(\)/);

  const webrtc = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WebRtcRoomClient.kt');
  assert.match(webrtc, /MAX_DATA_CHANNEL_PAYLOAD_BYTES\s*=\s*64\s*\*\s*1024/);
  assert.match(webrtc, /MAX_DATA_CHANNEL_BUFFERED_BYTES\s*=\s*256\s*\*\s*1024L/);
  assert.match(webrtc, /ch\.bufferedAmount\(\)\s*<\s*MAX_DATA_CHANNEL_BUFFERED_BYTES/);
  assert.match(webrtc, /unregisterObserver\(\)/);
});

test('v1.6.6.5 SM-2 ReviewScheduler, RevisionDeckStore, 3D card-flip RevisionScreen & Calendar 10-Min Revision', () => {
  const scheduler = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/ReviewScheduler.kt');
  assert.match(scheduler, /MIN_EASE\s*=\s*1\.3/);
  assert.match(scheduler, /STEP_AGAIN_MINUTES\s*=\s*10L/);
  assert.match(scheduler, /STEP_HARD_MINUTES\s*=\s*12L\s*\*\s*60L/);
  assert.match(scheduler, /STEP_GOOD_MINUTES\s*=\s*24L\s*\*\s*60L/);
  assert.match(scheduler, /STEP_EASY_MINUTES\s*=\s*4L\s*\*\s*24L\s*\*\s*60L/);

  const deckStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/RevisionDeckStore.kt');
  assert.match(deckStore, /DIR_NAME\s*=\s*"revision-decks"/);
  assert.match(deckStore, /syncMistakeRevisionDeck/);
  assert.match(deckStore, /StudyHistoryStore\.getAllFlaggedMistakes/);
  assert.match(deckStore, /createFlashcardsFromNotebookElements/);
  assert.match(deckStore, /\.tmp/);
  assert.match(deckStore, /\.bak/);

  const revScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/revision/RevisionScreen.kt');
  assert.match(revScreen, /rotationY\s*=\s*flipAngle/);
  assert.match(revScreen, /cameraDistance\s*=\s*12f\s*\*\s*density/);
  assert.match(revScreen, /flipAngle\s*<=\s*90f/);
  assert.match(revScreen, /detectHorizontalDragGestures/);
  assert.match(revScreen, /ReviewGrade\.entries\.forEach/);

  const calScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  assert.match(calScreen, /onLaunchTenMinRevision/);
  assert.match(calScreen, /10-Min Revision/);
});

test('v1.6.6.5 offline LaTeX/Chem renderer & zoomable FunctionPlot wired to AI & ProNotebookStudio', () => {
  const parser = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/math/FormulaParser.kt');
  for (const token of ['frac', 'sqrt', 'int', 'sum', 'lim', 'vec', 'ce', 'rightleftharpoons', 'rightarrow', 'bmatrix']) {
    assert.ok(parser.includes(token), `FormulaParser should support ${token}`);
  }
  assert.match(parser, /MAX_DEPTH\s*=\s*24/);

  const canvas = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/math/FormulaCanvas.kt');
  assert.match(canvas, /object FormulaRenderer/);
  assert.match(canvas, /fun FormulaCanvas/);

  const plot = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/math/FunctionPlot.kt');
  for (const fn of ['sin', 'cos', 'tan', 'sqrt', 'abs', 'ln', 'exp']) {
    assert.ok(plot.includes(`"${fn}"`), `FunctionPlot should support ${fn}`);
  }
  assert.match(plot, /detectTransformGestures/);
  assert.match(plot, /InteractiveFunctionPlotterDialog/);

  const aiScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtScreen.kt');
  assert.match(aiScreen, /FormulaCanvas\(/);
  assert.match(aiScreen, /FormulaParser\.splitTextAndFormulas/);
});

test('v1.6.6.5 Lecture Capture Pill, Spider-Node Mind-Map, Formula Cloze & Flashcards in ProNotebookStudio', () => {
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');
  assert.match(wbModel, /CLOZE/);
  assert.match(wbModel, /"plot"/);
  assert.match(wbModel, /"cloze"/);
  assert.match(wbModel, /"mindmap_hub"/);
  assert.match(wbModel, /"mindmap_branch"/);

  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  assert.match(rooms, /Lecture Companion Quick-Capture Pill/);
  assert.match(rooms, /Spider-Node Mind-Map/);
  assert.match(rooms, /Active Recall \(Hide Blanks\)/);
  assert.match(rooms, /Tap a hidden cloze to reveal its answer/);
  assert.match(rooms, /"Reveal"/);
  assert.match(rooms, /createFlashcardsFromNotebookElements/);
  assert.match(rooms, /InteractiveFunctionPlotterDialog/);
});

test('v1.6.6.5 JEE CBT 180-Minute NTA Exam Simulator & StudyHistoryStore logging', () => {
  const cbtStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/CbtSessionStore.kt');
  assert.match(cbtStore, /TOTAL_QUESTIONS\s*=\s*75/);
  assert.match(cbtStore, /DURATION_MINUTES\s*=\s*180/);
  assert.match(cbtStore, /SystemClock\.elapsedRealtime\(\)/);
  assert.match(cbtStore, /submitSessionIdempotent/);
  assert.match(cbtStore, /StudyHistoryStore\.recordSession/);
  assert.match(cbtStore, /ANSWERED_AND_MARKED/);

  const cbtScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/cbt/CbtScreen.kt');
  assert.match(cbtScreen, /Question Palette \(1–75\)/);
  assert.match(cbtScreen, /Post-Test Accuracy & Pace Summary/);

  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  assert.match(focusHome, /onLaunchCbtMock/);
  assert.match(focusHome, /CBT 180m/);
});

test('v1.6.6.5 hardware keyboard shortcuts & ergonomic hover/focus rings', () => {
  const mainAct = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  assert.match(mainAct, /onKeyEvent/);
  assert.match(mainAct, /Key\.Spacebar/);
  assert.match(mainAct, /Key\.One/);
  assert.match(mainAct, /Key\.Six/);
  assert.match(mainAct, /Key\.Z/);
  assert.match(mainAct, /Key\.Y/);

  const rooms = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  assert.match(rooms, /Key\.B/);
  assert.match(rooms, /Key\.H/);
  assert.match(rooms, /Key\.R/);
  assert.match(rooms, /Key\.C/);
  assert.match(rooms, /Key\.E/);
  assert.match(rooms, /Key\.DirectionLeft/);
  assert.match(rooms, /ergonomicFocusAndHoverRing/);

  const mods = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/theme/TactileModifiers.kt');
  assert.match(mods, /fun Modifier\.ergonomicFocusAndHoverRing/);
  assert.match(mods, /collectIsHoveredAsState/);
  assert.match(mods, /collectIsFocusedAsState/);
});

test('v1.6.6.5 release alignment across web, Android, updater, and CHANGELOG', () => {
  const pkg = JSON.parse(read('package.json'));
  const pkgLock = JSON.parse(read('package-lock.json'));
  const gradle = read('android-twa/app/build.gradle');
  const updater = read('android-twa/app/src/main/java/app/omkar/lockedin/StreamingApkUpdater.java');
  const changelog = read('CHANGELOG.md');

  assert.equal(pkg.version, '1.6.8.3');
  assert.equal(pkgLock.version, '1.6.8.3');
  assert.match(gradle, /versionCode 213/);
  assert.match(gradle, /versionName "1\.6\.8\.3"/);
  assert.match(updater, /"1\.6\.8\.3"/);
  assert.match(changelog, /^# Changelog\s/);
  assert.match(changelog, /^## v1\.6\.8\.3/m);
});
