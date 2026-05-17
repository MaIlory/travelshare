/*
 migrate_messages_add_participantIds.js

 Script to add participantIds to existing messages documents so Firestore rules
 (that check participantIds) allow reads/writes. Handles direct and group chats.

 Usage:
 1) Download a Firebase service account JSON from Firebase Console and save it as
    serviceAccountKey.json in the same folder OR set env var FIREBASE_SA to its path.
 2) Install dependencies: npm install firebase-admin
 3) Dry-run first: node migrate_messages_add_participantIds.js --dry
 4) If output looks good, run: node migrate_messages_add_participantIds.js

 Notes:
 - The script updates messages in batches (500). For group messages it tries to
   populate participantIds from groups/{groupId}.memberIds; otherwise it falls back
   to using senderId (and peerUserId when available).
 - Keep a backup of your data or run in dry-run before committing changes.
*/

const admin = require('firebase-admin');
const fs = require('fs');
const path = require('path');

const saPath = process.env.FIREBASE_SA || path.join(__dirname, 'serviceAccountKey.json');

let initialized = false;
if (fs.existsSync(saPath)) {
  try {
    const serviceAccount = require(saPath);
    admin.initializeApp({ credential: admin.credential.cert(serviceAccount) });
    initialized = true;
    console.log('Using service account key from', saPath);
  } catch (err) {
    console.warn('Failed to load service account key:', err);
  }
}

if (!initialized) {
  // Fallback to Application Default Credentials (gcloud auth application-default login)
  try {
    admin.initializeApp({ credential: admin.credential.applicationDefault() });
    initialized = true;
    console.log('Using Application Default Credentials (run: gcloud auth application-default login).');
  } catch (err) {
    console.error('No credentials found. Provide serviceAccountKey.json or run `gcloud auth application-default login` or set FIREBASE_SA env var.');
    console.error(err);
    process.exit(1);
  }
}

const db = admin.firestore();

const dryRun = process.argv.includes('--dry');

async function migrateBatch(batchSize = 500) {
  let lastDoc = null;
  let totalTouched = 0;
  const groupCache = new Map();

  while (true) {
    let q = db.collection('messages').orderBy('__name__').limit(batchSize);
    if (lastDoc) q = q.startAfter(lastDoc);
    const snap = await q.get();
    if (snap.empty) break;

    const batch = db.batch();
    let ops = 0;

    for (const doc of snap.docs) {
      const data = doc.data() || {};

      if (Array.isArray(data.participantIds) && data.participantIds.length > 0) {
        // already has participants
        continue;
      }

      let participantIds = null;

      try {
        if (data.chatType === 'direct' && typeof data.conversationId === 'string') {
          const parts = data.conversationId.split('_');
          if (parts.length >= 3 && parts[0] === 'direct') {
            participantIds = [parts[1], parts[2]];
          } else {
            participantIds = [];
            if (data.senderId) participantIds.push(data.senderId);
            if (data.peerUserId) participantIds.push(data.peerUserId);
          }
        } else if (data.chatType === 'group' && data.groupId) {
          const gid = data.groupId;
          if (groupCache.has(gid)) {
            participantIds = groupCache.get(gid);
          } else {
            const gdoc = await db.collection('groups').doc(gid).get();
            if (gdoc.exists) {
              const gm = gdoc.get('memberIds');
              participantIds = Array.isArray(gm) ? gm : null;
            } else {
              participantIds = null;
            }
            groupCache.set(gid, participantIds);
          }
          if ((!participantIds || participantIds.length === 0) && data.senderId) {
            participantIds = [data.senderId];
          }
        } else {
          // fallback
          participantIds = [];
          if (data.senderId) participantIds.push(data.senderId);
          if (data.peerUserId) participantIds.push(data.peerUserId);
        }

        if (participantIds && participantIds.length > 0) {
          // dedupe
          participantIds = [...new Set(participantIds.filter(Boolean))];
          if (participantIds.length > 0) {
            totalTouched++;
            if (dryRun) {
              console.log(`DRY: would update ${doc.id} -> participantIds: ${JSON.stringify(participantIds)}`);
            } else {
              batch.update(doc.ref, { participantIds });
              ops++;
            }
          }
        }
      } catch (err) {
        console.error('Error processing doc', doc.id, err);
      }
    }

    if (!dryRun) {
      if (ops > 0) {
        console.log('Committing batch with', ops, 'updates...');
        await batch.commit();
      } else {
        console.log('No updates in this batch');
      }
    }

    lastDoc = snap.docs[snap.docs.length - 1];
    if (snap.size < batchSize) break;
  }

  console.log(`Migration finished. Total documents touched: ${totalTouched} (${dryRun ? 'dry-run' : 'committed'})`);
}

migrateBatch().catch(err => { console.error(err); process.exit(1); });
