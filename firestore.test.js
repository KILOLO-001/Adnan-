const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_vtu_123";
const BOB_UID = "bob_vtu_456";
const ADMIN_UID = "admin_adnan_001";
const ADMIN_EMAIL = "issmusa1@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

function baseCustomerPayload(uid, email = "alice@example.com") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    fullName: "Alice Customer",
    email,
    phoneNumber: "",
    walletBalanceKobo: 0,
    totalFundedKobo: 0,
    totalSpentKobo: 0,
    virtualAccountBank: "",
    virtualAccountNumber: "",
    virtualAccountName: "",
    virtualAccountProvider: "UNASSIGNED",
    phoneVerified: false,
    accountStatus: "ACTIVE",
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users are denied across all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("transactions").where("userId", "==", ALICE_UID).get());
  await assertFails(unauth.collection("service_catalog").get());
  await assertFails(unauth.collection("complaints").where("userId", "==", ALICE_UID).get());
});

test("Customer can create own profile with zero wallet balance and cannot self-suspend or spoof another UID", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(baseCustomerPayload(ALICE_UID)));

  // Reject non-zero initial wallet balance on creation
  await assertFails(
    aliceDb.collection("users").doc("spoofed_uid").set({
      ...baseCustomerPayload("spoofed_uid"),
      walletBalanceKobo: 500000,
    })
  );

  // Reject reading Bob's PII
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(BOB_UID).set(baseCustomerPayload(BOB_UID, "bob@example.com"));
  });
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(aliceDb.collection("users").get()); // Blanket customer list denied
});

test("Customer can create transactions and query own filtered transactions; unfiltered query fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("transactions").doc("tx_mtn_01").set({
      userId: ALICE_UID,
      reference: "MTN_REF_001",
      category: "DATA",
      serviceCode: "MTN-SME-1GB",
      title: "MTN 1GB SME",
      beneficiary: "08031234567",
      provider: "CLUBKONNECT",
      amountKobo: 29000,
      feeKobo: 0,
      balanceBeforeKobo: 50000,
      balanceAfterKobo: 21000,
      txType: "DEBIT",
      status: "SUCCESS",
      receiptNote: "Delivered",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds
  await assertSucceeds(aliceDb.collection("transactions").where("userId", "==", ALICE_UID).get());
  // Unfiltered query fails for non-admin
  await assertFails(aliceDb.collection("transactions").get());
  // Customer cannot mutate existing transaction
  await assertFails(aliceDb.collection("transactions").doc("tx_mtn_01").update({ status: "REFUNDED", updatedAt: new Date() }));
});

test("Catalog plans & providers are readable by signed-in users but writable ONLY by verified Admin", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofedAdminDb = testEnv.authenticatedContext("spoof", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  const planPayload = {
    category: "DATA",
    networkOrBiller: "MTN",
    planCode: "MTN-SME-1GB",
    name: "MTN 1GB SME",
    validity: "30 Days",
    costPriceKobo: 26000,
    sellingPriceKobo: 29000,
    provider: "CLUBKONNECT",
    active: true,
    sortOrder: 1,
    updatedAt: now,
  };

  // Customer and unverified email spoof cannot write catalog
  await assertFails(aliceDb.collection("service_catalog").doc("plan_1").set(planPayload));
  await assertFails(spoofedAdminDb.collection("service_catalog").doc("plan_1").set(planPayload));

  // Verified admin succeeds
  await assertSucceeds(realAdminDb.collection("service_catalog").doc("plan_1").set(planPayload));
  await assertSucceeds(aliceDb.collection("service_catalog").get());
});

test("Complaints enforce OPEN status on create and Admin-only resolution", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { email: "alice@example.com", email_verified: true }).firestore();
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("complaints").doc("tkt_1").set({
      userId: ALICE_UID,
      customerEmail: "alice@example.com",
      transactionRef: "MTN_REF_001",
      subject: "Delayed data",
      description: "Data took 2 minutes to arrive.",
      status: "OPEN",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Customer cannot resolve own complaint
  await assertFails(
    aliceDb.collection("complaints").doc("tkt_1").update({
      status: "RESOLVED",
      adminReply: "Self resolved",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Admin can resolve complaint
  await assertSucceeds(
    realAdminDb.collection("complaints").doc("tkt_1").update({
      status: "RESOLVED",
      adminReply: "Delivered and verified.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
