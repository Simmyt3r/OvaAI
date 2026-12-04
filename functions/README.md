# BatchFilter Studio Paystack Cloud Functions

Deploy these Cloud Functions before releasing the Android app to production so `PAYSTACK_SECRET_KEY` never ships inside the APK:

1. Store your Paystack secret key in Firebase Secret Manager:
   ```bash
   firebase functions:secrets:set PAYSTACK_SECRET_KEY
   ```
2. Install dependencies and deploy:
   ```bash
   cd functions && npm install && npm run build && cd ..
   firebase deploy --only functions
   ```
3. Point the Android app at your Cloud Functions base URL (`https://us-central1-<project-id>.cloudfunctions.net`) via `paystack_backend_url` in `app/src/main/res/values/strings.xml`, and remove `PAYSTACK_SECRET_KEY` from `.env`.
4. Register `https://us-central1-<project-id>.cloudfunctions.net/paystackWebhook` as your Paystack Dashboard webhook URL.
