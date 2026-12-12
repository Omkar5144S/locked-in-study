import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";

const bankPath = path.resolve(process.cwd(), "data", "pyq-bank.json");

test("pyq-bank.json has at least 300 original questions balanced across PCM", () => {
  const raw = fs.readFileSync(bankPath, "utf8");
  const questions = JSON.parse(raw);

  assert.ok(Array.isArray(questions), "pyq-bank.json must be an array");
  assert.ok(questions.length >= 300, `Expected >= 300 questions, got ${questions.length}`);

  const bySubject = { Physics: 0, Chemistry: 0, Maths: 0 };
  const byDifficulty = { easy: 0, medium: 0, hard: 0 };
  const seenIds = new Set();

  for (const item of questions) {
    assert.ok(item.id && typeof item.id === "string", "id required");
    assert.ok(!seenIds.has(item.id), `Duplicate id ${item.id}`);
    seenIds.add(item.id);

    assert.ok(item.subject in bySubject, `Unexpected subject ${item.subject}`);
    bySubject[item.subject]++;

    assert.ok(item.difficulty in byDifficulty, `Unexpected difficulty ${item.difficulty}`);
    byDifficulty[item.difficulty]++;

    assert.ok(item.chapter && item.chapter.trim().length > 0, `Missing chapter at ${item.id}`);
    assert.ok(item.q && item.q.trim().length > 10, `Missing question text at ${item.id}`);
    assert.ok(Array.isArray(item.opts) && item.opts.length === 4, `Expected 4 options at ${item.id}`);
    assert.equal(new Set(item.opts).size, 4, `Duplicate options at ${item.id}`);
    assert.ok(Number.isInteger(item.ans) && item.ans >= 0 && item.ans <= 3, `Invalid ans at ${item.id}`);
    assert.ok(item.solution && item.solution.trim().length >= 20, `Missing solution at ${item.id}`);
    assert.ok(item.trap && item.trap.trim().length >= 10, `Missing trap at ${item.id}`);
    assert.ok(Array.isArray(item.tags) && item.tags.length > 0, `Missing tags at ${item.id}`);
    assert.equal(item.source, "original", `Expected source=original at ${item.id}`);
  }

  assert.ok(bySubject.Physics >= 100, `Expected >= 100 Physics, got ${bySubject.Physics}`);
  assert.ok(bySubject.Chemistry >= 100, `Expected >= 100 Chemistry, got ${bySubject.Chemistry}`);
  assert.ok(bySubject.Maths >= 100, `Expected >= 100 Maths, got ${bySubject.Maths}`);
});
