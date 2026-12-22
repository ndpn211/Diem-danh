const fs = require('node:fs');
const { describe, it, before, after } = require('node:test');
const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require('@firebase/rules-unit-testing');

const PROJECT_ID = 'tan-phu-rules-test';
const ADMIN_EMAIL = 'ndpn211@gmail.com';
const LEADER_EMAIL = 'leader2@gmail.com';
const STRANGER_EMAIL = 'stranger@gmail.com';
const AUTHORIZED_EMAILS = [ADMIN_EMAIL, LEADER_EMAIL];

let testEnv;

function serverTimestamp() {
  return new Date(Date.now() - 2000);
}

function timestampFromMillis(_db, ms) {
  return new Date(ms);
}

describe('Điểm Danh Tân Phú Firestore Security Rules', () => {
  before(async () => {
    const rules = fs.readFileSync('firestore.rules', 'utf8');
    testEnv = await initializeTestEnvironment({
      projectId: PROJECT_ID,
      firestore: {
        host: '127.0.0.1',
        port: 8085,
        rules,
      },
    });
  });

  after(async () => {
    if (testEnv) {
      await testEnv.cleanup();
    }
  });

  function adminDb() {
    return testEnv.authenticatedContext('uid_admin', {
      email: ADMIN_EMAIL,
      email_verified: true,
    }).firestore();
  }

  function leaderDb() {
    return testEnv.authenticatedContext('uid_leader2', {
      email: LEADER_EMAIL,
      email_verified: true,
    }).firestore();
  }

  function strangerDb() {
    return testEnv.authenticatedContext('uid_stranger', {
      email: STRANGER_EMAIL,
      email_verified: true,
    }).firestore();
  }

  function unverifiedAdminDb() {
    return testEnv.authenticatedContext('uid_spoof', {
      email: ADMIN_EMAIL,
      email_verified: false,
    }).firestore();
  }

  function unauthDb() {
    return testEnv.unauthenticatedContext().firestore();
  }

  it('blocks unauthenticated and unverified email access completely', async () => {
    const udb = unauthDb();
    await assertFails(udb.collection('workspaces').doc('tan_phu').get());
    await assertFails(udb.collection('members').get());

    const spoofDb = unverifiedAdminDb();
    await assertFails(
      spoofDb.collection('workspaces').doc('tan_phu').set({
        name: 'Phòng Nhóm Tân Phú',
        adminEmail: ADMIN_EMAIL,
        authorizedEmails: AUTHORIZED_EMAILS,
        seeded: false,
        nextMemberNumber: 113,
        updatedBy: ADMIN_EMAIL,
        createdAt: serverTimestamp(spoofDb),
        updatedAt: serverTimestamp(spoofDb),
      })
    );
  });

  it('allows bootstrap admin to initialize workspaces/tan_phu and enforces max 10 emails', async () => {
    const db = adminDb();
    await assertSucceeds(
      db.collection('workspaces').doc('tan_phu').set({
        name: 'Phòng Nhóm Tân Phú',
        adminEmail: ADMIN_EMAIL,
        authorizedEmails: AUTHORIZED_EMAILS,
        seeded: true,
        nextMemberNumber: 113,
        updatedBy: ADMIN_EMAIL,
        createdAt: serverTimestamp(db),
        updatedAt: serverTimestamp(db),
      })
    );

    const elevenEmails = [
      ADMIN_EMAIL,
      'l2@gmail.com',
      'l3@gmail.com',
      'l4@gmail.com',
      'l5@gmail.com',
      'l6@gmail.com',
      'l7@gmail.com',
      'l8@gmail.com',
      'l9@gmail.com',
      'l10@gmail.com',
      'l11@gmail.com',
    ];
    await assertFails(
      db.collection('workspaces').doc('tan_phu').update({
        authorizedEmails: elevenEmails,
        updatedBy: ADMIN_EMAIL,
        updatedAt: serverTimestamp(db),
      })
    );
  });

  it('allows authorized leader to CRUD members, attendance, goals, actions and query via array-contains', async () => {
    const db = leaderDb();

    // 1. Member create + list + update
    const memberRef = db.collection('members').doc('m_1');
    await assertSucceeds(
      memberRef.set({
        memberNumber: 1,
        lastName: 'Lê Huỳnh Như',
        firstName: 'An',
        searchNameNoAccent: 'le huynh nhu an',
        newMember: false,
        groupNumber: 1,
        birthYear: 2005,
        gender: 'Nữ',
        category: 'SV4',
        note: '',
        baptismDate: '',
        occupation: '',
        authorizedEmails: AUTHORIZED_EMAILS,
        updatedBy: LEADER_EMAIL,
        createdAt: serverTimestamp(db),
        updatedAt: serverTimestamp(db),
      })
    );

    await assertSucceeds(
      db.collection('members')
        .where('authorizedEmails', 'array-contains', LEADER_EMAIL)
        .get()
    );

    await assertSucceeds(
      memberRef.update({
        note: 'Đi nhóm đều',
        updatedBy: LEADER_EMAIL,
        updatedAt: serverTimestamp(db),
      })
    );

    // 2. Attendance create + list
    const attRef = db.collection('attendance').doc('a_1_2026_12_1');
    await assertSucceeds(
      attRef.set({
        memberNumber: 1,
        year: 2026,
        month: 12,
        weekOfMonth: 1,
        weekStartDate: '30/11',
        weekEndDate: '6/12',
        cauNguyen: true,
        diRaPAm: false,
        ncss: true,
        ndTGia: true,
        toNho: true,
        banChua: false,
        ntTri: false,
        authorizedEmails: AUTHORIZED_EMAILS,
        updatedBy: LEADER_EMAIL,
        createdAt: serverTimestamp(db),
        updatedAt: serverTimestamp(db),
      })
    );

    await assertSucceeds(
      db.collection('attendance')
        .where('authorizedEmails', 'array-contains', LEADER_EMAIL)
        .get()
    );

    // 3. Goal create + list
    const goalRef = db.collection('goals').doc('2026-12');
    await assertSucceeds(
      goalRef.set({
        scopeKey: '2026-12',
        totalMembers: 112,
        cauNguyen: 15,
        diRaPAm: 5,
        ndTGia: 18,
        toNho: 20,
        banChua: 25,
        ntTri: 20,
        ncss: 18,
        regularMembers: 35,
        baptisms: 2,
        authorizedEmails: AUTHORIZED_EMAILS,
        updatedBy: LEADER_EMAIL,
        createdAt: serverTimestamp(db),
        updatedAt: serverTimestamp(db),
      })
    );

    // 4. CareAction create + update + delete
    const actionRef = db.collection('actions').doc('c_1_2026-11-30');
    await assertSucceeds(
      actionRef.set({
        memberNumber: 1,
        weekStartIso: '2026-11-30',
        reason: 'Vắng 2 buổi',
        method: 'Gọi điện hỏi thăm',
        assignee: 'Anh Nguyên',
        done: false,
        completedAt: '',
        manual: false,
        authorizedEmails: AUTHORIZED_EMAILS,
        updatedBy: LEADER_EMAIL,
        createdAt: serverTimestamp(db),
        updatedAt: serverTimestamp(db),
      })
    );

    await assertSucceeds(
      actionRef.update({
        done: true,
        completedAt: '21/12 20:00',
        updatedBy: LEADER_EMAIL,
        updatedAt: serverTimestamp(db),
      })
    );

    await assertSucceeds(actionRef.delete());
  });

  it('blocks strangers from reading, listing, or forging writes', async () => {
    const db = strangerDb();

    await assertFails(db.collection('workspaces').doc('tan_phu').get());
    await assertFails(db.collection('members').doc('m_1').get());
    await assertFails(db.collection('members').get());

    // Note: array-contains query for STRANGER_EMAIL matches 0 docs and is allowed to return empty,
    // so verify stranger receives 0 docs AND cannot forge writes!
    const snap = await db.collection('members')
      .where('authorizedEmails', 'array-contains', STRANGER_EMAIL)
      .get();
    if (snap.size !== 0) {
      throw new Error(`Expected 0 docs for stranger, got ${snap.size}`);
    }

    await assertFails(
      db.collection('members').doc('m_999').set({
        memberNumber: 999,
        lastName: 'Fake',
        firstName: 'User',
        searchNameNoAccent: 'fake user',
        newMember: false,
        groupNumber: 1,
        birthYear: 2000,
        gender: 'Nam',
        category: 'TNDL',
        note: '',
        baptismDate: '',
        occupation: '',
        authorizedEmails: [STRANGER_EMAIL],
        updatedBy: STRANGER_EMAIL,
        createdAt: serverTimestamp(db),
        updatedAt: serverTimestamp(db),
      })
    );
  });

  it('prevents non-admin leader from modifying allowlist, mutating createdAt, or injecting extra fields', async () => {
    const db = leaderDb();

    await assertFails(
      db.collection('workspaces').doc('tan_phu').update({
        authorizedEmails: [ADMIN_EMAIL, LEADER_EMAIL, 'other@gmail.com'],
        updatedBy: LEADER_EMAIL,
        updatedAt: serverTimestamp(db),
      })
    );

    await assertFails(
      db.collection('members').doc('m_1').update({
        extraField: 'hack',
        updatedBy: LEADER_EMAIL,
        updatedAt: serverTimestamp(db),
      })
    );

    await assertFails(
      db.collection('members').doc('m_1').update({
        createdAt: timestampFromMillis(db, 1000),
        updatedBy: LEADER_EMAIL,
        updatedAt: serverTimestamp(db),
      })
    );

    // Unknown collection denied by catch-all
    await assertFails(db.collection('unknown_collection').doc('doc1').get());
  });
});
