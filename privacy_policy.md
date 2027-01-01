# LOCKED-IN Study — Privacy Policy

**Last updated: January 1, 2027**

LOCKED-IN Study ("the app", "we", "us") is a local-first study companion for competitive exam preparation. This policy explains in plain language what data the app handles, where it is stored, who can see it, and the choices you have. It applies to the Android app and its public landing page.

## 1. Local-first by design

Your study data is stored on your device first. Core features work without an account:

- Focus timer and study sessions
- Notes, notebooks, handwriting, audio transcripts, and attachments
- PYQ practice, mistake log, revision cards, formula and definition banks
- Mock tests, calendar, habits, and analytics
- Appearance, language, and accessibility preferences

We do not require account creation to use these features. We do not sell your data, and we do not use it for advertising.

## 2. What is stored on your device

Stored locally in the app's private storage (Room database, app preferences, and notebook files):

- **Study progress:** sessions, focus minutes, streak state, PYQ attempts, mistakes, revision cards, mock tests and results, chapter statistics, bookmarks, checkpoints.
- **Notes and artifacts:** notebook pages, handwriting strokes, recognized text, audio recordings and paths, transcripts, PDF-extracted text, photos you attach, and studio outputs. Notes marked **Locked** have their sensitive artifacts (recognized text, transcripts, audio paths, and note content) encrypted at rest on disk; thumbnails, cover previews, search index entries, and version snapshots are suppressed or redacted for locked notes.
- **Preferences:** theme, language, haptics, study goals, notification settings.
- **AI provider keys (BYOK):** if you add your own API key, it is stored only in encrypted on-device storage (Android Keystore-backed EncryptedSharedPreferences). Keys are never uploaded to our servers, never included in exports, logs, crash reports, or cloud backups, and are cleared on sign-out.

## 3. Optional account sync (Firebase)

If you choose to sign in and enable account sync, the app uses Google Firebase (Authentication and Cloud Firestore) to sync your study progress across your devices under your Firebase user ID (`users/{uid}/...`).

- **What syncs:** study sessions, PYQ attempts, mistakes, revision cards, formula and definition banks, mock tests and results, bookmarks, chapter stats, notebook pages, body check-ins, study pods/rooms data, streak/economy state, and a small set of syncable preferences.
- **Security:** data is transmitted over HTTPS/TLS and stored in Firestore scoped to your authenticated user ID. Firestore security rules restrict access to your own documents. On-device sync state (cursors, HLC field maps, and replica watermarks) is stored in app-private preferences.
- **What is not synced to Firestore:** your BYOK API keys, local locked-note encryption keys, theme/locale preferences, and crash logs.
- **Sync conflict handling:** when two devices edit the same record offline, changes are merged per field using Hybrid Logical Clocks (HLC) so disjoint edits are preserved and both devices converge deterministically.
- **Turning sync off:** you can disable auto-sync in Settings → Account → Cloud Sync or sign out at any time. Local data remains on your device.

You can delete your account in Settings → Account → Delete account. Account deletion removes your Firebase account, cloud profile, and synced data associated with that account. Local data is removed only if you also clear app storage or choose the local-data deletion option.

## 4. Optional cloud backup

You may manually export or back up your data (JSON/PDF). Exports are created only when you request them and contain your study data; BYOK keys and locked-note secret keys are never included. You choose where shared or exported files go.

## 5. AI features and third-party providers

AI features are opt-in and require your own API key (Bring Your Own Key) or an on-device model:

- **BYOK cloud AI:** when you trigger an AI action (for example, asking a doubt, generating a plan, or syllabus gap analysis), the relevant prompt is sent directly from your device to the provider you configured (Google Gemini, OpenRouter, DeepSeek, OpenAI, or a custom OpenAI-compatible endpoint) using your key. The provider's own privacy policy applies to that request.
- **On-device local AI:** optional model weights are downloaded to app-private storage and run on-device. Nothing is sent to us.
- **YouTube embedded player:** embedded videos use the YouTube IFrame API; Google's terms and privacy policy apply. Playback data is handled by YouTube, not by us.

We do not operate an AI proxy server and do not receive your prompts or API keys.

## 6. Permissions and device access

The app requests only permissions needed for the features you use:

- **Camera and microphone:** used only in study rooms or when you explicitly record audio/notes; no background recording, no screen reading.
- **Accessibility service (optional):** used only during a focus session to detect distracting apps if you enable Strict Focus. It does not read screen content or keystrokes.
- **Notifications:** for focus timers and reminders.
- **Photos/files:** only when you attach or export content.
- **Usage access (optional):** shows local screen-time statistics if you grant it.

## 7. Your rights and data retention

- Local data stays on your device until you delete it in the app, clear app storage, or uninstall the app.
- Synced data stays in your Firebase account until you delete your account or its data.
- Crash logs are stored locally in app-private storage and are excluded from cloud backup and device transfer; they are shared only when you explicitly choose to share them.
- You can access, export, correct, or delete your data directly in the app (Settings → Data & Storage / Backup & Data / Account).
- You can withdraw consent for optional sync or AI features at any time by disabling them or signing out.

## 8. Children and exam aspirants

The app is intended for students preparing for competitive exams. We do not knowingly collect personal information from children under 13 (or the applicable age in your region) beyond what is stored locally or provided by the account holder. If you believe a child has provided personal data through account sync, contact us and we will help delete it.

## 9. International processing

Firebase authentication and Firestore are provided by Google and may process data on servers in your region or other countries where Google operates, under Google's data protection terms.

## 10. Changes to this policy

We may update this policy as features change. Material changes will be reflected in the app and in the policy's "Last updated" date. Continuing to use the app after an update means you accept the revised policy.

## 11. Contact

Questions about privacy or data deletion: **omkarpatel082010@gmail.com**
