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

test("Unauthenticated user: denied all reads and writes", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 1000);

  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("tradeJournal").get()
  );
  await assertFails(
    unauthDb
      .collection("users")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        watchlistCodes: ["46348559193224090"],
        portfolioCapitalRial: 1000000000,
        riskPerTradePct: 2.0,
        refreshIntervalSeconds: 30,
        darkThemeEnabled: true,
        backgroundAlertsEnabled: false,
        createdAt: past,
        updatedAt: past,
      })
  );
});

test("User profile: owner create, partial update, cross-user & shadow update denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .set({
        userId: ALICE_UID,
        displayName: "Alice",
        watchlistCodes: ["46348559193224090", "35425587644337450"],
        portfolioCapitalRial: 1000000000,
        riskPerTradePct: 2.0,
        refreshIntervalSeconds: 30,
        darkThemeEnabled: true,
        backgroundAlertsEnabled: false,
        createdAt: created,
        updatedAt: created,
      })
  );

  // Partial update of watchlist and settings succeeds
  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        watchlistCodes: ["46348559193224090"],
        portfolioCapitalRial: 2500000000,
        riskPerTradePct: 1.5,
        updatedAt: new Date(Date.now() - 1000),
      })
  );

  // Immutable createdAt mutation fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        createdAt: new Date(Date.now() - 500),
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Ghost field shadow update fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        isAdmin: true,
        updatedAt: new Date(Date.now() - 500),
      })
  );

  // Future timestamp fails
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .update({
        darkThemeEnabled: false,
        updatedAt: new Date(Date.now() + 60000),
      })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .update({ darkThemeEnabled: false, updatedAt: new Date(Date.now() - 1000) })
  );
});

test("Trade journal: create, close once (terminal lock), list, delete, and @DocumentId rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const tradeRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("tradeJournal")
    .doc("trade_001");

  // Create without optional exitPrice / closedAtMillis and without "id"
  await assertSucceeds(
    tradeRef.set({
      userId: ALICE_UID,
      insCode: "46348559193224090",
      symbol: "فولاد",
      shares: 10000,
      entryPrice: 4500,
      stopLossPrice: 4200,
      targetPrice: 5200,
      status: "OPEN",
      note: "Breakout",
      openedAtMillis: Date.now() - 10000,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Reject including "id" in payload (@DocumentId exclusion)
  await assertFails(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tradeJournal")
      .doc("trade_002")
      .set({
        id: "trade_002",
        userId: ALICE_UID,
        insCode: "46348559193224090",
        symbol: "فولاد",
        shares: 1000,
        entryPrice: 4500,
        stopLossPrice: 4200,
        targetPrice: 5200,
        status: "OPEN",
        note: "",
        openedAtMillis: Date.now() - 5000,
        createdAt: created,
        updatedAt: created,
      })
  );

  // List query matching Kotlin repository
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("tradeJournal").get()
  );

  // Cross-user list denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("tradeJournal").get()
  );

  // Close trade succeeds
  await assertSucceeds(
    tradeRef.update({
      status: "CLOSED",
      exitPrice: 5100,
      closedAtMillis: Date.now() - 2000,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: subsequent update after CLOSED fails
  await assertFails(
    tradeRef.update({
      status: "CLOSED",
      exitPrice: 5500,
      closedAtMillis: Date.now() - 1000,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Owner delete succeeds, cross-user delete denied
  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("tradeJournal")
      .doc("trade_001")
      .delete()
  );
  await assertSucceeds(tradeRef.delete());
});

test("Alert rules & custom screeners: owner CRUD and validation bounds", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const ruleRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("alertRules")
    .doc("46348559193224090");

  await assertSucceeds(
    ruleRef.set({
      userId: ALICE_UID,
      insCode: "46348559193224090",
      symbol: "فولاد",
      minPumpScore: 65,
      minSignalScore: 72,
      notifyOnQueueBreak: true,
      enabled: true,
      lastTriggeredMillis: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    ruleRef.update({
      minPumpScore: 70,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Invalid score > 100 fails
  await assertFails(
    ruleRef.update({
      minPumpScore: 150,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Custom screener create & list
  const screenerRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("customScreeners")
    .doc("scr_001");

  await assertSucceeds(
    screenerRef.set({
      userId: ALICE_UID,
      name: "شکارچی پول هوشمند",
      conditions: [
        { metric: "BUYER_POWER", op: "GTE", threshold: 1.8 },
        { metric: "VOLUME_RATIO", op: "GTE", threshold: 1.5 },
      ],
      onlyCodeToCode: false,
      excludeLowLiquidity: true,
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customScreeners")
      .get()
  );

  await assertFails(
    bobDb
      .collection("users")
      .doc(ALICE_UID)
      .collection("customScreeners")
      .doc("scr_001")
      .delete()
  );

  await assertSucceeds(screenerRef.delete());
});

test("Portfolios & multi-watchlists: owner CRUD, holdings bounds, and cross-user denial", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 10000);

  const portRef = aliceDb
    .collection("users")
    .doc(ALICE_UID)
    .collection("portfolios")
    .doc("port_swing");

  await assertSucceeds(
    portRef.set({
      userId: ALICE_UID,
      name: "نوسان‌گیری",
      watchlistCodes: ["46348559193224090", "35425587644337450"],
      holdings: [
        { insCode: "46348559193224090", symbol: "فولاد", shares: 5000, avgPrice: 4400 },
      ],
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    portRef.update({
      watchlistCodes: ["46348559193224090"],
      holdings: [
        { insCode: "46348559193224090", symbol: "فولاد", shares: 8000, avgPrice: 4550 },
      ],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject negative shares
  await assertFails(
    portRef.update({
      holdings: [
        { insCode: "46348559193224090", symbol: "فولاد", shares: -10, avgPrice: 4550 },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject shadow field
  await assertFails(
    portRef.update({
      adminFlag: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Cross-user read & delete denied
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("portfolios").get()
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("portfolios").doc("port_swing").delete()
  );

  await assertSucceeds(portRef.delete());
});

