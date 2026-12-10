const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_explorer_1";
const BOB_UID = "bob_explorer_2";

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

function validProfilePayload(uid, now) {
  return {
    userId: uid,
    displayName: "Alice Mariner",
    explorerName: "Captain Aria",
    skinToneIndex: 2,
    outfitStyle: "TROPICAL",
    hatStyle: "STRAW_HAT",
    backpackColorIndex: 1,
    totalTreasures: 0,
    highestUnlockedLevel: 1,
    explorersRescued: 0,
    createdAt: now,
    updatedAt: now,
  };
}

function validLevelPayload(uid, levelNumber, now) {
  return {
    userId: uid,
    levelNumber,
    levelTitle: "Welcome to Sea Shore",
    status: "IN_PROGRESS",
    treasuresCollected: 2,
    treasuresTotal: 5,
    explorersRescued: 1,
    explorersTotal: 2,
    mapsFound: 1,
    mapsTotal: 1,
    bestTimeSeconds: 0,
    stars: 0,
    lastPlayerX: 12.5,
    lastPlayerY: 3.2,
    lastPlayerZ: -8.4,
    discoveredLocations: ["coral_cove", "waterfall_basin"],
    collectedItemIds: ["chest_1", "map_1", "explorer_1"],
    createdAt: now,
    updatedAt: now,
  };
}

test("Unauthenticated users cannot read or write profiles or level progress", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, now))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("level_progress").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_progress")
      .doc("level_1")
      .set(validLevelPayload(ALICE_UID, 1, now))
  );
});

test("Authenticated owner can create and update their profile with Kotlin-aligned payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      explorerName: "Coral Kai",
      outfitStyle: "CORAL_DIVER",
      hatStyle: "CAPTAIN_CAP",
      totalTreasures: 7,
      highestUnlockedLevel: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / @DocumentId 'id' injection
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid enum or future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      outfitStyle: "SPACE_SUIT",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      explorerName: "Kai",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated owner can create, list, and update level progress; invalid mutations fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  const progressCol = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("level_progress");

  // Empty list query succeeds
  await assertSucceeds(progressCol.get());

  await assertSucceeds(
    progressCol.doc("level_1").set(validLevelPayload(ALICE_UID, 1, created))
  );

  await assertSucceeds(progressCol.get());

  await assertSucceeds(
    progressCol.doc("level_1").update({
      status: "COMPLETED",
      treasuresCollected: 5,
      explorersRescued: 2,
      bestTimeSeconds: 145,
      stars: 3,
      lastPlayerX: 24.0,
      lastPlayerY: 5.5,
      lastPlayerZ: 10.2,
      collectedItemIds: ["chest_1", "chest_2", "chest_3", "chest_4", "chest_5", "map_1", "explorer_1", "explorer_2"],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable levelNumber mutation
  await assertFails(
    progressCol.doc("level_1").update({
      levelNumber: 2,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject @DocumentId 'id' field on fresh create
  await assertFails(
    progressCol.doc("level_2").set({
      ...validLevelPayload(ALICE_UID, 2, created),
      id: "level_2",
    })
  );
});

test("Cross-user isolation: Bob cannot read, list, or modify Alice's profile or progress", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validProfilePayload(ALICE_UID, created))
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_progress")
      .doc("level_1")
      .set(validLevelPayload(ALICE_UID, 1, created))
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({ explorerName: "Hijacked" })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("level_progress").get()
  );
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("level_progress")
      .doc("level_1")
      .update({ stars: 3 })
  );
});
