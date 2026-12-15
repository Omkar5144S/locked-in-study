import test from "node:test";
import assert from "node:assert/strict";
import fs from "node:fs";
import path from "node:path";
import vm from "node:vm";

function loadStorageGuard(failing) {
  const sandbox = {
    console,
    setTimeout,
    clearTimeout
  };
  sandbox.window = sandbox;
  sandbox.globalThis = sandbox;
  if (failing) {
    sandbox.localStorage = failing;
  } else {
    const store = new Map();
    sandbox.localStorage = {
      getItem: (k) => (store.has(k) ? store.get(k) : null),
      setItem: (k, v) => store.set(k, String(v)),
      removeItem: (k) => store.delete(k),
      clear: () => store.clear()
    };
  }
  sandbox.addEventListener = () => {};
  const ctx = vm.createContext(sandbox);
  const code = fs.readFileSync(path.join(process.cwd(), "js", "storage-guard.js"), "utf8");
  vm.runInContext(code, ctx, { filename: "js/storage-guard.js" });
  return sandbox;
}

test("storage guard safeGet/safeSet/safeRemove work with a healthy localStorage", () => {
  const s = loadStorageGuard(false);
  const Guard = s.LockedInStorageGuard;
  assert.ok(Guard, "LockedInStorageGuard exposed");
  assert.equal(Guard.safeGet("missing", "fb"), "fb");
  const setRes = Guard.safeSet("k", "v");
  assert.equal(setRes.ok, true);
  assert.equal(s.localStorage.getItem("k"), "v");
  assert.equal(Guard.safeGet("k", null), "v");
  assert.equal(Guard.safeRemove("k"), true);
  assert.equal(Guard.safeGet("k", null), null);
  assert.equal(Guard.safeParseJSON('{"a":1}', null).a, 1);
  assert.equal(Guard.safeParseJSON('not json', null), null);
});

test("storage guard safeSet reports quota errors without throwing", () => {
  const err = new Error("The quota has been exceeded");
  err.name = "QuotaExceededError";
  const failing = {
    getItem: () => null,
    setItem: () => { throw err; },
    removeItem: () => {},
    clear: () => {}
  };
  const s = loadStorageGuard(failing);
  const Guard = s.LockedInStorageGuard;
  const res = Guard.safeSet("k", "v");
  assert.equal(res.ok, false);
  assert.equal(res.quota, true);
  assert.equal(Guard.safeGet("k", null), null);
});
