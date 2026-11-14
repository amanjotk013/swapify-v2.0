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
  console.log('STARTING PHASE F AUTOMATED VERIFICATION');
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

  try {
    // 1. Verify Rules API contains boost configuration
    console.log('1. Verifying Credit Rules for Profile Boost');
    const rulesRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/rules',
      method: 'GET'
    });

    assert(rulesRes.status === 200, 'Rules endpoint returned 200 OK');
    assert(rulesRes.body.profileBoostCost === 5, 'profileBoostCost is 5 credits');
    assert(rulesRes.body.profileBoostDays === 7, 'profileBoostDays is 7 days');

    // 2. Verify Page Route /boost
    console.log('\n2. Verifying /boost Web Route');
    const boostPageRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/boost',
      method: 'GET'
    });
    assert(boostPageRes.status === 200, '/boost route accessible and forwards to wallet.html');

    // 3. Setup Test Students
    console.log('\n3. Setting up Students for Profile Boost Testing');
    const timestamp = Date.now();
    const u1Email = `boost_student1_${timestamp}@iitb.ac.in`;
    const u2Email = `boost_student2_${timestamp}@iitb.ac.in`;

    // Register Student A (will boost profile)
    const reg1Res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/signup',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      name: 'Boost Tester One',
      email: u1Email,
      password: 'Password123!',
      confirmPassword: 'Password123!',
      college: 'IIT Bombay',
      city: 'Mumbai',
      meeting_mode: 'online'
    });

    assert(reg1Res.status === 201 || reg1Res.status === 200, 'Student A registered successfully');
    const u1Cookie = extractCookie(reg1Res.headers);

    const me1Res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/me',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    const u1Id = me1Res.body.user.id;

    // Register Student B (will remain unboosted)
    const reg2Res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/signup',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      name: 'Standard Student Two',
      email: u2Email,
      password: 'Password123!',
      confirmPassword: 'Password123!',
      college: 'IIT Bombay',
      city: 'Mumbai',
      meeting_mode: 'online'
    });

    assert(reg2Res.status === 201 || reg2Res.status === 200, 'Student B registered successfully');
    const u2Cookie = extractCookie(reg2Res.headers);

    const me2Res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/me',
      method: 'GET',
      headers: { 'Cookie': u2Cookie }
    });
    const u2Id = me2Res.body.user.id;

    // Add teach skills for both students (Python, skill_id: 1)
    await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/skills/me',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u1Cookie }
    }, { skill_id: 1, type: 'teach', level: 'intermediate', description: 'Python teaching' });

    await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/skills/me',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u2Cookie }
    }, { skill_id: 1, type: 'teach', level: 'intermediate', description: 'Python teaching' });

    // 4. Initial Boost Status
    console.log('\n4. Checking Initial Boost Status');
    const initialBoostRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/boost',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });

    assert(initialBoostRes.status === 200, 'GET /api/credits/boost returned 200 OK');
    assert(initialBoostRes.body.hasActiveBoost === false, 'Student A initially has no active boost');
    assert(initialBoostRes.body.boost === null, 'Boost details object is null initially');
    assert(initialBoostRes.body.cost === 5, 'Boost cost reported as 5');

    // Also test shortcut endpoint GET /api/boost
    const shortcutGetRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/boost',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    assert(shortcutGetRes.status === 200, 'GET /api/boost shortcut endpoint works');

    // 5. Verify Student Wallet Balance before purchase
    console.log('\n5. Verifying Wallet Balance Before Boost');
    const balBeforeRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/balance',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    assert(balBeforeRes.body.balance.availableBalance === 5, 'Student A starts with 5 credits from signup bonus');

    // 6. Successful Boost Purchase (5 credits)
    console.log('\n6. Purchasing 7-day Profile Boost (Cost: 5 Credits)');
    const buyRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/boost',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u1Cookie }
    });

    assert(buyRes.status === 200, 'Boost purchase returned 200 OK');
    assert(buyRes.body.success === true, 'Success flag is true');
    assert(buyRes.body.message.includes('Profile boosted for 7 days'), 'Success message confirms 7-day boost');
    assert(buyRes.body.boost !== null, 'Returned boost record is not null');
    assert(buyRes.body.boost.user_id === u1Id, 'Boost is associated with Student A');

    // 7. Verify Wallet Deductions and Immutable Ledger
    console.log('\n7. Verifying Balance Deductions & Ledger Transaction');
    const balAfterRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/balance',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    assert(balAfterRes.body.balance.availableBalance === 0, 'Available balance reduced from 5 to 0');

    const txRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/transactions',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });

    const boostTx = (txRes.body.transactions || []).find(t => t.type === 'boost_spend');
    assert(boostTx !== undefined, 'Found "boost_spend" row in append-only ledger');
    assert(boostTx && boostTx.amount === -5, 'Ledger transaction amount is exactly -5');
    assert(boostTx && boostTx.status === 'available', 'Ledger transaction status is "available"');

    // 8. Max One Boost at a Time Enforcement
    console.log('\n8. Enforcing "Max One Boost at a Time" Rule');
    const duplicateBuyRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/boost',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': u1Cookie }
    });

    assert(duplicateBuyRes.status === 400, 'Duplicate boost purchase rejected with 400 Bad Request');
    assert(duplicateBuyRes.body.message.includes('active profile boost') || duplicateBuyRes.body.message.includes('Insufficient credits'), 'Clear rejection message returned');

    // 9. Active Boost Query Status
    console.log('\n9. Verifying Active Boost Query');
    const activeBoostRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/boost',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    assert(activeBoostRes.body.hasActiveBoost === true, 'hasActiveBoost is true');
    assert(activeBoostRes.body.boost.is_active === 1 || activeBoostRes.body.boost.is_active === true, 'Boost is marked active in database');

    // 10. In-App Notification Delivery
    console.log('\n10. Verifying Boost Activation Notification');
    const notifRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/notifications',
      method: 'GET',
      headers: { 'Cookie': u1Cookie }
    });
    const boostNotif = (notifRes.body.notifications || []).find(n => n.type === 'boost_activated');
    assert(boostNotif !== undefined, 'Found "boost_activated" in-app notification');

    // 11. Browse Search Ranking Verification (Boosted user ranks FIRST)
    console.log('\n11. Verifying Browse Search Ranking Priority');
    const browseRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/browse?search=Python',
      method: 'GET'
    });

    assert(browseRes.status === 200, 'Browse search returned 200 OK');
    const users = browseRes.body.users || [];
    const u1Index = users.findIndex(u => u.id === u1Id);
    const u2Index = users.findIndex(u => u.id === u2Id);

    assert(u1Index !== -1, 'Boosted Student A found in browse results');
    assert(u2Index !== -1, 'Standard Student B found in browse results');
    assert(u1Index < u2Index, `Boosted user ranks higher: Student A (index ${u1Index}) precedes Student B (index ${u2Index})`);

    const boostedUser = users[u1Index];
    assert(boostedUser.is_boosted === true, 'Boosted user has is_boosted = true in browse payload');

    const unboostedUser = users[u2Index];
    assert(unboostedUser.is_boosted === false, 'Standard user has is_boosted = false');

  } catch (err) {
    console.error('Test execution error:', err);
    failed++;
  }

  console.log('\n========================================');
  console.log(`PHASE F TESTS COMPLETE: ${passed} passed, ${failed} failed`);
  console.log('========================================');
  process.exit(failed > 0 ? 1 : 0);
}

runTests();
