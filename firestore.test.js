const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_story";
const BOB = "bob_reader";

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

test("Unauthenticated users cannot read or write profiles, stories, or public stories", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE).collection("stories").get()
  );
  await assertFails(
    unauthDb.collection("public_stories").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      identityMode: "REAL_NAME",
      themeId: "PARCHMENT",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Profile is strictly owner-only with valid enum constraints", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      identityMode: "PEN_NAME",
      penName: "Quiet Scribe",
      themeId: "PARCHMENT",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Update theme and bio
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      themeId: "MIDNIGHT_INK",
      bio: "Collecting small moments.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Bob cannot read or write Alice's profile
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE).update({ themeId: "DUSK_VELVET" })
  );

  // Ghost field & invalid theme rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ isAdmin: true })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ themeId: "NEON_SLOP" })
  );
});

test("Stories are private by default and support Reflection Room subcollection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("stories").doc("story_1").set({
      userId: ALICE,
      questionId: "g_001",
      questionText: "What was the first video game that made you forget what time it was?",
      category: "GAMING",
      title: "Midnight in Hyrule",
      body: "Sitting cross-legged by the CRT television.",
      mood: "Nostalgic",
      visibility: "PRIVATE",
      commentPolicy: "NOBODY",
      authorDisplayName: "Quiet Scribe",
      reflectionCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Bob cannot read, list, or edit Alice's private stories
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("stories").doc("story_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("stories").get()
  );

  // Alice can list her own stories and append a Reflection Room entry
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("stories").get()
  );
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .collection("stories")
      .doc("story_1")
      .collection("reflections")
      .doc("ref_1")
      .set({
        userId: ALICE,
        storyId: "story_1",
        body: "Reading this ten years later, I realize I miss my brother sitting beside me more than the game.",
        perspectiveTag: "Looking back",
        mood: "Tender",
        createdAt: new Date(Date.now() - 2000),
        updatedAt: new Date(Date.now() - 2000),
      })
  );

  // Update reflectionCount safely
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("stories").doc("story_1").update({
      reflectionCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject adding @DocumentId id field
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("stories").doc("story_2").set({
      id: "story_2",
      userId: ALICE,
      questionId: "m_001",
      questionText: "Which song instantly takes you back?",
      category: "MUSIC",
      body: "Rainy bus ride.",
      visibility: "PRIVATE",
      commentPolicy: "NOBODY",
      authorDisplayName: "Quiet Scribe",
      reflectionCount: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("stories").doc("story_3").set({
      userId: ALICE,
      questionId: "m_001",
      questionText: "Which song instantly takes you back?",
      category: "MUSIC",
      body: "Future test.",
      visibility: "PRIVATE",
      commentPolicy: "NOBODY",
      authorDisplayName: "Quiet Scribe",
      reflectionCount: 0,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Milestones are strictly owner-only with year validation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 3000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("milestones").doc("ms_1").set({
      userId: ALICE,
      title: "Moved to Seattle",
      note: "First apartment overlooking the ferry line.",
      year: 2022,
      month: 9,
      category: "PERSONAL_LIFE",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("milestones").get()
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("milestones").doc("ms_bad").set({
      userId: ALICE,
      title: "Invalid year",
      year: 1400,
      category: "PERSONAL_LIFE",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Public stories enforce filtered query and author-controlled commentPolicy", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 5000);

  // Publish story with comments disabled (NOBODY)
  await assertSucceeds(
    aliceDb.collection("public_stories").doc("pub_locked").set({
      authorId: ALICE,
      authorDisplayName: "Anonymous",
      identityMode: "ANONYMOUS",
      questionId: "r_001",
      questionText: "What belief have you outgrown?",
      category: "REFLECTION_PHILOSOPHY",
      title: "Letting Go of Perfection",
      body: "Small steps last longer.",
      visibility: "PUBLIC",
      commentPolicy: "NOBODY",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Filtered query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("public_stories").where("visibility", "==", "PUBLIC").get()
  );
  await assertFails(bobDb.collection("public_stories").get());

  // Bob CANNOT comment when commentPolicy is NOBODY
  await assertFails(
    bobDb
      .collection("public_stories")
      .doc("pub_locked")
      .collection("comments")
      .doc("c_1")
      .set({
        storyId: "pub_locked",
        authorId: BOB,
        authorDisplayName: "Bob",
        body: "Trying to bypass closed comments",
        visibility: "PUBLIC",
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Alice opens comments -> Bob CAN comment
  await assertSucceeds(
    aliceDb.collection("public_stories").doc("pub_locked").update({
      commentPolicy: "ANYONE",
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    bobDb
      .collection("public_stories")
      .doc("pub_locked")
      .collection("comments")
      .doc("c_1")
      .set({
        storyId: "pub_locked",
        authorId: BOB,
        authorDisplayName: "Bob",
        body: "Thank you for sharing this.",
        visibility: "PUBLIC",
        createdAt: new Date(Date.now() - 1000),
      })
  );

  // Filtered comment list succeeds
  await assertSucceeds(
    aliceDb
      .collection("public_stories")
      .doc("pub_locked")
      .collection("comments")
      .where("visibility", "==", "PUBLIC")
      .get()
  );

  // Story author can moderate/delete a comment on their own story
  await assertSucceeds(
    aliceDb
      .collection("public_stories")
      .doc("pub_locked")
      .collection("comments")
      .doc("c_1")
      .delete()
  );

  // Bob cannot delete Alice's public story
  await assertFails(bobDb.collection("public_stories").doc("pub_locked").delete());
});
