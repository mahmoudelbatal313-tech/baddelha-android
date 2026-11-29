#!/usr/bin/env node
// Dry-run by default. Run against a backed-up staging project first; freeze old clients.
import admin from 'firebase-admin';
import { getFirestore } from 'firebase-admin/firestore';
const projectId = process.env.FIREBASE_PROJECT_ID;
const databaseId = process.env.FIRESTORE_DATABASE_ID;
const bucketName = process.env.FIREBASE_STORAGE_BUCKET;
const apply = process.argv.includes('--apply');
if (!projectId || !databaseId || !bucketName || (apply && process.env.CONFIRM_PROJECT !== projectId)) throw Error('Set explicit FIREBASE_PROJECT_ID, FIRESTORE_DATABASE_ID, FIREBASE_STORAGE_BUCKET and (for --apply) CONFIRM_PROJECT.');
admin.initializeApp({projectId, storageBucket: bucketName});
const db = getFirestore(admin.app(), databaseId);
const bucket = admin.storage().bucket();
let reviewed=0, migrated=0, skipped=0;
for await (const doc of db.collectionGroup('messages').stream()) {
  const data=doc.data();
  const chat=doc.ref.parent.parent;
  if (!chat || chat.parent.id !== 'chats' || !data.imageUrl || data.imageUrl.startsWith('chat-private://') || data.imageUrl.startsWith('data:image/')) continue;
  reviewed++;
  try {
    const u = new URL(data.imageUrl);
    if (u.hostname !== 'firebasestorage.googleapis.com') { skipped++; continue; }
    const match = /^\/v0\/b\/([^/]+)\/o\/(.+)$/.exec(u.pathname);
    if (!match || decodeURIComponent(match[1]) !== bucketName) { skipped++; continue; }
    const path=decodeURIComponent(match[2]);
    const parts=path.split('/');
    if(parts.length!==4 || parts[0]!=='chats' || parts[1]!==chat.id || parts[2]!==data.senderId || !/^[a-zA-Z0-9_-]{1,128}\.jpg$/.test(parts[3])) { skipped++; continue; }
    const parent = await chat.get();
    if (!parent.data()?.participantIds?.includes(data.senderId)) { skipped++; continue; }
    const file=bucket.file(path);
    const [meta]=await file.getMetadata();
    if(meta.contentType!=='image/jpeg' || Number(meta.size)>5*1024*1024) { skipped++; continue; }
    if(apply) {
      await file.setMetadata({cacheControl:'private, no-store',metadata:{firebaseStorageDownloadTokens:null}});
      await doc.ref.update({imageUrl:`chat-private://${path}`});
    }
    migrated++;
  } catch(e) { skipped++; console.error('Review message',doc.ref.path,e.code || e.name); }
}
console.log(JSON.stringify({mode:apply?'apply':'dry-run',reviewed,migrated,skipped}));
if(skipped) process.exitCode=2;
