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
  console.log('STARTING PHASE D AUTOMATED VERIFICATION');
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

  // 1. Verify GET /api/skills/demand
  console.log('1. Testing GET /api/skills/demand (Top 5 Most Wanted Skills)');
  try {
    const res = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/skills/demand',
      method: 'GET'
    });
    assert(res.status === 200, 'GET /api/skills/demand returned 200 OK');
    assert(res.body.success === true, 'Response success is true');
    assert(Array.isArray(res.body.skills), 'skills is an array');
    assert(res.body.skills.length <= 5, 'skills array length is at most 5');
    if (res.body.skills.length > 0) {
      const topSkill = res.body.skills[0];
      assert(topSkill.id !== undefined && topSkill.name, 'Skill has id and name: ' + topSkill.name);
      assert(topSkill.is_in_demand !== undefined, 'Skill has is_in_demand boolean: ' + topSkill.is_in_demand);
      assert(topSkill.wanted_count !== undefined, 'Skill has wanted_count: ' + topSkill.wanted_count);
    }
  } catch (e) {
    assert(false, 'GET /api/skills/demand threw error: ' + e.message);
  }

  // 2. Signup / Login test user
  console.log('\n2. Setting up test student for Wanted Board');
  const userEmail = `wanted_student_${Date.now()}@campus.edu`;
  let userCookie = null;
  let userId = null;

  try {
    const signupRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/auth/signup',
      method: 'POST',
      headers: { 'Content-Type': 'application/json' }
    }, {
      name: 'Rohan Sharma',
      email: userEmail,
      password: 'Password123!',
      confirmPassword: 'Password123!',
      college: 'IIT Roorkee',
      city: 'Roorkee'
    });

    assert(signupRes.status === 201 || signupRes.status === 200, 'Student signed up successfully');
    userCookie = extractCookie(signupRes.headers);
    if (signupRes.body && signupRes.body.user) {
      userId = signupRes.body.user.id;
    } else {
      const me = await request({
        hostname: 'localhost',
        port: 5000,
        path: '/api/auth/me',
        method: 'GET',
        headers: { 'Cookie': userCookie }
      });
      userId = me.body.user.id;
    }
  } catch (e) {
    assert(false, 'Signup failed: ' + e.message);
  }

  // 3. Test Wanted Post Validation & Note Length (max 200 chars)
  console.log('\n3. Testing Wanted Post Validation (Max 200 chars note)');
  try {
    const longNote = 'A'.repeat(201);
    const rejectRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: {
        'Content-Type': 'application/json',
        'Cookie': userCookie
      }
    }, {
      skill_id: 1,
      note: longNote
    });

    assert(rejectRes.status === 400, 'Note over 200 chars rejected with 400 Bad Request');
  } catch (e) {
    assert(false, 'Validation test threw: ' + e.message);
  }

  // 4. Test Max 3 Open Wanted Posts Limit
  console.log('\n4. Testing Max 3 Open Wanted Posts Rule');
  const createdPostIds = [];
  try {
    // Post 1
    const p1 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': userCookie }
    }, { skill_id: 1, note: 'Looking for a Python mentor for semester exam.' });
    assert(p1.status === 201 && p1.body.post.id, 'Post 1 created successfully (id=' + (p1.body.post ? p1.body.post.id : null) + ')');
    if (p1.body.post) createdPostIds.push(p1.body.post.id);

    // Post 2
    const p2 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': userCookie }
    }, { skill_id: 2, note: 'Want to learn Web Development basics.' });
    assert(p2.status === 201 && p2.body.post.id, 'Post 2 created successfully');
    if (p2.body.post) createdPostIds.push(p2.body.post.id);

    // Post 3
    const p3 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': userCookie }
    }, { skill_id: 3, note: 'Need guidance in Machine Learning.' });
    assert(p3.status === 201 && p3.body.post.id, 'Post 3 created successfully');
    if (p3.body.post) createdPostIds.push(p3.body.post.id);

    // Post 4: MUST be rejected (max 3 open posts limit)
    const p4 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': userCookie }
    }, { skill_id: 4, note: 'Trying to create 4th post.' });
    assert(p4.status === 400, 'Post 4 rejected with 400 (Max 3 open posts limit enforced)');
    assert(p4.body.message && p4.body.message.includes('Limit reached'), 'Clear limit message returned: "' + p4.body.message + '"');
  } catch (e) {
    assert(false, 'Post creation tests threw: ' + e.message);
  }

  // 5. Test GET /api/wanted (Listing and metadata)
  console.log('\n5. Testing GET /api/wanted (Browse & Filter Posts)');
  try {
    const listRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted?status=open',
      method: 'GET'
    });
    assert(listRes.status === 200, 'GET /api/wanted returned 200 OK');
    assert(listRes.body.posts && listRes.body.posts.length >= 3, 'Open posts returned (count=' + listRes.body.posts.length + ')');
    const myPost = listRes.body.posts.find(p => p.id === createdPostIds[0]);
    assert(myPost !== undefined, 'Created post is present in open listing');
    assert(myPost.user_name === 'Rohan Sharma', 'Joined user_name is correct: ' + myPost.user_name);
    assert(myPost.user_college === 'IIT Roorkee', 'Joined user_college is correct: ' + myPost.user_college);
    assert(myPost.skill_name !== undefined, 'Joined skill_name is present: ' + myPost.skill_name);
    assert(myPost.expires_at !== undefined, 'expires_at timestamp is present: ' + myPost.expires_at);

    // Verify 14-day expiry date
    const expiresDate = new Date(myPost.expires_at);
    const now = new Date();
    const diffDays = Math.round((expiresDate - now) / (1000 * 60 * 60 * 24));
    assert(diffDays >= 13 && diffDays <= 14, 'Post expires_at is set ~14 days in future (diffDays=' + diffDays + ')');
  } catch (e) {
    assert(false, 'Listing test threw: ' + e.message);
  }

  // 6. Test Closing Post and Re-enabling 3rd slot
  console.log('\n6. Testing PUT /api/wanted/{id}/close (User Closes Own Post)');
  try {
    const closeRes = await request({
      hostname: 'localhost',
      port: 5000,
      path: `/api/wanted/${createdPostIds[0]}/close`,
      method: 'PUT',
      headers: { 'Cookie': userCookie }
    });
    assert(closeRes.status === 200, 'PUT /api/wanted/{id}/close returned 200 OK');
    assert(closeRes.body.success === true, 'Success flag is true');

    // Now student has 2 open posts, so creating a new one should succeed!
    const p5 = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/api/wanted',
      method: 'POST',
      headers: { 'Content-Type': 'application/json', 'Cookie': userCookie }
    }, { skill_id: 4, note: 'Now 3rd slot is available after closing Post 1.' });
    assert(p5.status === 201, 'New post created successfully after closing previous post');
    if (p5.body.post) createdPostIds.push(p5.body.post.id);
  } catch (e) {
    assert(false, 'Close post test threw: ' + e.message);
  }

  // 7. Test Frontend Route & Assets
  console.log('\n7. Testing Frontend Route & UI Integration');
  try {
    const wantedPage = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/wanted',
      method: 'GET'
    });
    assert(wantedPage.status === 200, 'GET /wanted returns 200 OK');
    assert(wantedPage.body.includes('Campus Wanted Board'), 'wanted.html includes "Campus Wanted Board"');
    assert(wantedPage.body.includes('I can teach this!'), 'wanted.html includes "I can teach this!" action');

    const browsePage = await request({
      hostname: 'localhost',
      port: 5000,
      path: '/browse',
      method: 'GET'
    });
    assert(browsePage.status === 200, 'GET /browse returns 200 OK');
    assert(browsePage.body.includes('Most Wanted on Campus'), 'browse.html includes "Most Wanted on Campus" section');
  } catch (e) {
    assert(false, 'Frontend test threw: ' + e.message);
  }

  console.log('\n========================================');
  console.log(`PHASE D RESULTS: ${passed} PASSED, ${failed} FAILED`);
  console.log('========================================');
  process.exit(failed > 0 ? 1 : 0);
}

runTests();
