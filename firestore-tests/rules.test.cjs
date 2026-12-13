const fs = require("node:fs");
const path = require("node:path");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require("@firebase/rules-unit-testing");
const {
  collection,
  doc,
  getDoc,
  getDocs,
  setDoc,
  updateDoc,
  deleteDoc,
  serverTimestamp,
  writeBatch
} = require("firebase/firestore");

const PROJECT_ID = "demo-pangu";
const GROUP_ID = "group-1";
const INVITE_CODE = "invite-current";
let testEnv;

function groupRef(db) {
  return doc(db, "groups", GROUP_ID);
}

function eventData(action, actorUid, targetUid, eventId) {
  return {
    action,
    actorUid,
    actorName: actorUid === "owner" ? "Owner" : "Member",
    targetUid,
    targetName: targetUid === "member" ? "Member" : targetUid,
    ...(action === "rejoined" ? {} : { reason: "Approved membership change" }),
    createdAt: Date.now()
  };
}

async function seed() {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(groupRef(db), {
      name: "Test group",
      inviteCode: INVITE_CODE,
      memberIds: ["owner", "member"],
      memberNames: { owner: "Owner", member: "Member" },
      ownerUid: "owner",
      formerMemberIds: ["former"],
      lastMembershipEventId: ""
    });
    await setDoc(doc(db, "invites", INVITE_CODE), {
      groupId: GROUP_ID,
      groupName: "Test group",
      inviteCode: INVITE_CODE
    });
    await setDoc(doc(db, "invites", "invite-old"), {
      groupId: GROUP_ID,
      groupName: "Test group",
      inviteCode: "invite-old"
    });
  });
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules: fs.readFileSync(path.join(__dirname, "..", "firestore.rules"), "utf8")
    }
  });
});

beforeEach(async () => seed());
after(async () => {
  if (testEnv) await testEnv.cleanup();
});

describe("Pangu Firestore authorization", () => {
  it("allows current members to read their group", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertSucceeds(getDoc(groupRef(db)));
  });

  it("denies non-members access to group documents", async () => {
    const db = testEnv.authenticatedContext("outsider").firestore();
    await assertFails(getDoc(groupRef(db)));
  });

  it("allows the verified system administrator to read group and settlement audit data", async () => {
    const db = testEnv.authenticatedContext("admin-uid", {
      email: "vasantharaidu@gmail.com",
      email_verified: true
    }).firestore();
    await assertSucceeds(getDoc(groupRef(db)));
    await assertSucceeds(getDoc(doc(db, "groups", GROUP_ID, "settlements", "audit-settlement")));
  });

  it("keeps a separate immutable admin cleanup audit log", async () => {
    const adminDb = testEnv.authenticatedContext("admin-uid", {
      email: "vasantharaidu@gmail.com", email_verified: true
    }).firestore();
    const log = doc(adminDb, "adminAuditLogs", "cleanup-1");
    await assertSucceeds(setDoc(log, {
      scope: "system", groupId: "", reason: "Approved full system wipe",
      actorUid: "admin-uid", actorEmail: "vasantharaidu@gmail.com",
      deletedCount: 12, createdAt: serverTimestamp()
    }));
    await assertSucceeds(getDoc(log));
    await assertFails(updateDoc(log, { reason: "changed" }));
    await assertFails(deleteDoc(log));
    const memberDb = testEnv.authenticatedContext("owner").firestore();
    await assertFails(getDocs(collection(memberDb, "adminAuditLogs")));
    await assertFails(setDoc(doc(memberDb, "adminAuditLogs", "fake"), {
      scope: "system", groupId: "", reason: "Fake admin operation",
      actorUid: "owner", actorEmail: "owner@example.com",
      deletedCount: 1, createdAt: serverTimestamp()
    }));
  });

  it("permits verified admin deletion across the current Firestore data model only", async () => {
    await testEnv.withSecurityRulesDisabled(async (context) => {
      const db = context.firestore();
      await setDoc(doc(db, "groups", GROUP_ID, "messages", "m1"), { text: "x" });
      await setDoc(doc(db, "groups", GROUP_ID, "memberEvents", "e1"), { action: "left" });
      await setDoc(doc(db, "groups", GROUP_ID, "expenses", "expense1"), { title: "x" });
      await setDoc(doc(db, "groups", GROUP_ID, "expenseEvents", "ee1"), { action: "deleted" });
      await setDoc(doc(db, "groups", GROUP_ID, "activityEvents", "a1"), { note: "x" });
      await setDoc(doc(db, "groups", GROUP_ID, "notificationReads", "owner"), { uid: "owner" });
      await setDoc(doc(db, "groups", GROUP_ID, "reminderSchedules", "r1"), { createdBy: "owner" });
      await setDoc(doc(db, "groups", GROUP_ID, "settlements", "s1"), { status: "confirmed" });
      await setDoc(doc(db, "invites", INVITE_CODE, "claims", "member"), { uid: "member" });
      await setDoc(doc(db, "users", "profile-member"), { uid: "profile-member" });
    });
    const adminDb = testEnv.authenticatedContext("admin-uid", {
      email: "vasantharaidu@gmail.com", email_verified: true
    }).firestore();
    await assertSucceeds(getDocs(collection(adminDb, "invites")));
    await assertSucceeds(getDocs(collection(adminDb, "invites", INVITE_CODE, "claims")));
    const targets = [
      ["groups/" + GROUP_ID + "/messages", "m1"],
      ["groups/" + GROUP_ID + "/memberEvents", "e1"],
      ["groups/" + GROUP_ID + "/expenses", "expense1"],
      ["groups/" + GROUP_ID + "/expenseEvents", "ee1"],
      ["groups/" + GROUP_ID + "/activityEvents", "a1"],
      ["groups/" + GROUP_ID + "/notificationReads", "owner"],
      ["groups/" + GROUP_ID + "/reminderSchedules", "r1"],
      ["groups/" + GROUP_ID + "/settlements", "s1"],
      ["invites/" + INVITE_CODE + "/claims", "member"],
      ["invites", INVITE_CODE],
      ["users", "profile-member"]
    ];
    for (const [path, id] of targets) await assertSucceeds(deleteDoc(doc(adminDb, path, id)));
    await assertSucceeds(deleteDoc(doc(adminDb, "groups", GROUP_ID)));
    const unverifiedDb = testEnv.authenticatedContext("admin-uid", {
      email: "vasantharaidu@gmail.com", email_verified: false
    }).firestore();
    await assertFails(deleteDoc(doc(unverifiedDb, "groups", GROUP_ID)));
    const memberDb = testEnv.authenticatedContext("member").firestore();
    await assertFails(getDocs(collection(memberDb, "invites", INVITE_CODE, "claims")));
    await assertFails(deleteDoc(doc(memberDb, "groups", GROUP_ID)));
    await assertFails(deleteDoc(doc(memberDb, "groups", GROUP_ID, "settlements", "s1")));
    await assertFails(deleteDoc(doc(memberDb, "users", "profile-member")));
  });

  it("does not grant the system administrator ordinary group financial write access", async () => {
    const db = testEnv.authenticatedContext("admin-uid", {
      email: "vasantharaidu@gmail.com",
      email_verified: true
    }).firestore();
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "settlements", "admin-created"), {
      fromUid: "member", fromName: "Member", toUid: "owner", toName: "Owner",
      amount: 100, recordedBy: "admin-uid", requestedByUid: "admin-uid",
      status: "pending", createdAt: Date.now()
    }));
  });

  it("denies joining without an invitation claim", async () => {
    const db = testEnv.authenticatedContext("new-user").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["owner", "member", "new-user"],
      memberNames: { owner: "Owner", member: "Member", "new-user": "New user" }
    });
    await assertFails(batch.commit());
  });

  it("allows a UID-bound claim for the current invite without changing membership", async () => {
    const db = testEnv.authenticatedContext("new-user").firestore();
    await assertSucceeds(setDoc(doc(db, "invites", INVITE_CODE, "claims", "new-user"), {
      groupId: GROUP_ID,
      uid: "new-user",
      createdAt: Date.now()
    }));
    let memberIds = [];
    await testEnv.withSecurityRulesDisabled(async (context) => {
      const group = await getDoc(groupRef(context.firestore()));
      memberIds = group.data().memberIds;
    });
    if (memberIds.includes("new-user")) {
      throw new Error("Creating an invite claim must not itself join the group");
    }
  });

  it("allows joining with a claim for the current invitation in the same batch", async () => {
    const db = testEnv.authenticatedContext("new-user").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["owner", "member", "new-user"],
      memberNames: { owner: "Owner", member: "Member", "new-user": "New user" }
    });
    batch.set(doc(db, "invites", INVITE_CODE, "claims", "new-user"), {
      groupId: GROUP_ID,
      uid: "new-user",
      createdAt: Date.now()
    });
    await assertSucceeds(batch.commit());
  });

  it("denies a claim against a rotated or stale invitation", async () => {
    const db = testEnv.authenticatedContext("new-user").firestore();
    await assertFails(setDoc(doc(db, "invites", "invite-old", "claims", "new-user"), {
      groupId: GROUP_ID,
      uid: "new-user",
      createdAt: Date.now()
    }));
  });

  it("denies member removal when the audit event is missing", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    await assertFails(setDoc(groupRef(db), {
      name: "Test group",
      inviteCode: INVITE_CODE,
      memberIds: ["owner"],
      memberNames: { owner: "Owner" },
      ownerUid: "owner",
      formerMemberIds: ["former", "member"],
      lastMembershipEventId: "missing-event"
    }));
  });

  it("allows removal when the exact target and event are committed atomically", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["owner"],
      memberNames: { owner: "Owner" },
      formerMemberIds: ["former", "member"],
      lastMembershipEventId: "remove-event"
    });
    batch.set(doc(db, "groups", GROUP_ID, "memberEvents", "remove-event"),
      eventData("removed", "owner", "member"));
    await assertSucceeds(batch.commit());
  });

  it("denies a member from removing the group owner", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["member"],
      memberNames: { member: "Member" },
      formerMemberIds: ["former", "owner"],
      lastMembershipEventId: "remove-owner-event"
    });
    batch.set(doc(db, "groups", GROUP_ID, "memberEvents", "remove-owner-event"),
      eventData("removed", "member", "owner"));
    await assertFails(batch.commit());
  });

  it("allows rejoining a former member with the matching audit event", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["owner", "member", "former"],
      memberNames: { owner: "Owner", member: "Member", former: "Former" },
      formerMemberIds: [],
      lastMembershipEventId: "rejoin-event"
    });
    batch.set(doc(db, "groups", GROUP_ID, "memberEvents", "rejoin-event"),
      eventData("rejoined", "owner", "former"));
    await assertSucceeds(batch.commit());
  });

  it("allows a non-owner to leave with the matching event and unchanged owner", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["owner"],
      memberNames: { owner: "Owner" },
      formerMemberIds: ["former", "member"],
      ownerUid: "owner",
      lastMembershipEventId: "member-leave-event"
    });
    batch.set(doc(db, "groups", GROUP_ID, "memberEvents", "member-leave-event"),
      eventData("left", "member", "member"));
    await assertSucceeds(batch.commit());
  });

  it("allows an owner to leave only while transferring ownership atomically", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["member"],
      memberNames: { member: "Member" },
      formerMemberIds: ["former", "owner"],
      ownerUid: "member",
      lastMembershipEventId: "owner-leave-event"
    });
    batch.set(doc(db, "groups", GROUP_ID, "memberEvents", "owner-leave-event"),
      eventData("left", "owner", "owner"));
    await assertSucceeds(batch.commit());
  });

  it("denies an owner leaving without transferring ownership", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      memberIds: ["member"],
      memberNames: { member: "Member" },
      formerMemberIds: ["former", "owner"],
      ownerUid: "owner",
      lastMembershipEventId: "bad-owner-leave-event"
    });
    batch.set(doc(db, "groups", GROUP_ID, "memberEvents", "bad-owner-leave-event"),
      eventData("left", "owner", "owner"));
    await assertFails(batch.commit());
  });
 
  it("allows a signed-in user to get an invite but denies invite enumeration", async () => {
    const db = testEnv.authenticatedContext("outsider").firestore();
    await assertSucceeds(getDoc(doc(db, "invites", INVITE_CODE)));
    await assertFails(getDocs(collection(db, "invites")));
  });

  it("allows the owner to rotate an invitation atomically", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), { inviteCode: "invite-next" });
    batch.set(doc(db, "invites", "invite-next"), {
      groupId: GROUP_ID, groupName: "Test group", inviteCode: "invite-next"
    });
    batch.delete(doc(db, "invites", INVITE_CODE));
    await assertSucceeds(batch.commit());
  });

  it("denies a non-owner from rotating an invitation", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), { inviteCode: "invite-next" });
    batch.set(doc(db, "invites", "invite-next"), {
      groupId: GROUP_ID, groupName: "Test group", inviteCode: "invite-next"
    });
    batch.delete(doc(db, "invites", INVITE_CODE));
    await assertFails(batch.commit());
  });

  it("denies standalone or spoofed membership audit events", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "memberEvents", "fake-event"),
      eventData("removed", "owner", "former")));
  });

  it("allows a group member to create an expense for current members", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertSucceeds(setDoc(doc(db, "groups", GROUP_ID, "expenses", "expense-1"), {
      title: "Dinner", amount: 100, paidBy: "member", paidByName: "Member",
      shares: { owner: 50, member: 50 }, category: "Food", createdAt: Date.now()
    }));
  });

  it("allows a member to edit an expense date and write an immutable edit event", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    const expenseRef = doc(db, "groups", GROUP_ID, "expenses", "expense-edit");
    await assertSucceeds(setDoc(expenseRef, {
      title: "Dinner", amount: 100, paidBy: "member", paidByName: "Member",
      shares: { owner: 50, member: 50 }, category: "Food", createdAt: 1700000000000
    }));
    const editedAt = 1700000000000 + 86400000;
    const batch = writeBatch(db);
    batch.update(expenseRef, {
      title: "Dinner", amount: 100, paidBy: "owner", paidByName: "Owner",
      shares: { owner: 50, member: 50 }, category: "Food", createdAt: editedAt
    });
    batch.set(doc(db, "groups", GROUP_ID, "expenseEvents", "expense-edit-event"), {
      action: "edited", actorUid: "member", actorName: "Member",
      expenseId: "expense-edit", expenseTitle: "Dinner", amount: 100,
      category: "Food", before: { createdAt: 1700000000000 },
      after: { createdAt: editedAt }, createdAt: Date.now()
    });
    await assertSucceeds(batch.commit());
  });

  it("denies an expense containing a non-member share", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "expenses", "expense-bad"), {
      title: "Dinner", amount: 100, paidBy: "member", paidByName: "Member",
      shares: { owner: 50, member: 25, outsider: 25 }, category: "Food", createdAt: Date.now()
    }));
  });

  it("allows a member to record a settlement between current members", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertSucceeds(setDoc(doc(db, "groups", GROUP_ID, "settlements", "settlement-1"), {
      fromUid: "member", fromName: "Member", toUid: "owner", toName: "Owner",
      amount: 25, recordedBy: "member", requestedByUid: "member",
      status: "pending", createdAt: Date.now()
    }));
  });

  it("denies a settlement with a spoofed recorder", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "settlements", "settlement-bad"), {
      fromUid: "member", fromName: "Member", toUid: "owner", toName: "Owner",
      amount: 25, recordedBy: "owner", requestedByUid: "member",
      status: "pending", createdAt: Date.now()
    }));
  });

  it("allows a member to create a group-wide private-balance reminder schedule", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertSucceeds(setDoc(doc(db, "groups", GROUP_ID, "reminderSchedules", "schedule-group"), {
      createdBy: "member", targetType: "group", targetUid: "",
      recurrence: "weekly", intervalDays: 7, dayOfMonth: 1,
      hour: 9, minute: 0, nextDueAt: Date.now() + 86400000,
      active: true, createdAt: Date.now()
    }));
  });

  it("allows a member to schedule an individual reminder only for a group member", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    await assertSucceeds(setDoc(doc(db, "groups", GROUP_ID, "reminderSchedules", "schedule-one"), {
      createdBy: "owner", targetType: "individual", targetUid: "member",
      recurrence: "every_15_days", intervalDays: 15, dayOfMonth: 1,
      hour: 2, minute: 0, nextDueAt: Date.now() + 86400000,
      active: true, createdAt: Date.now()
    }));
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "reminderSchedules", "schedule-outsider"), {
      createdBy: "owner", targetType: "individual", targetUid: "outsider",
      recurrence: "weekly", intervalDays: 7, dayOfMonth: 1,
      hour: 9, minute: 0, nextDueAt: Date.now() + 86400000,
      active: true, createdAt: Date.now()
    }));
  });

  it("denies outsiders from reading or creating reminder schedules", async () => {
    const db = testEnv.authenticatedContext("outsider").firestore();
    await assertFails(getDoc(doc(db, "groups", GROUP_ID, "reminderSchedules", "schedule-group")));
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "reminderSchedules", "outsider-schedule"), {
      createdBy: "outsider", targetType: "group", targetUid: "",
      recurrence: "weekly", intervalDays: 7, dayOfMonth: 1,
      hour: 9, minute: 0, nextDueAt: Date.now() + 86400000,
      active: true, createdAt: Date.now()
    }));
  });

  it("lets only the schedule creator pause or edit a reminder schedule", async () => {
    const ownerDb = testEnv.authenticatedContext("owner").firestore();
    const ref = doc(ownerDb, "groups", GROUP_ID, "reminderSchedules", "owned-schedule");
    await assertSucceeds(setDoc(ref, {
      createdBy: "owner", targetType: "group", targetUid: "",
      recurrence: "weekly", intervalDays: 7, dayOfMonth: 1,
      hour: 9, minute: 0, nextDueAt: Date.now() + 86400000,
      active: true, createdAt: Date.now()
    }));
    await assertSucceeds(updateDoc(ref, { active: false }));
    await assertSucceeds(updateDoc(ref, { active: true, recurrence: "custom_interval", intervalDays: 15 }));
    const memberDb = testEnv.authenticatedContext("member").firestore();
    await assertFails(updateDoc(doc(memberDb, "groups", GROUP_ID, "reminderSchedules", "owned-schedule"), { active: false }));
  });

  it("allows current group members to send and read chat text", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    const message = {
      id: "chat-text-1", type: "text", senderUid: "member",
      senderName: "Member", createdAt: Date.now(), isPending: true,
      text: "Hello group"
    };
    await assertSucceeds(setDoc(doc(db, "groups", GROUP_ID, "messages", "chat-text-1"), message));
  });

  it("denies outsiders from sending group chat messages", async () => {
    const db = testEnv.authenticatedContext("outsider").firestore();
    await assertFails(setDoc(doc(db, "groups", GROUP_ID, "messages", "chat-outside"), {
      id: "chat-outside", type: "text", senderUid: "outsider",
      senderName: "Outsider", createdAt: Date.now(), isPending: true,
      text: "Not a member"
    }));
  });

  it("allows an expense chat message only with its atomic group ledger update", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    const batch = writeBatch(db);
    batch.update(groupRef(db), {
      netBalances: { owner: 5000, member: -5000 },
      totalSpendPaise: 10000,
      processedTransactions: { "chat-expense-1": true },
      lastExpenseMessageId: "chat-expense-1"
    });
    batch.set(doc(db, "groups", GROUP_ID, "messages", "chat-expense-1"), {
      id: "chat-expense-1", type: "expense_split", senderUid: "member",
      senderName: "Member", createdAt: Date.now(), isPending: false,
      title: "Dinner", totalPaise: 10000, payerUid: "member",
      payerName: "Member", category: "Food", items: [],
      sharesPaise: { owner: 5000, member: 5000 }, approvalStatus: "approved"
    });
    await assertSucceeds(batch.commit());
  });

  it("allows a user to create and read only their own profile", async () => {
    const db = testEnv.authenticatedContext("profile-owner").firestore();
    const profile = {
      uid: "profile-owner",
      displayName: "Profile Owner",
      email: "owner@example.com",
      mobileNumber: "+919876543210",
      mobileVerified: false,
      dateOfBirth: "1995-08-21",
      emailVerified: false,
      createdAt: Date.now(),
      updatedAt: Date.now()
    };
    await assertSucceeds(setDoc(doc(db, "users", "profile-owner"), profile));
    await assertSucceeds(getDoc(doc(db, "users", "profile-owner")));
    await assertFails(getDoc(doc(db, "users", "another-user")));
  });


  it("allows a profile owner to save a valid optional UPI ID", async () => {
    const db = testEnv.authenticatedContext("upi-owner").firestore();
    const profile = {
      uid: "upi-owner",
      displayName: "UPI Owner",
      email: "upi@example.com",
      mobileNumber: "",
      mobileVerified: false,
      dateOfBirth: "",
      upiId: "owner.name@bank",
      emailVerified: false,
      createdAt: Date.now(),
      updatedAt: Date.now()
    };
    await assertSucceeds(setDoc(doc(db, "users", "upi-owner"), profile));
  });

  it("allows a profile owner to leave UPI unset or blank", async () => {
    const db = testEnv.authenticatedContext("no-upi").firestore();
    const profile = {
      uid: "no-upi",
      displayName: "No UPI",
      email: "no-upi@example.com",
      mobileNumber: "",
      mobileVerified: false,
      dateOfBirth: "",
      emailVerified: false,
      createdAt: Date.now(),
      updatedAt: Date.now()
    };
    await assertSucceeds(setDoc(doc(db, "users", "no-upi"), profile));
    await assertSucceeds(setDoc(doc(db, "users", "no-upi"), { upiId: "" }, { merge: true }));
  });

  it("rejects malformed UPI IDs and prevents another user changing them", async () => {
    const ownerDb = testEnv.authenticatedContext("upi-guard").firestore();
    const profile = {
      uid: "upi-guard",
      displayName: "UPI Guard",
      email: "guard@example.com",
      mobileNumber: "",
      mobileVerified: false,
      dateOfBirth: "",
      upiId: "not-a-valid-handle",
      emailVerified: false,
      createdAt: Date.now(),
      updatedAt: Date.now()
    };
    await assertFails(setDoc(doc(ownerDb, "users", "upi-guard"), profile));
    await testEnv.withSecurityRulesDisabled(async (context) => {
      await setDoc(doc(context.firestore(), "users", "upi-guard"), {
        uid: "upi-guard",
        displayName: "UPI Guard",
        email: "guard@example.com",
        mobileNumber: "",
        mobileVerified: false,
        dateOfBirth: "",
        emailVerified: false,
        createdAt: Date.now(),
        updatedAt: Date.now()
      });
    });
    const outsiderDb = testEnv.authenticatedContext("intruder").firestore();
    await assertFails(setDoc(doc(outsiderDb, "users", "upi-guard"), { upiId: "intruder@bank" }, { merge: true }));
  });

  it("denies creating or reading another user's profile", async () => {
    const db = testEnv.authenticatedContext("profile-outsider").firestore();
    await assertFails(setDoc(doc(db, "users", "profile-owner"), {
      uid: "profile-owner",
      displayName: "Spoofed",
      email: "owner@example.com",
      mobileNumber: "",
      mobileVerified: false,
      dateOfBirth: "",
      emailVerified: false,
      createdAt: Date.now(),
      updatedAt: Date.now()
    }));
    await assertFails(getDoc(doc(db, "users", "profile-owner")));
  });
});
