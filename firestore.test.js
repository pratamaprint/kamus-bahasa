const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_trikata";
const BOB_UID = "bob_trikata";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validHistoryPayload(overrides = {}) {
  const past = new Date(Date.now() - 5000);
  return {
    query: "terima kasih",
    detectedLanguage: "id",
    indonesianWord: "terima kasih",
    indonesianMeaning: "Ungkapan rasa syukur atas kebaikan atau bantuan.",
    mandarinHanzi: "谢谢",
    mandarinPinyin: "xiè xie",
    mandarinMeaning: "Ungkapan sopan standar untuk berterima kasih.",
    englishWord: "thank you",
    englishIpa: "/ˈθæŋk juː/",
    englishMeaning: "A polite expression of gratitude.",
    partOfSpeech: "Ungkapan / 礼貌用语 / Expression",
    nuanceNote: "Untuk lebih formal dalam Mandarin gunakan 非常感谢 (fēicháng gǎnxiè).",
    synonyms: ["感谢 (gǎnxiè)", "makasih", "thanks"],
    examples: [
      {
        indonesian: "Terima kasih atas bantuan Anda hari ini.",
        mandarinHanzi: "谢谢你今天的帮助。",
        mandarinPinyin: "Xièxie nǐ jīntiān de bāngzhù.",
        english: "Thank you for your help today.",
        context: "Sehari-hari",
      },
    ],
    bookmarked: false,
    searchCount: 1,
    createdAt: past,
    updatedAt: past,
    ...overrides,
  };
}

function validChatPayload(overrides = {}) {
  return {
    role: "user",
    text: "Bagaimana cara bilang selamat pagi dalam bahasa Mandarin?",
    topic: "Sapaan",
    createdAt: new Date(Date.now() - 2000),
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

test("Unauthenticated user cannot read or write history or chat messages", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/history`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/history`).doc("entry_1").set(validHistoryPayload())
  );
  await assertFails(unauthDb.collection(`users/${ALICE_UID}/chat_messages`).get());
  await assertFails(
    unauthDb.collection(`users/${ALICE_UID}/chat_messages`).doc("msg_1").set(validChatPayload())
  );
});

test("Owner can create, list, bookmark-update, search-update, and delete history entries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection(`users/${ALICE_UID}/history`).doc("entry_terima_kasih");

  await assertSucceeds(ref.set(validHistoryPayload()));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/history`).get());
  await assertSucceeds(ref.get());

  // Bookmark toggle partial update
  await assertSucceeds(
    ref.update({
      bookmarked: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Re-search update preserving createdAt and bookmarked
  await assertSucceeds(
    ref.update({
      searchCount: 2,
      indonesianMeaning: "Arti diperbarui",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 100),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/history`)
      .doc("entry_ghost")
      .set(validHistoryPayload({ isAdmin: true }))
  );

  // Reject future timestamp
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/history`)
      .doc("entry_future")
      .set(validHistoryPayload({ createdAt: new Date(Date.now() + 60000) }))
  );

  // Reject @DocumentId "id" field in payload
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/history`)
      .doc("entry_with_id")
      .set(validHistoryPayload({ id: "entry_with_id" }))
  );

  // Reject invalid language code
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/history`)
      .doc("entry_bad_lang")
      .set(validHistoryPayload({ detectedLanguage: "jp" }))
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user access to history and chat messages is denied", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection(`users/${BOB_UID}/history`).doc("bob_entry").set(validHistoryPayload());
    await db.collection(`users/${BOB_UID}/chat_messages`).doc("bob_msg").set(validChatPayload());
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertFails(aliceDb.collection(`users/${BOB_UID}/history`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/history`).doc("bob_entry").get());
  await assertFails(
    aliceDb.collection(`users/${BOB_UID}/history`).doc("bob_entry").update({ bookmarked: true })
  );
  await assertFails(aliceDb.collection(`users/${BOB_UID}/history`).doc("bob_entry").delete());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/chat_messages`).get());
  await assertFails(aliceDb.collection(`users/${BOB_UID}/chat_messages`).doc("bob_msg").delete());
});

test("Owner can create, list, and delete chat messages, but updates are immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ref = aliceDb.collection(`users/${ALICE_UID}/chat_messages`).doc("msg_1");

  await assertSucceeds(ref.set(validChatPayload()));
  await assertSucceeds(aliceDb.collection(`users/${ALICE_UID}/chat_messages`).get());
  await assertFails(ref.update({ text: "Edited message" }));
  await assertFails(
    aliceDb
      .collection(`users/${ALICE_UID}/chat_messages`)
      .doc("msg_bad_role")
      .set(validChatPayload({ role: "system" }))
  );
  await assertSucceeds(ref.delete());
});
