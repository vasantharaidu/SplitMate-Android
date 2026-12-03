const { test, before, beforeEach, after } = require("node:test");
const fs = require("node:fs");
const path = require("node:path");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require("@firebase/rules-unit-testing");
const {
  doc,
  setDoc,
  getDoc,
  getDocs,
  updateDoc,
  deleteDoc,
  arrayUnion,
  arrayRemove,
  deleteField,
  collection,
  addDoc,
  writeBatch
} = require("firebase/firestore");

const PROJECT_ID = "demo-pangu-rules";
const RULES = fs.readFileSync(path.join(__dirname, "..", "firestore.rules"), "utf8");

let testEnv;
const groupId = "group-test";
const ownerUid = "owner-uid";
const memberUid = "member-uid";
const outsiderUid = "outsider-uid";
const otherUid = "other-uid";
const inviteToken = "a".repeat(64);

function groupData() {
  return {
    name: "Pangu test group",
    inviteCode: inviteToken,
    memberIds: [ownerUid, memberUid],
    memberNames: {
      [ownerUid]: "Owner",
      [memberUid]: "Member"
    },
    ownerUid,
    createdAt: Date.now(),
    categories: ["Food", "Travel"],
    formerMemberIds: [],
    lastMembershipEventId: ""
  };
}

async function seedGroup() {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "groups", groupId), groupData());
    await setDoc(doc(context.firestore(), "invites", inviteToken), { groupId, groupName: "Pangu test group", inviteCode: inviteToken });
  });
}

function db(uid) {
  return testEnv.authenticatedContext(uid).firestore();
}

async function createExpense(uid = ownerUid) {
  return addDoc(collection(db(uid), "groups", groupId, "expenses"), {
    title: "Dinner",
    amount: 120,
    paidBy: ownerUid,
    paidByName: "Owner",
    shares: {
      [ownerUid]: 60,
      [memberUid]: 60
    },
    category: "Food",
    createdAt: Date.now()
  });
}

async function createSettlement(uid = memberUid) {
  return addDoc(collection(db(uid), "groups", groupId, "settlements"), {
    fromUid: memberUid,
    fromName: "Member",
    toUid: ownerUid,
    toName: "Owner",
    amount: 50,
    recordedBy: uid,
    createdAt: Date.now()
  });
}

before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: { rules: RULES }
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
  await seedGroup();
});

after(async () => {
  await testEnv.cleanup();
});

test("owner can create a group containing only themselves", async () => {
  const ownerDb = db(ownerUid);
  await assertSucceeds(setDoc(doc(ownerDb, "groups", "new-group"), {
    name: "New group",
    inviteCode: inviteToken,
    memberIds: [ownerUid],
    memberNames: { [ownerUid]: "Owner" },
    ownerUid,
    createdAt: Date.now(),
    categories: [],
    formerMemberIds: [],
    lastMembershipEventId: ""
  }));
});

test("user cannot create a group with other members already inserted", async () => {
  await assertFails(setDoc(doc(db(ownerUid), "groups", "bad-group"), {
    name: "Bad group",
    inviteCode: inviteToken,
    memberIds: [ownerUid, outsiderUid],
    memberNames: { [ownerUid]: "Owner", [outsiderUid]: "Outsider" },
    ownerUid,
    categories: []
  }));
});

test("a user can join by adding only their own UID and display name", async () => {
  const joiningDb = db(outsiderUid);
  await assertSucceeds(updateDoc(doc(joiningDb, "groups", groupId), {
    memberIds: arrayUnion(outsiderUid),
    ["memberNames." + outsiderUid]: "New member"
  }));
});

test("any active member can atomically rotate a legacy invite token", async () => {
  const nextToken = "b".repeat(64);
  const clientDb = db(memberUid);
  const batch = writeBatch(clientDb);
  batch.update(doc(clientDb, "groups", groupId), { inviteCode: nextToken });
  batch.set(doc(clientDb, "invites", nextToken), {
    groupId,
    groupName: "Pangu test group",
    inviteCode: nextToken
  });
  batch.delete(doc(clientDb, "invites", inviteToken));
  await assertSucceeds(batch.commit());
});

test("an invite token cannot be changed without creating its matching invite document", async () => {
  await assertFails(updateDoc(doc(db(memberUid), "groups", groupId), {
    inviteCode: "b".repeat(64)
  }));
});

test("signed-in users cannot list or enumerate invitation tokens", async () => {
  await assertFails(getDocs(collection(db(ownerUid), "invites")));
});

test("a user cannot join when the group's invite token document is missing", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await deleteDoc(doc(context.firestore(), "invites", inviteToken));
  });
  await assertFails(updateDoc(doc(db(outsiderUid), "groups", groupId), {
    memberIds: arrayUnion(outsiderUid),
    ["memberNames." + outsiderUid]: "New member"
  }));
});

test("a user cannot add another user's UID when joining", async () => {
  const joiningDb = db(outsiderUid);
  await assertFails(updateDoc(doc(joiningDb, "groups", groupId), {
    memberIds: arrayUnion(otherUid, outsiderUid),
    ["memberNames." + outsiderUid]: "New member"
  }));
});

test("any current group member can create an expense", async () => {
  await assertSucceeds(createExpense(memberUid));
});

test("a non-member cannot create an expense", async () => {
  await assertFails(createExpense(outsiderUid));
});

test("a group member can record a settlement between current members", async () => {
  await assertSucceeds(createSettlement(memberUid));
});

test("a non-member cannot record a settlement", async () => {
  await assertFails(createSettlement(outsiderUid));
});

test("expense records cannot be edited or deleted by clients", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "groups", groupId, "expenses", "expense-1"), {
      title: "Dinner",
      amount: 120,
      paidBy: ownerUid,
      paidByName: "Owner",
      shares: { [ownerUid]: 60, [memberUid]: 60 },
      category: "Food",
      createdAt: Date.now()
    });
  });
  const ref = doc(db(ownerUid), "groups", groupId, "expenses", "expense-1");
  await assertFails(updateDoc(ref, { amount: 130 }));
  await assertFails(deleteDoc(ref));
});

test("settlement records cannot be edited or deleted by clients", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "groups", groupId, "settlements", "settlement-1"), {
      fromUid: memberUid,
      fromName: "Member",
      toUid: ownerUid,
      toName: "Owner",
      amount: 50,
      recordedBy: memberUid,
      createdAt: Date.now()
    });
  });
  const ref = doc(db(memberUid), "groups", groupId, "settlements", "settlement-1");
  await assertFails(updateDoc(ref, { amount: 55 }));
  await assertFails(deleteDoc(ref));
});

test("a group member can append categories without changing other group fields", async () => {
  await assertSucceeds(updateDoc(doc(db(memberUid), "groups", groupId), {
    categories: ["Food", "Travel", "Shopping"]
  }));
});

test("any active member can remove another member with an immutable audit event", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await updateDoc(doc(context.firestore(), "groups", groupId), {
      memberIds: [ownerUid, memberUid, otherUid],
      memberNames: { [ownerUid]: "Owner", [memberUid]: "Member", [otherUid]: "Observer" }
    });
  });
  const clientDb = db(memberUid);
  const batch = writeBatch(clientDb);
  const groupRef = doc(clientDb, "groups", groupId);
  const eventRef = doc(collection(clientDb, "groups", groupId, "memberEvents"));
  batch.update(groupRef, {
    memberIds: arrayRemove(ownerUid),
    ["memberNames." + ownerUid]: deleteField(),
    formerMemberIds: arrayUnion(ownerUid),
    lastMembershipEventId: eventRef.id
  });
  batch.set(eventRef, {
    action: "removed",
    actorUid: memberUid,
    actorName: "Member",
    targetUid: ownerUid,
    targetName: "Owner",
    createdAt: Date.now()
  });
  await assertSucceeds(batch.commit());
  await assertSucceeds(getDoc(doc(db(otherUid), "groups", groupId, "memberEvents", eventRef.id)));
  await assertFails(getDoc(doc(db(outsiderUid), "groups", groupId, "memberEvents", eventRef.id)));
});

test("any active member can re-add a previously removed member with an audit event", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await updateDoc(doc(context.firestore(), "groups", groupId), {
      formerMemberIds: [outsiderUid]
    });
  });
  const clientDb = db(memberUid);
  const batch = writeBatch(clientDb);
  const groupRef = doc(clientDb, "groups", groupId);
  const eventRef = doc(collection(clientDb, "groups", groupId, "memberEvents"));
  batch.update(groupRef, {
    memberIds: arrayUnion(outsiderUid),
    ["memberNames." + outsiderUid]: "Former member",
    formerMemberIds: arrayRemove(outsiderUid),
    lastMembershipEventId: eventRef.id
  });
  batch.set(eventRef, {
    action: "rejoined",
    actorUid: memberUid,
    actorName: "Member",
    targetUid: outsiderUid,
    targetName: "Former member",
    createdAt: Date.now()
  });
  await assertSucceeds(batch.commit());
});

test("membership changes without a matching audit event are rejected", async () => {
  await assertFails(updateDoc(doc(db(memberUid), "groups", groupId), {
    memberIds: arrayRemove(ownerUid),
    ["memberNames." + ownerUid]: deleteField(),
    formerMemberIds: arrayUnion(ownerUid),
    lastMembershipEventId: "missing-audit-event"
  }));
});

test("membership audit events cannot be edited or deleted", async () => {
  const clientDb = db(memberUid);
  const batch = writeBatch(clientDb);
  const groupRef = doc(clientDb, "groups", groupId);
  const eventRef = doc(collection(clientDb, "groups", groupId, "memberEvents"));
  batch.update(groupRef, {
    memberIds: arrayRemove(ownerUid),
    ["memberNames." + ownerUid]: deleteField(),
    formerMemberIds: arrayUnion(ownerUid),
    lastMembershipEventId: eventRef.id
  });
  batch.set(eventRef, {
    action: "removed",
    actorUid: memberUid,
    actorName: "Member",
    targetUid: ownerUid,
    targetName: "Owner",
    createdAt: Date.now()
  });
  await assertSucceeds(batch.commit());
  await assertFails(updateDoc(doc(db(memberUid), "groups", groupId, "memberEvents", eventRef.id), { targetName: "Tampered" }));
  await assertFails(deleteDoc(doc(db(memberUid), "groups", groupId, "memberEvents", eventRef.id)));
});

test("a group member cannot delete the group", async () => {
  await assertFails(deleteDoc(doc(db(ownerUid), "groups", groupId)));
});

test("signed-in users can resolve the current invite-code document", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await setDoc(doc(context.firestore(), "invites", inviteToken), {
      groupId,
      groupName: "Pangu test group",
      inviteCode: inviteToken
    });
  });
  await assertSucceeds(getDoc(doc(db(outsiderUid), "invites", inviteToken)));
});


test("a non-member cannot read group expenses", async () => {
  await assertFails(getDoc(doc(db(outsiderUid), "groups", groupId, "expenses", "missing")));
});

test("an expense must include a share entry for every current member", async () => {
  await assertFails(addDoc(collection(db(ownerUid), "groups", groupId, "expenses"), {
    title: "Incomplete split",
    amount: 120,
    paidBy: ownerUid,
    paidByName: "Owner",
    shares: { [ownerUid]: 120 },
    category: "Food",
    createdAt: Date.now()
  }));
});

test("an expense cannot contain unexpected fields", async () => {
  await assertFails(addDoc(collection(db(ownerUid), "groups", groupId, "expenses"), {
    title: "Unexpected field",
    amount: 120,
    paidBy: ownerUid,
    paidByName: "Owner",
    shares: { [ownerUid]: 60, [memberUid]: 60 },
    category: "Food",
    createdAt: Date.now(),
    admin: true
  }));
});

test("a settlement cannot include a non-member as recipient", async () => {
  await assertFails(addDoc(collection(db(memberUid), "groups", groupId, "settlements"), {
    fromUid: memberUid,
    fromName: "Member",
    toUid: outsiderUid,
    toName: "Outsider",
    amount: 50,
    recordedBy: memberUid,
    createdAt: Date.now()
  }));
});

test("a settlement cannot contain unexpected fields", async () => {
  await assertFails(addDoc(collection(db(memberUid), "groups", groupId, "settlements"), {
    fromUid: memberUid,
    fromName: "Member",
    toUid: ownerUid,
    toName: "Owner",
    amount: 50,
    recordedBy: memberUid,
    createdAt: Date.now(),
    admin: true
  }));
});

test("members cannot grow the category list beyond 50 entries", async () => {
  const categories = ["Food", "Travel", ...Array.from({ length: 49 }, (_, i) => `Category ${i}`)];
  await assertFails(updateDoc(doc(db(memberUid), "groups", groupId), { categories }));
});
