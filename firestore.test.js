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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated user: cannot read or write user notes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Unauthorized Note",
      content: "Should fail",
      category: "GENERAL",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated owner: valid Kotlin create, list, partial update, and delete succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const notesCol = aliceDb.collection("users").doc(ALICE_UID).collection("notes");
  const created = new Date(Date.now() - 10000);

  // Empty collection list succeeds (no existing() reference in allow list)
  await assertSucceeds(notesCol.get());

  // Mirror NotesRepository.addNote payload (NO @DocumentId `id` field)
  await assertSucceeds(
    notesCol.doc("note_1").set({
      userId: ALICE_UID,
      title: "ጉለ ተራራ",
      content: "ጉለ ተራራ በኩሪሙክ ወረዳ የሚገኝ ታሪካዊ ተራራ ነው።",
      category: "GEOGRAPHY",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(notesCol.orderBy("updatedAt", "desc").get());

  // Mirror NotesRepository.updateNote partial update payload
  await assertSucceeds(
    notesCol.doc("note_1").update({
      title: "ጉለ ተራራ - የተሻሻለ",
      content: "በወረዳው ውስጥ ከሚገኙ ታዋቂ ተራሮች አንዱ።",
      category: "AI_INSIGHT",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(notesCol.doc("note_1").delete());
});

test("Security bounds: reject cross-user access, ghost fields, immutable createdAt edit, invalid category, future timestamp, and oversized fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Alice Note",
      content: "Private note content",
      category: "MINERALS",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user read/list/write/delete denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      title: "Hijacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").delete());

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field (`id` or `isAdmin`)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_2").set({
      id: "note_2",
      userId: ALICE_UID,
      title: "Extra ID",
      content: "Should fail",
      category: "GENERAL",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject invalid category enum
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_3").set({
      userId: ALICE_UID,
      title: "Bad Category",
      content: "Should fail",
      category: "UNKNOWN",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp (> request.time)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_4").set({
      userId: ALICE_UID,
      title: "Future Timestamp",
      content: "Should fail",
      category: "GENERAL",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject oversized title (> 120 chars)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_5").set({
      userId: ALICE_UID,
      title: "A".repeat(121),
      content: "Valid content",
      category: "GENERAL",
      createdAt: created,
      updatedAt: created,
    })
  );
});
