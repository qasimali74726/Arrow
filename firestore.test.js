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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validUserProfile(uid, now) {
  return {
    userId: uid,
    displayName: "VectorAce",
    avatarId: "cyber_fox",
    titleBadge: "Grid Tactician",
    currentLevel: 1,
    highestLevel: 1,
    totalScore: 0,
    coins: 250,
    gems: 20,
    loginStreak: 1,
    lastDailyClaimDay: 20000,
    equippedArrowSkin: "neon_cyan",
    equippedBoardTheme: "obsidian_grid",
    ownedSkins: ["neon_cyan", "obsidian_grid"],
    totalMoves: 0,
    totalSolves: 0,
    perfectSolves: 0,
    totalSolveTimeSec: 0,
    bestCombo: 0,
    referralCode: "AD-ALICE1",
    referralsCount: 0,
    seasonalPoints: 0,
    claimedSeasonTiers: [],
    integrityDigest: "a1b2c3d4e5f6g7h8i9j0k1l2m3n4o5p6",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  const past = new Date(Date.now() - 2000);
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, past)));
  await assertFails(unauth.collection("leaderboard").get());
  await assertFails(unauth.collection("community_posts").get());
  await assertFails(unauth.collection("guilds").get());
  await assertFails(unauth.collection("marketplace").get());
});

test("UserProfile: owner can create, read, and partially update; cross-user & ghost fields fail", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).set(validUserProfile(ALICE_UID, past)));
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 400,
      highestLevel: 2,
      totalScore: 1200,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user read/write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(bob.collection("users").doc(ALICE_UID).update({ coins: 9999 }));

  // Ghost field & anti-cheat overflow denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 99999999,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // Future timestamp denied
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      coins: 500,
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("LevelProgress subcollection: owner CRUD succeeds; cross-user fails", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).collection("level_history").doc("level_1").set({
      userId: ALICE_UID,
      levelNumber: 1,
      bestMoves: 4,
      bestScore: 1150,
      bestTimeSec: 12,
      stars: 3,
      solutionProof: "deadbeef0123456789abcdef01234567",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("level_history").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("level_history").get());
});

test("Leaderboard: owner writes own entry, signed-in users can query, cross-user write fails", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("leaderboard").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "VectorAce",
      avatarId: "cyber_fox",
      titleBadge: "Grid Tactician",
      equippedArrowSkin: "neon_cyan",
      totalScore: 2400,
      highestLevel: 4,
      perfectSolves: 3,
      integrityHash: "abcdef0123456789abcdef0123456789",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bob.collection("leaderboard").where("totalScore", ">=", 0).get());
  await assertFails(bob.collection("leaderboard").doc(ALICE_UID).update({ totalScore: 0 }));
});

test("Community posts: create, list, like by others, delete only by author", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("community_posts").doc("post_1").set({
      authorId: ALICE_UID,
      authorName: "VectorAce",
      authorAvatar: "cyber_fox",
      category: "Strategy",
      title: "Clear outer edge arrows first",
      body: "Always scan for arrows pointing directly out of the grid.",
      likesCount: 0,
      likedBy: [],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bob.collection("community_posts").where("likesCount", ">=", 0).get());
  await assertSucceeds(
    bob.collection("community_posts").doc("post_1").update({
      likesCount: 1,
      likedBy: [BOB_UID],
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bob.collection("community_posts").doc("post_1").delete());
  await assertSucceeds(alice.collection("community_posts").doc("post_1").delete());
});

test("Guilds & GuildMessages: members-only chat with denormalized memberIds", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("guilds").doc("guild_1").set({
      name: "Apex Vectors",
      tag: "APEX",
      description: "Daily speedrun puzzle guild",
      emblemId: "prism_shield",
      leaderId: ALICE_UID,
      memberIds: [ALICE_UID],
      totalGuildScore: 5000,
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("guilds").doc("guild_1").collection("messages").doc("msg_1").set({
      guildId: "guild_1",
      senderId: ALICE_UID,
      senderName: "VectorAce",
      senderAvatar: "cyber_fox",
      text: "Welcome to Apex Vectors!",
      memberIds: [ALICE_UID],
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(
    alice.collection("guilds").doc("guild_1").collection("messages").where("memberIds", "array-contains", ALICE_UID).get()
  );
  // Bob is not a member yet so cannot list or post
  await assertFails(
    bob.collection("guilds").doc("guild_1").collection("messages").where("memberIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    bob.collection("guilds").doc("guild_1").collection("messages").doc("msg_2").set({
      guildId: "guild_1",
      senderId: BOB_UID,
      senderName: "Bob",
      senderAvatar: "neon_owl",
      text: "Intruder",
      memberIds: [ALICE_UID, BOB_UID],
      createdAt: past,
      updatedAt: past,
    })
  );
});

test("Marketplace: seller creates ACTIVE, buyer purchases SOLD, terminal state locked", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 5000);

  await assertSucceeds(
    alice.collection("marketplace").doc("item_1").set({
      sellerId: ALICE_UID,
      sellerName: "VectorAce",
      skinId: "solar_flare",
      skinName: "Solar Flare Arrow",
      rarity: "Epic",
      priceCoins: 600,
      status: "ACTIVE",
      createdAt: past,
      updatedAt: past,
    })
  );

  await assertSucceeds(bob.collection("marketplace").where("status", "==", "ACTIVE").get());
  await assertFails(bob.collection("marketplace").get());

  await assertSucceeds(
    bob.collection("marketplace").doc("item_1").update({
      status: "SOLD",
      buyerId: BOB_UID,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Terminal state lock: cannot re-activate or re-buy SOLD item
  await assertFails(
    alice.collection("marketplace").doc("item_1").update({
      status: "CANCELLED",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("FeedbackReport & ReferralClaim: strict owner-only access", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const past = new Date(Date.now() - 3000);

  await assertSucceeds(
    alice.collection("feedback_reports").doc("rep_1").set({
      userId: ALICE_UID,
      category: "Bug Report",
      subject: "Audio fade check",
      description: "Testing music volume slider transitions.",
      appVersion: "1.0",
      deviceModel: "Pixel",
      status: "OPEN",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(bob.collection("feedback_reports").doc("rep_1").get());

  await assertSucceeds(
    alice.collection("referral_claims").doc(ALICE_UID).set({
      claimerId: ALICE_UID,
      referrerCode: "AD-FRIEND1",
      createdAt: past,
      updatedAt: past,
    })
  );
  await assertFails(
    bob.collection("referral_claims").doc(ALICE_UID).set({
      claimerId: ALICE_UID,
      referrerCode: "AD-FRIEND1",
      createdAt: past,
      updatedAt: past,
    })
  );
});
