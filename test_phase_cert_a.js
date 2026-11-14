// test_phase_cert_a.js
// Automated verification suite for Phase A: Course Learning Plans & Completion Gating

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
  console.log('📜 SWAPIFY COMPLETION CERTIFICATES - PHASE A VERIFICATION');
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

  // --- Step 1: Database Schema Audit ---
  console.log('--- Step 1: Database Tables & Constraints Audit ---');
  const planTable = runSql("SHOW TABLES LIKE 'learning_plans';");
  assert('Table `learning_plans` exists in swapify_db', planTable.includes('learning_plans'));

  const certTable = runSql("SHOW TABLES LIKE 'certificates';");
  assert('Table `certificates` exists in swapify_db', certTable.includes('certificates'));

  const planColumns = runSql("SHOW COLUMNS FROM learning_plans;");
  assert('learning_plans has id', planColumns.includes('id'));
  assert('learning_plans has request_id', planColumns.includes('request_id'));
  assert('learning_plans has skill_id', planColumns.includes('skill_id'));
  assert('learning_plans has learner_id', planColumns.includes('learner_id'));
  assert('learning_plans has teacher_id', planColumns.includes('teacher_id'));
  assert('learning_plans has planned_sessions', planColumns.includes('planned_sessions'));
  assert('learning_plans has goal', planColumns.includes('goal'));
  assert('learning_plans has topics_covered', planColumns.includes('topics_covered'));
  assert('learning_plans has status enum', planColumns.includes('status'));
  assert('learning_plans has completed_at', planColumns.includes('completed_at'));

  const certColumns = runSql("SHOW COLUMNS FROM certificates;");
  assert('certificates has certificate_code', certColumns.includes('certificate_code'));
  assert('certificates has learning_plan_id', certColumns.includes('learning_plan_id'));
  assert('certificates has display_name copy', certColumns.includes('display_name'));
  assert('certificates has teacher_name copy', certColumns.includes('teacher_name'));
  assert('certificates has skill_name copy', certColumns.includes('skill_name'));
  assert('certificates has sessions_count', certColumns.includes('sessions_count'));
  assert('certificates has total_minutes', certColumns.includes('total_minutes'));
  assert('certificates has topics_covered', certColumns.includes('topics_covered'));
  assert('certificates has status (valid/revoked)', certColumns.includes('status'));

  // --- Step 2: Create Test Users & Accepted Swap Request ---
  console.log('\n--- Step 2: Register Two Students & Establish Accepted Swap ---');
  const timestamp = Date.now();
  const learnerEmail = `learner_${timestamp}@college.edu`;
  const teacherEmail = `teacher_${timestamp}@college.edu`;

  // Register learner
  const reg1 = await request('POST', '/api/auth/signup', {
    name: 'Riya Sharma',
    email: learnerEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'IIT Delhi',
    city: 'New Delhi'
  });
  assert('Learner student registered', reg1.status === 201 || reg1.status === 200);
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
  assert('Teacher student registered', reg2.status === 201 || reg2.status === 200);
  const teacherCookie = extractCookie(reg2.setCookie);
  const teacherMe = await request('GET', '/api/auth/me', null, teacherCookie);
  const teacherId = teacherMe.data.user.id;

  // Teacher offers a skill (e.g. Python Programming)
  const skillRow = runSql("SELECT id FROM skills WHERE name LIKE '%Python%' LIMIT 1;");
  let skillId = parseInt(skillRow, 10);
  if (isNaN(skillId)) {
    const firstSkill = runSql("SELECT id FROM skills LIMIT 1;");
    skillId = parseInt(firstSkill, 10);
  }

  // Register teaching skill for teacher
  runSql(`INSERT INTO user_skills (user_id, skill_id, type, level, created_at)
          VALUES (${teacherId}, ${skillId}, 'teach', 'intermediate', NOW());`);

  // Learner sends swap proposal to teacher
  const swapRes = await request('POST', '/api/requests', {
    receiver_id: teacherId,
    skill_wanted_id: skillId,
    message: 'Excited to learn Python from you!',
    meeting_mode: 'online'
  }, learnerCookie);
  assert('Swap proposal sent by learner', swapRes.status === 201 && swapRes.data.success);
  const requestId = swapRes.data.request_id || swapRes.data.requestId;

  // Teacher accepts swap proposal
  const acceptRes = await request('PUT', `/api/requests/${requestId}/accept`, {}, teacherCookie);
  assert('Teacher accepts swap proposal (status=accepted)', acceptRes.status === 200 && acceptRes.data.success);

  // --- Step 3: Learning Plan Creation Validation Rules ---
  console.log('\n--- Step 3: Server-Side Validation on Plan Creation ---');

  // Rule: Planned sessions < 3 rejected
  const lowSessions = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 2,
    goal: 'Learn basics quickly'
  }, learnerCookie);
  assert('Reject planned sessions < 3 (min 3)', lowSessions.status === 400);

  // Rule: Planned sessions > 10 rejected
  const highSessions = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 11,
    goal: 'Way too many sessions planned'
  }, learnerCookie);
  assert('Reject planned sessions > 10 (max 10)', highSessions.status === 400);

  // Rule: Goal max 150 characters
  const longGoal = 'G'.repeat(151);
  const goalTooLong = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 4,
    goal: longGoal
  }, learnerCookie);
  assert('Reject goal exceeding 150 characters', goalTooLong.status === 400);

  // Valid proposal: 4 sessions, goal under 150 characters
  const validGoal = 'Master core Python data structures, loops, functions and build a mini CLI tool';
  const createRes = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 4,
    goal: validGoal
  }, learnerCookie);
  assert('Valid plan proposed successfully (HTTP 201)', createRes.status === 201 && createRes.data.success);
  const plan = createRes.data.plan;
  const planId = plan.id;
  assert('Plan initial status is `proposed`', plan.status === 'proposed');
  assert('Learner correctly mapped to Riya Sharma', plan.learnerId === learnerId);
  assert('Teacher correctly mapped to Aman Verma', plan.teacherId === teacherId);

  // --- Step 4: Plan Confirmation ---
  console.log('\n--- Step 4: Partner Confirms Learning Plan ---');
  const confirmRes = await request('POST', `/api/plans/${planId}/confirm`, {}, teacherCookie);
  assert('Teacher confirms proposed plan (HTTP 200)', confirmRes.status === 200 && confirmRes.data.success);
  assert('Plan status transitions to `active`', confirmRes.data.plan.status === 'active');

  // Duplicate plan for same triplet rejected
  const dupPlan = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 5,
    goal: 'Another plan for same course'
  }, learnerCookie);
  assert('Prevent duplicate active plan for same (teacher, learner, skill) triplet', dupPlan.status === 400);

  // --- Step 5: Server-Side Criteria Before Completion ---
  console.log('\n--- Step 5: Enforce Min 3 Sessions & Min 120 Minutes on Server ---');

  // Attempt 1: 0 completed sessions
  const comp0 = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Syntax, functions and lists'
  }, teacherCookie);
  assert('Reject completion when 0 sessions confirmed', comp0.status === 400);

  // Insert 2 completed sessions of 60 mins each (2 sessions = 120 mins, but < 3 sessions)
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at)
          VALUES (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW());`);

  const comp2 = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Syntax, functions and lists'
  }, teacherCookie);
  assert('Reject completion when 2 sessions confirmed (< 3 sessions)', comp2.status === 400);

  // Insert 3rd session, but reduce duration so total minutes = 30 + 30 + 30 = 90 mins (< 120 mins)
  runSql(`UPDATE sessions SET duration_minutes = 30 WHERE request_id = ${requestId};`);
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at)
          VALUES (${requestId}, ${teacherId}, NOW(), 30, 'online', 'https://meet.jit.si/swapify', 'completed', NOW());`);

  const compMin = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Syntax, functions and lists'
  }, teacherCookie);
  assert('Reject completion when total minutes < 120 mins (current: 90 mins)', compMin.status === 400);

  // Now satisfy all criteria: 4 completed sessions of 60 minutes = 240 minutes (>= 3 sessions & >= 120 mins)
  runSql(`UPDATE sessions SET duration_minutes = 60 WHERE request_id = ${requestId};`);
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at)
          VALUES (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW());`);

  // Topics covered validation: max 200 characters
  const longTopics = 'T'.repeat(201);
  const topicsTooLong = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: longTopics
  }, teacherCookie);
  assert('Reject topics covered exceeding 200 characters', topicsTooLong.status === 400);

  // Valid Teacher Mark Complete
  const validTopics = 'Variables, control flow, functions, lists, dictionaries, files, and mini quiz app.';
  const compValid = await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: validTopics
  }, teacherCookie);
  assert('Teacher marks course complete with valid criteria met (HTTP 200)', compValid.status === 200 && compValid.data.success);
  assert('Plan status is `teacher_completed`', compValid.data.plan.status === 'teacher_completed');
  assert('Topics covered saved on plan', compValid.data.plan.topicsCovered === validTopics);

  // --- Step 6: Learner Confirms Course Completion ---
  console.log('\n--- Step 6: Learner Confirms Course Completion ---');

  // Teacher cannot confirm on behalf of learner
  const teacherTriesConfirm = await request('POST', `/api/plans/${planId}/learner-confirm`, {}, teacherCookie);
  assert('Teacher cannot confirm on behalf of learner (HTTP 403)', teacherTriesConfirm.status === 403);

  // Learner confirms
  const learnerConfirms = await request('POST', `/api/plans/${planId}/learner-confirm`, {}, learnerCookie);
  assert('Learner confirms course completion (HTTP 200)', learnerConfirms.status === 200 && learnerConfirms.data.success);
  assert('Plan status is now `completed`', learnerConfirms.data.plan.status === 'completed');

  // --- Step 7: Query Plan & Session Audit via API ---
  console.log('\n--- Step 7: Real-Time Session & Progress Calculation Audit ---');
  const planQuery = await request('GET', `/api/plans/request/${requestId}`, null, learnerCookie);
  assert('GET /api/plans/request/{requestId} returns plan', planQuery.status === 200 && planQuery.data.plan);
  assert('Server counts exactly 4 completed sessions', planQuery.data.plan.completedSessions === 4);
  assert('Server counts exactly 240 confirmed minutes', planQuery.data.plan.totalMinutes === 240);
  assert('Course plan completed_at timestamp is populated', planQuery.data.plan.completedAt !== null);

  // --- Step 8: Notifications Audit ---
  console.log('\n--- Step 8: In-App Notifications Verification ---');
  const notifRows = runSql(`SELECT type FROM notifications WHERE user_id IN (${learnerId}, ${teacherId}) ORDER BY id ASC;`);
  assert('Notification `plan_proposed` was sent', notifRows.includes('plan_proposed'));
  assert('Notification `plan_confirmed` was sent', notifRows.includes('plan_confirmed'));
  assert('Notification `course_marked_complete` was sent', notifRows.includes('course_marked_complete'));
  assert('Notification `certificate_ready` was sent to learner', notifRows.includes('certificate_ready'));

  console.log('\n===============================================================');
  console.log(`📊 PHASE A RESULTS: ${passed} / ${total} TESTS PASSED`);
  if (passed === total) {
    console.log('🎉 ALL PHASE A SPECIFICATIONS AND AUDITS VERIFIED 100%!');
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
