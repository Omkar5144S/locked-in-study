import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";
import { PHYSICS_QUESTIONS } from "./pyq-physics.mjs";
import { CHEMISTRY_QUESTIONS } from "./pyq-chemistry.mjs";
import { MATHS_QUESTIONS } from "./pyq-maths.mjs";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const ROOT = path.resolve(__dirname, "..");
const OUT_PATH = path.join(ROOT, "data", "pyq-bank.json");

function hashString(str) {
  let h = 2166136261;
  for (let i = 0; i < str.length; i++) {
    h ^= str.charCodeAt(i);
    h = Math.imul(h, 16777619);
  }
  return h >>> 0;
}

function deterministicShuffleOptions(question) {
  const correctText = question.opts[question.ans];
  const indexed = question.opts.map((opt, idx) => ({
    opt,
    score: hashString(`${question.id}:${idx}:${opt}`)
  }));
  indexed.sort((a, b) => a.score - b.score);
  const newOpts = indexed.map((item) => item.opt);
  const newAns = newOpts.indexOf(correctText);
  return {
    ...question,
    opts: newOpts,
    ans: newAns
  };
}

const all = [...PHYSICS_QUESTIONS, ...CHEMISTRY_QUESTIONS, ...MATHS_QUESTIONS].map(
  deterministicShuffleOptions
);

// Validation
const seenIds = new Set();
const seenQuestions = new Set();
const bySubject = { Physics: 0, Chemistry: 0, Maths: 0 };
const byDifficulty = { easy: 0, medium: 0, hard: 0 };
const ansDist = [0, 0, 0, 0];

for (const item of all) {
  if (!item.id || seenIds.has(item.id)) {
    throw new Error(`Duplicate or missing id: ${item.id}`);
  }
  seenIds.add(item.id);

  if (!item.q || seenQuestions.has(item.q)) {
    throw new Error(`Duplicate or missing question text at ${item.id}`);
  }
  seenQuestions.add(item.q);

  if (!["Physics", "Chemistry", "Maths"].includes(item.subject)) {
    throw new Error(`Invalid subject ${item.subject} at ${item.id}`);
  }
  bySubject[item.subject]++;

  if (!["easy", "medium", "hard"].includes(item.difficulty)) {
    throw new Error(`Invalid difficulty ${item.difficulty} at ${item.id}`);
  }
  byDifficulty[item.difficulty]++;

  if (!Array.isArray(item.opts) || item.opts.length !== 4 || new Set(item.opts).size !== 4) {
    throw new Error(`Invalid or duplicate options at ${item.id}: ${JSON.stringify(item.opts)}`);
  }
  if (!Number.isInteger(item.ans) || item.ans < 0 || item.ans > 3) {
    throw new Error(`Invalid ans index at ${item.id}: ${item.ans}`);
  }
  ansDist[item.ans]++;

  if (!item.solution || item.solution.length < 20) {
    throw new Error(`Missing/short solution at ${item.id}`);
  }
  if (!item.trap || item.trap.length < 10) {
    throw new Error(`Missing/short trap at ${item.id}`);
  }
  if (!Array.isArray(item.tags) || item.tags.length === 0) {
    throw new Error(`Missing tags at ${item.id}`);
  }
  if (item.source !== "original") {
    throw new Error(`Invalid source at ${item.id}`);
  }
}

fs.writeFileSync(OUT_PATH, JSON.stringify(all, null, 2) + "\n", "utf8");

console.log(`Wrote ${all.length} questions to ${OUT_PATH}`);
console.log("By subject:", bySubject);
console.log("By difficulty:", byDifficulty);
console.log("Answer index distribution:", ansDist);
