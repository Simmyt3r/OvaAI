# Security Summary

**Reviewed Files**: 22
**Issues Resolved**: 9 (8 Fixed in code, 1 Architecture Follow-Up for Production)

### Issues Resolved
| Area | File | Line | What Was Happening | Impact | Status | How It Was Fixed |
|---|---|---|---|---|---|---|
| Payment Reference Hijacking | `functions/src/index.ts` | 288 | `verifyPaystackPayment` only checked transaction ownership if `metadata.user_id` was present, allowing any signed-in user to claim a transaction lacking `user_id` metadata or swap tier metadata. | High | Fixed | Required valid `user_id` matching the signed-in caller plus matching `tier` and `billing_cycle` metadata, checked suspension status, and synced atomic referral qualification inside `activatePaidSubscription`. |
| Webhook Account Path Injection | `functions/src/index.ts` | 346 | `paystackWebhook` passed `metadata.user_id` straight into `db.collection("users").doc(...)` without validating UID format. | High | Fixed | Added `isSafeUid()` format validation (`^[a-zA-Z0-9_\-]{1,128}$`) across all webhook event handlers and `requireFirebaseUser`. |
| Checkout Reference Swapping & Missing Owner Check | `app/src/main/java/com/example/viewmodel/BatchFilterViewModel.kt`, `app/src/main/java/com/example/paystack/PaystackRepository.kt`, `app/src/main/java/com/example/paystack/PaystackApiService.kt` | 972, 131, 50 | Callback redirect query parameters (`?reference=` / `?trxref=`) could override the active checkout reference, and Direct Mode verification did not inspect returned transaction metadata. | High | Fixed | Locked verification strictly to the initialized session reference, rejected mismatched callback overrides, parsed transaction `metadata`, and enforced matching `user_id`, `tier`, and `billing_cycle`. |
| Unvalidated Proxy Endpoint URL | `app/src/main/java/com/example/paystack/PaystackRepository.kt` | 47, 365 | Backend proxy configuration only checked `https://` prefix, permitting localhost, loopback, private-network IPs, or URL authority credentials if misconfigured. | Medium | Fixed | Added `isValidBackendProxyUrl()` to enforce HTTPS with no embedded userinfo and block loopback, link-local, `.local`, and private IPv4 addresses. |
| Checkout WebView Isolation & Cleanup | `app/src/main/java/com/example/ui/PaystackCheckoutDialog.kt` | 179 | Checkout `WebView` relied on platform defaults for mixed content and file URL access and retained cache/history/form data after closing. | Medium | Fixed | Enforced `MIXED_CONTENT_NEVER_ALLOW`, disabled file/universal URL access and multi-window popups, enabled Safe Browsing (API 26+), and cleared/destroyed the `WebView` on dispose. |
| File & ZIP Path Traversal | `app/src/main/java/com/example/processing/BatchExportManager.kt`, `app/src/main/java/com/example/processing/PhotoFilterEngine.kt` | 110, 403 | Exported photo filenames, extensions from untrusted content providers, ZIP entries, and thumbnail paths lacked strict canonical directory confinement. | Medium | Fixed | Sanitized extensions (`^[a-z0-9]{1,8}$`), ZIP entry names, and history IDs (`[a-zA-Z0-9_-]`), and enforced canonical path containment inside the target directory. |
| Device Backup Data Exposure | `app/src/main/AndroidManifest.xml` | 7 | `android:allowBackup` was enabled, permitting ADB or cloud backup extraction of private app thumbnails and local caches. | Low | Fixed | Set `android:allowBackup="false"` in the Android manifest. |
| Email Exposure in Error Logs | `app/src/main/java/com/example/data/FirestoreErrorHandler.kt` | 20, 42 | Firestore error payloads logged full user and provider email addresses to Android logcat. | Low | Fixed | Added `maskEmail()` so logged error diagnostics redact email local parts (`s***@domain.com`). |
| Client-Side Secret Key & Payment Writes | `app/src/main/java/com/example/paystack/PaystackRepository.kt`, `firestore.rules` | 44, 347 | Direct Paystack mode uses `BuildConfig.PAYSTACK_SECRET_KEY` and allows authenticated clients to write verified receipts to Firestore so AI Studio preview works without deployed Cloud Functions. | High | Needs Follow-Up | Before public Play Store release, deploy `functions/src/index.ts`, set `paystack_backend_url`, remove `PAYSTACK_SECRET_KEY` from client Secrets, and restrict `payments` and paid `tier` updates in `firestore.rules` to Admin SDK only. |

### Safeguards Verified
| Area | File | How It's Protected |
|---|---|---|
| Google Sign-In & Sessions | `app/src/main/java/com/example/auth/GoogleAuthHelper.kt` | Uses Jetpack `CredentialManager` with Google ID tokens (`GetGoogleIdOption`) paired with Firebase Auth—no hardcoded credentials or anonymous login. |
| Firestore Access Control & Admin RBAC | `firestore.rules` | Enforces global default-deny, strict schema/field allowlists, signed-in owner isolation, immutable audit logs, bootstrapped/role-checked admin boundaries, and cross-document `getAfter` validation for subscription-gated referral qualification. |
| Webhook Signature Verification | `functions/src/index.ts` | Validates Paystack webhook authenticity with HMAC-SHA512 over `req.rawBody` using constant-time `crypto.timingSafeEqual` before processing any payment event. |
| Photo Access & Play Compliance | `app/src/main/AndroidManifest.xml`, `app/src/main/res/xml/file_paths.xml` | Uses zero-permission Android Photo Picker (`PickVisualMedia`) with only `INTERNET` permission requested and `FileProvider` scoped strictly to `cache-path`. |
| Unconfigured Secrets Handling | `.env.example` | Only placeholder names exist in `.env.example`; no live Paystack or Firebase private keys are committed in source control. |

## PoC Verification

### 1. Payment Reference Hijacking & Callback Reference Swapping
#### Summary
| Field | Value |
|---|---|
| Issue Type | Broken Object Ownership & Untrusted Redirect Parameter |
| Impact | High |
| Affected File | `functions/src/index.ts:288`, `app/src/main/java/com/example/viewmodel/BatchFilterViewModel.kt:999`, `app/src/main/java/com/example/paystack/PaystackRepository.kt:185` |
| Test Scenario | Attacker tampers with the Paystack checkout redirect URL to `https://batchfilter.studio/paystack/callback?reference=VICTIM_OR_CHEAPER_REF`, or calls `POST /verifyPaystackPayment` with another user's Paystack reference lacking `metadata.user_id`. |

#### How It Was Fixed
The Android checkout flow rejects any callback query reference that does not exactly match the initialized session reference. Both Direct Mode (`PaystackRepository.verifyTransaction`) and Cloud Function verification (`verifyPaystackPayment`) strictly require transaction `metadata.user_id` to match the authenticated user's UID and verify matching `tier` and `billing_cycle` metadata.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Tampered redirect delivers `referenceOverride = "VICTIM_OR_CHEAPER_REF"` to `BatchFilterViewModel.verifyPaystackCheckout()` | Client compares override against `current.reference` at `BatchFilterViewModel.kt:1000` |
| 2 | Mismatch triggers `PaystackCheckoutState.Failed` without calling `verifyTransaction` | Client callback swap blocked |
| 3 | If attacker sends a direct `POST /verifyPaystackPayment` with a reference lacking `metadata.user_id` or belonging to another UID | `functions/src/index.ts:288` evaluates `!isSafeUid(tx.metadata?.user_id) \|\| tx.metadata.user_id !== caller.uid` |
| 4 | Function returns HTTP `403` and aborts before `activatePaidSubscription()` | **Handled Safely** |

#### Conclusion
**Fix Verified** - Neither redirect parameter manipulation nor direct API calls can credit another user's payment reference or a mismatched subscription tier.

---

### 2. Webhook Firestore Path Traversal
#### Summary
| Field | Value |
|---|---|
| Issue Type | Unvalidated Document Identifier in Server Database Write |
| Impact | High |
| Affected File | `functions/src/index.ts:346` |
| Test Scenario | Signed webhook payload contains `data.metadata.user_id = "../admins/attacker"` on a `charge.success` or `subscription.disable` event. |

#### How It Was Fixed
Added `SAFE_UID_REGEX` (`^[a-zA-Z0-9_\-]{1,128}$`) enforced via `isSafeUid()` inside `paystackWebhook` (`charge.success`, `subscription.disable`, and `invoice.payment_failed`), `activatePaidSubscription`, and `requireFirebaseUser` before any Firestore document reference is constructed.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Webhook verifies HMAC-SHA512 signature and extracts `uid = "../admins/attacker"` at `functions/src/index.ts:346` | Payload enters event handler |
| 2 | Handler evaluates `isSafeUid(uid)` at `functions/src/index.ts:350,362,370` | Fails regex check due to `/` and `.` characters |
| 3 | Firestore write is skipped and handler returns `200 OK` with zero database mutations | **Handled Safely** |

#### Conclusion
**Fix Verified** - Path-traversal characters in webhook user metadata are rejected before any Firestore path is constructed.

---

### 3. Untrusted Provider Filename & ZIP Slip Path Traversal
#### Summary
| Field | Value |
|---|---|
| Issue Type | Path Traversal on Local Storage & Archive Generation |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/processing/PhotoFilterEngine.kt:403`, `app/src/main/java/com/example/processing/BatchExportManager.kt:110` |
| Test Scenario | Malicious document provider supplies `DISPLAY_NAME = "../../../../shared_prefs/auth.xml"` or `mimeType = "image/png;../../evil"`. |

#### How It Was Fixed
`PhotoFilterEngine.getOriginalExtension()` restricts extracted extensions to `[a-z0-9]{1,8}` from the leaf filename or MIME subtype before `;`, `resolveConfinedOutputFile()` verifies canonical confinement inside `outputDir`, and `BatchExportManager.createZipShareUri()` / `historyThumbnailFile()` strip path separators and enforce canonical prefix confinement inside `outputDir` and `filesDir/history_thumbs`.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | Untrusted name `"../../../../shared_prefs/auth.xml"` enters `PhotoFilterEngine.processPhoto()` | `File(filename).name` strips directory segments; `cleanBaseName()` replaces non-alphanumeric characters with `_` |
| 2 | `resolveConfinedOutputFile(outputDir, fileName)` resolves `target.canonicalFile` at `PhotoFilterEngine.kt:407` | Verifies `target.path.startsWith(prefix)` inside `sessionCacheDir` |
| 3 | During ZIP creation, `BatchExportManager.kt:119` sanitizes each `ZipEntry` name to `[a-zA-Z0-9._-]` | **Handled Safely** |

#### Conclusion
**Fix Verified** - Untrusted provider names or MIME strings cannot escape the session cache directory or inject traversal entries into exported ZIP archives.

---

### 4. Checkout WebView Isolation & Session Disposal
#### Summary
| Field | Value |
|---|---|
| Issue Type | Permissive WebView Settings & Residual Sensitive Cache |
| Impact | Medium |
| Affected File | `app/src/main/java/com/example/ui/PaystackCheckoutDialog.kt:179` |
| Test Scenario | Checkout page attempts mixed-content HTTP subresource load, `file://` origin access, popup window creation, or leaves cached form/session artifacts after closing the dialog. |

#### How It Was Fixed
Configured `PaystackCheckoutDialog` `WebView` with `MIXED_CONTENT_NEVER_ALLOW`, disabled `allowFileAccessFromFileURLs`, `allowUniversalAccessFromFileURLs`, and `setSupportMultipleWindows`, enabled Safe Browsing on API 26+, enforced HTTPS-only navigation in `shouldOverrideUrlLoading`, and attached a `DisposableEffect` to stop loading, clear history/form data/cache, and destroy the `WebView` on exit.

#### Step-by-Step Trace
| Step | What Happens in the Code | Outcome |
|---|---|---|
| 1 | `AwaitingCheckout` renders `WebView` with hardened `WebSettings` at `PaystackCheckoutDialog.kt:208` | Mixed content, file-URL cross-origin access, and popups are blocked by Chromium engine |
| 2 | Subresource or redirect using `http://` or `file://` reaches `shouldOverrideUrlLoading` at `PaystackCheckoutDialog.kt:223` | Returns `true` (navigation cancelled) |
| 3 | User closes checkout or switches state, triggering `DisposableEffect.onDispose` at `PaystackCheckoutDialog.kt:181` | **Handled Safely** (`clearHistory`, `clearFormData`, `clearCache(true)`, `destroy()`) |

#### Conclusion
**Fix Verified** - Checkout WebView confines navigation strictly to HTTPS Paystack/callback flows and wipes transient session state on close.
