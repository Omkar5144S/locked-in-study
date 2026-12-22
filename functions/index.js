const admin = require("firebase-admin");
const { onCall, HttpsError } = require("firebase-functions/v2/https");
const { defineSecret } = require("firebase-functions/params");

if (!admin.apps.length) {
  admin.initializeApp();
}

const GEMINI_API_KEY = defineSecret("GEMINI_API_KEY");

const FREE_DAILY_QUOTA = 15;
const RATE_LIMIT_WINDOW_MS = 60 * 1000; // 1 minute
const RATE_LIMIT_MAX_PER_WINDOW = 5;
const MAX_PROMPT_CHARS = 4000;
const GEMINI_MODEL = "gemini-2.0-flash-lite";

function utcDayKey(nowMs) {
  const d = new Date(nowMs);
  const y = d.getUTCFullYear();
  const m = String(d.getUTCMonth() + 1).padStart(2, "0");
  const day = String(d.getUTCDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

/**
 * Callable proxy for the LOCKED-IN Study free AI tier (non-streaming).
 * Requires Firebase Auth; enforces per-uid rate limit and daily quota via Admin SDK.
 * API key is injected exclusively from Firebase Functions Secrets (`GEMINI_API_KEY`).
 */
exports.senseiProxy = onCall(
  {
    region: "asia-south1",
    secrets: [GEMINI_API_KEY],
    timeoutSeconds: 30,
    memory: "256MiB",
    maxInstances: 10
  },
  async (request) => {
    const uid = request.auth && request.auth.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in required to use free Sensei AI.");
    }

    const prompt = typeof request.data?.prompt === "string" ? request.data.prompt.trim() : "";
    const systemPrompt = typeof request.data?.systemPrompt === "string"
      ? request.data.systemPrompt.trim().slice(0, 1500)
      : "";

    if (!prompt) {
      throw new HttpsError("invalid-argument", "Prompt must not be empty.");
    }
    if (prompt.length > MAX_PROMPT_CHARS) {
      throw new HttpsError(
        "invalid-argument",
        `Prompt exceeds ${MAX_PROMPT_CHARS} character limit for free tier.`
      );
    }

    const nowMs = Date.now();
    const dayKey = utcDayKey(nowMs);
    const db = admin.firestore();
    const usageRef = db.collection("sensei_usage").doc(uid);

    // Atomic rate-limit + daily quota transaction (server-only via Admin SDK).
    const quotaState = await db.runTransaction(async (tx) => {
      const snap = await tx.get(usageRef);
      const data = snap.exists ? snap.data() || {} : {};

      const prevDay = data.dayKey === dayKey;
      const dailyCount = prevDay ? Number(data.dailyCount || 0) : 0;
      const windowStartMs = Number(data.windowStartMs || 0);
      const inSameWindow = nowMs - windowStartMs < RATE_LIMIT_WINDOW_MS;
      const windowCount = inSameWindow ? Number(data.windowCount || 0) : 0;

      if (dailyCount >= FREE_DAILY_QUOTA) {
        return { allowed: false, reason: "quota", dailyCount };
      }
      if (windowCount >= RATE_LIMIT_MAX_PER_WINDOW) {
        return { allowed: false, reason: "rate_limit", dailyCount };
      }

      tx.set(
        usageRef,
        {
          dayKey,
          dailyCount: dailyCount + 1,
          windowStartMs: inSameWindow ? windowStartMs : nowMs,
          windowCount: windowCount + 1,
          updatedAtMs: nowMs
        },
        { merge: true }
      );

      return { allowed: true, dailyCount: dailyCount + 1 };
    });

    if (!quotaState.allowed) {
      if (quotaState.reason === "quota") {
        throw new HttpsError(
          "resource-exhausted",
          `Daily free Sensei limit reached (${FREE_DAILY_QUOTA}/day). Add a BYOK key for unlimited streaming.`
        );
      }
      throw new HttpsError(
        "resource-exhausted",
        "Too many requests. Please wait a minute and try again."
      );
    }

    const apiKey = GEMINI_API_KEY.value();
    if (!apiKey) {
      throw new HttpsError("failed-precondition", "Free AI proxy is not configured on the server.");
    }

    const url = `https://generativelanguage.googleapis.com/v1beta/models/${GEMINI_MODEL}:generateContent?key=${encodeURIComponent(apiKey)}`;
    const body = {
      contents: [
        {
          role: "user",
          parts: [{ text: prompt }]
        }
      ],
      generationConfig: {
        temperature: 0.4,
        maxOutputTokens: 768
      }
    };
    if (systemPrompt) {
      body.systemInstruction = { parts: [{ text: systemPrompt }] };
    }

    let resp;
    try {
      resp = await fetch(url, {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(body)
      });
    } catch (err) {
      throw new HttpsError("unavailable", "Upstream AI provider unreachable.");
    }

    if (!resp.ok) {
      throw new HttpsError("internal", `Upstream AI error (${resp.status}).`);
    }

    const payload = await resp.json();
    const text =
      payload?.candidates?.[0]?.content?.parts
        ?.map((p) => (typeof p?.text === "string" ? p.text : ""))
        .join("")
        .trim() || "";

    if (!text) {
      throw new HttpsError("internal", "Empty response from AI provider.");
    }

    return {
      ok: true,
      text,
      model: GEMINI_MODEL,
      remainingToday: Math.max(0, FREE_DAILY_QUOTA - quotaState.dailyCount)
    };
  }
);
