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

test("Unauthenticated user: cannot read or write any user workspace or tasks", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tasks").doc("t1").set({
      userId: ALICE_UID,
      title: "Unauthorized task",
      category: "Study",
      priority: "HIGH",
      done: false,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Owner workspace profile: valid create, partial update, and shadow-field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      email: "alice@example.com",
      roleLabel: "Student",
      darkTheme: true,
      language: "ENGLISH",
      notificationsEnabled: true,
      aiProvider: "NONE",
      selectedModelLabel: "Unconfigured (Stage 4)",
      localEndpointUrl: "",
      selectedClassLevel: 10,
      selectedSubject: "Mathematics",
      completedChapterIds: ["c10_m1"],
      selectedAspectRatio: "16:9",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      darkTheme: false,
      language: "HINGLISH",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost/shadow field
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt overwrite
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Tasks & Notes & Goals: valid Kotlin-mirrored create, update, and invalid field rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").set({
      userId: ALICE_UID,
      title: "Solve Quadratic Equations",
      category: "Study",
      priority: "HIGH",
      done: false,
      dueLabel: "Today",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_1").update({
      done: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject @DocumentId "id" key inside document body
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("tasks").doc("task_2").set({
      id: "task_2",
      userId: ALICE_UID,
      title: "Invalid ID body",
      category: "Study",
      priority: "LOW",
      done: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject goal progress out of bounds
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("goals").doc("g1").set({
      userId: ALICE_UID,
      title: "Bad progress",
      area: "Study",
      progressPercent: 150,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Conversations & Messages subcollection: owner CRUD and cross-user isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("c1").set({
      userId: ALICE_UID,
      title: "Class 10 Doubt",
      modelLabel: "Unconfigured (Stage 4)",
      languageCode: "EN",
      updatedLabel: "10:00",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("conversations").doc("c1")
      .collection("messages").doc("m1").set({
        userId: ALICE_UID,
        role: "user",
        text: "Explain Ohm's law",
        timestampLabel: "10:00",
        createdAt: ts,
      })
  );

  // Bob cannot read or write Alice's workspace, tasks, conversations, or messages
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("tasks").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("c1").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("conversations").doc("c1")
      .collection("messages").doc("m2").set({
        userId: BOB_UID,
        role: "user",
        text: "Injected message",
        createdAt: ts,
      })
  );
});

test("Scripts, Ideas, Habits, Timetable, Activities: owner queries and writes succeed", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("scripts").doc("s1").set({
      userId: ALICE_UID,
      title: "Short Script",
      format: "Short",
      hook: "Wait for this",
      body: "Body text",
      description: "Desc",
      hashtags: "#Shorts",
      updatedLabel: "10:00",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("ideas").doc("i1").set({
      userId: ALICE_UID,
      title: "Idea 1",
      format: "Short",
      plannedDay: "Mon",
      status: "Idea",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("habits").doc("h1").set({
      userId: ALICE_UID,
      title: "Daily revision",
      schedule: "Daily",
      completedToday: false,
      totalCheckIns: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("timetable").doc("tt1").set({
      userId: ALICE_UID,
      day: "Mon",
      time: "17:00 - 17:45",
      subject: "Mathematics",
      focus: "Algebra",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("activities").doc("a1").set({
      userId: ALICE_UID,
      title: "Signed in",
      detail: "Cloud workspace synced",
      section: "Profile",
      timestampLabel: "10:00",
      createdAt: ts,
    })
  );

  // List queries succeed on owner's subcollections
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("scripts").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("ideas").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("habits").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("timetable").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("activities").get());
});

test("YouTube upload history: owner create/status update succeed; invalid privacy or cross-user fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("uploads").doc("up1").set({
      userId: ALICE_UID,
      title: "My Approved Short",
      description: "Test upload",
      tags: "#Shorts",
      privacyStatus: "private",
      madeForKids: false,
      channelId: "UC123",
      channelTitle: "Alice Studio",
      videoDisplayName: "short.mp4",
      videoSizeBytes: 1024000,
      status: "UPLOADING",
      youtubeVideoId: "",
      errorMessage: "",
      approvedAtLabel: "10:15",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("uploads").doc("up1").update({
      status: "UPLOADED",
      youtubeVideoId: "dQw4w9WgXcQ",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("uploads").doc("up2").set({
      userId: ALICE_UID,
      title: "Bad Privacy",
      privacyStatus: "secret",
      madeForKids: false,
      videoDisplayName: "bad.mp4",
      videoSizeBytes: 500,
      status: "APPROVED",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("uploads").get());
});
