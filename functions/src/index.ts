import * as crypto from "node:crypto";
import { initializeApp } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";
import { FieldValue, getFirestore, Timestamp } from "firebase-admin/firestore";
import { defineSecret } from "firebase-functions/params";
import { onRequest } from "firebase-functions/v2/https";

const FIRESTORE_DATABASE_ID = "ai-studio-android-ovaai-5345705a-fd68-4795-a468-f990c0355fa5";
const CALLBACK_URL = "https://batchfilter.studio/paystack/callback";
const PAYSTACK_SECRET_KEY = defineSecret("PAYSTACK_SECRET_KEY");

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

const SAFE_REF_REGEX = /^[a-zA-Z0-9_\-]{6,128}$/;
const SAFE_UID_REGEX = /^[a-zA-Z0-9_\-]{1,128}$/;
const SAFE_EMAIL_REGEX = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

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

function computeExpiryTimestamp(cycle: BillingCycle): Timestamp {
  const days = cycle === "yearly" ? 365 : 30;
  return Timestamp.fromMillis(Date.now() + days * 24 * 60 * 60 * 1000);
}

async function activatePaidSubscription(params: {
  uid: string;
  tier: PaidTier;
  cycle: BillingCycle;
  reference: string;
  amountKobo: number;
  channel: string;
}): Promise<void> {
  const { uid, tier, cycle, reference, amountKobo, channel } = params;
  if (!isSafeUid(uid) || !SAFE_REF_REGEX.test(reference)) {
    throw new HttpError(400, "Invalid account or transaction reference.");
  }

  const userRef = db.collection("users").doc(uid);
  const paymentRef = userRef.collection("payments").doc(reference);
  const referralRef = db.collection("referrals").doc(uid);

  const [existingReceipt, userSnap, referralSnap] = await Promise.all([
    paymentRef.get(),
    userRef.get(),
    referralRef.get(),
  ]);
  if (existingReceipt.exists) {
    return;
  }

  const batch = db.batch();
  const userUpdates: Record<string, unknown> = {
    tier,
    billingCycle: cycle,
    lastPaymentReference: reference,
    subscriptionStatus: "active",
    autoRenewEnabled: true,
    subscriptionExpiresAt: computeExpiryTimestamp(cycle),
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
  batch.set(paymentRef, {
    userId: uid,
    reference,
    tier,
    billingCycle: cycle,
    amountKobo,
    currency: "NGN",
    channel: channel.slice(0, 40) || "card",
    status: "success",
    createdAt: FieldValue.serverTimestamp(),
    updatedAt: FieldValue.serverTimestamp(),
  });
  await batch.commit();
}

export const initializePaystackCheckout = onRequest(
  { secrets: [PAYSTACK_SECRET_KEY] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }

    try {
      const caller = await requireFirebaseUser(req.headers.authorization);
      await assertActiveAccount(caller.uid);

      const { tier, billingCycle, email } = req.body ?? {};
      if (!isPaidTier(tier) || !isBillingCycle(billingCycle)) {
        res.status(400).json({ error: "Invalid tier or billing cycle." });
        return;
      }

      const rawEmail = typeof email === "string" ? email.trim() : caller.email?.trim() ?? "";
      if (!rawEmail || rawEmail.length > 200 || !SAFE_EMAIL_REGEX.test(rawEmail)) {
        res.status(400).json({ error: "A valid email address is required." });
        return;
      }

      const amountKobo = PLAN_PRICES_KOBO[tier][billingCycle];
      const reference = `BFS_${Date.now()}_${crypto.randomUUID().replace(/-/g, "").slice(0, 8)}`;
      const optionalPlanCode = process.env[`PAYSTACK_PLAN_${tier.toUpperCase()}_${billingCycle.toUpperCase()}`];

      const payload: Record<string, unknown> = {
        email: rawEmail,
        amount: amountKobo,
        currency: "NGN",
        reference,
        callback_url: CALLBACK_URL,
        metadata: {
          user_id: caller.uid,
          tier,
          billing_cycle: billingCycle,
        },
      };
      if (optionalPlanCode) {
        payload.plan = optionalPlanCode;
      }

      const paystackRes = await fetch("https://api.paystack.co/transaction/initialize", {
        method: "POST",
        headers: {
          Authorization: `Bearer ${PAYSTACK_SECRET_KEY.value()}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify(payload),
      });

      const body = (await paystackRes.json()) as {
        status?: boolean;
        message?: string;
        data?: { authorization_url?: string; reference?: string };
      };

      if (!paystackRes.ok || !body.status || !body.data?.authorization_url) {
        res.status(400).json({ error: body.message ?? "Could not initialize Paystack checkout." });
        return;
      }

      res.json({
        reference: body.data.reference ?? reference,
        authorizationUrl: body.data.authorization_url,
        amountNgn: Math.floor(amountKobo / 100),
        amountKobo,
      });
    } catch (err) {
      if (err instanceof HttpError) {
        res.status(err.statusCode).json({ error: err.message });
        return;
      }
      res.status(500).json({ error: "Unable to initialize Paystack checkout." });
    }
  }
);

export const verifyPaystackPayment = onRequest(
  { secrets: [PAYSTACK_SECRET_KEY] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).json({ error: "Method not allowed" });
      return;
    }

    try {
      const caller = await requireFirebaseUser(req.headers.authorization);
      await assertActiveAccount(caller.uid);

      const { reference, tier, billingCycle } = req.body ?? {};
      if (
        typeof reference !== "string" ||
        !SAFE_REF_REGEX.test(reference) ||
        !isPaidTier(tier) ||
        !isBillingCycle(billingCycle)
      ) {
        res.status(400).json({ error: "Invalid verification parameters." });
        return;
      }

      const expectedKobo = PLAN_PRICES_KOBO[tier][billingCycle];
      const verifyRes = await fetch(
        `https://api.paystack.co/transaction/verify/${encodeURIComponent(reference)}`,
        {
          headers: {
            Authorization: `Bearer ${PAYSTACK_SECRET_KEY.value()}`,
          },
        }
      );

      const body = (await verifyRes.json()) as {
        status?: boolean;
        message?: string;
        data?: {
          status?: string;
          amount?: number;
          currency?: string;
          reference?: string;
          channel?: string;
          metadata?: { user_id?: unknown; tier?: unknown; billing_cycle?: unknown };
        };
      };

      const tx = body.data;
      if (!verifyRes.ok || !body.status || !tx || tx.status !== "success") {
        res.status(400).json({ error: body.message ?? "Payment not completed yet." });
        return;
      }

      if (tx.currency !== "NGN" || (tx.amount ?? 0) < expectedKobo || tx.reference !== reference) {
        res.status(400).json({ error: "Verified transaction amount or currency mismatch." });
        return;
      }

      if (!isSafeUid(tx.metadata?.user_id) || tx.metadata.user_id !== caller.uid) {
        res.status(403).json({ error: "Transaction does not belong to the signed-in user." });
        return;
      }

      if (
        (tx.metadata?.tier !== undefined && tx.metadata.tier !== tier) ||
        (tx.metadata?.billing_cycle !== undefined && tx.metadata.billing_cycle !== billingCycle)
      ) {
        res.status(400).json({ error: "Transaction plan metadata mismatch." });
        return;
      }

      const channel = tx.channel ?? "card";
      await activatePaidSubscription({
        uid: caller.uid,
        tier,
        cycle: billingCycle,
        reference,
        amountKobo: expectedKobo,
        channel,
      });

      res.json({
        reference,
        amountKobo: expectedKobo,
        channel,
        status: "success",
      });
    } catch (err) {
      if (err instanceof HttpError) {
        res.status(err.statusCode).json({ error: err.message });
        return;
      }
      res.status(500).json({ error: "Payment verification failed." });
    }
  }
);

export const paystackWebhook = onRequest(
  { secrets: [PAYSTACK_SECRET_KEY] },
  async (req, res) => {
    if (req.method !== "POST") {
      res.status(405).send("Method Not Allowed");
      return;
    }

    const signature = req.headers["x-paystack-signature"];
    if (typeof signature !== "string" || !req.rawBody) {
      res.status(401).send("Missing signature");
      return;
    }

    const expectedHash = crypto
      .createHmac("sha512", PAYSTACK_SECRET_KEY.value())
      .update(req.rawBody)
      .digest("hex");

    const sigBuf = Buffer.from(signature, "utf8");
    const expectedBuf = Buffer.from(expectedHash, "utf8");
    if (sigBuf.length !== expectedBuf.length || !crypto.timingSafeEqual(sigBuf, expectedBuf)) {
      res.status(401).send("Invalid signature");
      return;
    }

    const event = req.body as {
      event?: string;
      data?: {
        reference?: string;
        amount?: number;
        currency?: string;
        channel?: string;
        metadata?: { user_id?: unknown; tier?: unknown; billing_cycle?: unknown };
      };
    };

    const data = event.data;
    const uid = data?.metadata?.user_id;
    if (event.event === "charge.success" && data?.reference && SAFE_REF_REGEX.test(data.reference)) {
      const tier = data.metadata?.tier;
      const cycle = data.metadata?.billing_cycle;
      if (isSafeUid(uid) && isPaidTier(tier) && isBillingCycle(cycle)) {
        const expectedKobo = PLAN_PRICES_KOBO[tier][cycle];
        if (data.currency === "NGN" && (data.amount ?? 0) >= expectedKobo) {
          await activatePaidSubscription({
            uid,
            tier,
            cycle,
            reference: data.reference,
            amountKobo: expectedKobo,
            channel: data.channel ?? "card",
          });
        }
      }
    } else if (event.event === "subscription.disable" && isSafeUid(uid)) {
      await db.collection("users").doc(uid).set(
        {
          autoRenewEnabled: false,
          subscriptionStatus: "cancelled",
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    } else if (event.event === "invoice.payment_failed" && isSafeUid(uid)) {
      await db.collection("users").doc(uid).set(
        {
          subscriptionStatus: "past_due",
          updatedAt: FieldValue.serverTimestamp(),
        },
        { merge: true }
      );
    }

    res.status(200).send("OK");
  }
);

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
