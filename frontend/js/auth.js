// public/js/auth.js
// Client-side authentication helpers, session checking, and UI alert helpers

// Checks if the user is currently authenticated by querying /api/auth/me
async function checkAuth() {
  try {
    const res = await fetch('/api/auth/me', {
      headers: { 'Accept': 'application/json' }
    });
    if (!res.ok) {
      return { isAuthenticated: false, user: null };
    }
    const data = await res.json();
    return {
      isAuthenticated: data.success,
      user: data.user,
      completeness: data.completeness
    };
  } catch (error) {
    console.warn('Authentication check failed:', error);
    return { isAuthenticated: false, user: null };
  }
}

// Redirects unauthenticated users to /login if they attempt to view a protected page
async function requireAuth() {
  const { isAuthenticated, user, completeness } = await checkAuth();
  if (!isAuthenticated) {
    window.location.href = '/login';
    return null;
  }
  return { user, completeness };
}

// Redirects already logged-in users away from /login or /signup to /dashboard
async function redirectIfLoggedIn() {
  const { isAuthenticated } = await checkAuth();
  if (isAuthenticated) {
    window.location.href = '/dashboard';
  }
}

// Logs out the user by clearing the httpOnly cookie and redirecting to login page
async function logout() {
  try {
    await fetch('/api/auth/logout', { method: 'POST' });
  } catch (err) {
    console.error('Logout error:', err);
  } finally {
    window.location.href = '/login';
  }
}

// Displays an accessible banner alert for errors or success messages
function showAlert(elementId, message, type = 'error') {
  const alertEl = document.getElementById(elementId);
  if (!alertEl) return;

  alertEl.className = `alert alert-${type} show`;
  alertEl.textContent = message;
  alertEl.scrollIntoView({ behavior: 'smooth', block: 'nearest' });
}

// Hides the alert banner
function hideAlert(elementId) {
  const alertEl = document.getElementById(elementId);
  if (alertEl) {
    alertEl.className = 'alert';
    alertEl.textContent = '';
  }
}
