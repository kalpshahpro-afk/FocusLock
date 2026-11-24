const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_101";
const BOB_UID = "bob_uid_202";
const CHARLIE_UID = "charlie_uid_303";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserPayload(uid, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    displayName: "Alice",
    avatarEmoji: "🦊",
    avatarColorHex: 0xFF6366F1,
    studyingActive: false,
    activeSubjectTag: "",
    activeMode: "",
    sessionStartedEpochMs: 0,
    dailyDayKey: "2026-11-22",
    dailyMinutes: 30,
    weeklyWeekKey: "2026-W47",
    weeklyMinutes: 120,
    joinedGroupIds: [],
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validGroupPayload(ownerId, code = "A7K9PX", overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    name: "CS Finals Crew",
    inviteCode: code,
    ownerId,
    memberUids: [ownerId],
    memberCount: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validMemberPayload(uid, groupId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    groupId,
    displayName: "Alice",
    avatarEmoji: "🦊",
    avatarColorHex: 0xFF6366F1,
    studyingActive: false,
    activeSubjectTag: "",
    activeMode: "",
    sessionStartedEpochMs: 0,
    dailyDayKey: "2026-11-22",
    dailyMinutes: 30,
    weeklyWeekKey: "2026-W47",
    weeklyMinutes: 120,
    joinedAt: now,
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

// --- UNAUTHENTICATED DENIAL ---

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertFails(unauthDb.collection("invite_codes").doc("A7K9PX").get());
  await assertFails(unauthDb.collection("study_groups").where("memberUids", "array-contains", ALICE_UID).get());
});

// --- USER PROFILE SECURITY ---

test("User can create & update own profile, presence, and joinedGroupIds; cross-user & ghost fields rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Valid create
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID))
  );

  // Valid profile edit
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Chen",
      avatarEmoji: "🚀",
      avatarColorHex: 0xFF2DD4BF,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Valid live presence & stats sync
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      studyingActive: true,
      activeSubjectTag: "Coding",
      activeMode: "POMODORO",
      sessionStartedEpochMs: Date.now() - 5000,
      dailyDayKey: "2026-11-22",
      dailyMinutes: 55,
      weeklyWeekKey: "2026-W47",
      weeklyMinutes: 145,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field / shadow update
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Future Alice",
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject cross-user read & write & listing /users
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

// --- STUDY GROUP CREATION, INVITE CODE LOOKUP, JOIN & PRESENCE ---

test("Atomic group creation, invite code lookup, joining, live presence, and strict isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const groupId = "group_cs101";
  const inviteCode = "K7M9PX";

  // Seed user profiles
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(bobDb.collection("users").doc(BOB_UID).set(validUserPayload(BOB_UID, { displayName: "Bob" })));

  // Reject non-atomic orphan group creation (missing invite_code & member doc)
  await assertFails(
    aliceDb.collection("study_groups").doc(groupId).set(validGroupPayload(ALICE_UID, inviteCode))
  );

  // Atomic WriteBatch create group + invite_code + creator member + user joinedGroupIds
  const createBatch = aliceDb.batch();
  createBatch.set(aliceDb.collection("study_groups").doc(groupId), validGroupPayload(ALICE_UID, inviteCode));
  createBatch.set(aliceDb.collection("invite_codes").doc(inviteCode), {
    code: inviteCode,
    groupId,
    groupName: "CS Finals Crew",
    ownerId: ALICE_UID,
    createdAt: now,
  });
  createBatch.set(
    aliceDb.collection("study_groups").doc(groupId).collection("members").doc(ALICE_UID),
    validMemberPayload(ALICE_UID, groupId)
  );
  createBatch.update(aliceDb.collection("users").doc(ALICE_UID), {
    joinedGroupIds: [groupId],
    updatedAt: now,
  });
  await assertSucceeds(createBatch.commit());

  // Listing invite_codes is strictly forbidden (prevents scraping)
  await assertFails(bobDb.collection("invite_codes").get());

  // Direct lookup by known 6-char invite code succeeds
  await assertSucceeds(bobDb.collection("invite_codes").doc(inviteCode).get());

  // Non-member Bob cannot read group or members before joining
  await assertFails(bobDb.collection("study_groups").doc(groupId).get());
  await assertFails(bobDb.collection("study_groups").doc(groupId).collection("members").get());
  // Unfiltered study_groups list query must fail
  await assertFails(bobDb.collection("study_groups").get());

  // Bob joins atomically via WriteBatch
  const joinBatch = bobDb.batch();
  joinBatch.update(bobDb.collection("study_groups").doc(groupId), {
    memberUids: [ALICE_UID, BOB_UID],
    memberCount: 2,
    updatedAt: new Date(Date.now() - 1000),
  });
  joinBatch.set(
    bobDb.collection("study_groups").doc(groupId).collection("members").doc(BOB_UID),
    validMemberPayload(BOB_UID, groupId, { displayName: "Bob", dailyMinutes: 45, weeklyMinutes: 210 })
  );
  joinBatch.update(bobDb.collection("users").doc(BOB_UID), {
    joinedGroupIds: [groupId],
    updatedAt: new Date(Date.now() - 1000),
  });
  await assertSucceeds(joinBatch.commit());

  // Kotlin-aligned filtered query for Bob's groups succeeds
  await assertSucceeds(
    bobDb.collection("study_groups").where("memberUids", "array-contains", BOB_UID).get()
  );

  // Member Bob can list all members for Studying Now + Leaderboards
  await assertSucceeds(
    bobDb.collection("study_groups").doc(groupId).collection("members").get()
  );

  // Bob updates his own live study presence
  await assertSucceeds(
    bobDb.collection("study_groups").doc(groupId).collection("members").doc(BOB_UID).update({
      studyingActive: true,
      activeSubjectTag: "Math",
      activeMode: "CUSTOM",
      sessionStartedEpochMs: Date.now() - 3000,
      dailyDayKey: "2026-11-22",
      dailyMinutes: 75,
      weeklyWeekKey: "2026-W47",
      weeklyMinutes: 240,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob CANNOT tamper with Alice's member doc
  await assertFails(
    bobDb.collection("study_groups").doc(groupId).collection("members").doc(ALICE_UID).update({
      dailyMinutes: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Non-member Charlie cannot read group or members
  await assertFails(charlieDb.collection("study_groups").doc(groupId).get());
  await assertFails(charlieDb.collection("study_groups").doc(groupId).collection("members").get());

  // Bob leaves group atomically -> loses access immediately
  const leaveBatch = bobDb.batch();
  leaveBatch.update(bobDb.collection("study_groups").doc(groupId), {
    memberUids: [ALICE_UID],
    memberCount: 1,
    updatedAt: new Date(Date.now() - 500),
  });
  leaveBatch.delete(bobDb.collection("study_groups").doc(groupId).collection("members").doc(BOB_UID));
  leaveBatch.update(bobDb.collection("users").doc(BOB_UID), {
    joinedGroupIds: [],
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(leaveBatch.commit());

  // After leaving, Bob immediately loses read access
  await assertFails(bobDb.collection("study_groups").doc(groupId).get());
  await assertFails(bobDb.collection("study_groups").doc(groupId).collection("members").get());
});
