# Cloud Functions (`functions/index.js`)

LOCKED-IN Study hosts three Firebase callable Cloud Functions in region `asia-south1` (Node.js 20, `functions/package.json`).

## 1. Free AI Tier (`senseiProxy`)

Zero-key client proxy for users who do not configure a BYOK API key.

- **Region**: `asia-south1`
- **Runtime**: Node.js 20 (`functions/package.json`)
- **Callable name**: `senseiProxy`
- **Streaming**: Disabled for free tier (BYOK keeps 5-surface streaming).
- **Auth**: Firebase Auth required (`request.auth.uid`).
- **Firestore rules**: No client rule change needed; quota docs live at `sensei_usage/{uid}` and are written exclusively by Admin SDK.

## Quota & Rate Limits

| Limit | Value |
| --- | --- |
| Daily quota per UID | `15` requests / UTC day |
| Burst rate limit | `5` requests / 60 seconds |
| Max prompt length | `4,000` characters |
| Max output tokens | `768` tokens |
| Model | `gemini-2.0-flash-lite` |

## Deployment Steps (Run from a trusted machine, NOT Termux)

1. Install Firebase CLI and authenticate:
   ```bash
   npm install -g firebase-tools
   firebase login
   ```
2. Install function dependencies:
   ```bash
   cd functions && npm install
   ```
3. Store your Gemini API key as a Firebase Functions Secret (**never** commit it or put it in `google-services.json`):
   ```bash
   firebase functions:secrets:set GEMINI_API_KEY
   ```
4. Deploy only the function:
   ```bash
   firebase deploy --only functions:senseiProxy
   ```

## Disabling the Free Tier

To disable without shipping an app update:

1. Delete or revoke the secret:
   ```bash
   firebase functions:secrets:destroy GEMINI_API_KEY
   ```
   OR delete the function:
   ```bash
   firebase functions:delete senseiProxy --region asia-south1
   ```
2. Clients automatically fall back to BYOK (if configured) or existing offline behavior.

## Client Routing (`SenseiRouter.kt`)

- BYOK key present → direct BYOK call (with 5-surface streaming).
- No BYOK key + signed-in Firebase user → `senseiProxy` callable (non-streaming).
- Proxy failure / quota exhausted / offline / guest → falls back cleanly to offline policy message. Never hard-fails chat.

## 2. Friends Callables (`acceptFriendRequest`, `removeFriend`)

Cross-user mutual friend writes are server-only via Admin SDK so client Firestore rules never allow writing another user's `friends/{otherUid}/list` subcollection.

- **Region**: `asia-south1` (matches `senseiProxy`)
- **Secrets**: None required (uses ambient Firebase Admin SDK auth)
- **Auth**: Firebase Auth required (`request.auth.uid`)

### `acceptFriendRequest({ fromUid })`
- Verifies `friend_requests/{auth.uid}/incoming/{fromUid}` exists (or both mutual friend docs already exist for idempotency).
- In a single Admin SDK batch write:
  - Writes `friends/{auth.uid}/list/{fromUid}` (`displayName`, `inviteCode`, `mutual: true`, `isMutual: true`, `since: serverTimestamp`, `updatedAt`).
  - Writes `friends/{fromUid}/list/{auth.uid}` (`displayName`, `inviteCode`, `mutual: true`, `isMutual: true`, `since: serverTimestamp`, `updatedAt`).
  - Deletes `friend_requests/{auth.uid}/incoming/{fromUid}`.
- Returns `{ ok: true, friendUid: fromUid, alreadyMutual: boolean }`.

### `declineFriendRequest({ fromUid })`
- Verifies `friend_requests/{auth.uid}/incoming/{fromUid}` exists and deletes it via Admin SDK.
- Idempotent: returns `{ ok: true, fromUid, alreadyRemoved: true }` if already deleted.

### `removeFriend({ friendUid })`
- In a single Admin SDK batch delete, removes both `friends/{auth.uid}/list/{friendUid}` and `friends/{friendUid}/list/{auth.uid}`.
- Idempotent: deleting an already-absent document succeeds.
- Returns `{ ok: true, friendUid }`.

### Deployment (Run from a trusted machine, NOT Termux)

```bash
firebase deploy --only functions:acceptFriendRequest,functions:removeFriend,functions:declineFriendRequest
```
