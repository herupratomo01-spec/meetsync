const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";
const TEAM_ID = "team_meetsync_01";
const INVITE_CODE = "MS84K2";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedTeamWithAlice() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    const ts = pastDate(10000);
    await db.collection("teams").doc(TEAM_ID).set({
      name: "Tim Desain",
      inviteCode: INVITE_CODE,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      createdAt: ts,
      updatedAt: ts,
    });
    await db.collection("team_invites").doc(INVITE_CODE).set({
      teamId: TEAM_ID,
      teamName: "Tim Desain",
      ownerId: ALICE_UID,
      createdAt: ts,
    });
    await db.collection("teams").doc(TEAM_ID).collection("members").doc(ALICE_UID).set({
      ownerUid: ALICE_UID,
      displayName: "Alice",
      role: "Team Owner",
      avatarInitials: "AL",
      tasksCompleted: 0,
      tasksPending: 0,
      efficiencyScore: 100,
      createdAt: ts,
      updatedAt: ts,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedTeamWithAlice();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("team_invites").doc(INVITE_CODE).get());
  await assertFails(unauth.collection("teams").doc(TEAM_ID).get());
  await assertFails(unauth.collection("teams").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(unauth.collection("teams").doc(TEAM_ID).collection("meetings").get());
  await assertFails(unauth.collection("teams").doc(TEAM_ID).collection("tasks").get());
});

test("User profile PII is strictly isolated to owner and blocks list", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set({
    userId: ALICE_UID,
    displayName: "Alice",
    email: "alice@example.com",
    activeTeamId: "",
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).update({
    activeTeamId: TEAM_ID,
    updatedAt: pastDate(1000),
  }));

  // Bob cannot read or update Alice's profile
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({
    displayName: "Hacked",
    updatedAt: pastDate(1000),
  }));
  // List on users is disabled
  await assertFails(alice.collection("users").get());
});

test("Atomic team creation with invite and member profile succeeds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate();
  const batch = alice.batch();

  batch.set(alice.collection("teams").doc(TEAM_ID), {
    name: "Produk Inti",
    inviteCode: INVITE_CODE,
    ownerId: ALICE_UID,
    memberUids: [ALICE_UID],
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(alice.collection("team_invites").doc(INVITE_CODE), {
    teamId: TEAM_ID,
    teamName: "Produk Inti",
    ownerId: ALICE_UID,
    createdAt: ts,
  });
  batch.set(alice.collection("teams").doc(TEAM_ID).collection("members").doc(ALICE_UID), {
    ownerUid: ALICE_UID,
    displayName: "Alice",
    role: "Team Owner",
    avatarInitials: "AL",
    tasksCompleted: 0,
    tasksPending: 0,
    efficiencyScore: 100,
    createdAt: ts,
    updatedAt: ts,
  });

  await assertSucceeds(batch.commit());

  // Exact filtered query succeeds; unfiltered query fails
  await assertSucceeds(alice.collection("teams").where("memberUids", "array-contains", ALICE_UID).get());
  await assertFails(alice.collection("teams").get());
  // Cannot enumerate team_invites
  await assertFails(alice.collection("team_invites").get());
});

test("Teammate can look up invite code, join atomically, and collaborate on shared data", async () => {
  await seedTeamWithAlice();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastDate();

  // Alice creates a meeting & task BEFORE Bob joins
  await assertSucceeds(alice.collection("teams").doc(TEAM_ID).collection("meetings").doc("m_1").set({
    title: "Sprint Planning",
    description: "Discuss Q1 goals",
    dateMillis: Date.now(),
    startTime: "09:00",
    endTime: "10:00",
    location: "Google Meet",
    category: "Sprint",
    priority: "HIGH",
    attendeeNames: "Alice",
    syncedToGoogleCalendar: false,
    googleCalendarEventId: "",
    completed: false,
    notificationSet: true,
    createdByUid: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  await assertSucceeds(alice.collection("teams").doc(TEAM_ID).collection("tasks").doc("t_1").set({
    title: "Design Dashboard",
    description: "Create Material 3 layout",
    assigneeName: "Alice",
    assigneeRole: "Team Owner",
    status: "TODO",
    progressPercentage: 0,
    dueDateMillis: Date.now() + 86400000,
    priority: "HIGH",
    sharedWithTeam: true,
    lastUpdatedMillis: Date.now(),
    createdByUid: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Non-member Charlie cannot read team data
  await assertFails(charlie.collection("teams").doc(TEAM_ID).get());
  await assertFails(charlie.collection("teams").doc(TEAM_ID).collection("meetings").get());
  await assertFails(charlie.collection("teams").doc(TEAM_ID).collection("tasks").get());

  // Bob looks up invite code and joins atomically
  await assertSucceeds(bob.collection("team_invites").doc(INVITE_CODE).get());
  const joinBatch = bob.batch();
  joinBatch.update(bob.collection("teams").doc(TEAM_ID), {
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: pastDate(1000),
  });
  joinBatch.set(bob.collection("teams").doc(TEAM_ID).collection("members").doc(BOB_UID), {
    ownerUid: BOB_UID,
    displayName: "Bob",
    role: "Team Member",
    avatarInitials: "BO",
    tasksCompleted: 0,
    tasksPending: 0,
    efficiencyScore: 100,
    createdAt: pastDate(1000),
    updatedAt: pastDate(1000),
  });
  await assertSucceeds(joinBatch.commit());

  // Bob immediately sees Alice's existing meeting & task!
  await assertSucceeds(bob.collection("teams").doc(TEAM_ID).collection("meetings").get());
  await assertSucceeds(bob.collection("teams").doc(TEAM_ID).collection("tasks").get());

  // Bob updates task progress in real time
  await assertSucceeds(bob.collection("teams").doc(TEAM_ID).collection("tasks").doc("t_1").update({
    status: "IN_PROGRESS",
    progressPercentage: 50,
    lastUpdatedMillis: Date.now(),
    updatedAt: pastDate(500),
  }));

  // Bob cannot delete Alice's task (only creator or owner can delete)
  await assertFails(bob.collection("teams").doc(TEAM_ID).collection("tasks").doc("t_1").delete());

  // Bob creates a notification & marks it read
  await assertSucceeds(bob.collection("teams").doc(TEAM_ID).collection("notifications").doc("n_1").set({
    title: "Update Tugas",
    message: "Bob memperbarui Design Dashboard ke 50%",
    timestampMillis: Date.now(),
    type: "TASK_UPDATE",
    read: false,
    createdByUid: BOB_UID,
    createdAt: pastDate(500),
    updatedAt: pastDate(500),
  }));
  await assertSucceeds(alice.collection("teams").doc(TEAM_ID).collection("notifications").doc("n_1").update({
    read: true,
    updatedAt: pastDate(200),
  }));
});

test("Validation rejects ghost fields, future timestamps, and out-of-range progress", async () => {
  await seedTeamWithAlice();
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastDate();

  // Ghost field / @DocumentId `id` rejected
  await assertFails(alice.collection("teams").doc(TEAM_ID).collection("tasks").doc("t_bad").set({
    id: "t_bad",
    title: "Bad Task",
    description: "",
    assigneeName: "Alice",
    assigneeRole: "Owner",
    status: "TODO",
    progressPercentage: 0,
    dueDateMillis: Date.now(),
    priority: "HIGH",
    sharedWithTeam: true,
    lastUpdatedMillis: Date.now(),
    createdByUid: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Progress > 100 rejected
  await assertFails(alice.collection("teams").doc(TEAM_ID).collection("tasks").doc("t_bad2").set({
    title: "Bad Progress",
    description: "",
    assigneeName: "Alice",
    assigneeRole: "Owner",
    status: "TODO",
    progressPercentage: 150,
    dueDateMillis: Date.now(),
    priority: "HIGH",
    sharedWithTeam: true,
    lastUpdatedMillis: Date.now(),
    createdByUid: ALICE_UID,
    createdAt: ts,
    updatedAt: ts,
  }));

  // Future timestamp rejected
  await assertFails(alice.collection("teams").doc(TEAM_ID).collection("tasks").doc("t_bad3").set({
    title: "Future Task",
    description: "",
    assigneeName: "Alice",
    assigneeRole: "Owner",
    status: "TODO",
    progressPercentage: 10,
    dueDateMillis: Date.now(),
    priority: "HIGH",
    sharedWithTeam: true,
    lastUpdatedMillis: Date.now(),
    createdByUid: ALICE_UID,
    createdAt: new Date(Date.now() + 60000),
    updatedAt: new Date(Date.now() + 60000),
  }));
});

test("Non-owner member can leave team and immediately loses access", async () => {
  await seedTeamWithAlice();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastDate(1000);

  const joinBatch = bob.batch();
  joinBatch.update(bob.collection("teams").doc(TEAM_ID), {
    memberUids: [ALICE_UID, BOB_UID],
    updatedAt: ts,
  });
  joinBatch.set(bob.collection("teams").doc(TEAM_ID).collection("members").doc(BOB_UID), {
    ownerUid: BOB_UID,
    displayName: "Bob",
    role: "Team Member",
    avatarInitials: "BO",
    tasksCompleted: 0,
    tasksPending: 0,
    efficiencyScore: 100,
    createdAt: ts,
    updatedAt: ts,
  });
  await assertSucceeds(joinBatch.commit());

  // Bob leaves team
  const leaveBatch = bob.batch();
  leaveBatch.delete(bob.collection("teams").doc(TEAM_ID).collection("members").doc(BOB_UID));
  leaveBatch.update(bob.collection("teams").doc(TEAM_ID), {
    memberUids: [ALICE_UID],
    updatedAt: pastDate(200),
  });
  await assertSucceeds(leaveBatch.commit());

  // Bob immediately loses access
  await assertFails(bob.collection("teams").doc(TEAM_ID).get());
  await assertFails(bob.collection("teams").doc(TEAM_ID).collection("tasks").get());
});
