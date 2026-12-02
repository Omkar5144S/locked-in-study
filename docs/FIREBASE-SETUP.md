# Firebase setup (manual, one time)

LOCKED-IN works locally even if Firebase rules are not published, but the console will show
`[PracticeBank] permission-denied` until the rules in this repo are live.

## Publish the rules

1. Open <https://console.firebase.google.com/project/my-study-project-c37cd/firestore/rules>.
2. Copy the entire contents of [`firestore.rules`](../firestore.rules) from this repo.
3. Paste it into the Firebase Console rule editor, replacing the old text.
4. Click **Publish**.

The important rules for the community practice bank are already in that file:

```text
match /pyq_bank/{pyqId} {
  allow read: if true;
  allow create: if isAuthenticated() && isValidPyq(request.resource.data);
  allow update, delete: if false;
}

// 4.2.3 live background presence
match /native_presence/{uid} {
  allow read: if isAuthenticated();
  allow create, update, delete: if isAuthenticated() && request.auth.uid == uid;
}
```

Also make sure `rooms/{roomId}/participants` allows `lastHeartbeat` and `nowPlaying`
in `isValidParticipant()` — the web app writes both fields. `isValidRoom()` must allow
`passcodeHash` for hashed private-room codes.

After publishing, refresh the site. The warning disappears, community questions sync,
and roommates can see live "on YouTube" presence.

## Note

No API keys, tokens, passwords, or keystore material belong in this repository.
Firebase web config is public by design; do not add service-account keys or secrets here.
