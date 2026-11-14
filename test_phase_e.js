const http = require('http');

function request(options, data = null) {
  return new Promise((resolve, reject) => {
    const req = http.request(options, (res) => {
      let body = '';
      res.on('data', (chunk) => body += chunk);
      res.on('end', () => {
        try {
          resolve({ status: res.statusCode, headers: res.headers, body: JSON.parse(body) });
        } catch (e) {
          resolve({ status: res.statusCode, headers: res.headers, body });
        }
      });
    });
    req.on('error', reject);
    if (data) {
      req.write(typeof data === 'string' ? data : JSON.stringify(data));
    }
    req.end();
  });
}

function extractCookie(headers) {
  const setCookie = headers['set-cookie'];
  if (!setCookie) return null;
  if (Array.isArray(setCookie)) {
    return setCookie.map(c => c.split(';')[0]).join('; ');
  }
  return setCookie.split(';')[0];
}

async function runTests() {
  console.log('========================================');
  console.log('STARTING PHASE E AUTOMATED VERIFICATION');
  console.log('========================================\n');

  let passed = 0;
  let failed = 0;

  function assert(condition, message) {
    if (condition) {
      console.log(`  [PASS] ${message}`);
      passed++;
    } else {
      console.error(`  [FAIL] ${message}`);
      failed++;
    }
  }

  // 1. Setup Student Accounts
  console.log('1. Setting up students for Badges & Levels');
  const u1Email = `phase_e_student1_${Date.now()}@iitd.ac.in`;
  const u2Email = `phase_e_student2_${Date.now()}@iitd.ac.in`;
  let u1Cookie = null;
  let u1Id = null;
  let u2Cookie = null;
  let u2Id = null;

  try {
    const u1Res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/signup',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      name: 'Aditi Rao',
      email: u1Email,
      password: 'Password123!',
      confirmPassword: 'Password123!',
      college: 'IIT Delhi',
      city: 'Delhi'
    });
    assert(u1Res.status === 201 || u1Res.status === 200, 'Student 1 signed up');
    u1Cookie = extractCookie(u1Res.headers);

    const me1 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/me',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    u1Id = me1.body.user.id;

    const u2Res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/signup',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      name: 'Vikram Joshi',
      email: u2Email,
      password: 'Password123!',
      confirmPassword: 'Password123!',
      college: 'IIT Delhi',
      city: 'Delhi'
    });
    assert(u2Res.status === 201 || u2Res.status === 200, 'Student 2 signed up');
    u2Cookie = extractCookie(u2Res.headers);

    const me2 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/me',
      method: 'GET',
      headers: { 'Cookie': u2Cookie }
    });
    u2Id = me2.body.user.id;
  } catch (e) {
    assert(false, 'Setup failed: ' + e.message);
  }

  // 2. Test GET /api/badges/me (Initial state)
  console.log('\n2. Testing GET /api/badges/me (Initial Level & Badges)');
  try {
    const badgesRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/badges/me',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    assert(badgesRes.status === 200, 'GET /api/badges/me returned 200 OK');
    assert(badgesRes.body.success === true, 'Response success is true');
    assert(badgesRes.body.level !== undefined, 'User level object returned');
    assert(badgesRes.body.level.level === 1, 'Initial level is 1');
    assert(badgesRes.body.level.title === 'Newbie', 'Initial title is "Newbie"');
    assert(badgesRes.body.level.sessionsTaught === 0, 'sessionsTaught is 0');

    assert(Array.isArray(badgesRes.body.badges), 'Badges is an array');
    assert(badgesRes.body.badges.length === 7, 'All 7 platform badges returned');

    const badgeCodes = badgesRes.body.badges.map(b => b.code);
    const expectedCodes = ['first_step', 'reliable', 'high_five', 'top_teacher', 'polymath', 'demand_crusher', 'early_bird'];
    const allFound = expectedCodes.every(c => badgeCodes.includes(c));
    assert(allFound, 'All 7 required badge codes are present: ' + badgeCodes.join(', '));

    const earnedCount = badgesRes.body.badges.filter(b => b.is_earned).length;
    assert(earnedCount === 0, 'Initial earned badges count is 0');
  } catch (e) {
    assert(false, 'Badges initial test threw: ' + e.message);
  }

  // 3. Complete a Session and verify first_step Badge & Notification
  console.log('\n3. Testing Automatic Badge Award on Session Completion (first_step)');
  try {
    // Student 2 adds teach skill (Python)
    await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/skills/me',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u2Cookie }
    }, { skill_id: 1, type: 'teach', level: 'intermediate', description: 'Python teaching' });

    // Student 1 sends swap request
    const reqRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/requests',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u1Cookie }
    }, { receiver_id: u2Id, skill_wanted_id: 1, message: 'Lets swap Python!' });
    const requestId = reqRes.body.request_id || (reqRes.body.request ? reqRes.body.request.id : null);

    // Student 2 accepts
    await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/requests/${requestId}/accept`,
      method: 'PUT',
      headers: { 'Cookie': u2Cookie }
    });

    // Student 1 schedules session
    const futureDate = new Date(Date.now() + 24 * 3600 * 1000).toISOString().slice(0, 19).replace('T', ' ');
    const sessRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/sessions',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u1Cookie }
    }, {
      request_id: requestId,
      scheduled_at: futureDate,
      mode: 'online',
      location_or_link: 'https://meet.jit.si/swapify_test_' + Date.now(),
      duration_minutes: 60
    });
    const sessionId = sessRes.body.session_id || (sessRes.body.session ? sessRes.body.session.id : null);

    // Student 2 confirms
    await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/sessions/${sessionId}/confirm`,
      method: 'POST',
      headers: { 'Cookie': u2Cookie }
    });

    // Update scheduled_at in MySQL to 30 minutes in the past so the 15-min anti-cheating check passes
    const { execSync } = require('child_process');
    execSync(`& "C:\\New folder\\mysql\\bin\\mysql.exe" -u root -D swapify_db -e "UPDATE sessions SET scheduled_at = DATE_SUB(NOW(), INTERVAL 30 MINUTE) WHERE id = ${sessionId};"`, { shell: 'powershell' });

    // Both mark completed
    await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/sessions/${sessionId}/complete`,
      method: 'POST',
      headers: { 'Cookie': u1Cookie }
    });
    const finalComplete = await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/sessions/${sessionId}/complete`,
      method: 'POST',
      headers: { 'Cookie': u2Cookie }
    });
    assert(finalComplete.status === 200, 'Session completed by both participants');

    // Check badges for Student 1
    const u1BadgesAfter = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/badges/me',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    const firstStepBadge = u1BadgesAfter.body.badges.find(b => b.code === 'first_step');
    assert(firstStepBadge && firstStepBadge.is_earned === true, 'first_step badge awarded automatically upon completing first swap');

    // Check in-app notification for badge
    const notifsRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/notifications',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    const badgeNotif = notifsRes.body.notifications && notifsRes.body.notifications.find(n => n.type === 'badge_earned');
    assert(badgeNotif !== undefined, 'In-app notification delivered for badge_earned');
    assert(badgeNotif && badgeNotif.text.includes('First Step'), 'Notification mentions "First Step" badge');

    // Idempotency check: Calling check again does NOT duplicate
    const u1BadgesAgain = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/badges/me',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    const firstStepCount = u1BadgesAgain.body.badges.filter(b => b.code === 'first_step' && b.is_earned).length;
    assert(firstStepCount === 1, 'first_step badge is strictly idempotent (earned exactly once)');
  } catch (e) {
    assert(false, 'Badge award test threw: ' + e.message);
  }

  // 4. Test Public Profile (Level & Badges Display, Zero Credits Exposure)
  console.log('\n4. Testing Public Profile (Level & Badges Display, Strict Zero Credits Policy)');
  try {
    const pubRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/profile/${u1Id}`,
      method: 'GET'
    });
    assert(pubRes.status === 200, 'GET /api/profile/{id} returned 200 OK');
    assert(pubRes.body.user !== undefined, 'Public user object returned');
    assert(pubRes.body.user.level !== undefined, 'Public profile includes teacher level');
    assert(pubRes.body.user.badges !== undefined, 'Public profile includes badges showcase');

    // STRICT PRIVACY CHECK: Credits must NEVER be exposed
    assert(pubRes.body.user.available_balance === undefined, 'Public profile does NOT expose available_balance');
    assert(pubRes.body.user.pending_balance === undefined, 'Public profile does NOT expose pending_balance');
    assert(pubRes.body.user.credits === undefined, 'Public profile does NOT expose credits');
    assert(pubRes.body.user.wallet === undefined, 'Public profile does NOT expose wallet');
  } catch (e) {
    assert(false, 'Public profile test threw: ' + e.message);
  }

  // 5. Test Leaderboard (/api/leaderboard)
  console.log('\n5. Testing GET /api/leaderboard (Monthly Rankings & Zero Credits)');
  try {
    const lbRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/leaderboard',
      method: 'GET'
    });
    assert(lbRes.status === 200, 'GET /api/leaderboard returned 200 OK');
    assert(lbRes.body.success === true, 'Leaderboard success is true');
    assert(Array.isArray(lbRes.body.leaderboard), 'leaderboard is an array');

    if (lbRes.body.leaderboard.length > 0) {
      const topTeacher = lbRes.body.leaderboard[0];
      assert(topTeacher.rank === 1, 'First entry has rank 1');
      assert(topTeacher.name !== undefined, 'Entry has student name: ' + topTeacher.name);
      assert(topTeacher.college !== undefined, 'Entry has college: ' + topTeacher.college);
      assert(topTeacher.level !== undefined, 'Entry has level object: ' + topTeacher.level.title);
      assert(topTeacher.sessions_taught_month !== undefined, 'Entry has sessions_taught_month: ' + topTeacher.sessions_taught_month);
      assert(topTeacher.badges_count !== undefined, 'Entry has badges_count: ' + topTeacher.badges_count);

      // STRICT PRIVACY CHECK: Never show credits on leaderboard
      assert(topTeacher.credits === undefined, 'Leaderboard entry does NOT expose credits');
      assert(topTeacher.available_balance === undefined, 'Leaderboard entry does NOT expose available_balance');
      assert(topTeacher.balance === undefined, 'Leaderboard entry does NOT expose balance');
    }
  } catch (e) {
    assert(false, 'Leaderboard test threw: ' + e.message);
  }

  // 6. Test Frontend Routes
  console.log('\n6. Testing Frontend Page Routes (/leaderboard)');
  try {
    const lbPage = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/leaderboard',
      method: 'GET'
    });
    assert(lbPage.status === 200, 'GET /leaderboard returns 200 OK');
    assert(lbPage.body.includes('Campus Teaching Leaderboard'), 'leaderboard.html contains "Campus Teaching Leaderboard"');
    assert(lbPage.body.includes('Fair Play'), 'leaderboard.html contains Fair Play & anti-gaming note');

    const profPage = await request({
      hostname: 'localhost',
      port: 5000,
      path: `/profile/${u1Id}`,
      method: 'GET'
    });
    assert(profPage.status === 200, 'GET /profile/{id} returns 200 OK');
    assert(profPage.body.includes('teacher-level-badge'), 'profile.html contains teacher-level-badge element');
    assert(profPage.body.includes('Campus Achievement Badges'), 'profile.html contains Campus Achievement Badges section');
  } catch (e) {
    assert(false, 'Frontend routes test threw: ' + e.message);
  }

  console.log('\n========================================');
  console.log(`PHASE E RESULTS: ${passed} PASSED, ${failed} FAILED`);
  console.log('========================================');
  process.exit(failed > 0 ? 1 : 0);
}

runTests();
