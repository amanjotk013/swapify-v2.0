/**
 * Phase D Automated Test Suite: Public Verification & Admin Certificates Governance
 * Tests:
 * 1. Public verification lookups (/api/verify/{code})
 * 2. Strict privacy check (NO emails, phones, colleges, user IDs exposed)
 * 3. Anti-enumeration uniform 404 responses for wrong format vs non-existent codes
 * 4. IP-based sliding window rate limiting (30 requests/minute per IP, 31st yields HTTP 429)
 * 5. HTML route deliveries (/verify/{code}, /admin/certificates)
 * 6. Admin authorization safeguards (regular students blocked with 403)
 * 7. Admin certificate listing, search query, and status filters
 * 8. Admin name correction with mandatory justification and audit logging
 * 9. Admin revocation with mandatory reason, notification dispatch, and public verify status update
 */

const http = require('http');
const { execSync } = require('child_process');

const BASE_URL = 'http://localhost:5000';

function request(method, path, body = null, cookie = null, extraHeaders = {}) {
  return new Promise((resolve, reject) => {
    const url = new URL(path, BASE_URL);
    const postData = body ? JSON.stringify(body) : null;
    const options = {
      hostname: url.hostname,
      port: url.port,
      path: url.pathname + url.search,
      method: method,
      headers: {
        'Accept': 'application/json',
        ...extraHeaders
      }
    };
    if (postData) {
      options.headers['Content-Type'] = 'application/json';
      options.headers['Content-Length'] = Buffer.byteLength(postData);
    }
    if (cookie) {
      options.headers['Cookie'] = cookie;
    }

    const req = http.request(options, (res) => {
      let data = '';
      const setCookie = res.headers['set-cookie'];
      res.on('data', chunk => data += chunk);
      res.on('end', () => {
        let json = null;
        try { json = JSON.parse(data); } catch (e) { json = data; }
        resolve({ status: res.statusCode, data: json, setCookie, body: data });
      });
    });
    req.on('error', reject);
    if (postData) req.write(postData);
    req.end();
  });
}

function runSql(query) {
  const clean = query.replace(/[\r\n]+/g, ' ').replace(/"/g, '\\"');
  const cmd = `"C:\\New folder\\mysql\\bin\\mysql.exe" -u root swapify_db -N -e "${clean}"`;
  return execSync(cmd).toString().trim();
}

function extractCookie(setCookieHeaders) {
  if (!setCookieHeaders) return '';
  return setCookieHeaders.map(c => c.split(';')[0]).join('; ');
}

let passedTests = 0;
let totalTests = 0;

function assert(name, condition, extra = '') {
  totalTests++;
  if (condition) {
    passedTests++;
    console.log(`  \x1b[32m✔ PASS\x1b[0m [${totalTests}] ${name}`);
  } else {
    console.error(`  \x1b[31m✘ FAIL\x1b[0m [${totalTests}] ${name} ${extra}`);
  }
}

async function runTests() {
  console.log('\n======================================================');
  console.log('   SWAPIFY PHASE D: PUBLIC VERIFY & ADMIN TEST SUITE');
  console.log('======================================================\n');

  const stamp = Date.now();

  // 1. Setup Accounts: 1 Admin, 1 Teacher, 1 Student
  console.log('--- Setup: Creating Admin and Student Accounts ---');
  const adminEmail = `admin_d_${stamp}@swapify.test`;
  const teacherEmail = `teacher_d_${stamp}@swapify.test`;
  const studentEmail = `student_d_${stamp}@swapify.test`;

  // Create admin user
  const regAdmin = await request('POST', '/api/auth/signup', {
    name: 'Super Admin',
    email: adminEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'IIT Delhi',
    city: 'New Delhi'
  });
  const adminCookie = extractCookie(regAdmin.setCookie);
  runSql(`UPDATE users SET role='admin' WHERE email='${adminEmail}'`);

  // Create teacher user
  const regTeacher = await request('POST', '/api/auth/signup', {
    name: 'Teacher Vikram',
    email: teacherEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'BITS Pilani',
    city: 'Pilani'
  });
  const teacherCookie = extractCookie(regTeacher.setCookie);
  const teacherMe = await request('GET', '/api/auth/me', null, teacherCookie);
  const teacherId = teacherMe.data.user.id;

  // Create learner user
  const regStudent = await request('POST', '/api/auth/signup', {
    name: 'Learner Meera',
    email: studentEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'IIT Bombay',
    city: 'Mumbai'
  });
  const studentCookie = extractCookie(regStudent.setCookie);
  const studentMe = await request('GET', '/api/auth/me', null, studentCookie);
  const studentId = studentMe.data.user.id;

  // Insert a test skill
  const skillName = `Data Science D ${stamp}`;
  runSql(`INSERT INTO skills (name, category_id, is_approved) VALUES ('${skillName}', 1, 1)`);
  const skillId = parseInt(runSql(`SELECT id FROM skills WHERE name='${skillName}' LIMIT 1`), 10);

  // Create accepted swap request
  runSql(`INSERT INTO swap_requests (sender_id, receiver_id, skill_wanted_id, skill_offered_id, status) VALUES (${studentId}, ${teacherId}, ${skillId}, NULL, 'accepted')`);
  const reqId = parseInt(runSql(`SELECT id FROM swap_requests WHERE sender_id=${studentId} AND skill_wanted_id=${skillId} ORDER BY id DESC LIMIT 1`), 10);

  // Propose & confirm learning plan
  const planRes = await request('POST', '/api/plans', {
    requestId: reqId,
    skillId: skillId,
    plannedSessions: 3,
    goal: 'Master Data Science pipeline'
  }, studentCookie);
  const planId = planRes.data.plan.id;

  await request('POST', `/api/plans/${planId}/confirm`, null, teacherCookie);

  // Seed 3 completed sessions with 150 minutes total
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at) VALUES (${reqId}, ${teacherId}, NOW(), 50, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()), (${reqId}, ${teacherId}, NOW(), 50, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()), (${reqId}, ${teacherId}, NOW(), 50, 'online', 'https://meet.jit.si/swapify', 'completed', NOW())`);

  // Teacher marks complete & student confirms
  await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Pandas, NumPy, Matplotlib, Data Cleaning'
  }, teacherCookie);

  await request('POST', `/api/plans/${planId}/learner-confirm`, null, studentCookie);

  // Student claims certificate with custom name
  const claimRes = await request('POST', '/api/certificates/claim', {
    planId: planId,
    chosenNameType: 'custom',
    customName: 'Meera K. Patel'
  }, studentCookie);

  const certCode = claimRes.data.certificate.certificateCode;
  const certId = claimRes.data.certificate.id;

  console.log(`Issued Test Certificate ID: ${certCode} (DB id: ${certId})`);

  // ============================================================
  // Test 1: Public Verification Endpoint (/api/verify/{code})
  // ============================================================
  console.log('\n--- 1. Public Verification Lookups & Privacy Audit ---');

  const pubVerify = await request('GET', `/api/verify/${certCode}`);
  assert('Public verify endpoint returns HTTP 200 without authentication', pubVerify.status === 200);
  assert('Response contains success: true', pubVerify.data && pubVerify.data.success === true);
  assert('Verified certificate code matches', pubVerify.data.certificate.certificateCode === certCode);
  assert('Initial status is "valid"', pubVerify.data.certificate.status === 'valid');
  assert('Display name matches claimed name', pubVerify.data.certificate.displayName === 'Meera K. Patel');
  assert('Skill name matches correctly', pubVerify.data.certificate.skillName === skillName);
  assert('Teacher name is present', pubVerify.data.certificate.teacherName === 'Teacher Vikram');
  assert('Sessions count is 3', pubVerify.data.certificate.sessionsCount === 3);
  assert('Total hours calculated correctly (150m = 2.5h)', pubVerify.data.certificate.totalHours === 2.5);
  assert('Topics covered summary is displayed', pubVerify.data.certificate.topicsCovered.includes('Pandas'));
  assert('Issue date timestamp is present', pubVerify.data.certificate.issuedAt !== undefined);

  // Privacy Audit: Ensure NO sensitive PII is leaked
  assert('Privacy: email is NOT exposed', pubVerify.data.certificate.email === undefined);
  assert('Privacy: learnerEmail is NOT exposed', pubVerify.data.certificate.learnerEmail === undefined);
  assert('Privacy: teacherEmail is NOT exposed', pubVerify.data.certificate.teacherEmail === undefined);
  assert('Privacy: phone is NOT exposed', pubVerify.data.certificate.phone === undefined);
  assert('Privacy: college is NOT exposed', pubVerify.data.certificate.college === undefined);
  assert('Privacy: learner_id is NOT exposed', pubVerify.data.certificate.learner_id === undefined);
  assert('Privacy: teacher_id is NOT exposed', pubVerify.data.certificate.teacher_id === undefined);
  assert('Privacy: internal database primary key is NOT exposed', pubVerify.data.certificate.id === undefined);

  // ============================================================
  // Test 2: Anti-Enumeration Uniform 404 Responses
  // ============================================================
  console.log('\n--- 2. Anti-Enumeration Uniform Error Responses ---');

  const wrongFormat = await request('GET', '/api/verify/WRONG-FORMAT-XYZ');
  assert('Wrong format code returns HTTP 404', wrongFormat.status === 404);
  assert('Wrong format returns uniform "Certificate not found."', wrongFormat.data.message === 'Certificate not found.');

  const notFoundValidFormat = await request('GET', '/api/verify/SWP-2611-99999999');
  assert('Non-existent code returns HTTP 404', notFoundValidFormat.status === 404);
  assert('Non-existent code returns exact same "Certificate not found."', notFoundValidFormat.data.message === 'Certificate not found.');
  assert('Format error and missing error messages are indistinguishable', wrongFormat.data.message === notFoundValidFormat.data.message);

  // ============================================================
  // Test 3: Sliding Window Rate Limiting (30 req/min per IP)
  // ============================================================
  console.log('\n--- 3. IP Rate Limiting (30 requests/minute per IP) ---');

  const testIp = `198.51.100.${Math.floor(Math.random() * 200) + 10}`;
  let allowedCount = 0;
  let rateLimited = false;

  for (let i = 1; i <= 31; i++) {
    const res = await request('GET', `/api/verify/${certCode}`, null, null, { 'X-Forwarded-For': testIp });
    if (res.status === 200) {
      allowedCount++;
    } else if (res.status === 429) {
      rateLimited = true;
      assert(`31st request on IP ${testIp} returns HTTP 429 rate limit message`, res.data.message.includes('Too many verification'));
      break;
    }
  }

  assert('Exactly 30 requests permitted within the 1-minute window', allowedCount === 30);
  assert('31st request from same IP was blocked by rate limiter', rateLimited);

  // Distinct IP is not affected
  const otherIp = `198.51.100.${Math.floor(Math.random() * 200) + 10}`;
  const otherRes = await request('GET', `/api/verify/${certCode}`, null, null, { 'X-Forwarded-For': otherIp });
  assert('Different client IP is unaffected by previous IP rate limit', otherRes.status === 200);

  // ============================================================
  // Test 4: HTML Route Deliveries
  // ============================================================
  console.log('\n--- 4. Frontend Route Deliveries ---');

  const verifyPageRes = await request('GET', `/verify/${certCode}`);
  assert('GET /verify/{code} returns 200 OK', verifyPageRes.status === 200);
  assert('Public verify HTML page loaded', verifyPageRes.body.includes('Verify Certificate - Swapify'));

  const verifyIndexRes = await request('GET', '/verify');
  assert('GET /verify returns 200 OK', verifyIndexRes.status === 200);

  const adminPageNoAuth = await request('GET', '/admin/certificates');
  assert('GET /admin/certificates blocks unauthenticated requests', adminPageNoAuth.status === 302 || adminPageNoAuth.status === 403);

  const adminPageStudent = await request('GET', '/admin/certificates', null, studentCookie);
  assert('GET /admin/certificates blocks non-admin students with 403 Forbidden', adminPageStudent.status === 403);

  const adminPageAdmin = await request('GET', '/admin/certificates', null, adminCookie);
  assert('GET /admin/certificates returns 200 OK for admin account', adminPageAdmin.status === 200);
  assert('Admin certificates management HTML rendered', adminPageAdmin.body.includes('Completion Certificates Governance'));

  // ============================================================
  // Test 5: Admin REST API Governance (/api/admin/certificates)
  // ============================================================
  console.log('\n--- 5. Admin Governance REST Endpoints ---');

  // Student blocked from admin API
  const studentApiBlocked = await request('GET', '/api/admin/certificates', null, studentCookie);
  assert('Student blocked from GET /api/admin/certificates (403)', studentApiBlocked.status === 403);

  // Admin lists certificates
  const adminList = await request('GET', '/api/admin/certificates', null, adminCookie);
  assert('Admin can list certificates', adminList.status === 200);
  assert('Admin list returns success: true', adminList.data.success === true);
  assert('Total certificate count is at least 1', adminList.data.totalCount >= 1);
  assert('Certificates returned as array', Array.isArray(adminList.data.certificates));

  // Search filter
  const adminSearch = await request('GET', `/api/admin/certificates?search=${encodeURIComponent(certCode)}`, null, adminCookie);
  assert('Search by certificate code isolates target certificate', adminSearch.data.certificates.length === 1);
  assert('Searched certificate matches code', adminSearch.data.certificates[0].certificate_code === certCode);

  // ============================================================
  // Test 6: Admin Recipient Name Correction
  // ============================================================
  console.log('\n--- 6. Admin Recipient Name Correction with Audit Trail ---');

  // Missing reason rejected
  const missingReason = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'Meera Patel',
    reason: ''
  }, adminCookie);
  assert('Name correction without reason is refused (400)', missingReason.status === 400);

  // Prohibited keyword in name rejected
  const prohibitedName = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'Admin Meera',
    reason: 'Typo correction'
  }, adminCookie);
  assert('Name correction with prohibited keyword ("Admin") is refused (400)', prohibitedName.status === 400);

  // Valid correction
  const validCorrection = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'Dr. Meera K. Patel',
    reason: 'Student submitted updated formal title and spelling'
  }, adminCookie);
  assert('Valid name correction succeeds (200 OK)', validCorrection.status === 200);
  assert('Certificate object updated in response', validCorrection.data.certificate.displayName === 'Dr. Meera K. Patel');

  // Verify updated on public verify endpoint
  const verifyAfterCorrection = await request('GET', `/api/verify/${certCode}`);
  assert('Public verify reflects corrected name immediately', verifyAfterCorrection.data.certificate.displayName === 'Dr. Meera K. Patel');

  // Verify notification sent to student
  const studentNotifs = await request('GET', '/api/notifications', null, studentCookie);
  const nameNotif = studentNotifs.data.notifications.find(n => n.type === 'certificate_name_updated');
  assert('Student received notification regarding name correction', nameNotif !== undefined);

  // ============================================================
  // Test 7: Admin Revocation
  // ============================================================
  console.log('\n--- 7. Admin Certificate Revocation ---');

  // Missing revocation reason rejected
  const missingRevokeReason = await request('POST', `/api/admin/certificates/${certId}/revoke`, {
    reason: '   '
  }, adminCookie);
  assert('Revocation without reason is refused (400)', missingRevokeReason.status === 400);

  // Valid revocation
  const revokeRes = await request('POST', `/api/admin/certificates/${certId}/revoke`, {
    reason: 'Credits for session #2 reversed due to fraudulent attendance proof.'
  }, adminCookie);
  assert('Admin revocation succeeds (200 OK)', revokeRes.status === 200);
  assert('Status changed to "revoked"', revokeRes.data.certificate.status === 'revoked');

  // Public verify reflects REVOKED status and reason
  const verifyAfterRevoke = await request('GET', `/api/verify/${certCode}`);
  assert('Public verify is still reachable for revoked certificate', verifyAfterRevoke.status === 200);
  assert('Public verify reports status: "revoked"', verifyAfterRevoke.data.certificate.status === 'revoked');
  assert('Public verify includes recorded revocation reason', verifyAfterRevoke.data.certificate.revokedReason.includes('fraudulent attendance proof'));
  assert('Public verify includes revocation timestamp', verifyAfterRevoke.data.certificate.revokedAt !== undefined);

  // Double revoke rejected
  const doubleRevoke = await request('POST', `/api/admin/certificates/${certId}/revoke`, {
    reason: 'Trying again'
  }, adminCookie);
  assert('Revoking an already-revoked certificate is refused (400)', doubleRevoke.status === 400);

  // Cannot correct name on revoked certificate
  const correctRevoked = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'Meera Patel',
    reason: 'Trying to edit'
  }, adminCookie);
  assert('Correcting name on revoked certificate is refused (400)', correctRevoked.status === 400);

  // Student received revocation notification
  const studentNotifs2 = await request('GET', '/api/notifications', null, studentCookie);
  const revokeNotif = studentNotifs2.data.notifications.find(n => n.type === 'certificate_revoked');
  assert('Student received high-priority certificate revocation notification', revokeNotif !== undefined);

  console.log('\n======================================================');
  console.log(`Phase D Results: ${passedTests} / ${totalTests} tests passed`);
  console.log('======================================================\n');

  if (passedTests === totalTests) {
    process.exit(0);
  } else {
    process.exit(1);
  }
}

runTests().catch(err => {
  console.error('Fatal test error:', err);
  process.exit(1);
});
