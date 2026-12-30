# My Story — Web Sharing Wall

A lightweight, read-only web companion for **My Story**. Visitors can browse stories people voluntarily published, grouped by question so multiple perspectives appear together, and share deep links like `?question=pl_001`.

No build step is required. All rendering uses safe DOM APIs (`textContent`), and Firestore queries strictly filter `visibility == "PUBLIC"` to match `firestore.rules`.

## Deploy to Firebase Hosting (3 steps)

1. **Copy your Firebase Web App config:**
   - Open the [Firebase Console](https://console.firebase.google.com/) for project `gen-lang-client-0486958966`.
   - Go to **Project settings → General → Your apps** and add a **Web app** (`</>`) if you don't have one yet.
   - Paste `apiKey` and `appId` into `web-wall/firebase-config.js` (keep `FIRESTORE_DATABASE_ID` as-is).

2. **Enable Firebase Storage (for opt-in photo & video sharing):**
   - In the Firebase Console for `gen-lang-client-0486958966`, open **Build → Storage** and click **Get started**.
   - Opt-in media uploads are stored under `public_stories/{userId}/{storyId}/` and protected by `storage.rules` (owner write/delete only, 25 MB max, images & videos only).

3. **Deploy the web wall and storage rules:**
   From the project root:
   ```bash
   firebase deploy --only hosting,storage
   ```

4. **Share the link:**
   Firebase Hosting will print your public URL (e.g., `https://gen-lang-client-0486958966.web.app`). Every question modal also provides a **Copy link** button to share a specific prompt directly.
