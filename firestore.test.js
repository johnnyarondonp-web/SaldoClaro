const { test, before, after, beforeEach } = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const {
  initializeTestEnvironment,
  assertSucceeds,
  assertFails
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'saldoclaro-c89e8';
const ALICE_UID = 'alice_uid_001';
const BOB_UID = 'bob_uid_002';
const VALID_SHA = 'a'.repeat(64);
const BACKUP_ID_1 = 'b_1730000000000_abcd1234';
const BACKUP_ID_2 = 'b_1730000009999_efgh5678';

let testEnv;

function validManifest(uid, backupId = BACKUP_ID_1, chunkCount = 1) {
  return {
    userId: uid,
    backupId,
    schemaVersion: 1,
    chunkCount,
    totalBytes: 1024,
    sha256: VALID_SHA,
    transactionCount: 5,
    loanCount: 1,
    fixedExpenseCount: 2,
    confirmedAt: new Date(Date.now() - 2000)
  };
}

function validChunk(uid, backupId = BACKUP_ID_1, index = 0, totalChunks = 1, payload = '{"schemaVersion":1}') {
  return {
    userId: uid,
    backupId,
    index,
    totalChunks,
    payload,
    createdAt: new Date(Date.now() - 2000)
  };
}

before(async () => {
  const rules = fs.readFileSync('firestore.rules', 'utf8');
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: '127.0.0.1',
      port: 8085
    }
  });
});

beforeEach(async () => {
  await testEnv.clearFirestore();
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test('unauthenticated user is denied read and write on backup manifest and chunks', async () => {
  const anonDb = testEnv.unauthenticatedContext().firestore();
  const manifestRef = anonDb.doc(`users/${ALICE_UID}/backups/current`);
  const chunkRef = anonDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_1}/chunks/0`);

  await assertFails(manifestRef.get());
  await assertFails(manifestRef.set(validManifest(ALICE_UID)));
  await assertFails(chunkRef.set(validChunk(ALICE_UID)));
  await assertFails(chunkRef.get());
});

test('owner can upload immutable chunks, publish manifest, overwrite manifest, and delete cloud backup', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  const chunk0Ref = aliceDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_1}/chunks/0`);
  const chunk1Ref = aliceDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_1}/chunks/1`);
  const manifestRef = aliceDb.doc(`users/${ALICE_UID}/backups/current`);

  await assertSucceeds(chunk0Ref.set(validChunk(ALICE_UID, BACKUP_ID_1, 0, 2, '{"part":0')));
  await assertSucceeds(chunk1Ref.set(validChunk(ALICE_UID, BACKUP_ID_1, 1, 2, ',"part":1}')));
  await assertSucceeds(chunk0Ref.get());
  await assertSucceeds(manifestRef.set(validManifest(ALICE_UID, BACKUP_ID_1, 2)));

  const snap = await assertSucceeds(manifestRef.get());
  assert.equal(snap.exists, true);
  assert.equal(snap.data().backupId, BACKUP_ID_1);

  // Chunks are immutable (update must fail)
  await assertFails(chunk0Ref.set(validChunk(ALICE_UID, BACKUP_ID_1, 0, 2, '{"tampered":true}')));

  // Owner can atomically switch current manifest to a newer revision
  const newChunk0Ref = aliceDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_2}/chunks/0`);
  await assertSucceeds(newChunk0Ref.set(validChunk(ALICE_UID, BACKUP_ID_2, 0, 1, '{"v":2}')));
  await assertSucceeds(manifestRef.set(validManifest(ALICE_UID, BACKUP_ID_2, 1)));

  // Owner can clean up old chunks and delete active backup
  await assertSucceeds(chunk0Ref.delete());
  await assertSucceeds(chunk1Ref.delete());
  await assertSucceeds(manifestRef.delete());
  await assertSucceeds(newChunk0Ref.delete());
});

test('cross-user isolation: another authenticated user cannot read, write, or delete Alice backups or chunks', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  const aliceChunkRef = aliceDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_1}/chunks/0`);
  const aliceManifestRef = aliceDb.doc(`users/${ALICE_UID}/backups/current`);

  await assertSucceeds(aliceChunkRef.set(validChunk(ALICE_UID)));
  await assertSucceeds(aliceManifestRef.set(validManifest(ALICE_UID)));

  const bobViewManifest = bobDb.doc(`users/${ALICE_UID}/backups/current`);
  const bobViewChunk = bobDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_1}/chunks/0`);

  await assertFails(bobViewManifest.get());
  await assertFails(bobViewChunk.get());
  await assertFails(bobViewManifest.set(validManifest(BOB_UID)));
  await assertFails(bobViewManifest.set(validManifest(ALICE_UID)));
  await assertFails(bobViewChunk.set(validChunk(BOB_UID)));
  await assertFails(bobViewManifest.delete());
  await assertFails(bobViewChunk.delete());
});

test('rejects invalid manifests, wrong slots, ghost fields, bad hashes, future timestamps, and mismatched chunk indices', async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();

  // Wrong slot name (must be 'current')
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/backups/other`).set(validManifest(ALICE_UID))
  );

  // Ghost field in manifest
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/backups/current`).set({
      ...validManifest(ALICE_UID),
      extraField: 'not_allowed'
    })
  );

  // Invalid sha256 digest
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/backups/current`).set({
      ...validManifest(ALICE_UID),
      sha256: 'not-a-valid-sha256'
    })
  );

  // Future timestamp
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/backups/current`).set({
      ...validManifest(ALICE_UID),
      confirmedAt: new Date(Date.now() + 3600 * 1000)
    })
  );

  // Chunk index mismatch with document ID
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/backupRevisions/${BACKUP_ID_1}/chunks/0`).set(
      validChunk(ALICE_UID, BACKUP_ID_1, 1, 2, '{"x":1}')
    )
  );

  // Unmatched collection denied by default
  await assertFails(
    aliceDb.doc(`users/${ALICE_UID}/transactions/tx_1`).set({ foo: 'bar' })
  );
});
