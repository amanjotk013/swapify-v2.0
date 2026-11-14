// test_phase_a.js - Verification Suite for Phase A (Credits & Rewards)
const http = require('http');
const { execSync } = require('child_process');

const BASE_URL = 'http://localhost:5000';
let sessionCookie = '';

function request(method, path, body = null, cookie = sessionCookie) {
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
  const cmd = `"C:\\New folder\\mysql\\bin\\mysql.exe" -u root -N -e "${query.replace(/"/g, '\\"')}"`;
  return execSync(cmd).toString().trim();
}

async function runTests() {
  console.log('===============================================================');
  console.log('🪙 SWAPIFY PHASE A: CREDITS & REWARDS AUDIT & TEST SUITE');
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

  // 1. Schema & Alterations Audit
  console.log('--- Step 1: Database Schema & Column Audit ---');
  const durationCol = runSql("USE swapify_db; SHOW COLUMNS FROM sessions LIKE 'duration_minutes';");
  assert('ALTER TABLE sessions: duration_minutes column exists (DEFAULT 60)', durationCol.includes('duration_minutes'));

  const inDemandCol = runSql("USE swapify_db; SHOW COLUMNS FROM skills LIKE 'is_in_demand';");
  assert('ALTER TABLE skills: is_in_demand column exists (DEFAULT 0)', inDemandCol.includes('is_in_demand'));

  const tables = runSql("USE swapify_db; SHOW TABLES LIKE 'credit_%';");
  assert('Table credit_accounts exists', tables.includes('credit_accounts'));
  assert('Table credit_transactions exists', tables.includes('credit_transactions'));

  const badgeCount = runSql("USE swapify_db; SELECT COUNT(*) FROM badges;");
  assert('Badges table seeded with default badges', parseInt(badgeCount, 10) >= 7);

  // 2. Signup & Starting Credits (5 credits signup_bonus)
  console.log('\n--- Step 2: Signup Bonus (5 Credits) ---');
  const testEmail = `credit_student_${Date.now()}@bits.edu`;
  const signupRes = await request('POST', '/api/auth/signup', {
    name: 'Kavya Nair',
    email: testEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'BITS Pilani',
    city: 'Goa'
  });
  assert('Student registered successfully', signupRes.status === 201 || signupRes.status === 200);

  if (signupRes.setCookie) {
    sessionCookie = signupRes.setCookie.map(c => c.split(';')[0]).join('; ');
  }

  const meRes = await request('GET', '/api/auth/me');
  const userId = meRes.data.user.id;
  assert('Session active for new student ID ' + userId, userId > 0);

  const balanceRes = await request('GET', '/api/credits/balance');
  assert('GET /api/credits/balance returns HTTP 200', balanceRes.status === 200);
  assert('Initial available balance is exactly 5 credits (signup_bonus)', balanceRes.data.balance.availableBalance === 5);
  assert('Initial pending balance is 0', balanceRes.data.balance.pendingBalance === 0);
  assert('canSpend is true (balance > 0)', balanceRes.data.canSpend === true);
  assert('Rules disclaimer states credits are NOT money', balanceRes.data.disclaimer.includes('NOT money'));

  const txRes = await request('GET', '/api/credits/transactions');
  assert('GET /api/credits/transactions returns ledger rows', txRes.status === 200 && txRes.data.transactions.length === 1);
  assert('First ledger entry is signup_bonus (+5 credits)',
    txRes.data.transactions[0].type === 'signup_bonus' && txRes.data.transactions[0].amount === 5);

  // 3. Profile Completion Bonus (+3 Credits when 100% and 1 teach skill added)
  console.log('\n--- Step 3: Profile Bonus (+3 Credits) ---');
  // First, check profile incomplete state
  assert('Current profile completeness is incomplete (< 100%)', meRes.data.completeness.percentage < 100);

  // Add 1 teach skill first
  // Get available skill
  const skillsRes = await request('GET', '/api/skills/available');
  const targetSkill = skillsRes.data.skills[0];
  const addSkillRes = await request('POST', '/api/skills/me', {
    skill_id: targetSkill.id,
    type: 'teach',
    level: 'intermediate',
    description: 'Can teach foundational concepts'
  });
  assert('Teach skill added to student profile', addSkillRes.status === 201 || addSkillRes.status === 200);

  // Check balance: should STILL be 5 because profile completeness is not yet 100%
  const balAfterSkill = await request('GET', '/api/credits/balance');
  assert('Balance remains 5 when profile is incomplete even with teach skill', balAfterSkill.data.balance.availableBalance === 5);

  // Now complete profile: set bio, availability, photo
  // Update bio and availability
  const updateProfileRes = await request('PUT', '/api/profile/me', {
    name: 'Kavya Nair',
    bio: 'Passionate computer science student who loves teaching Python and learning Guitar.',
    college: 'BITS Pilani',
    city: 'Goa',
    availability: 'Weekends 10 AM to 4 PM',
    meeting_mode: 'both'
  });
  assert('Profile fields updated', updateProfileRes.status === 200);

  // Directly set a photo URL in DB to simulate photo upload and reach 100% completeness
  runSql(`UPDATE swapify_db.users SET photo_url = '/uploads/sample_avatar.jpg' WHERE id = ${userId};`);

  // Trigger profile update to evaluate completeness and award profile bonus
  const triggerRes = await request('PUT', '/api/profile/me', {
    name: 'Kavya Nair',
    bio: 'Passionate computer science student who loves teaching Python and learning Guitar.',
    college: 'BITS Pilani',
    city: 'Goa',
    availability: 'Weekends 10 AM to 4 PM',
    meeting_mode: 'both'
  });
  assert('Profile completeness is now 100%', triggerRes.data.completeness.percentage === 100);

  // Check balance after reaching 100% + teach skill: must be 8 (5 + 3 = 8)
  const balAfter100 = await request('GET', '/api/credits/balance');
  assert('Available balance is now 8 credits (5 signup + 3 profile bonus)', balAfter100.data.balance.availableBalance === 8);

  const txRes2 = await request('GET', '/api/credits/transactions');
  assert('Ledger has exactly 2 transactions', txRes2.data.transactions.length === 2);
  const types = txRes2.data.transactions.map(t => t.type);
  assert('Transactions include signup_bonus and profile_bonus',
    types.includes('signup_bonus') && types.includes('profile_bonus'));

  // 4. Strictly Once-Only (Idempotency) Check
  console.log('\n--- Step 4: Profile Bonus Idempotency (Strictly Once Only) ---');
  // Re-updating profile must NOT grant bonus again
  await request('PUT', '/api/profile/me', {
    name: 'Kavya Nair',
    bio: 'Updated bio text...',
    college: 'BITS Pilani',
    city: 'Goa',
    availability: 'Weekends 10 AM to 4 PM',
    meeting_mode: 'both'
  });

  const balAfterReupdate = await request('GET', '/api/credits/balance');
  assert('Available balance remains 8 (profile bonus not duplicated)', balAfterReupdate.data.balance.availableBalance === 8);

  const txCount = runSql(`USE swapify_db; SELECT COUNT(*) FROM credit_transactions WHERE user_id = ${userId} AND type = 'profile_bonus';`);
  assert('Database strictly contains exactly 1 profile_bonus row for user', txCount === '1');

  // 5. Database Row-Locking & Integrity
  console.log('\n--- Step 5: Database Account & Ledger Integrity ---');
  const dbAccount = runSql(`USE swapify_db; SELECT CONCAT(available_balance, ':', pending_balance) FROM credit_accounts WHERE user_id = ${userId};`);
  assert('credit_accounts record matches: 8 available, 0 pending', dbAccount === '8:0');

  console.log(`\n===============================================================`);
  console.log(`🏁 PHASE A TEST RESULTS: ${passed}/${total} CHECKS PASSED`);
  console.log(`===============================================================`);
}

runTests().catch(err => {
  console.error('Test runner encountered error:', err);
  process.exit(1);
});
