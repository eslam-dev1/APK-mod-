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

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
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

test("Unauthenticated user: cannot read or write user profiles or sessions", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );
});

test("Authenticated owner: valid user profile create, partial update, and shadow-update rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Dev",
      email: "alice@example.com",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Partial update allowed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Updated",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject ghost field (shadow update)
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Admin",
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Future",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Authenticated user: cannot read or write another user's profile or sessions", async () => {
  const created = new Date(Date.now() - 10000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await db.collection("users").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      email: "bob@example.com",
      createdAt: created,
      updatedAt: created,
    });
    await db
      .collection("users")
      .doc(BOB_UID)
      .collection("sessions")
      .doc("session_1")
      .set({
        userId: BOB_UID,
        localSessionId: 1,
        title: "Bob App",
        projectTargetType: "web_app",
        filesCount: 3,
        createdAt: created,
        updatedAt: created,
      });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection("users").doc(BOB_UID).get());
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).collection("sessions").get()
  );
  await assertFails(
    aliceDb
      .collection("users")
      .doc(BOB_UID)
      .collection("sessions")
      .doc("session_1")
      .update({ title: "Hijacked", updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Authenticated owner: session, messages, and project files CRUD and schema guards", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Empty subcollection list query succeeds cleanly
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("sessions").get()
  );

  const sessionRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("sessions")
    .doc("session_1");

  // Create session (no "id" field)
  await assertSucceeds(
    sessionRef.set({
      userId: ALICE_UID,
      localSessionId: 1,
      title: "Todo Web App",
      projectTargetType: "web_app",
      filesCount: 3,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject extra @DocumentId "id" key
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("session_2")
      .set({
        id: "session_2",
        userId: ALICE_UID,
        localSessionId: 2,
        title: "Bad ID Field",
        projectTargetType: "web_app",
        filesCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Reject invalid projectTargetType enum
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("sessions")
      .doc("session_3")
      .set({
        userId: ALICE_UID,
        localSessionId: 3,
        title: "Invalid Target",
        projectTargetType: "ios_swift",
        filesCount: 0,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Update session
  await assertSucceeds(
    sessionRef.update({
      title: "Todo Web App v2",
      projectTargetType: "native_android",
      filesCount: 4,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Create & list message
  await assertSucceeds(
    sessionRef.collection("messages").doc("msg_1").set({
      userId: ALICE_UID,
      role: "user",
      content: "Build a todo app",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(sessionRef.collection("messages").get());

  // Reject invalid message role
  await assertFails(
    sessionRef.collection("messages").doc("msg_2").set({
      userId: ALICE_UID,
      role: "system_admin",
      content: "Invalid role",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Create, update & list project file
  await assertSucceeds(
    sessionRef.collection("files").doc("file_index_html").set({
      userId: ALICE_UID,
      path: "index.html",
      content: "<html><body>Hello</body></html>",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    sessionRef.collection("files").doc("file_index_html").update({
      path: "index.html",
      content: "<html><body>Updated</body></html>",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(sessionRef.collection("files").get());

  // Delete file & session
  await assertSucceeds(
    sessionRef.collection("files").doc("file_index_html").delete()
  );
  await assertSucceeds(sessionRef.delete());
});
