// frontend/js/assistant.js
// Swapify AI Assistant client module: floating launcher, conversational drawer, setup & settings

(function() {
  let isAssistantOpen = false;
  let currentSettings = null;
  let currentUser = null;
  let isConfigured = false;
  let isSubmitting = false;

  async function initAssistant() {
    try {
      if (document.getElementById('swapify-assistant-container')) return;

      // 1. Verify authentication
      if (typeof checkAuth === 'function') {
        const authData = await checkAuth();
        if (authData && authData.isAuthenticated) currentUser = authData.user;
      } else {
        const res = await fetch('/api/auth/me');
        if (res.ok) {
          const data = await res.json();
          if (data.success) currentUser = data.user;
        }
      }

      // If user is suspended, do not mount
      if (currentUser && currentUser.status === 'suspended') return;

      // 2. Inject Assistant Widget DOM
      mountAssistantWidget();

      // 3. Register global keyboard accessibility (Esc closes drawer)
      document.addEventListener('keydown', (e) => {
        if (e.key === 'Escape' && isAssistantOpen) {
          toggleAssistant(false);
          const fab = document.getElementById('swapify-assistant-fab');
          if (fab) fab.focus();
        }
      });
    } catch (e) {
      console.warn('AI Assistant initialization skipped:', e);
    }
  }

  // Ensure initialization runs reliably regardless of when script is injected
  if (document.readyState === 'loading') {
    document.addEventListener('DOMContentLoaded', initAssistant);
  } else {
    initAssistant();
  }

  // Mounts floating FAB and conversational drawer into body
  function mountAssistantWidget() {
    if (document.getElementById('swapify-assistant-container')) return;

    const container = document.createElement('div');
    container.id = 'swapify-assistant-container';
    container.innerHTML = `
      <!-- Floating Action Button -->
      <button id="swapify-assistant-fab" class="assistant-fab" title="Open Swapify AI Assistant" aria-label="Open AI Assistant" aria-haspopup="dialog">
        <svg width="24" height="24" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
          <path d="M21 15a2 2 0 0 1-2 2H7l-4 4V5a2 2 0 0 1 2-2h14a2 2 0 0 1 2 2z"/>
          <path d="M9 10h.01M12 10h.01M15 10h.01" stroke-width="3"/>
        </svg>
      </button>

      <!-- Glass Drawer / Panel -->
      <div id="swapify-assistant-panel" class="assistant-panel" style="display:none;" role="dialog" aria-modal="true" aria-labelledby="assistant-header-title">
        <!-- Header -->
        <div class="assistant-header">
          <div class="assistant-header-info">
            <div id="assistant-avatar" class="assistant-avatar-badge">Z</div>
            <div class="assistant-title-group">
              <span id="assistant-header-title" class="assistant-name">SwapBot</span>
              <span class="assistant-badge">AI Assistant</span>
            </div>
          </div>
          <div class="assistant-header-actions">
            <button id="assistant-btn-settings" class="assistant-icon-btn" title="Assistant Preferences" aria-label="Preferences">
              <svg width="18" height="18" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><circle cx="12" cy="12" r="3"/><path d="M19.4 15a1.65 1.65 0 00.33 1.82l.06.06a2 2 0 010 2.83 2 2 0 01-2.83 0l-.06-.06a1.65 1.65 0 00-1.82-.33 1.65 1.65 0 00-1 1.51V21a2 2 0 01-2 2 2 2 0 01-2-2v-.09A1.65 1.65 0 009 19.4a1.65 1.65 0 00-1.82.33l-.06.06a2 2 0 01-2.83 0 2 2 0 010-2.83l.06-.06a1.65 1.65 0 00.33-1.82 1.65 1.65 0 00-1.51-1H3a2 2 0 01-2-2 2 2 0 012-2h.09A1.65 1.65 0 004.6 9a1.65 1.65 0 00-.33-1.82l-.06-.06a2 2 0 010-2.83 2 2 0 012.83 0l.06.06a1.65 1.65 0 001.82.33H9a1.65 1.65 0 001-1.51V3a2 2 0 012-2 2 2 0 012 2v.09a1.65 1.65 0 001 1.51 1.65 1.65 0 001.82-.33l.06-.06a2 2 0 012.83 0 2 2 0 010 2.83l-.06.06a1.65 1.65 0 00-.33 1.82V9a1.65 1.65 0 001.51 1H21a2 2 0 012 2 2 2 0 01-2 2h-.09a1.65 1.65 0 00-1.51 1z"/></svg>
            </button>
            <button id="assistant-btn-clear" class="assistant-icon-btn" title="Clear Chat History" aria-label="Clear chat">
              <svg width="18" height="18" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M19 7l-.867 12.142A2 2 0 0116.138 21H7.862a2 2 0 01-1.995-1.858L5 7m5 4v6m4-6v6m1-10V4a1 1 0 00-1-1h-4a1 1 0 00-1 1v3M4 7h16"/></svg>
            </button>
            <button id="assistant-btn-close" class="assistant-icon-btn" title="Close Panel" aria-label="Close">
              <svg width="18" height="18" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5"><path stroke-linecap="round" stroke-linejoin="round" d="M6 18L18 6M6 6l12 12"/></svg>
            </button>
          </div>
        </div>

        <!-- Chat View Area -->
        <div id="assistant-chat-view" style="display:flex;flex-direction:column;flex:1;overflow:hidden;">
          <div id="assistant-messages-body" class="assistant-body"></div>
          
          <!-- Input Footer -->
          <div class="assistant-footer">
            <div id="assistant-rate-banner" style="display:none;padding:0.4rem 0.65rem;background:#FFF3CD;color:#856404;border-radius:var(--radius-sm);font-size:0.78rem;margin-bottom:0.4rem;"></div>
            <form id="assistant-form" class="assistant-input-row" onsubmit="return false;">
              <input type="text" id="assistant-input" class="assistant-input" placeholder="Ask Swapify assistant..." maxlength="500" autocomplete="off">
              <button type="submit" id="assistant-send-btn" class="assistant-send-btn" title="Send message" aria-label="Send">
                <svg width="16" height="16" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5"><path stroke-linecap="round" stroke-linejoin="round" d="M5 12h14M12 5l7 7-7 7"/></svg>
              </button>
            </form>
            <div class="assistant-meta-row">
              <span id="assistant-char-counter">0/500</span>
              <span id="assistant-rate-meta">20 msgs/hr</span>
            </div>
          </div>
        </div>

        <!-- Setup & Settings View Area -->
        <div id="assistant-settings-view" class="assistant-settings-view" style="display:none;">
          <div style="display:flex;justify-content:space-between;align-items:center;">
            <h3 id="assistant-settings-title" style="font-size:1.05rem;font-weight:700;margin:0;">Assistant Setup</h3>
            <button type="button" id="assistant-btn-cancel-settings" class="btn btn-secondary btn-sm" style="padding:0.25rem 0.6rem;font-size:0.78rem;">Cancel</button>
          </div>
          <div id="assistant-settings-error" style="display:none;padding:0.5rem 0.75rem;background:#F8D7DA;color:#721C24;border-radius:var(--radius-sm);font-size:0.82rem;"></div>
          
          <div class="assistant-form-group">
            <label class="assistant-form-label" for="setting-bot-name">Assistant Name *</label>
            <input type="text" id="setting-bot-name" class="assistant-form-input" placeholder="e.g. Zoya or SwapBot" minlength="2" maxlength="20" required>
            <small class="text-muted" style="font-size:0.75rem;">2-20 characters. Letters, numbers and spaces only.</small>
          </div>

          <div class="assistant-form-group">
            <label class="assistant-form-label" for="setting-tone">Conversation Tone</label>
            <select id="setting-tone" class="assistant-form-select">
              <option value="friendly">Friendly (Warm & Encouraging)</option>
              <option value="direct">Short & Direct (Quick & Concise)</option>
              <option value="formal">Formal (Academic & Courteous)</option>
            </select>
          </div>

          <div class="assistant-form-group">
            <label class="assistant-form-label" for="setting-language">Language</label>
            <select id="setting-language" class="assistant-form-select">
              <option value="english">English</option>
              <option value="hinglish">Hinglish (Hindi in Roman script)</option>
              <option value="hindi">Hindi (Devanagari हिन्दी)</option>
            </select>
          </div>

          <div class="assistant-form-group">
            <label class="assistant-form-label" for="setting-reply-length">Reply Length</label>
            <select id="setting-reply-length" class="assistant-form-select">
              <option value="short">Short (1-3 sentences)</option>
              <option value="medium">Medium (1-2 paragraphs)</option>
              <option value="detailed">Detailed (Thorough with bullet points)</option>
            </select>
          </div>

          <div class="assistant-form-group">
            <label class="assistant-form-label" for="setting-user-note">What should the assistant know about you? (Optional)</label>
            <textarea id="setting-user-note" class="assistant-form-textarea" maxlength="200" placeholder="e.g., I'm preparing for GATE and interested in Python and Guitar."></textarea>
            <small class="text-muted" style="font-size:0.75rem;">Max 200 characters. Treated as passive data only.</small>
          </div>

          <div style="display:flex;gap:0.5rem;margin-top:0.5rem;">
            <button type="button" id="assistant-btn-save-settings" class="btn btn-primary" style="flex:1;padding:0.55rem;">Save Preferences</button>
            <button type="button" id="assistant-btn-reset-name" class="btn btn-secondary" style="padding:0.55rem;" title="Reset default name">Reset</button>
          </div>
        </div>
      </div>
    `;

    document.body.appendChild(container);

    // Bind Event Listeners
    document.getElementById('swapify-assistant-fab').addEventListener('click', () => toggleAssistant());
    document.getElementById('assistant-btn-close').addEventListener('click', () => toggleAssistant(false));
    document.getElementById('assistant-btn-settings').addEventListener('click', () => showSettingsView(true));
    document.getElementById('assistant-btn-cancel-settings').addEventListener('click', () => showSettingsView(false));
    document.getElementById('assistant-btn-clear').addEventListener('click', handleClearHistory);
    document.getElementById('assistant-btn-save-settings').addEventListener('click', handleSaveSettings);
    document.getElementById('assistant-btn-reset-name').addEventListener('click', () => {
      document.getElementById('setting-bot-name').value = 'Zoya';
    });

    const form = document.getElementById('assistant-form');
    const input = document.getElementById('assistant-input');
    const charCounter = document.getElementById('assistant-char-counter');

    input.addEventListener('input', () => {
      charCounter.textContent = `${input.value.length}/500`;
    });

    form.addEventListener('submit', (e) => {
      e.preventDefault();
      handleSendMessage();
    });
  }

  // Toggles panel visibility and loads data
  async function toggleAssistant(forceState) {
    const panel = document.getElementById('swapify-assistant-panel');
    if (!panel) return;

    isAssistantOpen = forceState !== undefined ? forceState : !isAssistantOpen;
    panel.style.display = isAssistantOpen ? 'flex' : 'none';

    if (isAssistantOpen) {
      await loadAssistantData();
    }
  }

  // Fetches current settings and conversation history
  async function loadAssistantData() {
    if (!currentUser) {
      // Guest state: prompt student to log in or register
      const body = document.getElementById('assistant-messages-body');
      const input = document.getElementById('assistant-input');
      const sendBtn = document.getElementById('assistant-send-btn');
      const settingsBtn = document.getElementById('assistant-btn-settings');
      const clearBtn = document.getElementById('assistant-btn-clear');

      if (settingsBtn) settingsBtn.style.display = 'none';
      if (clearBtn) clearBtn.style.display = 'none';
      if (input) {
        input.disabled = true;
        input.placeholder = 'Please log in to chat with assistant...';
      }
      if (sendBtn) sendBtn.disabled = true;

      if (body) {
        body.innerHTML = `
          <div class="assistant-notice-card" style="text-align:center;padding:2.5rem 1.25rem;margin:auto 0.5rem;">
            <div style="font-size:2.8rem;margin-bottom:0.75rem;">🤖</div>
            <h3 style="font-size:1.15rem;font-weight:700;margin-bottom:0.5rem;color:var(--text-main);">Swapify AI Assistant</h3>
            <p style="font-size:0.86rem;color:var(--text-muted);line-height:1.5;margin-bottom:1.5rem;">
              Log in to personalize your assistant, get bio suggestions, discover complementary skills, and ask questions about Swapify.
            </p>
            <a href="/login" class="btn btn-primary" style="display:inline-block;padding:0.6rem 1.6rem;text-decoration:none;font-weight:600;">Log In to Chat</a>
            <div style="margin-top:0.85rem;">
              <a href="/signup" style="font-size:0.82rem;color:var(--primary);text-decoration:underline;">Don't have an account? Sign up</a>
            </div>
          </div>
        `;
      }
      return;
    }

    try {
      const res = await fetch('/api/assistant/settings');
      const data = await res.json();

      if (data.success) {
        currentSettings = data.settings;
        isConfigured = data.isConfigured;

        updateHeaderUI();

        if (!isConfigured) {
          // First time opening: Show setup sheet
          populateSettingsForm();
          showSettingsView(true, true);
        } else {
          showSettingsView(false);
          await loadMessages();
        }
      }
    } catch (e) {
      console.warn('Failed to load assistant settings:', e);
    }
  }

  // Updates header title and avatar with bot name
  function updateHeaderUI() {
    if (!currentSettings) return;
    const name = currentSettings.botName || 'SwapBot';
    const initial = name.charAt(0).toUpperCase();

    const titleEl = document.getElementById('assistant-header-title');
    const avatarEl = document.getElementById('assistant-avatar');

    if (titleEl) titleEl.textContent = name;
    if (avatarEl) avatarEl.textContent = initial;
  }

  // Switches between Chat view and Settings/Setup view
  function showSettingsView(showSettings, isFirstTime = false) {
    const chatView = document.getElementById('assistant-chat-view');
    const settingsView = document.getElementById('assistant-settings-view');
    const titleEl = document.getElementById('assistant-settings-title');
    const cancelBtn = document.getElementById('assistant-btn-cancel-settings');
    const errorBox = document.getElementById('assistant-settings-error');

    if (errorBox) errorBox.style.display = 'none';

    if (showSettings) {
      populateSettingsForm();
      if (titleEl) titleEl.textContent = isFirstTime ? 'Setup Your Assistant' : 'Assistant Preferences';
      if (cancelBtn) cancelBtn.style.display = isFirstTime ? 'none' : 'block';
      chatView.style.display = 'none';
      settingsView.style.display = 'flex';
    } else {
      settingsView.style.display = 'none';
      chatView.style.display = 'flex';
      const input = document.getElementById('assistant-input');
      if (input) input.focus();
    }
  }

  // Populates settings form controls with existing preferences
  function populateSettingsForm() {
    if (!currentSettings) return;
    const nameInput = document.getElementById('setting-bot-name');
    const toneSelect = document.getElementById('setting-tone');
    const langSelect = document.getElementById('setting-language');
    const lengthSelect = document.getElementById('setting-reply-length');
    const noteTextarea = document.getElementById('setting-user-note');

    if (nameInput) nameInput.value = currentSettings.botName || '';
    if (toneSelect) toneSelect.value = currentSettings.tone || 'friendly';
    if (langSelect) langSelect.value = currentSettings.language || 'english';
    if (lengthSelect) lengthSelect.value = currentSettings.replyLength || 'medium';
    if (noteTextarea) noteTextarea.value = currentSettings.userNote || '';
  }

  // Handles saving preferences
  async function handleSaveSettings() {
    const errorBox = document.getElementById('assistant-settings-error');
    errorBox.style.display = 'none';

    const botName = document.getElementById('setting-bot-name').value.trim();
    const tone = document.getElementById('setting-tone').value;
    const language = document.getElementById('setting-language').value;
    const replyLength = document.getElementById('setting-reply-length').value;
    const userNote = document.getElementById('setting-user-note').value.trim();

    try {
      const res = await fetch('/api/assistant/settings', {
        method: 'PUT',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ botName, tone, language, replyLength, userNote })
      });
      const data = await res.json();

      if (!res.ok || !data.success) {
        errorBox.textContent = data.message || 'Failed to save settings.';
        errorBox.style.display = 'block';
        return;
      }

      currentSettings = data.settings;
      isConfigured = true;
      updateHeaderUI();
      showSettingsView(false);

      // Load conversation
      await loadMessages();
    } catch (e) {
      errorBox.textContent = 'Network error while saving settings.';
      errorBox.style.display = 'block';
    }
  }

  // Loads message history
  async function loadMessages() {
    const body = document.getElementById('assistant-messages-body');
    if (!body) return;

    body.innerHTML = '<div style="text-align:center;padding:1.5rem;font-size:0.85rem;color:var(--text-muted);">Loading conversation...</div>';

    try {
      const res = await fetch('/api/assistant/messages');
      const data = await res.json();

      body.innerHTML = '';

      const name = currentSettings ? currentSettings.botName : 'SwapBot';

      // Intro Welcome Card
      const welcomeCard = document.createElement('div');
      welcomeCard.className = 'assistant-notice-card';
      welcomeCard.innerHTML = `<strong>Hi, I am ${escapeHtml(name)}</strong>, your Swapify AI assistant. I can make mistakes, so check important details.`;
      body.appendChild(welcomeCard);

      if (!data.messages || data.messages.length === 0) {
        // Render Starter Suggestion Chips
        renderStarterChips(body);
      } else {
        data.messages.forEach(m => renderBubble(m.role, m.body));
      }

      body.scrollTop = body.scrollHeight;
    } catch (e) {
      body.innerHTML = '<div style="text-align:center;padding:1rem;color:var(--error);font-size:0.85rem;">Unable to load messages.</div>';
    }
  }

  // Renders Starter Chips
  function renderStarterChips(container) {
    const chipsWrapper = document.createElement('div');
    chipsWrapper.className = 'assistant-chips-container';
    chipsWrapper.innerHTML = `
      <div style="font-size:0.78rem;font-weight:700;color:var(--text-muted);margin-bottom:0.15rem;">Try asking:</div>
      <button class="assistant-chip" data-prompt="Improve my bio">
        <svg width="14" height="14" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path d="M11 5H6a2 2 0 00-2 2v11a2 2 0 002 2h11a2 2 0 002-2v-5m-1.414-9.414a2 2 0 112.828 2.828L11.828 15H9v-2.828l8.586-8.586z"/></svg>
        Improve my bio
      </button>
      <button class="assistant-chip" data-prompt="What skills should I add to my profile?">
        <svg width="14" height="14" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path d="M12 6v6m0 0v6m0-6h6m-6 0H6"/></svg>
        What skills should I add?
      </button>
      <button class="assistant-chip" data-prompt="Draft a courteous swap request message for a partner">
        <svg width="14" height="14" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path d="M8 10h.01M12 10h.01M16 10h.01M9 16H5a2 2 0 01-2-2V6a2 2 0 012-2h14a2 2 0 012 2v8a2 2 0 01-2 2h-5l-5 5v-5z"/></svg>
        Write a request message
      </button>
      <button class="assistant-chip" data-prompt="Is it safe to meet in person? What safety tips should I follow?">
        <svg width="14" height="14" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"/></svg>
        Is it safe to meet?
      </button>
    `;

    chipsWrapper.querySelectorAll('.assistant-chip').forEach(btn => {
      btn.addEventListener('click', () => {
        const prompt = btn.getAttribute('data-prompt');
        sendUserMessage(prompt);
      });
    });

    container.appendChild(chipsWrapper);
  }

  // Sends message from form input
  function handleSendMessage() {
    const input = document.getElementById('assistant-input');
    const text = input.value.trim();
    if (!text || isSubmitting) return;

    input.value = '';
    document.getElementById('assistant-char-counter').textContent = '0/500';
    sendUserMessage(text);
  }

  // Dispatches user message to API and handles response
  async function sendUserMessage(text) {
    if (isSubmitting) return;
    isSubmitting = true;

    // Remove starter chips if present
    const chips = document.querySelector('.assistant-chips-container');
    if (chips) chips.remove();

    // Render User Bubble
    renderBubble('user', text);

    // Disable input and send button
    const input = document.getElementById('assistant-input');
    const sendBtn = document.getElementById('assistant-send-btn');
    if (input) input.disabled = true;
    if (sendBtn) sendBtn.disabled = true;

    // Show Typing Indicator
    showTypingIndicator(true);

    try {
      const res = await fetch('/api/assistant/message', {
        method: 'POST',
        headers: { 'Content-Type': 'application/json' },
        body: JSON.stringify({ message: text })
      });
      const data = await res.json();

      showTypingIndicator(false);

      if (!res.ok || !data.success) {
        const errorMsg = data.message || 'The AI assistant is temporarily unavailable.';
        renderBubble('assistant', `⚠️ ${errorMsg}`);
        if (res.status === 429) {
          showRateBanner(errorMsg);
        }
      } else {
        renderBubble('assistant', data.reply);
        if (data.hourlyRemaining !== undefined) {
          document.getElementById('assistant-rate-meta').textContent = `${data.hourlyRemaining} msgs left this hr`;
        }
      }
    } catch (e) {
      showTypingIndicator(false);
      renderBubble('assistant', '⚠️ Connection error. Please check your internet connection and try again.');
    } finally {
      isSubmitting = false;
      if (input) {
        input.disabled = false;
        input.focus();
      }
      if (sendBtn) sendBtn.disabled = false;
    }
  }

  // Renders a message bubble in chat
  function renderBubble(role, content) {
    const body = document.getElementById('assistant-messages-body');
    if (!body) return;

    const bubble = document.createElement('div');
    if (role === 'user') {
      bubble.className = 'assistant-bubble-user';
      bubble.textContent = content;
    } else {
      bubble.className = 'assistant-bubble-ai';
      bubble.innerHTML = formatAssistantText(content);

      // Check if message contains drafted proposal text for quick copy
      if (isDraftProposal(content)) {
        const copyBtn = document.createElement('button');
        copyBtn.className = 'assistant-copy-btn';
        copyBtn.innerHTML = `
          <svg width="14" height="14" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path d="M8 5H6a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2v-1M8 5a2 2 0 002 2h2a2 2 0 002-2M8 5a2 2 0 012-2h2a2 2 0 012 2m0 0h2a2 2 0 012 2v3m2 4H10m0 0l3-3m-3 3l3 3"/></svg>
          <span>Copy Draft</span>
        `;
        copyBtn.addEventListener('click', () => {
          const cleanText = extractDraftText(content);
          navigator.clipboard.writeText(cleanText).then(() => {
            copyBtn.innerHTML = `<span>✓ Copied!</span>`;
            setTimeout(() => {
              copyBtn.innerHTML = `<svg width="14" height="14" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path d="M8 5H6a2 2 0 00-2 2v12a2 2 0 002 2h10a2 2 0 002-2v-1M8 5a2 2 0 002 2h2a2 2 0 002-2M8 5a2 2 0 012-2h2a2 2 0 012 2m0 0h2a2 2 0 012 2v3m2 4H10m0 0l3-3m-3 3l3 3"/></svg><span>Copy Draft</span>`;
            }, 2500);
          });
        });
        bubble.appendChild(copyBtn);
      }
    }

    body.appendChild(bubble);
    body.scrollTop = body.scrollHeight;
  }

  // Shows or hides bouncing dots typing indicator
  function showTypingIndicator(show) {
    const body = document.getElementById('assistant-messages-body');
    const existing = document.getElementById('assistant-typing');

    if (show) {
      if (!existing && body) {
        const ind = document.createElement('div');
        ind.id = 'assistant-typing';
        ind.className = 'assistant-typing-indicator';
        ind.innerHTML = `
          <div class="assistant-dot"></div>
          <div class="assistant-dot"></div>
          <div class="assistant-dot"></div>
        `;
        body.appendChild(ind);
        body.scrollTop = body.scrollHeight;
      }
    } else {
      if (existing) existing.remove();
    }
  }

  // Shows warning banner if rate limited
  function showRateBanner(message) {
    const banner = document.getElementById('assistant-rate-banner');
    if (banner) {
      banner.textContent = message;
      banner.style.display = 'block';
    }
  }

  // Clears conversation history with confirmation
  async function handleClearHistory() {
    if (!confirm('Clear all messages with your AI assistant?')) return;

    try {
      const res = await fetch('/api/assistant/messages', { method: 'DELETE' });
      if (res.ok) {
        await loadMessages();
      }
    } catch (e) {
      alert('Unable to clear history.');
    }
  }

  // Detects if assistant message contains a draft swap request
  function isDraftProposal(text) {
    const lower = text.toLowerCase();
    return lower.includes('draft') || lower.includes('proposal') || lower.includes('hey ') || lower.includes('hi ') || lower.includes('swap request');
  }

  // Extracts cleanest draft text
  function extractDraftText(text) {
    // If quotes are present, extract inside quotes
    const match = text.match(/"([^"]+)"/s);
    if (match && match[1].length > 20) return match[1].trim();
    return text.replace(/<[^>]+>/g, '').trim();
  }

  // Formats assistant output safely (escaped plain text with paragraphs and bullet lists)
  function formatAssistantText(text) {
    if (!text) return '';
    // Unescape previously escaped entities if needed for uniform treatment
    const raw = text.replace(/&amp;/g, '&').replace(/&lt;/g, '<').replace(/&gt;/g, '>').replace(/&quot;/g, '"').replace(/&#39;/g, "'");

    const lines = raw.split('\n');
    let html = '';
    let inList = false;

    lines.forEach(line => {
      const trimmed = line.trim();
      if (trimmed.startsWith('- ') || trimmed.startsWith('* ') || trimmed.startsWith('• ')) {
        if (!inList) {
          html += '<ul>';
          inList = true;
        }
        html += `<li>${escapeHtml(trimmed.substring(2))}</li>`;
      } else {
        if (inList) {
          html += '</ul>';
          inList = false;
        }
        if (trimmed) {
          html += `<p>${escapeHtml(trimmed)}</p>`;
        }
      }
    });

    if (inList) html += '</ul>';
    return html;
  }

  function escapeHtml(str) {
    if (!str) return '';
    return str.replace(/&/g, '&amp;')
              .replace(/</g, '&lt;')
              .replace(/>/g, '&gt;')
              .replace(/"/g, '&quot;')
              .replace(/'/g, '&#39;');
  }
})();
