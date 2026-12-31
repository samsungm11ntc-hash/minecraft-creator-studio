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
const PROJ_ID = "proj_emerald_1";
const SAMPLE_PIXELS = "FF2CE574".repeat(256);

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validProject(uid = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    name: "Addon Ngọc Lục Bảo",
    namespace: "emerald_pack",
    description: "Gói khối tùy chỉnh cho Bedrock 1.26.x",
    targetVersion: "1.26.0",
    packVersion: "0.1.0",
    status: "active",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validBlock(uid = ALICE_UID, projectId = PROJ_ID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    projectId,
    displayName: "Đá Ngọc Lục Bảo Cổ",
    identifier: "emerald_pack:ancient_emerald_stone",
    category: "construction",
    geometryType: "full_block",
    soundType: "stone",
    destroyTime: 2.5,
    explosionResistance: 12.0,
    lightEmission: 6,
    lightDampening: 15,
    friction: 0.4,
    flammable: false,
    mapColor: "#2CE574",
    textureMode: "all",
    textureAllId: "preset_emerald_ore",
    textureTopId: "preset_emerald_ore",
    textureBottomId: "preset_emerald_ore",
    textureSideId: "preset_emerald_ore",
    customJsonOverride: "",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validTexture(uid = ALICE_UID, projectId = PROJ_ID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    projectId,
    name: "Quặng Ngọc Xanh",
    textureKey: "emerald_ore_custom",
    pixelsData: SAMPLE_PIXELS,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validAsset(uid = ALICE_UID, projectId = PROJ_ID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    userId: uid,
    projectId,
    assetType: "script",
    name: "block_events.js",
    identifier: "emerald_pack:events",
    summary: "Xử lý tương tác khối",
    codeContent: "import { world } from '@minecraft/server';",
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function validCommunityPost(uid = ALICE_UID, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    authorId: uid,
    authorName: "Steve VN",
    visibility: "public",
    title: "Khối Đá Ngọc Cổ",
    description: "Khối phát sáng nhẹ dùng trang trí hang động.",
    identifier: "studio:ancient_emerald",
    category: "construction",
    destroyTime: 3.0,
    explosionResistance: 15.0,
    lightEmission: 7,
    soundType: "amethyst",
    mapColor: "#2CE574",
    pixelsData: SAMPLE_PIXELS,
    jsonSnippet: "{\"format_version\":\"1.26.0\"}",
    targetVersion: "1.26.0",
    createdAt: now,
    updatedAt: now,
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

test("Unauthenticated users cannot access projects, blocks, textures, or community", async () => {
  const db = testEnv.unauthenticatedContext().firestore();
  await assertFails(db.collection(`users/${ALICE_UID}/projects`).get());
  await assertFails(
    db.doc(`users/${ALICE_UID}/projects/${PROJ_ID}`).set(validProject())
  );
  await assertFails(
    db
      .doc(`users/${ALICE_UID}/projects/${PROJ_ID}/blocks/blk_1`)
      .set(validBlock())
  );
  await assertFails(
    db.collection("community_posts").where("visibility", "==", "public").get()
  );
});

test("Owner can CRUD projects, blocks, textures, assets, and versions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const projectRef = aliceDb.doc(`users/${ALICE_UID}/projects/${PROJ_ID}`);
  const blockRef = aliceDb.doc(
    `users/${ALICE_UID}/projects/${PROJ_ID}/blocks/blk_1`
  );
  const textureRef = aliceDb.doc(
    `users/${ALICE_UID}/projects/${PROJ_ID}/textures/tex_1`
  );
  const assetRef = aliceDb.doc(
    `users/${ALICE_UID}/projects/${PROJ_ID}/assets/ast_1`
  );
  const versionRef = aliceDb.doc(
    `users/${ALICE_UID}/projects/${PROJ_ID}/versions/ver_1`
  );

  // Empty subcollection lists must succeed
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects`).get()
  );
  await assertSucceeds(
    aliceDb.collection(`users/${ALICE_UID}/projects/${PROJ_ID}/blocks`).get()
  );

  await assertSucceeds(projectRef.set(validProject()));
  await assertSucceeds(
    projectRef.update({
      name: "Addon Ngọc Lục Bảo v2",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(blockRef.set(validBlock()));
  await assertSucceeds(
    blockRef.update({
      displayName: "Đá Ngọc Sáng",
      lightEmission: 12,
      textureMode: "per_face",
      textureTopId: "tex_1",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(textureRef.set(validTexture()));
  await assertSucceeds(
    textureRef.update({
      name: "Quặng Ngọc Mới",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  await assertSucceeds(assetRef.set(validAsset()));
  await assertSucceeds(
    versionRef.set({
      userId: ALICE_UID,
      projectId: PROJ_ID,
      versionLabel: "0.1.0",
      notes: "Bản đầu tiên",
      blockCount: 1,
      textureCount: 1,
      assetCount: 1,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Versions are immutable snapshots
  await assertFails(versionRef.update({ notes: "Tampered" }));

  // Clean deletes
  await assertSucceeds(blockRef.delete());
  await assertSucceeds(textureRef.delete());
});

test("Cross-user isolation blocks Bob from reading or modifying Alice's project and blocks", async () => {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${ALICE_UID}/projects/${PROJ_ID}`).set(validProject());
    await db
      .doc(`users/${ALICE_UID}/projects/${PROJ_ID}/blocks/blk_1`)
      .set(validBlock());
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/projects/${PROJ_ID}`).get()
  );
  await assertFails(
    bobDb.collection(`users/${ALICE_UID}/projects/${PROJ_ID}/blocks`).get()
  );
  await assertFails(
    bobDb
      .doc(`users/${ALICE_UID}/projects/${PROJ_ID}/blocks/blk_1`)
      .update({ displayName: "Hijacked", updatedAt: new Date(Date.now() - 500) })
  );
  await assertFails(
    bobDb.doc(`users/${ALICE_UID}/projects/${PROJ_ID}/blocks/blk_1`).delete()
  );
});

test("Schema validation rejects invalid blocks, shadow fields, future timestamps, and bad IDs", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const basePath = `users/${ALICE_UID}/projects/${PROJ_ID}/blocks`;

  // Invalid lightEmission (> 15)
  await assertFails(
    aliceDb.doc(`${basePath}/blk_bad_light`).set(validBlock(ALICE_UID, PROJ_ID, { lightEmission: 20 }))
  );
  // Invalid identifier format
  await assertFails(
    aliceDb.doc(`${basePath}/blk_bad_id`).set(validBlock(ALICE_UID, PROJ_ID, { identifier: "INVALID NAME!" }))
  );
  // Extra shadow field (@DocumentId `id` must never be stored)
  await assertFails(
    aliceDb.doc(`${basePath}/blk_shadow`).set(validBlock(ALICE_UID, PROJ_ID, { id: "blk_shadow" }))
  );
  // Future timestamp rejected
  await assertFails(
    aliceDb.doc(`${basePath}/blk_future`).set(
      validBlock(ALICE_UID, PROJ_ID, {
        createdAt: new Date(Date.now() + 60000),
      })
    )
  );
  // Spoofed userId rejected
  await assertFails(
    aliceDb.doc(`${basePath}/blk_spoof`).set(validBlock(BOB_UID, PROJ_ID))
  );
});

test("Community posts allow filtered public queries and owner-only updates/deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.doc("community_posts/post_1").set(validCommunityPost(ALICE_UID))
  );

  // Filtered query matching repository query succeeds
  await assertSucceeds(
    bobDb.collection("community_posts").where("visibility", "==", "public").get()
  );
  // Unfiltered query must fail
  await assertFails(bobDb.collection("community_posts").get());

  // Owner can edit title/description; non-owner cannot
  await assertSucceeds(
    aliceDb.doc("community_posts/post_1").update({
      title: "Khối Đá Ngọc Cổ v2",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.doc("community_posts/post_1").update({
      title: "Tampered",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.doc("community_posts/post_1").delete());
  await assertSucceeds(aliceDb.doc("community_posts/post_1").delete());
});
