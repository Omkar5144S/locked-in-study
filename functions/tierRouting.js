const GEMINI_MODEL = "gemini-3.5-flash-lite";
const GEMINI_CAPABLE_MODEL = "gemini-helium";

/**
 * Selects the Gemini model for senseiProxy based on the requested tier.
 * Defaults to GEMINI_MODEL for missing, empty, non-string, or unknown values.
 */
function selectGeminiModel(tier) {
  const tierRaw = typeof tier === "string" ? tier.trim().toLowerCase() : "";
  return tierRaw === "capable" ? GEMINI_CAPABLE_MODEL : GEMINI_MODEL;
}

module.exports = {
  GEMINI_MODEL,
  GEMINI_CAPABLE_MODEL,
  selectGeminiModel
};
