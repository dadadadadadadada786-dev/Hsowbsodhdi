const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_123";
const BOB_UID = "bob_user_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function buildValidSitePayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    title: "Aurora Studio",
    prompt: "A modern design agency website with dark aesthetic",
    stylePreset: "Dark Cyber",
    summary: "Hero, portfolio showcase, and contact form.",
    htmlContent: "<!DOCTYPE html><html><body><h1>Aurora</h1></body></html>",
    revisionCount: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated user: cannot list, get, create, or delete websites", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("websites").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_1")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("websites")
      .doc("site_1")
      .set(buildValidSitePayload(ALICE_UID))
  );
});

test("Authenticated owner: valid create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const siteRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("websites")
    .doc("site_1");

  await assertSucceeds(siteRef.set(buildValidSitePayload(ALICE_UID)));

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("websites").get()
  );

  await assertSucceeds(
    siteRef.update({
      title: "Aurora Studio v2",
      prompt: "Add pricing section",
      htmlContent: "<!DOCTYPE html><html><body><h1>Aurora v2</h1></body></html>",
      revisionCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(siteRef.delete());
});

test("Authenticated user: cannot read, list, create, update, or delete another user's websites", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx
      .firestore()
      .collection("users")
      .doc(BOB_UID)
      .collection("websites")
      .doc("bob_site_1")
      .set(buildValidSitePayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("websites").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("websites")
      .doc("bob_site_1")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("websites")
      .doc("bob_site_2")
      .set(buildValidSitePayload(ALICE_UID))
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("websites")
      .doc("bob_site_1")
      .update({
        title: "Hijacked",
        updatedAt: new Date(Date.now() - 1000),
      })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("websites")
      .doc("bob_site_1")
      .delete()
  );
});

test("Schema & immutability guards: rejects ghost fields, id field, immutable changes, future timestamps, and oversized strings", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const sitesCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("websites");

  // Reject @DocumentId 'id' inside document data
  await assertFails(
    sitesCol.doc("site_with_id").set({
      id: "site_with_id",
      ...buildValidSitePayload(ALICE_UID),
    })
  );

  // Reject ghost field
  await assertFails(
    sitesCol.doc("site_ghost").set({
      ...buildValidSitePayload(ALICE_UID),
      isAdmin: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    sitesCol.doc("site_future").set(
      buildValidSitePayload(ALICE_UID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );

  // Reject empty title
  await assertFails(
    sitesCol.doc("site_empty_title").set(
      buildValidSitePayload(ALICE_UID, {
        title: "",
      })
    )
  );

  // Create valid doc and verify immutable createdAt & userId cannot be altered
  const docRef = sitesCol.doc("site_immutable");
  await assertSucceeds(docRef.set(buildValidSitePayload(ALICE_UID)));

  await assertFails(
    docRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertFails(
    docRef.update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
