const { describe, it, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const PROJECT_ID = "velvet-rules-test";
const ADMIN_EMAIL = "basantsethi46@gmail.com";
let testEnv;

function makeUser(uid, name, overrides = {}) {
  return {
    uid,
    email: `${uid}@example.com`,
    displayName: name,
    age: 26,
    pronouns: "They/Them",
    orientation: "Queer",
    lookingFor: "Dating",
    city: "New York",
    bio: "Obsidian nights & good music.",
    photoBase64: "",
    vip: false,
    verified: false,
    banned: false,
    coinsBalance: 500,
    online: true,
    incognito: false,
    hideDistance: false,
    showOnline: true,
    blockedUsers: [],
    inventory: [],
    equipped: { frame: "", vehicle: "", bubble: "bubble_obsidian" },
    createdAt: new Date(),
    updatedAt: new Date(),
    ...overrides,
  };
}

describe("Velvet Upgraded Firestore Security Rules", () => {
  before(async () => {
    const hostPort = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: hostPort[0],
        port: Number(hostPort[1]),
        rules: fs.readFileSync("firestore.rules", "utf8"),
      },
    });
  });

  beforeEach(async () => {
    await testEnv.clearFirestore();
  });

  after(async () => {
    await testEnv.cleanup();
  });

  it("denies unauthenticated access to all collections including WebRTC signals", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.doc("users/alice").get());
    await assertFails(anonDb.doc("rooms/main_lounge/signals/sig1").get());
    await assertFails(anonDb.doc("reports/r1").get());
  });

  it("enforces Vanity Mall coin purchases and equipped cosmetics while blocking self-escalation", async () => {
    const aliceDb = testEnv.authenticatedContext("alice", { email: "alice@example.com", email_verified: true }).firestore();
    await assertSucceeds(aliceDb.doc("users/alice").set(makeUser("alice", "Alice")));

    // Buy Gold Crown Ring (120 coins -> 380 left) and equip it
    await assertSucceeds(aliceDb.doc("users/alice").update({
      coinsBalance: 380,
      inventory: ["frame_gold_crown"],
      equipped: { frame: "frame_gold_crown", vehicle: "", bubble: "bubble_obsidian" },
      updatedAt: new Date(),
    }));

    // Cannot mint coins or grant self VIP/Verified/Unban
    await assertFails(aliceDb.doc("users/alice").update({ coinsBalance: 9999, updatedAt: new Date() }));
    await assertFails(aliceDb.doc("users/alice").update({ vip: true, updatedAt: new Date() }));
    await assertFails(aliceDb.doc("users/alice").update({ verified: true, updatedAt: new Date() }));
  });

  it("enforces private peer-to-peer WebRTC signaling under rooms/main_lounge/signals", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    // Alice sends SDP offer to Bob
    await assertSucceeds(aliceDb.doc("rooms/main_lounge/signals/s1").set({
      fromUid: "alice",
      toUid: "bob",
      type: "offer",
      sdp: "v=0\r\no=- 12345 2 IN IP4 127.0.0.1\r\n",
      createdAt: new Date(),
    }));

    // Bob can read and delete the signal addressed to him
    await assertSucceeds(bobDb.doc("rooms/main_lounge/signals/s1").get());
    // Eve cannot read or delete Alice->Bob signal
    await assertFails(eveDb.doc("rooms/main_lounge/signals/s1").get());
    await assertFails(eveDb.doc("rooms/main_lounge/signals/s1").delete());
    // Bob cleans up processed signal
    await assertSucceeds(bobDb.doc("rooms/main_lounge/signals/s1").delete());
  });

  it("enforces Owner Admin controls (grant coins, toggle VIP/Verified, ban user, review reports)", async () => {
    const aliceDb = testEnv.authenticatedContext("alice", { email: "alice@example.com", email_verified: true }).firestore();
    const bobDb = testEnv.authenticatedContext("bob", { email: "bob@example.com", email_verified: true }).firestore();
    const adminDb = testEnv.authenticatedContext("owner_uid", { email: ADMIN_EMAIL, email_verified: true }).firestore();

    await assertSucceeds(aliceDb.doc("users/alice").set(makeUser("alice", "Alice")));
    await assertSucceeds(bobDb.doc("users/bob").set(makeUser("bob", "Bob")));

    // Regular user cannot modify Bob's coins, VIP, or ban status
    await assertFails(aliceDb.doc("users/bob").update({ coinsBalance: 5000, updatedAt: new Date() }));
    await assertFails(aliceDb.doc("users/bob").update({ vip: true, updatedAt: new Date() }));
    await assertFails(aliceDb.doc("users/bob").update({ banned: true, updatedAt: new Date() }));

    // Admin can grant coins, toggle VIP & Verified, and ban Bob
    await assertSucceeds(adminDb.doc("users/bob").update({
      coinsBalance: 1500,
      vip: true,
      verified: true,
      banned: true,
      updatedAt: new Date(),
    }));

    // Banned user cannot unban themselves
    await assertFails(bobDb.doc("users/bob").update({ banned: false, updatedAt: new Date() }));

    // Report submitted by Alice can be listed and resolved by Admin, denied to Bob
    await assertSucceeds(aliceDb.doc("reports/rep1").set({
      reporterUid: "alice",
      targetUid: "bob",
      targetName: "Bob",
      reason: "Harassment",
      details: "Spam",
      status: "open",
      createdAt: new Date(),
    }));
    await assertFails(bobDb.doc("reports/rep1").get());
    await assertSucceeds(adminDb.collection("reports").get());
    await assertSucceeds(adminDb.doc("reports/rep1").update({ status: "resolved" }));
  });
});
