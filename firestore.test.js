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

function validProfile(uid, ts) {
  return {
    userId: uid,
    displayName: "SparkHero",
    totalScore: 0,
    totalStars: 0,
    highestUnlockedLevel: 1,
    musicEnabled: true,
    sfxEnabled: true,
    showDpad: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

function validLevel(levelNum, ts) {
  return {
    levelNumber: levelNum,
    stars: 3,
    bestScore: 1500,
    bestMoves: 6,
    bestTimeMs: 4200,
    completed: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated user cannot read or write profiles or level progress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 1000);
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, ts)));
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("levelProgress").get()
  );
});

test("Owner can create, update settings, and update progression on PlayerProfile", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, created))
  );

  // Settings action update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      musicEnabled: false,
      sfxEnabled: true,
      showDpad: false,
      updatedAt: updated,
    })
  );

  // Progression action update
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalScore: 2400,
      totalStars: 6,
      highestUnlockedLevel: 3,
      updatedAt: updated,
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Reject createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      totalScore: 3000,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Cross-user isolation blocks reading or mutating another user profile and levels", async () => {
  const ts = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(BOB_UID).set(validProfile(BOB_UID, ts));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("levelProgress")
      .doc("level_1")
      .set(validLevel(1, ts));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({ displayName: "Hacked", updatedAt: ts })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("levelProgress").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("levelProgress").doc("level_1").set(validLevel(1, ts))
  );
});

test("Owner can manage levelProgress subcollection with strict bounds and no id field", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);
  const col = aliceDb.collection("users").doc(ALICE_UID).collection("levelProgress");

  // Empty subcollection list succeeds
  await assertSucceeds(col.get());

  // Valid create
  await assertSucceeds(col.doc("level_1").set(validLevel(1, created)));

  // Reject extra @DocumentId 'id' field
  await assertFails(
    col.doc("level_2").set({ ...validLevel(2, created), id: "level_2" })
  );

  // Reject out-of-range stars
  await assertFails(
    col.doc("level_3").set({ ...validLevel(3, created), stars: 5 })
  );

  // Valid partial update
  await assertSucceeds(
    col.doc("level_1").update({
      stars: 3,
      bestScore: 1950,
      bestMoves: 5,
      bestTimeMs: 3100,
      completed: true,
      updatedAt: updated,
    })
  );

  // Reject levelNumber change
  await assertFails(
    col.doc("level_1").update({
      levelNumber: 2,
      updatedAt: updated,
    })
  );
});
