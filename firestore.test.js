const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_jee_001";
const BOB_UID = "bob_jee_002";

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

test("Unauthenticated users cannot read or write notes, questions, or sketches", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection(`users/${ALICE_UID}/notes`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/questions`).get());
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/sketches`).get());

  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").set({
      userId: ALICE_UID,
      title: "Sneaky note",
      content: "Unauthorized",
      subject: "MATHS",
      chapter: "Calculus",
      tags: [],
      pinned: false,
      paperStyle: "GRID",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Owner can create, update, list, and delete StudyNote mirroring Kotlin payload", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const updated = new Date(Date.now() - 1000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").set({
      userId: ALICE_UID,
      title: "Rotational Motion Formula Sheet",
      content: "Moment of inertia: I = sum(mr^2)",
      subject: "PHYSICS",
      chapter: "Rotational Motion",
      tags: ["formula", "mechanics"],
      pinned: true,
      paperStyle: "GRAPH",
      sketchFileId: "sketch_rot_1.png",
      sketchStrokeCount: 42,
      createdAt: created,
      updatedAt: created,
    })
  );

  // List query matching Kotlin repository
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/notes`).get());

  // Partial update preserving createdAt and userId
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").update({
      title: "Rotational Motion Revised",
      pinned: false,
      updatedAt: updated,
    })
  );

  // Reject ghost field on update
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").update({
      isAdmin: true,
      updatedAt: updated,
    })
  );

  // Reject @DocumentId 'id' written inside create payload
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_bad").set({
      id: "note_bad",
      userId: ALICE_UID,
      title: "Bad Note",
      content: "",
      subject: "MATHS",
      chapter: "Algebra",
      tags: [],
      pinned: false,
      paperStyle: "BLANK",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").update({
      createdAt: updated,
      updatedAt: updated,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/notes`).doc("note_1").delete());
});

test("Owner can manage JeeQuestion records and reject invalid enums or future timestamps", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 8000);
  const future = new Date(Date.now() + 60000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/questions`).doc("q_chem_1").set({
      userId: ALICE_UID,
      subject: "CHEMISTRY",
      chapter: "Thermodynamics",
      title: "JEE Adv 2023 Enthalpy Cycle",
      prompt: "Calculate delta H for the cyclic process...",
      source: "JEE_ADV",
      difficulty: "HARD",
      status: "NEEDS_REVISION",
      mistakeType: "CONCEPTUAL",
      timeMinutes: 6,
      solutionNotes: "Remember sign convention for reversible isothermal expansion.",
      bookmarked: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/questions`).doc("q_chem_1").update({
      status: "SOLVED",
      mistakeType: "NONE",
      timeMinutes: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject invalid subject enum (GENERAL is not allowed for JEE questions)
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/questions`).doc("q_invalid").set({
      userId: ALICE_UID,
      subject: "GENERAL",
      chapter: "Misc",
      title: "Invalid",
      prompt: "",
      source: "PYQ",
      difficulty: "EASY",
      status: "SOLVED",
      mistakeType: "NONE",
      timeMinutes: 2,
      solutionNotes: "",
      bookmarked: false,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection(`users/${ALICE_UID}/questions`).doc("q_future").set({
      userId: ALICE_UID,
      subject: "MATHS",
      chapter: "Matrices",
      title: "Future timestamp test",
      prompt: "",
      source: "JEE_MAIN",
      difficulty: "MEDIUM",
      status: "UNSOLVED",
      mistakeType: "NONE",
      timeMinutes: 0,
      solutionNotes: "",
      bookmarked: false,
      createdAt: future,
      updatedAt: future,
    })
  );
});

test("Cross-user isolation prevents Bob from reading or modifying Alice's data", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${ALICE_UID}/questions`).doc("alice_q1").set({
      userId: ALICE_UID,
      subject: "MATHS",
      chapter: "Integration",
      title: "King's Property Integral",
      prompt: "Evaluate integral 0 to pi/2",
      source: "PYQ",
      difficulty: "MEDIUM",
      status: "SOLVED",
      mistakeType: "NONE",
      timeMinutes: 3,
      solutionNotes: "Apply f(a+b-x).",
      bookmarked: false,
      createdAt: created,
      updatedAt: created,
    });
    await db.collection(`users/${ALICE_UID}/sketches`).doc("alice_s1").set({
      userId: ALICE_UID,
      title: "FBD Block Wedge",
      subject: "PHYSICS",
      paperStyle: "GRID",
      localFileName: "fbd_1.png",
      hasBackgroundMedia: true,
      mediaType: "PDF",
      strokeCount: 19,
      createdAt: created,
      updatedAt: created,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection(`users/${ALICE_UID}/questions`).get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/questions`).doc("alice_q1").get());
  await assertFails(bobDb.collection(`users/${ALICE_UID}/questions`).doc("alice_q1").update({
    status: "UNSOLVED",
    updatedAt: new Date(Date.now() - 1000),
  }));
  await assertFails(bobDb.collection(`users/${ALICE_UID}/sketches`).doc("alice_s1").delete());
});

test("Owner can create and update SketchRecord metadata", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sketches`).doc("sketch_1").set({
      userId: ALICE_UID,
      title: "Benzene Resonance Diagram",
      subject: "CHEMISTRY",
      paperStyle: "DOTTED",
      localFileName: "benzene_res.png",
      hasBackgroundMedia: true,
      mediaType: "PHOTO",
      strokeCount: 25,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/sketches`).get());
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/sketches`).doc("sketch_1").update({
      strokeCount: 31,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});
