// services/llm.js
// Standard LLM integration module with single generateReply function

const https = require('https');
const http = require('http');
const { URL } = require('url');

/**
 * Sends a system prompt and conversation messages to an LLM provider and returns the reply.
 * Reads provider credentials securely from environment variables.
 * @param {string} systemPrompt - Base system instructions and context
 * @param {Array<{role: string, content: string}>} messages - Prior conversation history
 * @returns {Promise<string>} - Assistant response text
 */
async function generateReply(systemPrompt, messages) {
  const provider = process.env.LLM_PROVIDER || 'openai';
  const model = process.env.LLM_MODEL || 'gpt-4o-mini';
  const apiKey = process.env.LLM_API_KEY || '';
  const apiUrl = process.env.LLM_API_URL || 'https://api.openai.com/v1/chat/completions';
  const timeoutMs = parseInt(process.env.LLM_TIMEOUT_MS, 10) || 20000;
  const maxTokens = parseInt(process.env.LLM_MAX_TOKENS, 10) || 500;

  if (!apiKey || apiKey.includes('your_llm_api_key_here')) {
    const error = new Error('AI assistant is temporarily unavailable. LLM_API_KEY is not configured in .env.');
    error.status = 503;
    throw error;
  }

  const trimmedKey = apiKey.trim().toLowerCase();
  if (trimmedKey === 'demo' || trimmedKey === 'offline' || trimmedKey === 'mock') {
    return generateOfflineReply(systemPrompt, messages);
  }

  const payload = JSON.stringify({
    model,
    max_tokens: maxTokens,
    temperature: 0.7,
    messages: [
      { role: 'system', content: systemPrompt },
      ...messages
    ]
  });

  const parsedUrl = new URL(apiUrl);
  const isHttps = parsedUrl.protocol === 'https:';
  const transport = isHttps ? https : http;

  const options = {
    hostname: parsedUrl.hostname,
    port: parsedUrl.port || (isHttps ? 443 : 80),
    path: parsedUrl.pathname + parsedUrl.search,
    method: 'POST',
    timeout: timeoutMs,
    headers: {
      'Content-Type': 'application/json',
      'Content-Length': Buffer.byteLength(payload),
      'Authorization': `Bearer ${apiKey.trim()}`
    }
  };

  return new Promise((resolve, reject) => {
    const req = transport.request(options, (res) => {
      let rawData = '';
      res.on('data', (chunk) => { rawData += chunk; });
      res.on('end', () => {
        if (res.statusCode < 200 || res.statusCode >= 300) {
          const err = new Error(`LLM provider returned HTTP ${res.statusCode}`);
          err.status = res.statusCode === 429 ? 429 : 503;
          return reject(err);
        }
        try {
          const data = JSON.parse(rawData);
          const reply = data.choices && data.choices[0] && data.choices[0].message && data.choices[0].message.content;
          if (reply && reply.trim()) {
            resolve(reply.trim());
          } else {
            const err = new Error('No content returned from AI assistant.');
            err.status = 503;
            reject(err);
          }
        } catch (parseErr) {
          reject(parseErr);
        }
      });
    });

    req.on('timeout', () => {
      req.destroy();
      const timeoutErr = new Error('AI assistant request timed out.');
      timeoutErr.status = 504;
      reject(timeoutErr);
    });

    req.on('error', (err) => {
      reject(err);
    });

    req.write(payload);
    req.end();
  });
}

function generateOfflineReply(systemPrompt, messages) {
  let lastUserMsg = '';
  for (let i = messages.length - 1; i >= 0; i--) {
    if (messages[i].role === 'user') {
      lastUserMsg = (messages[i].content || '').toLowerCase().trim();
      break;
    }
  }

  if (lastUserMsg.includes('bio') || lastUserMsg.includes('profile')) {
    return "Here are a couple of ideas to improve your profile bio:\n" +
           "• 'Computer science student who enjoys building clean web tools. Excited to share programming tips in exchange for learning guitar or creative design!'\n" +
           "• 'Passionate campus learner looking to swap skills with zero money involved. Open for both online and in-person campus meetups!'\n" +
           "Be sure to specify what days you are free to boost your match suggestions.";
  }

  if (lastUserMsg.includes('skill') || lastUserMsg.includes('add')) {
    return "Based on popular swaps on Swapify, here are great skills to add:\n" +
           "• High-demand to teach: Python, Web Development, Graphic Design (Figma), Spoken English, Video Editing.\n" +
           "• Fun skills to learn: Acoustic Guitar, Public Speaking, Data Analysis, Photography.\n" +
           "Having at least 2 skills you can teach and 2 skills you want to learn unlocks the best swap matches.";
  }

  if (lastUserMsg.includes('request') || lastUserMsg.includes('draft') || lastUserMsg.includes('write')) {
    return "Here is a courteous swap request message you can copy and send:\n" +
           "\"Hey! I saw your profile and love that you're teaching skills I'm excited to learn. I'd love to propose a skill swap where I can help you with what I know, and we can learn together. Check out my profile and let me know if you'd like to schedule a session!\"";
  }

  if (lastUserMsg.includes('safe') || lastUserMsg.includes('meet') || lastUserMsg.includes('stranger') || lastUserMsg.includes('report')) {
    return "Here are 4 essential Swapify safety rules:\n" +
           "1. Meet in daylight in public campus spaces (library, canteen, campus cafe).\n" +
           "2. For online sessions, use Swapify's built-in Jitsi video room—never share personal phone numbers or home addresses.\n" +
           "3. Never exchange cash or gift cards—Swapify is strictly zero-money barter.\n" +
           "4. If anyone behaves inappropriately, click their profile or chat menu and select 'Report & Block' to alert moderators.";
  }

  if (lastUserMsg.includes('homework') || lastUserMsg.includes('assignment') || lastUserMsg.includes('code') || lastUserMsg.includes('solve') || lastUserMsg.includes('exam') || lastUserMsg.includes('math') || lastUserMsg.includes('calculus')) {
    return "I apologize, but I am specialized strictly for Swapify skill exchange, profile tips, and campus safety. I cannot solve homework assignments or write external code for classes. Would you like tips on finding a programming peer tutor on Swapify instead?";
  }

  if (lastUserMsg.includes('swap') || lastUserMsg.includes('session') || lastUserMsg.includes('how') || lastUserMsg.includes('how does it work') || lastUserMsg.includes('mechanism')) {
    return "Swapify makes peer learning simple in 4 steps:\n" +
           "1. Find a Partner: Browse skills or check your Matches.\n" +
           "2. Swap Request: Propose a skill barter detailing what you will teach and learn.\n" +
           "3. Session & Video: Meet in person or enter the 5-gate Jitsi video room at the scheduled time.\n" +
           "4. Confirmation & Reviews: Both students double-confirm completion and leave reviews to build campus trust.";
  }

  return "Hi there! I'm your Swapify AI assistant. I'm here to help you navigate skill sharing on campus. You can ask me to:\n" +
         "• Improve your profile bio\n" +
         "• Suggest complementary skills to add\n" +
         "• Draft a swap request message\n" +
         "• Share safety tips for campus or online sessions\n" +
         "• Explain how Swapify swaps, sessions, and reviews work!";
}

module.exports = {
  generateReply
};
