const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const ADMIN_EMAIL = "ibrahimmuhammadgsk13@gmail.com";
const ADMIN_UID = "admin_uid_001";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 5000);
  return {
    userId: uid,
    fullName: "Amina Ibrahim",
    email: "amina@example.com",
    phoneNumber: "08031234567",
    profileCompleted: true,
    referralCode: "IBDAMINA1",
    referredByCode: "",
    walletBalanceKobo: 0,
    referralEarningsKobo: 0,
    totalSpentKobo: 0,
    totalTransactionsCount: 0,
    accountStatus: "ACTIVE",
    role: "CUSTOMER",
    notificationsEnabled: true,
    darkModePreferred: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTransactionPayload(uid, refId, overrides = {}) {
  const now = new Date(Date.now() - 3000);
  return {
    userId: uid,
    customerName: "Amina Ibrahim",
    customerEmail: "amina@example.com",
    reference: refId,
    serviceType: "DATA",
    provider: "MTN",
    planOrPackageName: "MTN 2GB SME (30 Days)",
    recipientTarget: "08031234567",
    amountKobo: 65000,
    paymentMethod: "WALLET",
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any IB DATA collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("transactions").get());
  await assertFails(unauthDb.collection("service_catalog").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );
});

test("User registration enforces zero initial balance, CUSTOMER role, and blocks self-escalation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Valid create succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );

  // Reject role self-escalation on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc("escalated_user")
      .set(validUserPayload("escalated_user", { role: "SUPER_ADMIN" }))
  );

  // Reject initial wallet balance inflation on create
  await assertFails(
    aliceDb
      .collection("users")
      .doc("rich_user")
      .set(validUserPayload("rich_user", { walletBalanceKobo: 5000000 }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("users")
      .doc("future_user")
      .set(
        validUserPayload("future_user", {
          createdAt: new Date(Date.now() + 60000),
        })
      )
  );
});

test("User PII isolation & update restrictions block cross-user reads and client balance inflation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );

  // Bob cannot read or list Alice's user document
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());

  // Alice can update profile & preferences without changing balances
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      fullName: "Amina Bello",
      darkModePreferred: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot inflate her own wallet balance from client SDK
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      walletBalanceKobo: 1000000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice cannot inject ghost fields (Shadow Update test)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isVerifiedAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Transactions enforce idempotency reference, user ownership, and query alignment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = "IBD_DATA_1001";

  // Client cannot create a pre-marked SUCCESSFUL transaction without provider confirmation
  await assertFails(
    aliceDb
      .collection("transactions")
      .doc(ref)
      .set(validTransactionPayload(ALICE_UID, ref, { status: "SUCCESSFUL" }))
  );

  // Client creates PENDING transaction with matching reference == docId
  await assertSucceeds(
    aliceDb
      .collection("transactions")
      .doc(ref)
      .set(validTransactionPayload(ALICE_UID, ref))
  );

  // Scoped user query succeeds; unfiltered query fails
  await assertSucceeds(
    aliceDb.collection("transactions").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(aliceDb.collection("transactions").get());

  // Bob cannot read or hijack Alice's transaction
  await assertFails(bobDb.collection("transactions").doc(ref).get());
  await assertFails(
    bobDb.collection("transactions").doc(ref).update({
      status: "FAILED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Notifications, support tickets, and non-PII referral codes enforce isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  // Notifications subcollection
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .doc("notif_1")
      .set({
        userId: ALICE_UID,
        title: "Welcome to IB DATA",
        message: "Smart Data. Easy Payments.",
        category: "SYSTEM",
        read: false,
        createdAt: now,
        updatedAt: now,
      })
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notifications")
      .get()
  );

  // Referral code get works; list is blocked
  await assertSucceeds(
    aliceDb.collection("referral_codes").doc("IBDAMINA1").set({
      ownerUid: ALICE_UID,
      code: "IBDAMINA1",
      createdAt: now,
    })
  );
  await assertSucceeds(bobDb.collection("referral_codes").doc("IBDAMINA1").get());
  await assertFails(bobDb.collection("referral_codes").get());

  // Support ticket create + filtered list
  await assertSucceeds(
    aliceDb.collection("support_tickets").doc("tkt_1").set({
      userId: ALICE_UID,
      customerEmail: "amina@example.com",
      subject: "Pending data order",
      transactionRef: "IBD_DATA_1001",
      message: "Please check transaction status.",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("support_tickets").where("userId", "==", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("support_tickets").get());
});

test("Email spoofing fails admin checks; verified bootstrapped admin manages catalog, refunds, and logs", async () => {
  const spoofedAdminDb = testEnv
    .authenticatedContext("spoof_uid", {
      email: ADMIN_EMAIL,
      email_verified: false,
    })
    .firestore();
  const realAdminDb = testEnv
    .authenticatedContext(ADMIN_UID, {
      email: ADMIN_EMAIL,
      email_verified: true,
    })
    .firestore();

  const now = new Date(Date.now() - 2000);
  const planPayload = {
    serviceType: "DATA",
    provider: "MTN",
    category: "SME",
    name: "MTN 1GB SME",
    allowance: "1GB",
    validity: "30 Days",
    baseCostKobo: 26000,
    sellingPriceKobo: 29000,
    providerPlanCode: "MTN_SME_1GB",
    active: true,
    createdAt: now,
    updatedAt: now,
  };

  // Spoofed unverified admin cannot write service catalog or read all users
  await assertFails(
    spoofedAdminDb.collection("service_catalog").doc("mtn_1gb").set(planPayload)
  );
  await assertFails(spoofedAdminDb.collection("users").get());

  // Verified bootstrapped admin succeeds
  await assertSucceeds(
    realAdminDb.collection("service_catalog").doc("mtn_1gb").set(planPayload)
  );
  await assertSucceeds(realAdminDb.collection("users").get());
  await assertSucceeds(realAdminDb.collection("transactions").get());
  await assertSucceeds(
    realAdminDb.collection("audit_logs").doc("log_1").set({
      adminUid: ADMIN_UID,
      adminEmail: ADMIN_EMAIL,
      action: "CREATE_PLAN",
      targetId: "mtn_1gb",
      details: "Created MTN 1GB SME plan",
      createdAt: now,
    })
  );
  // Audit logs cannot be modified or deleted
  await assertFails(
    realAdminDb.collection("audit_logs").doc("log_1").delete()
  );
});
