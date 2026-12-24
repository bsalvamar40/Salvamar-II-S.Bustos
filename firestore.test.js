const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const HOST_UID = "host_referee_1";
const JUDGE1_UID = "judge_one_2";
const JUDGE2_UID = "judge_two_3";
const OUTSIDER_UID = "outsider_4";
const RING_CODE = "K7M2P9";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validRingPayload(hostUid, created) {
  return {
    hostUid,
    memberUids: [hostUid],
    chungName: "CHUNG",
    hongName: "HONG",
    division: "Senior Sparring",
    chungScore: 0,
    hongScore: 0,
    chungGamJeoms: 0,
    hongGamJeoms: 0,
    chungRoundWins: 0,
    hongRoundWins: 0,
    currentRound: 1,
    remainingMillis: 120000,
    pointGap: 15,
    spinningHeadPoints: 6,
    consensusCount: 2,
    phase: "READY",
    status: "ACTIVE",
    lastEventText: "Ring opened",
    createdAt: created,
    updatedAt: created,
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
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users cannot read or create rings", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const created = new Date(Date.now() - 2000);
  await assertFails(unauthDb.collection("rings").doc(RING_CODE).get());
  await assertFails(unauthDb.collection("rings").doc(RING_CODE).set(validRingPayload(HOST_UID, created)));
  await assertFails(unauthDb.collection("rings").get());
});

test("Host creates ring, updates live scoreboard, rejects ghost fields and future timestamps", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const created = new Date(Date.now() - 5000);

  await assertSucceeds(hostDb.collection("rings").doc(RING_CODE).set(validRingPayload(HOST_UID, created)));

  // Partial update by Host succeeds
  await assertSucceeds(
    hostDb.collection("rings").doc(RING_CODE).update({
      chungScore: 3,
      phase: "RUNNING",
      lastEventText: "CHUNG · Head (+3)",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject immutable hostUid tamper
  await assertFails(
    hostDb.collection("rings").doc(RING_CODE).update({
      hostUid: OUTSIDER_UID,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field shadow update
  await assertFails(
    hostDb.collection("rings").doc(RING_CODE).update({
      isVerified: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject future timestamp
  await assertFails(
    hostDb.collection("rings").doc(RING_CODE).update({
      chungScore: 5,
      updatedAt: new Date(Date.now() + 60000),
    })
  );

  // Reject invalid ring code doc ID
  await assertFails(hostDb.collection("rings").doc("bad").set(validRingPayload(HOST_UID, created)));
});

test("Judge joins active ring, registers member doc, submits vote; outsider cannot tamper or scrape", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const judge1Db = testEnv.authenticatedContext(JUDGE1_UID).firestore();
  const outsiderDb = testEnv.authenticatedContext(OUTSIDER_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(hostDb.collection("rings").doc(RING_CODE).set(validRingPayload(HOST_UID, now)));

  // Judge looks up ring by exact 6-char code
  await assertSucceeds(judge1Db.collection("rings").doc(RING_CODE).get());

  // Unfiltered list query MUST fail
  await assertFails(judge1Db.collection("rings").get());

  // Judge cannot update scoreboard fields directly
  await assertFails(
    judge1Db.collection("rings").doc(RING_CODE).update({
      chungScore: 10,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Judge joins via self-add to memberUids
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).update({
      memberUids: [HOST_UID, JUDGE1_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Judge filtered query succeeds after joining
  await assertSucceeds(
    judge1Db.collection("rings").where("memberUids", "array-contains", JUDGE1_UID).get()
  );

  // Exact Kotlin joinRingSession check: get() on non-existent own member doc MUST succeed (no NPE on resource == null)
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).collection("members").doc(JUDGE1_UID).get()
  );

  // Judge registers seat doc
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).collection("members").doc(JUDGE1_UID).set({
      memberUid: JUDGE1_UID,
      hostUid: HOST_UID,
      displayLabel: "Judge 1",
      role: "JUDGE",
      seatNumber: 1,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Outsider cannot read Judge 1's existing seat doc
  await assertFails(
    outsiderDb.collection("rings").doc(RING_CODE).collection("members").doc(JUDGE1_UID).get()
  );

  // Outsider (not in memberUids) cannot submit vote
  await assertFails(
    outsiderDb.collection("rings").doc(RING_CODE).collection("votes").doc("vote_bad").set({
      judgeUid: OUTSIDER_UID,
      hostUid: HOST_UID,
      judgeLabel: "J9",
      corner: "CHUNG",
      technique: "HEAD_KICK",
      roundNumber: 1,
      clientEpochMs: Date.now(),
      status: "PENDING",
      createdAt: now,
    })
  );

  // Joined Judge submits valid vote
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).collection("votes").doc("vote_1").set({
      judgeUid: JUDGE1_UID,
      hostUid: HOST_UID,
      judgeLabel: "J1",
      corner: "CHUNG",
      technique: "HEAD_KICK",
      roundNumber: 1,
      clientEpochMs: Date.now(),
      status: "PENDING",
      createdAt: now,
    })
  );

  // Judge cannot self-accept own vote
  await assertFails(
    judge1Db.collection("rings").doc(RING_CODE).collection("votes").doc("vote_1").update({
      status: "ACCEPTED",
    })
  );

  // Host queries votes with flat hostUid filter and marks vote ACCEPTED
  await assertSucceeds(
    hostDb.collection("rings").doc(RING_CODE).collection("votes").where("hostUid", "==", HOST_UID).get()
  );
  await assertSucceeds(
    hostDb.collection("rings").doc(RING_CODE).collection("votes").doc("vote_1").update({
      status: "ACCEPTED",
    })
  );

  // Judge can read only own votes via flat judgeUid filter
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).collection("votes").where("judgeUid", "==", JUDGE1_UID).get()
  );

  // Judge leaves ring cleanly
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).update({
      memberUids: [HOST_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Second judge vote consensus & host member list query succeed", async () => {
  const hostDb = testEnv.authenticatedContext(HOST_UID).firestore();
  const judge1Db = testEnv.authenticatedContext(JUDGE1_UID).firestore();
  const judge2Db = testEnv.authenticatedContext(JUDGE2_UID).firestore();
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(hostDb.collection("rings").doc(RING_CODE).set(validRingPayload(HOST_UID, now)));
  await assertSucceeds(
    judge1Db.collection("rings").doc(RING_CODE).update({
      memberUids: [HOST_UID, JUDGE1_UID],
      updatedAt: new Date(Date.now() - 2000),
    })
  );
  await assertSucceeds(
    judge2Db.collection("rings").doc(RING_CODE).update({
      memberUids: [HOST_UID, JUDGE1_UID, JUDGE2_UID],
      updatedAt: new Date(Date.now() - 1500),
    })
  );

  await assertSucceeds(
    judge2Db.collection("rings").doc(RING_CODE).collection("members").doc(JUDGE2_UID).set({
      memberUid: JUDGE2_UID,
      hostUid: HOST_UID,
      displayLabel: "Judge 2",
      role: "JUDGE",
      seatNumber: 2,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    hostDb.collection("rings").doc(RING_CODE).collection("members").where("hostUid", "==", HOST_UID).get()
  );
});
