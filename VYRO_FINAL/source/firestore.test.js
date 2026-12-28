const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE = "alice_uid_01";
const BOB = "bob_uid_02";
const EVE = "eve_uid_03";
const OWNER_UID = "owner_uid_01";
const SPOOF_UID = "spoof_uid_02";
const OWNER_EMAIL = "magdyelhajj@gmail.com";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = (offsetMs = 2000) => new Date(Date.now() - offsetMs);

function makeUserAccount(uid, username, email, overrides = {}) {
  const now = pastTs();
  return {
    userId: uid,
    email,
    displayName: username,
    username,
    bio: "Hello on VYRO",
    avatarColor: "#009E66",
    role: "USER",
    verified: false,
    accountStatus: "ACTIVE",
    termsAccepted: true,
    termsAcceptedAt: now,
    friendRequestPrivacy: "EVERYONE",
    onlineVisibility: "EVERYONE",
    appLanguage: "ar",
    themeMode: "LIGHT",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makePublicProfile(uid, username, privacy = "EVERYONE", overrides = {}) {
  const now = pastTs();
  return {
    uid,
    username,
    displayName: username,
    bio: "Hello on VYRO",
    avatarColor: "#009E66",
    verified: false,
    friendRequestPrivacy: privacy,
    online: true,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeUsernameDoc(uid, username, privacy = "EVERYONE", overrides = {}) {
  const now = pastTs();
  return {
    uid,
    username,
    displayName: username,
    bio: "Hello on VYRO",
    avatarColor: "#009E66",
    verified: false,
    friendRequestPrivacy: privacy,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function sortedConvId(a, b) {
  return [a, b].sort().join("_");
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE).get());
  await assertFails(unauth.collection("usernames").doc("alice").get());
  await assertFails(unauth.collection("public_profiles").doc(ALICE).get());
  await assertFails(unauth.collection("system_roles").doc(ALICE).get());
  await assertFails(
    unauth.collection("usernames").doc("alice").set(makeUsernameDoc(ALICE, "alice"))
  );
  await assertFails(unauth.collection("friend_requests").get());
  await assertFails(unauth.collection("conversations").get());
});

test("Account PII isolation and unique username reservation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set(makeUserAccount(ALICE, "alice_01", "alice@example.com"))
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice_01"))
  );
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_01").set(makeUsernameDoc(ALICE, "alice_01"))
  );

  // Bob cannot read Alice's private account containing email PII
  await assertFails(bobDb.collection("users").doc(ALICE).get());
  // Bob CAN look up Alice via exact @username without PII
  await assertSucceeds(bobDb.collection("usernames").doc("alice_01").get());
  // Bob cannot overwrite Alice's unique username
  await assertFails(
    bobDb.collection("usernames").doc("alice_01").set(makeUsernameDoc(BOB, "alice_01"))
  );
  // Shadow field injection rejected on user account
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ isAdmin: true, updatedAt: pastTs(500) })
  );
  // Immutable email mutation rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ email: "hijack@evil.com", updatedAt: pastTs(500) })
  );
  // Discoverable query succeeds; unfiltered query fails
  await assertSucceeds(
    bobDb.collection("usernames").where("friendRequestPrivacy", "==", "EVERYONE").get()
  );
  await assertFails(bobDb.collection("usernames").get());
});

test("Phase 2: Atomic username change, photoDataUrl bounds, and terms enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  // Reject account creation if termsAccepted == false
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .set(makeUserAccount(ALICE, "alice_01", "alice@example.com", { termsAccepted: false }))
  );

  // Valid photoDataUrl accepted (small Base64 JPEG placeholder)
  const smallPhoto = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQEASABIAAD/";
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .set(makeUserAccount(ALICE, "alice_01", "alice@example.com", { photoDataUrl: smallPhoto }))
  );
  await assertSucceeds(
    aliceDb
      .collection("public_profiles")
      .doc(ALICE)
      .set(makePublicProfile(ALICE, "alice_01", "EVERYONE", { photoDataUrl: smallPhoto }))
  );
  await assertSucceeds(
    aliceDb
      .collection("usernames")
      .doc("alice_01")
      .set(makeUsernameDoc(ALICE, "alice_01", "EVERYONE", { photoDataUrl: smallPhoto }))
  );

  // Oversized photoDataUrl (> 60000 chars) rejected
  const oversizedPhoto = "data:image/jpeg;base64," + "A".repeat(60005);
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .update({ photoDataUrl: oversizedPhoto, updatedAt: pastTs(500) })
  );

  // Bob registers bob_02
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).set(makeUserAccount(BOB, "bob_02", "bob@example.com"))
  );
  await assertSucceeds(
    bobDb.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob_02"))
  );
  await assertSucceeds(
    bobDb.collection("usernames").doc("bob_02").set(makeUsernameDoc(BOB, "bob_02"))
  );

  // Alice cannot steal Bob's existing @bob_02 username
  await assertFails(
    aliceDb.collection("usernames").doc("bob_02").set(makeUsernameDoc(ALICE, "bob_02"))
  );

  // Alice atomically changes @alice_01 -> @alice_new
  const changeTime = pastTs(300);
  const batch = aliceDb.batch();
  batch.set(
    aliceDb.collection("usernames").doc("alice_new"),
    makeUsernameDoc(ALICE, "alice_new", "EVERYONE", { photoDataUrl: smallPhoto, createdAt: changeTime, updatedAt: changeTime })
  );
  batch.delete(aliceDb.collection("usernames").doc("alice_01"));
  batch.update(aliceDb.collection("users").doc(ALICE), {
    username: "alice_new",
    usernameChangedAt: changeTime,
    updatedAt: changeTime,
  });
  batch.update(aliceDb.collection("public_profiles").doc(ALICE), {
    username: "alice_new",
    updatedAt: changeTime,
  });
  await assertSucceeds(batch.commit());

  // Old username released & new username points to Alice
  const oldSnap = await aliceDb.collection("usernames").doc("alice_01").get();
  if (oldSnap.exists) throw new Error("Old username should have been deleted");
  const newSnap = await bobDb.collection("usernames").doc("alice_new").get();
  if (!newSnap.exists || newSnap.data().uid !== ALICE) {
    throw new Error("New username should exist and belong to Alice");
  }
});

test("Phase 2: Normal users cannot escalate role, verified badge, or accountStatus", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();

  // Normal user cannot create role: OWNER
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .set(makeUserAccount(ALICE, "alice_01", "alice@example.com", { role: "OWNER" }))
  );
  // Normal user cannot create verified: true
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .set(makeUserAccount(ALICE, "alice_01", "alice@example.com", { verified: true }))
  );
  // Normal user cannot create accountStatus: DISABLED
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE)
      .set(makeUserAccount(ALICE, "alice_01", "alice@example.com", { accountStatus: "DISABLED" }))
  );
  // Normal user cannot create system_roles doc
  await assertFails(
    aliceDb.collection("system_roles").doc(ALICE).set({
      uid: ALICE,
      role: "OWNER",
      email: OWNER_EMAIL,
      createdAt: pastTs(),
    })
  );

  // Create valid normal account
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set(makeUserAccount(ALICE, "alice_01", "alice@example.com"))
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice_01"))
  );
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_01").set(makeUsernameDoc(ALICE, "alice_01"))
  );

  // Normal user cannot self-verify or self-promote on update
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ role: "OWNER", updatedAt: pastTs(400) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ verified: true, updatedAt: pastTs(400) })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE).update({ accountStatus: "DISABLED", updatedAt: pastTs(400) })
  );
  await assertFails(
    aliceDb.collection("public_profiles").doc(ALICE).update({ verified: true, updatedAt: pastTs(400) })
  );
  await assertFails(
    aliceDb.collection("usernames").doc("alice_01").update({ verified: true, updatedAt: pastTs(400) })
  );
});

test("Phase 2: OWNER email-spoofing protection (unverified denied vs verified allowed)", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE).set(makeUserAccount(ALICE, "alice_01", "alice@example.com"))
  );
  await assertSucceeds(
    aliceDb.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice_01"))
  );
  await assertSucceeds(
    aliceDb.collection("usernames").doc("alice_01").set(makeUsernameDoc(ALICE, "alice_01"))
  );

  // Spoofed owner with email_verified: false MUST be blocked everywhere
  const spoofDb = testEnv
    .authenticatedContext(SPOOF_UID, { email: OWNER_EMAIL, email_verified: false })
    .firestore();

  await assertFails(
    spoofDb
      .collection("users")
      .doc(SPOOF_UID)
      .set(makeUserAccount(SPOOF_UID, "spoof_01", OWNER_EMAIL, { role: "OWNER" }))
  );
  await assertFails(
    spoofDb.collection("system_roles").doc(SPOOF_UID).set({
      uid: SPOOF_UID,
      role: "OWNER",
      email: OWNER_EMAIL,
      createdAt: pastTs(),
    })
  );
  await assertFails(spoofDb.collection("users").doc(ALICE).get());
  await assertFails(
    spoofDb.collection("users").doc(ALICE).update({ verified: true, updatedAt: pastTs(300) })
  );

  // Server-verified owner with email_verified: true succeeds
  const ownerDb = testEnv
    .authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true })
    .firestore();

  await assertSucceeds(
    ownerDb
      .collection("users")
      .doc(OWNER_UID)
      .set(makeUserAccount(OWNER_UID, "vyro_owner", OWNER_EMAIL, { role: "OWNER" }))
  );
  await assertSucceeds(
    ownerDb.collection("system_roles").doc(OWNER_UID).set({
      uid: OWNER_UID,
      role: "OWNER",
      email: OWNER_EMAIL,
      createdAt: pastTs(),
    })
  );
  // Phase 8 reserved OWNER hook works only for server-verified OWNER
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE).update({ verified: true, updatedAt: pastTs(200) })
  );
  await assertSucceeds(
    ownerDb.collection("users").doc(ALICE).update({ accountStatus: "DISABLED", updatedAt: pastTs(100) })
  );
  await assertSucceeds(
    ownerDb.collection("public_profiles").doc(ALICE).update({ verified: true, updatedAt: pastTs(100) })
  );
  await assertSucceeds(
    ownerDb.collection("usernames").doc("alice_01").update({ verified: true, updatedAt: pastTs(100) })
  );
});

test("Full two-account friendship flow, privacy enforcement, and messaging", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice", "EVERYONE"));
    await db.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob", "EVERYONE"));
    await db.collection("public_profiles").doc(EVE).set(makePublicProfile(EVE, "eve", "NO_ONE"));
  });

  const now = pastTs();
  // Alice cannot send friend request to Eve whose privacy is NO_ONE
  await assertFails(
    aliceDb.collection("friend_requests").doc(`${ALICE}_${EVE}`).set({
      fromUid: ALICE,
      toUid: EVE,
      fromUsername: "alice",
      fromDisplayName: "Alice",
      fromAvatarColor: "#009E66",
      toUsername: "eve",
      toDisplayName: "Eve",
      toAvatarColor: "#0EA5A0",
      participants: [ALICE, EVE],
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Alice sends valid friend request to Bob
  await assertSucceeds(
    aliceDb.collection("friend_requests").doc(`${ALICE}_${BOB}`).set({
      fromUid: ALICE,
      toUid: BOB,
      fromUsername: "alice",
      fromDisplayName: "Alice",
      fromAvatarColor: "#009E66",
      toUsername: "bob",
      toDisplayName: "Bob",
      toAvatarColor: "#0EA5A0",
      participants: [ALICE, BOB],
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Eve cannot read Alice->Bob friend request
  await assertFails(eveDb.collection("friend_requests").doc(`${ALICE}_${BOB}`).get());
  // Unfiltered list on friend_requests fails
  await assertFails(eveDb.collection("friend_requests").get());
  // Filtered participant list succeeds for Bob
  await assertSucceeds(
    bobDb.collection("friend_requests").where("participants", "array-contains", BOB).get()
  );

  // Sender Alice cannot self-accept her own request
  await assertFails(
    aliceDb.collection("friend_requests").doc(`${ALICE}_${BOB}`).update({
      status: "ACCEPTED",
      updatedAt: pastTs(500),
    })
  );

  // Bob atomically accepts friend request + creates both friends + conversation
  const convId = sortedConvId(ALICE, BOB);
  const acceptTime = pastTs(500);
  const batch = bobDb.batch();
  batch.update(bobDb.collection("friend_requests").doc(`${ALICE}_${BOB}`), {
    status: "ACCEPTED",
    updatedAt: acceptTime,
  });
  batch.set(bobDb.collection("users").doc(BOB).collection("friends").doc(ALICE), {
    friendUid: ALICE,
    username: "alice",
    displayName: "Alice",
    bio: "Hello",
    avatarColor: "#009E66",
    conversationId: convId,
    createdAt: acceptTime,
    updatedAt: acceptTime,
  });
  batch.set(bobDb.collection("users").doc(ALICE).collection("friends").doc(BOB), {
    friendUid: BOB,
    username: "bob",
    displayName: "Bob",
    bio: "Hello",
    avatarColor: "#0EA5A0",
    conversationId: convId,
    createdAt: acceptTime,
    updatedAt: acceptTime,
  });
  batch.set(bobDb.collection("conversations").doc(convId), {
    participantUids: [ALICE, BOB],
    participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
    participantUsernames: { [ALICE]: "alice", [BOB]: "bob" },
    participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
    lastMessageText: "",
    lastMessageType: "TEXT",
    lastMessageSenderUid: "",
    lastMessageAt: acceptTime,
    unreadCounts: { [ALICE]: 0, [BOB]: 0 },
    createdAt: acceptTime,
    updatedAt: acceptTime,
  });
  await assertSucceeds(batch.commit());

  // Both Alice and Bob see each other in friends list
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).collection("friends").get());
  await assertSucceeds(bobDb.collection("users").doc(BOB).collection("friends").get());

  // Alice sends a message in the conversation; Eve cannot read or inject messages
  const msgTime = pastTs(300);
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").set({
      senderUid: ALICE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "أهلاً بوب!",
      read: false,
      createdAt: msgTime,
    })
  );
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").get()
  );
  await assertSucceeds(
    bobDb
      .collection("conversations")
      .doc(convId)
      .collection("messages")
      .where("participantUids", "array-contains", BOB)
      .get()
  );
  // Bob marks message read
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_1").update({
      read: true,
    })
  );
});

test("Blocking prevents new friend requests and keeps block list private", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice", "EVERYONE"));
    await db.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob", "EVERYONE"));
  });

  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("blocked").doc(ALICE).set({
      blockedUid: ALICE,
      username: "alice",
      displayName: "Alice",
      avatarColor: "#009E66",
      createdAt: pastTs(),
    })
  );

  // Alice cannot inspect Bob's block list
  await assertFails(aliceDb.collection("users").doc(BOB).collection("blocked").get());

  // Blocked Alice cannot send a friend request to Bob
  const now = pastTs();
  await assertFails(
    aliceDb.collection("friend_requests").doc(`${ALICE}_${BOB}`).set({
      fromUid: ALICE,
      toUid: BOB,
      fromUsername: "alice",
      fromDisplayName: "Alice",
      fromAvatarColor: "#009E66",
      toUsername: "bob",
      toDisplayName: "Bob",
      toAvatarColor: "#0EA5A0",
      participants: [ALICE, BOB],
      status: "PENDING",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Future timestamp tampering and @DocumentId id field injection are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const future = new Date(Date.now() + 60000);
  await assertFails(
    aliceDb.collection("usernames").doc("alice_future").set({
      ...makeUsernameDoc(ALICE, "alice_future"),
      createdAt: future,
      updatedAt: future,
    })
  );
  await assertFails(
    aliceDb.collection("usernames").doc("alice_with_id").set({
      id: "alice_with_id",
      ...makeUsernameDoc(ALICE, "alice_with_id"),
    })
  );
});

test("Phase 3: Friend request notifications, canonical dedup, reject, cancel & anti-spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice", "EVERYONE"));
    await db.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob", "EVERYONE"));
    await db.collection("public_profiles").doc(EVE).set(makePublicProfile(EVE, "eve", "EVERYONE"));
  });

  const now = pastTs();
  const reqId = `${ALICE}_${BOB}`;

  // Spoofed notification without matching friend request is rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`fr_in_${reqId}`).set({
      type: "FRIEND_REQUEST",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: reqId,
      read: false,
      createdAt: now,
    })
  );

  // Alice atomically creates friend request + canonical FRIEND_REQUEST notification
  const sendBatch = aliceDb.batch();
  sendBatch.set(aliceDb.collection("friend_requests").doc(reqId), {
    fromUid: ALICE,
    toUid: BOB,
    fromUsername: "alice",
    fromDisplayName: "Alice",
    fromAvatarColor: "#009E66",
    toUsername: "bob",
    toDisplayName: "Bob",
    toAvatarColor: "#0EA5A0",
    participants: [ALICE, BOB],
    status: "PENDING",
    createdAt: now,
    updatedAt: now,
  });
  sendBatch.set(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`fr_in_${reqId}`),
    {
      type: "FRIEND_REQUEST",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: reqId,
      read: false,
      createdAt: now,
    }
  );
  await assertSucceeds(sendBatch.commit());

  // Duplicate notification overwrite by sender rejected
  await assertFails(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`fr_in_${reqId}`).set({
      type: "FRIEND_REQUEST",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: reqId,
      read: false,
      createdAt: pastTs(300),
    })
  );

  // Eve cannot read Bob's notifications or reject Alice->Bob request
  await assertFails(eveDb.collection("users").doc(BOB).collection("notifications").get());
  await assertFails(
    eveDb.collection("friend_requests").doc(reqId).update({
      status: "REJECTED",
      updatedAt: pastTs(300),
    })
  );

  // Bob reads his notification and marks it read
  await assertSucceeds(bobDb.collection("users").doc(BOB).collection("notifications").get());
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("notifications").doc(`fr_in_${reqId}`).update({
      read: true,
    })
  );

  // Bob rejects request + creates canonical FRIEND_REJECTED notification for Alice
  const rejTime = pastTs(200);
  const rejBatch = bobDb.batch();
  rejBatch.update(bobDb.collection("friend_requests").doc(reqId), {
    status: "REJECTED",
    updatedAt: rejTime,
  });
  rejBatch.set(
    bobDb.collection("users").doc(ALICE).collection("notifications").doc(`fr_rej_${reqId}`),
    {
      type: "FRIEND_REJECTED",
      actorUid: BOB,
      actorUsername: "bob",
      actorDisplayName: "Bob",
      actorAvatarColor: "#0EA5A0",
      requestId: reqId,
      read: false,
      createdAt: rejTime,
    }
  );
  await assertSucceeds(rejBatch.commit());

  // Cancel (delete) request works for sender
  await assertSucceeds(aliceDb.collection("friend_requests").doc(reqId).delete());
});

test("Phase 3: Remove friend preserves conversation; block enforces message block server-side", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const convId = sortedConvId(ALICE, BOB);
  const now = pastTs();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice", "EVERYONE"));
    await db.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob", "EVERYONE"));
    await db.collection("users").doc(ALICE).collection("friends").doc(BOB).set({
      friendUid: BOB,
      username: "bob",
      displayName: "Bob",
      bio: "Hi",
      avatarColor: "#0EA5A0",
      conversationId: convId,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("users").doc(BOB).collection("friends").doc(ALICE).set({
      friendUid: ALICE,
      username: "alice",
      displayName: "Alice",
      bio: "Hi",
      avatarColor: "#009E66",
      conversationId: convId,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice", [BOB]: "bob" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "Hello",
      lastMessageType: "TEXT",
      lastMessageSenderUid: ALICE,
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
  });

  // Remove friend atomically deletes both friend docs
  const rmBatch = aliceDb.batch();
  rmBatch.delete(aliceDb.collection("users").doc(ALICE).collection("friends").doc(BOB));
  rmBatch.delete(aliceDb.collection("users").doc(BOB).collection("friends").doc(ALICE));
  await assertSucceeds(rmBatch.commit());

  // Existing conversation is NOT deleted
  const convSnap = await aliceDb.collection("conversations").doc(convId).get();
  if (!convSnap.exists) throw new Error("Conversation must remain intact after removing friend");

  // Bob blocks Alice
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("blocked").doc(ALICE).set({
      blockedUid: ALICE,
      username: "alice",
      displayName: "Alice",
      avatarColor: "#009E66",
      createdAt: pastTs(500),
    })
  );

  // Blocked Alice CANNOT send a message to Bob server-side
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_blocked").set({
      senderUid: ALICE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Blocked message",
      read: false,
      createdAt: pastTs(200),
    })
  );

  // Blocker Bob also cannot send messages while block is active
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_blocked_2").set({
      senderUid: BOB,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Blocked message 2",
      read: false,
      createdAt: pastTs(200),
    })
  );

  // Bob unblocks Alice -> messaging allowed again
  await assertSucceeds(bobDb.collection("users").doc(BOB).collection("blocked").doc(ALICE).delete());
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_after_unblock").set({
      senderUid: ALICE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Unblocked message",
      read: false,
      createdAt: pastTs(100),
    })
  );
});

async function seedFriendshipAndConversation(convId) {
  const now = pastTs(2000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice", "EVERYONE"));
    await db.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob", "EVERYONE"));
    await db.collection("public_profiles").doc(EVE).set(makePublicProfile(EVE, "eve", "EVERYONE"));
    await db.collection("users").doc(ALICE).collection("friends").doc(BOB).set({
      friendUid: BOB, username: "bob", displayName: "Bob", bio: "Hi",
      avatarColor: "#0EA5A0", conversationId: convId, createdAt: now, updatedAt: now,
    });
    await db.collection("users").doc(BOB).collection("friends").doc(ALICE).set({
      friendUid: ALICE, username: "alice", displayName: "Alice", bio: "Hi",
      avatarColor: "#009E66", conversationId: convId, createdAt: now, updatedAt: now,
    });
    await db.collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice", [BOB]: "bob" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Phase 4: Arabic/English/emoji messaging, sender spoofing denied, reply, delivered/read receipt recipient-only", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  const t1 = pastTs(1000);
  // Sender spoofing: Alice tries to send as Bob -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("spoof_msg").set({
      senderUid: BOB,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Spoofed!",
      delivered: false,
      read: false,
      createdAt: t1,
    })
  );

  // Alice cannot forge initial read=true or delivered=true on creation -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("forge_read").set({
      senderUid: ALICE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Already read?",
      delivered: true,
      read: true,
      createdAt: t1,
    })
  );

  // Alice sends Arabic + emoji message
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_ar_1").set({
      senderUid: ALICE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "مرحباً بوب 👋 كيف حالك؟",
      delivered: false,
      read: false,
      edited: false,
      deletedForEveryone: false,
      pinned: false,
      forwarded: false,
      createdAt: t1,
    })
  );

  // Sender Alice CANNOT self-mark her own message as delivered or read -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_ar_1").update({
      delivered: true,
      deliveredAt: pastTs(700),
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_ar_1").update({
      read: true,
      readAt: pastTs(600),
    })
  );

  // Recipient Bob marks delivered then read -> ALLOWED
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_ar_1").update({
      delivered: true,
      deliveredAt: pastTs(700),
    })
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_ar_1").update({
      read: true,
      readAt: pastTs(600),
    })
  );

  // Bob replies in English using replyTo fields
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("m_en_2").set({
      senderUid: BOB,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Hey Alice! Doing great 🚀",
      delivered: false,
      read: false,
      replyToMessageId: "m_ar_1",
      replyToSenderUid: ALICE,
      replyToText: "مرحباً بوب 👋 كيف حالك؟",
      createdAt: pastTs(400),
    })
  );

  // Alice lists messages ordered by createdAt desc (no composite index needed!)
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("messages").orderBy("createdAt", "desc").limit(30).get()
  );

  // Stranger Eve CANNOT read, list, or send into Alice-Bob conversation
  await assertFails(eveDb.collection("conversations").doc(convId).get());
  await assertFails(eveDb.collection("conversations").doc(convId).collection("messages").get());
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("messages").doc("m_eve").set({
      senderUid: EVE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Intruder!",
      read: false,
      createdAt: pastTs(200),
    })
  );
});

test("Phase 4: Edit (author-only), Delete-for-me/everyone, Pin, and per-user Reactions isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  const msgRefAlice = aliceDb.collection("conversations").doc(convId).collection("messages").doc("m_edit");
  const msgRefBob = bobDb.collection("conversations").doc(convId).collection("messages").doc("m_edit");
  await assertSucceeds(msgRefAlice.set({
    senderUid: ALICE,
    participantUids: [ALICE, BOB],
    type: "TEXT",
    text: "Original text",
    delivered: false,
    read: false,
    edited: false,
    deletedForEveryone: false,
    pinned: false,
    createdAt: pastTs(1000),
  }));

  // Bob CANNOT edit Alice's message -> DENIED
  await assertFails(msgRefBob.update({ text: "Hacked!", edited: true, editedAt: pastTs(500) }));

  // Alice edits her own message -> ALLOWED
  await assertSucceeds(msgRefAlice.update({ text: "Updated text ✨", edited: true, editedAt: pastTs(500) }));

  // Bob reacts with ❤️; Alice reacts with 👍 (per-user isolation)
  await assertSucceeds(msgRefBob.update({ [`reactions.${BOB}`]: "❤️" }));
  await assertSucceeds(msgRefAlice.update({ [`reactions.${ALICE}`]: "👍" }));

  // Alice CANNOT overwrite or remove Bob's reaction -> DENIED
  await assertFails(msgRefAlice.update({ [`reactions.${BOB}`]: "😡" }));

  // Pin message works for participant
  await assertSucceeds(msgRefBob.update({ pinned: true }));

  // Delete-for-me: Bob can ONLY add his own UID
  await assertFails(msgRefBob.update({ deletedForUids: [ALICE] }));
  await assertSucceeds(msgRefBob.update({ deletedForUids: [BOB] }));

  // Delete-for-everyone: Bob CANNOT delete Alice's message for everyone -> DENIED
  await assertFails(msgRefBob.update({ text: "", deletedForEveryone: true, deletedAt: pastTs(200) }));
  // Alice MUST wipe text when deleting for everyone
  await assertFails(msgRefAlice.update({ deletedForEveryone: true, deletedAt: pastTs(200) }));
  await assertSucceeds(msgRefAlice.update({ text: "", deletedForEveryone: true, deletedAt: pastTs(200), pinned: false }));
});

test("Phase 4: Per-user conversation pin/archive/mute/clear/typing isolation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  const now = pastTs(300);
  // Alice pins, archives, mutes, clears, and types under her own key -> ALLOWED
  await assertSucceeds(aliceDb.collection("conversations").doc(convId).update({
    [`pinnedBy.${ALICE}`]: true,
    [`archivedBy.${ALICE}`]: false,
    [`mutedBy.${ALICE}`]: true,
    [`clearedAt.${ALICE}`]: now,
    [`typingBy.${ALICE}`]: now,
    updatedAt: now,
  }));

  // Alice CANNOT spoof Bob's mute/pin/typing/clear flags -> DENIED
  await assertFails(aliceDb.collection("conversations").doc(convId).update({
    [`mutedBy.${BOB}`]: true,
    updatedAt: pastTs(200),
  }));
  await assertFails(aliceDb.collection("conversations").doc(convId).update({
    [`typingBy.${BOB}`]: pastTs(200),
    updatedAt: pastTs(200),
  }));

  // Bob can independently set his own flag
  await assertSucceeds(bobDb.collection("conversations").doc(convId).update({
    [`mutedBy.${BOB}`]: false,
    updatedAt: pastTs(100),
  }));
});

test("Phase 4: NEW_MESSAGE notification canonical dedup, anti-spoofing, and block enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  const now = pastTs(400);
  const msgId = "m_notif_1";

  // Spoofed NEW_MESSAGE notification without matching message -> DENIED
  await assertFails(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`msg_${msgId}`).set({
      type: "NEW_MESSAGE",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: msgId,
      conversationId: convId,
      preview: "Fake!",
      read: false,
      createdAt: now,
    })
  );

  // Atomic message + canonical NEW_MESSAGE notification -> ALLOWED
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("conversations").doc(convId).collection("messages").doc(msgId), {
    senderUid: ALICE,
    participantUids: [ALICE, BOB],
    type: "TEXT",
    text: "Hello Bob!",
    delivered: false,
    read: false,
    createdAt: now,
  });
  batch.set(aliceDb.collection("users").doc(BOB).collection("notifications").doc(`msg_${msgId}`), {
    type: "NEW_MESSAGE",
    actorUid: ALICE,
    actorUsername: "alice",
    actorDisplayName: "Alice",
    actorAvatarColor: "#009E66",
    requestId: msgId,
    conversationId: convId,
    preview: "Hello Bob!",
    read: false,
    createdAt: now,
  });
  await assertSucceeds(batch.commit());

  // Duplicate overwrite of msg notification -> DENIED
  await assertFails(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`msg_${msgId}`).set({
      type: "NEW_MESSAGE",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: msgId,
      conversationId: convId,
      preview: "Duplicate!",
      read: false,
      createdAt: pastTs(200),
    })
  );

  // Eve cannot forge notification to Bob
  await assertFails(
    eveDb.collection("users").doc(BOB).collection("notifications").doc("msg_eve_spoof").set({
      type: "NEW_MESSAGE",
      actorUid: EVE,
      actorUsername: "eve",
      actorDisplayName: "Eve",
      actorAvatarColor: "#DC2626",
      requestId: "eve_spoof",
      conversationId: convId,
      preview: "Spam",
      read: false,
      createdAt: pastTs(200),
    })
  );

  // Bob marks notification read -> ALLOWED
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("notifications").doc(`msg_${msgId}`).update({ read: true })
  );
});

test("Phase 5: media_items separated metadata CRUD, participant isolation & third-party denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const convId = sortedConvId(ALICE, BOB);
  const now = pastTs();
  const sha = "0123456789abcdef0123456789abcdef0123456789abcdef0123456789abcdef";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice", [BOB]: "bob" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
  });

  const makeMediaDoc = (overrides = {}) => ({
    ownerUid: ALICE,
    conversationId: convId,
    participantUids: [ALICE, BOB],
    mediaType: "IMAGE",
    fileName: "photo.jpg",
    mimeType: "image/jpeg",
    sizeBytes: 1024 * 500,
    sha256Hash: sha,
    width: 1080,
    height: 720,
    thumbnailDataUrl: "data:image/jpeg;base64,/9j/4AAQ",
    storageProvider: "UNCONFIGURED",
    uploadStatus: "LOCAL_ONLY",
    refCount: 1,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  });

  // Alice creates valid image metadata -> ALLOWED
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("med_img_1").set(makeMediaDoc())
  );

  // Valid PDF, ZIP, VIDEO, VOICE metadata -> ALLOWED
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("med_pdf_1").set(
      makeMediaDoc({ mediaType: "FILE", fileName: "report.pdf", mimeType: "application/pdf", sizeBytes: 400000 })
    )
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("med_zip_1").set(
      makeMediaDoc({ mediaType: "FILE", fileName: "archive.zip", mimeType: "application/zip", sizeBytes: 900000 })
    )
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("med_vid_1").set(
      makeMediaDoc({ mediaType: "VIDEO", fileName: "clip.mp4", mimeType: "video/mp4", sizeBytes: 5 * 1024 * 1024, durationSec: 20 })
    )
  );
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("med_voice_1").set(
      makeMediaDoc({ mediaType: "VOICE", fileName: "note.m4a", mimeType: "audio/mp4", sizeBytes: 120000, durationSec: 15 })
    )
  );

  // Bob can get & list conversation media metadata (single-field orderBy createdAt DESC) -> ALLOWED
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("media_items").doc("med_img_1").get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("media_items").orderBy("createdAt", "desc").limit(30).get()
  );

  // Third party Eve CANNOT read, list, create, or delete media_items -> DENIED
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("media_items").doc("med_img_1").get()
  );
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("media_items").get()
  );
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("media_items").doc("med_eve").set(
      makeMediaDoc({ ownerUid: EVE })
    )
  );
  await assertFails(
    eveDb.collection("conversations").doc(convId).collection("media_items").doc("med_img_1").delete()
  );

  // Spoofed ownerUid by Bob -> DENIED
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("media_items").doc("med_spoof").set(
      makeMediaDoc({ ownerUid: ALICE })
    )
  );
});

test("Phase 5: Oversized files, executable MIME, Base64 thumbnail bloat & blocked user rejected server-side", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const convId = sortedConvId(ALICE, BOB);
  const now = pastTs();
  const sha = "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice", [BOB]: "bob" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
  });

  const base = {
    ownerUid: ALICE,
    conversationId: convId,
    participantUids: [ALICE, BOB],
    fileName: "file.bin",
    sha256Hash: sha,
    storageProvider: "UNCONFIGURED",
    uploadStatus: "LOCAL_ONLY",
    refCount: 1,
    createdAt: now,
    updatedAt: now,
  };

  // Oversized image (>5 MB) -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("big_img").set({
      ...base, mediaType: "IMAGE", fileName: "huge.jpg", mimeType: "image/jpeg", sizeBytes: 6 * 1024 * 1024,
    })
  );
  // Oversized video (>15 MB) -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("big_vid").set({
      ...base, mediaType: "VIDEO", fileName: "huge.mp4", mimeType: "video/mp4", sizeBytes: 16 * 1024 * 1024,
    })
  );
  // Oversized doc (>10 MB) -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("big_doc").set({
      ...base, mediaType: "FILE", fileName: "huge.pdf", mimeType: "application/pdf", sizeBytes: 11 * 1024 * 1024,
    })
  );
  // Oversized voice (>3 MB) -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("big_voice").set({
      ...base, mediaType: "VOICE", fileName: "huge.m4a", mimeType: "audio/mp4", sizeBytes: 4 * 1024 * 1024,
    })
  );
  // Executable APK MIME -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("apk_bad").set({
      ...base, mediaType: "FILE", fileName: "app.apk", mimeType: "application/vnd.android.package-archive", sizeBytes: 50000,
    })
  );
  // Base64 thumbnail bloat (>30KB) -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("bloat_thumb").set({
      ...base,
      mediaType: "IMAGE",
      fileName: "ok.jpg",
      mimeType: "image/jpeg",
      sizeBytes: 50000,
      thumbnailDataUrl: "data:image/jpeg;base64," + "A".repeat(31000),
    })
  );

  // Blocked user cannot create media_items -> DENIED
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("blocked").doc(ALICE).set({
      blockedUid: ALICE, username: "alice", displayName: "Alice", avatarColor: "#009E66", createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("blocked_med").set({
      ...base, mediaType: "IMAGE", fileName: "ok.jpg", mimeType: "image/jpeg", sizeBytes: 50000,
    })
  );
});

test("Phase 5: Shared media refCount prevents premature deletion until decremented to 1", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const convId = sortedConvId(ALICE, BOB);
  const now = pastTs();
  const sha = "fedcba9876543210fedcba9876543210fedcba9876543210fedcba9876543210";

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice", [BOB]: "bob" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("conversations").doc(convId).collection("media_items").doc("shared_1").set({
      ownerUid: ALICE,
      conversationId: convId,
      participantUids: [ALICE, BOB],
      mediaType: "FILE",
      fileName: "shared.pdf",
      mimeType: "application/pdf",
      sizeBytes: 250000,
      sha256Hash: sha,
      storageProvider: "UNCONFIGURED",
      uploadStatus: "LOCAL_ONLY",
      refCount: 2,
      createdAt: now,
      updatedAt: now,
    });
  });

  // Cannot delete shared media while refCount == 2 -> DENIED
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("shared_1").delete()
  );

  // Non-owner Bob cannot delete -> DENIED
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("media_items").doc("shared_1").delete()
  );

  // Decrement refCount to 1 -> ALLOWED
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("shared_1").update({
      refCount: 1,
      updatedAt: pastTs(100),
    })
  );

  // Owner Alice can now safely delete -> ALLOWED
  await assertSucceeds(
    aliceDb.collection("conversations").doc(convId).collection("media_items").doc("shared_1").delete()
  );
});

// --- Phase 6: Groups RBAC, Invite Codes, Mentions & Owner-Private Status Viewers ---

test("Phase 6: Groups RBAC enforces CREATOR, ADMIN, MEMBER permissions and ownership transfer", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const now = pastTs();
  const groupId = "grp_team_1";

  // Alice creates group with Bob as member (Eve is outsider)
  await assertSucceeds(
    aliceDb.collection("groups").doc(groupId).set({
      name: "VYRO Builders",
      description: "Core Android team",
      avatarColor: "#009E66",
      creatorUid: ALICE,
      memberUids: [ALICE, BOB],
      adminUids: [ALICE],
      memberNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      memberUsernames: { [ALICE]: "alice", [BOB]: "bob" },
      memberColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      onlyAdminsEditInfo: true,
      onlyAdminsSendMessages: false,
      inviteCode: "TEAM2026",
      inviteEnabled: true,
      lastMessageText: "Group created",
      lastMessageType: "SYSTEM",
      lastMessageSenderUid: ALICE,
      lastMessageSenderName: "Alice",
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 1 },
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider Eve CANNOT read group or messages
  await assertFails(eveDb.collection("groups").doc(groupId).get());
  await assertFails(eveDb.collection("groups").doc(groupId).collection("messages").get());

  // Regular member Bob CANNOT promote himself to admin or edit restricted group info
  await assertFails(
    bobDb.collection("groups").doc(groupId).update({
      adminUids: [ALICE, BOB],
      updatedAt: pastTs(100),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc(groupId).update({
      name: "Hacked Name",
      updatedAt: pastTs(100),
    })
  );

  // Regular member Bob CAN send message while onlyAdminsSendMessages == false
  await assertSucceeds(
    bobDb.collection("groups").doc(groupId).collection("messages").doc("gm_1").set({
      senderUid: BOB,
      senderName: "Bob",
      senderUsername: "bob",
      senderAvatarColor: "#0EA5A0",
      type: "TEXT",
      text: "Hello @alice!",
      mentionedUids: [ALICE],
      deliveredByUids: [BOB],
      readByUids: [BOB],
      createdAt: pastTs(200),
    })
  );

  // Creator Alice promotes Bob to ADMIN and enables onlyAdminsSendMessages
  await assertSucceeds(
    aliceDb.collection("groups").doc(groupId).update({
      adminUids: [ALICE, BOB],
      onlyAdminsSendMessages: true,
      updatedAt: pastTs(150),
    })
  );

  // Admin Bob CAN update group description, CANNOT remove creator Alice or toggle settings
  await assertSucceeds(
    bobDb.collection("groups").doc(groupId).update({
      description: "Updated by admin Bob",
      updatedAt: pastTs(120),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc(groupId).update({
      memberUids: [BOB],
      updatedAt: pastTs(110),
    })
  );
  await assertFails(
    bobDb.collection("groups").doc(groupId).update({
      onlyAdminsSendMessages: false,
      updatedAt: pastTs(110),
    })
  );

  // Creator Alice transfers ownership safely to Bob
  await assertSucceeds(
    aliceDb.collection("groups").doc(groupId).update({
      creatorUid: BOB,
      updatedAt: pastTs(100),
    })
  );
});

test("Phase 6: Group invite code lookup, safe join without escalation, and revoke enforcement", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const now = pastTs();
  const groupId = "grp_invite_1";
  const code = "JOIN9988";

  // Creator creates group + invite doc atomically
  const batch = aliceDb.batch();
  batch.set(aliceDb.collection("groups").doc(groupId), {
    name: "Open Devs",
    description: "Invite test",
    avatarColor: "#009E66",
    creatorUid: ALICE,
    memberUids: [ALICE],
    adminUids: [ALICE],
    memberNames: { [ALICE]: "Alice" },
    memberUsernames: { [ALICE]: "alice" },
    memberColors: { [ALICE]: "#009E66" },
    onlyAdminsEditInfo: true,
    onlyAdminsSendMessages: false,
    inviteCode: code,
    inviteEnabled: true,
    lastMessageText: "Created",
    lastMessageType: "SYSTEM",
    lastMessageSenderUid: ALICE,
    lastMessageSenderName: "Alice",
    lastMessageAt: now,
    unreadCounts: { [ALICE]: 0 },
    createdAt: now,
    updatedAt: now,
  });
  batch.set(aliceDb.collection("group_invites").doc(code), {
    inviteCode: code,
    groupId,
    groupName: "Open Devs",
    groupAvatarColor: "#009E66",
    createdByUid: ALICE,
    active: true,
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());

  // Listing all invite codes is DENIED (anti-enumeration)
  await assertFails(eveDb.collection("group_invites").get());

  // Exact lookup by code succeeds
  await assertSucceeds(eveDb.collection("group_invites").doc(code).get());

  // Eve CANNOT escalate to admin when joining via invite code
  await assertFails(
    eveDb.collection("groups").doc(groupId).update({
      memberUids: [ALICE, EVE],
      adminUids: [ALICE, EVE],
      memberNames: { [ALICE]: "Alice", [EVE]: "Eve" },
      memberUsernames: { [ALICE]: "alice", [EVE]: "eve" },
      memberColors: { [ALICE]: "#009E66", [EVE]: "#7C3AED" },
      unreadCounts: { [ALICE]: 0, [EVE]: 0 },
      lastMessageText: "Eve joined",
      lastMessageType: "SYSTEM",
      lastMessageSenderUid: EVE,
      lastMessageSenderName: "Eve",
      lastMessageAt: pastTs(100),
      updatedAt: pastTs(100),
    })
  );

  // Eve CAN join strictly as MEMBER via active invite code
  await assertSucceeds(
    eveDb.collection("groups").doc(groupId).update({
      memberUids: [ALICE, EVE],
      memberNames: { [ALICE]: "Alice", [EVE]: "Eve" },
      memberUsernames: { [ALICE]: "alice", [EVE]: "eve" },
      memberColors: { [ALICE]: "#009E66", [EVE]: "#7C3AED" },
      unreadCounts: { [ALICE]: 0, [EVE]: 0 },
      lastMessageText: "Eve joined",
      lastMessageType: "SYSTEM",
      lastMessageSenderUid: EVE,
      lastMessageSenderName: "Eve",
      lastMessageAt: pastTs(100),
      updatedAt: pastTs(100),
    })
  );

  // Eve CAN leave the group herself
  await assertSucceeds(
    eveDb.collection("groups").doc(groupId).update({
      memberUids: [ALICE],
      memberNames: { [ALICE]: "Alice" },
      memberUsernames: { [ALICE]: "alice" },
      memberColors: { [ALICE]: "#009E66" },
      unreadCounts: { [ALICE]: 0 },
      lastMessageText: "Eve left",
      lastMessageType: "SYSTEM",
      lastMessageSenderUid: EVE,
      lastMessageSenderName: "Eve",
      lastMessageAt: pastTs(50),
      updatedAt: pastTs(50),
    })
  );

  // Creator revokes invite code -> Eve can no longer rejoin
  await assertSucceeds(
    aliceDb.collection("group_invites").doc(code).update({
      active: false,
      updatedAt: pastTs(40),
    })
  );
  await assertFails(
    eveDb.collection("groups").doc(groupId).update({
      memberUids: [ALICE, EVE],
      memberNames: { [ALICE]: "Alice", [EVE]: "Eve" },
      memberUsernames: { [ALICE]: "alice", [EVE]: "eve" },
      memberColors: { [ALICE]: "#009E66", [EVE]: "#7C3AED" },
      unreadCounts: { [ALICE]: 0, [EVE]: 0 },
      lastMessageText: "Eve rejoined",
      lastMessageType: "SYSTEM",
      lastMessageSenderUid: EVE,
      lastMessageSenderName: "Eve",
      lastMessageAt: pastTs(10),
      updatedAt: pastTs(10),
    })
  );
});

test("Phase 6: Status privacy modes, owner-only viewers list privacy, and delete own status", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const now = pastTs();
  const expiresAt = new Date(Date.now() + 24 * 60 * 60 * 1000);
  const statusId = "st_priv_1";

  // Alice posts ONLY_SHARE_WITH Bob (Eve excluded)
  await assertSucceeds(
    aliceDb.collection("statuses").doc(statusId).set({
      ownerUid: ALICE,
      ownerUsername: "alice",
      ownerDisplayName: "Alice",
      ownerAvatarColor: "#009E66",
      caption: "Secret tea with Bob",
      backgroundColor: "#009E66",
      gradientEndColor: "#065F46",
      fontStyle: "BOLD",
      privacyMode: "ONLY_SHARE_WITH",
      mediaKind: "TEXT",
      visibleToUids: [ALICE, BOB],
      viewerUids: [ALICE],
      expiresAt,
      createdAt: now,
    })
  );

  // Eve CANNOT read Alice's restricted status
  await assertFails(eveDb.collection("statuses").doc(statusId).get());

  // Bob CAN read and mark himself as viewed (main doc + private viewers subcollection)
  await assertSucceeds(bobDb.collection("statuses").doc(statusId).get());
  const viewBatch = bobDb.batch();
  viewBatch.update(bobDb.collection("statuses").doc(statusId), {
    viewerUids: [ALICE, BOB],
  });
  viewBatch.set(bobDb.collection("statuses").doc(statusId).collection("viewers").doc(BOB), {
    viewerUid: BOB,
    displayName: "Bob",
    username: "bob",
    avatarColor: "#0EA5A0",
    viewedAt: pastTs(50),
  });
  await assertSucceeds(viewBatch.commit());

  // STRICT PRIVACY: Bob CANNOT read viewers list — ONLY status owner Alice can!
  await assertFails(bobDb.collection("statuses").doc(statusId).collection("viewers").get());
  await assertFails(bobDb.collection("statuses").doc(statusId).collection("viewers").doc(BOB).get());
  await assertSucceeds(aliceDb.collection("statuses").doc(statusId).collection("viewers").get());

  // Bob CANNOT delete Alice's status; Alice CAN delete her own status before expiry
  await assertFails(bobDb.collection("statuses").doc(statusId).delete());
  await assertSucceeds(aliceDb.collection("statuses").doc(statusId).delete());
});

// --- Phase 7: WebRTC Calls, SDP/ICE Signaling Isolation & Call Notifications ---

function makeCallDoc(callerUid, calleeUid, overrides = {}) {
  const now = pastTs();
  return {
    callerUid,
    calleeUid,
    participantUids: [callerUid, calleeUid],
    callerDisplayName: "Alice",
    callerUsername: "alice",
    callerAvatarColor: "#009E66",
    peerDisplayName: "Bob",
    peerUsername: "bob",
    peerAvatarColor: "#0EA5A0",
    type: "VIDEO",
    status: "OUTGOING",
    state: "RINGING",
    durationSec: 0,
    hasVideo: true,
    updatedAt: now,
    createdAt: now,
    ...overrides,
  };
}

test("Phase 7: Calls require mutual friendship, reject caller spoofing, and enforce mutual block on create/accept", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  // Non-friend Eve CANNOT call Alice -> DENIED
  await assertFails(
    eveDb.collection("calls").doc("call_eve_alice").set(
      makeCallDoc(EVE, ALICE, { callerDisplayName: "Eve", callerUsername: "eve", peerDisplayName: "Alice", peerUsername: "alice" })
    )
  );

  // Spoofed callerUid by Bob pretending to be Alice -> DENIED
  await assertFails(
    bobDb.collection("calls").doc("call_spoof").set(makeCallDoc(ALICE, BOB))
  );

  // Cannot pre-populate answerSdp on create -> DENIED
  await assertFails(
    aliceDb.collection("calls").doc("call_with_ans").set(
      makeCallDoc(ALICE, BOB, { answerSdp: "v=0\r\n" })
    )
  );

  // Valid friend-to-friend call -> ALLOWED
  await assertSucceeds(
    aliceDb.collection("calls").doc("call_valid_1").set(makeCallDoc(ALICE, BOB))
  );

  // Bob blocks Alice -> new call create AND accepting existing call both DENIED
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("blocked").doc(ALICE).set({
      blockedUid: ALICE,
      username: "alice",
      displayName: "Alice",
      avatarColor: "#009E66",
      createdAt: pastTs(400),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc("call_blocked_new").set(makeCallDoc(ALICE, BOB))
  );
  await assertFails(
    bobDb.collection("calls").doc("call_valid_1").update({
      state: "ACCEPTED",
      answeredAt: pastTs(100),
      updatedAt: pastTs(100),
    })
  );

  // Unblock Bob -> Bob can now accept
  await assertSucceeds(
    bobDb.collection("users").doc(BOB).collection("blocked").doc(ALICE).delete()
  );
  await assertSucceeds(
    bobDb.collection("calls").doc("call_valid_1").update({
      state: "ACCEPTED",
      answeredAt: pastTs(50),
      updatedAt: pastTs(50),
    })
  );
});

test("Phase 7: WebRTC SDP role isolation and participant-only ICE candidates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  const callId = "call_webrtc_1";
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).set(makeCallDoc(ALICE, BOB))
  );

  // Caller Alice publishes offerSdp -> ALLOWED; Caller CANNOT write answerSdp or ACCEPT/REJECT
  await assertSucceeds(
    aliceDb.collection("calls").doc(callId).update({
      offerSdp: "v=0\r\no=- 111 2 IN IP4 127.0.0.1\r\n",
      updatedAt: pastTs(400),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc(callId).update({
      answerSdp: "v=0\r\nforged-answer\r\n",
      updatedAt: pastTs(350),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc(callId).update({
      state: "ACCEPTED",
      updatedAt: pastTs(350),
    })
  );
  await assertFails(
    aliceDb.collection("calls").doc(callId).update({
      state: "REJECTED",
      updatedAt: pastTs(350),
    })
  );

  // Callee Bob CANNOT overwrite offerSdp, CAN accept & publish answerSdp
  await assertFails(
    bobDb.collection("calls").doc(callId).update({
      offerSdp: "v=0\r\nhijack-offer\r\n",
      updatedAt: pastTs(300),
    })
  );
  await assertSucceeds(
    bobDb.collection("calls").doc(callId).update({
      state: "ACCEPTED",
      answerSdp: "v=0\r\no=- 222 2 IN IP4 127.0.0.1\r\n",
      answeredAt: pastTs(250),
      updatedAt: pastTs(250),
    })
  );

  // Immutable participantUids tampering rejected
  await assertFails(
    aliceDb.collection("calls").doc(callId).update({
      participantUids: [ALICE, EVE],
      updatedAt: pastTs(200),
    })
  );

  // Third party Eve CANNOT read call doc or candidates
  await assertFails(eveDb.collection("calls").doc(callId).get());

  const candRef = aliceDb.collection("calls").doc(callId).collection("candidates");
  const bobCandRef = bobDb.collection("calls").doc(callId).collection("candidates");
  const eveCandRef = eveDb.collection("calls").doc(callId).collection("candidates");

  // Caller writes role:'offer' candidate -> ALLOWED; role:'answer' -> DENIED
  await assertSucceeds(
    candRef.doc("c_offer_1").set({
      senderUid: ALICE,
      role: "offer",
      sdpMid: "audio",
      sdpMLineIndex: 0,
      candidate: "candidate:1 1 udp 2122260223 192.0.2.1 50000 typ host",
      createdAt: pastTs(180),
    })
  );
  await assertFails(
    candRef.doc("c_bad_role").set({
      senderUid: ALICE,
      role: "answer",
      sdpMid: "audio",
      sdpMLineIndex: 0,
      candidate: "candidate:2 1 udp 2122260223 192.0.2.1 50001 typ host",
      createdAt: pastTs(170),
    })
  );

  // Callee writes role:'answer' candidate -> ALLOWED; updates disabled (immutable)
  await assertSucceeds(
    bobCandRef.doc("c_answer_1").set({
      senderUid: BOB,
      role: "answer",
      sdpMid: "audio",
      sdpMLineIndex: 0,
      candidate: "candidate:3 1 udp 2122260223 192.0.2.2 50002 typ host",
      createdAt: pastTs(160),
    })
  );
  await assertFails(
    bobCandRef.doc("c_answer_1").update({ candidate: "tampered" })
  );

  // Bob can read Alice's offer candidate; Eve CANNOT read, list, create, or delete
  await assertSucceeds(bobCandRef.doc("c_offer_1").get());
  await assertFails(eveCandRef.doc("c_offer_1").get());
  await assertFails(eveCandRef.get());
  await assertFails(
    eveCandRef.doc("c_eve").set({
      senderUid: EVE,
      role: "offer",
      sdpMid: "audio",
      sdpMLineIndex: 0,
      candidate: "candidate:9 1 udp 2122260223 192.0.2.9 50009 typ host",
      createdAt: pastTs(150),
    })
  );
  await assertFails(eveCandRef.doc("c_offer_1").delete());

  // Participant cleanup delete allowed
  await assertSucceeds(aliceDb.collection("calls").doc(callId).collection("candidates").doc("c_offer_1").delete());
});

test("Phase 7: Canonical call notifications dedup, anti-spoofing, and third-party denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE).firestore();
  const bobDb = testEnv.authenticatedContext(BOB).firestore();
  const eveDb = testEnv.authenticatedContext(EVE).firestore();
  const convId = sortedConvId(ALICE, BOB);
  await seedFriendshipAndConversation(convId);

  const callId = "call_notif_1";
  const now = pastTs(300);

  // Spoofed INCOMING_CALL without matching call doc -> DENIED
  await assertFails(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`call_in_${callId}`).set({
      type: "INCOMING_CALL",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: callId,
      preview: "VIDEO",
      read: false,
      createdAt: now,
    })
  );

  // Atomic call create + canonical call_in_ notification -> ALLOWED
  const startBatch = aliceDb.batch();
  startBatch.set(aliceDb.collection("calls").doc(callId), makeCallDoc(ALICE, BOB, { createdAt: now, updatedAt: now }));
  startBatch.set(aliceDb.collection("users").doc(BOB).collection("notifications").doc(`call_in_${callId}`), {
    type: "INCOMING_CALL",
    actorUid: ALICE,
    actorUsername: "alice",
    actorDisplayName: "Alice",
    actorAvatarColor: "#009E66",
    requestId: callId,
    preview: "VIDEO",
    read: false,
    createdAt: now,
  });
  await assertSucceeds(startBatch.commit());

  // Duplicate call_in_ notification overwrite -> DENIED
  await assertFails(
    aliceDb.collection("users").doc(BOB).collection("notifications").doc(`call_in_${callId}`).set({
      type: "INCOMING_CALL",
      actorUid: ALICE,
      actorUsername: "alice",
      actorDisplayName: "Alice",
      actorAvatarColor: "#009E66",
      requestId: callId,
      preview: "VIDEO",
      read: false,
      createdAt: pastTs(200),
    })
  );

  // Third party Eve CANNOT forge MISSED_CALL or CALL_ENDED notification
  await assertFails(
    eveDb.collection("users").doc(BOB).collection("notifications").doc(`call_miss_${callId}`).set({
      type: "MISSED_CALL",
      actorUid: EVE,
      actorUsername: "eve",
      actorDisplayName: "Eve",
      actorAvatarColor: "#DC2626",
      requestId: callId,
      preview: "VOICE",
      read: false,
      createdAt: pastTs(150),
    })
  );

  // Atomic mark call MISSED + canonical call_miss_ notification -> ALLOWED
  const missTime = pastTs(100);
  const missBatch = aliceDb.batch();
  missBatch.update(aliceDb.collection("calls").doc(callId), {
    status: "MISSED",
    state: "MISSED",
    endedByUid: ALICE,
    endedAt: missTime,
    updatedAt: missTime,
  });
  missBatch.set(aliceDb.collection("users").doc(BOB).collection("notifications").doc(`call_miss_${callId}`), {
    type: "MISSED_CALL",
    actorUid: ALICE,
    actorUsername: "alice",
    actorDisplayName: "Alice",
    actorAvatarColor: "#009E66",
    requestId: callId,
    preview: "VIDEO",
    read: false,
    createdAt: missTime,
  });
  await assertSucceeds(missBatch.commit());

  // Separate call rejected -> atomic call_end_ notification -> ALLOWED
  const callId2 = "call_notif_2";
  await assertSucceeds(aliceDb.collection("calls").doc(callId2).set(makeCallDoc(ALICE, BOB)));
  const rejTime = pastTs(50);
  const rejBatch = bobDb.batch();
  rejBatch.update(bobDb.collection("calls").doc(callId2), {
    status: "REJECTED",
    state: "REJECTED",
    endedByUid: BOB,
    endedAt: rejTime,
    updatedAt: rejTime,
  });
  rejBatch.set(bobDb.collection("users").doc(ALICE).collection("notifications").doc(`call_end_${callId2}`), {
    type: "CALL_ENDED",
    actorUid: BOB,
    actorUsername: "bob",
    actorDisplayName: "Bob",
    actorAvatarColor: "#0EA5A0",
    requestId: callId2,
    preview: "REJECTED",
    read: false,
    createdAt: rejTime,
  });
  await assertSucceeds(rejBatch.commit());
});

// ==================== PHASE 8: PRIVACY, OWNER & SECURITY ====================

test("Phase 8: OWNER dashboard access, sole primary_owner lock, username change retention & zero private message access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const spoofOwnerDb = testEnv.authenticatedContext(SPOOF_UID, { email: OWNER_EMAIL, email_verified: false }).firestore();
  const secondOwnerClaimDb = testEnv.authenticatedContext(EVE, { email: OWNER_EMAIL, email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  const now = pastTs(1000);
  const convId = sortedConvId(ALICE, BOB);

  // Seed Alice, a private conversation with message, a private group with message, and privacy-safe stats
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(makeUserAccount(ALICE, "alice_p8", "alice@example.com")));
  await assertSucceeds(aliceDb.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice_p8")));
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_p8").set(makeUsernameDoc(ALICE, "alice_p8")));

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice_p8", [BOB]: "bob" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "SUPER_PRIVATE_DM",
      lastMessageType: "TEXT",
      lastMessageSenderUid: ALICE,
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 1 },
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("conversations").doc(convId).collection("messages").doc("dm_secret").set({
      senderUid: ALICE,
      participantUids: [ALICE, BOB],
      type: "TEXT",
      text: "Top secret message",
      read: false,
      createdAt: now,
    });
    await db.collection("groups").doc("grp_secret").set({
      name: "Private Group",
      description: "",
      avatarColor: "#009E66",
      creatorUid: ALICE,
      adminUids: [ALICE],
      memberUids: [ALICE, BOB],
      memberNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      memberUsernames: { [ALICE]: "alice_p8", [BOB]: "bob" },
      memberColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      onlyAdminsCanSend: false,
      onlyAdminsCanEditInfo: true,
      inviteEnabled: true,
      inviteCode: "SECRET88",
      lastMessageText: "PRIVATE_GROUP_MSG",
      lastMessageType: "TEXT",
      lastMessageSenderUid: ALICE,
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("groups").doc("grp_secret").collection("messages").doc("gm_secret").set({
      senderUid: ALICE,
      senderDisplayName: "Alice",
      senderUsername: "alice_p8",
      senderAvatarColor: "#009E66",
      memberUids: [ALICE, BOB],
      type: "TEXT",
      text: "Confidential group text",
      createdAt: now,
    });
  });

  // Active users can publish privacy-safe stats docs (zero message content)
  await assertSucceeds(aliceDb.collection("conversation_stats").doc(convId).set({
    conversationId: convId,
    createdAt: now,
  }));
  await assertSucceeds(aliceDb.collection("group_stats").doc("grp_secret").set({
    groupId: "grp_secret",
    memberCount: 2,
    createdAt: now,
  }));

  // Normal user & spoofed OWNER (email_verified: false) CANNOT list users or read stats
  await assertFails(aliceDb.collection("users").get());
  await assertFails(aliceDb.collection("group_stats").get());
  await assertFails(aliceDb.collection("conversation_stats").get());
  await assertFails(spoofOwnerDb.collection("users").get());
  await assertFails(spoofOwnerDb.collection("group_stats").get());
  await assertFails(spoofOwnerDb.collection("admin_audit_logs").get());

  // Verified OWNER creates account & locks sole primary_owner slot
  await assertSucceeds(ownerDb.collection("users").doc(OWNER_UID).set(makeUserAccount(OWNER_UID, "owner_v1", OWNER_EMAIL, { role: "OWNER" })));
  await assertSucceeds(ownerDb.collection("public_profiles").doc(OWNER_UID).set(makePublicProfile(OWNER_UID, "owner_v1")));
  await assertSucceeds(ownerDb.collection("usernames").doc("owner_v1").set(makeUsernameDoc(OWNER_UID, "owner_v1")));
  await assertSucceeds(ownerDb.collection("system_roles").doc("primary_owner").set({
    uid: OWNER_UID,
    role: "OWNER",
    email: OWNER_EMAIL,
    createdAt: now,
  }));

  // Second UID claiming primary_owner slot is REJECTED even with matching email
  await assertFails(secondOwnerClaimDb.collection("system_roles").doc("primary_owner").set({
    uid: EVE,
    role: "OWNER",
    email: OWNER_EMAIL,
    createdAt: now,
  }));
  // OWNER cannot mutate or delete primary_owner lock
  await assertFails(ownerDb.collection("system_roles").doc("primary_owner").delete());
  await assertFails(ownerDb.collection("system_roles").doc("primary_owner").update({ role: "USER" }));

  // Verified OWNER CAN list users and read privacy-safe stats
  await assertSucceeds(ownerDb.collection("users").get());
  await assertSucceeds(ownerDb.collection("group_stats").get());
  await assertSucceeds(ownerDb.collection("conversation_stats").get());

  // Verified OWNER CANNOT read private conversations, DMs, groups, or group messages!
  await assertFails(ownerDb.collection("conversations").doc(convId).get());
  await assertFails(ownerDb.collection("conversations").doc(convId).collection("messages").doc("dm_secret").get());
  await assertFails(ownerDb.collection("groups").doc("grp_secret").get());
  await assertFails(ownerDb.collection("groups").doc("grp_secret").collection("messages").doc("gm_secret").get());

  // Verified OWNER changes username -> retains OWNER privileges & cannot self-disable/delete
  const chg = pastTs(300);
  const renameBatch = ownerDb.batch();
  renameBatch.set(ownerDb.collection("usernames").doc("owner_v2"), makeUsernameDoc(OWNER_UID, "owner_v2", "EVERYONE", { createdAt: chg, updatedAt: chg }));
  renameBatch.delete(ownerDb.collection("usernames").doc("owner_v1"));
  renameBatch.update(ownerDb.collection("users").doc(OWNER_UID), { username: "owner_v2", usernameChangedAt: chg, updatedAt: chg });
  renameBatch.update(ownerDb.collection("public_profiles").doc(OWNER_UID), { username: "owner_v2", updatedAt: chg });
  await assertSucceeds(renameBatch.commit());

  await assertSucceeds(ownerDb.collection("users").get());
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).update({ accountStatus: "DISABLED", updatedAt: pastTs(100) }));
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).update({ accountStatus: "BANNED", updatedAt: pastTs(100) }));
  await assertFails(ownerDb.collection("users").doc(OWNER_UID).delete());
});

test("Phase 8: Moderation (DISABLE/BAN) blocks writes, immutable audit logs, ADMIN_NOTICE anti-spoofing & profile privacy", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE, { email: "alice@example.com", email_verified: true }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB, { email: "bob@example.com", email_verified: true }).firestore();
  const eveDb = testEnv.authenticatedContext(EVE, { email: "eve@example.com", email_verified: true }).firestore();
  const ownerDb = testEnv.authenticatedContext(OWNER_UID, { email: OWNER_EMAIL, email_verified: true }).firestore();

  const now = pastTs(1000);
  const convId = sortedConvId(ALICE, BOB);

  // Alice & Bob register with privacy settings
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).set(makeUserAccount(ALICE, "alice_m", "alice@example.com")));
  await assertSucceeds(aliceDb.collection("public_profiles").doc(ALICE).set(makePublicProfile(ALICE, "alice_m")));
  await assertSucceeds(aliceDb.collection("usernames").doc("alice_m").set(makeUsernameDoc(ALICE, "alice_m")));
  await assertSucceeds(bobDb.collection("users").doc(BOB).set(makeUserAccount(BOB, "bob_m", "bob@example.com")));
  await assertSucceeds(bobDb.collection("public_profiles").doc(BOB).set(makePublicProfile(BOB, "bob_m")));
  await assertSucceeds(bobDb.collection("usernames").doc("bob_m").set(makeUsernameDoc(BOB, "bob_m")));

  // Alice updates her own privacy settings -> ALLOWED
  await assertSucceeds(aliceDb.collection("users").doc(ALICE).update({
    photoVisibility: "FRIENDS",
    bioVisibility: "NOBODY",
    groupAddPrivacy: "FRIENDS",
    showTypingIndicator: false,
    readReceiptsEnabled: false,
    updatedAt: pastTs(800),
  }));
  // Alice cannot modify Bob's profile or verify Bob
  await assertFails(aliceDb.collection("users").doc(BOB).update({ displayName: "Hacked", updatedAt: pastTs(700) }));
  await assertFails(aliceDb.collection("users").doc(BOB).update({ verified: true, updatedAt: pastTs(700) }));
  await assertFails(aliceDb.collection("users").doc(BOB).update({ accountStatus: "BANNED", updatedAt: pastTs(700) }));
  // Non-owner cannot read/write admin_audit_logs
  await assertFails(aliceDb.collection("admin_audit_logs").get());
  await assertFails(aliceDb.collection("admin_audit_logs").doc("fake_log").set({
    adminUid: ALICE,
    adminEmail: "alice@example.com",
    action: "VERIFY_USER",
    targetUid: ALICE,
    targetUsername: "alice_m",
    reason: "fake",
    createdAt: now,
  }));
  // Non-owner cannot forge ADMIN_NOTICE notification
  await assertFails(eveDb.collection("users").doc(BOB).collection("notifications").doc("admin_fake").set({
    type: "ADMIN_NOTICE",
    actorUid: EVE,
    actorUsername: "eve",
    actorDisplayName: "Fake Admin",
    actorAvatarColor: "#DC2626",
    requestId: "fake",
    preview: "Fake notice",
    read: false,
    createdAt: now,
  }));

  // Seed conversation so we can verify DISABLED/BANNED enforcement
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("conversations").doc(convId).set({
      participantUids: [ALICE, BOB],
      participantNames: { [ALICE]: "Alice", [BOB]: "Bob" },
      participantUsernames: { [ALICE]: "alice_m", [BOB]: "bob_m" },
      participantColors: { [ALICE]: "#009E66", [BOB]: "#0EA5A0" },
      lastMessageText: "",
      lastMessageType: "TEXT",
      lastMessageSenderUid: "",
      lastMessageAt: now,
      unreadCounts: { [ALICE]: 0, [BOB]: 0 },
      createdAt: now,
      updatedAt: now,
    });
  });

  // OWNER sends atomic ADMIN_NOTICE + immutable audit log
  const logId = "log_notice_1";
  const noticeBatch = ownerDb.batch();
  noticeBatch.set(ownerDb.collection("admin_audit_logs").doc(logId), {
    adminUid: OWNER_UID,
    adminEmail: OWNER_EMAIL,
    action: "ADMIN_NOTICE",
    targetUid: ALICE,
    targetUsername: "alice_m",
    reason: "Please follow community rules",
    createdAt: pastTs(400),
  });
  noticeBatch.set(ownerDb.collection("users").doc(ALICE).collection("notifications").doc(`admin_${logId}`), {
    type: "ADMIN_NOTICE",
    actorUid: OWNER_UID,
    actorUsername: "vyro_owner",
    actorDisplayName: "VYRO",
    actorAvatarColor: "#009E66",
    requestId: logId,
    preview: "Please follow community rules",
    read: false,
    createdAt: pastTs(400),
  });
  await assertSucceeds(noticeBatch.commit());

  // Audit logs are strictly immutable (even OWNER cannot edit or delete)
  await assertFails(ownerDb.collection("admin_audit_logs").doc(logId).update({ reason: "tampered" }));
  await assertFails(ownerDb.collection("admin_audit_logs").doc(logId).delete());

  // OWNER cannot mutate Alice's role/email/bio while moderating
  await assertFails(ownerDb.collection("users").doc(ALICE).update({ bio: "Tampered", updatedAt: pastTs(300) }));
  await assertFails(ownerDb.collection("users").doc(ALICE).update({ role: "OWNER", updatedAt: pastTs(300) }));

  // OWNER bans Alice with reason & audit log
  await assertSucceeds(ownerDb.collection("users").doc(ALICE).update({
    accountStatus: "BANNED",
    statusReason: "Spam",
    statusUpdatedAt: pastTs(200),
    statusUpdatedByUid: OWNER_UID,
    updatedAt: pastTs(200),
  }));

  // BANNED Alice is blocked server-side from sending messages, statuses, groups, calls, or friend requests
  await assertFails(aliceDb.collection("conversations").doc(convId).collection("messages").doc("banned_msg").set({
    senderUid: ALICE,
    participantUids: [ALICE, BOB],
    type: "TEXT",
    text: "Should be blocked",
    read: false,
    createdAt: pastTs(100),
  }));
  await assertFails(aliceDb.collection("statuses").doc("banned_st").set({
    ownerUid: ALICE,
    ownerUsername: "alice_m",
    ownerDisplayName: "Alice",
    ownerAvatarColor: "#009E66",
    caption: "Hi",
    backgroundColor: "#009E66",
    visibleToUids: [ALICE],
    viewerUids: [ALICE],
    createdAt: pastTs(100),
  }));
  await assertFails(aliceDb.collection("friend_requests").doc(`${ALICE}_${EVE}`).set({
    fromUid: ALICE, toUid: EVE,
    fromUsername: "alice_m", fromDisplayName: "Alice", fromAvatarColor: "#009E66",
    toUsername: "eve", toDisplayName: "Eve", toAvatarColor: "#DC2626",
    participants: [ALICE, EVE], status: "PENDING",
    createdAt: pastTs(100), updatedAt: pastTs(100),
  }));
  // BANNED Alice CANNOT self-reactivate her account!
  await assertFails(aliceDb.collection("users").doc(ALICE).update({
    accountStatus: "ACTIVE",
    updatedAt: pastTs(100),
  }));

  // Sanitized error log creation allowed for active Bob, readable ONLY by OWNER, immutable
  await assertSucceeds(bobDb.collection("admin_error_logs").doc("err_1").set({
    reporterUid: BOB,
    category: "RUNTIME",
    message: "Network timeout on [redacted-email]",
    screen: "ChatsScreen",
    createdAt: pastTs(100),
  }));
  await assertFails(bobDb.collection("admin_error_logs").get());
  await assertSucceeds(ownerDb.collection("admin_error_logs").get());
  await assertFails(ownerDb.collection("admin_error_logs").doc("err_1").delete());

  // OWNER reactivates Alice -> Alice can message again
  await assertSucceeds(ownerDb.collection("users").doc(ALICE).update({
    accountStatus: "ACTIVE",
    statusReason: "Appeal approved",
    statusUpdatedAt: pastTs(50),
    statusUpdatedByUid: OWNER_UID,
    updatedAt: pastTs(50),
  }));
  await assertSucceeds(aliceDb.collection("conversations").doc(convId).collection("messages").doc("unbanned_msg").set({
    senderUid: ALICE,
    participantUids: [ALICE, BOB],
    type: "TEXT",
    text: "Back again",
    read: false,
    createdAt: pastTs(40),
  }));
});





