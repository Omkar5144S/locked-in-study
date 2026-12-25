# Blaze Deploy Checklist

Run these 3 commands once Firebase Blaze billing is enabled on the project (all Cloud Functions code in `functions/index.js` is already audited and ready — do **not** enable `enforceAppCheck: true` until Android App Check Console registration is complete).

1. Store the Gemini API key in Firebase Functions Secrets:
   ```bash
   firebase functions:secrets:set GEMINI_API_KEY
   ```

2. Install dependencies inside `functions/`:
   ```bash
   cd functions && npm install && cd ..
   ```

3. Deploy all Cloud Functions (`senseiProxy`, `acceptFriendRequest`, `removeFriend`, `removeFriendRequest`, `declineFriendRequest`, `updateLeaderboardEntry`):
   ```bash
   firebase deploy --only functions
   ```
