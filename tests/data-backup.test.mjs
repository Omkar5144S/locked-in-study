import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";

class MockStorage {
  constructor() { this.map = new Map(); }
  getItem(k) { return this.map.has(k) ? this.map.get(k) : null; }
  setItem(k, v) { this.map.set(k, String(v)); }
  removeItem(k) { this.map.delete(k); }
  clear() { this.map.clear(); }
}

function createContext() {
  const storage = new MockStorage();
  const listeners = {};
  const document = {
    readyState: "complete",
    addEventListener: (t, fn) => { (listeners[t] = listeners[t] || []).push(fn); },
    createElement: () => ({ style: {}, setAttribute() {}, click() {}, href: "" }),
    querySelectorAll: () => [],
    body: { appendChild() {}, removeChild() {} }
  };
  const sandbox = {
    console,
    Date,
    JSON,
    Math,
    Blob: class { constructor(parts, opts) { this.parts = parts; this.type = opts && opts.type; } },
    URL: { createObjectURL: () => "blob:x", revokeObjectURL() {} },
    FileReader: class { readAsText() {} },
    document,
    localStorage: storage,
    setTimeout,
    clearTimeout,
    addEventListener() {}
  };
  sandbox.window = sandbox;
  const ctx = vm.createContext(sandbox);
  const load = (rel) => {
    const code = fs.readFileSync(path.join(process.cwd(), rel), "utf8");
    vm.runInContext(code, ctx, { filename: rel });
  };
  load("js/storage-guard.js");
  load("js/data-backup.js");
  return { ctx, sandbox, storage };
}

test("data-backup collects settings, stats, tasks with normalized types", () => {
  const { sandbox, storage } = createContext();
  storage.setItem("lockedin_theme", "dark");
  storage.setItem("lockedin_study_streak", "7");
  storage.setItem("lockedin_clean_minutes", "45");
  storage.setItem("lockedin_last_study_date", "2026-12-15");
  storage.setItem("lockedin_todos", JSON.stringify([{ id: 1, text: "a", done: false }]));
  storage.setItem("lockedin_scratchpad_notes", "hello");

  const api = sandbox.LockedInDataBackup;
  assert.ok(api, "LockedInDataBackup exposed");
  const payload = api.collectBackupData();
  assert.equal(payload.version, 1);
  assert.equal(payload.app, "locked-in-study");
  assert.ok(payload.data.settings["lockedin_theme"] === "dark");
  assert.equal(payload.data.stats["lockedin_study_streak"], 7);
  assert.equal(payload.data.stats["lockedin_clean_minutes"], 45);
  assert.equal(payload.data.stats["lockedin_last_study_date"], "2026-12-15");
  assert.ok(Array.isArray(payload.data.tasks["lockedin_todos"]) && payload.data.tasks["lockedin_todos"][0].id === 1);
  assert.equal(payload.data.tasks["lockedin_scratchpad_notes"], "hello");
});

test("validateBackup accepts a collected payload and rejects malformed files", () => {
  const { sandbox } = createContext();
  const api = sandbox.LockedInDataBackup;
  const payload = api.collectBackupData();
  const okCheck = api.validateBackup(payload);
  assert.equal(okCheck.valid, true);
  assert.equal(okCheck.errors.length, 0);

  assert.equal(api.validateBackup({ version: 2, app: "locked-in-study", exportedAt: "2026-01-01T00:00:00Z", data: {} }).valid, false);
  assert.equal(api.validateBackup({ version: 1, app: "locked-in-study", exportedAt: "bad", data: {} }).valid, false);
  assert.equal(api.validateBackup({ version: 1, app: "locked-in-study", exportedAt: "2026-01-01T00:00:00Z", data: {}, extra: 1 }).valid, false);

  const badType = { version: 1, app: "locked-in-study", exportedAt: "2026-01-01T00:00:00Z", data: { settings: {}, stats: { lockedin_study_streak: "7" }, tasks: {} } };
  assert.equal(api.validateBackup(badType).valid, false);

  const badKey = { version: 1, app: "locked-in-study", exportedAt: "2026-01-01T00:00:00Z", data: { settings: { unknown_key: 1 }, stats: {}, tasks: {} } };
  assert.equal(api.validateBackup(badKey).valid, false);

  const badArray = { version: 1, app: "locked-in-study", exportedAt: "2026-01-01T00:00:00Z", data: { settings: {}, stats: {}, tasks: { lockedin_todos: {} } } };
  assert.equal(api.validateBackup(badArray).valid, false);
});

test("applyBackupData writes validated backup to storage in app storage convention", () => {
  const { sandbox, storage } = createContext();
  const api = sandbox.LockedInDataBackup;
  storage.setItem("lockedin_theme", "light");
  const payload = api.collectBackupData();
  payload.data.settings["lockedin_theme"] = "vibrant";
  payload.data.stats["lockedin_study_streak"] = 99;
  api.applyBackupData(payload);
  assert.equal(storage.getItem("lockedin_theme"), "vibrant");
  assert.equal(storage.getItem("lockedin_study_streak"), "99");

  // malformed payload must be rejected by applyBackupData
  assert.throws(() => api.applyBackupData({ version: 1, app: "locked-in-study", exportedAt: "2026-01-01T00:00:00Z", data: { settings: { nope: 1 }, stats: {}, tasks: {} } }));
});
