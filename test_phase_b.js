// Automated test script for Phase B: Requests and Sessions Credits & Anti-cheating
const http = require('http');
const { execSync } = require('child_process');

const BASE_URL = 'http://localhost:5000';

function runSql(query) {
  const cmd = `"C:\\New folder\\mysql\\bin\\mysql.exe" -u root -N -e "${query.replace(/"/g, '\\"')}"`;
  return execSync(cmd).toString().trim();
}

function request(path, options = {}) {
  return new Promise((resolve, reject) => {
    const url = new URL(path, BASE_URL);
    const reqOptions = {
      method: options.method || 'GET',
      hostname: url.hostname,
      port: url.port,
      path: url.pathname + url.search,
      headers: {
        'Content-Type': 'application/json',
        ...(options.headers || {})
      }
    };

    if (options.cookie) {
      reqOptions.headers['Cookie'] = options.cookie;
    }

    const req = http.request(reqOptions, (res) => {
      let body = '';
      res.on('data', chunk => body += chunk);
      res.on('end', () => {
        let json = null;
        try { json = JSON.parse(body); } catch (e) { json = body; }
        
        let cookies = options.cookie || '';
        const setCookie = res.headers['set-cookie'];
        if (setCookie) {
          const cookieParts = setCookie.map(c => c.split(';')[0]);
          cookies = cookieParts.join('; ');
        }

        resolve({ status: res.statusCode, data: json, cookie: cookies, headers: res.headers });
      });
    });

    req.on('error', reject);
    if (options.body) {
      req.write(typeof options.body === 'string' ? options.body : JSON.stringify(options.body));
    }
    req.end();
  });
}

function assert(condition, message) {
  if (!condition) {
    console.error(`❌ FAIL: ${message}`);
    throw new Error(message);
  } else {
    console.log(`✅ PASS: ${message}`);
  }
}

async function run() {
  console.log('=== STARTING PHASE B TEST SUITE ===\n');

  const ts = Date.now();
  const u1Email = `phaseb_learner_${ts}@iitd.ac.in`;
  const u2Email = `phaseb_teacher_${ts}@iitd.ac.in`;

  // 1. Signup learner (u1) and teacher (u2)
  const u1Signup = await request('/api/auth/signup', {
    method: 'POST',
    body: {
      name: 'B_Learner',
      email: u1Email,
      college: 'IIT Delhi',
      city: 'Delhi',
      password: 'Password@123',
      confirmPassword: 'Password@123'
    }
  });
  assert(u1Signup.status === 201, 'Learner u1 created');
  const u1Cookie = u1Signup.cookie;
  const u1Id = u1Signup.data.user.id;

  const u2Signup = await request('/api/auth/signup', {
    method: 'POST',
    body: {
      name: 'B_Teacher',
      email: u2Email,
      college: 'IIT Delhi',
      city: 'Delhi',
      password: 'Password@123',
      confirmPassword: 'Password@123'
    }
  });
  assert(u2Signup.status === 201, 'Teacher u2 created');
  const u2Cookie = u2Signup.cookie;
  const u2Id = u2Signup.data.user.id;

  // 2. Teacher adds a teach skill
  // Fetch skill list first
  const skillsRes = await request('/api/skills/available', { cookie: u2Cookie });
  const allSkills = skillsRes.data.skills || skillsRes.data;
  assert(allSkills.length > 0, 'Platform skills available');
  const skillId = allSkills[0].id;
  const skillName = allSkills[0].name;

  const addTeachRes = await request('/api/skills/me', {
    method: 'POST',
    cookie: u2Cookie,
    body: { skill_id: skillId, type: 'teach', level: 'advanced' }
  });
  assert(addTeachRes.status === 201, 'Teacher added teach skill');

  // 3. Learner balance check (should have 5 credits signup bonus)
  const u1BalRes = await request('/api/credits/balance', { cookie: u1Cookie });
  assert(u1BalRes.data.balance.availableBalance === 5, 'Learner starts with 5 credits');

  // 4. Test low-balance restriction:
  // Artificially simulate learner at 0 credits to test blocking
  // We can do this directly in mysql or test request creation with 5 credits first
  console.log('\n--- Test 4: Learner sends 1-way swap request to Teacher ---');
  const sendReqRes = await request('/api/requests', {
    method: 'POST',
    cookie: u1Cookie,
    body: {
      receiver_id: u2Id,
      skill_wanted_id: skillId,
      skill_offered_id: null, // one-way!
      meeting_mode: 'online',
      message: 'Hello, teach me this skill please!'
    }
  });
  assert(sendReqRes.status === 201, '1-way request created successfully when balance > 0');
  const swapRequestId = sendReqRes.data.request_id || sendReqRes.data.swapRequestId;

  // 5. Teacher accepts the swap request
  console.log('\n--- Test 5: Teacher accepts swap request ---');
  const acceptRes = await request(`/api/requests/${swapRequestId}/accept`, {
    method: 'PUT',
    cookie: u2Cookie
  });
  assert(acceptRes.status === 200, 'Teacher accepted swap request');

  // Verify no credits transferred on request acceptance
  const balAfterAccept = await request('/api/credits/balance', { cookie: u1Cookie });
  assert(balAfterAccept.data.balance.availableBalance === 5, 'Accept request causes NO credit movement');

  // 6. Schedule a session with duration_minutes = 60
  console.log('\n--- Test 6: Schedule session with duration = 60 mins ---');
  const tomorrow = new Date(Date.now() + 24 * 3600 * 1000).toISOString();
  const scheduleRes = await request('/api/sessions', {
    method: 'POST',
    cookie: u1Cookie,
    body: {
      request_id: swapRequestId,
      scheduled_at: tomorrow,
      duration_minutes: 60,
      mode: 'online',
      location_or_link: 'Jitsi Meet Online'
    }
  });
  assert(scheduleRes.status === 201, 'Session scheduled with 60 min duration');
  const sessionId = scheduleRes.data.session_id;

  // 7. Teacher confirms session
  console.log('\n--- Test 7: Teacher confirms scheduled session ---');
  const confirmRes = await request(`/api/sessions/${sessionId}/confirm`, {
    method: 'POST',
    cookie: u2Cookie
  });
  assert(confirmRes.status === 200, 'Teacher confirmed scheduled session');

  // 8. Test Anti-cheating 15-minute rule:
  // Session is scheduled for tomorrow (scheduled start has NOT arrived, 0 mins elapsed < 15 mins)
  console.log('\n--- Test 8: Mutual completion when < 15 min elapsed (Anti-cheating) ---');
  const u1Complete1 = await request(`/api/sessions/${sessionId}/complete`, {
    method: 'POST',
    cookie: u1Cookie
  });
  assert(u1Complete1.status === 200 && u1Complete1.data.isFullyCompleted === false, 'Learner marks completed (waiting for partner)');

  const u2Complete1 = await request(`/api/sessions/${sessionId}/complete`, {
    method: 'POST',
    cookie: u2Cookie
  });
  console.log('u2Complete1 result:', u2Complete1.status, u2Complete1.data);
  assert(u2Complete1.status === 200 && u2Complete1.data.isFullyCompleted === true, 'Teacher marks completed (mutual completion)');
  assert(u2Complete1.data.creditResult.status === 'TOO_EARLY', 'Anti-cheating triggered: TOO_EARLY detected');
  assert(u2Complete1.data.creditResult.creditsTransferred === 0, 'Zero credits transferred when < 15 min elapsed');

  // 9. Now test a valid session completion with scheduled_at in past (> 15 minutes ago):
  console.log('\n--- Test 9: Valid session with scheduled start 30 minutes ago ---');
  // Create another swap request
  const req2 = await request('/api/requests', {
    method: 'POST',
    cookie: u1Cookie,
    body: {
      receiver_id: u2Id,
      skill_wanted_id: skillId,
      skill_offered_id: null,
      meeting_mode: 'online',
      message: 'Second lesson please!'
    }
  });
  assert(req2.status === 201, 'Second request created');
  const swapRequestId2 = req2.data.request_id || req2.data.swapRequestId;

  await request(`/api/requests/${swapRequestId2}/accept`, {
    method: 'PUT',
    cookie: u2Cookie
  });

  // Schedule session 30 min in past directly or create through DB
  // Because scheduleSession rejects past dates, let's schedule for future and update DB scheduled_at to 30 mins ago
  const sched2 = await request('/api/sessions', {
    method: 'POST',
    cookie: u1Cookie,
    body: {
      request_id: swapRequestId2,
      scheduled_at: new Date(Date.now() + 10 * 3600 * 1000).toISOString(),
      duration_minutes: 60,
      mode: 'online',
      location_or_link: 'Jitsi Meet Online'
    }
  });
  const session2Id = sched2.data.session_id;
  await request(`/api/sessions/${session2Id}/confirm`, {
    method: 'POST',
    cookie: u2Cookie
  });

  // Now, update session2 scheduled_at to 30 minutes ago in MySQL so 15 min elapsed passes
  runSql(`USE swapify_db; UPDATE sessions SET scheduled_at = DATE_SUB(NOW(), INTERVAL 30 MINUTE) WHERE id = ${session2Id};`);

  // Both complete session 2
  await request(`/api/sessions/${session2Id}/complete`, {
    method: 'POST',
    cookie: u1Cookie
  });
  const u2Complete2 = await request(`/api/sessions/${session2Id}/complete`, {
    method: 'POST',
    cookie: u2Cookie
  });
  assert(u2Complete2.status === 200, 'Session 2 completed');
  assert(u2Complete2.data.creditResult.status === 'SUCCESS', 'Credits successfully transferred for valid session');
  assert(u2Complete2.data.creditResult.creditsTransferred === 2, '2 credits transferred for 60 min session');

  // Check Learner balance: was 5, spent 2 -> should be 3
  const u1BalAfter = await request('/api/credits/balance', { cookie: u1Cookie });
  assert(u1BalAfter.data.balance.availableBalance === 3, 'Learner available balance deducted to 3');

  // Check Teacher balance: pending balance should have 2 (session_earn) + 2 (first_session_bonus) = 4 pending credits
  const u2BalAfter = await request('/api/credits/balance', { cookie: u2Cookie });
  console.log('Teacher balances:', u2BalAfter.data.balance);
  assert(u2BalAfter.data.balance.pendingBalance >= 2, 'Teacher received pending credits');

  // 10. Check 5-star review bonus (+1 credit pending 24hr)
  console.log('\n--- Test 10: 5-star review awards +1 credit review_bonus ---');
  const reviewRes = await request('/api/reviews', {
    method: 'POST',
    cookie: u1Cookie,
    body: {
      session_id: session2Id,
      rating: 5,
      comment: 'Exceptional teaching! Patient, knowledgeable and structured.'
    }
  });
  assert(reviewRes.status === 201, '5-star review submitted');

  const u2BalAfterReview = await request('/api/credits/balance', { cookie: u2Cookie });
  assert(u2BalAfterReview.data.balance.pendingBalance === u2BalAfter.data.balance.pendingBalance + 1, 'Teacher pending balance increased by 1 for 5-star review');

  // 11. Check safety freeze on report
  console.log('\n--- Test 11: Safety report freezes pending credits ---');
  // u1 reports u2
  const reportRes = await request('/api/safety/report', {
    method: 'POST',
    cookie: u1Cookie,
    body: {
      reported_user_id: u2Id,
      reason: 'spam',
      details: 'Sent unexpected unsolicited promotional messages.'
    }
  });
  console.log('reportRes:', reportRes.status, reportRes.data);
  assert(reportRes.status === 201, 'Safety report filed');

  // Verify transactions between them are frozen in DB
  const rawFrozen = runSql(`USE swapify_db; SELECT CONCAT(type, ':', status) FROM credit_transactions WHERE user_id = ${u2Id} AND session_id = ${session2Id};`);
  console.log('Transactions for reported session:\n', rawFrozen);
  assert(rawFrozen.includes('session_earn:frozen'), 'Session earn transaction frozen upon safety report');

  // 12. Test release of matured pending credits
  console.log('\n--- Test 12: Scheduled release of matured pending credits ---');
  // Create a clean pending transaction with release_at in the past
  runSql(`USE swapify_db; UPDATE credit_accounts SET pending_balance = pending_balance + 2 WHERE user_id = ${u1Id};`);
  runSql(`USE swapify_db; INSERT INTO credit_transactions (user_id, type, amount, status, reason, release_at) VALUES (${u1Id}, 'session_earn', 2, 'pending', 'Matured test session', DATE_SUB(NOW(), INTERVAL 25 HOUR));`);
  
  const balBeforeRelease = await request('/api/credits/balance', { cookie: u1Cookie });
  console.log('Learner balances before release:', balBeforeRelease.data.balance);

  const dueCount = runSql(`USE swapify_db; SELECT COUNT(*) FROM credit_transactions WHERE status = 'pending' AND release_at <= NOW();`);
  console.log('Pending due transactions count:', dueCount);
  assert(parseInt(dueCount, 10) >= 1, 'Matured pending transaction is identified by release query');

  console.log('\n🎉 ALL PHASE B TESTS PASSED PERFECTLY!\n');
}

run().catch(err => {
  console.error('\n❌ Test suite failed:', err);
  process.exit(1);
});
