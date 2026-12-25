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
const GEMINI_MODEL = "gemini-3.5-flash-lite";
const GEMINI_CAPABLE_MODEL = "gemini-helium";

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

    // Pre-check daily quota and rate limit without incrementing so upstream
    // failures (404, 5xx, timeout, empty output) never burn user quota.
    const preCheck = await usageRef.get().then((snap) => {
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
      return { allowed: true, dailyCount };
    });

    if (!preCheck.allowed) {
      if (preCheck.reason === "quota") {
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

    const tierRaw = typeof request.data?.tier === "string" ? request.data.tier.trim().toLowerCase() : "";
    const selectedModel = tierRaw === "capable" ? GEMINI_CAPABLE_MODEL : GEMINI_MODEL;
    const url = `https://generativelanguage.googleapis.com/v1beta/models/${selectedModel}:generateContent`;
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
        headers: {
          "Content-Type": "application/json",
          "x-goog-api-key": apiKey
        },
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

    // Deduct quota atomically only after Gemini succeeds with a non-empty response.
    const commitMs = Date.now();
    const quotaState = await db.runTransaction(async (tx) => {
      const snap = await tx.get(usageRef);
      const data = snap.exists ? snap.data() || {} : {};
      const prevDay = data.dayKey === dayKey;
      const dailyCount = prevDay ? Number(data.dailyCount || 0) : 0;
      const windowStartMs = Number(data.windowStartMs || 0);
      const inSameWindow = commitMs - windowStartMs < RATE_LIMIT_WINDOW_MS;
      const windowCount = inSameWindow ? Number(data.windowCount || 0) : 0;

      tx.set(
        usageRef,
        {
          dayKey,
          dailyCount: dailyCount + 1,
          windowStartMs: inSameWindow ? windowStartMs : commitMs,
          windowCount: windowCount + 1,
          updatedAtMs: commitMs
        },
        { merge: true }
      );

      return { dailyCount: dailyCount + 1 };
    });

    return {
      ok: true,
      text,
      model: selectedModel,
      remainingToday: Math.max(0, FREE_DAILY_QUOTA - quotaState.dailyCount)
    };
  }
);

/**
 * Accepts an incoming friend request using Admin SDK so both mutual friend docs
 * can be written atomically without allowing cross-user client writes.
 * Idempotent: succeeds if friend docs already exist.
 */
exports.acceptFriendRequest = onCall(
  {
    region: "asia-south1",
    timeoutSeconds: 15,
    memory: "256MiB",
    maxInstances: 10
  },
  async (request) => {
    const uid = request.auth && request.auth.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in required to accept friend requests.");
    }

    const fromUid = typeof request.data?.fromUid === "string" ? request.data.fromUid.trim() : "";
    if (!fromUid || fromUid === uid) {
      throw new HttpsError("invalid-argument", "A valid fromUid is required.");
    }

    const db = admin.firestore();
    const reqRef = db.doc(`friend_requests/${uid}/incoming/${fromUid}`);
    const myFriendRef = db.doc(`friends/${uid}/list/${fromUid}`);
    const theirFriendRef = db.doc(`friends/${fromUid}/list/${uid}`);

    const [reqSnap, myFriendSnap, theirFriendSnap] = await Promise.all([
      reqRef.get(),
      myFriendRef.get(),
      theirFriendRef.get()
    ]);

    if (!reqSnap.exists && !(myFriendSnap.exists && theirFriendSnap.exists)) {
      throw new HttpsError("not-found", "Friend request not found.");
    }

    if (myFriendSnap.exists && theirFriendSnap.exists && !reqSnap.exists) {
      return { ok: true, friendUid: fromUid, alreadyMutual: true };
    }

    const [myProfileSnap, theirProfileSnap] = await Promise.all([
      db.doc(`public_profiles/${uid}`).get(),
      db.doc(`public_profiles/${fromUid}`).get()
    ]);

    const reqData = reqSnap.exists ? reqSnap.data() || {} : {};
    const myProfile = myProfileSnap.exists ? myProfileSnap.data() || {} : {};
    const theirProfile = theirProfileSnap.exists ? theirProfileSnap.data() || {} : {};

    const nowMs = Date.now();
    const serverTs = admin.firestore.FieldValue.serverTimestamp();

    const myFriendDoc = {
      friendUid: fromUid,
      displayName: String(theirProfile.displayName || reqData.displayName || "Scholar").slice(0, 50),
      inviteCode: String(theirProfile.inviteCode || reqData.inviteCode || "").slice(0, 16),
      mutual: true,
      isMutual: true,
      since: serverTs,
      updatedAt: nowMs
    };

    const theirFriendDoc = {
      friendUid: uid,
      displayName: String(myProfile.displayName || "Scholar").slice(0, 50),
      inviteCode: String(myProfile.inviteCode || "").slice(0, 16),
      mutual: true,
      isMutual: true,
      since: serverTs,
      updatedAt: nowMs
    };

    const batch = db.batch();
    batch.set(myFriendRef, myFriendDoc, { merge: true });
    batch.set(theirFriendRef, theirFriendDoc, { merge: true });
    if (reqSnap.exists) {
      batch.delete(reqRef);
    }
    await batch.commit();

    return { ok: true, friendUid: fromUid, alreadyMutual: false };
  }
);

/**
 * Removes a mutual friend from both users' lists atomically via Admin SDK.
 * Idempotent: succeeds even if one or both docs are already absent.
 */
exports.removeFriend = onCall(
  {
    region: "asia-south1",
    timeoutSeconds: 15,
    memory: "256MiB",
    maxInstances: 10
  },
  async (request) => {
    const uid = request.auth && request.auth.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in required to remove a friend.");
    }

    const friendUid = typeof request.data?.friendUid === "string" ? request.data.friendUid.trim() : "";
    if (!friendUid || friendUid === uid) {
      throw new HttpsError("invalid-argument", "A valid friendUid is required.");
    }

    const db = admin.firestore();
    const batch = db.batch();
    batch.delete(db.doc(`friends/${uid}/list/${friendUid}`));
    batch.delete(db.doc(`friends/${friendUid}/list/${uid}`));
    await batch.commit();

    return { ok: true, friendUid };
  }
);

// Deployment name used by the pending v3.3.0.2 function rollout. Keep the
// existing removeFriend endpoint because released Android clients call it.
exports.removeFriendRequest = exports.removeFriend;

/**
 * Declines an incoming friend request using Admin SDK so client delete rules
 * on friend_requests can remain locked down.
 * Idempotent: succeeds even if the request document is already absent.
 */
exports.declineFriendRequest = onCall(
  {
    region: "asia-south1",
    timeoutSeconds: 15,
    memory: "256MiB",
    maxInstances: 10
  },
  async (request) => {
    const uid = request.auth && request.auth.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in required to decline friend requests.");
    }

    const fromUid = typeof request.data?.fromUid === "string" ? request.data.fromUid.trim() : "";
    if (!fromUid || fromUid === uid) {
      throw new HttpsError("invalid-argument", "A valid fromUid is required.");
    }

    const db = admin.firestore();
    const reqRef = db.doc(`friend_requests/${uid}/incoming/${fromUid}`);
    const reqSnap = await reqRef.get();
    if (!reqSnap.exists) {
      return { ok: true, fromUid, alreadyRemoved: true };
    }

    await reqRef.delete();
    return { ok: true, fromUid, alreadyRemoved: false };
  }
);

function periodStartMs(entryType, nowMs) {
  const d = new Date(nowMs);
  if (entryType === "weekly") {
    const day = d.getUTCDay(); // 0 = Sun, 1 = Mon ...
    const diffToMonday = day === 0 ? 6 : day - 1;
    return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate() - diffToMonday);
  }
  return Date.UTC(d.getUTCFullYear(), d.getUTCMonth(), d.getUTCDate());
}

/**
 * Computes a user's daily or weekly leaderboard entry server-side from their
 * focus sessions and writes leaderboard/{entryType}/entries/{uid} via Admin SDK.
 */
exports.updateLeaderboardEntry = onCall(
  {
    region: "asia-south1",
    timeoutSeconds: 15,
    memory: "256MiB",
    maxInstances: 10
  },
  async (request) => {
    const uid = request.auth && request.auth.uid;
    if (!uid) {
      throw new HttpsError("unauthenticated", "Sign in required to update leaderboard.");
    }

    const entryType = typeof request.data?.entryType === "string"
      ? request.data.entryType.trim().toLowerCase()
      : "";
    if (entryType !== "daily" && entryType !== "weekly") {
      throw new HttpsError("invalid-argument", "entryType must be 'daily' or 'weekly'.");
    }

    const nowMs = Date.now();
    const startMs = periodStartMs(entryType, nowMs);
    const periodKey = typeof request.data?.periodKey === "string" && request.data.periodKey.trim()
      ? request.data.periodKey.trim().slice(0, 20)
      : utcDayKey(nowMs);
    const displayName = typeof request.data?.displayName === "string" && request.data.displayName.trim()
      ? request.data.displayName.trim().slice(0, 50)
      : "Scholar";
    const initials = typeof request.data?.initials === "string" && request.data.initials.trim()
      ? request.data.initials.trim().slice(0, 4)
      : "ST";
    const subjectGoal = typeof request.data?.subjectGoal === "string"
      ? request.data.subjectGoal.trim().slice(0, 100)
      : "Deep Focus";
    const streak = Number.isFinite(Number(request.data?.streak))
      ? Math.max(0, Math.min(10000, Math.floor(Number(request.data.streak))))
      : 0;

    const db = admin.firestore();
    const sessionsSnap = await db.collection(`users/${uid}/sessions`).limit(200).get();

    let totalMinutes = 0;
    let phoneDownMinutes = 0;
    sessionsSnap.forEach((doc) => {
      const data = doc.data() || {};
      const ts = Number(data.endedAtMs || data.completedAtMs || data.updatedAtMs || data.timestampMs || 0);
      if (ts > 0 && ts < startMs) return;
      const mins = Math.max(0, Math.min(720, Math.floor(Number(data.durationMinutes || data.minutes || 0))));
      const pdMins = Math.max(0, Math.min(mins, Math.floor(Number(data.phoneDownMinutes || 0))));
      totalMinutes += mins;
      phoneDownMinutes += pdMins;
    });

    const normalMinutes = Math.max(0, totalMinutes - phoneDownMinutes);
    const points = normalMinutes + Math.round(phoneDownMinutes * 1.5);

    const entryRef = db.doc(`leaderboard/${entryType}/entries/${uid}`);
    await entryRef.set(
      {
        uid,
        displayName,
        initials,
        subjectGoal,
        minutes: totalMinutes,
        points,
        phoneDownMinutes,
        streak,
        periodKey,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        source: "cf"
      },
      { merge: true }
    );

    return {
      ok: true,
      entryType,
      uid,
      periodKey,
      minutes: totalMinutes,
      points,
      phoneDownMinutes
    };
  }
);
