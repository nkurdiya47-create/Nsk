const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_builder_1";
const BOB_UID = "bob_builder_2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validPassportPayload(uid, createdAt) {
  return {
    userId: uid,
    year: 2026,
    fullName: "Aarav Verma",
    roleTitle: "Android Builder",
    location: "Jaipur, IN",
    passportNumber: "BP-2026-ALICE1",
    language: "hinglish",
    aiBio: "Pure saal Aarav ne 6 apps aur AI tools ship kiye.",
    aiArchetype: "Systems Craftsman",
    aiMotto: "Build steadily, ship boldly.",
    aiHighlights: ["Launched Builder Passport", "Built 3 Compose apps"],
    aiSkills: ["Kotlin", "Compose", "Firebase"],
    aiNextYearVision: "Scale products to 10k active builders.",
    createdAt,
    updatedAt: createdAt,
  };
}

function validMilestonePayload(uid, createdAt) {
  return {
    userId: uid,
    year: 2026,
    title: "Shipped Builder Passport v1",
    description: "Designed and built an annual biodata passport app.",
    category: "SHIPPED",
    month: 12,
    impactMetric: "First public launch",
    skills: ["Kotlin", "Jetpack Compose", "Gemini"],
    createdAt,
    updatedAt: createdAt,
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

test("Unauthenticated users cannot read or write passports or milestones", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(db.collection("users").doc(ALICE_UID).collection("passports").doc("2026").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("passports").doc("2026").set(validPassportPayload(ALICE_UID, ts)));
  await assertFails(db.collection("users").doc(ALICE_UID).collection("milestones").get());
  await assertFails(db.collection("users").doc(ALICE_UID).collection("milestones").doc("m1").set(validMilestonePayload(ALICE_UID, ts)));
});

test("Owner can create, read, and partially update passport profile and AI biodata", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const passportRef = aliceDb.collection("users").doc(ALICE_UID).collection("passports").doc("2026");

  await assertSucceeds(passportRef.set(validPassportPayload(ALICE_UID, created)));
  await assertSucceeds(passportRef.get());

  // Action: profile edit
  await assertSucceeds(
    passportRef.update({
      fullName: "Aarav K. Verma",
      roleTitle: "Principal Builder",
      location: "Bengaluru, IN",
      language: "en",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action: AI biodata update
  await assertSucceeds(
    passportRef.update({
      aiBio: "Shipped multiple production apps in 2026.",
      aiArchetype: "Product Architect",
      aiMotto: "Clarity through craft.",
      aiHighlights: ["Launched v1", "Mentored 5 devs"],
      aiSkills: ["Kotlin", "Compose", "AI"],
      aiNextYearVision: "Launch globally.",
      language: "en",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable field mutation
  await assertFails(
    passportRef.update({
      createdAt: new Date(Date.now() - 200),
      updatedAt: new Date(Date.now() - 200),
    })
  );

  // Reject ghost field on create
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("passports").doc("2025").set({
      ...validPassportPayload(ALICE_UID, created),
      id: "2025",
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("passports").doc("2024").set(
      validPassportPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
});

test("Owner can CRUD milestones and query by year", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("milestones");

  await assertSucceeds(col.doc("m_1").set(validMilestonePayload(ALICE_UID, created)));
  await assertSucceeds(col.where("year", "==", 2026).get());

  await assertSucceeds(
    col.doc("m_1").update({
      title: "Shipped Builder Passport v1.1",
      impactMetric: "500 downloads",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    col.doc("m_2").set({
      ...validMilestonePayload(ALICE_UID, created),
      category: "INVALID_CATEGORY",
    })
  );

  await assertSucceeds(col.doc("m_1").delete());
});

test("Cross-user reads and writes are strictly denied", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).collection("passports").doc("2026").set(validPassportPayload(BOB_UID, created));
    await db.collection("users").doc(BOB_UID).collection("milestones").doc("m_bob").set(validMilestonePayload(BOB_UID, created));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("passports").doc("2026").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("milestones").get());
  await assertFails(aliceDb.collection("users").doc(BOB_UID).collection("milestones").doc("m_bob").delete());
});
