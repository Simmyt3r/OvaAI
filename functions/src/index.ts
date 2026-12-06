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

function isPaidTier(value: unknown): value is PaidTier {
  return value === "padi" || value === "family" || value === "royal";
}

function isBillingCycle(value: unknown): value is BillingCycle {
  return value === "monthly" || value === "yearly";
}

function isSafeUid(value: unknown): value is string {
  return typeof value === "string" && SAFE_UID_REGEX.test(value);
}

async function requireFirebaseUser(authHeader: string | undefined): Promise<{ uid: string; email?: string }> {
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
    return { uid: decoded.uid, email: decoded.email };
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

async function activatePlaySubscription(params: {
  uid: string;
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

  const userRef = db.collection("users").doc(uid);
  const paymentRef = userRef.collection("payments").doc(reference);
  const referralRef = db.collection("referrals").doc(uid);

  const [existingReceipt, userSnap, referralSnap] = await Promise.all([
    paymentRef.get(),
    userRef.get(),
    referralRef.get(),
  ]);

  const batch = db.batch();
  const userUpdates: Record<string, unknown> = {
    tier,
    billingCycle: cycle,
    lastPaymentReference: reference,
    subscriptionStatus: isAutoRenewing ? "active" : "cancelled",
    autoRenewEnabled: isAutoRenewing,
    subscriptionExpiresAt: computeExpiryTimestamp(cycle, expiryMillis),
    updatedAt: FieldValue.serverTimestamp(),
  };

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
      userUpdates.referralQualified = true;
      batch.update(referralRef, {
        status: "subscribed",
        subscribedTier: tier,
        qualifiedAt: FieldValue.serverTimestamp(),
        updatedAt: FieldValue.serverTimestamp(),
      });
      batch.set(
        db.collection("users").doc(referrerUid),
        {
          referralCount: FieldValue.increment(1),
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }
  }

  batch.set(userRef, userUpdates, { merge: true });

  if (!existingReceipt.exists) {
    const safeCurrency = /^[A-Z]{3}$/.test(currency) ? currency : "NGN";
    batch.set(paymentRef, {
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

  await batch.commit();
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
      tier,
      billingCycle,
      amountMicros,
      currency,
      formattedAmount,
      isAutoRenewing,
    } = req.body ?? {};

    if (
      typeof productId !== "string" ||
      typeof purchaseToken !== "string" ||
      purchaseToken.trim().length < 10
    ) {
      res.status(400).json({ error: "Invalid Google Play purchase token or productId." });
      return;
    }

    const mappedTier = PRODUCT_TO_TIER[productId] ?? (isPaidTier(tier) ? tier : null);
    if (!mappedTier) {
      res.status(400).json({ error: `Unrecognized subscription product: ${productId}` });
      return;
    }

    const mappedCycle: BillingCycle =
      basePlanId === "yearly" || billingCycle === "yearly" ? "yearly" : "monthly";

    const safeRef =
      typeof reference === "string" && SAFE_REF_REGEX.test(reference)
        ? reference
        : buildSafePlayReference(orderId, purchaseToken);

    let verifiedAutoRenew = typeof isAutoRenewing === "boolean" ? isAutoRenewing : true;
    let verifiedExpiryMillis: number | undefined;

    // Optional Google Play Developer API server verification when ANDROID_PUBLISHER_BEARER or OAuth access is configured
    const publisherAccessToken = process.env.ANDROID_PUBLISHER_ACCESS_TOKEN?.trim();
    if (publisherAccessToken) {
      const apiUrl = `https://androidpublisher.googleapis.com/androidpublisher/v3/applications/${ANDROID_PACKAGE_NAME}/purchases/subscriptionsv2/tokens/${encodeURIComponent(
        purchaseToken.trim()
      )}`;
      const playRes = await fetch(apiUrl, {
        headers: { Authorization: `Bearer ${publisherAccessToken}` },
      });

      if (!playRes.ok) {
        const errBody = await playRes.text();
        res.status(400).json({
          error: `Google Play Developer API verification failed (${playRes.status}): ${errBody.slice(0, 160)}`,
        });
        return;
      }

      const playData = (await playRes.json()) as {
        subscriptionState?: string;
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

      const firstItem = playData.lineItems?.[0];
      if (firstItem?.expiryTime) {
        const parsedMs = Date.parse(firstItem.expiryTime);
        if (Number.isFinite(parsedMs)) {
          verifiedExpiryMillis = parsedMs;
        }
      }
      if (typeof firstItem?.autoRenewingPlan?.autoRenewEnabled === "boolean") {
        verifiedAutoRenew = firstItem.autoRenewingPlan.autoRenewEnabled;
      }
    }

    await activatePlaySubscription({
      uid: caller.uid,
      tier: mappedTier,
      cycle: mappedCycle,
      reference: safeRef,
      productId,
      orderId: typeof orderId === "string" ? orderId : "",
      purchaseToken: purchaseToken.trim(),
      amountMicros: typeof amountMicros === "number" ? amountMicros : 0,
      currency: typeof currency === "string" ? currency.toUpperCase() : "NGN",
      formattedAmount: typeof formattedAmount === "string" ? formattedAmount : "",
      isAutoRenewing: verifiedAutoRenew,
      expiryMillis: verifiedExpiryMillis,
    });

    res.json({
      ok: true,
      reference: safeRef,
      tier: mappedTier,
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
    await assertActiveAccount(caller.uid);

    const { autoRenewEnabled } = req.body ?? {};
    if (typeof autoRenewEnabled !== "boolean") {
      res.status(400).json({ error: "autoRenewEnabled boolean is required." });
      return;
    }

    await db.collection("users").doc(caller.uid).update({
      autoRenewEnabled,
      subscriptionStatus: autoRenewEnabled ? "active" : "cancelled",
      updatedAt: FieldValue.serverTimestamp(),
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
