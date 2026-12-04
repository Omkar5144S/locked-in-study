import test from 'node:test';
import assert from 'node:assert/strict';

import {
  STUDY_TUBE_PRESETS,
  parseYouTubeInput,
  buildYouTubeEmbedUrl,
  getYouTubeErrorMessage,
  getNextFallbackPreset
} from '../src/js/youtube-helpers.js';

import {
  CLASS11_JEE_QUESTION_BANK,
  getMiniTestChapters,
  selectMiniTestQuestions,
  scoreMiniTest,
  logMistakesFromTest,
  getActiveMistakesForRedrill,
  recordRedrillAttempt
} from '../src/js/mini-test-engine.js';

function createMemoryStorage() {
  const map = new Map();
  return {
    getItem(k) {
      return map.has(k) ? map.get(k) : null;
    },
    setItem(k, v) {
      map.set(k, String(v));
    },
    removeItem(k) {
      map.delete(k);
    }
  };
}

test('YouTube URL and playlist ID parsing handles watch, youtu.be, live, shorts, and playlists', () => {
  const watch = parseYouTubeInput('https://www.youtube.com/watch?v=jfKfPfyJRdk&t=30s');
  assert.equal(watch.type, 'video');
  assert.equal(watch.id, 'jfKfPfyJRdk');

  const shortUrl = parseYouTubeInput('https://youtu.be/4xDzrJKXOOY?si=abc123');
  assert.equal(shortUrl.type, 'video');
  assert.equal(shortUrl.id, '4xDzrJKXOOY');

  const liveUrl = parseYouTubeInput('https://www.youtube.com/live/lTRiuFIWV54?feature=share');
  assert.equal(liveUrl.type, 'video');
  assert.equal(liveUrl.id, 'lTRiuFIWV54');

  const shortsBlocked = parseYouTubeInput('https://www.youtube.com/shorts/dQw4w9WgXcQ');
  assert.equal(shortsBlocked.type, 'shorts_blocked');
  assert.equal(shortsBlocked.id, 'dQw4w9WgXcQ');

  const shortsAllowed = parseYouTubeInput('https://www.youtube.com/shorts/dQw4w9WgXcQ', { allowShorts: true });
  assert.equal(shortsAllowed.type, 'video');
  assert.equal(shortsAllowed.id, 'dQw4w9WgXcQ');

  const playlist = parseYouTubeInput('https://www.youtube.com/playlist?list=PL8dPuuaLjXtN0ge7yDk_UA0ldZJdhwkoV');
  assert.equal(playlist.type, 'playlist');
  assert.equal(playlist.id, 'PL8dPuuaLjXtN0ge7yDk_UA0ldZJdhwkoV');

  // Embed URL includes youtube-nocookie.com, origin, enablejsapi=1, playsinline=1
  const videoEmbed = buildYouTubeEmbedUrl(watch, 'https://omkar5144s.github.io');
  assert.match(videoEmbed, /^https:\/\/www\.youtube-nocookie\.com\/embed\/jfKfPfyJRdk\?/);
  assert.equal(videoEmbed.includes('enablejsapi=1'), true);
  assert.equal(videoEmbed.includes('playsinline=1'), true);
  assert.equal(videoEmbed.includes('origin=https%3A%2F%2Fomkar5144s.github.io'), true);

  const plEmbed = buildYouTubeEmbedUrl(playlist, 'https://omkar5144s.github.io');
  assert.match(plEmbed, /^https:\/\/www\.youtube-nocookie\.com\/embed\/videoseries\?/);
  assert.equal(plEmbed.includes('list=PL8dPuuaLjXtN0ge7yDk_UA0ldZJdhwkoV'), true);

  assert.equal(STUDY_TUBE_PRESETS.length >= 4, true);
  for (const preset of STUDY_TUBE_PRESETS) {
    const parsedPreset = parseYouTubeInput(preset.url);
    assert.equal(parsedPreset.type === 'video' || parsedPreset.type === 'playlist', true);
    assert.match(buildYouTubeEmbedUrl(parsedPreset, 'https://omkar5144s.github.io'), /^https:\/\/www\.youtube-nocookie\.com\/embed\//);
  }
  const tried = new Set(['lofi-girl']);
  const nextPreset = getNextFallbackPreset('lofi-girl', tried);
  assert.equal(nextPreset?.id, 'synthwave');
  assert.equal(getNextFallbackPreset('lofi-girl', new Set(STUDY_TUBE_PRESETS.map((p) => p.id))), null);
  assert.match(getYouTubeErrorMessage(150), /101\/150/);
});

test('Class 11 JEE Mini-Test bank covers all 14 chapters and merges user Practice Bank', () => {
  const phyChaps = getMiniTestChapters('Physics', CLASS11_JEE_QUESTION_BANK);
  const chemChaps = getMiniTestChapters('Chemistry', CLASS11_JEE_QUESTION_BANK);
  const mathChaps = getMiniTestChapters('Mathematics', CLASS11_JEE_QUESTION_BANK);

  assert.equal(phyChaps.length >= 5, true);
  assert.equal(chemChaps.length >= 5, true);
  assert.equal(mathChaps.length >= 4, true);

  const userQuestion = {
    id: 'user-phy-1',
    subject: 'Physics',
    chapter: 'Kinematics',
    q: 'Custom user kinematics question?',
    opts: ['A', 'B', 'C', 'D'],
    ans: 2,
    explanation: 'Custom explanation'
  };

  const selected = selectMiniTestQuestions({
    subject: 'Physics',
    chapter: 'Kinematics',
    count: 5,
    userBank: [userQuestion],
    shuffle: false
  });
  assert.equal(selected[0].id, 'user-phy-1');
  assert.equal(selected.every((q) => q.subject === 'Physics' && q.chapter === 'Kinematics'), true);
});

test('Mini-Test JEE +4/-1/0 scoring and Auto-Mistake logging + Re-Drill mastery progression', () => {
  const questions = [
    CLASS11_JEE_QUESTION_BANK[0], // ans: 0
    CLASS11_JEE_QUESTION_BANK[1], // ans: 2
    CLASS11_JEE_QUESTION_BANK[12] // Chemistry Mole Concept, ans: 1
  ];
  // Q0 correct (+4), Q1 wrong (-1), Q2 unattempted (0)
  const answers = [0, 1, -1];

  const result = scoreMiniTest({
    questions,
    answers,
    durationSeconds: 600,
    secondsLeft: 420
  });

  assert.equal(result.score, 3); // +4 - 1 + 0
  assert.equal(result.maxMarks, 12);
  assert.equal(result.correct, 1);
  assert.equal(result.incorrect, 1);
  assert.equal(result.unattempted, 1);
  assert.equal(result.accuracy, 50); // 1 / 2 attempted
  assert.equal(result.timeTakenSeconds, 180);
  assert.equal(result.subjectBreakdown.length, 2);

  // Auto-Mistake Loop: only Q1 (wrong) should be logged, not Q0 (correct) or Q2 (skipped)
  const storage = createMemoryStorage();
  const firstLog = logMistakesFromTest({
    questions,
    answers,
    storage,
    nowIso: '2026-12-03T12:00:00.000Z'
  });
  assert.equal(firstLog.logged.length, 1);
  assert.equal(firstLog.mistakes.length, 1);
  assert.equal(firstLog.mistakes[0].id, questions[1].id);
  assert.equal(firstLog.mistakes[0].missCount, 1);
  assert.equal(firstLog.mistakes[0].userAnswer, questions[1].opts[1]);
  assert.equal(firstLog.mistakes[0].correctAnswer, questions[1].opts[2]);

  // Missing the same question again deduplicates by ID and increments missCount
  const secondLog = logMistakesFromTest({
    questions,
    answers,
    storage,
    nowIso: '2026-12-03T12:15:00.000Z'
  });
  assert.equal(secondLog.mistakes.length, 1);
  assert.equal(secondLog.mistakes[0].missCount, 2);
  assert.equal(secondLog.mistakes[0].lastMissedAt, '2026-12-03T12:15:00.000Z');

  // Re-Drill: 1st correct -> streak 1, not yet mastered
  let drill = recordRedrillAttempt({
    mistakes: secondLog.mistakes,
    mistakeId: questions[1].id,
    isCorrect: true
  });
  assert.equal(drill.updated.streak, 1);
  assert.equal(drill.updated.mastered, false);
  assert.equal(drill.justMastered, false);

  // Wrong attempt resets streak to 0 and increments missCount
  drill = recordRedrillAttempt({
    mistakes: drill.mistakes,
    mistakeId: questions[1].id,
    isCorrect: false
  });
  assert.equal(drill.updated.streak, 0);
  assert.equal(drill.updated.missCount, 3);

  // Two correct in a row -> Mastered!
  drill = recordRedrillAttempt({
    mistakes: drill.mistakes,
    mistakeId: questions[1].id,
    isCorrect: true
  });
  assert.equal(drill.updated.streak, 1);
  assert.equal(drill.updated.mastered, false);

  drill = recordRedrillAttempt({
    mistakes: drill.mistakes,
    mistakeId: questions[1].id,
    isCorrect: true
  });
  assert.equal(drill.updated.streak, 2);
  assert.equal(drill.updated.mastered, true);
  assert.equal(drill.justMastered, true);
  assert.equal(getActiveMistakesForRedrill(drill.mistakes).length, 0);
});
