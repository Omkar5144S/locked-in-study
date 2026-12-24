import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import { fileURLToPath } from "node:url";

const __dirname = path.dirname(fileURLToPath(import.meta.url));
const indexPath = path.join(__dirname, "index.js");
const source = fs.readFileSync(indexPath, "utf8");

test("senseiProxy uses x-goog-api-key header instead of ?key= query param", () => {
  assert.equal(source.includes("?key="), false, "Must not pass API key in query string");
  assert.equal(source.includes('"x-goog-api-key": apiKey'), true, "Must send x-goog-api-key header");
});

test("senseiProxy checks quota before Gemini call and increments only after success", () => {
  const preCheckIdx = source.indexOf("const preCheck = await usageRef.get()");
  const fetchIdx = source.indexOf("resp = await fetch(url");
  const notOkIdx = source.indexOf("if (!resp.ok)");
  const commitIdx = source.indexOf("const quotaState = await db.runTransaction");

  assert.ok(preCheckIdx > 0, "preCheck must exist");
  assert.ok(fetchIdx > preCheckIdx, "fetch must happen after preCheck");
  assert.ok(notOkIdx > fetchIdx, "resp.ok check must follow fetch");
  assert.ok(commitIdx > notOkIdx, "quota increment transaction must run AFTER resp.ok check");
});

test("firebase.json configures functions runtime nodejs20 and codebase default", () => {
  const firebaseJson = JSON.parse(
    fs.readFileSync(path.join(__dirname, "..", "firebase.json"), "utf8")
  );
  assert.equal(firebaseJson.functions.source, "functions");
  assert.equal(firebaseJson.functions.codebase, "default");
  assert.equal(firebaseJson.functions.runtime, "nodejs20");
});
