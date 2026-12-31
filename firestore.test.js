const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_user_001";
const BOB_UID = "bob_user_002";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validNotePayload(ownerUid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ownerUid,
    title: "ملاحظة اختبارية",
    content: "محتوى تجريبي للملاحظة",
    checklist: [{ id: "chk_1", text: "مهمة أولى", checked: false }],
    tags: ["أفكار", "عمل"],
    colorKey: "ivory",
    notebookId: "",
    pinned: false,
    archived: false,
    trashed: false,
    aiSummary: "",
    wordCount: 3,
    reminderAtMillis: 0,
    noteType: "text",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validNotebookPayload(ownerUid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ownerUid,
    name: "العمل",
    iconKey: "work",
    colorKey: "teal",
    createdAt: now,
    updatedAt: now,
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

test("Unauthenticated users cannot read or write notes or notebooks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notes")
      .doc("note_1")
      .set(validNotePayload(ALICE_UID))
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notebooks").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("notebooks")
      .doc("nb_1")
      .set(validNotebookPayload(ALICE_UID))
  );
});

test("Owner can list empty notes/notebooks subcollections and create/update/delete valid docs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceNotes = aliceDb.collection("users").doc(ALICE_UID).collection("notes");
  const aliceNotebooks = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("notebooks");

  // Empty subcollection list must succeed
  await assertSucceeds(aliceNotes.get());
  await assertSucceeds(aliceNotebooks.get());

  // Notebook create & update
  await assertSucceeds(
    aliceNotebooks.doc("nb_1").set(validNotebookPayload(ALICE_UID))
  );
  await assertSucceeds(
    aliceNotebooks.doc("nb_1").update({
      name: "مشاريع 2027",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Note create (no @DocumentId `id` field)
  await assertSucceeds(
    aliceNotes.doc("note_1").set(validNotePayload(ALICE_UID, { notebookId: "nb_1" }))
  );

  // Partial update preserves immutable fields
  await assertSucceeds(
    aliceNotes.doc("note_1").update({
      title: "عنوان محدث",
      pinned: true,
      aiSummary: "ملخص ذكي",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Delete succeeds for owner
  await assertSucceeds(aliceNotes.doc("note_1").delete());
  await assertSucceeds(aliceNotebooks.doc("nb_1").delete());
});

test("Cross-user isolation blocks reading, listing, modifying, or deleting another user's data", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("notes")
      .doc("bob_note")
      .set(validNotePayload(BOB_UID));
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("notebooks")
      .doc("bob_nb")
      .set(validNotebookPayload(BOB_UID));
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("notes").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("notes")
      .doc("bob_note")
      .get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("notes")
      .doc("bob_note")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("notes")
      .doc("bob_note")
      .delete()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("notebooks")
      .doc("bob_nb")
      .get()
  );
});

test("Security rules reject shadow fields, extra id field, immutable mutations, bad enums, future timestamps, and invalid sizes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceNotes = aliceDb.collection("users").doc(ALICE_UID).collection("notes");

  // Extra @DocumentId `id` field forbidden
  await assertFails(
    aliceNotes.doc("note_bad_id").set(validNotePayload(ALICE_UID, { id: "note_bad_id" }))
  );

  // Shadow ghost field forbidden
  await assertFails(
    aliceNotes
      .doc("note_ghost")
      .set(validNotePayload(ALICE_UID, { isAdmin: true }))
  );

  // Invalid color enum forbidden
  await assertFails(
    aliceNotes
      .doc("note_color")
      .set(validNotePayload(ALICE_UID, { colorKey: "neon_pink" }))
  );

  // Spoofed userId forbidden
  await assertFails(
    aliceNotes
      .doc("note_spoof")
      .set(validNotePayload(BOB_UID))
  );

  // Future timestamp forbidden
  await assertFails(
    aliceNotes
      .doc("note_future")
      .set(validNotePayload(ALICE_UID, { createdAt: new Date(Date.now() + 60000) }))
  );

  // Oversized title forbidden
  await assertFails(
    aliceNotes
      .doc("note_title_long")
      .set(validNotePayload(ALICE_UID, { title: "a".repeat(201) }))
  );

  // Seed a valid note and test immutable field protection on update
  await assertSucceeds(
    aliceNotes.doc("note_valid").set(validNotePayload(ALICE_UID))
  );
  await assertFails(
    aliceNotes.doc("note_valid").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceNotes.doc("note_valid").update({
      userId: BOB_UID,
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertFails(
    aliceNotes.doc("note_valid").update({
      ghostField: "hack",
      updatedAt: new Date(Date.now() - 100),
    })
  );
});

function validDocPayload(ownerUid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: ownerUid,
    title: "محاضرة الفيزياء الأولى",
    format: "pdf",
    fileName: "physics_ch1.pdf",
    localStorageKey: "doc_abc123",
    fileSizeBytes: 245000,
    unitCount: 12,
    previewExcerpt: "مقدمة في الميكانيكا الكلاسيكية",
    studyNotes: "القانون الأول لنيوتن",
    aiSummary: "",
    notebookId: "",
    favorite: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("StudyDocuments enforce ownership, strict format allowlist, and immutable createdAt", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const aliceDocs = aliceDb.collection("users").doc(ALICE_UID).collection("documents");

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("documents").get());
  await assertSucceeds(aliceDocs.get());
  await assertSucceeds(aliceDocs.doc("doc_1").set(validDocPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDocs.doc("doc_1").update({
      studyNotes: "تحديث الملاحظات الدراسية",
      favorite: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("documents").doc("doc_1").get());
  await assertFails(aliceDocs.doc("doc_bad").set(validDocPayload(ALICE_UID, { format: "exe" })));
  await assertFails(
    aliceDocs.doc("doc_1").update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );
  await assertSucceeds(aliceDocs.doc("doc_1").delete());
});
