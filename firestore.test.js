const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid";
const BOB = "bob_uid";
const MALLORY = "mallory_uid";
const FAMILY_ID = "family_alpha";
const INVITE_CODE = "SORA42";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules, host: emulatorHost, port: emulatorPort },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

async function seedFamilyWithAlice() {
  const now = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("families").doc(FAMILY_ID).set({
      name: "山田家",
      inviteCode: INVITE_CODE,
      creatorUid: ALICE,
      memberUids: [ALICE],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("inviteCodes").doc(INVITE_CODE).set({
      familyId: FAMILY_ID,
      creatorUid: ALICE,
      familyName: "山田家",
      createdAt: now,
    });
    await db.collection("families").doc(FAMILY_ID).collection("members").doc(ALICE).set({
      userId: ALICE,
      displayName: "あきら",
      colorKey: "SKY",
      sharingEnabled: true,
      latitude: 35.6812,
      longitude: 139.7671,
      placeLabel: "東京駅",
      accuracyMeters: 15,
      memberUids: [ALICE],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("families").doc(FAMILY_ID).collection("events").doc("evt_1").set({
      title: "夕食",
      dateKey: "2026-12-21",
      startTime: "19:00",
      endTime: "20:00",
      allDay: false,
      location: "自宅",
      notes: "カレーを作る",
      ownerMemberUid: ALICE,
      colorKey: "SKY",
      creatorUid: ALICE,
      memberUids: [ALICE],
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users cannot read or write any collection", async () => {
  await seedFamilyWithAlice();
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("families").doc(FAMILY_ID).get());
  await assertFails(unauth.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(unauth.collection("users").doc(ALICE).get());
});

test("User profile enforces strict owner isolation and rejects ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "あきら",
      colorKey: "SKY",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE).set({
      userId: ALICE,
      displayName: "Hacker",
      colorKey: "SKY",
      isAdmin: true,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Family invite lookup allows get but blocks list", async () => {
  await seedFamilyWithAlice();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertSucceeds(bobDb.collection("inviteCodes").doc(INVITE_CODE).get());
  await assertFails(bobDb.collection("inviteCodes").get());
});

test("Outsider cannot read family events, notes, or messages", async () => {
  await seedFamilyWithAlice();
  const malloryDb = testEnv.authenticatedContext(MALLORY).firestore();
  const assert = require("node:assert/strict");
  await assertFails(malloryDb.collection("families").doc(FAMILY_ID).get());
  await assertFails(
    malloryDb.collection("families").doc(FAMILY_ID).collection("events").get()
  );
  await assertFails(
    malloryDb.collection("families").doc(FAMILY_ID).collection("events")
      .where("memberUids", "array-contains", ALICE).get()
  );
  const selfFiltered = await assertSucceeds(
    malloryDb.collection("families").doc(FAMILY_ID).collection("events")
      .where("memberUids", "array-contains", MALLORY).get()
  );
  assert.equal(selfFiltered.empty, true);
  await assertFails(
    malloryDb.collection("families").doc(FAMILY_ID).collection("events").doc("evt_1").get()
  );
});

test("Member can join family, sync memberUids, and query aligned collections", async () => {
  await seedFamilyWithAlice();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 1000);

  // Join family document
  await assertSucceeds(
    bobDb.collection("families").doc(FAMILY_ID).update({
      memberUids: [ALICE, BOB],
      updatedAt: now,
    })
  );
  // Create own member doc
  await assertSucceeds(
    bobDb.collection("families").doc(FAMILY_ID).collection("members").doc(BOB).set({
      userId: BOB,
      displayName: "みさき",
      colorKey: "CORAL",
      sharingEnabled: true,
      latitude: 35.6580,
      longitude: 139.7016,
      placeLabel: "渋谷駅",
      accuracyMeters: 20,
      memberUids: [ALICE, BOB],
      createdAt: now,
      updatedAt: now,
    })
  );
  // Sync memberUids on existing event
  await assertSucceeds(
    bobDb.collection("families").doc(FAMILY_ID).collection("events").doc("evt_1").update({
      memberUids: [ALICE, BOB],
    })
  );
  // Filtered query succeeds, unfiltered query fails
  await assertSucceeds(
    bobDb.collection("families").doc(FAMILY_ID).collection("events")
      .where("memberUids", "array-contains", BOB).get()
  );
  await assertFails(
    bobDb.collection("families").doc(FAMILY_ID).collection("events").get()
  );
});

test("Rejects future timestamps, invalid colors, and @DocumentId id key", async () => {
  await seedFamilyWithAlice();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const future = new Date(Date.now() + 120000);
  const now = new Date(Date.now() - 1000);

  await assertFails(
    aliceDb.collection("families").doc(FAMILY_ID).collection("messages").doc("msg_future").set({
      text: "Hello",
      senderUid: ALICE,
      senderName: "あきら",
      senderColorKey: "SKY",
      messageType: "TEXT",
      memberUids: [ALICE],
      createdAt: future,
    })
  );
  await assertFails(
    aliceDb.collection("families").doc(FAMILY_ID).collection("messages").doc("msg_id").set({
      id: "msg_id",
      text: "Hello",
      senderUid: ALICE,
      senderName: "あきら",
      senderColorKey: "SKY",
      messageType: "TEXT",
      memberUids: [ALICE],
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("families").doc(FAMILY_ID).collection("notes").doc("note_bad").set({
      title: "Bad color",
      noteType: "NOTE",
      body: "text",
      checklistItems: [],
      pinned: false,
      colorKey: "NEON_INVALID",
      authorUid: ALICE,
      updatedByName: "あきら",
      memberUids: [ALICE],
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Only sender can delete their own message", async () => {
  await seedFamilyWithAlice();
  const now = new Date(Date.now() - 2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("families").doc(FAMILY_ID).collection("messages").doc("m1").set({
      text: "ただいま！",
      senderUid: ALICE,
      senderName: "あきら",
      senderColorKey: "SKY",
      messageType: "TEXT",
      memberUids: [ALICE, BOB],
      createdAt: now,
    });
  });
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  await assertFails(bobDb.collection("families").doc(FAMILY_ID).collection("messages").doc("m1").delete());
  await assertSucceeds(aliceDb.collection("families").doc(FAMILY_ID).collection("messages").doc("m1").delete());
});

test("Private events and notes are strictly owner-only even within the same family", async () => {
  await seedFamilyWithAlice();
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const now = new Date(Date.now() - 2000);

  // Bob joins family first
  await assertSucceeds(
    bobDb.collection("families").doc(FAMILY_ID).update({
      memberUids: [ALICE, BOB],
      updatedAt: now,
    })
  );

  // Alice creates a private event & private note
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("privateEvents").doc("pe_1").set({
      title: "個人の病院予約",
      dateKey: "2026-12-22",
      startTime: "10:00",
      endTime: "11:00",
      allDay: false,
      location: "クリニック",
      notes: "非公開メモ",
      ownerMemberUid: ALICE,
      colorKey: "SKY",
      creatorUid: ALICE,
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).collection("privateNotes").doc("pn_1").set({
      title: "サプライズプレゼント候補",
      noteType: "NOTE",
      body: "内緒",
      checklistItems: [],
      pinned: false,
      colorKey: "ROSE",
      authorUid: ALICE,
      updatedByName: "あきら",
      visibility: "PRIVATE",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Owner can list & read
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("privateEvents").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("privateNotes").get());

  // Same-family member Bob CANNOT get, list, update, or delete Alice's private items
  await assertFails(bobDb.collection("users").doc(ALICE).collection("privateEvents").doc("pe_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("privateEvents").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("privateEvents").doc("pe_1").delete());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("privateNotes").doc("pn_1").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("privateNotes").get());
  await assertFails(bobDb.collection("users").doc(ALICE).collection("privateNotes").doc("pn_1").delete());

  // Cannot save PRIVATE item into shared family collection
  await assertFails(
    aliceDb.collection("families").doc(FAMILY_ID).collection("events").doc("bad_priv").set({
      title: "漏洩テスト",
      dateKey: "2026-12-22",
      startTime: "10:00",
      endTime: "11:00",
      allDay: false,
      location: "",
      notes: "",
      ownerMemberUid: ALICE,
      colorKey: "SKY",
      creatorUid: ALICE,
      visibility: "PRIVATE",
      memberUids: [ALICE, BOB],
      createdAt: now,
      updatedAt: now,
    })
  );
});

