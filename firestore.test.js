const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_mec_01";
const BOB_UID = "bob_mec_02";
const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastDate = (msAgo = 5000) => new Date(Date.now() - msAgo);
const futureDate = () => new Date(Date.now() + 60000);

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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("courses").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("exam_results").get()
  );
  await assertFails(
    unauth
      .collection("chat_messages")
      .where("campusId", "==", "mec_kochi")
      .where("channel", "==", "general")
      .get()
  );
  await assertFails(
    unauth
      .collection("study_resources")
      .where("campusId", "==", "mec_kochi")
      .get()
  );
  await assertFails(
    unauth
      .collection("announcements")
      .where("campusId", "==", "mec_kochi")
      .get()
  );
});

test("StudentProfile: owner create/update/read succeeds, cross-user & ghost fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Aadinath AP",
      rollNumber: "MDL23CS001",
      department: "CSE",
      semester: "S6",
      bio: "Systems & Android dev at MEC Kochi",
      ezygoId: "mdl23cs001",
      targetAttendance: 75,
      notificationsEnabled: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Owner read & partial update
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      semester: "S7",
      targetAttendance: 80,
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt cannot be modified
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Shadow update with ghost field rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );
});

test("CourseAttendance: owner CRUD works, attended > total and cross-user fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("courses").doc("cst301").set({
      courseCode: "CST301",
      courseName: "Formal Languages and Automata Theory",
      department: "CSE",
      semester: "S5",
      facultyName: "Dr. Meera Nair",
      attendedClasses: 18,
      totalClasses: 22,
      targetPercent: 75,
      ezygoLinked: true,
      lastSyncedLabel: "Synced today",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Unfiltered list on own subcollection succeeds
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("courses").get()
  );

  // Mark present update
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("courses").doc("cst301").update({
      attendedClasses: 19,
      totalClasses: 23,
      updatedAt: pastDate(1000),
    })
  );

  // Reject attendedClasses > totalClasses
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("courses").doc("cst301").update({
      attendedClasses: 30,
      totalClasses: 23,
      updatedAt: pastDate(1000),
    })
  );

  // Cross-user rejected
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("courses").get()
  );
});

test("ExamResult: owner CRUD works, invalid grade/future timestamp/cross-user fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(10000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("exam_results").doc("res_1").set({
      semester: "S5",
      courseCode: "CST301",
      courseName: "Formal Languages",
      credits: 4,
      grade: "S",
      gradePoint: 10.0,
      internalMarks: 48,
      externalMarks: 94,
      examSession: "Dec 2025",
      publishedStatus: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("exam_results").get()
  );

  // Future timestamp fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("exam_results").doc("res_2").set({
      semester: "S5",
      courseCode: "CST303",
      courseName: "Computer Networks",
      credits: 4,
      grade: "A+",
      gradePoint: 9.0,
      internalMarks: 45,
      externalMarks: 86,
      publishedStatus: "published",
      createdAt: futureDate(),
      updatedAt: futureDate(),
    })
  );

  // Extra @DocumentId 'id' field fails
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("exam_results").doc("res_3").set({
      id: "res_3",
      semester: "S5",
      courseCode: "CST305",
      courseName: "System Software",
      credits: 4,
      grade: "A",
      gradePoint: 8.5,
      internalMarks: 42,
      externalMarks: 80,
      publishedStatus: "published",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("exam_results").get()
  );
});

test("ChatMessage: scoped channel query succeeds, unfiltered query and spoofing fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("chat_messages").doc("msg_1").set({
      campusId: "mec_kochi",
      channel: "cse",
      senderId: ALICE_UID,
      senderName: "Aadinath AP",
      senderDept: "CSE",
      text: "Anyone has S6 Compiler Design Module 3 notes?",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed senderId fails
  await assertFails(
    bob.collection("chat_messages").doc("msg_spoof").set({
      campusId: "mec_kochi",
      channel: "cse",
      senderId: ALICE_UID,
      senderName: "Aadinath AP",
      senderDept: "CSE",
      text: "Spoofed!",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Scoped query matches rule
  await assertSucceeds(
    bob
      .collection("chat_messages")
      .where("campusId", "==", "mec_kochi")
      .where("channel", "==", "cse")
      .get()
  );

  // Unfiltered list fails
  await assertFails(bob.collection("chat_messages").get());

  // Bob cannot delete Alice's message; Alice can
  await assertFails(bob.collection("chat_messages").doc("msg_1").delete());
  await assertSucceeds(alice.collection("chat_messages").doc("msg_1").delete());
});

test("StudyResource: campus-scoped read, +1 upvote allowed, arbitrary upvote rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("study_resources").doc("note_1").set({
      campusId: "mec_kochi",
      resourceType: "note",
      title: "Compiler Design Mod 1-3 Complete Notes",
      description: "Covers lexical analysis, parsing, and syntax directed translation.",
      courseCode: "CST302",
      department: "CSE",
      semester: "S6",
      url: "https://drive.google.com/example-mec-notes",
      durationOrPages: "38 pages",
      authorId: ALICE_UID,
      authorName: "Aadinath AP",
      upvotes: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can query with campusId filter
  await assertSucceeds(
    bob.collection("study_resources").where("campusId", "==", "mec_kochi").get()
  );
  // Unfiltered list rejected
  await assertFails(bob.collection("study_resources").get());

  // Bob can upvote by +1
  await assertSucceeds(
    bob.collection("study_resources").doc("note_1").update({
      upvotes: 1,
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot jump upvotes by +10 or edit title
  await assertFails(
    bob.collection("study_resources").doc("note_1").update({
      upvotes: 11,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    bob.collection("study_resources").doc("note_1").update({
      title: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Announcement: scoped read, author edit, email spoofing rejected for admin override", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const spoofedAdmin = testEnv
    .authenticatedContext("spoof_uid", {
      email: "aadinathap@gmail.com",
      email_verified: false,
    })
    .firestore();
  const realAdmin = testEnv
    .authenticatedContext("admin_uid", {
      email: "aadinathap@gmail.com",
      email_verified: true,
    })
    .firestore();
  const ts = pastDate(5000);

  await assertSucceeds(
    alice.collection("announcements").doc("ann_1").set({
      campusId: "mec_kochi",
      title: "S6 Series Exam Timetable Published",
      body: "First series exams begin next Monday at 9:30 AM across all blocks.",
      category: "exam",
      department: "ALL",
      authorId: ALICE_UID,
      authorName: "Exam Cell MEC",
      authorRole: "Faculty Coordinator",
      pinned: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    realAdmin
      .collection("announcements")
      .where("campusId", "==", "mec_kochi")
      .get()
  );
  await assertFails(realAdmin.collection("announcements").get());

  // Unverified spoofed email cannot delete Alice's announcement
  await assertFails(
    spoofedAdmin.collection("announcements").doc("ann_1").delete()
  );
  // Verified bootstrapped admin can delete
  await assertSucceeds(
    realAdmin.collection("announcements").doc("ann_1").delete()
  );
});
