import * as crypto from "node:crypto";
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore, Timestamp } from "firebase-admin/firestore";
import { onRequest } from "firebase-functions/v2/https";

const FIRESTORE_DATABASE_ID = "ai-studio-android-ovaai-5345705a-fd68-4795-a468-f990c0355fa5";
const ANDROID_PACKAGE_NAME = "com.aistudio.batchfilter.kmpqzx";

const app = initializeApp();
const adminAuth = getAuth(app);
const db = getFirestore(app, FIRESTORE_DATABASE_ID);

type PaidTier = "padi" | "family" | "royal";
type BillingCycle = "monthly" | "yearly";

const PLAN_PRICES_KOBO: Record<PaidTier, Record<BillingCycle, number>> = {
  padi: { monthly: 15000, yearly: 167400 },
  family: { monthly: 30000, yearly: 334800 },
  royal: { monthly: 100000, yearly: 1116000 },
};

const PRODUCT_TO_TIER: Record<string, PaidTier> = {
  ovaai_padi: "padi",
  ovaai_family: "family",
  ovaai_royal: "royal",
};

const SAFE_REF_REGEX = /^[a-zA-Z0-9_\-]{6,128}$/;
const SAFE_UID_REGEX = /^[a-zA-Z0-9_\-]{1,128}$/;

class HttpError extends Error {
  constructor(public readonly statusCode: number, message: string) {
    super(message);
  }
}

function isSafeUid(value: unknown): value is string {
  return typeof value === "string" && SAFE_UID_REGEX.test(value);
}

async function requireFirebaseUser(
  authHeader: string | undefined
): Promise<{ uid: string; email?: string; displayName?: string }> {
  if (!authHeader || !authHeader.startsWith("Bearer ")) {
    throw new HttpError(401, "Missing Firebase Bearer token.");
  }
  const token = authHeader.slice("Bearer ".length).trim();
  if (!token) {
    throw new HttpError(401, "Empty Firebase Bearer token.");
  }
  try {
    const decoded = await adminAuth.verifyIdToken(token);
    if (!isSafeUid(decoded.uid)) {
      throw new HttpError(401, "Invalid user identity.");
    }
    const rawName = (decoded as { name?: unknown }).name;
    return {
      uid: decoded.uid,
      email: typeof decoded.email === "string" ? decoded.email : undefined,
      displayName: typeof rawName === "string" ? rawName : undefined,
    };
  } catch (err) {
    if (err instanceof HttpError) throw err;
    throw new HttpError(401, "Invalid or expired Firebase ID token.");
  }
}

async function assertActiveAccount(uid: string): Promise<void> {
  const userSnap = await db.collection("users").doc(uid).get();
  if (userSnap.exists && userSnap.data()?.accountStatus === "suspended") {
    throw new HttpError(403, "Your account is suspended. Contact an administrator.");
  }
}

function computeExpiryTimestamp(cycle: BillingCycle, expiryMillis?: number): Timestamp {
  if (expiryMillis && Number.isFinite(expiryMillis) && expiryMillis > Date.now()) {
    return Timestamp.fromMillis(expiryMillis);
  }
  const days = cycle === "yearly" ? 365 : 30;
  return Timestamp.fromMillis(Date.now() + days * 24 * 60 * 60 * 1000);
}

function buildSafePlayReference(orderId: unknown, purchaseToken: string): string {
  if (typeof orderId === "string" && orderId.trim().length >= 6) {
    const cleaned = orderId.trim().replace(/[^a-zA-Z0-9_\-]/g, "_").replace(/^_+|_+$/g, "");
    if (cleaned.length >= 6) {
      return `GP_${cleaned}`.slice(0, 120);
    }
  }
  const digest = crypto.createHash("sha256").update(purchaseToken).digest("hex").slice(0, 24);
  return `GP_${digest}`;
}

function sha256Hex(value: string): string {
  return crypto.createHash("sha256").update(value).digest("hex");
}

function generateReferralCode(uid: string, salt = 0): string {
  const input = salt === 0 ? uid : `${uid}:${salt}`;
  return `OVA${sha256Hex(input).toUpperCase().slice(0, 9)}`;
}

function isTimingSafeEqualHex(a: string, b: string): boolean {
  if (a.length === 0 || a.length !== b.length) return false;
  return crypto.timingSafeEqual(Buffer.from(a, "utf8"), Buffer.from(b, "utf8"));
}

async function activatePlaySubscription(params: {
  uid: string;
  email?: string;
  displayName?: string;
  tier: PaidTier;
  cycle: BillingCycle;
  reference: string;
  productId: string;
  orderId: string;
  purchaseToken: string;
  amountMicros: number;
  currency: string;
  formattedAmount: string;
  isAutoRenewing: boolean;
  expiryMillis?: number;
}): Promise<void> {
  const {
    uid,
    email,
    displayName,
    tier,
    cycle,
    reference,
    productId,
    orderId,
    purchaseToken,
    amountMicros,
    currency,
    formattedAmount,
    isAutoRenewing,
    expiryMillis,
  } = params;

  if (!isSafeUid(uid) || !SAFE_REF_REGEX.test(reference)) {
    throw new HttpError(400, "Invalid account or receipt reference.");
  }

  const tokenHash = sha256Hex(purchaseToken);
  const tokenLockRef = db.collection("play_purchase_tokens").doc(tokenHash);
  const userRef = db.collection("users").doc(uid);
  const paymentRef = userRef.collection("payments").doc(reference);
  const referralRef = db.collection("referrals").doc(uid);
  const globalConfigRef = db.collection("app_config").doc("global");
  const safeEmail = (email ?? "").trim().slice(0, 200);
  const safeDisplayName = (displayName?.trim() || "OvaAI Creator").slice(0, 100);

  await db.runTransaction(async (tx) => {
    const [tokenLockSnap, existingReceipt, userSnap, referralSnap, configSnap] = await Promise.all([
      tx.get(tokenLockRef),
      tx.get(paymentRef),
      tx.get(userRef),
      tx.get(referralRef),
      tx.get(globalConfigRef),
    ]);

    if (configSnap.exists && configSnap.data()?.subscriptionsEnabled === false) {
      throw new HttpError(403, "Paid subscriptions are currently disabled.");
    }

    if (userSnap.exists && userSnap.data()?.accountStatus === "suspended") {
      throw new HttpError(403, "Your account is suspended. Contact an administrator.");
    }

    if (tokenLockSnap.exists && tokenLockSnap.data()?.uid !== uid) {
      throw new HttpError(403, "This Google Play purchase is already linked to another account.");
    }

    let referrerRefToIncrement: FirebaseFirestore.DocumentReference | null = null;
    if (referralSnap.exists) {
      const referralData = referralSnap.data();
      const referrerUid = referralData?.referrerUid;
      const alreadyQualified = userSnap.data()?.referralQualified === true;
      if (
        referralData?.status === "pending" &&
        isSafeUid(referrerUid) &&
        referrerUid !== uid &&
        !alreadyQualified
      ) {
        const candidateReferrerRef = db.collection("users").doc(referrerUid);
        const candidateReferrerSnap = await tx.get(candidateReferrerRef);
        if (candidateReferrerSnap.exists) {
          referrerRefToIncrement = candidateReferrerRef;
        }
      }
    }

    const existingUser = userSnap.exists ? (userSnap.data() ?? {}) : {};
    const needsReferralCode =
      !userSnap.exists ||
      typeof existingUser.referralCode !== "string" ||
      existingUser.referralCode.trim().length < 6;

    let assignedReferralCode: string | null = null;
    let referralCodeRefToCreate: FirebaseFirestore.DocumentReference | null = null;
    if (needsReferralCode) {
      for (let salt = 0; salt < 5; salt++) {
        const candidate = generateReferralCode(uid, salt);
        const codeRef = db.collection("referral_codes").doc(candidate);
        const codeSnap = await tx.get(codeRef);
        if (!codeSnap.exists || codeSnap.data()?.userId === uid) {
          assignedReferralCode = candidate;
          if (!codeSnap.exists) {
            referralCodeRefToCreate = codeRef;
          }
          break;
        }
      }
    }

    const userUpdates: Record<string, unknown> = {
      tier,
      billingCycle: cycle,
      lastPaymentReference: reference,
      subscriptionStatus: isAutoRenewing ? "active" : "cancelled",
      autoRenewEnabled: isAutoRenewing,
      subscriptionExpiresAt: computeExpiryTimestamp(cycle, expiryMillis),
      updatedAt: FieldValue.serverTimestamp(),
    };

    if (!userSnap.exists) {
      userUpdates.userId = uid;
      userUpdates.email = safeEmail;
      userUpdates.displayName = safeDisplayName;
      userUpdates.accountStatus = "active";
      userUpdates.weeklyUsedCount = 0;
      userUpdates.weekStartedAt = FieldValue.serverTimestamp();
      userUpdates.referralCode = assignedReferralCode ?? generateReferralCode(uid);
      userUpdates.referralCount = 0;
      userUpdates.referralQualified = false;
      userUpdates.lifetimeAccess = false;
      userUpdates.createdAt = FieldValue.serverTimestamp();
    } else {
      if (typeof existingUser.userId !== "string" || existingUser.userId.length === 0) {
        userUpdates.userId = uid;
      }
      if ((typeof existingUser.email !== "string" || existingUser.email.length === 0) && safeEmail.length > 0) {
        userUpdates.email = safeEmail;
      }
      if (typeof existingUser.displayName !== "string" || existingUser.displayName.trim().length === 0) {
        userUpdates.displayName = safeDisplayName;
      }
      if (typeof existingUser.accountStatus !== "string") {
        userUpdates.accountStatus = "active";
      }
      if (typeof existingUser.weeklyUsedCount !== "number") {
        userUpdates.weeklyUsedCount = 0;
      }
      if (!existingUser.weekStartedAt) {
        userUpdates.weekStartedAt = FieldValue.serverTimestamp();
      }
      if (!existingUser.createdAt) {
        userUpdates.createdAt = FieldValue.serverTimestamp();
      }
      if (assignedReferralCode) {
        userUpdates.referralCode = assignedReferralCode;
      }
      if (typeof existingUser.referralCount !== "number") {
        userUpdates.referralCount = 0;
      }
      if (typeof existingUser.referralQualified !== "boolean") {
        userUpdates.referralQualified = false;
      }
      if (typeof existingUser.lifetimeAccess !== "boolean") {
        userUpdates.lifetimeAccess = false;
      }
    }

    if (referrerRefToIncrement !== null) {
      userUpdates.referralQualified = true;
      tx.update(referralRef, {
        status: "subscribed",
        subscribedTier: tier,
        qualifiedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      tx.update(referrerRefToIncrement, {
        referralCount: FieldValue.increment(1),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    tx.set(
      tokenLockRef,
      {
        uid,
        productId: productId.slice(0, 80),
        tier,
        reference,
        createdAt: tokenLockSnap.exists
          ? tokenLockSnap.data()?.createdAt ?? FieldValue.serverTimestamp()
          : FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      },
      { merge: true }
    );

    tx.set(userRef, userUpdates, { merge: true });

    if (referralCodeRefToCreate && assignedReferralCode) {
      tx.set(referralCodeRefToCreate, {
        code: assignedReferralCode,
        userId: uid,
        displayName:
          typeof existingUser.displayName === "string" && existingUser.displayName.trim().length > 0
            ? existingUser.displayName.trim().slice(0, 100)
            : safeDisplayName,
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }

    if (!existingReceipt.exists) {
      const safeCurrency = /^[A-Z]{3}$/.test(currency) ? currency : "NGN";
      tx.set(paymentRef, {
        userId: uid,
        reference,
        tier,
        billingCycle: cycle,
        amountKobo: PLAN_PRICES_KOBO[tier][cycle],
        amountMicros: Math.max(0, Math.floor(amountMicros)),
        formattedAmount: formattedAmount.slice(0, 48),
        currency: safeCurrency,
        channel: "google_play",
        productId: productId.slice(0, 80),
        orderId: orderId.slice(0, 100),
        purchaseToken: purchaseToken.slice(0, 500),
        status: "success",
        createdAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
    }
  });
}

export const verifyGooglePlayPurchase = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }

  try {
    const caller = await requireFirebaseUser(req.headers.authorization);
    await assertActiveAccount(caller.uid);

    const {
      productId,
      basePlanId,
      purchaseToken,
      orderId,
      reference,
      billingCycle,
      amountMicros,
      currency,
      formattedAmount,
    } = req.body ?? {};

    if (
      typeof productId !== "string" ||
      !Object.prototype.hasOwnProperty.call(PRODUCT_TO_TIER, productId) ||
      typeof purchaseToken !== "string" ||
      purchaseToken.trim().length < 10 ||
      purchaseToken.trim().length > 500
    ) {
      res.status(400).json({ error: "Invalid Google Play purchase token or unrecognized productId." });
      return;
    }

    const trimmedToken = purchaseToken.trim();
    const publisherAccessToken = process.env.ANDROID_PUBLISHER_ACCESS_TOKEN?.trim();
    if (!publisherAccessToken) {
      res.status(503).json({
        error: "Google Play verification service is not configured on the server.",
      });
      return;
    }

    const apiUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${ANDROID_PACKAGE_NAME}/purchases/subscriptionsv2/tokens/${encodeURIComponent(
      trimmedToken
    )}`;
    const playRes = await fetch(apiUrl, {
      headers: { Authorization: `Bearer ${publisherAccessToken}` },
    });

    if (!playRes.ok) {
      res.status(400).json({
        error: `Google Play Developer API verification failed (${playRes.status}).`,
      });
      return;
    }

    const playData = (await playRes.json()) as {
      subscriptionState?: string;
      latestOrderId?: string;
      externalAccountIdentifiers?: {
        obfuscatedExternalAccountId?: string;
      };
      lineItems?: Array<{
        productId?: string;
        expiryTime?: string;
        autoRenewingPlan?: { autoRenewEnabled?: boolean };
      }>;
    };

    const state = playData.subscriptionState ?? "";
    const isEntitled =
      state === "SUBSCRIPTION_STATE_ACTIVE" ||
      state === "SUBSCRIPTION_STATE_IN_GRACE_PERIOD";
    if (!isEntitled) {
      res.status(400).json({ error: `Subscription is not active (${state || "unknown"}).` });
      return;
    }

    const obfuscatedFromPlay = playData.externalAccountIdentifiers?.obfuscatedExternalAccountId;
    if (typeof obfuscatedFromPlay === "string" && obfuscatedFromPlay.length > 0) {
      const expectedAccountHash = sha256Hex(caller.uid).slice(0, 64);
      if (!isTimingSafeEqualHex(obfuscatedFromPlay, expectedAccountHash)) {
        res.status(403).json({ error: "Google Play purchase belongs to a different account." });
        return;
      }
    }

    const matchedItem = playData.lineItems?.find((item) => item.productId === productId);
    if (!matchedItem?.productId || !Object.prototype.hasOwnProperty.call(PRODUCT_TO_TIER, matchedItem.productId)) {
      res.status(403).json({ error: "Purchased Google Play subscription does not match the requested tier." });
      return;
    }

    const verifiedTier = PRODUCT_TO_TIER[matchedItem.productId];
    const mappedCycle: BillingCycle =
      basePlanId === "yearly" || billingCycle === "yearly" ? "yearly" : "monthly";

    const verifiedOrderId =
      typeof playData.latestOrderId === "string" && playData.latestOrderId.trim().length > 0
        ? playData.latestOrderId.trim()
        : typeof orderId === "string"
        ? orderId.trim()
        : "";

    const safeRef =
      typeof reference === "string" && SAFE_REF_REGEX.test(reference)
        ? reference
        : buildSafePlayReference(verifiedOrderId, trimmedToken);

    let verifiedExpiryMillis: number | undefined;
    if (matchedItem.expiryTime) {
      const parsedMs = Date.parse(matchedItem.expiryTime);
      if (Number.isFinite(parsedMs)) {
        verifiedExpiryMillis = parsedMs;
      }
    }
    const verifiedAutoRenew =
      typeof matchedItem.autoRenewingPlan?.autoRenewEnabled === "boolean"
        ? matchedItem.autoRenewingPlan.autoRenewEnabled
        : false;

    await activatePlaySubscription({
      uid: caller.uid,
      email: caller.email,
      displayName: caller.displayName,
      tier: verifiedTier,
      cycle: mappedCycle,
      reference: safeRef,
      productId: matchedItem.productId,
      orderId: verifiedOrderId,
      purchaseToken: trimmedToken,
      amountMicros: typeof amountMicros === "number" ? amountMicros : 0,
      currency: typeof currency === "string" ? currency.toUpperCase() : "NGN",
      formattedAmount: typeof formattedAmount === "string" ? formattedAmount : "",
      isAutoRenewing: verifiedAutoRenew,
      expiryMillis: verifiedExpiryMillis,
    });

    res.json({
      ok: true,
      reference: safeRef,
      tier: verifiedTier,
      billingCycle: mappedCycle,
      status: "success",
    });
  } catch (err) {
    if (err instanceof HttpError) {
      res.status(err.statusCode).json({ error: err.message });
      return;
    }
    res.status(500).json({ error: "Google Play purchase verification failed." });
  }
});

export const updateSubscriptionRenewal = onRequest(async (req, res) => {
  if (req.method !== "POST") {
    res.status(405).json({ error: "Method not allowed" });
    return;
  }

  try {
    const caller = await requireFirebaseUser(req.headers.authorization);
    const { autoRenewEnabled } = req.body ?? {};
    if (typeof autoRenewEnabled !== "boolean") {
      res.status(400).json({ error: "autoRenewEnabled boolean is required." });
      return;
    }

    const userRef = db.collection("users").doc(caller.uid);
    await db.runTransaction(async (tx) => {
      const snap = await tx.get(userRef);
      if (!snap.exists) {
        throw new HttpError(404, "User account record not found.");
      }
      const data = snap.data() ?? {};
      if (data.accountStatus === "suspended") {
        throw new HttpError(403, "Your account is suspended. Contact an administrator.");
      }
      if (data.tier !== "padi" && data.tier !== "family" && data.tier !== "royal") {
        throw new HttpError(400, "Free accounts do not have a paid subscription renewal setting.");
      }
      if (data.subscriptionStatus === "past_due") {
        throw new HttpError(403, "Past-due subscriptions must be renewed in Google Play.");
      }
      tx.update(userRef, {
        autoRenewEnabled,
        subscriptionStatus: autoRenewEnabled ? "active" : "cancelled",
        updatedAt: FieldValue.serverTimestamp(),
      });
    });

    res.json({ ok: true, autoRenewEnabled });
  } catch (err) {
    if (err instanceof HttpError) {
      res.status(err.statusCode).json({ error: err.message });
      return;
    }
    res.status(500).json({ error: "Unable to update subscription renewal." });
  }
});
