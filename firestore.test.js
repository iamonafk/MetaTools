import { describe, it, before, after, beforeEach } from "node:test";
import fs from "node:fs";
import { createRequire } from "node:module";

const require = createRequire(import.meta.url);
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails,
} = require("@firebase/rules-unit-testing");

const DB_ID = "ai-studio-android-metatool-75ca9eb4-dcde-4a31-a0b9-818e7f6336c3";
const PROJECT_ID = "gen-lang-client-0664477200";
const RULES = fs.readFileSync("firestore.rules", "utf8");

let testEnv;

function ts(msOffset = 0) {
  return new Date(Date.now() + msOffset);
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      databaseId: DB_ID,
      rules: RULES,
    },
  });
});

after(async () => {
  await testEnv.cleanup();
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

describe("MetaTools Direct Firestore Security Rules", () => {
  it("denies unauthenticated access to profiles, usernames, and conversations", async () => {
    const anonDb = testEnv.unauthenticatedContext().firestore();
    await assertFails(anonDb.collection("publicProfiles").doc("alice").get());
    await assertFails(anonDb.collection("usernames").doc("alice").get());
    await assertFails(anonDb.collection("conversations").doc("alice_bob").get());
    await assertFails(
      anonDb.collection("publicProfiles").doc("alice").set({
        username: "alice",
        displayName: "Alice",
        visibility: "PUBLIC",
        discoverable: true,
        deactivated: false,
        createdAt: ts(-1000),
        updatedAt: ts(-1000),
      })
    );
  });

  it("allows owner to create non-PII public profile and rejects shadow/PII fields or future timestamps", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const valid = {
      username: "alice_dev",
      displayName: "Alice",
      bio: "Hello",
      visibility: "PUBLIC",
      discoverable: true,
      deactivated: false,
      createdAt: ts(-1000),
      updatedAt: ts(-1000),
    };
    await assertSucceeds(aliceDb.collection("publicProfiles").doc("alice").set(valid));
    await assertFails(
      aliceDb.collection("publicProfiles").doc("alice").set({
        ...valid,
        email: "alice@example.com",
      })
    );
    await assertFails(
      aliceDb.collection("publicProfiles").doc("alice").set({
        ...valid,
        updatedAt: ts(60_000),
      })
    );

    const bobDb = testEnv.authenticatedContext("bob").firestore();
    await assertFails(
      bobDb.collection("publicProfiles").doc("alice").update({ displayName: "Hacked", updatedAt: ts(-500) })
    );
    await assertSucceeds(
      bobDb.collection("publicProfiles").where("discoverable", "==", true).where("deactivated", "==", false).get()
    );
  });

  it("enforces username reservation uniqueness and blocks listing", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    await assertSucceeds(
      aliceDb.collection("usernames").doc("alice.one").set({ ownerUid: "alice", updatedAt: ts(-1000) })
    );
    await assertFails(
      bobDb.collection("usernames").doc("alice.one").set({ ownerUid: "bob", updatedAt: ts(-1000) })
    );
    await assertFails(bobDb.collection("usernames").get());
    await assertSucceeds(aliceDb.collection("usernames").doc("alice.one").delete());
  });

  it("isolates private settings, blocks, and security events per user", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    await assertSucceeds(
      aliceDb.collection("users").doc("alice").collection("private").doc("settings").set({
        preferencesCount: 1024,
        minorSafeMode: true,
        updatedAt: ts(-1000),
      })
    );
    await assertFails(bobDb.collection("users").doc("alice").collection("private").doc("settings").get());
    await assertFails(bobDb.collection("users").doc("alice").collection("blocks").doc("charlie").set({
      blockedUid: "charlie",
      createdAt: ts(-1000),
    }));
    await assertSucceeds(aliceDb.collection("users").doc("alice").collection("blocks").doc("charlie").set({
      blockedUid: "charlie",
      createdAt: ts(-1000),
    }));
  });

  it("protects conversations and messages for members only and allows filtered list queries", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    const eveDb = testEnv.authenticatedContext("eve").firestore();

    const cid = "alice_bob";
    await assertSucceeds(
      aliceDb.collection("conversations").doc(cid).set({
        type: "DIRECT",
        memberUids: ["alice", "bob"],
        requestState: "ACCEPTED",
        initiatorUid: "alice",
        createdAt: ts(-2000),
        updatedAt: ts(-2000),
      })
    );

    await assertFails(eveDb.collection("conversations").doc(cid).get());
    await assertSucceeds(aliceDb.collection("conversations").where("memberUids", "array-contains", "alice").get());
    await assertFails(eveDb.collection("conversations").get());

    const msgRef = aliceDb.collection("conversations").doc(cid).collection("messages").doc("msg_1");
    await assertSucceeds(
      msgRef.set({
        conversationId: cid,
        memberUids: ["alice", "bob"],
        senderUid: "alice",
        type: "TEXT",
        text: "Hello Bob",
        status: "SENT",
        createdAt: ts(-1000),
        updatedAt: ts(-1000),
      })
    );

    // Bob can list with matching filter, read, react, and mark read
    await assertSucceeds(
      bobDb.collection("conversations").doc(cid).collection("messages")
        .where("memberUids", "array-contains", "bob").get()
    );
    await assertSucceeds(
      bobDb.collection("conversations").doc(cid).collection("messages").doc("msg_1").update({
        reactions: { bob: "👍" },
        updatedAt: ts(-500),
      })
    );
    // Bob cannot edit Alice's text
    await assertFails(
      bobDb.collection("conversations").doc(cid).collection("messages").doc("msg_1").update({
        text: "Tampered",
        edited: true,
        updatedAt: ts(-500),
      })
    );
    // Alice can edit her own text
    await assertSucceeds(
      msgRef.update({
        text: "Hello Bob!",
        edited: true,
        updatedAt: ts(-400),
      })
    );
    // Eve cannot read or write messages
    await assertFails(eveDb.collection("conversations").doc(cid).collection("messages").doc("msg_1").get());
    await assertFails(
      eveDb.collection("conversations").doc(cid).collection("messages").doc("msg_2").set({
        conversationId: cid,
        memberUids: ["alice", "bob"],
        senderUid: "eve",
        type: "TEXT",
        text: "Intruder",
        status: "SENT",
        createdAt: ts(-300),
        updatedAt: ts(-300),
      })
    );
  });

  it("enforces write-only abuse reports", async () => {
    const aliceDb = testEnv.authenticatedContext("alice").firestore();
    const bobDb = testEnv.authenticatedContext("bob").firestore();
    await assertSucceeds(
      aliceDb.collection("reports").doc("rep_1").set({
        reporterUid: "alice",
        reportedUid: "bob",
        reason: "SPAM",
        details: "Test report",
        createdAt: ts(-1000),
      })
    );
    await assertFails(bobDb.collection("reports").doc("rep_1").get());
    await assertFails(aliceDb.collection("reports").get());
    await assertFails(aliceDb.collection("reports").doc("rep_1").update({ details: "Edited" }));
  });
});
