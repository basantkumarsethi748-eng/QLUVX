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
const CHARLIE_UID = "charlie_789";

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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or write Qora collections", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection("publicProfiles").get());
  await assertFails(db.collection("users").doc(ALICE_UID).get());
  await assertFails(db.collection("voiceRooms").get());
  await assertFails(db.collection("chats").get());
});

test("Private user account isolates PII and enforces 18+ gate and coin rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // Under-18 rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      ageVerified18: false,
      coins: 500,
      gamesPlayed: 0,
      giftsSent: 0,
      notificationsEnabled: true,
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Valid create with 500 starter coins succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      uid: ALICE_UID,
      email: "alice@example.com",
      ageVerified18: true,
      coins: 500,
      gamesPlayed: 0,
      giftsSent: 0,
      notificationsEnabled: true,
      blockedUids: [],
      createdAt: now,
      updatedAt: now,
    })
  );

  // Cross-user read denied
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());

  // Arbitrary coin inflation denied
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 99999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Valid gift spend succeeds
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      coins: 490,
      giftsSent: 1,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Public profiles reject VIP self-escalation and allow geohash updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertFails(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      age: 25,
      pronouns: "She/Her",
      hideLocation: false,
      showOnline: true,
      online: true,
      vip: true, // forbidden self-escalation
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("publicProfiles").doc(ALICE_UID).set({
      uid: ALICE_UID,
      displayName: "Alice",
      age: 25,
      pronouns: "She/Her",
      hideLocation: false,
      showOnline: true,
      online: true,
      vip: false,
      latitude: 28.61,
      longitude: 77.21,
      geohash: "ttnfc",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Private 1-on-1 chats enforce strict participant isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const now = new Date(Date.now() - 1000);
  const chatId = `${ALICE_UID}_${BOB_UID}`;

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).set({
      participantUids: [ALICE_UID, BOB_UID],
      lastMessage: "Hi!",
      lastSenderUid: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("chats").doc(chatId).collection("messages").doc("m1").set({
      participantUids: [ALICE_UID, BOB_UID],
      senderUid: ALICE_UID,
      senderName: "Alice",
      text: "Hello!",
      type: "text",
      createdAt: now,
    })
  );

  // Outsider blocked from reading chat & messages
  await assertFails(charlieDb.collection("chats").doc(chatId).get());
  await assertFails(charlieDb.collection("chats").doc(chatId).collection("messages").doc("m1").get());
  await assertFails(aliceDb.collection("chats").get()); // unfiltered list denied
  await assertSucceeds(aliceDb.collection("chats").where("participantUids", "array-contains", ALICE_UID).get());
});
