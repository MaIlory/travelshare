/*
 bootstrap_chat_test_data.js

 Creates Firestore test documents for chat debugging:
 - groups/{groupId}
 - messages/{autoId} for group conversation "group_<groupId>"
 - optional direct message if --peerUid is provided

 Credentials:
 - Uses serviceAccountKey.json in this folder, or
 - FIREBASE_SA=/path/to/key.json, or
 - Application Default Credentials (gcloud auth application-default login)

 Usage:
   node bootstrap_chat_test_data.js --groupId=GROUP_ID --uid=YOUR_UID --senderName="Your Name"
   node bootstrap_chat_test_data.js --groupId=GROUP_ID --uid=YOUR_UID --peerUid=OTHER_UID --dry
   node bootstrap_chat_test_data.js --groupId=GROUP_ID --uid=YOUR_UID --projectId=YOUR_FIREBASE_PROJECT_ID --dry
*/

const admin = require('firebase-admin');
const fs = require('fs');
const path = require('path');

function getArg(name, fallback = '') {
  const prefix = `--${name}=`;
  const found = process.argv.find((arg) => arg.startsWith(prefix));
  return found ? found.slice(prefix.length) : fallback;
}

const dryRun = process.argv.includes('--dry');
const groupId = getArg('groupId', process.env.FIREBASE_TEST_GROUP_ID || '');
const uid = getArg('uid', process.env.FIREBASE_TEST_UID || '');
const peerUid = getArg('peerUid', process.env.FIREBASE_TEST_PEER_UID || '');
const senderName = getArg('senderName', process.env.FIREBASE_TEST_SENDER_NAME || 'Test User');
const groupName = getArg('groupName', process.env.FIREBASE_TEST_GROUP_NAME || 'Test Group');
const groupMessageText = getArg('groupText', process.env.FIREBASE_TEST_GROUP_TEXT || 'Hello group');
const directMessageText = getArg('directText', process.env.FIREBASE_TEST_DIRECT_TEXT || 'Hello direct');
const projectId =
  getArg('projectId', '') ||
  process.env.GOOGLE_CLOUD_PROJECT ||
  process.env.GCLOUD_PROJECT ||
  process.env.FIREBASE_PROJECT_ID ||
  readProjectIdFromGoogleServices();

if (!groupId || !uid) {
  console.error('Missing required args.');
  console.error('Usage: node bootstrap_chat_test_data.js --groupId=GROUP_ID --uid=YOUR_UID [--peerUid=OTHER_UID] [--dry]');
  process.exit(1);
}

const saPath = process.env.FIREBASE_SA || path.join(__dirname, 'serviceAccountKey.json');
let initialized = false;
const initOptions = {};
if (projectId) {
  initOptions.projectId = projectId;
  process.env.GOOGLE_CLOUD_PROJECT = projectId;
}

if (fs.existsSync(saPath)) {
  try {
    const serviceAccount = require(saPath);
    admin.initializeApp({ credential: admin.credential.cert(serviceAccount), ...initOptions });
    initialized = true;
    console.log('Using service account key from', saPath);
  } catch (err) {
    console.warn('Failed to load service account key:', err.message || err);
  }
}

if (!initialized) {
  try {
    admin.initializeApp({ credential: admin.credential.applicationDefault(), ...initOptions });
    initialized = true;
    console.log('Using Application Default Credentials.');
  } catch (err) {
    console.error('No credentials found. Provide serviceAccountKey.json, FIREBASE_SA, or run gcloud auth application-default login.');
    console.error(err);
    process.exit(1);
  }
}

if (projectId) {
  console.log('Using projectId:', projectId);
} else {
  console.warn('No projectId detected. Pass --projectId=YOUR_FIREBASE_PROJECT_ID if Firestore lookup fails.');
}

const db = admin.firestore();
const { FieldValue, Timestamp } = admin.firestore;

function readProjectIdFromGoogleServices() {
  const googleServicesPath = path.join(__dirname, 'app', 'google-services.json');
  if (!fs.existsSync(googleServicesPath)) {
    return '';
  }
  try {
    const raw = fs.readFileSync(googleServicesPath, 'utf8');
    const parsed = JSON.parse(raw);
    return parsed && parsed.project_info && parsed.project_info.project_id
      ? parsed.project_info.project_id
      : '';
  } catch (err) {
    return '';
  }
}

function directConversationId(firstUserId, secondUserId) {
  return firstUserId <= secondUserId
    ? `direct_${firstUserId}_${secondUserId}`
    : `direct_${secondUserId}_${firstUserId}`;
}

async function ensureGroup() {
  const groupRef = db.collection('groups').doc(groupId);
  const groupSnap = await groupRef.get();

  if (!groupSnap.exists) {
    const groupData = {
      groupId,
      name: groupName,
      description: 'Created by bootstrap script',
      createdBy: uid,
      createdAt: Timestamp.now(),
      memberIds: [uid],
      photosCount: 0,
      inviteCode: ''
    };
    if (dryRun) {
      console.log('DRY: would create group doc:', groupRef.path, groupData);
    } else {
      await groupRef.set(groupData);
      console.log('Created group:', groupRef.path);
    }
    return;
  }

  const patch = {
    groupId,
    memberIds: FieldValue.arrayUnion(uid)
  };
  if (dryRun) {
    console.log('DRY: would update existing group doc:', groupRef.path, patch);
  } else {
    await groupRef.set(patch, { merge: true });
    console.log('Updated existing group:', groupRef.path);
  }
}

async function createGroupMessage() {
  const messageRef = db.collection('messages').doc();
  const messageData = {
    messageId: messageRef.id,
    conversationId: `group_${groupId}`,
    senderId: uid,
    senderName,
    text: groupMessageText,
    chatType: 'group',
    groupId,
    createdAt: Timestamp.now()
  };

  if (dryRun) {
    console.log('DRY: would create group message:', messageRef.path, messageData);
  } else {
    await messageRef.set(messageData);
    console.log('Created group message:', messageRef.path);
  }
}

async function createDirectMessageIfRequested() {
  if (!peerUid) {
    return;
  }
  const conversationId = directConversationId(uid, peerUid);
  const messageRef = db.collection('messages').doc();
  const messageData = {
    messageId: messageRef.id,
    conversationId,
    senderId: uid,
    senderName,
    text: directMessageText,
    chatType: 'direct',
    peerUserId: peerUid,
    participantIds: [uid, peerUid],
    createdAt: Timestamp.now()
  };

  if (dryRun) {
    console.log('DRY: would create direct message:', messageRef.path, messageData);
  } else {
    await messageRef.set(messageData);
    console.log('Created direct message:', messageRef.path);
  }
}

async function main() {
  console.log(dryRun ? 'Running in DRY mode (no writes).' : 'Running in APPLY mode.');
  await ensureGroup();
  await createGroupMessage();
  await createDirectMessageIfRequested();
  console.log('Done.');
}

main().catch((err) => {
  console.error('Bootstrap failed:', err);
  process.exit(1);
});
