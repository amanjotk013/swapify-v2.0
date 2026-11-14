// test_phase8.js - Automated Verification Suite for Phase 8 AI Assistant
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
  console.log('🤖 SWAPIFY PHASE 8: AI ASSISTANT VERIFICATION SUITE');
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

  // 1. Setup Test Student
  const studentEmail = `ai_tester_${Date.now()}@test.edu`;
  const signupRes = await request('POST', '/api/auth/signup', {
    name: 'AI Test Student',
    email: studentEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'BITS Pilani',
    city: 'Hyderabad'
  });
  assert('Student registered successfully', signupRes.status === 201 || signupRes.status === 200, JSON.stringify(signupRes.data));

  const loginRes = await request('POST', '/api/auth/login', {
    email: studentEmail,
    password: 'Password123!'
  });
  assert('Student logged in successfully with session cookie', loginRes.status === 200 && loginRes.setCookie, JSON.stringify(loginRes.data));
  if (loginRes.setCookie) {
    sessionCookie = loginRes.setCookie.map(c => c.split(';')[0]).join('; ');
  }

  const meRes = await request('GET', '/api/auth/me');
  const userId = meRes.data.user.id;
  assert('Current user ID retrieved from session', userId > 0);

  // 2. Unconfigured Settings Check (Initial first-time open state)
  const initSettingsRes = await request('GET', '/api/assistant/settings');
  assert('GET /api/assistant/settings returns 200 with isConfigured=false initially',
    initSettingsRes.status === 200 && initSettingsRes.data.isConfigured === false);

  // 3. Name Validation: Impersonation & Length rules
  const invalidName1 = await request('PUT', '/api/assistant/settings', {
    botName: 'Admin',
    tone: 'friendly',
    language: 'english',
    replyLength: 'medium'
  });
  assert('Name "Admin" rejected with 400 Bad Request',
    invalidName1.status === 400 && invalidName1.data.message.includes('reserved'));

  const invalidName2 = await request('PUT', '/api/assistant/settings', {
    botName: 'Swapify Support',
    tone: 'friendly',
    language: 'english',
    replyLength: 'medium'
  });
  assert('Name "Swapify Support" rejected with 400 Bad Request',
    invalidName2.status === 400 && invalidName2.data.message.includes('reserved'));

  const invalidName3 = await request('PUT', '/api/assistant/settings', {
    botName: 'a',
    tone: 'friendly',
    language: 'english',
    replyLength: 'medium'
  });
  assert('Name "a" (too short) rejected with 400 Bad Request',
    invalidName3.status === 400 && invalidName3.data.message.includes('between 2 and 20'));

  const invalidName4 = await request('PUT', '/api/assistant/settings', {
    botName: 'ThisNameIsWayTooLongForAnAssistant12345',
    tone: 'friendly',
    language: 'english',
    replyLength: 'medium'
  });
  assert('30+ character name rejected with 400 Bad Request',
    invalidName4.status === 400 && invalidName4.data.message.includes('between 2 and 20'));

  const invalidName5 = await request('PUT', '/api/assistant/settings', {
    botName: 'Bad chutiya Name',
    tone: 'friendly',
    language: 'english',
    replyLength: 'medium'
  });
  assert('Offensive name rejected with 400 Bad Request',
    invalidName5.status === 400 && invalidName5.data.message.includes('offensive'));

  // 4. Valid Setup with name "Zoya"
  const validSetup = await request('PUT', '/api/assistant/settings', {
    botName: 'Zoya',
    tone: 'friendly',
    language: 'english',
    replyLength: 'medium',
    userNote: 'I love learning Python and guitar.'
  });
  assert('Setup name "Zoya" and preferences saved successfully',
    validSetup.status === 200 && validSetup.data.settings.botName === 'Zoya');

  const verifySettings = await request('GET', '/api/assistant/settings');
  assert('Settings persisted with botName="Zoya" and isConfigured=true',
    verifySettings.status === 200 && verifySettings.data.isConfigured === true && verifySettings.data.settings.botName === 'Zoya');

  // 5. Empty / Invalid Message Validation
  const emptyMsgRes = await request('POST', '/api/assistant/message', { message: '   ' });
  assert('Empty message rejected with 400 Bad Request',
    emptyMsgRes.status === 400 && emptyMsgRes.data.message.includes('empty'));

  const longMsgRes = await request('POST', '/api/assistant/message', { message: 'x'.repeat(501) });
  assert('Message over 500 chars rejected with 400 Bad Request',
    longMsgRes.status === 400 && longMsgRes.data.message.includes('500'));

  // 6. Friendly Error when AI key is missing or service unavailable
  const messageRes = await request('POST', '/api/assistant/message', { message: 'Improve my bio' });
  assert('Friendly error returned when LLM key is unconfigured (503 Service Unavailable)',
    messageRes.status === 503 && messageRes.data.message.includes('temporarily unavailable'));

  const initialMsgCount = runSql(`SELECT count(*) FROM swapify_db.assistant_messages WHERE user_id = ${userId};`);
  assert('No broken messages saved in DB on LLM error', initialMsgCount === '0');

  // 7. Test Hourly Rate Limiting (simulate 20 messages in database, 21st must fail)
  let insertSql = '';
  for (let i = 0; i < 20; i++) {
    insertSql += `INSERT INTO swapify_db.assistant_messages (user_id, role, body, created_at) VALUES (${userId}, 'user', 'message ${i}', NOW()); `;
  }
  runSql(insertSql);

  const rateLimitRes = await request('POST', '/api/assistant/message', { message: '21st message' });
  assert('21st message triggers 429 Too Many Requests hourly rate limit',
    rateLimitRes.status === 429 && rateLimitRes.data.message.includes('limit of 20 messages per hour'));

  // 8. Clear Messages
  const clearRes = await request('DELETE', '/api/assistant/messages');
  assert('DELETE /api/assistant/messages clears conversation history',
    clearRes.status === 200 && clearRes.data.success === true);

  const emptyHistoryRes = await request('GET', '/api/assistant/messages');
  assert('GET /api/assistant/messages returns empty array after clear',
    emptyHistoryRes.status === 200 && emptyHistoryRes.data.messages.length === 0);

  const dbCountAfterClear = runSql(`SELECT count(*) FROM swapify_db.assistant_messages WHERE user_id = ${userId};`);
  assert('Database confirmed 0 messages for user after clear', dbCountAfterClear === '0');

  // 9. Change Name & Language mid-chat
  const updatePrefRes = await request('PUT', '/api/assistant/settings', {
    botName: 'Aria',
    tone: 'direct',
    language: 'hindi',
    replyLength: 'short',
    userNote: 'Updated notes'
  });
  assert('Settings updated to botName="Aria" and language="hindi"',
    updatePrefRes.status === 200 && updatePrefRes.data.settings.botName === 'Aria' && updatePrefRes.data.settings.language === 'hindi');

  const verifyPrefRes = await request('GET', '/api/assistant/settings');
  assert('Updated settings confirmed via GET',
    verifyPrefRes.status === 200 && verifyPrefRes.data.settings.botName === 'Aria' && verifyPrefRes.data.settings.tone === 'direct');

  // 10. Suspended User Access Prevention
  runSql(`UPDATE swapify_db.users SET status = 'suspended' WHERE id = ${userId};`);
  const suspendedRes = await request('GET', '/api/assistant/settings');
  assert('Suspended student blocked from assistant with 403 Forbidden',
    suspendedRes.status === 403 && suspendedRes.data.message.includes('suspended'));

  // Restore user status
  runSql(`UPDATE swapify_db.users SET status = 'active' WHERE id = ${userId};`);

  // 11. CASCADE Deletion on Account Deletion
  // Add 1 test message to verify cascade
  runSql(`INSERT INTO swapify_db.assistant_messages (user_id, role, body, created_at) VALUES (${userId}, 'user', 'pre-delete check', NOW());`);
  const preDeleteSettingCount = runSql(`SELECT count(*) FROM swapify_db.assistant_settings WHERE user_id = ${userId};`);
  const preDeleteMsgCount = runSql(`SELECT count(*) FROM swapify_db.assistant_messages WHERE user_id = ${userId};`);
  assert('Pre-delete records exist in assistant_settings and assistant_messages',
    preDeleteSettingCount === '1' && preDeleteMsgCount === '1');

  // Delete user
  runSql(`DELETE FROM swapify_db.users WHERE id = ${userId};`);
  const postDeleteSettingCount = runSql(`SELECT count(*) FROM swapify_db.assistant_settings WHERE user_id = ${userId};`);
  const postDeleteMsgCount = runSql(`SELECT count(*) FROM swapify_db.assistant_messages WHERE user_id = ${userId};`);
  assert('CASCADE foreign key deleted assistant_settings on user deletion', postDeleteSettingCount === '0');
  assert('CASCADE foreign key deleted assistant_messages on user deletion', postDeleteMsgCount === '0');

  // 12. Unauthenticated Access Protection
  const unauthRes = await request('GET', '/api/assistant/settings', null, '');
  assert('Unauthenticated request to assistant settings returns 401 Unauthorized',
    unauthRes.status === 401);

  console.log(`\n===============================================================`);
  console.log(`🏁 PHASE 8 TEST RESULTS: ${passed}/${total} CHECKS PASSED`);
  console.log(`===============================================================`);
}

runTests().catch(err => {
  console.error('Test runner encountered error:', err);
  process.exit(1);
});
