import test from 'node:test';
import assert from 'node:assert/strict';
import {
  NOTEBOOK_SCHEMA,
  createNotebookState,
  createNoteDeck,
  createNotePage,
  createNoteStroke,
  serializeDeck,
  deserializeDeck,
  exportAllDecksJson,
  importAllDecksJson
} from '../src/js/notes.js';

test('lockedin_notebook_v1 deck round-trips Android-compatible fields including redoStack/pointWidths', () => {
  const deck = createNoteDeck({
    id: 'deck_1',
    folderName: 'Physics',
    title: 'Electrostatics',
    currentPageIndex: 0,
    updatedAtMs: 1712345678901,
    coverAccentArgb: 0xFF6366F1,
    canvasFormat: 'a4_portrait',
    defaultGridMode: 'DOTS',
    paperBackgroundArgb: 0xFF101722,
    smartInkRefinement: true,
    pages: [
      createNotePage({
        pageId: 'p1',
        strokes: [
          createNoteStroke({
            id: 's1',
            colorArgb: 0xFFFFFFFF,
            thickness: 4,
            points: '0.1,0.2;0.3,0.4;0.5,0.6',
            isEraser: false,
            shape: 'freehand',
            isDashed: false,
            alpha: 1,
            text: '',
            penStyle: 'fountain',
            pointWidths: [3.8, 4.0, 4.2],
            rawPoints: [
              { x: 0.1, y: 0.2, pressure: 0.4, tilt: 0.1, timeMs: 0 },
              { x: 0.3, y: 0.4, pressure: 0.6, tilt: 0.2, timeMs: 10 },
              { x: 0.5, y: 0.6, pressure: 0.8, tilt: 0.3, timeMs: 20 }
            ]
          }),
          createNoteStroke({
            id: 's2',
            colorArgb: 0xFFFBBF24,
            thickness: 8,
            points: [{ x: 0.2, y: 0.2 }, { x: 0.8, y: 0.2 }],
            shape: 'line',
            isDashed: true,
            alpha: 0.42,
            penStyle: 'brush'
          })
        ],
        redoStack: [
          createNoteStroke({
            id: 'r1',
            colorArgb: 0xFF38BDF8,
            thickness: 3,
            points: [{ x: 0.1, y: 0.8 }, { x: 0.9, y: 0.8 }],
            shape: 'arrow',
            text: 'redo-arrow'
          })
        ]
      })
    ]
  });

  const serialized = serializeDeck(deck);
  assert.equal(serialized.schema, NOTEBOOK_SCHEMA);
  assert.equal(serialized.id, 'deck_1');
  assert.equal(serialized.defaultGridMode, 'DOTS');
  assert.equal(serialized.paperBackgroundArgb, 0xFF101722);
  assert.equal(serialized.pages[0].strokes[0].points, '0.1,0.2;0.3,0.4;0.5,0.6');
  assert.deepEqual(serialized.pages[0].strokes[0].pointWidths, [3.8, 4, 4.2]);
  assert.equal(serialized.pages[0].redoStack[0].id, 'r1');

  const roundTripped = deserializeDeck(JSON.stringify(serialized));
  assert.ok(roundTripped);
  assert.equal(roundTripped.id, deck.id);
  assert.equal(roundTripped.folderName, deck.folderName);
  assert.equal(roundTripped.canvasFormat, 'a4_portrait');
  assert.equal(roundTripped.pages[0].strokes[0].shape, 'freehand');
  assert.equal(roundTripped.pages[0].strokes[1].isDashed, true);
  assert.equal(roundTripped.pages[0].strokes[1].alpha, 0.42);
  assert.equal(roundTripped.pages[0].redoStack[0].shape, 'arrow');
  assert.equal(roundTripped.pages[0].strokes[0].rawPoints[2].timeMs, 20);
});

test('notebook export/import preserves folders, decks and Android schema marker', () => {
  const state = createNotebookState({
    folders: ['Physics', 'My Custom'],
    decks: [
      createNoteDeck({ id: 'd1', folderName: 'Physics', title: 'Kinematics', pages: [createNotePage({ strokes: [createNoteStroke({ id: 's', points: [{x:0,y:0},{x:1,y:1}] })] })] }),
      createNoteDeck({ id: 'd2', folderName: 'My Custom', title: 'Organic', pages: [createNotePage({ strokes: [] })] })
    ]
  });

  const exported = exportAllDecksJson(state);
  assert.equal(exported.schema, NOTEBOOK_SCHEMA);
  assert.deepEqual(exported.folders, ['Physics', 'Chemistry', 'Maths', 'Informatics Practices', 'My Custom']);
  assert.equal(exported.decks.length, 2);

  const imported = importAllDecksJson(exported);
  assert.equal(imported.schema, NOTEBOOK_SCHEMA);
  assert.equal(imported.decks.find((d) => d.id === 'd1')?.title, 'Kinematics');
  assert.equal(imported.decks.find((d) => d.id === 'd2')?.folderName, 'My Custom');

  // Android-shaped minimal deck (no redoStack, encoded points string) should import.
  const androidLike = {
    folders: ['Physics'],
    decks: [{
      schema: NOTEBOOK_SCHEMA,
      id: 'android1',
      folderName: 'Physics',
      title: 'Vectors',
      currentPageIndex: 0,
      updatedAtMs: 1,
      coverAccentArgb: 4278214931,
      canvasFormat: 'a4_portrait',
      defaultGridMode: 'DOTS',
      paperBackgroundArgb: 0,
      smartInkRefinement: true,
      pages: [{ pageId: 'pg', strokes: [{ id: 'st', colorArgb: 4294967295, thickness: 4, isEraser: false, authorUid: '', epoch: 0, createdAtMs: 1, shape: 'freehand', isDashed: false, alpha: 1, text: '', imageUri: '', penStyle: 'fountain', points: '0.1,0.2;0.3,0.4', pointWidths: [], rawPoints: [] }] }]
    }]
  };
  const importedAndroid = importAllDecksJson(androidLike);
  assert.equal(importedAndroid.decks[0].id, 'android1');
  assert.equal(importedAndroid.decks[0].pages[0].strokes[0].points.length, 2);
});
