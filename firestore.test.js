const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const assert = require("node:assert/strict");
const fs = require("node:fs");

const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

let testEnv;

function validUserProfile(userId, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  return {
    userId,
    displayName: "Alex Mercer",
    deviceModel: "Pixel 9 Pro",
    lastBackupAt: null,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validCloudBackup(userId, overrides = {}) {
  const past = new Date(Date.now() - 2000);
  const payload = JSON.stringify({ version: 1, scans: [], chats: [] });
  return {
    userId,
    label: "Manual Cloud Backup",
    deviceLabel: "Pixel 9 Pro",
    appVersion: "1.0.0",
    scanCount: 2,
    malwareLogCount: 1,
    chatCount: 3,
    checklistCount: 4,
    payloadJson: payload,
    checksumSha256: "a".repeat(64),
    sizeBytes: payload.length,
    createdAt: past,
    updatedAt: past,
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

test("unauthenticated users are denied everywhere", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("backups").doc("b1").get()
  );
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("backups").get()
  );
});

test("owner can create, read, update, and delete own profile", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.collection("users").doc(ALICE_UID);

  await assertSucceeds(ref.set(validUserProfile(ALICE_UID)));
  const snap = await assertSucceeds(ref.get());
  assert.equal(snap.exists, true);
  assert.equal(snap.data().displayName, "Alex Mercer");

  await assertSucceeds(
    ref.update({
      displayName: "Alex Updated",
      lastBackupAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Listing /users is forbidden
  await assertFails(alice.collection("users").get());

  await assertSucceeds(ref.delete());
});

test("profile rejects cross-user access, extra keys, id field, and future timestamps", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID))
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({ displayName: "Hacked" })
  );
  await assertFails(bob.collection("users").doc(ALICE_UID).delete());

  // Extra field rejected
  await assertFails(
    bob
      .collection("users")
      .doc(BOB_UID)
      .set(validUserProfile(BOB_UID, { isAdmin: true }))
  );

  // Client-injected document id rejected
  await assertFails(
    bob
      .collection("users")
      .doc(BOB_UID)
      .set(validUserProfile(BOB_UID, { id: BOB_UID }))
  );

  // Future timestamp rejected
  await assertFails(
    bob
      .collection("users")
      .doc(BOB_UID)
      .set(
        validUserProfile(BOB_UID, {
          updatedAt: new Date(Date.now() + 600_000),
        })
      )
  );
});

test("profile update protects immutable userId and createdAt", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = alice.collection("users").doc(ALICE_UID);
  await assertSucceeds(ref.set(validUserProfile(ALICE_UID)));

  await assertFails(
    ref.update({ userId: BOB_UID, updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 5000),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("owner can create, list, read, relabel, and delete own cloud backups", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const backupsCol = alice.collection("users").doc(ALICE_UID).collection("backups");
  const ref = backupsCol.doc("backup_001");

  await assertSucceeds(ref.set(validCloudBackup(ALICE_UID)));
  const snap = await assertSucceeds(ref.get());
  assert.equal(snap.exists, true);

  // Mirrors repository query: orderBy("createdAt", DESCENDING).limit(25)
  const listSnap = await assertSucceeds(
    backupsCol.orderBy("createdAt", "desc").limit(25).get()
  );
  assert.equal(listSnap.size, 1);

  await assertSucceeds(
    ref.update({
      label: "Renamed Backup",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  await assertSucceeds(ref.delete());
});

test("cloud backup denies cross-user, tampered payload update, bad checksum, oversize, and extra keys", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ref = alice
    .collection("users")
    .doc(ALICE_UID)
    .collection("backups")
    .doc("backup_002");

  await assertSucceeds(ref.set(validCloudBackup(ALICE_UID)));

  // Cross-user isolation
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("backups").doc("backup_002").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("backups").get()
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("backups").doc("backup_002").delete()
  );

  // Cannot mutate immutable payloadJson on update
  await assertFails(
    ref.update({
      payloadJson: '{"tampered":true}',
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const backupsCol = alice.collection("users").doc(ALICE_UID).collection("backups");

  // Invalid checksum length rejected
  await assertFails(
    backupsCol
      .doc("bad_sha")
      .set(validCloudBackup(ALICE_UID, { checksumSha256: "short" }))
  );

  // Oversize payload (>900000) rejected
  await assertFails(
    backupsCol.doc("big").set(
      validCloudBackup(ALICE_UID, {
        payloadJson: "x".repeat(900001),
        sizeBytes: 900001,
      })
    )
  );

  // Extra keys rejected
  await assertFails(
    backupsCol
      .doc("extra")
      .set(validCloudBackup(ALICE_UID, { id: "extra" }))
  );

  // Mismatched userId rejected
  await assertFails(
    backupsCol.doc("spoof").set(validCloudBackup(BOB_UID))
  );

  // Future timestamp rejected
  await assertFails(
    backupsCol.doc("future").set(
      validCloudBackup(ALICE_UID, {
        createdAt: new Date(Date.now() + 600_000),
      })
    )
  );
});
