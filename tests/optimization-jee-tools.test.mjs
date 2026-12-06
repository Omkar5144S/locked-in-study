import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import { StrokeBatchQueue } from '../src/js/whiteboard.js';

const read = (p) => fs.readFileSync(new URL(`../${p}`, import.meta.url), 'utf8');

test('StrokeBatchQueue debounces rapid strokes and resets timer instead of flushing early', async () => {
  const flushedBatches = [];
  const queue = new StrokeBatchQueue(async (batch) => {
    flushedBatches.push(batch.map((s) => s.id));
  }, 60);

  assert.equal(new StrokeBatchQueue(() => {}).delayMs, 1800);

  queue.enqueue({ id: 's1' });
  await new Promise((r) => setTimeout(r, 35));
  assert.equal(flushedBatches.length, 0, 'should not flush before debounce window');

  // Enqueueing another stroke resets the 60ms debounce timer
  queue.enqueue({ id: 's2' });
  await new Promise((r) => setTimeout(r, 35));
  assert.equal(flushedBatches.length, 0, 'debounce timer should have reset on second stroke');

  await new Promise((r) => setTimeout(r, 50));
  assert.equal(flushedBatches.length, 1);
  assert.deepEqual(flushedBatches[0], ['s1', 's2']);
});

test('Firestore & API quota optimizations are wired across Android and Web', () => {
  const roomsVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsViewModel.kt');
  const repo = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/FirebaseRoomsRepository.kt');
  const logic = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomSessionLogic.kt');
  const activity = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/NativeMainActivity.kt');
  const aiVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/ai/AiDoubtViewModel.kt');
  const whiteboardJs = read('src/js/whiteboard.js');

  // 1800ms whiteboard debounce + flush on clear/exit
  assert.match(roomsVm, /WHITEBOARD_DEBOUNCE_MS\s*=\s*1800L/);
  assert.match(roomsVm, /wbFlushJob\?\.cancel\(\)/);
  assert.match(roomsVm, /flushPendingSharedStrokes/);
  assert.match(whiteboardJs, /1800/);

  // Foreground-only directory polling + 45s cache + pageSize=10
  assert.match(roomsVm, /DIRECTORY_CACHE_TTL_MS\s*=\s*45_000L/);
  assert.match(roomsVm, /fun setRoomsTabVisible/);
  assert.match(roomsVm, /fun setAppForeground/);
  assert.doesNotMatch(roomsVm, /init\s*\{\s*refreshDirectory\(\)\s*\}/);
  assert.match(activity, /roomsViewModel\.setRoomsTabVisible/);
  assert.match(activity, /roomsViewModel\.setAppForeground/);
  assert.match(repo, /\/rooms\?pageSize=10/);

  // 45s heartbeat deduplication
  assert.match(logic, /ROOM_HEARTBEAT_INTERVAL_MS\s*=\s*45_000L/);
  assert.match(logic, /fun shouldWriteHeartbeat/);
  assert.match(repo, /RoomSessionLogic\.shouldWriteHeartbeat/);

  // AI Doubt 25-entry LRU cache
  assert.match(aiVm, /MAX_CACHE_ENTRIES\s*=\s*25/);
  assert.match(aiVm, /lookupCachedEntry/);
  assert.match(aiVm, /putCachedEntry/);
});

test('CI workflows avoid secrets in if: expressions and tag-gate release builds', () => {
  const releaseYml = read('.github/workflows/android-release.yml');
  const rulesYml = read('.github/workflows/firestore-rules.yml');

  assert.match(releaseYml, /tags:\s*\n\s*- 'v\*'/);
  assert.doesNotMatch(releaseYml, /branches:\s*\n\s*- main/);
  assert.match(releaseYml, /workflow_dispatch:/);

  assert.doesNotMatch(rulesYml, /if:.*secrets\./);
  assert.match(rulesYml, /FIREBASE_SERVICE_ACCOUNT:\s*\$\{\{\s*secrets\.FIREBASE_SERVICE_ACCOUNT\s*\}\}/);
  assert.match(rulesYml, /FIREBASE_TOKEN:\s*\$\{\{\s*secrets\.FIREBASE_TOKEN\s*\}\}/);
  assert.match(rulesYml, /\[\s*-n\s*"\$FIREBASE_SERVICE_ACCOUNT"\s*\]/);
});

test('JEE study tools: 2-min question lap, mistake flag, and whiteboard PNG export', () => {
  const focusVm = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusViewModel.kt');
  const focusHome = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/home/FocusHomeScreen.kt');
  const historyStore = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/data/StudyHistoryStore.kt');
  const calendarScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/calendar/CalendarScreen.kt');
  const roomsScreen = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/RoomsScreen.kt');
  const wbModel = read('android-twa/app/src/main/java/app/omkar/lockedin/nativeui/ui/rooms/WhiteboardModel.kt');

  assert.match(focusVm, /fun logQuestionLap/);
  assert.match(focusVm, /fun flagSessionMistake/);
  assert.match(focusVm, /120_000L/);
  assert.match(focusHome, /\+1 Q \(2:00 Lap\)/);
  assert.match(focusHome, /Flag Mistake/);
  assert.match(historyStore, /questionsSolved/);
  assert.match(historyStore, /mistakeNotes/);
  assert.match(historyStore, /fun getAllFlaggedMistakes/);
  assert.match(historyStore, /avgSecondsPerQuestion/);
  assert.match(calendarScreen, /session\.mistakeNotes/);
  assert.match(calendarScreen, /MistakeLogCard/);
  assert.match(calendarScreen, /"Physics"/);
  assert.match(calendarScreen, /"Chemistry"/);
  assert.match(calendarScreen, /"Maths"/);

  assert.match(wbModel, /fun exportFileName/);
  assert.match(roomsScreen, /exportWhiteboardPngToGallery/);
  assert.match(roomsScreen, /0xFF12141F/);
  assert.match(roomsScreen, /LOCKED-IN/);
  assert.match(roomsScreen, /Saved diagram to Gallery/);
});
