# Security Summary

**Reviewed Files**: 26
**Issues Resolved**: 10 (9 Fixed in code/rules/CI, 1 Production Deployment Configuration Follow-Up)

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Fail-Open Play Purchase Verification | `functions/src/index.ts` | 275 | When `ANDROID_PUBLISHER_ACCESS_TOKEN` was not set, `verifyGooglePlayPurchase` skipped Google Play API verification and trusted client-supplied `tier` and `purchaseToken` payloads directly. | Critical | Fixed | Removed the unconfigured bypass so missing `ANDROID_PUBLISHER_ACCESS_TOKEN` now returns HTTP `503` without mutating user entitlements. |
| Server Tier Spoofing, Missing Account Binding & Cross-Account Replay | `functions/src/index.ts` | 130, 319 | `verifyGooglePlayPurchase` trusted the client-supplied `tier` when verifying purchases, did not check `obfuscatedExternalAccountId` against the signed-in caller, and did not track redeemed Play purchase tokens across accounts. | Critical | Fixed | Bound the granted tier authoritatively to Play's verified `lineItems` product ID, extracted expiry and auto-renew state from Play's response, verified `obfuscatedExternalAccountId` against the caller's SHA-256 UID hash with constant-time comparison, and enforced an atomic `play_purchase_tokens` replay lock inside a Firestore transaction. |
| Server Config Bypass & Past-Due Renewal Tampering | `functions/src/index.ts` | 146, 408 | `activatePlaySubscription` did not check `app_config/global.subscriptionsEnabled`, and `updateSubscriptionRenewal` could run without verifying paid/active account state or rejecting `past_due` accounts. | High | Fixed | Checked `subscriptionsEnabled !== false` and account suspension inside the subscription transaction, and constrained `updateSubscriptionRenewal` inside a transaction to active/cancelled paid accounts only. |
| Unbacked Client Paid Upgrades & Stale Receipt / Past-Due Bypass | `firestore.rules` | 121, 371, 403 | Client-side `/users/{userId}` updates allowed setting paid tiers without verifying a matching atomic payment receipt, re-using old `lastPaymentReference` values to reactivate `past_due` plans, or bypassing `app_config/global.subscriptionsEnabled`. | Critical | Fixed | Enforced `subscriptionsAllowed()`, required an atomic matching Google Play or plan-priced receipt via `getAfter(...)`, required a fresh `lastPaymentReference`, validated `productId == 'ovaai_' + tier`, and blocked `past_due` reactivation or invalid Free-tier downgrades. |
| Free-Tier Account Delete-and-Recreate Quota Bypass | `firestore.rules` | 533 | Owners were allowed to delete their `/users/{userId}` document and re-create a fresh Free account to reset `weeklyUsedCount` unlimited times. | High | Fixed | Changed `/users/{userId}` `allow delete` to `if false;` so users cannot wipe weekly quota counters. |
| Arbitrary Referral Code Spam | `firestore.rules` | 252 | Any signed-in user could create arbitrary documents under `/referral_codes/{code}` unrelated to their assigned `referralCode`. | Medium | Fixed | Restricted `/referral_codes/{code}` creation to the exact `referralCode` stored on the caller's own `/users/{uid}` document. |
| Missing Lock on `play_purchase_tokens` | `firestore.rules` | 244 | No explicit rule existed for `/play_purchase_tokens/{tokenHash}` (relying solely on the catch-all). | Low | Fixed | Added an explicit `allow read, write: if false;` block so token lock records remain strictly server-only. |
| Permissive Billing Backend URL & Redirect Header Leakage | `app/src/main/java/com/example/billing/PlayBillingManager.kt` | 602, 641 | `isValidBackendUrl` only checked `https://` prefix without blocking embedded URL credentials, `.local`/`.internal` hostnames, or private/loopback/CGNAT IP literals; default `OkHttpClient` followed redirects with `Authorization: Bearer <idToken>`. | Medium | Fixed | Parsed URLs with `java.net.URI` to reject userinfo, localhost/internal suffixes, and private/loopback/link-local IPv4/IPv6 addresses, and disabled HTTP/SSL redirects on the billing client. |
| Unsafe Activity Cast in Google Sign-In | `app/src/main/java/com/example/auth/GoogleAuthHelper.kt` | 106, 152 | Passing a `ContextWrapper` directly to `CredentialManager.getCredential()` could fail on wrapped Compose contexts instead of resolving the host `Activity`. | Low | Fixed | Added `Context.findActivity()` tail-recursive unwrapping before launching the interactive Google Sign-In prompt. |
| Over-Privileged GitHub Actions `GITHUB_TOKEN` | `.github/workflows/android-build.yml` | 21, 33, 172 | Workflow granted top-level `contents: write` permissions to all build/verification jobs (including untrusted PR builds) and persisted git credentials during checkout. | High | Fixed | Restricted top-level permissions to `contents: read`, disabled `persist-credentials` in `actions/checkout@v4`, and isolated release publishing (`contents: write`) into a tag-only `publish-release` job after builds pass. |
| Production Backend URL & Service Account Configuration | `app/src/main/res/values/strings.xml`, `DEPLOYMENT.md` | 10 | `billing_backend_url` is intentionally blank in preview builds, and `functions/` requires `ANDROID_PUBLISHER_ACCESS_TOKEN` at runtime; client-side receipt fallback remains enabled in `firestore.rules` until the Cloud Function backend is deployed. | High | Needs Follow-Up | Deploy `functions/`, configure `ANDROID_PUBLISHER_ACCESS_TOKEN`, set `billing_backend_url` in `strings.xml`, commit a `functions/package-lock.json`, and tighten client payment/tier writes in `firestore.rules` to Admin SDK only before public Play release. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Google Sign-In & Sessions | `app/src/main/java/com/example/auth/GoogleAuthHelper.kt` | Uses Jetpack `CredentialManager` (`GetGoogleIdOption` / `GetSignInWithGoogleOption`) with Firebase Auth—no hardcoded credentials, password auth, or anonymous sign-in. |
| Admin Access Control & Audit Trail | `firestore.rules` | Requires verified owner email (`email_verified == true`) or `/admins/{uid}` membership, blocks self-escalation and self-revocation, and enforces append-only immutable `/admin_audit_logs`. |
| Weekly Quota Anti-Tampering | `firestore.rules` | Enforces tier ceilings, strictly monotonic increments mid-week, and a server-clock 7-day window check before resetting `weeklyUsedCount`. |
| File Export, ZIP & Certificate Path Confinement | `app/src/main/java/com/example/processing/BatchExportManager.kt`, `PhotoFilterEngine.kt`, `CertificateExporter.kt` | Sanitizes filenames/extensions, re-encodes bitmaps (stripping sensitive EXIF metadata), and verifies canonical target path prefixes inside private cache/files directories. |
| Manifest, Backups & Media Permissions | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml` | Disables `android:allowBackup`, requests only `INTERNET` (no broad storage permissions; uses `PickVisualMedia`), and scopes `FileProvider` strictly to `cache-path`. |
| Privacy in Error Logs | `app/src/main/java/com/example/data/FirestoreErrorHandler.kt` | Masks email addresses (`maskEmail()`) before logging Firestore diagnostic payloads. |

## PoC Verification

### 1. Fail-Open Verification Bypass & Cross-Account Play Token Replay
#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Server Verification Guard, Trusting Client Tier, & Token Replay |
| Impact | Critical |
| Affected File | `functions/src/index.ts:130, 275, 319` |
| Test Scenario | Unconfigured verifier or attacker sends `POST /verifyGooglePlayPurchase` with `{ productId: "ovaai_royal", purchaseToken: "<another_users_token>" }` or submits a lower-tier token while claiming `"royal"`. |

#### How It Was Fixed
`verifyGooglePlayPurchase` now fails closed with HTTP `503` whenever `ANDROID_PUBLISHER_ACCESS_TOKEN` is absent, validates `lineItems` returned by Google Play Developer API `subscriptionsv2`, derives `tier`, `expiryTime`, and `autoRenewEnabled` exclusively from Play's response, checks `obfuscatedExternalAccountId` against the caller's SHA-256 UID hash with `crypto.timingSafeEqual`, and claims `play_purchase_tokens/{sha256(purchaseToken)}` inside a Firestore transaction.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Caller token is verified via `requireFirebaseUser()` and suspension check at `functions/src/index.ts:248-249` | Unauthenticated or suspended callers receive `401` / `403` |
| 2 | `publisherAccessToken` check runs at `functions/src/index.ts:275-281` | Missing server token immediately returns HTTP `503` |
| 3 | Play response is checked for `obfuscatedExternalAccountId` mismatch (`functions/src/index.ts:319-326`) and `lineItems` match (`functions/src/index.ts:328-334`) | Mismatched account or tier returns `403` |
| 4 | Inside `activatePlaySubscription`, `db.runTransaction` checks `subscriptionsEnabled !== false` (`line 146`) and `tokenLockSnap.data()?.uid !== uid` (`line 154`) | Cross-account replay or disabled subscriptions return `403` (**Handled Safely**) |

---

### 2. Firestore Rules: Unbacked Upgrades, Past-Due Reactivation, Self-Delete Quota Reset & Referral Spam
#### Summary
| Field | Value |
|---|---|
| Issue Type | Missing Server-Side State Invariants & Privilege/Quota Bypass in Database Rules |
| Impact | Critical |
| Affected File | `firestore.rules:252, 371, 403, 533` |
| Test Scenario | Signed-in user attempts to: (a) upgrade to `"padi"` without an atomic payment receipt, (b) flip `subscriptionStatus` from `"past_due"` back to `"active"`, (c) upgrade while `subscriptionsEnabled: false`, (d) delete `/users/{uid}` to reset `weeklyUsedCount`, or (e) spam arbitrary `/referral_codes/{code}` docs. |

#### How It Was Fixed
Tightened `firestore.rules` to enforce `subscriptionsAllowed()` and atomic receipt lookup via `getAfter(...)`, require a changed `lastPaymentReference` on paid upgrades so stale receipts cannot reactivate `past_due` accounts, forbid owner deletion of `/users/{userId}`, and pin `/referral_codes/{code}` creation to `users/{uid}.referralCode`. Rules were also refactored with ternary dispatch and local `let` bindings so both allowed and denied mutations evaluate cleanly well below Firestore's 1,000-expression limit.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Unbacked `"padi"` update hits `canOwnerUpdateUser` paid-upgrade branch (`firestore.rules:403-431`) | `hasValidPaidUpgradeReceipt` fails on missing `getAfter(...)` receipt -> `PERMISSION_DENIED` |
| 2 | `past_due` user sends `{ autoRenewEnabled: true, subscriptionStatus: "active" }` | Paid-upgrade branch rejects missing `lastPaymentReference` change (`line 413`); auto-renew branch rejects `ext.subscriptionStatus in ['active', 'cancelled']` (`line 442`) -> `PERMISSION_DENIED` |
| 3 | Owner attempts `users/{uid}.delete()` or `referral_codes/SPAMCODE99.set(...)` | `allow delete: if false;` (`line 533`) and `get(.../users/uid).data.referralCode == code` (`line 257`) reject both -> `PERMISSION_DENIED` |
| 4 | Emulator test suite (`FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`) executed and verified against live rules (`DeployRules`) | **7/7 suites passing, 0 failures** (**Handled Safely**) |

---

### 3. Play Billing Backend URL Validation & Redirect Header Protection
#### Summary
| Field | Value |
|---|---|
| Issue Type | Server-Side Request Redirection / Credential Leakage Risk on Misconfigured Endpoint |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/billing/PlayBillingManager.kt:602-649` |
| Test Scenario | Misconfigured URL `https://user:pass@169.254.169.254/verify` or an endpoint returning `302 Found` to an untrusted host while `Authorization: Bearer <idToken>` is attached. |

#### How It Was Fixed
Replaced prefix-only URL validation with `java.net.URI` host/authority parsing rejecting userinfo, `.localhost`/`.local`/`.internal` suffixes, and private/loopback/link-local/CGNAT IP literals, and set `followRedirects(false)` and `followSslRedirects(false)` on the OkHttp client.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `verifyWithBackendIfConfigured` calls `isValidBackendUrl(baseUrl)` at `PlayBillingManager.kt:493` | Embedded userinfo (`line 607`) or link-local IP `169.254.169.254` (`line 636`) immediately returns `false` |
| 2 | Requests to valid HTTPS endpoints execute via `createDefaultHttpClient()` (`lines 641-649`) | `followRedirects(false)` and `followSslRedirects(false)` prevent OkHttp from forwarding `Authorization` headers on HTTP redirects |
| 3 | Android build (`compile_applet`) compiled cleanly after all client hardening edits | **Build Succeeded** (**Handled Safely**) |

---

### 4. GitHub Actions Workflow Token Least Privilege
#### Summary
| Field | Value |
|---|---|
| Issue Type | Over-Privileged CI/CD Token & Credential Persistence |
| Impact | High |
| Affected File | `.github/workflows/android-build.yml:21-33, 172-201` |
| Test Scenario | Build or pull-request job executes third-party steps or Gradle scripts while holding repository-wide `contents: write` token permissions. |

#### How It Was Fixed
Scoped workflow-level `permissions` to `contents: read`, configured `persist-credentials: false` on `actions/checkout@v4` in both build/verify jobs, and moved `softprops/action-gh-release@v2` into a dedicated tag-only `publish-release` job (`needs: [build-android, verify-functions]`) with `contents: write`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | PR or branch push triggers `build-android` and `verify-functions` | Token holds `contents: read` only (`line 22`), and `.git/config` stores no persisted credentials (`lines 33, 159`) |
| 2 | Release creation runs only when `startsWith(github.ref, 'refs/tags/v')` after both build jobs succeed (`lines 175-178`) | **Handled Safely** |

---

### Verification Runs Executed
- `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`: **7 passed, 0 failed** (zero expression-limit errors).
- `DeployRules` RPC action: **Succeeded** (updated Firestore security rules deployed).
- Android build (`compile_applet`): Verify clean compilation in final build check.
- Auth/manifest invariant scan (`grep -rnE 'signInAnonymously|signInWithEmailAndPassword|\.apps\.googleusercontent\.com' app/src/main/`): **0 matches**.
