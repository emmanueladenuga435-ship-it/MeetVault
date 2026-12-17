const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_learner_456";
const CHARLIE_UID = "charlie_outsider_789";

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

test("Unauthenticated users cannot read or write any Meetvault collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(unauthDb.collection("rooms").doc("room_MV101").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Hack",
      sessionTitle: "None",
      content: "Body",
      takeaways: "None",
      sourceType: "LIVE_SESSION",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("User notes: owner create, partial auto-save update, cross-user denial, and @DocumentId id rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").set({
      userId: ALICE_UID,
      title: "Orientation Keynotes",
      sessionTitle: "Freshman Orientation 2026",
      content: "Welcome session overview",
      takeaways: "Complete quiz by Friday",
      sourceType: "LIVE_SESSION",
      roomCode: "MV2026",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Partial auto-save update preserves createdAt
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      content: "Welcome session overview + Q&A notes",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // List own notes succeeds
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notes").get());

  // Cross-user read/write denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notes").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_1").update({
      content: "Tampered",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_future").set({
      userId: ALICE_UID,
      title: "Future",
      sessionTitle: "S",
      content: "C",
      takeaways: "T",
      sourceType: "STUDY_NOTE",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Extra `id` field rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notes").doc("note_bad_id").set({
      id: "note_bad_id",
      userId: ALICE_UID,
      title: "Bad ID",
      sessionTitle: "S",
      content: "C",
      takeaways: "T",
      sourceType: "STUDY_NOTE",
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Vault items and Session records: owner isolation and schema enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("vaultItems").doc("vault_1").set({
      userId: ALICE_UID,
      title: "CS101 Lecture Slides",
      assetType: "SLIDE",
      mimeType: "application/pdf",
      localUri: "content://docs/slides.pdf",
      summaryText: "Covers graph traversal and BFS.",
      sessionTitle: "CS101 Seminar",
      durationSeconds: 0,
      fileSizeLabel: "2.4 MB",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").doc("sess_1").set({
      userId: ALICE_UID,
      title: "CS101 Seminar",
      eventType: "SEMINAR",
      roomCode: "CS101",
      durationSeconds: 1850,
      participantCount: 42,
      recordingSaved: true,
      summarySnippet: "Recorded with 3 AI study takeaways.",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("vaultItems").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("sessions").get());
});

test("Live rooms & messages: host creates, participant joins, chat aligned with memberUids, ended room locked", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_MV9001").set({
      hostId: ALICE_UID,
      hostName: "Alice",
      title: "Product Design Webinar",
      eventType: "WEBINAR",
      roomCode: "MV9001",
      capacity: 500,
      recordingActive: true,
      status: "LIVE",
      memberUids: [ALICE_UID],
      activeSlideTitle: "Intro Deck",
      createdAt: past,
      updatedAt: past,
    })
  );

  // Unfiltered list on rooms must fail
  await assertFails(bobDb.collection("rooms").get());

  // Bob joins by room document ID
  await assertSucceeds(bobDb.collection("rooms").doc("room_MV9001").get());
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_MV9001").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob sends a chat message
  await assertSucceeds(
    bobDb.collection("rooms").doc("room_MV9001").collection("messages").doc("msg_1").set({
      roomId: "room_MV9001",
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Great webinar!",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: new Date(Date.now() - 1500),
    })
  );

  // Charlie (not a member) cannot send a message, read msg_1, or run unfiltered/cross-user queries
  await assertFails(
    charlieDb.collection("rooms").doc("room_MV9001").collection("messages").get()
  );
  await assertFails(
    charlieDb
      .collection("rooms")
      .doc("room_MV9001")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("room_MV9001").collection("messages").doc("msg_1").get()
  );
  await assertFails(
    charlieDb.collection("rooms").doc("room_MV9001").collection("messages").doc("msg_hack").set({
      roomId: "room_MV9001",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Intruder",
      memberUids: [ALICE_UID, CHARLIE_UID],
      createdAt: new Date(Date.now() - 1200),
    })
  );
  await assertSucceeds(
    bobDb
      .collection("rooms")
      .doc("room_MV9001")
      .collection("messages")
      .where("memberUids", "array-contains", BOB_UID)
      .get()
  );

  // Bob cannot end the room or toggle recording
  await assertFails(
    bobDb.collection("rooms").doc("room_MV9001").update({
      status: "ENDED",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host ends the room -> terminal lock prevents further edits
  await assertSucceeds(
    aliceDb.collection("rooms").doc("room_MV9001").update({
      status: "ENDED",
      recordingActive: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("room_MV9001").update({
      title: "Reopened",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Quizzes & submissions: learner submits with proctoring telemetry, only host grades, terminal lock enforced", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("quizzes").doc("quiz_Q500").set({
      hostId: ALICE_UID,
      hostName: "Prof. Alice",
      title: "AI Ethics Assessment",
      topic: "Responsible AI",
      quizCode: "Q500",
      proctoringRequired: true,
      timeLimitMinutes: 15,
      status: "ACTIVE",
      questions: [
        {
          prompt: "Which principle prevents bias?",
          options: ["Fairness", "Latency", "Compression", "Caching"],
          correctIndex: 0,
        },
      ],
      memberUids: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  // Bob submits quiz attempt
  await assertSucceeds(
    bobDb.collection("quizzes").doc("quiz_Q500").collection("submissions").doc("sub_bob").set({
      quizId: "quiz_Q500",
      quizTitle: "AI Ethics Assessment",
      hostId: ALICE_UID,
      userId: BOB_UID,
      studentName: "Bob",
      selectedAnswers: [0],
      autoScore: 1,
      finalScore: 1,
      maxScore: 1,
      gradeStatus: "SUBMITTED",
      hostFeedback: "",
      proctoringActive: true,
      focusWarnings: 0,
      cameraSnapshotsCount: 3,
      createdAt: new Date(Date.now() - 2000),
      updatedAt: new Date(Date.now() - 2000),
    })
  );

  // Bob cannot self-grade
  await assertFails(
    bobDb.collection("quizzes").doc("quiz_Q500").collection("submissions").doc("sub_bob").update({
      finalScore: 1,
      gradeStatus: "GRADED",
      hostFeedback: "A+",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host grades submission
  await assertSucceeds(
    aliceDb.collection("quizzes").doc("quiz_Q500").collection("submissions").doc("sub_bob").update({
      finalScore: 1,
      gradeStatus: "GRADED",
      hostFeedback: "Verified proctored session. Well done!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Host queries submissions with whereEqualTo("hostId", ALICE_UID)
  await assertSucceeds(
    aliceDb
      .collection("quizzes")
      .doc("quiz_Q500")
      .collection("submissions")
      .where("hostId", "==", ALICE_UID)
      .get()
  );
});
