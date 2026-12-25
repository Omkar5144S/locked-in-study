const test = require("node:test");
const assert = require("node:assert/strict");
const {
  GEMINI_MODEL,
  GEMINI_CAPABLE_MODEL,
  selectGeminiModel
} = require("./tierRouting");

test("tierRouting defines expected default and capable Gemini models", () => {
  assert.equal(GEMINI_MODEL, "gemini-3.5-flash-lite");
  assert.equal(GEMINI_CAPABLE_MODEL, "gemini-helium");
});

test("selectGeminiModel routes default, empty, and unknown tiers to gemini-3.5-flash-lite", () => {
  assert.equal(selectGeminiModel(undefined), "gemini-3.5-flash-lite");
  assert.equal(selectGeminiModel(null), "gemini-3.5-flash-lite");
  assert.equal(selectGeminiModel(""), "gemini-3.5-flash-lite");
  assert.equal(selectGeminiModel("fast"), "gemini-3.5-flash-lite");
  assert.equal(selectGeminiModel("unknown"), "gemini-3.5-flash-lite");
  assert.equal(selectGeminiModel(123), "gemini-3.5-flash-lite");
});

test("selectGeminiModel routes capable tier (case-insensitive, trimmed) to gemini-helium", () => {
  assert.equal(selectGeminiModel("capable"), "gemini-helium");
  assert.equal(selectGeminiModel("CAPABLE"), "gemini-helium");
  assert.equal(selectGeminiModel("  Capable  "), "gemini-helium");
});
