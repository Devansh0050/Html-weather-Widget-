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

function validSettings(overrides = {}) {
  return {
    appearanceMode: "auto",
    themePreset: "obsidian_mint",
    backgroundOpacity: 0.42,
    hasCustomOpacity: false,
    borderOpacity: 0.9,
    cornerRadiusDp: 28,
    ambientGlow: true,
    textShadow: true,
    clockFont: "anton",
    bodyFont: "plus_jakarta_sans",
    clockScale: 1.0,
    twoToneClock: true,
    use24Hour: false,
    showClock: true,
    showWeekday: true,
    showDate: false,
    showCondition: true,
    showWeatherIcon: true,
    showAqi: true,
    showHighLow: true,
    showCity: false,
    showSolarTrack: true,
    showSunTimes: true,
    showDayProgress: true,
    temperatureUnit: "c",
    tapAction: "refresh",
    refreshIntervalMinutes: 30,
    locationMode: "auto_ip",
    ...overrides,
  };
}

function pastDate(msAgo = 5000) {
  return new Date(Date.now() - msAgo);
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const ts = pastDate();

  await assertFails(unauth.collection("users").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauth.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    unauth.doc(`users/${ALICE_UID}/configs/default`).set({
      userId: ALICE_UID,
      settings: validSettings(),
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(unauth.collection(`users/${ALICE_UID}/presets`).get());
  await assertFails(unauth.collection("unknown_collection").doc("x").get());
});

test("User profile: owner create/get/update succeed; list/ghost/spoof/immutable fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);

  // Listing users collection is forbidden even for authenticated users
  await assertFails(alice.collection("users").get());

  // Valid create without optional photoUrl
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}`).set({
      userId: ALICE_UID,
      displayName: "Alice",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.doc(`users/${ALICE_UID}`).get());

  // Valid partial update adding photoUrl
  await assertSucceeds(
    alice.doc(`users/${ALICE_UID}`).update({
      displayName: "Alice M.",
      photoUrl: "https://example.com/alice.png",
      updatedAt: pastDate(1000),
    })
  );

  // Immutable createdAt cannot change
  await assertFails(
    alice.doc(`users/${ALICE_UID}`).update({
      createdAt: pastDate(500),
      updatedAt: pastDate(500),
    })
  );

  // Shadow update (ghost field) rejected
  await assertFails(
    alice.doc(`users/${ALICE_UID}`).update({
      isAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // Oversized displayName rejected
  await assertFails(
    alice.doc(`users/${ALICE_UID}`).update({
      displayName: "A".repeat(81),
      updatedAt: pastDate(500),
    })
  );

  // Cross-user read & write rejected
  await assertFails(bob.doc(`users/${ALICE_UID}`).get());
  await assertFails(
    bob.doc(`users/${ALICE_UID}`).update({
      displayName: "Hijacked",
      updatedAt: pastDate(500),
    })
  );

  // Spoofed userId on create rejected
  await assertFails(
    bob.doc(`users/${BOB_UID}`).set({
      userId: ALICE_UID,
      displayName: "Bob",
      createdAt: created,
      updatedAt: created,
    })
  );

  // Future timestamp rejected
  await assertFails(
    bob.doc(`users/${BOB_UID}`).set({
      userId: BOB_UID,
      displayName: "Bob",
      createdAt: new Date(Date.now() + 60000),
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Widget config doc: create, update with custom city, clear optional fields, and reject invalid", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const path = `users/${ALICE_UID}/configs/default`;

  // List on configs is disabled
  await assertFails(alice.collection(`users/${ALICE_UID}/configs`).get());

  // Valid create
  await assertSucceeds(
    alice.doc(path).set({
      userId: ALICE_UID,
      settings: validSettings(),
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(alice.doc(path).get());

  // Valid update with optional custom location fields
  await assertSucceeds(
    alice.doc(path).update({
      settings: validSettings({
        themePreset: "nordic_frost",
        backgroundOpacity: 0.75,
        hasCustomOpacity: true,
        locationMode: "custom",
        customLat: 35.6762,
        customLon: 139.6503,
        customCityName: "Tokyo",
        customTimeZone: "Asia/Tokyo",
        refreshIntervalMinutes: 15,
      }),
      updatedAt: pastDate(2000),
    })
  );

  // Valid update switching back to auto_ip (optional fields omitted)
  await assertSucceeds(
    alice.doc(path).update({
      settings: validSettings({ locationMode: "auto_ip" }),
      updatedAt: pastDate(1000),
    })
  );

  // Invalid refreshIntervalMinutes rejected
  await assertFails(
    alice.doc(path).update({
      settings: validSettings({ refreshIntervalMinutes: 7 }),
      updatedAt: pastDate(500),
    })
  );

  // Out-of-range backgroundOpacity rejected
  await assertFails(
    alice.doc(path).update({
      settings: validSettings({ backgroundOpacity: 1.5 }),
      updatedAt: pastDate(500),
    })
  );

  // Ghost field inside settings map rejected
  await assertFails(
    alice.doc(path).update({
      settings: validSettings({ hacked: true }),
      updatedAt: pastDate(500),
    })
  );

  // Invalid doc ID rejected
  await assertFails(
    alice.doc(`users/${ALICE_UID}/configs/bad id!`).set({
      userId: ALICE_UID,
      settings: validSettings(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Cross-user access rejected
  await assertFails(bob.doc(path).get());
  await assertFails(bob.doc(path).delete());
});

test("Saved presets: owner list (empty & populated), create, rename, delete; cross-user & @DocumentId id rejected", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastDate(10000);
  const col = `users/${ALICE_UID}/presets`;

  // Empty subcollection list query succeeds (matches Kotlin observePresets)
  await assertSucceeds(alice.collection(col).orderBy("updatedAt", "desc").limit(30).get());

  // Valid create (no "id" field in payload)
  await assertSucceeds(
    alice.collection(col).doc("preset_1").set({
      userId: ALICE_UID,
      name: "Midnight Frost",
      settings: validSettings({ themePreset: "nordic_frost", clockFont: "jetbrains_mono" }),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Extra @DocumentId "id" field rejected on create
  await assertFails(
    alice.collection(col).doc("preset_2").set({
      id: "preset_2",
      userId: ALICE_UID,
      name: "Bad Payload",
      settings: validSettings(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Empty or >40 char name rejected
  await assertFails(
    alice.collection(col).doc("preset_empty").set({
      userId: ALICE_UID,
      name: "",
      settings: validSettings(),
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    alice.collection(col).doc("preset_long").set({
      userId: ALICE_UID,
      name: "X".repeat(41),
      settings: validSettings(),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid rename update
  await assertSucceeds(
    alice.collection(col).doc("preset_1").update({
      name: "Arctic Glass",
      updatedAt: pastDate(1000),
    })
  );

  // Value poisoning on allowlisted name field rejected
  await assertFails(
    alice.collection(col).doc("preset_1").update({
      name: 12345,
      updatedAt: pastDate(500),
    })
  );

  // Immutable userId/createdAt cannot change
  await assertFails(
    alice.collection(col).doc("preset_1").update({
      userId: BOB_UID,
      updatedAt: pastDate(500),
    })
  );

  // Populated list query succeeds for owner, fails for Bob
  await assertSucceeds(alice.collection(col).orderBy("updatedAt", "desc").limit(30).get());
  await assertFails(bob.collection(col).get());
  await assertFails(bob.collection(col).doc("preset_1").get());
  await assertFails(bob.collection(col).doc("preset_1").delete());

  // Owner delete succeeds
  await assertSucceeds(alice.collection(col).doc("preset_1").delete());
});
