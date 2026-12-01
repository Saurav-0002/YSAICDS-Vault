// YSAICDS Vault - Authentication & RBAC Engine
import { VaultDB, hashPassword } from './db.js?v=43';

const SESSION_KEY = 'ysaicds_session';
const TIMEOUT_MINUTES = 15;
let sessionTimeoutToken = null;
let lastActiveTime = Date.now();

export class Auth {
  // Login standard user
  static async login(username, password) {
    const user = await VaultDB.get('users', username);
    if (!user) {
      throw new Error('User not found.');
    }
    if (user.status !== 'active') {
      throw new Error('This account has been deactivated.');
    }

    const hashed = await hashPassword(password);
    if (user.passwordHash !== hashed) {
      throw new Error('Invalid password.');
    }

    // Set session details
    const session = {
      username: user.username,
      name: user.name,
      role: user.role,
      loginTime: Date.now()
    };
    
    sessionStorage.setItem(SESSION_KEY, JSON.stringify(session));
    this.resetActivityTimer();
    
    // Log login activity
    await VaultDB.addLog(user.username, user.name, 'USER_LOGIN', `User successfully logged in with role: ${user.role}`);
    return session;
  }

  // Logout current user
  static async logout(reason = 'user_request') {
    const session = this.getCurrentSession();
    if (session) {
      sessionStorage.removeItem(SESSION_KEY);
      this.clearActivityTimer();
      
      const logDetails = reason === 'timeout' ? 'Session timed out due to inactivity.' : 'User logged out manually.';
      await VaultDB.addLog(session.username, session.name, 'USER_LOGOUT', logDetails);
    }
    
    // Trigger login redirect
    window.location.reload();
  }

  // Get current active session
  static getCurrentSession() {
    const data = sessionStorage.getItem(SESSION_KEY);
    if (!data) return null;
    try {
      return JSON.parse(data);
    } catch (e) {
      sessionStorage.removeItem(SESSION_KEY);
      return null;
    }
  }

  // Check if session is logged in
  static isLoggedIn() {
    return this.getCurrentSession() !== null;
  }

  // Activity timer resetting
  static resetActivityTimer() {
    lastActiveTime = Date.now();
    this.clearActivityTimer();
    
    // Check every 30 seconds for session timeout
    sessionTimeoutToken = setInterval(() => {
      const now = Date.now();
      const diffMs = now - lastActiveTime;
      const diffMin = diffMs / (1000 * 60);
      
      if (diffMin >= TIMEOUT_MINUTES) {
        this.logout('timeout');
      }
    }, 30000);
  }

  static clearActivityTimer() {
    if (sessionTimeoutToken) {
      clearInterval(sessionTimeoutToken);
      sessionTimeoutToken = null;
    }
  }

  // Initialize event listeners to track user activity
  static trackUserActivity() {
    const events = ['mousedown', 'keydown', 'scroll', 'touchstart', 'mousemove'];
    events.forEach(event => {
      window.addEventListener(event, () => {
        if (this.isLoggedIn()) {
          lastActiveTime = Date.now();
        }
      }, { passive: true });
    });
  }

  // Role Permissions Check Helper
  static hasPermission(action) {
    const session = this.getCurrentSession();
    if (!session) return false;

    const role = session.role;
    
    // Super Admin has permissions for EVERYTHING
    if (role === 'super_admin') return true;

    // RBAC rules mapping
    switch (action) {
      case 'view_dashboard':
      case 'view_students':
      case 'view_faculty':
      case 'view_staff':
      case 'view_notices':
      case 'view_documents':
      case 'download_documents':
        return true; // All roles can read
      
      case 'manage_system_users':
      case 'view_system_logs':
      case 'manage_backups':
        return role === 'super_admin'; // Super admin only
      
      case 'edit_students':
      case 'edit_faculty':
      case 'edit_staff':
        return role === 'dept_admin'; // Department admin only
        
      case 'issue_noc':
        return role === 'dept_admin';
        
      case 'upload_documents':
        return ['dept_admin', 'faculty', 'staff'].includes(role);

      case 'update_personal_profile':
        return ['dept_admin', 'faculty'].includes(role);

      default:
        return false;
    }
  }
}
