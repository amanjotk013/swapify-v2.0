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
  console.log('STARTING PHASE G AUTOMATED VERIFICATION');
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
    // 1. Security & Role-Based Access Control Checks
    console.log('1. Verifying Security & Admin Route Protection');
    const unauthRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/overview',
      method: 'GET'
    });
    assert(unauthRes.status === 401, 'Unauthenticated access to /api/admin/credits/overview rejected with 401');

    // Register a normal student
    const timestamp = Date.now();
    const studentRegRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/signup',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      name: 'Regular Student',
      email: `student_security_${timestamp}@campus.edu`,
      password: 'Password123!',
      confirmPassword: 'Password123!',
      college: 'IIT Delhi',
      city: 'Delhi'
    });
    const studentCookie = extractCookie(studentRegRes.headers);

    const studentMeRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/me',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    const studentId = studentMeRes.body.user.id;

    // Normal student attempts admin endpoint
    const forbiddenRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/overview',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    assert(forbiddenRes.status === 403, 'Regular student access to /api/admin/credits/overview rejected with 403 Forbidden');

    // 2. Admin Authentication
    console.log('\n2. Authenticating as Platform Administrator');
    const adminLoginRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/login',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      email: 'admin@swapify.in',
      password: 'AdminPassword123!'
    });

    assert(adminLoginRes.status === 200, 'Admin login succeeded with 200 OK');
    const adminCookie = extractCookie(adminLoginRes.headers);

    const adminMeRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/me',
      method: 'GET',
      headers: { 'Cookie': adminCookie }
    });
    assert(adminMeRes.body.user.role === 'admin', 'Admin session verified (role is admin)');

    // 3. Credit Economy Overview
    console.log('\n3. Verifying Credit Overview API');
    const overviewRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/overview',
      method: 'GET',
      headers: { 'Cookie': adminCookie }
    });

    assert(overviewRes.status === 200, 'GET /api/admin/credits/overview returned 200 OK');
    assert(overviewRes.body.success === true, 'Overview response success is true');
    const ov = overviewRes.body.overview;
    assert(typeof ov.totalCreditsInCirculation === 'number', 'totalCreditsInCirculation is a number');
    assert(typeof ov.totalAvailableCredits === 'number', 'totalAvailableCredits is a number');
    assert(typeof ov.totalPendingCredits === 'number', 'totalPendingCredits is a number');
    assert(typeof ov.totalAccounts === 'number', 'totalAccounts is a number');
    assert(typeof ov.totalTransactions === 'number', 'totalTransactions is a number');
    assert(Array.isArray(ov.breakdown), 'Transaction breakdown is an array');

    // 4. Manual Balance Adjustment (adminAdjust)
    console.log('\n4. Testing Manual Credit Balance Adjustment');
    // Balance before adjustment is 5 (signup bonus)
    const balBeforeRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/balance',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    assert(balBeforeRes.body.balance.availableBalance === 5, 'Student initial balance is 5');

    // Rejection on empty reason
    const emptyReasonRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/adjust',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': adminCookie }
    }, {
      user_id: studentId,
      amount: 4,
      reason: '   '
    });
    assert(emptyReasonRes.status === 400, 'Adjustment with empty reason rejected with 400 Bad Request');

    // Rejection on zero amount
    const zeroAmountRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/adjust',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': adminCookie }
    }, {
      user_id: studentId,
      amount: 0,
      reason: 'Testing zero amount'
    });
    assert(zeroAmountRes.status === 400, 'Adjustment with zero amount rejected with 400 Bad Request');

    // Valid positive adjustment (+4 credits)
    const adjustRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/adjust',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': adminCookie }
    }, {
      user_id: studentId,
      amount: 4,
      reason: 'Compensation for technical outage'
    });

    assert(adjustRes.status === 200, 'Admin adjust returned 200 OK');
    assert(adjustRes.body.success === true, 'Admin adjust success is true');

    // Verify balance increased by 4
    const balAfterAdjustRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/balance',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    assert(balAfterAdjustRes.body.balance.availableBalance === 9, 'Student balance increased from 5 to 9 credits');

    // Verify student received notification
    const studentNotifs = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/notifications',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    const adjustNotif = (studentNotifs.body.notifications || []).find(n => n.type === 'admin_adjustment');
    assert(adjustNotif !== undefined, 'Student received in-app notification for admin adjustment');

    // 5. Transaction Reversal (reverseTransaction)
    console.log('\n5. Testing Transaction Reversal');
    // Student buys boost (costs 5 credits)
    const boostBuyRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/boost',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': studentCookie }
    });
    assert(boostBuyRes.status === 200, 'Student bought boost for 5 credits');

    // Student balance is now 4 (9 - 5)
    const balAfterBoostRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/balance',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    assert(balAfterBoostRes.body.balance.availableBalance === 4, 'Balance after boost is 4');

    // Fetch transactions to find boost_spend transaction ID
    const studentTxs = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/transactions',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    const boostTx = (studentTxs.body.transactions || []).find(t => t.type === 'boost_spend');
    assert(boostTx !== undefined, 'Found boost_spend transaction in student ledger');
    const boostTxId = boostTx.id;

    // Admin reverses boost transaction
    const reverseRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/reverse',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': adminCookie }
    }, {
      transaction_id: boostTxId,
      reason: 'Student purchased boost by mistake, refund granted'
    });

    assert(reverseRes.status === 200, 'POST /api/admin/credits/reverse returned 200 OK');
    assert(reverseRes.body.success === true, 'Reverse response success is true');

    // Verify balance is restored to 9 (4 + 5)
    const balAfterReverseRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/balance',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    assert(balAfterReverseRes.body.balance.availableBalance === 9, 'Balance restored to 9 credits after reversal (+5)');

    // Verify original transaction is marked 'reversed'
    const studentTxsAfter = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/credits/transactions',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    const originalTxAfter = studentTxsAfter.body.transactions.find(t => t.id === boostTxId);
    assert(originalTxAfter.status === 'reversed', 'Original boost_spend transaction status changed to "reversed"');

    // Verify reversal row exists in ledger
    const reversalTx = studentTxsAfter.body.transactions.find(t => t.type === 'reversal');
    assert(reversalTx !== undefined, 'Reversal entry appended to immutable ledger');
    assert(reversalTx.amount === 5, 'Reversal entry has inverted amount (+5 credits)');

    // Duplicate reversal rejection
    const dupReverseRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/reverse',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': adminCookie }
    }, {
      transaction_id: boostTxId,
      reason: 'Attempting duplicate reversal'
    });
    assert(dupReverseRes.status === 400, 'Duplicate reversal rejected with 400 Bad Request');

    // 6. Flagged Pairs Detection (Anti-Cheating)
    console.log('\n6. Verifying Flagged Pairs API');
    const flaggedRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/flagged-pairs',
      method: 'GET',
      headers: { 'Cookie': adminCookie }
    });

    assert(flaggedRes.status === 200, 'GET /api/admin/credits/flagged-pairs returned 200 OK');
    assert(flaggedRes.body.success === true, 'Flagged pairs success is true');
    assert(Array.isArray(flaggedRes.body.flaggedPairs), 'flaggedPairs is an array');

    // 7. Toggle Skill In-Demand Status
    console.log('\n7. Testing Toggle Skill In-Demand Status');
    const toggleRes1 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/skills/1/toggle-demand',
      method: 'POST',
      headers: { 'Cookie': adminCookie }
    });

    assert(toggleRes1.status === 200, 'Toggle in-demand returned 200 OK');
    const newStatus1 = toggleRes1.body.is_in_demand;
    assert(typeof newStatus1 === 'boolean', 'is_in_demand is boolean');

    // Toggle back
    const toggleRes2 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/skills/1/toggle-demand',
      method: 'POST',
      headers: { 'Cookie': adminCookie }
    });
    assert(toggleRes2.status === 200, 'Second toggle returned 200 OK');
    assert(toggleRes2.body.is_in_demand === !newStatus1, 'In-demand status successfully flipped back');

    // 8. Admin Remove Wanted Post
    console.log('\n8. Testing Admin Remove Wanted Post');
    // Student creates a wanted post
    const createWantedRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': studentCookie }
    }, {
      skill_id: 1,
      note: 'Need guidance for Python async loops'
    });
    assert(createWantedRes.status === 201 || createWantedRes.status === 200, 'Student created wanted post');
    const wantedPostId = createWantedRes.body.post.id;

    // Admin closes / removes wanted post
    const deleteWantedRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/admin/wanted/${wantedPostId}`,
      method: 'DELETE',
      headers: { 'Cookie': adminCookie }
    });
    assert(deleteWantedRes.status === 200, 'DELETE /api/admin/wanted/{id} returned 200 OK');
    assert(deleteWantedRes.body.success === true, 'Wanted post removal success is true');

    // Verify post is closed
    const getWantedRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted?status=closed',
      method: 'GET',
      headers: { 'Cookie': studentCookie }
    });
    const foundClosed = (getWantedRes.body.posts || []).find(p => p.id === wantedPostId);
    assert(foundClosed !== undefined, 'Wanted post is confirmed in closed status list');

    // 9. System-Wide Ledger Search
    console.log('\n9. Testing System-Wide Ledger Search API');
    const ledgerSearchRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/ledger?page=1&limit=20',
      method: 'GET',
      headers: { 'Cookie': adminCookie }
    });

    assert(ledgerSearchRes.status === 200, 'GET /api/admin/credits/ledger returned 200 OK');
    assert(Array.isArray(ledgerSearchRes.body.transactions), 'Ledger transactions is an array');
    assert(ledgerSearchRes.body.total > 0, 'Ledger total count > 0');

    // Filter by type=reversal
    const reversalSearchRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/admin/credits/ledger?type=reversal',
      method: 'GET',
      headers: { 'Cookie': adminCookie }
    });
    assert(reversalSearchRes.body.transactions.every(t => t.type === 'reversal'), 'Filtering by type=reversal returns only reversal records');

    // 10. Frontend Page Route Verification
    console.log('\n10. Testing Admin Frontend Route');
    const pageRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/admin/credits',
      method: 'GET',
      headers: { 'Cookie': adminCookie }
    });
    assert(pageRes.status === 200, 'GET /admin/credits accessible and returns 200 OK');
    assert(pageRes.body.includes('Credits &amp; Ledger Governance') || pageRes.body.includes('Credits & Ledger Governance'), 'admin-credits.html template rendered correctly');

  } catch (err) {
    console.error('Test execution error:', err);
    failed++;
  }

  console.log('\n========================================');
  console.log(`PHASE G TESTS COMPLETE: ${passed} passed, ${failed} failed`);
  console.log('========================================');
  process.exit(failed > 0 ? 1 : 0);
}

runTests();
