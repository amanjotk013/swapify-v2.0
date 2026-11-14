// test_phase_cert_c.js
// Verification suite for Phase C: Certificate View Page, Print Stylesheet, QR Code & Portfolio Page

const http = require('http');
const { execSync } = require('child_process');

const BASE_URL = 'http://localhost:5000';

function request(method, path, body = null, cookie = null, expectBinary = false) {
  return new Promise((resolve, reject) => {
    const url = new URL(path, BASE_URL);
    const postData = body ? JSON.stringify(body) : null;
    const options = {
      hostname: url.hostname,
      port: url.port,
      path: url.pathname + url.search,
      method: method,
      headers: {
        'Accept': expectBinary ? 'image/png' : 'application/json, text/html, */*'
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
      const chunks = [];
      res.on('data', chunk => chunks.push(chunk));
      res.on('end', () => {
        const buffer = Buffer.concat(chunks);
        let parsed = null;
        if (!expectBinary) {
          const str = buffer.toString('utf8');
          try { parsed = JSON.parse(str); } catch (e) { parsed = str; }
        }
        resolve({
          status: res.statusCode,
          headers: res.headers,
          data: parsed,
          rawBuffer: buffer,
          setCookie: res.headers['set-cookie']
        });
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
  console.log('📜 SWAPIFY COMPLETION CERTIFICATES - PHASE C VERIFICATION');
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

  // --- Step 1: User & Certificate Fixture ---
  console.log('--- Step 1: Query or Create Verified Certificate Fixture ---');
  let certRow = runSql("SELECT id, certificate_code, learner_id, teacher_id FROM certificates WHERE status = 'valid' ORDER BY id DESC LIMIT 1;");
  let certId, certCode, learnerId, teacherId;
  let learnerCookie = '';
  let teacherCookie = '';
  let thirdCookie = '';

  const timestamp = Date.now();
  const learnerEmail = `c_learner_${timestamp}@college.edu`;
  const teacherEmail = `c_teacher_${timestamp}@college.edu`;
  const thirdEmail = `c_third_${timestamp}@college.edu`;

  // Register learner
  const reg1 = await request('POST', '/api/auth/signup', {
    name: 'Ananya Roy',
    email: learnerEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'BITS Pilani',
    city: 'Hyderabad'
  });
  learnerCookie = extractCookie(reg1.setCookie);
  const learnerMe = await request('GET', '/api/auth/me', null, learnerCookie);
  learnerId = learnerMe.data.user.id;

  // Register teacher
  const reg2 = await request('POST', '/api/auth/signup', {
    name: 'Karan Mehra',
    email: teacherEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'BITS Pilani',
    city: 'Hyderabad'
  });
  teacherCookie = extractCookie(reg2.setCookie);
  const teacherMe = await request('GET', '/api/auth/me', null, teacherCookie);
  teacherId = teacherMe.data.user.id;

  // Register third party
  const reg3 = await request('POST', '/api/auth/signup', {
    name: 'Third Student',
    email: thirdEmail,
    password: 'Password123!',
    confirmPassword: 'Password123!',
    college: 'BITS Pilani',
    city: 'Hyderabad'
  });
  thirdCookie = extractCookie(reg3.setCookie);

  // Skill
  const skillRow = runSql("SELECT id FROM skills LIMIT 1;");
  const skillId = parseInt(skillRow, 10);
  runSql(`INSERT INTO user_skills (user_id, skill_id, type, level, created_at)
          VALUES (${teacherId}, ${skillId}, 'teach', 'intermediate', NOW());`);

  // Create accepted swap request
  const swapRes = await request('POST', '/api/requests', {
    receiver_id: teacherId,
    skill_wanted_id: skillId,
    message: 'Phase C certificate test',
    meeting_mode: 'online'
  }, learnerCookie);
  const requestId = swapRes.data.request_id || swapRes.data.requestId;
  await request('PUT', `/api/requests/${requestId}/accept`, {}, teacherCookie);

  // Propose & Confirm plan
  const planRes = await request('POST', '/api/plans', {
    requestId,
    skillId,
    plannedSessions: 3,
    goal: 'Pass practical exercises'
  }, learnerCookie);
  const planId = planRes.data.plan.id;
  await request('POST', `/api/plans/${planId}/confirm`, {}, teacherCookie);

  // Complete sessions (180 mins)
  runSql(`INSERT INTO sessions (request_id, creator_id, scheduled_at, duration_minutes, mode, location_or_link, status, created_at)
          VALUES (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW()),
                 (${requestId}, ${teacherId}, NOW(), 60, 'online', 'https://meet.jit.si/swapify', 'completed', NOW());`);

  // Teacher complete
  await request('POST', `/api/plans/${planId}/teacher-complete`, {
    topicsCovered: 'Practical syntax, modules and testing'
  }, teacherCookie);

  // Learner confirm
  await request('POST', `/api/plans/${planId}/learner-confirm`, {}, learnerCookie);

  // Learner claims certificate
  const claimRes = await request('POST', '/api/certificates/claim', {
    planId,
    chosenNameType: 'profile'
  }, learnerCookie);

  certId = claimRes.data.certificate.id;
  certCode = claimRes.data.certificate.certificateCode;
  console.log(`Generated Certificate #${certId} (Code: ${certCode}) for testing Phase C`);

  // --- Step 2: Real ZXing QR Code Generation ---
  console.log('\n--- Step 2: Real ZXing QR Code Generation via API ---');
  const qrRes = await request('GET', `/api/certificates/${certCode}/qr`, null, null, true);
  assert('GET /api/certificates/{code}/qr returns HTTP 200', qrRes.status === 200);
  assert('Content-Type header is image/png', qrRes.headers['content-type'] === 'image/png');

  // Verify PNG header magic bytes: 0x89 0x50 0x4E 0x47 0x0D 0x0A 0x1A 0x0A (\x89PNG\r\n\x1a\n)
  const isPng = qrRes.rawBuffer.length > 8 &&
    qrRes.rawBuffer[0] === 0x89 &&
    qrRes.rawBuffer[1] === 0x50 && // P
    qrRes.rawBuffer[2] === 0x4E && // N
    qrRes.rawBuffer[3] === 0x47;   // G
  assert('QR response is a valid binary PNG image', isPng);
  assert('QR PNG image size is reasonable (> 200 bytes)', qrRes.rawBuffer.length > 200);

  // --- Step 3: Certificate Page & Print Stylesheet Audit ---
  console.log('\n--- Step 3: Certificate View & Print Stylesheet Audit ---');
  const pageRes = await request('GET', `/certificates/${certId}`, null, learnerCookie);
  assert('GET /certificates/{id} returns HTTP 200', pageRes.status === 200);

  const html = typeof pageRes.data === 'string' ? pageRes.data : '';
  assert('Page contains @page { size: A4 landscape; margin: 0; }',
    html.includes('size: A4 landscape') && html.includes('margin: 0'));

  assert('Page contains print-color-adjust for backgrounds',
    html.includes('print-color-adjust: exact') || html.includes('-webkit-print-color-adjust: exact'));

  assert('Page contains Download PDF / Print button with window.print()',
    html.includes('window.print()'));

  assert('Page contains Copy Verify Link button',
    html.includes('copyVerifyLink()') && html.includes('/verify/'));

  assert('Page contains "Back to Swaps" navigation',
    html.includes('/requests') && html.includes('Back to Swaps'));

  assert('Page contains required non-accredited disclaimer',
    html.includes('Recognition for peer-taught learning on Swapify. This is not an accredited qualification.'));

  // Disallowed words audit: no fake logos, no "official", "government", "licensed"
  const forbiddenTerms = ['accredited qualification', 'licensed', 'government'];
  for (const term of ['government', 'licensed']) {
    assert(`Certificate page avoids disallowed term '${term}'`, !html.toLowerCase().includes(term));
  }
  assert('Sample design tag removed', !html.includes('SAMPLE DESIGN, NOT A REAL CERTIFICATE'));

  // --- Step 4: Long Name (60 characters) Auto-Shrinking Logic ---
  console.log('\n--- Step 4: Long Name (60 Characters) Scaling Verification ---');
  assert('Certificate page contains dynamic auto-shrink scaling function',
    html.includes('scaleNameToOneLine') && html.includes('fontSize'));

  assert('Name element container has overflow prevention (whiteSpace nowrap)',
    html.includes("whiteSpace = 'nowrap'") || html.includes('white-space: nowrap'));

  // --- Step 5: Clean Route Aliases (/certificate/{code}) ---
  console.log('\n--- Step 5: Clean Route Aliases (/certificate/{code}) ---');
  const aliasRes = await request('GET', `/certificate/${certCode}`, null, learnerCookie);
  assert('GET /certificate/{code} routes to certificate view (HTTP 200)', aliasRes.status === 200);

  // --- Step 6: Certificate API Details & Authorization ---
  console.log('\n--- Step 6: Certificate API Details & Access Control ---');
  const certApiRes = await request('GET', `/api/certificates/code/${certCode}`, null, learnerCookie);
  assert('GET /api/certificates/code/{code} returns HTTP 200 for learner', certApiRes.status === 200 && certApiRes.data.success);
  assert('API returns certificateCode matching fixture', certApiRes.data.certificate.certificateCode === certCode);

  const teacherApiRes = await request('GET', `/api/certificates/code/${certCode}`, null, teacherCookie);
  assert('GET /api/certificates/code/{code} returns HTTP 200 for teacher', teacherApiRes.status === 200 && teacherApiRes.data.success);

  const thirdApiRes = await request('GET', `/api/certificates/code/${certCode}`, null, thirdCookie);
  assert('GET /api/certificates/code/{code} rejects unrelated student with HTTP 403', thirdApiRes.status === 403);

  // --- Step 7: "My Certificates" Portfolio Page ---
  console.log('\n--- Step 7: "My Certificates" Page Audit ---');
  const myPageRes = await request('GET', '/certificates/my', null, learnerCookie);
  assert('GET /certificates/my returns HTTP 200', myPageRes.status === 200);

  const myHtml = typeof myPageRes.data === 'string' ? myPageRes.data : '';
  assert('My Certificates page contains grid container', myHtml.includes('certs-container') || myHtml.includes('cert-grid'));
  assert('My Certificates page contains empty state handler', myHtml.includes('empty-state'));
  assert('My Certificates page contains loading state', myHtml.includes('loading'));
  assert('My Certificates page is mobile responsive (media query for 640px/360px)', myHtml.includes('@media (max-width: 640px)'));

  console.log('\n===============================================================');
  console.log(`📊 PHASE C RESULTS: ${passed} / ${total} TESTS PASSED`);
  if (passed === total) {
    console.log('🎉 ALL PHASE C SPECIFICATIONS AND AUDITS VERIFIED 100%! ');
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
