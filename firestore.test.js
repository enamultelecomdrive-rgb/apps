const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const OWNER_UID = "owner_uid_1";
const OWNER_EMAIL = "owner@gmail.com";
const STAFF_UID = "staff_uid_2";
const STAFF_EMAIL = "staff@gmail.com";
const OUTSIDER_UID = "outsider_uid_3";
const OUTSIDER_EMAIL = "outsider@gmail.com";
const SHOP_ID = "shop_enamul_1";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function nowMinus(ms = 1000) {
  return new Date(Date.now() - ms);
}

function shopPayload(overrides = {}) {
  const ts = nowMinus(5000);
  return {
    ownerId: OWNER_UID,
    ownerEmail: OWNER_EMAIL,
    name: "Enamul Telecom",
    phone: "01711000000",
    address: "Dhaka, Bangladesh",
    currencySymbol: "৳",
    defaultReminderDays: 7,
    staffEmails: [STAFF_EMAIL],
    memberUids: [OWNER_UID],
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function productPayload(staffEmails = [STAFF_EMAIL], overrides = {}) {
  const ts = nowMinus(4000);
  return {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails,
    name: "Samsung Galaxy A55",
    category: "Mobile",
    sku: "SM-A556",
    buyPrice: 38000,
    sellPrice: 43000,
    stockQty: 10,
    warrantyMonths: 12,
    guaranteeMonths: 3,
    unit: "pcs",
    notes: "Official warranty",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function customerPayload(staffEmails = [STAFF_EMAIL], overrides = {}) {
  const ts = nowMinus(4000);
  return {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails,
    name: "Karim Rahman",
    phone: "01712345678",
    address: "Mirpur 10",
    dueAmount: 5000,
    totalPurchased: 43000,
    notes: "Regular customer",
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function salePayload(staffEmails = [STAFF_EMAIL], overrides = {}) {
  const ts = nowMinus(4000);
  return {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails,
    customerId: "cust_1",
    customerName: "Karim Rahman",
    customerPhone: "01712345678",
    productId: "prod_1",
    productName: "Samsung Galaxy A55",
    serialOrImei: "354999112233445",
    quantity: 1,
    unitPrice: 43000,
    totalAmount: 43000,
    paidAmount: 38000,
    dueAmount: 5000,
    coverageType: "BOTH",
    warrantyMonths: 12,
    guaranteeMonths: 3,
    purchaseDateMillis: Date.now() - 86400000 * 30,
    warrantyExpiryMillis: Date.now() + 86400000 * 335,
    guaranteeExpiryMillis: Date.now() + 86400000 * 60,
    reminderDaysBefore: 7,
    reminderSent: false,
    lastRemindedAtMillis: 0,
    lastReminderChannel: "",
    notes: "Box delivered",
    recordedByEmail: OWNER_EMAIL,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function ledgerPayload(staffEmails = [STAFF_EMAIL], overrides = {}) {
  return {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails,
    customerId: "cust_1",
    customerName: "Karim Rahman",
    entryType: "PAYMENT",
    amount: 2000,
    note: "Cash received",
    recordedByEmail: OWNER_EMAIL,
    createdAt: nowMinus(3000),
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied all access", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("shops").get());
  await assertFails(unauthDb.collection("users").doc(OWNER_UID).get());
  await assertFails(unauthDb.collection("shops").doc(SHOP_ID).set(shopPayload()));
});

test("User profile enforces strict owner isolation and blocks extra fields", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  const ts = nowMinus(2000);

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).set({
      userId: OWNER_UID,
      email: OWNER_EMAIL,
      displayName: "Enamul",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    ownerDb.collection("users").doc(OWNER_UID).update({
      isAdmin: true,
      updatedAt: nowMinus(500),
    })
  );

  await assertFails(outsiderDb.collection("users").doc(OWNER_UID).get());

  await assertSucceeds(
    ownerDb.collection("users").doc(OWNER_UID).update({
      activeShopId: SHOP_ID,
      updatedAt: nowMinus(500),
    })
  );
});

test("Owner creates shop and records; Kotlin queries succeed; unfiltered queries fail", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).set(shopPayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").set(productPayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("customers").doc("cust_1").set(customerPayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("sales").doc("sale_1").set(salePayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("ledger").doc("led_1").set(ledgerPayload()));

  // Reject @DocumentId "id" field on create
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_bad").set(
      productPayload([STAFF_EMAIL], { id: "prod_bad" })
    )
  );

  // Verify Kotlin Owner queries succeed
  await assertSucceeds(ownerDb.collection("shops").where("memberUids", "array-contains", OWNER_UID).get());
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("products").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("customers").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("sales").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("ledger").where("ownerId", "==", OWNER_UID).get());

  // Unfiltered queries must fail
  await assertFails(ownerDb.collection("shops").get());
  await assertFails(ownerDb.collection("shops").doc(SHOP_ID).collection("products").get());

  // Partial update marking reminder sent
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).collection("sales").doc("sale_1").update({
      reminderSent: true,
      lastRemindedAtMillis: Date.now() - 1000,
      lastReminderChannel: "WHATSAPP",
      updatedAt: nowMinus(500),
    })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("sales").doc("sale_1").update({
      createdAt: nowMinus(200),
      updatedAt: nowMinus(200),
    })
  );

  // Future timestamp fails
  await assertFails(
    ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_future").set(
      productPayload([STAFF_EMAIL], { updatedAt: new Date(Date.now() + 60000) })
    )
  );
});

test("Multi-staff verified access, instant read/write, revocation, and email-spoof blocking", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).set(shopPayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").set(productPayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("customers").doc("cust_1").set(customerPayload()));
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).collection("sales").doc("sale_1").set(salePayload()));

  // Unverified email spoof MUST FAIL
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: STAFF_EMAIL, email_verified: false }).firestore();
  await assertFails(spoofDb.collection("shops").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertFails(spoofDb.collection("shops").doc(SHOP_ID).collection("products").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertFails(
    spoofDb.collection("shops").doc(SHOP_ID).update({
      memberUids: [OWNER_UID, "spoof_uid"],
      updatedAt: nowMinus(500),
    })
  );

  // Outsider MUST FAIL
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).get());
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").get());

  // Verified invited staff discovers invite, accepts, reads & updates immediately
  const staffDb = testEnv.authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true }).firestore();
  await assertSucceeds(staffDb.collection("shops").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).update({
      memberUids: [OWNER_UID, STAFF_UID],
      updatedAt: nowMinus(500),
    })
  );

  // Staff cannot edit shop name, drop owner, or delete shop
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).update({ name: "Hijacked", updatedAt: nowMinus(400) }));
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).update({ memberUids: [STAFF_UID], updatedAt: nowMinus(400) }));
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).delete());

  // Staff queries products, customers, and sales seamlessly via staffEmails
  await assertSucceeds(staffDb.collection("shops").doc(SHOP_ID).collection("products").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(staffDb.collection("shops").doc(SHOP_ID).collection("customers").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(staffDb.collection("shops").doc(SHOP_ID).collection("sales").where("staffEmails", "array-contains", STAFF_EMAIL).get());

  // Staff updates stock & sends reminder
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").update({
      stockQty: 9,
      updatedAt: nowMinus(200),
    })
  );
  await assertSucceeds(
    staffDb.collection("shops").doc(SHOP_ID).collection("sales").doc("sale_1").update({
      reminderSent: true,
      lastRemindedAtMillis: Date.now() - 1000,
      lastReminderChannel: "SMS",
      updatedAt: nowMinus(200),
    })
  );

  // Owner removes staff -> staff loses access immediately
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).update({
      staffEmails: [],
      updatedAt: nowMinus(100),
    })
  );
  await assertSucceeds(
    ownerDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").update({
      memberUids: [OWNER_UID, STAFF_UID],
      staffEmails: [],
      updatedAt: nowMinus(100),
    })
  );
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").get());
  await assertFails(staffDb.collection("shops").doc(SHOP_ID).collection("products").doc("prod_1").update({ stockQty: 1, updatedAt: nowMinus(50) }));
});

test("Mobile servicing subcollections enforce owner/staff access, schema bounds, and outsider denial", async () => {
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const staffDb = testEnv.authenticatedContext(STAFF_UID, { email: STAFF_EMAIL, email_verified: true }).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID, { email: OUTSIDER_EMAIL, email_verified: true }).firestore();
  const spoofDb = testEnv.authenticatedContext("spoof_uid", { email: STAFF_EMAIL, email_verified: false }).firestore();

  const ts = nowMinus(3000);
  await assertSucceeds(ownerDb.collection("shops").doc(SHOP_ID).set(shopPayload()));

  const jobPayload = {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails: [STAFF_EMAIL],
    jobNumber: "ET-101",
    customerName: "Rahim Mia",
    customerPhone: "01758232475",
    deviceModel: "Redmi Note 12",
    imei: "354123456789012",
    problemType: "Display",
    problemDesc: "Screen cracked, touch not working",
    lockInfo: "PIN: 1234",
    accessoriesReceived: "SIM Tray, Back Cover",
    estimatedCost: 2800,
    partsCost: 1600,
    advancePaid: 500,
    dueAmount: 2300,
    status: "RECEIVED",
    technicianName: "Enamul",
    receivedAtMillis: Date.now() - 5000,
    deliveryDateMillis: Date.now() + 86400000,
    notes: "Urgent delivery",
    recordedByEmail: OWNER_EMAIL,
    createdAt: ts,
    updatedAt: ts,
  };

  const expensePayload = {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails: [STAFF_EMAIL],
    title: "Soldering flux & glue",
    category: "Tools & Supplies",
    amount: 350,
    dateMillis: Date.now() - 2000,
    note: "Bought from market",
    recordedByEmail: OWNER_EMAIL,
    createdAt: ts,
    updatedAt: ts,
  };

  const quickServicePayload = {
    shopId: SHOP_ID,
    ownerId: OWNER_UID,
    memberUids: [OWNER_UID],
    staffEmails: [STAFF_EMAIL],
    serviceType: "FRP_LOCK",
    customerName: "Sakib",
    customerPhone: "01316045167",
    deviceOrSim: "Samsung A14",
    charge: 400,
    cost: 0,
    technicianName: "Enamul",
    dateMillis: Date.now() - 2000,
    note: "Done in 15 min",
    recordedByEmail: OWNER_EMAIL,
    createdAt: ts,
    updatedAt: ts,
  };

  const shopRef = ownerDb.collection("shops").doc(SHOP_ID);
  await assertSucceeds(shopRef.collection("repair_jobs").doc("job_1").set(jobPayload));
  await assertSucceeds(shopRef.collection("expenses").doc("exp_1").set(expensePayload));
  await assertSucceeds(shopRef.collection("quick_services").doc("qs_1").set(quickServicePayload));

  // Reject invalid status or extra warranty field
  await assertFails(shopRef.collection("repair_jobs").doc("job_bad").set({ ...jobPayload, status: "UNKNOWN" }));
  await assertFails(shopRef.collection("repair_jobs").doc("job_warr").set({ ...jobPayload, warrantyDays: 7 }));
  await assertFails(shopRef.collection("quick_services").doc("qs_bad").set({ ...quickServicePayload, serviceType: "OTHER" }));

  // Owner queries succeed
  await assertSucceeds(shopRef.collection("repair_jobs").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(shopRef.collection("expenses").where("ownerId", "==", OWNER_UID).get());
  await assertSucceeds(shopRef.collection("quick_services").where("ownerId", "==", OWNER_UID).get());

  // Verified staff reads & updates status
  const staffShop = staffDb.collection("shops").doc(SHOP_ID);
  await assertSucceeds(staffShop.collection("repair_jobs").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(staffShop.collection("expenses").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(staffShop.collection("quick_services").where("staffEmails", "array-contains", STAFF_EMAIL).get());
  await assertSucceeds(
    staffShop.collection("repair_jobs").doc("job_1").update({
      status: "READY",
      updatedAt: nowMinus(500),
    })
  );

  // Outsider and unverified spoof denied
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).collection("repair_jobs").doc("job_1").get());
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).collection("expenses").doc("exp_1").get());
  await assertFails(outsiderDb.collection("shops").doc(SHOP_ID).collection("quick_services").doc("qs_1").get());
  await assertFails(spoofDb.collection("shops").doc(SHOP_ID).collection("repair_jobs").where("staffEmails", "array-contains", STAFF_EMAIL).get());
});

