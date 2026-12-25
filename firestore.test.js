const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_dd_123";
const BOB_UID = "bob_dd_456";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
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

test("Unauthenticated users cannot read or write any DD Launcher sync collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("gameProfiles").get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_1").set({
      userId: ALICE_UID,
      displayName: "Downhill Domination",
      fileName: "downhill.iso",
      fileSizeBytes: 2400000000,
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("saveCatalog").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).collection("preferences").doc("appearance").get());
});

test("Owner can create, update, list, and delete CloudGameProfile metadata", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const ref = alice.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      displayName: "Downhill Domination (US)",
      fileName: "downhill_us.iso",
      fileSizeBytes: 2456789012,
      detectedSerial: "SCUS-97177",
      detectedRegion: "NTSC-U",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("gameProfiles").get());

  await assertSucceeds(
    ref.update({
      displayName: "Downhill Domination NTSC-U",
      checksumSha256: "a".repeat(64),
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable createdAt mutation
  await assertFails(
    ref.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject unexpected shadow field or @DocumentId 'id'
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_2").set({
      id: "profile_2",
      userId: ALICE_UID,
      displayName: "Shadow",
      fileName: "test.iso",
      fileSizeBytes: 100,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertFails(
    ref.update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject future timestamp
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_3").set({
      userId: ALICE_UID,
      displayName: "Future",
      fileName: "test.iso",
      fileSizeBytes: 100,
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  await assertSucceeds(ref.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's data", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_1").set({
      userId: ALICE_UID,
      displayName: "Alice DD",
      fileName: "alice.iso",
      fileSizeBytes: 1024,
      createdAt: ts,
      updatedAt: ts,
    });
  });

  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("gameProfiles").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_1").get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_1").update({
      displayName: "Hijacked",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bob.collection("users").doc(ALICE_UID).collection("gameProfiles").doc("profile_1").delete()
  );
});

test("Save catalog enforces enum category and owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const ref = alice.collection("users").doc(ALICE_UID).collection("saveCatalog").doc("backup_1");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      displayName: "Career 100%",
      originalFileName: "Mcd001.ps2",
      category: "MEMORY_CARD",
      emulatorId: "nethersx2_aethersx2",
      saveFormat: "PS2",
      fileSizeBytes: 8388608,
      checksumSha256: "b".repeat(64),
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Invalid category rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).collection("saveCatalog").doc("backup_bad").set({
      userId: ALICE_UID,
      displayName: "Bad",
      originalFileName: "bad.bin",
      category: "UNKNOWN_TYPE",
      emulatorId: "nethersx2_aethersx2",
      saveFormat: "BIN",
      fileSizeBytes: 100,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("Preferences validate enum values and numeric bounds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = new Date(Date.now() - 5000);
  const ref = alice.collection("users").doc(ALICE_UID).collection("preferences").doc("appearance");

  await assertSucceeds(
    ref.set({
      userId: ALICE_UID,
      themeMode: "DARK",
      accentTheme: "FACTORY_LIME",
      navigationStyle: "FLOATING_CAPSULE",
      selectedGraphicsPreset: "BALANCED",
      showArtwork: true,
      reducedTransparency: false,
      reducedMotion: false,
      backgroundDim: 0.38,
      glassTransparency: 0.68,
      blurIntensity: 0.65,
      animationSpeed: 1.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Out-of-bounds slider rejected
  await assertFails(
    ref.update({
      glassTransparency: 2.5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});
