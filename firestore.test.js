const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_01";
const BOB_UID = "bob_uid_02";
const ADMIN_EMAIL = "kelvinhappy24@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProfile(uid, username) {
  const ts = new Date(Date.now() - 2000);
  return {
    userId: uid,
    username,
    reputation: 0,
    xp: 0,
    postsCount: 0,
    configsCount: 0,
    role: "USER",
    suspended: false,
    online: true,
    createdAt: ts,
    updatedAt: ts,
  };
}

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

test("Unauthenticated users cannot read or write community data", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, "Alice")));
  await assertFails(unauth.collection("channels").doc("general").collection("messages").get());
  await assertFails(unauth.collection("zero_rated_sites").where("verificationStatus", "==", "VERIFIED").get());
  await assertFails(unauth.collection("reports").get());
});

test("Users can create own profile without privilege escalation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validProfile(ALICE_UID, "AliceZA")));

  // Reject self-assigned admin role
  await assertFails(
    alice.collection("users").doc("evil_uid").set({
      ...validProfile("evil_uid", "Evil"),
      role: "ADMIN",
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc("future_uid").set({
      ...validProfile(ALICE_UID, "Future"),
      createdAt: new Date(Date.now() + 60000),
    })
  );
});

test("Channel messages allow valid post and reactions, block cross-user edits", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("channels").doc("general").collection("messages").doc("msg_1").set({
      channelId: "general",
      userId: ALICE_UID,
      username: "AliceZA",
      text: "Welcome to KevHunter!",
      removed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Bob can react
  await assertSucceeds(
    bob.collection("channels").doc("general").collection("messages").doc("msg_1").update({
      reactions: { "🔥": [BOB_UID] },
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Bob cannot rewrite Alice's message text
  await assertFails(
    bob.collection("channels").doc("general").collection("messages").doc("msg_1").update({
      text: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid channel
  await assertFails(
    alice.collection("channels").doc("secret").collection("messages").doc("msg_2").set({
      channelId: "secret",
      userId: ALICE_UID,
      username: "AliceZA",
      text: "Nope",
      removed: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Zero-rated directory and shared configs enforce pending submission and admin verification", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const adminUnverified = testEnv.authenticatedContext("admin_fake", { email: ADMIN_EMAIL, email_verified: false }).firestore();
  const adminVerified = testEnv.authenticatedContext("admin_real", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = new Date(Date.now() - 2000);

  // Alice submits PENDING zero-rated suggestion
  await assertSucceeds(
    alice.collection("zero_rated_sites").doc("site_1").set({
      domain: "example.gov.za",
      name: "Gov Portal",
      carrier: "MTN",
      category: "Government",
      verificationStatus: "PENDING",
      officialSource: "https://example.gov.za",
      submittedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice cannot self-verify
  await assertFails(
    alice.collection("zero_rated_sites").doc("site_2").set({
      domain: "fake.co.za",
      name: "Fake Free",
      carrier: "Vodacom",
      category: "Education",
      verificationStatus: "VERIFIED",
      officialSource: "self",
      submittedBy: ALICE_UID,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Spoofed unverified admin email cannot verify
  await assertFails(
    adminUnverified.collection("zero_rated_sites").doc("site_1").update({
      verificationStatus: "VERIFIED",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Verified admin CAN approve
  await assertSucceeds(
    adminVerified.collection("zero_rated_sites").doc("site_1").update({
      verificationStatus: "VERIFIED",
      lastVerifiedDate: "2026-12-19",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("User saved_hosts and reports remain strictly isolated", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const admin = testEnv.authenticatedContext("admin_real", { email: ADMIN_EMAIL, email_verified: true }).firestore();
  const ts = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("saved_hosts").doc("h_1").set({
      userId: ALICE_UID,
      host: "cloudflare.com",
      port: 443,
      connectionType: "HTTPS",
      lastStatus: "ALIVE",
      lastLatencyMs: 42,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bob.collection("users").doc(ALICE_UID).collection("saved_hosts").get());

  await assertSucceeds(
    alice.collection("reports").doc("rep_1").set({
      reporterId: ALICE_UID,
      targetType: "MESSAGE",
      targetId: "msg_1",
      reason: "Spam link",
      status: "OPEN",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  await assertFails(bob.collection("reports").get());
  await assertSucceeds(admin.collection("reports").get());
});
