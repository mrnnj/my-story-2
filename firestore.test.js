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

test("Unauthenticated users cannot read or write private user data or write public stories", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("users").doc(ALICE).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE).collection("stories").get()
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
  await assertFails(
    unauthDb.collection("public_stories").doc("unauth_pub").set({
      authorId: ALICE,
      authorDisplayName: "Anon",
      identityMode: "ANONYMOUS",
      questionId: "gm_001",
      questionText: "First game?",
      category: "GAMING",
      body: "No auth.",
      visibility: "PUBLIC",
      commentPolicy: "NOBODY",
      createdAt: now,
      updatedAt: now,
    })
  );
  // Unfiltered query still fails even for public_stories
  await assertFails(unauthDb.collection("public_stories").get());
});

test("Public web visitors can read-only browse PUBLIC stories and comments", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("public_stories").doc("wall_1").set({
      authorId: ALICE,
      authorDisplayName: "Quiet Scribe",
      identityMode: "PEN_NAME",
      questionId: "mu_001",
      questionText: "What song transports you back?",
      category: "MUSIC",
      title: "Rainy Bus Ride",
      body: "Hearing that track on headphones.",
      visibility: "PUBLIC",
      commentPolicy: "ANYONE",
      mediaUrls: ["https://firebasestorage.googleapis.com/v0/b/example/o/photo.jpg?alt=media"],
      mediaTypes: ["IMAGE"],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Non-HTTPS URLs (e.g., raw device content:// URIs) must be rejected
  await assertFails(
    aliceDb.collection("public_stories").doc("wall_bad_url").set({
      authorId: ALICE,
      authorDisplayName: "Quiet Scribe",
      identityMode: "PEN_NAME",
      questionId: "mu_001",
      questionText: "What song transports you back?",
      category: "MUSIC",
      body: "Should reject content URI.",
      visibility: "PUBLIC",
      commentPolicy: "NOBODY",
      mediaUrls: ["content://media/external/images/media/12"],
      mediaTypes: ["IMAGE"],
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    unauthDb.collection("public_stories").where("visibility", "==", "PUBLIC").get()
  );
  await assertSucceeds(unauthDb.collection("public_stories").doc("wall_1").get());

  // Unauth visitor can read PUBLIC comments but cannot post one
  await assertSucceeds(
    unauthDb
      .collection("public_stories")
      .doc("wall_1")
      .collection("comments")
      .where("visibility", "==", "PUBLIC")
      .get()
  );
  await assertFails(
    unauthDb
      .collection("public_stories")
      .doc("wall_1")
      .collection("comments")
      .doc("c_unauth")
      .set({
        storyId: "wall_1",
        authorId: "anon",
        authorDisplayName: "Anon",
        body: "Should fail",
        visibility: "PUBLIC",
        createdAt: new Date(Date.now() - 1000),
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

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).update({
      themeId: "MIDNIGHT_INK",
      bio: "Collecting small moments.",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE).update({ themeId: "DUSK_VELVET" })
  );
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
      questionId: "gm_001",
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

  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("stories").doc("story_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("stories").get()
  );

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
        body: "Reading this ten years later.",
        perspectiveTag: "Looking back",
        mood: "Tender",
        createdAt: new Date(Date.now() - 2000),
        updatedAt: new Date(Date.now() - 2000),
      })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("stories").doc("story_1").update({
      reflectionCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Public stories enforce commentPolicy and write-only moderation reports", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 5000);

  // Editing a PRIVATE story to PUBLIC checks whether the public mirror exists first.
  // Getting a non-existent public_stories doc must return exists=false, NOT PERMISSION_DENIED.
  const missingSnap = await assertSucceeds(
    aliceDb.collection("public_stories").doc("pub_locked").get()
  );
  if (missingSnap.exists) {
    throw new Error("Expected pub_locked not to exist yet");
  }

  await assertSucceeds(
    aliceDb.collection("public_stories").doc("pub_locked").set({
      authorId: ALICE,
      authorDisplayName: "Anonymous",
      identityMode: "ANONYMOUS",
      questionId: "rp_001",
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

  // Bob CAN report an existing public story, cannot read/list reports, cannot spoof reporterId
  await assertSucceeds(
    bobDb.collection("story_reports").doc("rep_1").set({
      storyId: "pub_locked",
      reporterId: BOB,
      reason: "Inappropriate content",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("story_reports").doc("rep_1").get());
  await assertFails(bobDb.collection("story_reports").get());
  await assertFails(
    bobDb.collection("story_reports").doc("rep_2").set({
      storyId: "pub_locked",
      reporterId: ALICE,
      reason: "Spoofed",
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

  // Story author can remove comment; Bob cannot delete Alice's story
  await assertSucceeds(
    aliceDb
      .collection("public_stories")
      .doc("pub_locked")
      .collection("comments")
      .doc("c_1")
      .delete()
  );
  await assertFails(bobDb.collection("public_stories").doc("pub_locked").delete());
});

test("Custom prompts and muted authors are strictly owner-only and immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date(Date.now() - 2000);

  // Custom question: owner create/get/list/delete allowed
  const aliceCustomRef = aliceDb
    .collection("users")
    .doc(ALICE)
    .collection("custom_questions")
    .doc("custom_1");

  await assertSucceeds(
    aliceCustomRef.set({
      userId: ALICE,
      category: "PERSONAL_LIFE",
      text: "Which train ride felt like entering another world?",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceCustomRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("custom_questions").get()
  );

  // Updates rejected, invalid category rejected, short text rejected
  await assertFails(aliceCustomRef.update({ text: "Updated text?" }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("custom_questions").doc("custom_bad_cat").set({
      userId: ALICE,
      category: "NOT_A_CATEGORY",
      text: "Valid text?",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("custom_questions").doc("custom_short").set({
      userId: ALICE,
      category: "GAMING",
      text: "Hi",
      createdAt: now,
    })
  );

  // Cross-user and unauth denied
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("custom_questions").doc("custom_1").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("custom_questions").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("custom_questions").doc("custom_1").delete()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE).collection("custom_questions").get()
  );

  await assertSucceeds(aliceCustomRef.delete());

  // Muted author: owner create/get/list/delete allowed
  const aliceMuteRef = aliceDb
    .collection("users")
    .doc(ALICE)
    .collection("muted_authors")
    .doc(BOB);

  await assertSucceeds(
    aliceMuteRef.set({
      userId: ALICE,
      mutedAuthorId: BOB,
      mutedDisplayName: "Bob",
      createdAt: now,
    })
  );
  await assertSucceeds(aliceMuteRef.get());
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("muted_authors").get()
  );

  // Updates, mismatched ID, and cross-user access denied
  await assertFails(aliceMuteRef.update({ mutedDisplayName: "Bobby" }));
  await assertFails(
    aliceDb.collection("users").doc(ALICE).collection("muted_authors").doc("other_id").set({
      userId: ALICE,
      mutedAuthorId: BOB,
      mutedDisplayName: "Mismatch",
      createdAt: now,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("muted_authors").doc(BOB).get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE).collection("muted_authors").doc(BOB).delete()
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE).collection("muted_authors").get()
  );

  await assertSucceeds(aliceMuteRef.delete());
});

