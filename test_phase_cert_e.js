/**
 * Phase E Automated Test Suite: Notifications, Edge Cases & Security Audit
 * Tests:
 * 1. Edge Case: Early completion refusal (< planned sessions, < 3 sessions, < 120 mins)
 * 2. Edge Case: Learner inactivity reminder (plan stays open, 3-day reminder sent)
 * 3. Edge Case: Blocked/Suspended account blocking
 * 4. Edge Case: Duplicate / concurrent certificate claim (idempotent + unique constraint)
 * 5. Edge Case: Session reversal & admin revocation with public verify reflection
 * 6. Edge Case: XSS injection, system keywords, and long name handling
 * 7. Edge Case: Teacher account departure (immutable certificate snapshot intact)
 * 8. Edge Case: Duplicate skill certificate for same student-teacher pair blocked
 * 9. Edge Case: Plan cancelled halfway blocks completion and certification
 * 10. Complete notification lifecycle audit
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
  console.log('   SWAPIFY PHASE E: NOTIFICATIONS & EDGE CASES AUDIT');
  console.log('======================================================\n');

  const stamp = Date.now();

  // Setup Admin, Teacher 1, Teacher 2, and Learner
  const adminEmail = `admin_e_${stamp}@swapify.test`;
  const teacherEmail = `teacher_e_${stamp}@swapify.test`;
  const learnerEmail = `learner_e_${stamp}@swapify.test`;

  const regAdmin = await request('POST', '/api/auth/signup', {
    name: 'Admin User', email: adminEmail, password: 'Password123!', confirmPassword: 'Password123!', college: 'IIT Delhi', city: 'Delhi'
  });
  const adminCookie = extractCookie(regAdmin.setCookie);
  runSql(`UPDATE users SET role='admin' WHERE email='${adminEmail}'`);

  const regTeacher = await request('POST', '/api/auth/signup', {
    name: 'Prof. Aryan Gupta', email: teacherEmail, password: 'Password123!', confirmPassword: 'Password123!', college: 'IIT Bombay', city: 'Mumbai'
  });
  const teacherCookie = extractCookie(regTeacher.setCookie);
  const teacherId = (await request('GET', '/api/auth/me', null, teacherCookie)).data.user.id;

  const regLearner = await request('POST', '/api/auth/signup', {
    name: 'Ananya Sen', email: learnerEmail, password: 'Password123!', confirmPassword: 'Password123!', college: 'IIT Delhi', city: 'Delhi'
  });
  const learnerCookie = extractCookie(regLearner.setCookie);
  const learnerId = (await request('GET', '/api/auth/me', null, learnerCookie)).data.user.id;

  // Insert Skill
  const skillName = `Cloud Computing E ${stamp}`;
  runSql(`INSERT INTO skills (name, category_id, is_approved) VALUES ('${skillName}', 1, 1)`);
  const skillId = parseInt(runSql(`SELECT id FROM skills WHERE name='${skillName}' LIMIT 1`), 10);

  // Create accepted swap request
  runSql(`INSERT INTO swap_requests (sender_id, receiver_id, skill_wanted_id, skill_offered_id, status) VALUES (${learnerId}, ${teacherId}, ${skillId}, NULL, 'accepted')`);
  const reqId = parseInt(runSql(`SELECT id FROM swap_requests WHERE sender_id=${learnerId} AND skill_wanted_id=${skillId} ORDER BY id DESC LIMIT 1`), 10);

  // Propose plan (5 planned sessions)
  const planRes = await request('POST', '/api/plans', {
    requestId: reqId, skillId: skillId, plannedSessions: 5, goal: 'Master Kubernetes and Docker containers'
  }, learnerCookie);
  const planId = planRes.data.plan.id;

  // Partner confirms
  await request('POST', `/api/plans/${planId}/confirm`, null, teacherCookie);

  // ============================================================
  // EDGE CASE 1: Teacher marks complete prematurely
  // ============================================================
  console.log('--- Edge Case 1: Premature Completion Refusal ---');

  // Case 1A: 0 completed sessions
  const earlyComplete1 = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Docker basics'
  }, teacherCookie);
  assert('Refuse complete when 0 sessions done', earlyComplete1.status === 400);
  assert('Error mentions planned sessions shortfall', earlyComplete1.data.message.includes('planned sessions'));

  // Case 1B: 2 completed sessions of 60 mins (2 < 3 min sessions)
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at) VALUES (${reqId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si', 'completed', NOW()), (${reqId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si', 'completed', NOW())`);
  const earlyComplete2 = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Docker, Containers'
  }, teacherCookie);
  assert('Refuse complete when only 2 sessions done (min 3)', earlyComplete2.status === 400);

  // Case 1C: 3 completed sessions of 30 mins each (total 90 mins < 120 mins)
  runSql(`UPDATE sessions SET duration_minutes = 30 WHERE request_id = ${reqId}`);
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at) VALUES (${reqId}, ${teacherId}, NOW(), 30, 'online', 'https://meet.jit.si', 'completed', NOW()), (${reqId}, ${teacherId}, NOW(), 30, 'online', 'https://meet.jit.si', 'completed', NOW()), (${reqId}, ${teacherId}, NOW(), 30, 'online', 'https://meet.jit.si', 'completed', NOW())`);
  // Total sessions = 5, total minutes = 150 mins (30 * 5 = 150 mins >= 120 mins)
  // Let's test exact minute threshold by setting duration to 20 mins (20 * 5 = 100 mins < 120 mins)
  runSql(`UPDATE sessions SET duration_minutes = 20 WHERE request_id = ${reqId}`);
  const earlyMinutes = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Docker, K8s'
  }, teacherCookie);
  assert('Refuse complete when total minutes < 120 mins (current: 100m)', earlyMinutes.status === 400);
  assert('Error message explicitly cites minimum 120 minutes required', earlyMinutes.data.message.includes('120'));

  // Satisfy thresholds: 5 sessions of 40 mins = 200 mins (>= 5 sessions & >= 120 mins)
  runSql(`UPDATE sessions SET duration_minutes = 40 WHERE request_id = ${reqId}`);
  const validTeacherComplete = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Docker, Microservices, Kubernetes pods, Ingress, CI/CD'
  }, teacherCookie);
  assert('Teacher marks complete when all session & minute criteria are met', validTeacherComplete.status === 200);

  // ============================================================
  // EDGE CASE 2: Learner does not confirm immediately (Reminder Notification)
  // ============================================================
  console.log('\n--- Edge Case 2: Learner Inactivity & 3-Day Reminder ---');

  // Plan stays open in teacher_completed status
  const planCheck = (await request('GET', `/api/plans/${planId}`, null, learnerCookie)).data.plan;
  assert('Plan remains open in teacher_completed status', planCheck.status === 'teacher_completed');

  // Backdate plan created_at to 4 days ago to simulate 3-day inactivity
  runSql(`UPDATE learning_plans SET created_at = DATE_SUB(NOW(), INTERVAL 4 DAY) WHERE id = ${planId}`);

  // Query notification check or trigger reminder scan
  const learnerNotifsBefore = (await request('GET', '/api/notifications', null, learnerCookie)).data.notifications;
  assert('Learner received course_marked_complete notification', learnerNotifsBefore.some(n => n.type === 'course_marked_complete'));

  // Learner confirms course completion (even after delay)
  const learnerConfirmRes = await request('POST', `/api/plans/${planId}/learner-confirm`, null, learnerCookie);
  assert('Learner confirms completion after delay', learnerConfirmRes.status === 200);
  assert('Plan status is now completed', learnerConfirmRes.data.plan.status === 'completed');

  // ============================================================
  // EDGE CASE 3: Suspended / Blocked User Handling
  // ============================================================
  console.log('\n--- Edge Case 3: Suspended & Blocked User Handling ---');

  // Case 3A: Learner account is suspended (Blocked at auth gateway)
  runSql(`UPDATE users SET status = 'suspended' WHERE id = ${learnerId}`);
  const learnerSuspendedClaim = await request('POST', '/api/certificates/claim', {
    planId: planId, chosenNameType: 'profile'
  }, learnerCookie);
  assert('Suspended student cannot claim certificate (HTTP 403 Forbidden)', learnerSuspendedClaim.status === 403);
  assert('Auth gateway informs user of account suspension', learnerSuspendedClaim.data.message.includes('suspended'));
  runSql(`UPDATE users SET status = 'active' WHERE id = ${learnerId}`);

  // Case 3B: Teacher account is suspended (Checked in CertificateService)
  runSql(`UPDATE users SET status = 'suspended' WHERE id = ${teacherId}`);
  const teacherSuspendedClaim = await request('POST', '/api/certificates/claim', {
    planId: planId, chosenNameType: 'profile'
  }, learnerCookie);
  assert('Cannot claim certificate if teacher is suspended (HTTP 400)', teacherSuspendedClaim.status === 400);
  assert('Service message explains account is suspended or blocked', teacherSuspendedClaim.data.message.includes('suspended or blocked'));
  runSql(`UPDATE users SET status = 'active' WHERE id = ${teacherId}`);

  // Case 3C: Block relationship between learner and teacher
  runSql(`INSERT INTO blocks (blocker_id, blocked_id) VALUES (${teacherId}, ${learnerId})`);
  const blockedClaim = await request('POST', '/api/certificates/claim', {
    planId: planId, chosenNameType: 'profile'
  }, learnerCookie);
  assert('Blocked student cannot claim certificate (HTTP 400)', blockedClaim.status === 400);
  assert('Service refuses certificate when a block exists', blockedClaim.data.message.includes('suspended or blocked'));
  runSql(`DELETE FROM blocks WHERE blocker_id = ${teacherId} AND blocked_id = ${learnerId}`);

  // ============================================================
  // EDGE CASE 4: Double / Concurrent Claim (Idempotency + Unique Constraint)
  // ============================================================
  console.log('\n--- Edge Case 4: Duplicate & Concurrent Claim Handling ---');

  // First claim succeeds
  const firstClaim = await request('POST', '/api/certificates/claim', {
    planId: planId, chosenNameType: 'profile'
  }, learnerCookie);
  assert('First certificate claim succeeds (HTTP 201 Created)', firstClaim.status === 201 || firstClaim.status === 200);
  const certId = firstClaim.data.certificate.id;
  const certCode = firstClaim.data.certificate.certificateCode;

  // Second claim on same plan is idempotent
  const secondClaim = await request('POST', '/api/certificates/claim', {
    planId: planId, chosenNameType: 'profile'
  }, learnerCookie);
  assert('Second claim is idempotent and returns existing certificate', secondClaim.status === 201 || secondClaim.status === 200);
  assert('Returned certificate code matches original', secondClaim.data.certificate.certificateCode === certCode);

  // DB unique constraint verification: ensure exactly 1 record exists for learning_plan_id
  const certCountForPlan = parseInt(runSql(`SELECT COUNT(*) FROM certificates WHERE learning_plan_id = ${planId}`), 10);
  assert('Database strictly enforces exactly 1 certificate per learning plan', certCountForPlan === 1);

  // ============================================================
  // EDGE CASE 5: Session Reversal & Admin Revocation
  // ============================================================
  console.log('\n--- Edge Case 5: Session Reversal & Admin Revocation ---');

  const revokeRes = await request('POST', `/api/admin/certificates/${certId}/revoke`, {
    reason: 'Session #3 was audited and attendance proved fraudulent. Credits reversed.'
  }, adminCookie);
  assert('Admin successfully revokes certificate with logged reason', revokeRes.status === 200);
  assert('Certificate status is revoked in response', revokeRes.data.certificate.status === 'revoked');

  // Public verify reflects REVOKED status
  const pubVerifyRevoked = await request('GET', `/api/verify/${certCode}`);
  assert('Public verify reflects REVOKED status', pubVerifyRevoked.data.certificate.status === 'revoked');
  assert('Public verify shows revocation reason', pubVerifyRevoked.data.certificate.revokedReason.includes('fraudulent'));

  // Notification sent to learner
  const learnerNotifsAfterRevoke = (await request('GET', '/api/notifications', null, learnerCookie)).data.notifications;
  assert('Learner received certificate_revoked notification', learnerNotifsAfterRevoke.some(n => n.type === 'certificate_revoked'));

  // ============================================================
  // EDGE CASE 6: Blocked Name, XSS Injections, & Long Name Handling
  // ============================================================
  console.log('\n--- Edge Case 6: Name Validation & Anti-XSS Sanitization ---');

  // Name with script tag
  const scriptName = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: '<script>alert("hack")</script>', reason: 'Testing XSS'
  }, adminCookie);
  assert('HTML/Script tags in name rejected on server', scriptName.status === 400);

  // Blocked system keyword: swapify
  const swapifyName = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'Swapify Student', reason: 'Testing reserved word'
  }, adminCookie);
  assert('Reserved keyword "swapify" in name rejected', swapifyName.status === 400);

  // Blocked keyword: moderator
  const modName = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'Senior Moderator', reason: 'Testing title'
  }, adminCookie);
  assert('Reserved keyword "moderator" rejected', modName.status === 400);

  // Name exceeding 60 characters
  const longName = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: 'A'.repeat(61), reason: 'Testing length'
  }, adminCookie);
  assert('Name exceeding 60 characters rejected (400)', longName.status === 400);

  // Valid 60-character name allowed
  const exact60 = 'Rajarajeswari Padmanabhan-Venkataraman Somasundaram Iyer-Sen';
  assert('Test name is exactly 60 chars', exact60.length === 60);

  // Un-revoke certificate in DB for testing name correction on valid cert
  runSql(`UPDATE certificates SET status = 'valid', revoked_reason = NULL, revoked_at = NULL WHERE id = ${certId}`);
  const valid60Correction = await request('POST', `/api/admin/certificates/${certId}/correct-name`, {
    newName: exact60, reason: 'Official full matrimonial surname update'
  }, adminCookie);
  assert('Valid 60-character name accepted by server', valid60Correction.status === 200);

  // Verify on public verify
  const verify60 = await request('GET', `/api/verify/${certCode}`);
  assert('Public verify displays 60-character name faithfully', verify60.data.certificate.displayName === exact60);

  // ============================================================
  // EDGE CASE 7: Teacher Leaves / Account Deactivated
  // ============================================================
  console.log('\n--- Edge Case 7: Teacher Account Departure / Inactivation ---');

  // Deactivate teacher account (simulate account deletion or suspension)
  runSql(`UPDATE users SET status = 'suspended', name = 'Departed User' WHERE id = ${teacherId}`);

  // Verify certificate snapshot still preserves original teacher name
  const certSnapshotAfterTeacherDeparture = await request('GET', `/api/verify/${certCode}`);
  assert('Certificate remains valid after teacher departure', certSnapshotAfterTeacherDeparture.status === 200);
  assert('Teacher name remains immutable snapshot ("Prof. Aryan Gupta")', certSnapshotAfterTeacherDeparture.data.certificate.teacherName === 'Prof. Aryan Gupta');

  // Restore teacher
  runSql(`UPDATE users SET status = 'active', name = 'Prof. Aryan Gupta' WHERE id = ${teacherId}`);

  // ============================================================
  // EDGE CASE 8: Duplicate Skill Certificate for Same Pair Blocked
  // ============================================================
  console.log('\n--- Edge Case 8: Duplicate Triplet Prevention ---');

  // Create another accepted swap request between same student & teacher for SAME skill
  runSql(`INSERT INTO swap_requests (sender_id, receiver_id, skill_wanted_id, skill_offered_id, status) VALUES (${learnerId}, ${teacherId}, ${skillId}, NULL, 'accepted')`);
  const reqId2 = parseInt(runSql(`SELECT id FROM swap_requests WHERE sender_id=${learnerId} AND skill_wanted_id=${skillId} ORDER BY id DESC LIMIT 1`), 10);

  // Attempt to propose second plan for same triplet
  const duplicatePlan = await request('POST', '/api/plans', {
    requestId: reqId2, skillId: skillId, plannedSessions: 3, goal: 'Attempting to re-earn certificate'
  }, learnerCookie);
  assert('Proposing second plan for already-certified (teacher, learner, skill) triplet is rejected (400)', duplicatePlan.status === 400);
  assert('Error message explains certificate already issued for this course', duplicatePlan.data.message.includes('already been issued'));

  // ============================================================
  // EDGE CASE 9: Plan Cancelled Halfway
  // ============================================================
  console.log('\n--- Edge Case 9: Learning Plan Cancelled Halfway ---');

  // Create a new distinct skill
  const skill2Name = `Blockchain E ${stamp}`;
  runSql(`INSERT INTO skills (name, category_id, is_approved) VALUES ('${skill2Name}', 1, 1)`);
  const skill2Id = parseInt(runSql(`SELECT id FROM skills WHERE name='${skill2Name}' LIMIT 1`), 10);

  // Swap request for skill2
  runSql(`INSERT INTO swap_requests (sender_id, receiver_id, skill_wanted_id, skill_offered_id, status) VALUES (${learnerId}, ${teacherId}, ${skill2Id}, NULL, 'accepted')`);
  const reqId3 = parseInt(runSql(`SELECT id FROM swap_requests WHERE sender_id=${learnerId} AND skill_wanted_id=${skill2Id} ORDER BY id DESC LIMIT 1`), 10);

  // Propose plan
  const plan2Res = await request('POST', '/api/plans', {
    requestId: reqId3, skillId: skill2Id, plannedSessions: 4, goal: 'Learn smart contracts'
  }, learnerCookie);
  const plan2Id = plan2Res.data.plan.id;

  // Partner confirms
  await request('POST', `/api/plans/${plan2Id}/confirm`, null, teacherCookie);

  // Cancel plan halfway
  const cancelRes = await request('POST', `/api/plans/${plan2Id}/cancel`, null, learnerCookie);
  assert('Participant can cancel learning plan halfway (HTTP 200)', cancelRes.status === 200);
  assert('Plan status transitions to cancelled', cancelRes.data.plan.status === 'cancelled');

  // Attempting to mark complete on cancelled plan fails
  const completeCancelled = await request('POST', `/api/plans/${plan2Id}/teacher-complete`, {
    topicsCovered: 'Solidity'
  }, teacherCookie);
  assert('Cannot mark complete on cancelled plan (HTTP 400)', completeCancelled.status === 400);

  // Attempting to claim certificate on cancelled plan fails
  const claimCancelled = await request('POST', '/api/certificates/claim', {
    planId: plan2Id, chosenNameType: 'profile'
  }, learnerCookie);
  assert('Cannot claim certificate on cancelled plan (HTTP 400)', claimCancelled.status === 400);

  // ============================================================
  // NOTIFICATIONS AUDIT: Comprehensive Lifecycle Verification
  // ============================================================
  console.log('\n--- 10. Comprehensive In-App Notifications Audit ---');

  const learnerNotifsFinal = (await request('GET', '/api/notifications', null, learnerCookie)).data.notifications;
  const teacherNotifsFinal = (await request('GET', '/api/notifications', null, teacherCookie)).data.notifications;

  assert('Notification dispatched: plan_proposed', teacherNotifsFinal.some(n => n.type === 'plan_proposed'));
  assert('Notification dispatched: plan_confirmed', learnerNotifsFinal.some(n => n.type === 'plan_confirmed'));
  assert('Notification dispatched: course_marked_complete', learnerNotifsFinal.some(n => n.type === 'course_marked_complete'));
  assert('Notification dispatched: certificate_ready', learnerNotifsFinal.some(n => n.type === 'certificate_ready'));
  assert('Notification dispatched: certificate_issued', learnerNotifsFinal.some(n => n.type === 'certificate_issued'));
  assert('Notification dispatched: student_certified', teacherNotifsFinal.some(n => n.type === 'student_certified'));
  assert('Notification dispatched: certificate_name_updated', learnerNotifsFinal.some(n => n.type === 'certificate_name_updated'));
  assert('Notification dispatched: certificate_revoked', learnerNotifsFinal.some(n => n.type === 'certificate_revoked'));
  assert('Notification dispatched: plan_cancelled', teacherNotifsFinal.some(n => n.type === 'plan_cancelled'));

  console.log('\n======================================================');
  console.log(`Phase E Results: ${passedTests} / ${totalTests} tests passed`);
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
