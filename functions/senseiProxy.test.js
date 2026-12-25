const test = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");
const path = require("node:path");

const source = fs.readFileSync(path.join(__dirname, "index.js"), "utf8");

function extractConst(name) {
  const match = source.match(new RegExp(`const ${name} = "([^"]+)";`));
  assert.ok(match, `Expected constant ${name} in functions/index.js`);
  return match[1];
}

function buildTierRouter() {
  const defaultModel = extractConst("GEMINI_MODEL");
  const capableModel = extractConst("GEMINI_CAPABLE_MODEL");
  const tierLine = source.match(/const tierRaw = ([^;]+);/);
  const selectLine = source.match(/const selectedModel = ([^;]+);/);
  assert.ok(tierLine, "Expected tierRaw extraction line in functions/index.js");
  assert.ok(selectLine, "Expected selectedModel selection line in functions/index.js");

  const fn = new Function(
    "request",
    "GEMINI_MODEL",
    "GEMINI_CAPABLE_MODEL",
    `const tierRaw = ${tierLine[1]}; const selectedModel = ${selectLine[1]}; return selectedModel;`
  );
  return (tier) => fn({ data: tier === undefined ? undefined : { tier } }, defaultModel, capableModel);
}

const routeTier = buildTierRouter();

test("senseiProxy defines expected default and capable Gemini models", () => {
  assert.equal(extractConst("GEMINI_MODEL"), "gemini-3.5-flash-lite");
  assert.equal(extractConst("GEMINI_CAPABLE_MODEL"), "gemini-helium");
});

test("senseiProxy routes default, empty, and unknown tiers to gemini-3.5-flash-lite", () => {
  assert.equal(routeTier(undefined), "gemini-3.5-flash-lite");
  assert.equal(routeTier(null), "gemini-3.5-flash-lite");
  assert.equal(routeTier(""), "gemini-3.5-flash-lite");
  assert.equal(routeTier("fast"), "gemini-3.5-flash-lite");
  assert.equal(routeTier("unknown"), "gemini-3.5-flash-lite");
  assert.equal(routeTier(123), "gemini-3.5-flash-lite");
});

test("senseiProxy routes capable tier (case-insensitive, trimmed) to gemini-helium", () => {
  assert.equal(routeTier("capable"), "gemini-helium");
  assert.equal(routeTier("CAPABLE"), "gemini-helium");
  assert.equal(routeTier("  Capable  "), "gemini-helium");
});
