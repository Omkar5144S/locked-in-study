# Firebase project setup

## Project ID

The Android configuration in `android-twa/app/google-services.json` uses project ID **`my-study-project-c37cd`**. Read it from the `project_info.project_id` field in that file. The Firestore rules workflows also deploy explicitly to this project ID.

## GitHub Actions secrets

For automatic Firestore rules deployment, configure either of these repository secrets under **GitHub → Settings → Secrets and variables → Actions → New repository secret**:

- **`FIREBASE_SERVICE_ACCOUNT` (recommended):** paste the entire JSON key file for a Google Cloud service account with permission to deploy Firebase/Firestore rules. In the `firestore-rules.yml` workflow this is preferred when set.
- **`FIREBASE_TOKEN` (fallback):** paste a Firebase CLI token. On a trusted machine with Firebase CLI installed, run `firebase login:ci` and save the returned token as the secret. The CLI's CI-token flow is legacy; prefer a service-account key when setting up new credentials. In the release workflow, if both secrets are set, the token is used for the deploy command.

If neither is set, Firestore rules deployment is skipped. Store the credential value as the secret, not a file path. Do not commit either value.

### Service-account JSON format

`FIREBASE_SERVICE_ACCOUNT` must contain the raw contents of the downloaded service-account JSON key file, including the braces and all fields. It is a JSON object like this (values below are placeholders; use the downloaded file unchanged):

```json
{
  "type": "service_account",
  "project_id": "my-study-project-c37cd",
  "private_key_id": "<key-id>",
  "private_key": "-----BEGIN PRIVATE KEY-----\n<key-data>\n-----END PRIVATE KEY-----\n",
  "client_email": "<service-account-name>@my-study-project-c37cd.iam.gserviceaccount.com",
  "client_id": "<numeric-client-id>",
  "auth_uri": "https://accounts.google.com/o/oauth2/auth",
  "token_uri": "https://oauth2.googleapis.com/token",
  "auth_provider_x509_cert_url": "https://www.googleapis.com/oauth2/v1/certs",
  "client_x509_cert_url": "<downloaded-certificate-url>",
  "universe_domain": "googleapis.com"
}
```

Firebase Console: **Project settings → Service accounts → Firebase Admin SDK → Generate new private key**; download the JSON and paste its complete contents into the GitHub secret.

## Android `google-services.json`

To re-download the Android config, open **Firebase Console → Project settings → General → Your apps → Android app (`app.omkar.lockedin`) → Download `google-services.json`**. Place it at `android-twa/app/google-services.json`. Check that `project_info.project_id` is `my-study-project-c37cd`. This file is git-ignored and should not be committed.

`FIREBASE_GOOGLE_SERVICES_JSON` is the raw contents of that same file, used as an environment variable by Gradle when the local file is absent. The current GitHub workflows do not read this secret, so adding it to repository Actions secrets alone does not configure Android builds.

## Weekly review feedback + email notifications (T1)

The weekly review sheet writes create-only documents to the Firestore `feedback/{autoId}` collection (fields: `uid`, `rating`, `comment`, `createdAtMs`, `appVersion`, `platform`, `createdAt`).

### 1. Firestore rules addition

Add this block inside `service cloud.firestore { match /databases/{database}/documents { ... } }` in `firestore.rules` (e.g. next to `exam_demand`), then publish:

```
    match /feedback/{feedbackId} {
      allow create: if isAuthenticated()
        && request.resource.data.uid == request.auth.uid
        && request.resource.data.rating is number
        && request.resource.data.rating >= 1
        && request.resource.data.rating <= 5
        && (!('comment' in request.resource.data)
            || (request.resource.data.comment is string && request.resource.data.comment.size() <= 300));
      allow read, update, delete: if false;
    }
```

Publish via Firebase Console (**Firestore Database → Rules → Publish**) or commit `firestore.rules` so the rules workflow deploys it.

### 2. Trigger Email from Firestore extension (5 min, one-time)

1. Open **Firebase Console → project `my-study-project-c37cd` → Extensions → Browse extensions**.
2. Search **“Trigger Email from Firestore”** (official Firebase extension) → **Install**.
3. Configure:
   - **Cloud Firestore collection:** `feedback`
   - **Email field:** leave blank (the extension accepts a document-level `to` if present; otherwise use the template/`to` default)
   - **SMTP connection URI** (e.g. SendGrid/Mailgun/Gmail app password) — required by the extension
   - **Default FROM address:** the sender mailbox configured in your SMTP provider
4. To send each feedback doc to the owner, either add a `to` field in the feedback document (not required by the app today) or set the extension **Templates** parameters so the recipient defaults to `omkarpatel082010@gmail.com`.
5. Install takes ~2-5 minutes. Test by submitting once from the app; check **Firestore → Extensions → Trigger Email → Firestore writes log** and the Firebase Console **Functions logs**.

### 3. App-side fallback

If the device is offline or the submit fails, the app queues feedback in SharedPreferences (`feedback_queue`) and retries on the next app open. No client read access to `feedback` is granted.

## Regenerating a service-account key

In **Firebase Console → Project settings → Service accounts → Firebase Admin SDK**, choose **Generate new private key**, download the new JSON, replace the `FIREBASE_SERVICE_ACCOUNT` GitHub Actions secret with the complete contents, then revoke/delete the old key in the Google Cloud service-account key management page. Keep the replacement key private and out of the repository.
