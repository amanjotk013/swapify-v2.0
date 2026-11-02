// public/js/ui.js
// Swapify Design System - Central UI Helpers and Video Call Handlers

/**
 * Calculates whether the current time falls within the allowed video call window:
 * Window: Between 15 minutes before scheduled_at and 2 hours after scheduled_at.
 * 
 * @param {string|Date} scheduledAt - ISO datetime string of the session
 * @returns {object} Status object indicating if call is early, active, or expired
 */
function getCallWindowState(scheduledAt) {
  const sessionTime = new Date(scheduledAt).getTime();
  const now = Date.now();

  const windowStart = sessionTime - 15 * 60 * 1000; // 15 mins before
  const windowEnd = sessionTime + 2 * 60 * 60 * 1000; // 2 hours after

  if (now < windowStart) {
    const minutesLeft = Math.ceil((windowStart - now) / (60 * 1000));
    return {
      status: 'early',
      isOpen: false,
      isExpired: false,
      label: 'Opens 15 minutes before',
      helperText: `Call opens in ${minutesLeft} minute${minutesLeft === 1 ? '' : 's'}`
    };
  }

  if (now > windowEnd) {
    return {
      status: 'expired',
      isOpen: false,
      isExpired: true,
      label: 'Call window closed',
      helperText: 'Call window ended (was open until 2 hours after start)'
    };
  }

  return {
    status: 'open',
    isOpen: true,
    isExpired: false,
    label: 'Join Video Call',
    helperText: 'Call is active right now'
  };
}

/**
 * Handles launching the Jitsi Meet video call in a brand-new browser tab.
 * Prompts the student with the "Before You Join" checklist on their first call.
 * 
 * @param {number} sessionId - ID of the confirmed online session
 */
async function launchVideoCall(sessionId) {
  // Check if first-time checklist has been dismissed
  const hasSeenChecklist = localStorage.getItem('swapify_call_checklist_seen');
  if (!hasSeenChecklist) {
    showChecklistModal(() => executeCallLaunch(sessionId));
    return;
  }

  await executeCallLaunch(sessionId);
}

/**
 * Internal call runner after checklist verification
 */
async function executeCallLaunch(sessionId) {
  try {
    const res = await fetch(`/api/sessions/${sessionId}/call`);
    const data = await res.json();

    if (!res.ok || !data.success) {
      alert(data.message || 'Unable to join video call.');
      return;
    }

    const callUrl = data.callUrl;

    // Open Jitsi Meet in a brand new tab with noopener for security
    const newTab = window.open(callUrl, '_blank', 'noopener,noreferrer');

    // Handle browser pop-up blocker fallback
    if (!newTab || newTab.closed || typeof newTab.closed === 'undefined') {
      try {
        await navigator.clipboard.writeText(callUrl);
        alert('Your browser blocked the video call pop-up. The call link has been copied to your clipboard!');
      } catch (clipErr) {
        prompt('Your browser blocked the pop-up. Copy your call link below:', callUrl);
      }
    }
  } catch (err) {
    alert('Network error while connecting to the video call service.');
  }
}

/**
 * Fallback to copy the Jitsi call link to clipboard in case popup is blocked or user prefers it.
 * 
 * @param {number} sessionId - ID of the session
 * @param {HTMLElement} btn - The button element triggered
 */
async function copyVideoCallLink(sessionId, btn = null) {
  try {
    const res = await fetch(`/api/sessions/${sessionId}/call`);
    const data = await res.json();

    if (!res.ok || !data.success) {
      alert(data.message || 'Unable to retrieve call link.');
      return;
    }

    const callUrl = data.callUrl;
    await navigator.clipboard.writeText(callUrl);

    if (btn) {
      const originalText = btn.innerHTML;
      btn.innerHTML = `
        <svg style="width:14px;height:14px;display:inline-block;vertical-align:-2px;" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.2"><path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7"/></svg>
        <span>Copied!</span>
      `;
      setTimeout(() => {
        btn.innerHTML = originalText;
      }, 2000);
    } else {
      alert('Video call link copied to clipboard!');
    }
  } catch (err) {
    alert('Could not copy link to clipboard.');
  }
}

/**
 * Displays the "Before you join" first-time checklist modal dialog
 * 
 * @param {function} onContinue - Callback when student acknowledges the checklist
 */
function showChecklistModal(onContinue) {
  let modal = document.getElementById('checklist-modal');
  if (!modal) {
    modal = document.createElement('div');
    modal.id = 'checklist-modal';
    modal.className = 'modal-overlay';
    modal.innerHTML = `
      <div class="modal-content" style="max-width:440px;border-radius:var(--radius-xl);background:rgba(255,255,255,0.95);backdrop-filter:var(--glass-blur);-webkit-backdrop-filter:var(--glass-blur);box-shadow:var(--shadow-xl);border:var(--glass-border);padding:1.75rem;">
        <h3 style="font-size:1.15rem;font-weight:700;margin-bottom:0.4rem;display:flex;align-items:center;gap:0.5rem;color:var(--text-primary);">
          <svg style="width:20px;height:20px;color:var(--primary);" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M19 11a7 7 0 01-7 7m0 0a7 7 0 01-7-7m7 7v4m0 0H8m4 0h4m-4-8a3 3 0 100-6 3 3 0 000 6z"/></svg>
          Before You Join
        </h3>
        <p class="text-small text-secondary" style="margin-bottom:1.15rem;">
          Quick tips for a smooth 1-on-1 skill swap study session:
        </p>

        <div class="checklist-list" style="display:flex;flex-direction:column;gap:0.75rem;">
          <div class="checklist-item" style="display:flex;gap:0.75rem;align-items:flex-start;">
            <div style="width:22px;height:22px;border-radius:50%;background:rgba(52, 199, 89, 0.12);color:#34C759;display:flex;align-items:center;justify-content:center;flex-shrink:0;margin-top:2px;">
              <svg style="width:14px;height:14px;" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5"><path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7"/></svg>
            </div>
            <div>
              <strong style="color:var(--text-primary);font-size:0.9rem;">Allow camera and microphone</strong>
              <div class="text-xs text-secondary">Click "Allow" when your browser asks for device permissions.</div>
            </div>
          </div>

          <div class="checklist-item" style="display:flex;gap:0.75rem;align-items:flex-start;">
            <div style="width:22px;height:22px;border-radius:50%;background:rgba(52, 199, 89, 0.12);color:#34C759;display:flex;align-items:center;justify-content:center;flex-shrink:0;margin-top:2px;">
              <svg style="width:14px;height:14px;" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5"><path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7"/></svg>
            </div>
            <div>
              <strong style="color:var(--text-primary);font-size:0.9rem;">Use headphones</strong>
              <div class="text-xs text-secondary">Prevents audio feedback and echo during your call.</div>
            </div>
          </div>

          <div class="checklist-item" style="display:flex;gap:0.75rem;align-items:flex-start;">
            <div style="width:22px;height:22px;border-radius:50%;background:rgba(52, 199, 89, 0.12);color:#34C759;display:flex;align-items:center;justify-content:center;flex-shrink:0;margin-top:2px;">
              <svg style="width:14px;height:14px;" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2.5"><path stroke-linecap="round" stroke-linejoin="round" d="M5 13l4 4L19 7"/></svg>
            </div>
            <div>
              <strong style="color:var(--text-primary);font-size:0.9rem;">Test your internet connection</strong>
              <div class="text-xs text-secondary">Sit close to your Wi-Fi router or ensure stable 4G/5G mobile data.</div>
            </div>
          </div>
        </div>

        <div style="margin-top:1.5rem;display:flex;align-items:center;justify-content:space-between;flex-wrap:wrap;gap:0.75rem;">
          <label class="text-xs text-secondary" style="display:flex;align-items:center;gap:0.35rem;cursor:pointer;">
            <input type="checkbox" id="dont-show-checklist-again" checked> Don't show this again
          </label>
          <button id="confirm-checklist-btn" class="btn btn-primary" style="min-height:38px;padding:0.4rem 1.1rem;font-size:0.88rem;display:inline-flex;align-items:center;gap:0.35rem;">
            <span>Continue to Call</span>
            <svg style="width:15px;height:15px;" fill="none" viewBox="0 0 24 24" stroke="currentColor" stroke-width="2"><path stroke-linecap="round" stroke-linejoin="round" d="M14 5l7 7m0 0l-7 7m7-7H3"/></svg>
          </button>
        </div>
      </div>
    `;
    document.body.appendChild(modal);
  }

  modal.classList.remove('hidden');

  document.getElementById('confirm-checklist-btn').onclick = () => {
    const dontShow = document.getElementById('dont-show-checklist-again').checked;
    if (dontShow) {
      localStorage.setItem('swapify_call_checklist_seen', 'true');
    }
    modal.classList.add('hidden');
    if (typeof onContinue === 'function') onContinue();
  };
}

/**
 * Handles reporting inappropriate behavior during calls
 */
function reportSessionIssue(partnerName) {
  alert(`If you experience any harassment or uncomfortable behavior, please capture details and file a report from your settings. Swapify has zero tolerance for misconduct.`);
}
