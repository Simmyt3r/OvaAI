# OvaAI Deployment Guide (SiLab & Co. Technologies Ltd.)

This guide walks through deploying **OvaAI** (`com.aistudio.batchfilter.kmpqzx`) end-to-end:
1. Deploying Firebase Firestore security rules and Paystack Cloud Functions
2. Configuring Paystack webhooks and live keys
3. Generating a production upload keystore and configuring Google Sign-In SHA-1 fingerprints
4. Building `.aab` and `.apk` files automatically with GitHub Actions
5. Publishing to Google Play Console

---

## 1. Deploy Firebase Backend (Firestore Rules + Cloud Functions)

Your Firebase project is already linked in `app/google-services.json` and `firebase.json`:
- **Firebase Project ID**: `gen-lang-client-0178083294`
- **Firestore Database ID**: `ai-studio-android-ovaai-5345705a-fd68-4795-a468-f990c0355fa5`
- **Cloud Functions Source**: `functions/src/index.ts` (Node.js 20)

### Step 1.1: Install Firebase CLI and log in
```bash
npm install -g firebase-tools
firebase login
firebase use gen-lang-client-0178083294
```
> Note: Deploying Cloud Functions v2 requires the Firebase **Blaze (Pay-as-you-go)** billing plan on your Google Cloud / Firebase project.

### Step 1.2: Deploy Firestore Security Rules
```bash
firebase deploy --only firestore:rules
```

### Step 1.3: Set Paystack Secret Key on Firebase Functions & Deploy
Store your live (or test) Paystack secret key in Firebase Secret Manager (never commit it to git):
```bash
cd functions
npm install
npm run build
cd ..

firebase functions:secrets:set PAYSTACK_SECRET_KEY
# Paste your Paystack sk_live_... (or sk_test_...) key when prompted

firebase deploy --only functions
```
When deployment finishes, Firebase CLI prints 4 HTTPS function URLs. Note their shared base URL, for example:
`https://us-central1-gen-lang-client-0178083294.cloudfunctions.net`

---

## 2. Connect Paystack Webhook & App Backend URL

1. **Point OvaAI to your Cloud Functions URL**:
   Open `app/src/main/res/values/strings.xml` and set `paystack_backend_url` to your deployed Cloud Functions base URL (no trailing slash):
   ```xml
   <string name="paystack_backend_url" translatable="false">https://us-central1-gen-lang-client-0178083294.cloudfunctions.net</string>
   ```
   When `paystack_backend_url` is set, the app routes payment initialization, verification, and auto-renewal through Firebase Cloud Functions (`initializePaystackCheckout`, `verifyPaystackPayment`, `updateSubscriptionRenewal`) instead of needing `PAYSTACK_SECRET_KEY` inside the APK.

2. **Remove client-side `PAYSTACK_SECRET_KEY` for production**:
   Make sure `.env` (and any GitHub `PAYSTACK_SECRET_KEY` secret) is removed or left unset once `paystack_backend_url` is configured so no Paystack secret key is bundled into your release APK/AAB.

3. **Register Paystack Webhook**:
   - Log in to **Paystack Dashboard** -> **Settings** -> **API Keys & Webhooks**.
   - Set **Live Webhook URL** to:
     `https://<your-region>-gen-lang-client-0178083294.cloudfunctions.net/paystackWebhook`
   - Set **Callback URL** (if configured in dashboard) to `https://batchfilter.studio/paystack/callback`.

4. **(Production Security Tightening)**:
   Once `paystack_backend_url` is live and all users are on the backend flow, restrict `firestore.rules` so clients cannot write directly to `users/{userId}/payments/{paymentId}` or upgrade `tier` client-side (leaving those updates exclusively to the Admin SDK in `functions/src/index.ts`), then run `firebase deploy --only firestore:rules`.

---

## 3. Generate a Production Play Upload Keystore

Never publish to Google Play using `debug.keystore`. Generate a private upload keystore locally:

```bash
keytool -genkeypair -v \
  -keystore ovaai-upload.jks \
  -keyalg RSA \
  -keysize 2048 \
  -validity 10000 \
  -alias ovaai-upload
```
Keep `ovaai-upload.jks` and its passwords in a secure password manager — **never commit it to GitHub**.

Get your keystore's SHA-1 fingerprint for Firebase Google Sign-In:
```bash
keytool -list -v -keystore ovaai-upload.jks -alias ovaai-upload
```
Encode the keystore to base64 for GitHub Actions:
```bash
# macOS
base64 -i ovaai-upload.jks | pbcopy

# Linux
base64 -w 0 ovaai-upload.jks
```

---

## 4. Configure GitHub Actions Secrets (for Signed AAB & APK Builds)

The workflow file `.github/workflows/android-build.yml` runs automatically on pushes/PRs to `main`/`master`, on version tags (`v*`), or manually from **GitHub -> Actions -> Build OvaAI Android AAB & APK -> Run workflow**.

To sign release `.aab` and `.apk` outputs with your production upload key, add these **Repository Secrets** under **GitHub Repo -> Settings -> Secrets and variables -> Actions**:

| Secret Name | Required? | Description |
|---|---|---|
| `UPLOAD_KEYSTORE_BASE64` | For Play Store release | Base64-encoded contents of `ovaai-upload.jks` |
| `UPLOAD_KEYSTORE_PASSWORD` | For Play Store release | Store password chosen during `keytool` |
| `UPLOAD_KEY_ALIAS` | For Play Store release | Key alias (e.g., `ovaai-upload`) |
| `UPLOAD_KEY_PASSWORD` | For Play Store release | Key password chosen during `keytool` |
| `GOOGLE_SERVICES_JSON_BASE64` | Optional | Base64-encoded updated `app/google-services.json` (if you keep Play SHA-1 updated outside git) |
| `PAYSTACK_SECRET_KEY` | Optional (testing only) | Only if building a test APK without Cloud Functions; omit in production when `paystack_backend_url` is set |

### Downloading Built `.aab` and `.apk` Files
1. Open your repository on GitHub -> **Actions** tab.
2. Click the latest **Build OvaAI Android AAB & APK** run (or click **Run workflow**).
3. Scroll to **Artifacts** at the bottom of the run summary:
   - **`OvaAI-aab`** -> contains `OvaAI-release.aab` (upload this to Google Play Console).
   - **`OvaAI-apk`** -> contains `OvaAI-release.apk` and `OvaAI-debug.apk` (install directly on Android phones).
4. To publish a tagged GitHub Release automatically with all 3 files attached:
   ```bash
   git tag v1.1.0
   git push origin v1.1.0
   ```

---

## 5. Publish on Google Play Console & Register Play App Signing SHA-1

1. **Increment version numbers** before each new Play release in `app/build.gradle.kts`:
   - `versionCode` (integer, must increase strictly on every upload, e.g., `2`, `3`, ...)
   - `versionName` (e.g., `"1.1.0"`)
2. Open **Google Play Console** -> **Create app** -> **OvaAI**.
3. Complete the store listing, Privacy Policy URL (`https://silabs.com.ng/privacy` or your hosted policy), Data Safety form (declare Google Sign-In email/name, payment history, and local photo processing), and Content Rating.
4. Go to **Testing -> Internal testing** (recommended first) or **Production** -> **Create new release**.
5. Upload `OvaAI-release.aab` (enable **Play App Signing** when prompted).
6. **CRITICAL for Google Sign-In**:
   - In Google Play Console, go to **Setup -> App integrity -> App signing**.
   - Copy the **App signing key certificate SHA-1** (and optionally the Upload key SHA-1).
   - Open **Firebase Console -> Project Settings -> Your apps (`com.aistudio.batchfilter.kmpqzx`) -> Add fingerprint** and paste both SHA-1 fingerprints.
   - Download the updated `google-services.json`, replace `app/google-services.json` (or update `GOOGLE_SERVICES_JSON_BASE64` in GitHub Secrets), and rebuild before promoting to Production.
7. Submit the release for Google Play review.
