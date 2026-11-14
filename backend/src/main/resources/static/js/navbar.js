// public/js/navbar.js
// Swapify Design System - Responsive Header & Mobile Navigation

// Universal Navigation Back Handler: returns to previous page, or dashboard/home fallback
window.goBack = function() {
  if (window.history.length > 1 && document.referrer && document.referrer !== window.location.href) {
    window.history.back();
  } else if (window.history.length > 1) {
    window.history.back();
  } else {
    window.location.href = window.location.pathname === '/' ? '/' : '/dashboard';
  }
};

document.addEventListener('DOMContentLoaded', async () => {
  const currentPath = window.location.pathname;
  let authData = { isAuthenticated: false, user: null };

  if (typeof checkAuth === 'function') {
    authData = await checkAuth();
  } else {
    try {
      const res = await fetch('/api/auth/me');
      if (res.ok) {
        const data = await res.json();
        if (data.success && data.user) {
          authData = { isAuthenticated: true, user: data.user };
        }
      }
    } catch (e) {
      // Offline fallback
    }
  }

  const { isAuthenticated, user } = authData;

  let unreadNotificationsCount = 0;
  let creditBalance = null;
  if (isAuthenticated && user) {
    try {
      const res = await fetch('/api/notifications/unread-count');
      const data = await res.json();
      if (data.success) unreadNotificationsCount = data.unreadCount || 0;
    } catch (e) {
      // Non-blocking fallback
    }

    try {
      const creditRes = await fetch('/api/credits/balance');
      const creditData = await creditRes.json();
      if (creditData.success && creditData.balance) {
        creditBalance = creditData.balance;
      }
    } catch (e) {
      // Non-blocking fallback
    }
  }

  renderDesktopNavbar(isAuthenticated, user, currentPath, unreadNotificationsCount, creditBalance);
  renderMobileNavbar(isAuthenticated, user, currentPath, unreadNotificationsCount, creditBalance);
  initNavDropdowns();

  // Mount AI Assistant across all pages
  if (!document.querySelector('script[src*="assistant.js"]')) {
    const script = document.createElement('script');
    script.src = '/js/assistant.js?v=ai2';
    document.body.appendChild(script);
  }
});

// Generates the desktop top navigation bar with ALL functionalities directly on top
function renderDesktopNavbar(isAuthenticated, user, currentPath, unreadCount = 0, creditBalance = null) {
  const container = document.getElementById('navbar-desktop');
  if (!container) return;

  let linksHtml = '';

  if (isAuthenticated && user) {
    const initials = user.name ? user.name.split(' ').map(n => n[0]).join('').substring(0, 2).toUpperCase() : 'U';
    const avatarHtml = user.photo_url
      ? `<img src="${user.photo_url}" alt="${user.name}" class="nav-avatar-mini" style="width:32px;height:32px;border-radius:50%;object-fit:cover;box-shadow:0 1px 4px rgba(0,0,0,0.12);">`
      : `<div class="nav-avatar-mini" style="width:32px;height:32px;border-radius:50%;background:var(--primary);color:white;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:0.82rem;box-shadow:0 1px 4px rgba(10,132,255,0.25);">${initials}</div>`;

    linksHtml = `
      <ul class="nav-links">
        <li>
          <a href="/matches" class="nav-link ${currentPath === '/matches' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M13 10V3L4 14h7v7l9-11h-7z"/></svg>
            <span>Matches</span>
          </a>
        </li>
        <li>
          <a href="/requests" class="nav-link ${currentPath === '/requests' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 4H6a2 2 0 00-2 2v12a2 2 0 002 2h12a2 2 0 002-2V6a2 2 0 00-2-2h-2m-4-1v8m0 0l3-3m-3 3L9 8m-5 5h2.586a1 1 0 01.707.293l2.414 2.414a1 1 0 00.707.293h3.172a1 1 0 00.707-.293l2.414-2.414a1 1 0 01.707-.293H20"/></svg>
            <span>Requests</span>
          </a>
        </li>
        <li>
          <a href="/chats" class="nav-link ${currentPath.startsWith('/chat') ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z"/></svg>
            <span>Chats</span>
          </a>
        </li>
        <li>
          <a href="/sessions" class="nav-link ${currentPath === '/sessions' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z"/></svg>
            <span>Sessions</span>
          </a>
        </li>
        <li>
          <a href="/wallet" class="nav-link ${currentPath === '/wallet' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><circle cx="12" cy="12" r="9" stroke-width="2"/><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6v12M15 9.5a3.5 3.5 0 0 0-5 0c0 2 3 2.5 3 4.5a3.5 3.5 0 0 1-5 0"/></svg>
            <span>Wallet</span>
          </a>
        </li>
        <li>
          <a href="/browse" class="nav-link ${currentPath === '/browse' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><circle cx="11" cy="11" r="8" stroke-width="2"/><line x1="21" y1="21" x2="16.65" y2="16.65" stroke-width="2"/></svg>
            <span>Explore</span>
          </a>
        </li>
        <li>
          <a href="/wanted" class="nav-link ${currentPath === '/wanted' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M11 5.882V19.24a1.76 1.76 0 01-3.417.592l-2.147-6.15M18 13a3 3 0 100-6M5.436 13.683A4.001 4.001 0 017 6h1.832c4.1 0 7.625-1.234 9.168-3v14c-1.543-1.766-5.067-3-9.168-3H7a3.988 3.988 0 01-1.564-.317z"/></svg>
            <span>Wanted</span>
          </a>
        </li>
        <li>
          <a href="/leaderboard" class="nav-link ${currentPath === '/leaderboard' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 19v-6a2 2 0 00-2-2H5a2 2 0 00-2 2v6a2 2 0 002 2h2a2 2 0 002-2zm0 0V9a2 2 0 012-2h2a2 2 0 012 2v10m-6 0a2 2 0 002 2h2a2 2 0 002-2m0 0V5a2 2 0 012-2h2a2 2 0 012 2v14a2 2 0 01-2 2h-2a2 2 0 01-2-2z"/></svg>
            <span>Leaderboard</span>
          </a>
        </li>
        <li>
          <a href="/skills" class="nav-link ${currentPath === '/skills' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 6.253v13m0-13C10.832 5.477 9.246 5 7.5 5S4.168 5.477 3 6.253v13C4.168 18.477 5.754 18 7.5 18s3.332.477 4.5 1.253m0-13C13.168 5.477 14.754 5 16.5 5c1.747 0 3.332.477 4.5 1.253v13C19.832 18.477 18.247 18 16.5 18c-1.746 0-3.332.477-4.5 1.253"/></svg>
            <span>My Skills</span>
          </a>
        </li>
        <li>
          <a href="/certificates/my" class="nav-link ${currentPath.startsWith('/certificate') ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4M7.835 4.697a3.42 3.42 0 001.946-.806 3.42 3.42 0 014.438 0 3.42 3.42 0 001.946.806 3.42 3.42 0 013.138 3.138 3.42 3.42 0 00.806 1.946 3.42 3.42 0 010 4.438 3.42 3.42 0 00-.806 1.946 3.42 3.42 0 01-3.138 3.138 3.42 3.42 0 00-1.946.806 3.42 3.42 0 01-4.438 0 3.42 3.42 0 00-1.946-.806 3.42 3.42 0 01-3.138-3.138 3.42 3.42 0 00-.806-1.946 3.42 3.42 0 010-4.438 3.42 3.42 0 00.806-1.946 3.42 3.42 0 013.138-3.138z"/></svg>
            <span>Certificates</span>
          </a>
        </li>
        <li>
          <a href="/safety" class="nav-link ${currentPath === '/safety' ? 'active' : ''}">
            <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M9 12l2 2 4-4m5.618-4.016A11.955 11.955 0 0112 2.944a11.955 11.955 0 01-8.618 3.04A12.02 12.02 0 003 9c0 5.591 3.824 10.29 9 11.622 5.176-1.332 9-6.03 9-11.622 0-1.042-.133-2.052-.382-3.016z"/></svg>
            <span>Safety</span>
          </a>
        </li>
        ${user.role === 'admin' ? `
          <li>
            <a href="/admin" class="nav-link ${currentPath.startsWith('/admin') ? 'active' : ''}" style="color:#DC2626;background:rgba(220,38,38,0.08);">
              <svg class="nav-icon" fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M12 15v2m-6 4h12a2 2 0 002-2v-6a2 2 0 00-2-2H6a2 2 0 00-2 2v6a2 2 0 002 2zm10-10V7a4 4 0 00-8 0v4h8z"/></svg>
              <span>Admin</span>
            </a>
          </li>
        ` : ''}
        <li>
          <button onclick="logout()" class="btn-nav-logout" title="Log out">
            <span>Log out</span>
          </button>
        </li>
      </ul>

      <div class="nav-user">
        ${creditBalance ? `
          <a href="/wallet" class="nav-credit-chip ${creditBalance.availableBalance <= 0 ? 'warning' : ''}" title="Available: ${creditBalance.availableBalance} credits (${creditBalance.pendingBalance} pending)">
            <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
              <circle cx="12" cy="12" r="9"/>
              <path d="M12 6v12M15 9.5a3.5 3.5 0 0 0-5 0c0 2 3 2.5 3 4.5a3.5 3.5 0 0 1-5 0"/>
            </svg>
            <span>${creditBalance.availableBalance}</span>
          </a>
        ` : ''}

        <!-- Notification Bell Icon with Accent Badge -->
        <a href="/notifications" class="nav-bell-link" title="Notifications" aria-label="Notifications">
          <svg style="width:19px;height:19px;" fill="none" viewBox="0 0 24 24" stroke="currentColor">
            <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9"/>
          </svg>
          ${unreadCount > 0 ? `<span class="unread-bell-badge">${unreadCount}</span>` : ''}
        </a>

        <!-- Avatar Link to Profile -->
        <a href="/profile/${user.id}" title="View my public profile (${user.name})" style="display:flex;align-items:center;">
          ${avatarHtml}
        </a>
      </div>
    `;
  } else {
    linksHtml = `
      <ul class="nav-links">
        <li><a href="/" class="nav-link ${currentPath === '/' ? 'active' : ''}"><span>Home</span></a></li>
        <li><a href="/browse" class="nav-link ${currentPath === '/browse' ? 'active' : ''}"><span>Explore Skills</span></a></li>
        <li><a href="/safety" class="nav-link ${currentPath === '/safety' ? 'active' : ''}"><span>Safety Tips</span></a></li>
        <li><a href="/login" class="nav-link ${currentPath === '/login' ? 'active' : ''}"><span>Log In</span></a></li>
        <li>
          <a href="/signup" class="btn btn-primary btn-sm" style="padding:0.35rem 0.85rem;font-size:0.82rem;">
            <span>Start Exchanging</span>
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5"><path d="M5 12h14"/><path d="m12 5 7 7-7 7"/></svg>
          </a>
        </li>
      </ul>
    `;
  }

  container.innerHTML = `
    <header class="desktop-navbar">
      <div class="desktop-navbar-inner">
        <div class="nav-brand-section">
          <button type="button" onclick="goBack()" class="btn-nav-back" title="Go back to previous page" aria-label="Go back">
            <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
              <path d="M19 12H5M12 19l-7-7 7-7"/>
            </svg>
            <span>Back</span>
          </button>
          <a href="${isAuthenticated ? '/dashboard' : '/'}" class="logo-text">
            <img src="/images/logo.png" alt="Swapify Logo" class="logo-icon-img" style="width:30px;height:30px;object-fit:cover;border-radius:8px;box-shadow:0 2px 6px rgba(10,132,255,0.22);">
            <span>Swapify</span>
          </a>
        </div>
        <div class="nav-center-and-user">
          ${linksHtml}
        </div>
      </div>
    </header>
  `;
}

// Plain-English: Attaches hover and click toggle listeners to all navigation dropdowns
function initNavDropdowns() {
  document.querySelectorAll('.nav-dropdown').forEach(dropdown => {
    const toggle = dropdown.querySelector('.nav-dropdown-toggle, .nav-avatar-btn');
    if (!toggle) return;

    toggle.addEventListener('click', (e) => {
      e.stopPropagation();
      const isOpen = dropdown.classList.contains('open');
      document.querySelectorAll('.nav-dropdown.open').forEach(d => d.classList.remove('open'));
      if (!isOpen) {
        dropdown.classList.add('open');
      }
    });

    dropdown.addEventListener('mouseenter', () => {
      if (window.innerWidth >= 768) {
        dropdown.classList.add('open');
      }
    });

    dropdown.addEventListener('mouseleave', () => {
      if (window.innerWidth >= 768) {
        dropdown.classList.remove('open');
      }
    });
  });

  document.addEventListener('click', () => {
    document.querySelectorAll('.nav-dropdown.open').forEach(d => d.classList.remove('open'));
  });
}

// Generates the mobile top header and mobile bottom navigation bar
function renderMobileNavbar(isAuthenticated, user, currentPath, unreadCount = 0, creditBalance = null) {
  const container = document.getElementById('navbar-mobile');
  if (!container) return;

  const topHeaderHtml = `
    <header class="mobile-top-header">
      <div style="display:flex;align-items:center;gap:0.6rem;">
        <button type="button" onclick="goBack()" class="btn-nav-back-mobile" title="Go back to previous page" aria-label="Go back">
          <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round" stroke-linejoin="round">
            <path d="M15 19l-7-7 7-7"/>
          </svg>
        </button>
        <a href="${isAuthenticated ? '/dashboard' : '/'}" class="logo-text" style="font-size:1.4rem;">
          <img src="/images/logo.png" alt="Swapify Logo" class="logo-icon-img" style="width:30px;height:30px;object-fit:cover;border-radius:8px;box-shadow:0 2px 6px rgba(10,132,255,0.25);">
          Swapify
        </a>
      </div>
      ${isAuthenticated && user ? `
        <div style="display:flex;align-items:center;gap:0.6rem;">
          ${creditBalance ? `
            <a href="/wallet" class="nav-credit-chip ${creditBalance.availableBalance <= 0 ? 'warning' : ''}" title="Available: ${creditBalance.availableBalance} credits">
              <svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round">
                <circle cx="12" cy="12" r="9"/>
                <path d="M12 6v12M15 9.5a3.5 3.5 0 0 0-5 0c0 2 3 2.5 3 4.5a3.5 3.5 0 0 1-5 0"/>
              </svg>
              <span>${creditBalance.availableBalance}</span>
            </a>
          ` : ''}
          <a href="/notifications" class="nav-bell-link" style="width:36px;height:36px;" title="Notifications">
            <svg style="width:18px;height:18px;" fill="none" viewBox="0 0 24 24" stroke="currentColor">
              <path stroke-linecap="round" stroke-linejoin="round" stroke-width="2" d="M15 17h5l-1.405-1.405A2.032 2.032 0 0118 14.158V11a6.002 6.002 0 00-4-5.659V5a2 2 0 10-4 0v.341C7.67 6.165 6 8.388 6 11v3.159c0 .538-.214 1.055-.595 1.436L4 17h5m6 0v1a3 3 0 11-6 0v-1m6 0H9"/>
            </svg>
            ${unreadCount > 0 ? `<span class="unread-bell-badge">${unreadCount}</span>` : ''}
          </a>
          <a href="/edit-profile" style="display:flex;align-items:center;">
            ${user.photo_url
              ? `<img src="${user.photo_url}" class="nav-avatar-mini" style="width:34px;height:34px;">`
              : `<div class="nav-avatar-mini" style="width:34px;height:34px;background:var(--primary);color:white;display:flex;align-items:center;justify-content:center;font-weight:700;font-size:0.8rem;">${user.name.charAt(0)}</div>`
            }
          </a>
        </div>
      ` : `
        <div style="display:flex;gap:0.5rem;">
          <a href="/login" class="btn btn-secondary btn-sm" style="height:32px;padding:0 0.75rem;font-size:0.8rem;">Log In</a>
          <a href="/signup" class="btn btn-primary btn-sm" style="height:32px;padding:0 0.75rem;font-size:0.8rem;">Sign Up</a>
        </div>
      `}
    </header>
  `;

  let bottomBarHtml = '';

  if (isAuthenticated && user) {
    bottomBarHtml = `
      <nav class="mobile-bottom-bar" aria-label="Mobile Navigation">
        <a href="/dashboard" class="mobile-nav-item ${currentPath === '/dashboard' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6"/></svg>
          Home
        </a>
        <a href="/browse" class="mobile-nav-item ${currentPath === '/browse' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
          Explore
        </a>
        <a href="/matches" class="mobile-nav-item ${currentPath === '/matches' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M13 10V3L4 14h7v7l9-11h-7z"/></svg>
          Matches
        </a>
        <a href="/chats" class="mobile-nav-item ${currentPath.startsWith('/chat') ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M8 12h.01M12 12h.01M16 12h.01M21 12c0 4.418-4.03 8-9 8a9.863 9.863 0 01-4.255-.949L3 20l1.395-3.72C3.512 15.042 3 13.574 3 12c0-4.418 4.03-8 9-8s9 3.582 9 8z"/></svg>
          Chat
        </a>
        <a href="/sessions" class="mobile-nav-item ${currentPath === '/sessions' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M8 7V3m8 4V3m-9 8h10M5 21h14a2 2 0 002-2V7a2 2 0 00-2-2H5a2 2 0 00-2 2v12a2 2 0 002 2z"/></svg>
          Sessions
        </a>
      </nav>
    `;
  } else {
    bottomBarHtml = `
      <nav class="mobile-bottom-bar" aria-label="Mobile Navigation">
        <a href="/" class="mobile-nav-item ${currentPath === '/' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M3 12l2-2m0 0l7-7 7 7M5 10v10a1 1 0 001 1h3m10-11l2 2m-2-2v10a1 1 0 01-1 1h-3m-6 0a1 1 0 001-1v-4a1 1 0 011-1h2a1 1 0 011 1v4a1 1 0 001 1m-6 0h6"/></svg>
          Home
        </a>
        <a href="/browse" class="mobile-nav-item ${currentPath === '/browse' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><circle cx="11" cy="11" r="8"/><line x1="21" y1="21" x2="16.65" y2="16.65"/></svg>
          Skills
        </a>
        <a href="/login" class="mobile-nav-item ${currentPath === '/login' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M11 16l-4-4m0 0l4-4m-4 4h14m-5 4v1a3 3 0 01-3 3H6a3 3 0 01-3-3V7a3 3 0 013-3h7a3 3 0 013 3v1"/></svg>
          Log In
        </a>
        <a href="/signup" class="mobile-nav-item ${currentPath === '/signup' ? 'active' : ''}">
          <svg fill="none" viewBox="0 0 24 24" stroke="currentColor"><path stroke-linecap="round" stroke-linejoin="round" d="M18 9v3m0 0v3m0-3h3m-3 0h-3m-2-5a4 4 0 11-8 0 4 4 0 018 0zM3 20a6 6 0 0112 0v1H3v-1z"/></svg>
          Join Free
        </a>
      </nav>
    `;
  }

  container.innerHTML = topHeaderHtml + bottomBarHtml;
}
