const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_creator_1";
const BOB_UID = "bob_creator_2";
const ADMIN_UID = "admin_sid_001";
const ADMIN_EMAIL = "sidmadane@gmail.com";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastDate(msAgo = 2000) {
  return new Date(Date.now() - msAgo);
}

function futureDate(msAhead = 60000) {
  return new Date(Date.now() + msAhead);
}

function validUserPayload(uid) {
  const ts = pastDate(5000);
  return {
    userId: uid,
    username: `user_${uid}`,
    displayName: `Creator ${uid}`,
    bio: "Minimalist visual curator",
    avatarRef: "drawable:img_pin_fashion",
    followersCount: 0,
    followingCount: 0,
    postsCount: 0,
    creatorTier: "STANDARD",
    accountStatus: "ACTIVE",
    createdAt: ts,
    updatedAt: ts,
  };
}

function validPostPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    authorId: uid,
    authorName: "Alice Studio",
    authorUsername: "alice_studio",
    authorAvatarRef: "drawable:img_pin_fashion",
    title: "Warm Concrete Villa",
    description: "Sunlit travertine terrace with pool reflection.",
    category: "Architecture",
    hashtags: ["architecture", "minimal"],
    mediaType: "IMAGE",
    mediaRef: "drawable:img_pin_architecture",
    videoUrl: "",
    aspectRatio: 0.75,
    sourceLink: "https://pinspiration.example/villa",
    visibility: "PUBLIC",
    downloadAllowed: true,
    featured: false,
    sponsored: false,
    likesCount: 0,
    savesCount: 0,
    commentsCount: 0,
    createdAt: ts,
    updatedAt: ts,
    ...overrides,
  };
}

function validBoardPayload(uid, overrides = {}) {
  const ts = pastDate(5000);
  return {
    ownerId: uid,
    title: "Dream Home",
    description: "Warm minimal architecture and interiors",
    coverRef: "drawable:img_pin_interior",
    visibility: "PUBLIC",
    pinsCount: 0,
    createdAt: ts,
    updatedAt: ts,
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

test("Unauthenticated users are blocked from all collections", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("users").where("accountStatus", "==", "ACTIVE").get());
  await assertFails(unauthDb.collection("boards").where("visibility", "==", "PUBLIC").get());
  await assertFails(unauthDb.collection("posts").doc("p1").set(validPostPayload(ALICE_UID)));
});

test("Users profile creation, partial update, PII isolation, and shadow update rejection", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).set(validUserPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      bio: "Updated design curator",
      updatedAt: pastDate(1000),
    })
  );

  // Reject shadow field & status escalation by regular user
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      accountStatus: "SUSPENDED",
      updatedAt: pastDate(500),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      ghostAdmin: true,
      updatedAt: pastDate(500),
    })
  );

  // PII isolated in private subcollection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").set({
      userId: ALICE_UID,
      email: "alice@example.com",
      blockedUserIds: [],
      premiumPlan: "FREE",
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("private").doc("settings").get()
  );

  // Active creators query aligns with allow list
  await assertSucceeds(bobDb.collection("users").where("accountStatus", "==", "ACTIVE").get());
  await assertFails(bobDb.collection("users").get());
});

test("Posts CRUD, visibility gating, engagement counters, and admin curation", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();
  const spoofAdminDb = testEnv.authenticatedContext("spoof_uid", {
    email: ADMIN_EMAIL,
    email_verified: false,
  }).firestore();

  // Create valid public post (no id field)
  await assertSucceeds(aliceDb.collection("posts").doc("post_1").set(validPostPayload(ALICE_UID)));

  // Reject future timestamp, identity spoofing, or self-featuring
  await assertFails(
    aliceDb.collection("posts").doc("post_future").set(
      validPostPayload(ALICE_UID, { createdAt: futureDate(), updatedAt: futureDate() })
    )
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_spoof").set(validPostPayload(BOB_UID))
  );
  await assertFails(
    aliceDb.collection("posts").doc("post_feat").set(validPostPayload(ALICE_UID, { featured: true }))
  );

  // Create private post -> Bob cannot read it
  await assertSucceeds(
    aliceDb.collection("posts").doc("post_priv").set(validPostPayload(ALICE_UID, { visibility: "PRIVATE" }))
  );
  await assertFails(bobDb.collection("posts").doc("post_priv").get());

  // Filtered queries align with allow list; unfiltered fails for regular users
  await assertSucceeds(bobDb.collection("posts").where("visibility", "==", "PUBLIC").get());
  await assertSucceeds(aliceDb.collection("posts").where("authorId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("posts").get());

  // Bob can increment likesCount by +1 on public post, cannot edit title or jump +5
  await assertSucceeds(
    bobDb.collection("posts").doc("post_1").update({ likesCount: 1, updatedAt: pastDate(500) })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({ likesCount: 10, updatedAt: pastDate(500) })
  );
  await assertFails(
    bobDb.collection("posts").doc("post_1").update({ title: "Hijacked", updatedAt: pastDate(500) })
  );

  // Verified Admin can feature/sponsor & list all posts; unverified email spoof fails
  await assertSucceeds(
    adminDb.collection("posts").doc("post_1").update({ featured: true, sponsored: true, updatedAt: pastDate(500) })
  );
  await assertSucceeds(adminDb.collection("posts").get());
  await assertFails(
    spoofAdminDb.collection("posts").doc("post_1").update({ featured: false, updatedAt: pastDate(500) })
  );
});

test("Boards, SavedPosts, Likes, Comments, Followers, Notifications, Messages, Reports, PlatformConfig", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, {
    email: ADMIN_EMAIL,
    email_verified: true,
  }).firestore();

  // Boards
  await assertSucceeds(aliceDb.collection("boards").doc("board_1").set(validBoardPayload(ALICE_UID)));
  await assertSucceeds(
    aliceDb.collection("boards").doc("board_1").update({
      title: "Dream Home 2026",
      pinsCount: 1,
      updatedAt: pastDate(500),
    })
  );
  await assertFails(bobDb.collection("boards").doc("board_1").delete());
  await assertSucceeds(aliceDb.collection("boards").where("ownerId", "==", ALICE_UID).get());

  // SavedPosts (user-scoped subcollection)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("saved_posts").doc("post_1").set({
      userId: ALICE_UID,
      postId: "post_1",
      boardId: "board_1",
      postTitle: "Warm Concrete Villa",
      postMediaRef: "drawable:img_pin_architecture",
      postCategory: "Architecture",
      postAspectRatio: 0.75,
      savedAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("saved_posts").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("saved_posts").get());

  // Likes
  await assertSucceeds(
    aliceDb.collection("likes").doc(`${ALICE_UID}_post_1`).set({
      userId: ALICE_UID,
      postId: "post_1",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("likes").where("userId", "==", ALICE_UID).get());
  await assertFails(bobDb.collection("likes").where("userId", "==", ALICE_UID).get());

  // Comments & Admin moderation
  await assertSucceeds(
    bobDb.collection("comments").doc("c1").set({
      postId: "post_1",
      authorId: BOB_UID,
      authorName: "Bob",
      authorAvatarRef: "drawable:img_pin_interior",
      parentCommentId: "",
      text: "Love the travertine light!",
      status: "VISIBLE",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("comments").where("postId", "==", "post_1").where("status", "==", "VISIBLE").get()
  );
  await assertSucceeds(
    adminDb.collection("comments").doc("c1").update({ status: "HIDDEN", updatedAt: pastDate(500) })
  );

  // Followers
  await assertSucceeds(
    bobDb.collection("followers").doc(`${BOB_UID}_${ALICE_UID}`).set({
      followerId: BOB_UID,
      followedId: ALICE_UID,
      followedName: "Alice Studio",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(bobDb.collection("followers").where("followerId", "==", BOB_UID).get());
  await assertFails(
    bobDb.collection("followers").doc(`${BOB_UID}_${BOB_UID}`).set({
      followerId: BOB_UID,
      followedId: BOB_UID,
      followedName: "Self",
      createdAt: pastDate(1000),
    })
  );

  // Notifications
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("n1").set({
      recipientId: ALICE_UID,
      actorId: BOB_UID,
      actorName: "Bob",
      type: "FOLLOW",
      targetPostId: "",
      message: "Bob started following you",
      readState: false,
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  // Messages
  await assertSucceeds(
    bobDb.collection("messages").doc("m1").set({
      threadId: `${ALICE_UID}_${BOB_UID}`,
      senderId: BOB_UID,
      senderName: "Bob",
      recipientId: ALICE_UID,
      recipientName: "Alice",
      participantIds: [ALICE_UID, BOB_UID],
      body: "Check out this villa pin!",
      sharedPostId: "post_1",
      createdAt: pastDate(1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("messages").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(bobDb.collection("messages").get());

  // Reports
  await assertSucceeds(
    bobDb.collection("reports").doc("rep_1").set({
      reporterId: BOB_UID,
      targetType: "POST",
      targetId: "post_1",
      reason: "Spam",
      details: "Duplicate pin",
      status: "OPEN",
      createdAt: pastDate(1000),
      updatedAt: pastDate(1000),
    })
  );
  await assertFails(aliceDb.collection("reports").doc("rep_1").get());
  await assertSucceeds(
    adminDb.collection("reports").doc("rep_1").update({ status: "RESOLVED", updatedAt: pastDate(500) })
  );

  // PlatformConfig & Categories (Admin write, authenticated read)
  await assertSucceeds(
    adminDb.collection("platform_config").doc("global").set({
      bannerAdsEnabled: true,
      nativeAdsEnabled: true,
      sponsoredPostsEnabled: true,
      promoHeadline: "Pinspiration Pro",
      promoCta: "Upgrade",
      premiumPriceMonthly: "$4.99/mo",
      downloadsGloballyEnabled: true,
      maintenanceBanner: "",
      publicReadable: true,
      updatedAt: pastDate(500),
    })
  );
  await assertSucceeds(aliceDb.collection("platform_config").doc("global").get());
  await assertFails(
    aliceDb.collection("platform_config").doc("global").update({ bannerAdsEnabled: false, updatedAt: pastDate(100) })
  );
});
