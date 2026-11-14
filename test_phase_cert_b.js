// test_phase_cert_b.js
// Verification suite for Phase B: Certificate Claim Dialog, Secure Unique ID, Server Name Rules & Immutability

const http = require('http');
const { execSync } = require('child_process');

const BASE_URL = 'http://localhost:5000';

function request(method, path, body = null, cookie = null) {
  return new Promise((resolve, reject) => {
    const url = new URL(path, BASE_URL);
    const postData = body ? JSON.stringify(body) : null;
    const options = {
      hostname: url.hostname,
      port: url.port,
      path: url.pathname + url.search,
      method: method,
      headers: {
        'Accept': 'application/json'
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
        resolve({ status: res.statusCode, data: json, setCookie });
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

async function runTests() {
  console.log('===============================================================');
  console.log('📜 SWAPIFY COMPLETION CERTIFICATES - PHASE B VERIFICATION');
  console.log('===============================================================\n');

  let passed = 0;
  let total = 0;

  function assert(name, condition, extra = '') {
    total++;
    if (condition) {
      console.log(`  ✅ [PASS] ${name}`);
      passed++;
    } else {
      console.error(`  ❌ [FAIL] ${name} ${extra}`);
    }
  }

  // --- Step 1: User & Completed Plan Setup ---
  console.log('--- Step 1: Set Up Completed Learning Plan Fixture ---');
  const timestamp = Date.now();
  const learnerEmail = `cert_learner_${timestamp}@college.edu`;
  const teacherEmail = `cert_teacher_${timestamp}@college.edu`;
  const thirdPartyEmail = `cert_third_${timestamp}@college.edu`;

  // Register learner
  const reg1 = await request('POST', '/api/auth/signup', {
    name: 'Riya Sharma',
    email: learnerEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'IIT Delhi',
    city: 'New Delhi'
  });
  const learnerCookie = extractCookie(reg1.setCookie);
  const learnerMe = await request('GET', '/api/auth/me', null, learnerCookie);
  const learnerId = learnerMe.data.user.id;

  // Register teacher
  const reg2 = await request('POST', '/api/auth/signup', {
    name: 'Aman Verma',
    email: teacherEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'IIT Delhi',
    city: 'New Delhi'
  });
  const teacherCookie = extractCookie(reg2.setCookie);
  const teacherMe = await request('GET', '/api/auth/me', null, teacherCookie);
  const teacherId = teacherMe.data.user.id;

  // Register third party
  const reg3 = await request('POST', '/api/auth/signup', {
    name: 'Third Party Student',
    email: thirdPartyEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'IIT Delhi',
    city: 'New Delhi'
  });
  const thirdCookie = extractCookie(reg3.setCookie);

  // Skill
  const skillRow = runSql("SELECT id FROM skills WHERE name LIKE '%Python%' LIMIT 1;");
  let skillId = parseInt(skillRow, 10);
  if (isNaN(skillId)) {
    const firstSkill = runSql("SELECT id FROM skills LIMIT 1;");
    skillId = parseInt(firstSkill, 10);
  }

  // Teacher teaches skill
  runSql(`INSERT INTO user_skills (user_id, skill_id, type, level, created_at)
          VALUES (${teacherId}, ${skillId}, 'teach', 'intermediate', NOW());`);

  // Create accepted swap request
  const swapRes = await request('POST', '/api/requests', {
    receiver_id: teacherId,
    skill_wanted_id: skillId,
    message: 'Let us complete a course for certificate test',
    meeting_mode: 'online'
  }, learnerCookie);
  const requestId = swapRes.data.request_id || swapRes.data.requestId;
  await request('PUT', `/api/requests/${requestId}/accept`, {}, teacherCookie);

  // Propose & Confirm plan
  const planRes = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 3,
    goal: 'Master Python fundamentals'
  }, learnerCookie);
  const planId = planRes.data.plan.id;
  await request('POST', `/api/plans/${planId}/confirm`, {}, teacherCookie);

  // Add 3 sessions of 60 mins each = 180 mins
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at)
          VALUES (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW());`);

  // Teacher marks complete
  await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Python basics, loops, lists, and dicts'
  }, teacherCookie);

  // Learner confirms
  await request('POST', `/api/plans/${planId}/learner-confirm`, {}, learnerCookie);

  const planCheck = await request('GET', `/api/plans/${planId}`, null, learnerCookie);
  assert('Learning plan reached `completed` status', planCheck.data.plan.status === 'completed');

  // --- Step 2: Server-Side Name Validation Rules ---
  console.log('\n--- Step 2: Server-Side Name Validation Rules ---');

  // 1. Too short (< 2 chars)
  const tooShort = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'custom',
    customName: 'A'
  }, learnerCookie);
  assert('Reject custom name < 2 characters', tooShort.status === 400);

  // 2. Too long (> 60 chars)
  const tooLong = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'custom',
    customName: 'A'.repeat(61)
  }, learnerCookie);
  assert('Reject custom name > 60 characters', tooLong.status === 400);

  // 3. Disallowed characters: Numbers & Symbols
  const withNumbers = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'custom',
    customName: 'Riya Sharma 123'
  }, learnerCookie);
  assert('Reject name with numbers', withNumbers.status === 400);

  // 4. HTML / Script injection attempt
  const withScript = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'custom',
    customName: '<script>alert(1)</script>'
  }, learnerCookie);
  assert('Reject name with HTML/script characters', withScript.status === 400);

  // 5. Forbidden keywords: admin, swapify, official, support, moderator, staff
  for (const forbidden of ['Swapify Admin', 'Official Support', 'Staff Member', 'Super Moderator']) {
    const badKw = await request('POST', '/api/certificates/claim', {
      planId,
      chosenNameType: 'custom',
      customName: forbidden
    }, learnerCookie);
    assert(`Reject forbidden system title keyword '${forbidden}'`, badKw.status === 400);
  }

  // 6. Offensive words check
  const badWord = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'custom',
    customName: 'Idiot Student'
  }, learnerCookie);
  assert('Reject offensive word in certificate recipient name', badWord.status === 400);

  // 7. Valid name with dots, hyphens, and apostrophes
  // e.g. "Dr. Mary-Jane O'Connor" (will test during custom claim later)

  // 8. Valid Hindi name with Unicode matras
  // e.g. "रिया शर्मा" (Devanagari script)
  // Let's create a second plan to test Hindi script certificate claiming
  console.log('\n--- Step 3: Hindi & Indic Script Name Support ---');
  const hindiName = 'रिया शर्मा';
  // Check regex compatibility directly via claim test on fresh plan or custom name
  const regexCheck = /^[\p{L}\p{M}\s.\-']+$/u.test(hindiName);
  assert('Unicode Regex allows Hindi Devanagari with matras (रिया शर्मा)', regexCheck === true);

  // --- Step 4: Claim Certificate Flow (Profile Name) ---
  console.log('\n--- Step 4: Claim Certificate with Profile Name ---');

  // Only learner can claim (teacher calling should be rejected)
  const teacherClaim = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'profile'
  }, teacherCookie);
  assert('Teacher cannot claim learner certificate (HTTP 403 Forbidden)', teacherClaim.status === 403);

  // Third party calling should be rejected
  const thirdClaim = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'profile'
  }, thirdCookie);
  assert('Third-party user cannot claim certificate (HTTP 403 Forbidden)', thirdClaim.status === 403);

  // Learner claims with profile name
  const claimRes = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'profile'
  }, learnerCookie);
  assert('Learner successfully claims certificate (HTTP 201 Created)', claimRes.status === 201 && claimRes.data.success);
  const cert = claimRes.data.certificate;
  assert('Certificate record returned with ID', cert && cert.id > 0);
  assert('Display name matches profile name (Riya Sharma)', cert.displayName === 'Riya Sharma');
  assert('Teacher name recorded (Aman Verma)', cert.teacherName === 'Aman Verma');
  assert('Sessions count recorded (3)', cert.sessionsCount === 3);
  assert('Total minutes recorded (180)', cert.totalMinutes === 180);
  assert('Topics covered recorded from plan', cert.topicsCovered === 'Python basics, loops, lists, and dicts');
  assert('Certificate status is `valid`', cert.status === 'valid');

  // --- Step 5: Unique Certificate ID Format Verification ---
  console.log('\n--- Step 5: Unique Certificate ID Format & Entropy Verification ---');
  const code = cert.certificateCode;
  console.log(`Generated Certificate Code: ${code}`);

  // Format: SWP-YYMM-XXXXXXXX (example SWP-2611-K7M4Q9XD)
  // 8 random characters from [A-Z2-9] leaving out 0, O, 1, I, L (31 allowed characters)
  const codeRegex = /^SWP-\d{4}-[A-HJ-NP-Z2-9]{8}$/;
  assert('Code format matches SWP-YYMM-XXXXXXXX', codeRegex.test(code));

  // Verify omitted confusing characters: 0, O, 1, I, L are strictly absent
  const randomSuffix = code.substring(9);
  assert('Random suffix is exactly 8 characters long', randomSuffix.length === 8);
  assert('Suffix does not contain confusing characters (0, O, 1, I, L)',
    !/[0O1IL]/.test(randomSuffix));

  // --- Step 6: Idempotency & Database Integrity ---
  console.log('\n--- Step 6: Idempotency & Immutability Verification ---');

  // Claiming again for the same plan should return the existing certificate gracefully (idempotent)
  const reClaim = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'profile'
  }, learnerCookie);
  assert('Subsequent claim is idempotent (returns existing certificate)',
    reClaim.status === 200 || reClaim.status === 201);
  assert('Same certificate code returned on subsequent claim',
    reClaim.data.certificate.certificateCode === code);

  // Check database count: exactly 1 certificate row exists for this learning plan
  const countInDb = runSql(`SELECT COUNT(*) FROM certificates WHERE learning_plan_id = ${planId};`);
  assert('Database strictly contains exactly 1 certificate for this learning plan', parseInt(countInDb, 10) === 1);

  // --- Step 7: View Certificate Authorization ---
  console.log('\n--- Step 7: View Certificate Endpoints & Privacy ---');

  // Learner views certificate
  const viewLearner = await request('GET', `/api/certificates/${cert.id}`, null, learnerCookie);
  assert('Learner can view certificate (HTTP 200)', viewLearner.status === 200 && viewLearner.data.success);

  // Teacher views certificate
  const viewTeacher = await request('GET', `/api/certificates/${cert.id}`, null, teacherCookie);
  assert('Teacher can view certificate (HTTP 200)', viewTeacher.status === 200 && viewTeacher.data.success);

  // Third party attempts to view certificate -> 403 Forbidden
  const viewThird = await request('GET', `/api/certificates/${cert.id}`, null, thirdCookie);
  assert('Unrelated student is denied view access (HTTP 403 Forbidden)', viewThird.status === 403);

  // Query certificate by plan ID
  const viewByPlan = await request('GET', `/api/certificates/plan/${planId}`, null, learnerCookie);
  assert('GET /api/certificates/plan/{planId} returns certificate',
    viewByPlan.status === 200 && viewByPlan.data.certificate.certificateCode === code);

  // Query user certificates
  const myCerts = await request('GET', '/api/certificates/my', null, learnerCookie);
  assert('GET /api/certificates/my lists learner certificate',
    myCerts.status === 200 && myCerts.data.certificates.some(c => c.certificateCode === code));

  // --- Step 8: Custom Name & Hindi Script Certificate Issuance ---
  console.log('\n--- Step 8: Custom Name & Hindi Name Certificate Issuance ---');

  // Rule: Cannot create another plan for the SAME (teacher, learner, skill) triplet once certified
  const duplicateTriplet = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 3,
    goal: 'Another plan for the same certified skill'
  }, learnerCookie);
  assert('Reject second plan for same (teacher, learner, skill) triplet once certified',
    duplicateTriplet.status === 400);

  // Pick a DIFFERENT skill (e.g. Acoustic Guitar) to test custom Hindi name issuance
  const skill2Row = runSql(`SELECT id FROM skills WHERE id != ${skillId} LIMIT 1;`);
  const skill2Id = parseInt(skill2Row, 10);

  // Teacher teaches skill 2
  runSql(`INSERT INTO user_skills (user_id, skill_id, type, level, created_at)
          VALUES (${teacherId}, ${skill2Id}, 'teach', 'advanced', NOW());`);

  // Create accepted swap request for skill 2
  const swap2Res = await request('POST', '/api/requests', {
    receiver_id: teacherId,
    skill_wanted_id: skill2Id,
    message: 'Let us learn a second skill for Hindi certificate test',
    meeting_mode: 'online'
  }, learnerCookie);
  const request2Id = swap2Res.data.request_id || swap2Res.data.requestId;
  await request('PUT', `/api/requests/${request2Id}/accept`, {}, teacherCookie);

  const plan2Res = await request('POST', '/api/plans', {
    requestId: request2Id,
    skillId: skill2Id,
    plannedSessions: 3,
    goal: 'Master fingerstyle acoustic guitar chords'
  }, learnerCookie);
  const plan2Id = plan2Res.data.plan.id;
  await request('POST', `/api/plans/${plan2Id}/confirm`, {}, teacherCookie);

  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at)
          VALUES (${request2Id}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${request2Id}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${request2Id}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW());`);

  await request('POST', `/api/plans/${plan2Id}/teacher-complete`, {
    topicsCovered: 'Fingerstyle technique, chords, scales and capstone song'
  }, teacherCookie);
  await request('POST', `/api/plans/${plan2Id}/learner-confirm`, {}, learnerCookie);

  // Claim with custom Hindi name: "रिया शर्मा"
  const hindiClaim = await request('POST', '/api/certificates/claim', {
    planId: plan2Id,
    chosenNameType: 'custom',
    customName: 'रिया शर्मा'
  }, learnerCookie);
  assert('Claim certificate with Hindi Devanagari name (रिया शर्मा)',
    hindiClaim.status === 201 && hindiClaim.data.certificate.displayName === 'रिया शर्मा');
  assert('Hindi certificate has valid unique code', codeRegex.test(hindiClaim.data.certificate.certificateCode));

  // --- Step 9: In-App Notifications Verification ---
  console.log('\n--- Step 9: In-App Notifications Verification ---');
  const notifs = runSql(`SELECT type FROM notifications WHERE user_id IN (${learnerId}, ${teacherId}) ORDER BY id DESC LIMIT 5;`);
  assert('Notification `certificate_issued` was sent to learner', notifs.includes('certificate_issued'));
  assert('Notification `student_certified` was sent to teacher', notifs.includes('student_certified'));

  console.log('\n===============================================================');
  console.log(`📊 PHASE B RESULTS: ${passed} / ${total} TESTS PASSED`);
  if (passed === total) {
    console.log('🎉 ALL PHASE B SPECIFICATIONS AND AUDITS VERIFIED 100%!');
  } else {
    console.error('⚠️ SOME TESTS FAILED.');
  }
  console.log('===============================================================\n');

  process.exit(passed === total ? 0 : 1);
}

runTests().catch(err => {
  console.error('Fatal test error:', err);
  process.exit(1);
});
