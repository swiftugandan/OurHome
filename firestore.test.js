const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_1";
const BOB_UID = "bob_uid_2";
const CAROL_UID = "carol_uid_3";
const HOUSEHOLD_ID = "hh_swift_1";
const INVITE_CODE = "OH7K4M";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msOffset = 2000) {
  return new Date(Date.now() - msOffset);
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

test("Unauthenticated user cannot read or write any collection", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("households").get());
  await assertFails(unauthDb.collection("household_invites").doc(INVITE_CODE).get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("households").doc(HOUSEHOLD_ID).set({
      name: "Rogue Home",
    })
  );
});

test("User profile is strictly isolated to owner", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = pastDate();

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Swift",
      email: "alice@example.com",
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      displayName: "Hacked",
      updatedAt: pastDate(500),
    })
  );
});

test("Owner creates household, invite, member, provider, beneficiary, and item with full rule parity", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = pastDate(5000);

  await assertSucceeds(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).set({
      name: "The Swift Family",
      inviteCode: INVITE_CODE,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      adminUids: [ALICE_UID],
      sheetSyncEnabled: true,
      inactivityReminderHours: 72,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb.collection("household_invites").doc(INVITE_CODE).set({
      inviteCode: INVITE_CODE,
      householdId: HOUSEHOLD_ID,
      householdName: "The Swift Family",
      ownerId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("members")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Alice Swift",
        role: "ADMIN",
        memberUids: [ALICE_UID],
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("beneficiaries")
      .doc("ben_daniel")
      .set({
        name: "Daniel",
        type: "CHILD",
        memberUids: [ALICE_UID],
        createdBy: ALICE_UID,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("providers")
      .doc("prov_music")
      .set({
        name: "Music Teacher",
        category: "MUSIC_CREATIVE",
        portalUrl: "https://music.co.uk",
        contactEmail: "sarah@music.co.uk",
        vaultTag: "1Password > Music Teacher",
        referenceCode: "MT-4827",
        memberUids: [ALICE_UID],
        createdBy: ALICE_UID,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .doc("item_cello")
      .set({
        householdId: HOUSEHOLD_ID,
        moduleType: "TODO",
        title: "Book Daniel's cello practice",
        status: "NOT_STARTED",
        priority: "URGENT",
        category: "MUSIC_CREATIVE",
        assigneeUid: ALICE_UID,
        assigneeName: "Alice",
        beneficiaryName: "Daniel",
        providerName: "Music Teacher",
        reminderLeadHours: 2,
        goalProgressCurrent: 0,
        goalProgressTarget: 1,
        portalUrl: "https://music.co.uk",
        vaultTag: "1Password > Music Teacher",
        referenceCode: "MT-4827",
        instructionsMarkdown: "1. Log in\n2. Book slot",
        memberUids: [ALICE_UID],
        createdBy: ALICE_UID,
        createdAt: now,
        updatedAt: now,
      })
  );

  // Filtered query matching Kotlin repository succeeds
  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Unfiltered list query fails
  await assertFails(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .get()
  );

  // Partial status update succeeds
  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .doc("item_cello")
      .update({
        status: "IN_PROGRESS",
        updatedAt: pastDate(500),
      })
  );

  // Reject ghost @DocumentId 'id' field and immutable createdAt tampering
  await assertFails(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .doc("item_bad")
      .set({
        id: "item_bad",
        householdId: HOUSEHOLD_ID,
        moduleType: "TODO",
        title: "Bad doc",
        status: "NOT_STARTED",
        priority: "LOW",
        category: "GENERAL",
        beneficiaryName: "Whole Family",
        reminderLeadHours: 2,
        goalProgressCurrent: 0,
        goalProgressTarget: 1,
        memberUids: [ALICE_UID],
        createdBy: ALICE_UID,
        createdAt: now,
        updatedAt: now,
      })
  );

  await assertFails(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .doc("item_cello")
      .update({
        createdAt: pastDate(100),
        updatedAt: pastDate(100),
      })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .doc("item_cello")
      .update({
        status: "COMPLETED",
        updatedAt: new Date(Date.now() + 60000),
      })
  );
});

test("Invite code join flow, cross-household isolation, and Read-Only role enforcement", async () => {
  const now = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("households").doc(HOUSEHOLD_ID).set({
      name: "The Swift Family",
      inviteCode: INVITE_CODE,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      adminUids: [ALICE_UID],
      sheetSyncEnabled: true,
      inactivityReminderHours: 72,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("household_invites").doc(INVITE_CODE).set({
      inviteCode: INVITE_CODE,
      householdId: HOUSEHOLD_ID,
      householdName: "The Swift Family",
      ownerId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("members")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Alice",
        role: "ADMIN",
        memberUids: [ALICE_UID],
        createdAt: now,
        updatedAt: now,
      });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const carolDb = testEnv.authenticatedContext(CAROL_UID).firestore();

  // Carol (not a member) cannot read Alice's household
  await assertFails(carolDb.collection("households").doc(HOUSEHOLD_ID).get());
  await assertFails(carolDb.collection("household_invites").get());

  // Bob looks up exact 6-char invite code
  await assertSucceeds(bobDb.collection("household_invites").doc(INVITE_CODE).get());

  // Bob joins household adding only himself
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1000),
    })
  );

  // Bob cannot self-assign ADMIN role
  await assertFails(
    bobDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("members")
      .doc(BOB_UID)
      .set({
        userId: BOB_UID,
        displayName: "Bob",
        role: "ADMIN",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: pastDate(900),
        updatedAt: pastDate(900),
      })
  );

  // Bob creates his MEMBER profile
  await assertSucceeds(
    bobDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("members")
      .doc(BOB_UID)
      .set({
        userId: BOB_UID,
        displayName: "Bob",
        role: "MEMBER",
        memberUids: [ALICE_UID, BOB_UID],
        createdAt: pastDate(900),
        updatedAt: pastDate(900),
      })
  );

  // Alice downgrades Bob to READ_ONLY
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(
    aliceDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("members")
      .doc(BOB_UID)
      .update({
        role: "READ_ONLY",
        updatedAt: pastDate(500),
      })
  );

  // READ_ONLY Bob cannot create tasks
  await assertFails(
    bobDb
      .collection("households")
      .doc(HOUSEHOLD_ID)
      .collection("items")
      .doc("item_ro")
      .set({
        householdId: HOUSEHOLD_ID,
        moduleType: "TODO",
        title: "Unauthorized write",
        status: "NOT_STARTED",
        priority: "LOW",
        category: "GENERAL",
        beneficiaryName: "Whole Family",
        reminderLeadHours: 2,
        goalProgressCurrent: 0,
        goalProgressTarget: 1,
        memberUids: [ALICE_UID, BOB_UID],
        createdBy: BOB_UID,
        createdAt: pastDate(300),
        updatedAt: pastDate(300),
      })
  );
});

test("Join-time sync of starter docs & members, admin household edits, and member removal", async () => {
  const now = pastDate(5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("households").doc(HOUSEHOLD_ID).set({
      name: "The Swift Family",
      inviteCode: INVITE_CODE,
      ownerId: ALICE_UID,
      memberUids: [ALICE_UID],
      adminUids: [ALICE_UID],
      sheetSyncEnabled: true,
      inactivityReminderHours: 72,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("household_invites").doc(INVITE_CODE).set({
      inviteCode: INVITE_CODE,
      householdId: HOUSEHOLD_ID,
      householdName: "The Swift Family",
      ownerId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc(HOUSEHOLD_ID).collection("members").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      role: "ADMIN",
      memberUids: [ALICE_UID],
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc(HOUSEHOLD_ID).collection("beneficiaries").doc("whole_family").set({
      name: "Whole Family",
      type: "FAMILY",
      memberUids: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    });
    await db.collection("households").doc(HOUSEHOLD_ID).collection("providers").doc("starter_school").set({
      name: "School",
      category: "SCHOOL_CLUBS",
      memberUids: [ALICE_UID],
      createdBy: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  // Bob joins household
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(2000),
    })
  );
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("members").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      role: "MEMBER",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: pastDate(1900),
      updatedAt: pastDate(1900),
    })
  );

  // Bob can get Alice's member doc & deterministic starter docs and sync memberUids immediately
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("members").doc(ALICE_UID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1800),
    })
  );
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("beneficiaries").doc("whole_family").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1800),
    })
  );
  await assertSucceeds(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("providers").doc("starter_school").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastDate(1800),
    })
  );

  // Non-admin Bob cannot update household name or remove Alice
  await assertFails(
    bobDb.collection("households").doc(HOUSEHOLD_ID).update({
      name: "Bob's Home",
      inactivityReminderHours: 48,
      updatedAt: pastDate(1500),
    })
  );
  await assertFails(
    bobDb.collection("households").doc(HOUSEHOLD_ID).collection("members").doc(ALICE_UID).delete()
  );

  // Admin Alice can rename household and update inactivityReminderHours
  await assertSucceeds(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).update({
      name: "Swift & Co",
      inactivityReminderHours: 48,
      updatedAt: pastDate(1200),
    })
  );

  // Admin Alice cannot remove owner (herself) from members
  await assertFails(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).collection("members").doc(ALICE_UID).delete()
  );

  // Admin Alice can remove Bob from members and household memberUids
  await assertSucceeds(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).collection("members").doc(BOB_UID).delete()
  );
  await assertSucceeds(
    aliceDb.collection("households").doc(HOUSEHOLD_ID).update({
      memberUids: [ALICE_UID],
      updatedAt: pastDate(1000),
    })
  );
});
