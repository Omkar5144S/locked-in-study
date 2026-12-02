# Firebase setup (manual, one time)

LOCKED-IN works locally even if Firestore rules are stale or unpublished, but cloud rooms, live background presence, and the community practice bank will return `permission-denied` (403) until `firestore.rules` is published once in the Firebase Console.

## One-time paste & publish steps

1. Open <https://console.firebase.google.com/project/my-study-project-c37cd/firestore/rules>.
2. Copy the **entire** contents of [`firestore.rules`](../firestore.rules) from this repository.
3. Paste it into the Firebase Console Rules editor, replacing everything currently there.
4. Click **Publish** and wait ~10 seconds for propagation.
5. Refresh the LOCKED-IN web app or reopen the Android app. The "Firestore rules need publishing" banner disappears automatically.

## Required rules & fields covered by `firestore.rules`

Make sure you publish the full file from the repo so all of these are active:

- **`native_presence/{uid}`**: Authenticated read (`allow read: if isAuthenticated()`) and owner-only write (`request.auth.uid == uid`) for live background presence (e.g. "studying on YouTube").
- **`rooms/{roomId}` (`passcodeHash`, `isPrivate`)**: `isValidRoom()` allows `isPrivate` (boolean) and `passcodeHash` (SHA-256 hex string, raw passcodes are never stored).
- **`rooms/{roomId}/participants/{participantId}` (`lastHeartbeat`, `nowPlaying`)**: `isValidParticipant()` allows both `lastHeartbeat` (timestamp/number for stale-peer cleanup) and `nowPlaying` (string).
- **`rooms/{roomId}/connections/{connectionId}`** (+ `callerCandidates` / `calleeCandidates`): Allows authenticated peer-pair WebRTC signaling (`callerId` / `calleeId` match `request.auth.uid`) and ICE candidate exchange.
- **`pyq_bank/{pyqId}`**: Public read (`allow read: if true`) and authenticated valid create for community practice questions.

## Security note

No API keys, tokens, passwords, or keystore material belong in this repository.
Firebase web config is public by design; do not add service-account keys or secrets here.
