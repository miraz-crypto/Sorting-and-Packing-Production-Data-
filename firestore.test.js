const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ADMIN_UID = "admin_owner";
const OP_UID = "operator_1";
const MGR_UID = "manager_1";
const NEW_UID = "stranger_1";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, role, email, name = "Factory User") {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: name,
    email,
    role,
    createdAt: now,
    updatedAt: now,
  };
}

function validEntry(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    createdBy: uid,
    createdByLabel: "Line Operator A",
    date: "2026-12-22",
    plant: "Plant 1",
    size: "60*60",
    sqmPerBox: 1.44,
    model: "Statuario Marble 601",
    aGradeBoxes: 120,
    bGradeBoxes: 15,
    rejectionBoxes: 5,
    notes: "Morning shift run",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

async function seedRoles() {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("userProfiles").doc(ADMIN_UID).set(validProfile(ADMIN_UID, "ADMIN", "mirson2021@gmail.com", "Owner Admin"));
    await db.collection("userProfiles").doc(OP_UID).set(validProfile(OP_UID, "OPERATOR", "op1@factory.com", "Operator One"));
    await db.collection("userProfiles").doc(MGR_UID).set(validProfile(MGR_UID, "MANAGER", "mgr1@factory.com", "Manager One"));
  });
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

test("Unauthenticated users are denied everywhere", async () => {
  await seedRoles();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("productionEntries").get());
  await assertFails(unauthDb.collection("userProfiles").doc(OP_UID).get());
  await assertFails(unauthDb.collection("productionEntries").doc("e1").set(validEntry(OP_UID)));
});

test("Self-registration forces OPERATOR role; unverified email spoofing as admin fails", async () => {
  const newDb = testEnv.authenticatedContext(NEW_UID, {
    email: "worker@factory.com",
    email_verified: true,
  }).firestore();

  // Valid OPERATOR self-registration succeeds
  await assertSucceeds(
    newDb.collection("userProfiles").doc(NEW_UID).set(validProfile(NEW_UID, "OPERATOR", "worker@factory.com"))
  );

  // Self-promoting to MANAGER or ADMIN fails
  await assertFails(
    newDb.collection("userProfiles").doc(NEW_UID).update({ role: "MANAGER", updatedAt: new Date(Date.now() - 500) })
  );

  // Unverified spoofed admin email cannot self-register as ADMIN
  const spoofDb = testEnv.authenticatedContext("spoof_uid", {
    email: "mirson2021@gmail.com",
    email_verified: false,
  }).firestore();
  await assertFails(
    spoofDb.collection("userProfiles").doc("spoof_uid").set(validProfile("spoof_uid", "ADMIN", "mirson2021@gmail.com"))
  );

  // Verified bootstrapped admin email CAN self-register as ADMIN
  const realAdminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mirson2021@gmail.com",
    email_verified: true,
  }).firestore();
  await assertSucceeds(
    realAdminDb.collection("userProfiles").doc(ADMIN_UID).set(validProfile(ADMIN_UID, "ADMIN", "mirson2021@gmail.com"))
  );
});

test("OPERATOR can create, read, update, delete entries, but cannot list userProfiles or change roles", async () => {
  await seedRoles();
  const opDb = testEnv.authenticatedContext(OP_UID, { email: "op1@factory.com", email_verified: true }).firestore();

  // Entry lifecycle succeeds
  await assertSucceeds(opDb.collection("productionEntries").doc("entry_1").set(validEntry(OP_UID)));
  await assertSucceeds(opDb.collection("productionEntries").orderBy("date", "desc").get());
  await assertSucceeds(
    opDb.collection("productionEntries").doc("entry_1").update({
      aGradeBoxes: 140,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(opDb.collection("productionEntries").doc("entry_1").delete());

  // PII isolation: OPERATOR cannot read manager profile or list profiles
  await assertFails(opDb.collection("userProfiles").doc(MGR_UID).get());
  await assertFails(opDb.collection("userProfiles").get());

  // OPERATOR cannot spoof createdBy
  await assertFails(opDb.collection("productionEntries").doc("entry_spoof").set(validEntry(MGR_UID)));
});

test("MANAGER can view reports/list entries, but is strictly BLOCKED from creating, updating, or deleting entries", async () => {
  await seedRoles();
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("productionEntries").doc("shared_1").set(validEntry(OP_UID));
  });

  const mgrDb = testEnv.authenticatedContext(MGR_UID, { email: "mgr1@factory.com", email_verified: true }).firestore();

  // Reporting read access succeeds
  await assertSucceeds(mgrDb.collection("productionEntries").doc("shared_1").get());
  await assertSucceeds(mgrDb.collection("productionEntries").orderBy("date", "desc").get());

  // All data entry writes are denied for MANAGER
  await assertFails(mgrDb.collection("productionEntries").doc("mgr_new").set(validEntry(MGR_UID)));
  await assertFails(
    mgrDb.collection("productionEntries").doc("shared_1").update({
      aGradeBoxes: 999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(mgrDb.collection("productionEntries").doc("shared_1").delete());

  // MANAGER cannot list PII userProfiles
  await assertFails(mgrDb.collection("userProfiles").get());
});

test("ADMIN can list userProfiles, change user roles, and manage productionEntries", async () => {
  await seedRoles();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: "mirson2021@gmail.com",
    email_verified: true,
  }).firestore();

  await assertSucceeds(adminDb.collection("userProfiles").get());
  await assertSucceeds(
    adminDb.collection("userProfiles").doc(OP_UID).update({
      role: "MANAGER",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(adminDb.collection("productionEntries").doc("admin_e1").set(validEntry(ADMIN_UID)));
});
