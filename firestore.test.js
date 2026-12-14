const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const ADMIN_UID = "owner_admin_001";
const ADMIN_EMAIL = "Simmyt3r@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    email: `${uid}@example.com`,
    displayName: "Alice Studio",
    tier: "free",
    billingCycle: "monthly",
    subscriptionStatus: "active",
    accountStatus: "active",
    autoRenewEnabled: true,
    weeklyUsedCount: 0,
    referralCode: `OVA${uid.replace(/[^a-zA-Z0-9]/g, "").toUpperCase().slice(0, 8).padEnd(6, "0")}`,
    referralCount: 0,
    referralQualified: false,
    lifetimeAccess: false,
    weekStartedAt: past,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validHistoryPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    filterName: "Warm",
    strengthPercent: 72,
    exposure: 0.1,
    contrast: 0.05,
    warmth: 0.15,
    saturation: 0.0,
    vignette: 0.2,
    filenameTemplate: "numbered",
    watermarkEnabled: false,
    photoCount: 3,
    fullResolution: false,
    exportAction: "processed",
    photoNames: ["001_img_warm.jpg", "002_img_warm.jpg", "003_img_warm.jpg"],
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validPresetPayload(uid, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    name: "Lagos Sunset",
    filterName: "Warm",
    strengthPercent: 80,
    exposure: 0.08,
    contrast: 0.12,
    warmth: 0.25,
    saturation: 0.1,
    vignette: 0.18,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validPaymentPayload(uid, reference, overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    userId: uid,
    reference,
    tier: "padi",
    billingCycle: "yearly",
    amountKobo: 167400,
    currency: "NGN",
    channel: "card",
    status: "success",
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("history").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("presets").get());
  await assertFails(unauthDb.collection("admins").get());
  await assertFails(unauthDb.collection("admin_audit_logs").get());
  await assertFails(unauthDb.collection("app_config").doc("global").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("payments").doc("BFS_123456").set(validPaymentPayload(ALICE_UID, "BFS_123456"))
  );
});

test("Owner user account: create, Paystack-verified upgrade, renewal toggle, free downgrade, and isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  // Cannot self-escalate to paid tier or suspended status on creation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { tier: "royal" }))
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { accountStatus: "suspended" }))
  );

  const aliceInitial = validUserPayload(ALICE_UID);
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(aliceInitial));
  await assertFails(aliceDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Cannot self-modify accountStatus
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Paid upgrade requires lastPaymentReference
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      tier: "padi",
      billingCycle: "yearly",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Paid upgrade without atomic payment receipt MUST fail
  const nextYear = new Date(Date.now() + 365 * 24 * 60 * 60 * 1000);
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      tier: "padi",
      billingCycle: "yearly",
      lastPaymentReference: "GP_unbacked_123456",
      subscriptionStatus: "active",
      autoRenewEnabled: true,
      subscriptionExpiresAt: nextYear,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Free user cannot flip subscriptionStatus via autoRenewEnabled toggle
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoRenewEnabled: false,
      subscriptionStatus: "cancelled",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid Google Play receipt-backed tier & lifecycle update in atomic batch
  const upgradeBatch = aliceDb.batch();
  upgradeBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    tier: "padi",
    billingCycle: "yearly",
    lastPaymentReference: "GP_GPA_0001_year",
    subscriptionStatus: "active",
    autoRenewEnabled: true,
    subscriptionExpiresAt: nextYear,
    updatedAt: new Date(Date.now() - 1000),
  });
  upgradeBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("GP_GPA_0001_year"),
    validPaymentPayload(ALICE_UID, "GP_GPA_0001_year", {
      tier: "padi",
      billingCycle: "yearly",
      amountKobo: 167400,
      currency: "NGN",
      channel: "google_play",
      productId: "ovaai_padi",
      purchaseToken: "tok_padi_yearly_valid_12345",
    })
  );
  await assertSucceeds(upgradeBatch.commit());

  // Toggle auto-renewal
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoRenewEnabled: false,
      subscriptionStatus: "cancelled",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Past-due subscriber cannot self-reactivate via autoRenewEnabled toggle
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({ subscriptionStatus: "past_due" });
  });
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      autoRenewEnabled: true,
      subscriptionStatus: "active",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid switch back to Free tier
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      tier: "free",
      billingCycle: "monthly",
      subscriptionStatus: "active",
      autoRenewEnabled: true,
      subscriptionExpiresAt: null,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner cannot delete their own user record to bypass weekly quota limits
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());

  // Valid weekly quota increment within active week (weekStartedAt preserved)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 1,
      weekStartedAt: aliceInitial.weekStartedAt,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner weekly quota rules: enforce monotonic increment and 7-day reset window", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const oneDayMs = 24 * 60 * 60 * 1000;
  const activeWeekStart = new Date(Date.now() - 2 * oneDayMs);
  const nearlyExpiredStart = new Date(Date.now() - (7 * oneDayMs - 60 * 60 * 1000));
  const expiredWeekStart = new Date(Date.now() - (7 * oneDayMs + 2 * 60 * 1000));

  // Cannot create account with pre-tampered negative or non-zero weeklyUsedCount
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID, { weeklyUsedCount: 1 }))
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, { weekStartedAt: activeWeekStart })
    )
  );

  // Free user cannot change weekStartedAt mid-week
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 1,
      weekStartedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Free user can increment 0 -> 1 while preserving weekStartedAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 1,
      weekStartedAt: activeWeekStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Free user cannot exceed weekly limit (1 -> 2)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 2,
      weekStartedAt: activeWeekStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot reset weeklyUsedCount back to 0 before 7 days elapse
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 0,
      weekStartedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cannot backdate weekStartedAt to bypass 7-day wait
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 0,
      weekStartedAt: expiredWeekStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Even at 6 days 23 hours, reset must fail
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      tier: "padi",
      weeklyUsedCount: 5,
      weekStartedAt: nearlyExpiredStart,
    });
  });
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 0,
      weekStartedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Padi user cannot decrement weeklyUsedCount mid-week (5 -> 2)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 2,
      weekStartedAt: nearlyExpiredStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Once >= 7 days have elapsed, owner cannot reset while keeping old weekStartedAt or backdating it > 5m
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      tier: "padi",
      weeklyUsedCount: 10,
      weekStartedAt: expiredWeekStart,
    });
  });
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 0,
      weekStartedAt: expiredWeekStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 0,
      weekStartedAt: new Date(Date.now() - 10 * 60 * 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Legitimate reset to 0 after >= 7 days (ensureUserAccount path) succeeds
  const freshResetAt = new Date(Date.now() - 1000);
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 0,
      weekStartedAt: freshResetAt,
      updatedAt: freshResetAt,
    })
  );

  // Legitimate reset directly to batch count after >= 7 days (recordBatchProcessed path) succeeds
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      tier: "padi",
      weeklyUsedCount: 9,
      weekStartedAt: expiredWeekStart,
    });
  });
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 4,
      weekStartedAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Unlimited tier (royal) can increment up to +500 per batch, but cannot jump +501
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({
      tier: "royal",
      weeklyUsedCount: 10,
      weekStartedAt: activeWeekStart,
    });
  });
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 511,
      weekStartedAt: activeWeekStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 510,
      weekStartedAt: activeWeekStart,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("History & Presets subcollections: strict validation and owner isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();

  const aliceHistory = aliceDb.collection("users").doc(ALICE_UID).collection("history");
  await assertSucceeds(aliceHistory.doc("batch_001").set(validHistoryPayload(ALICE_UID)));
  await assertFails(aliceHistory.doc("batch_002").set(validHistoryPayload(ALICE_UID, { exposure: 5.0 })));
  await assertSucceeds(aliceHistory.orderBy("createdAt", "desc").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("history").get());

  const alicePresets = aliceDb.collection("users").doc(ALICE_UID).collection("presets");
  await assertSucceeds(alicePresets.doc("preset_1").set(validPresetPayload(ALICE_UID)));
  await assertFails(alicePresets.doc("preset_bad").set(validPresetPayload(ALICE_UID, { name: "" })));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("presets").get());
  await assertSucceeds(alicePresets.doc("preset_1").delete());
});

test("Payments subcollection: Google Play and verified receipts and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const alicePayments = aliceDb.collection("users").doc(ALICE_UID).collection("payments");
  const ref = "BFS_1700000001_abcd";

  await assertSucceeds(alicePayments.doc(ref).set(validPaymentPayload(ALICE_UID, ref)));
  await assertSucceeds(
    alicePayments.doc("GP_GPA_1234_5678").set(
      validPaymentPayload(ALICE_UID, "GP_GPA_1234_5678", {
        tier: "family",
        billingCycle: "monthly",
        amountKobo: 30000,
        amountMicros: 2990000,
        formattedAmount: "$2.99",
        currency: "USD",
        channel: "google_play",
        productId: "ovaai_family",
        orderId: "GPA.1234-5678",
        purchaseToken: "tok_google_play_test_12345",
      })
    )
  );
  await assertFails(
    alicePayments.doc("GP_bad_product").set(
      validPaymentPayload(ALICE_UID, "GP_bad_product", {
        tier: "royal",
        billingCycle: "monthly",
        currency: "USD",
        channel: "google_play",
        productId: "ovaai_padi",
        purchaseToken: "tok_google_play_test_12345",
      })
    )
  );
  await assertFails(
    alicePayments.doc("GP_bad_currency").set(
      validPaymentPayload(ALICE_UID, "GP_bad_currency", {
        tier: "royal",
        billingCycle: "monthly",
        currency: "usd",
        channel: "google_play",
        productId: "ovaai_royal",
        purchaseToken: "tok_google_play_test_12345",
      })
    )
  );
  await assertFails(
    alicePayments.doc("BFS_bad_amount").set(
      validPaymentPayload(ALICE_UID, "BFS_bad_amount", {
        tier: "royal",
        billingCycle: "monthly",
        amountKobo: 100,
      })
    )
  );
  await assertFails(alicePayments.doc(ref).delete());
});

test("Admin RBAC: email verification guard, directory reads, user management, team delegation, audit logs, and global config", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_1", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const ownerAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));

  // Spoofed unverified admin email MUST fail
  await assertFails(spoofAdminDb.collection("users").get());
  await assertFails(spoofAdminDb.collection("admin_audit_logs").get());

  // Regular user cannot read /admins list, audit logs, or grant themselves admin
  await assertFails(aliceDb.collection("admins").get());
  await assertFails(aliceDb.collection("admin_audit_logs").get());
  await assertFails(
    aliceDb.collection("admins").doc(ALICE_UID).set({
      userId: ALICE_UID,
      email: "alice@example.com",
      displayName: "Alice",
      grantedByUid: ALICE_UID,
      grantedByEmail: "alice@example.com",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Verified bootstrapped owner admin can list all users and update plan / quota / suspend
  await assertSucceeds(ownerAdminDb.collection("users").get());
  await assertSucceeds(
    ownerAdminDb.collection("users").doc(ALICE_UID).update({
      tier: "royal",
      billingCycle: "monthly",
      subscriptionStatus: "active",
      autoRenewEnabled: true,
      weeklyUsedCount: 0,
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Suspended user cannot mutate their own weekly usage
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      weeklyUsedCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Owner admin can grant Bob delegated admin access and write audit log
  const past = new Date(Date.now() - 1000);
  await assertSucceeds(
    ownerAdminDb.collection("admins").doc(BOB_UID).set({
      userId: BOB_UID,
      email: "bob@example.com",
      displayName: "Bob Moderator",
      grantedByUid: ADMIN_UID,
      grantedByEmail: ADMIN_EMAIL,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerAdminDb.collection("admin_audit_logs").doc("log_1").set({
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      action: "admin_granted",
      targetUserId: BOB_UID,
      targetEmail: "bob@example.com",
      summary: "Granted admin access to Bob Moderator",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Delegated admin Bob can check own admin doc and inspect users/history
  await assertSucceeds(bobDb.collection("admins").doc(BOB_UID).get());
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).collection("payments").get());

  // Audit logs are immutable
  await assertFails(ownerAdminDb.collection("admin_audit_logs").doc("log_1").delete());

  // Global config: admin can write (including subscriptionsEnabled toggle), signed-in user can read 'global', regular user cannot write
  await assertSucceeds(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementText: "Scheduled filter upgrade complete!",
      maintenanceMode: false,
      subscriptionsEnabled: false,
      updatedByUid: ADMIN_UID,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementText: "Paid plans are now open!",
      maintenanceMode: false,
      subscriptionsEnabled: true,
      updatedByUid: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementText: "Bad type",
      maintenanceMode: false,
      subscriptionsEnabled: "yes",
      updatedByUid: ADMIN_UID,
      updatedAt: past,
    })
  );
  await assertSucceeds(aliceDb.collection("app_config").doc("global").get());
  await assertFails(
    aliceDb.collection("app_config").doc("global").set({
      announcementText: "Hacked",
      maintenanceMode: true,
      subscriptionsEnabled: true,
      updatedByUid: ALICE_UID,
      updatedAt: past,
    })
  );
});

test("Referral system & Lifetime Access: atomic claim, self-referral/duplicate denial, 100-referral unlock, and admin grant", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const ownerAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const past = new Date(Date.now() - 2000);

  const alicePayload = validUserPayload(ALICE_UID);
  const bobPayload = validUserPayload(BOB_UID, { displayName: "Bob Creator" });
  const aliceCode = alicePayload.referralCode;

  // Cannot self-grant lifetimeAccess on create
  await assertFails(
    bobDb.collection("users").doc("spoof_life").set(validUserPayload("spoof_life", { lifetimeAccess: true }))
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(alicePayload));
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc(aliceCode).set({
      code: aliceCode,
      userId: ALICE_UID,
      displayName: alicePayload.displayName,
      createdAt: past,
      updatedAt: past,
    })
  );
  // User cannot spam arbitrary referral_codes unrelated to their own user record
  await assertFails(
    aliceDb.collection("referral_codes").doc("SPAMCODE99").set({
      code: "SPAMCODE99",
      userId: ALICE_UID,
      displayName: alicePayload.displayName,
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(bobPayload));

  // Alice cannot self-refer
  const selfBatch = aliceDb.batch();
  selfBatch.set(aliceDb.collection("referrals").doc(ALICE_UID), {
    referredUid: ALICE_UID,
    referredEmail: "alice@example.com",
    referredName: "Alice Studio",
    referrerUid: ALICE_UID,
    referralCode: aliceCode,
    status: "pending",
    createdAt: past,
    updatedAt: past,
  });
  await assertFails(selfBatch.commit());

  // Alice cannot unlock lifetimeAccess before 100 subscribed referrals
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lifetimeAccess: true,
      lifetimeSource: "referral_100",
      updatedAt: past,
    })
  );

  // Unpaid Bob CANNOT increment Alice's referralCount during free referral claim
  const unpaidIncrementBatch = bobDb.batch();
  unpaidIncrementBatch.set(bobDb.collection("referrals").doc(BOB_UID), {
    referredUid: BOB_UID,
    referredEmail: "bob@example.com",
    referredName: "Bob Creator",
    referrerUid: ALICE_UID,
    referralCode: aliceCode,
    status: "pending",
    createdAt: past,
    updatedAt: past,
  });
  unpaidIncrementBatch.update(bobDb.collection("users").doc(BOB_UID), {
    referredByUid: ALICE_UID,
    referredByCode: aliceCode,
    referralQualified: false,
    updatedAt: past,
  });
  unpaidIncrementBatch.update(bobDb.collection("users").doc(ALICE_UID), {
    referralCount: 1,
    updatedAt: past,
  });
  await assertFails(unpaidIncrementBatch.commit());

  // Valid pending claim (Free Bob links Alice's code without incrementing referralCount yet)
  const pendingClaimBatch = bobDb.batch();
  pendingClaimBatch.set(bobDb.collection("referrals").doc(BOB_UID), {
    referredUid: BOB_UID,
    referredEmail: "bob@example.com",
    referredName: "Bob Creator",
    referrerUid: ALICE_UID,
    referralCode: aliceCode,
    status: "pending",
    createdAt: past,
    updatedAt: past,
  });
  pendingClaimBatch.update(bobDb.collection("users").doc(BOB_UID), {
    referredByUid: ALICE_UID,
    referredByCode: aliceCode,
    referralQualified: false,
    updatedAt: past,
  });
  await assertSucceeds(pendingClaimBatch.commit());

  // Alice can list her pending/subscribed referrals
  await assertSucceeds(
    aliceDb.collection("referrals").where("referrerUid", "==", ALICE_UID).get()
  );

  // Bob cannot claim a second time
  await assertFails(
    bobDb.collection("referrals").doc(BOB_UID).set({
      referredUid: BOB_UID,
      referredEmail: "bob@example.com",
      referredName: "Bob Creator",
      referrerUid: ALICE_UID,
      referralCode: aliceCode,
      status: "pending",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob subscribes to Padi (Paystack verified) -> referral upgrades to subscribed and Alice referralCount increments to 1
  const subscribeBatch = bobDb.batch();
  const nextMonth = new Date(Date.now() + 30 * 24 * 60 * 60 * 1000);
  subscribeBatch.update(bobDb.collection("users").doc(BOB_UID), {
    tier: "padi",
    billingCycle: "monthly",
    lastPaymentReference: "BFS_1700000999_sub1",
    subscriptionStatus: "active",
    autoRenewEnabled: true,
    subscriptionExpiresAt: nextMonth,
    referralQualified: true,
    updatedAt: new Date(Date.now() - 1000),
  });
  subscribeBatch.set(
    bobDb.collection("users").doc(BOB_UID).collection("payments").doc("BFS_1700000999_sub1"),
    validPaymentPayload(BOB_UID, "BFS_1700000999_sub1", {
      tier: "padi",
      billingCycle: "monthly",
      amountKobo: 15000,
    })
  );
  subscribeBatch.update(bobDb.collection("referrals").doc(BOB_UID), {
    status: "subscribed",
    subscribedTier: "padi",
    qualifiedAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  subscribeBatch.update(bobDb.collection("users").doc(ALICE_UID), {
    referralCount: 1,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(subscribeBatch.commit());

  // Once Alice reaches 100 subscribed referrals, Alice can sync her referral_100 lifetime entitlement
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).update({ referralCount: 100 });
  });
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      lifetimeAccess: true,
      lifetimeSource: "referral_100",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Already-paid Charlie claiming Alice's code credits immediately as subscribed
  const charlieUid = "charlie_789";
  const charlieDb = testEnv.authenticatedContext(charlieUid, { email: "charlie@example.com", email_verified: true }).firestore();
  await assertSucceeds(charlieDb.collection("users").doc(charlieUid).set(validUserPayload(charlieUid, { displayName: "Charlie Pro" })));
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(charlieUid).update({
      tier: "padi",
      subscriptionStatus: "active",
    });
  });
  const charliePaidClaimBatch = charlieDb.batch();
  charliePaidClaimBatch.set(charlieDb.collection("referrals").doc(charlieUid), {
    referredUid: charlieUid,
    referredEmail: "charlie@example.com",
    referredName: "Charlie Pro",
    referrerUid: ALICE_UID,
    referralCode: aliceCode,
    status: "subscribed",
    subscribedTier: "padi",
    qualifiedAt: new Date(Date.now() - 1000),
    createdAt: past,
    updatedAt: new Date(Date.now() - 1000),
  });
  charliePaidClaimBatch.update(charlieDb.collection("users").doc(charlieUid), {
    referredByUid: ALICE_UID,
    referredByCode: aliceCode,
    referralQualified: true,
    updatedAt: new Date(Date.now() - 1000),
  });
  charliePaidClaimBatch.update(charlieDb.collection("users").doc(ALICE_UID), {
    referralCount: 101,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(charliePaidClaimBatch.commit());

  // Paid user Dave with an unqualified pending referral can self-qualify once (e.g., proxy subscription)
  const daveUid = "dave_101";
  const daveDb = testEnv.authenticatedContext(daveUid, { email: "dave@example.com", email_verified: true }).firestore();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(daveUid).set(
      validUserPayload(daveUid, {
        displayName: "Dave Proxy",
        tier: "royal",
        subscriptionStatus: "active",
        referredByUid: ALICE_UID,
        referredByCode: aliceCode,
        referralQualified: false,
      })
    );
    await ctx.firestore().collection("referrals").doc(daveUid).set({
      referredUid: daveUid,
      referredEmail: "dave@example.com",
      referredName: "Dave Proxy",
      referrerUid: ALICE_UID,
      referralCode: aliceCode,
      status: "pending",
      createdAt: past,
      updatedAt: past,
    });
  });
  const daveQualifyBatch = daveDb.batch();
  daveQualifyBatch.update(daveDb.collection("users").doc(daveUid), {
    referralQualified: true,
    updatedAt: new Date(Date.now() - 1000),
  });
  daveQualifyBatch.update(daveDb.collection("referrals").doc(daveUid), {
    status: "subscribed",
    subscribedTier: "royal",
    qualifiedAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  daveQualifyBatch.update(daveDb.collection("users").doc(ALICE_UID), {
    referralCount: 102,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(daveQualifyBatch.commit());

  // Admin upgrading a pending referred user Eve to Family also qualifies Eve's referral
  const eveUid = "eve_202";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(eveUid).set(
      validUserPayload(eveUid, {
        displayName: "Eve Pending",
        referredByUid: ALICE_UID,
        referredByCode: aliceCode,
        referralQualified: false,
      })
    );
    await ctx.firestore().collection("referrals").doc(eveUid).set({
      referredUid: eveUid,
      referredEmail: "eve@example.com",
      referredName: "Eve Pending",
      referrerUid: ALICE_UID,
      referralCode: aliceCode,
      status: "pending",
      createdAt: past,
      updatedAt: past,
    });
  });
  const adminQualifyBatch = ownerAdminDb.batch();
  adminQualifyBatch.update(ownerAdminDb.collection("users").doc(eveUid), {
    tier: "family",
    billingCycle: "monthly",
    subscriptionStatus: "active",
    autoRenewEnabled: true,
    referralQualified: true,
    updatedAt: new Date(Date.now() - 1000),
  });
  adminQualifyBatch.update(ownerAdminDb.collection("referrals").doc(eveUid), {
    status: "subscribed",
    subscribedTier: "family",
    qualifiedAt: new Date(Date.now() - 1000),
    updatedAt: new Date(Date.now() - 1000),
  });
  adminQualifyBatch.update(ownerAdminDb.collection("users").doc(ALICE_UID), {
    referralCount: 103,
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(adminQualifyBatch.commit());

  // Admin can directly grant and revoke Lifetime Access for Bob with audit log
  await assertSucceeds(
    ownerAdminDb.collection("users").doc(BOB_UID).update({
      lifetimeAccess: true,
      lifetimeSource: "admin_grant",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    ownerAdminDb.collection("admin_audit_logs").doc("log_lifetime_1").set({
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      action: "lifetime_granted",
      targetUserId: BOB_UID,
      targetEmail: "bob@example.com",
      summary: "Granted Lifetime Access to Bob Creator",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertSucceeds(
    ownerAdminDb.collection("users").doc(BOB_UID).update({
      lifetimeAccess: false,
      lifetimeSource: null,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // When subscriptionsEnabled is false in app_config/global, client-side paid upgrades MUST fail
  await assertSucceeds(
    ownerAdminDb.collection("app_config").doc("global").set({
      announcementText: "",
      maintenanceMode: false,
      subscriptionsEnabled: false,
      updatedByUid: ADMIN_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  const blockedFreeLaunchBatch = aliceDb.batch();
  blockedFreeLaunchBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    tier: "royal",
    billingCycle: "monthly",
    lastPaymentReference: "GP_FREE_LAUNCH_BLOCKED",
    subscriptionStatus: "active",
    autoRenewEnabled: true,
    subscriptionExpiresAt: new Date(Date.now() + 30 * 24 * 60 * 60 * 1000),
    updatedAt: new Date(Date.now() - 500),
  });
  blockedFreeLaunchBatch.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("payments").doc("GP_FREE_LAUNCH_BLOCKED"),
    validPaymentPayload(ALICE_UID, "GP_FREE_LAUNCH_BLOCKED", {
      tier: "royal",
      billingCycle: "monthly",
      amountKobo: 100000,
      currency: "USD",
      channel: "google_play",
      productId: "ovaai_royal",
      purchaseToken: "tok_free_launch_blocked_123",
    })
  );
  await assertFails(blockedFreeLaunchBatch.commit());

  // Server-only play_purchase_tokens collection is completely inaccessible to clients
  await assertFails(aliceDb.collection("play_purchase_tokens").doc("abc123").get());
  await assertFails(aliceDb.collection("play_purchase_tokens").doc("abc123").set({ uid: ALICE_UID }));
});

test("Duplicate account merge: admin can consolidate and delete duplicate users while blocking owner/self delete", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { email: "bob@example.com", email_verified: true }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_2", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const ownerAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const aliceDupUid = "alice_dup_999";
  const past = new Date(Date.now() - 5000);

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const fsDb = ctx.firestore();
    await fsDb.collection("users").doc(ALICE_UID).set(
      validUserPayload(ALICE_UID, {
        email: "alice@example.com",
        displayName: "Alice Studio",
        tier: "free",
        referralCount: 2,
        weeklyUsedCount: 1,
      })
    );
    await fsDb.collection("users").doc(aliceDupUid).set(
      validUserPayload(aliceDupUid, {
        email: "Alice@Example.com",
        displayName: "Alice Studio",
        tier: "royal",
        billingCycle: "yearly",
        referralCount: 5,
        weeklyUsedCount: 3,
      })
    );
    await fsDb.collection("users").doc(ADMIN_UID).set(
      validUserPayload(ADMIN_UID, {
        email: ADMIN_EMAIL,
        displayName: "Owner Admin",
      })
    );
  });

  // Owner and unrelated users cannot delete the duplicate record
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).delete());
  await assertFails(aliceDb.collection("users").doc(aliceDupUid).delete());
  await assertFails(bobDb.collection("users").doc(aliceDupUid).delete());
  await assertFails(spoofAdminDb.collection("users").doc(aliceDupUid).delete());

  // Verified admin cannot delete their own active admin user document
  await assertFails(ownerAdminDb.collection("users").doc(ADMIN_UID).delete());

  // Verified admin can atomically merge duplicate into primary, delete duplicate, and log account_merged
  const mergeBatch = ownerAdminDb.batch();
  mergeBatch.update(ownerAdminDb.collection("users").doc(ALICE_UID), {
    tier: "royal",
    billingCycle: "yearly",
    subscriptionStatus: "active",
    autoRenewEnabled: true,
    weeklyUsedCount: 4,
    weekStartedAt: past,
    referralCount: 7,
    referralQualified: true,
    lifetimeAccess: false,
    lifetimeSource: null,
    updatedAt: new Date(Date.now() - 1000),
  });
  mergeBatch.delete(ownerAdminDb.collection("users").doc(aliceDupUid));
  mergeBatch.set(ownerAdminDb.collection("admin_audit_logs").doc("log_merge_1"), {
    adminUid: ADMIN_UID,
    adminEmail: ADMIN_EMAIL,
    action: "account_merged",
    targetUserId: ALICE_UID,
    targetEmail: "alice@example.com",
    summary: "Merged 1 duplicate account into Alice Studio (alice_12)",
    createdAt: past,
    updatedAt: past,
  });
  await assertSucceeds(mergeBatch.commit());
});
