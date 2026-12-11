const fs = require("node:fs");
const path = require("node:path");
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require("@firebase/rules-unit-testing");
const { doc, setDoc, updateDoc, deleteDoc } = require("firebase/firestore");

const PROJECT_ID = "demo-pangu";
const GROUP_ID = "expense-edit-test";
let testEnv;

const groupRef = (db) => doc(db, "groups", GROUP_ID);
const expenseRef = (db) => doc(db, "groups", GROUP_ID, "expenses", "expense-1");

async function seed() {
  await testEnv.clearFirestore();
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const db = context.firestore();
    await setDoc(groupRef(db), {
      name: "Expense edit test",
      inviteCode: "test-invite",
      memberIds: ["owner", "member"],
      memberNames: { owner: "Owner", member: "Member" },
      ownerUid: "owner"
    });
    await setDoc(expenseRef(db), {
      title: "Dinner",
      amount: 100,
      paidBy: "member",
      paidByName: "Member",
      shares: { owner: 50, member: 50 },
      category: "Food",
      createdAt: 1700000000000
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

beforeEach(seed);
after(async () => {
  if (testEnv) await testEnv.cleanup();
});

describe("expense edit authorization", () => {
  it("allows a group member to edit title, amount, category and proportional shares", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertSucceeds(updateDoc(expenseRef(db), {
      title: "Dinner and drinks",
      amount: 150,
      category: "Food & Drinks",
      shares: { owner: 75, member: 75 }
    }));
  });

  it("allows the owner to edit an expense", async () => {
    const db = testEnv.authenticatedContext("owner").firestore();
    await assertSucceeds(updateDoc(expenseRef(db), { category: "Groceries" }));
  });

  it("denies an outsider from editing an expense", async () => {
    const db = testEnv.authenticatedContext("outsider").firestore();
    await assertFails(updateDoc(expenseRef(db), { title: "Tampered" }));
  });

  it("prevents changing the original payer or payer name", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(updateDoc(expenseRef(db), {
      paidBy: "owner",
      paidByName: "Owner"
    }));
  });

  it("prevents changing the original creation timestamp", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(updateDoc(expenseRef(db), { createdAt: 1700000001000 }));
  });

  it("prevents changing the member keys in the historical split", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(updateDoc(expenseRef(db), {
      shares: { owner: 100, outsider: 0 }
    }));
  });

  it("rejects an empty description, zero amount, or empty category", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(updateDoc(expenseRef(db), { title: "" }));
    await assertFails(updateDoc(expenseRef(db), { amount: 0 }));
    await assertFails(updateDoc(expenseRef(db), { category: "" }));
  });

  it("keeps expense deletion blocked", async () => {
    const db = testEnv.authenticatedContext("member").firestore();
    await assertFails(deleteDoc(expenseRef(db)));
  });
});
