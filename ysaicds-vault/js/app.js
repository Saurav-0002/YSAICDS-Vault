// YSAICDS Vault - Application Controller & Router
import { VaultDB } from './db.js?v=49';
import { Auth } from './auth.js?v=48';
import { UI } from './ui.js?v=52';
import { openForgotPasswordModal, openChangePasswordModal, openAboutAppModal } from './user-management.js?v=5';

class App {
  constructor() {
    this.currentView = 'dashboard';
    // Use saved preference, or fall back to system preference
    const saved = localStorage.getItem('ysaicds_theme');
    if (saved) {
      this.theme = saved;
    } else {
      this.theme = (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) ? 'dark' : 'light';
    }
  }

  // Initialize application
  async init() {
    try {
      // Failsafe: check query parameter to trigger database reset to seed state
      const urlParams = new URLSearchParams(window.location.search);
      if (urlParams.has('reset-db')) {
        console.log('[VaultDB] Reset query parameter detected. Restoring default seed lists...');
        await VaultDB.resetToDefaultSeed();
        // Clean URL to prevent infinite reset loops
        window.history.replaceState({}, document.title, window.location.pathname);
      }

      // 1. Restore verified Supabase authentication session if present
      const updateProgress = (msg) => {
        const span = document.querySelector('#app-root span');
        if (span) span.innerText = msg;
        console.log('[VaultDB Progress]', msg);
      };
      updateProgress('Verifying authentication session...');
      await Auth.restoreSession();

      // 2. Initialize Cloud DB layer
      await VaultDB.init(updateProgress);

      // 3. Track activity for session timeout
      Auth.trackUserActivity();

      // 4. Apply active theme
      document.documentElement.setAttribute('data-theme', this.theme);

      // 5. Render main view
      this.render();
    } catch (err) {
      console.error('Fatal initialization error:', err);
      const root = document.getElementById('app-root');
      if (root) {
        root.innerHTML = `
          <div class="flex align-center justify-center" style="min-height: 100vh; flex-direction: column; gap: 1.5rem; background-color: #fafbfc; padding: 2rem; text-align: center; font-family: 'Outfit', sans-serif;">
            <i class="fas fa-exclamation-triangle text-danger" style="font-size: 4rem; color: #ef4444;"></i>
            <div>
              <h2 style="color: #1f2937; margin-bottom: 0.5rem;">Failed to initialize YSAICDS Vault</h2>
              <p style="color: #6b7280; max-width: 480px; margin: 0 auto; line-height: 1.5;">${err.message || 'An unexpected error occurred during database initialization.'}</p>
            </div>
            <button onclick="window.location.reload()" class="btn btn-primary" style="padding: 0.6rem 1.5rem;">
              <i class="fas fa-redo"></i> Retry Loading
            </button>
          </div>
        `;
      }
    }
  }

  // Switch Theme
  toggleTheme() {
    this.theme = this.theme === 'light' ? 'dark' : 'light';
    localStorage.setItem('ysaicds_theme', this.theme);
    document.documentElement.setAttribute('data-theme', this.theme);
    const isDark = this.theme === 'dark';
    // Update theme toggle button icon across app and login
    ['theme-toggle-app', 'theme-toggle-login'].forEach(id => {
      const btn = document.getElementById(id);
      if (btn) {
        const icon = btn.querySelector('i');
        if (icon) {
          icon.className = `fas fa-${isDark ? 'sun' : 'moon'}`;
        }
        btn.title = isDark ? 'Switch to Light Mode' : 'Switch to Dark Mode';
      }
    });
    this.showToast(`Switched to ${isDark ? 'Dark' : 'Light'} mode`, 'info');
  }

  // Display alert toasts
  showToast(message, type = 'info') {
    const container = document.getElementById('toast-container');
    if (!container) return;

    const toast = document.createElement('div');
    toast.className = `toast ${type}`;
    
    let icon = 'info-circle';
    if (type === 'success') icon = 'check-circle';
    if (type === 'warning') icon = 'exclamation-triangle';
    if (type === 'danger') icon = 'exclamation-circle';

    toast.innerHTML = `
      <i class="fas fa-${icon}"></i>
      <span>${message}</span>
    `;

    container.appendChild(toast);

    // Auto-remove after 4 seconds
    setTimeout(() => {
      toast.style.animation = 'fadeIn 0.3s ease reverse forwards';
      setTimeout(() => toast.remove(), 300);
    }, 4000);
  }

  // Main UI router renderer
  render() {
    const root = document.getElementById('app-root');
    if (!root) return;

    if (!Auth.isLoggedIn()) {
      root.innerHTML = UI.renderLogin();
      this.bindLoginEvents();
      return;
    }

    // Set up activity timer if logged in
    Auth.resetActivityTimer();

    const session = Auth.getCurrentSession();
    if (Auth.hasPermission('is_student_only')) {
      this.currentView = 'student_portal';
    } else if (this.currentView === 'student_portal') {
      this.currentView = 'dashboard';
    }
    root.innerHTML = UI.renderShell(session, this.currentView);
    
    this.bindShellEvents();
    this.navigateTo(this.currentView);

    if (Auth.hasPendingPasswordSetup()) {
      setTimeout(() => openChangePasswordModal(UI, this, { forced: true }), 150);
    }
  }

  // Navigate to a specific view
  async navigateTo(viewName) {
    if (!Auth.isLoggedIn()) return;

    if (Auth.hasPermission('is_student_only') && viewName !== 'student_portal') {
      this.showToast('Access Denied: Students can only access their own Student Vault Portal.', 'danger');
      viewName = 'student_portal';
    }

    // Verify RBAC + Granular Permissions for viewName
    let hasAccess = true;
    if (viewName === 'dashboard') {
      hasAccess = Auth.hasPermission('dashboard.view');
    } else if (viewName === 'ug_students' || viewName === 'pg_students') {
      hasAccess = Auth.hasPermission('students.view');
    } else if (viewName === 'phd_students') {
      hasAccess = Auth.hasPermission('phd.view');
    } else if (viewName.startsWith('phd_profile_')) {
      hasAccess = Auth.hasPermission('phd.profile');
    } else if (viewName === 'faculty') {
      hasAccess = Auth.hasPermission('faculty.view') || Auth.hasPermission('faculty.profile');
    } else if (viewName === 'staff') {
      hasAccess = Auth.hasPermission('staff.view') || Auth.hasPermission('staff.profile');
    } else if (viewName === 'documents') {
      hasAccess = Auth.hasPermission('vault.view');
    } else if (viewName === 'templates' || viewName === 'templates_detail') {
      hasAccess = Auth.hasPermission('templates.view');
    } else if (viewName === 'admin_users') {
      hasAccess = Auth.hasPermission('admin.users.manage') || Auth.hasPermission('admin.permissions.manage');
    } else if (viewName === 'admin_logs') {
      hasAccess = Auth.hasPermission('admin.logs.view');
    } else if (viewName === 'admin_backups') {
      hasAccess = Auth.hasPermission('admin.settings.view') || Auth.hasPermission('admin.settings.modify');
    } else if (viewName === 'global_search') {
      hasAccess = !Auth.hasPermission('is_student_only') && (
        Auth.hasPermission('students.view') ||
        Auth.hasPermission('phd.view') ||
        Auth.hasPermission('faculty.view') ||
        Auth.hasPermission('staff.view') ||
        Auth.hasPermission('vault.view')
      );
    }

    if (!hasAccess) {
      const contentArea = document.getElementById('content-area');
      const fallbackOrder = [
        ['dashboard', Auth.hasPermission('dashboard.view')],
        ['ug_students', Auth.hasPermission('students.view')],
        ['pg_students', Auth.hasPermission('students.view')],
        ['phd_students', Auth.hasPermission('phd.view')],
        ['faculty', Auth.hasPermission('faculty.view') || Auth.hasPermission('faculty.profile')],
        ['staff', Auth.hasPermission('staff.view') || Auth.hasPermission('staff.profile')],
        ['documents', Auth.hasPermission('vault.view')],
        ['templates', Auth.hasPermission('templates.view')],
        ['admin_users', Auth.hasPermission('admin.users.manage') || Auth.hasPermission('admin.permissions.manage')],
        ['admin_backups', Auth.hasPermission('admin.settings.view') || Auth.hasPermission('admin.settings.modify')],
      ];
      const nextAuthorized = fallbackOrder.find(([name, ok]) => ok && name !== viewName);
      this.showToast('Access Denied: You do not have permission to view this section.', 'danger');
      if (nextAuthorized) {
        this.navigateTo(nextAuthorized[0]);
      } else if (contentArea) {
        contentArea.innerHTML = `
          <div class="panel text-center p-5">
            <i class="fas fa-lock text-danger" style="font-size: 3rem; margin-bottom: 1rem;"></i>
            <h3>Restricted Access</h3>
            <p class="text-muted">Your account does not currently have module permissions enabled. Please contact the Super Admin.</p>
          </div>
        `;
      }
      return;
    }

    this.currentView = viewName;
    
    // Update active state in sidebar
    document.querySelectorAll('.menu-item').forEach(item => {
      if (item.getAttribute('data-view') === viewName) {
        item.classList.add('active');
      } else {
        item.classList.remove('active');
      }
    });

    // Update breadcrumbs
    const breadcrumb = document.getElementById('breadcrumb-container');
    if (breadcrumb) {
      if (viewName === 'templates_detail' && this.selectedDocType) {
        const docNames = {
          character: 'Character Certificate',
          bonafide: 'Bonafide Certificate',
          noc: 'NOC',
          recommendation_letter: 'Recommendation Letter',
          lor: 'Letter of Recommendation (LOR)',
          internship: 'Internship Certificate',
          training: 'Training Certificate',
          experience: 'Experience Certificate',
          offer_letter: 'Offer Letter',
          appointment_letter: 'Appointment Letter',
          relieving_letter: 'Relieving Letter',
          joining_letter: 'Joining Letter',
          id_card: 'Identity Card',
          fee_certificate: 'Fee Certificate',
          migration: 'Migration Certificate',
          provisional_certificate: 'Provisional Certificate',
          degree_certificate: 'Degree Certificate',
          transcript: 'Transcript',
          hall_ticket: 'Hall Ticket / Admit Card',
          synopsis_viva: 'Synopsis Viva Notice',
          thesis_viva: 'Thesis Viva Notice',
          seminar_notice: 'Seminar Notice',
          workshop_notice: 'Workshop Notice',
          meeting_notice: 'Meeting Notice',
          circular: 'Circular',
          office_order: 'Office Order',
          memorandum: 'Memorandum',
          custom_document: 'Custom Document'
        };
        const docName = docNames[this.selectedDocType] || 'Document Manager';
        breadcrumb.innerHTML = `
          <span class="breadcrumb-item" style="cursor: pointer;" onclick="app.navigateTo('templates')">Document Templates</span>
          <i class="fas fa-chevron-right" style="font-size: 0.75rem; margin: 0 0.25rem; color: var(--text-muted);"></i>
          <span class="breadcrumb-item active">${docName}</span>
        `;
      } else {
        const formattedName = viewName
          .split('_')
          .map(word => word.charAt(0).toUpperCase() + word.slice(1))
          .join(' ');
        breadcrumb.innerHTML = `
          <span class="breadcrumb-item">Vault</span>
          <i class="fas fa-chevron-right" style="font-size: 0.75rem; margin: 0 0.25rem; color: var(--text-muted);"></i>
          <span class="breadcrumb-item active">${formattedName}</span>
        `;
      }
    }

    // Render page content
    const contentArea = document.getElementById('content-area');
    if (contentArea) {
      contentArea.innerHTML = `<div class="flex align-center justify-center p-5" style="min-height: 200px;">
        <i class="fas fa-spinner fa-spin" style="font-size: 2rem; color: var(--primary);"></i>
      </div>`;
      
      try {
        const pageHtml = await UI.renderPage(viewName, this);
        contentArea.innerHTML = pageHtml;
        UI.bindPageEvents(viewName, this);
      } catch (err) {
        console.error('Error rendering page', err);
        contentArea.innerHTML = `
          <div class="panel text-center">
            <i class="fas fa-exclamation-triangle text-danger" style="font-size: 3rem; margin-bottom: 1rem;"></i>
            <h3>Failed to load content</h3>
            <p class="text-muted">${err.message}</p>
          </div>
        `;
      }
    }
  }

  // Bind Login page actions
  bindLoginEvents() {
    const form = document.getElementById('login-form');
    if (!form) return;

    form.addEventListener('submit', async (e) => {
      e.preventDefault();
      const email = document.getElementById('email').value.trim();
      const password = document.getElementById('password').value;
      const btn = form.querySelector('button[type="submit"]');

      btn.disabled = true;
      btn.innerHTML = `<i class="fas fa-spinner fa-spin"></i> Authenticating...`;

      try {
        await Auth.login(email, password);
        await VaultDB.init();
        this.showToast('Login successful! Welcome to YSAICDS Vault.', 'success');
        this.render();
      } catch (err) {
        this.showToast(err.message, 'danger');
        btn.disabled = false;
        btn.innerHTML = `Sign In &nbsp;<i class="fas fa-arrow-right"></i>`;
      }
    });

    const forgotBtn = document.getElementById('forgot-password-btn');
    if (forgotBtn) {
      forgotBtn.addEventListener('click', () => openForgotPasswordModal(UI, this));
    }

    const modal = document.getElementById('app-modal');
    const closeIcon = document.getElementById('modal-close-icon');
    if (closeIcon) closeIcon.onclick = () => UI.closeModal();
    if (modal) {
      modal.onclick = (e) => {
        if (e.target === modal) UI.closeModal();
      };
    }

    // Show/Hide password visibility toggle on login screen
    const togglePasswordBtn = document.getElementById('toggle-password-visibility');
    const passwordInput = document.getElementById('password');
    if (togglePasswordBtn && passwordInput) {
      togglePasswordBtn.addEventListener('click', () => {
        const isHidden = passwordInput.type === 'password';
        passwordInput.type = isHidden ? 'text' : 'password';
        togglePasswordBtn.setAttribute('aria-label', isHidden ? 'Hide password' : 'Show password');
        togglePasswordBtn.setAttribute('aria-pressed', isHidden ? 'true' : 'false');
        togglePasswordBtn.title = isHidden ? 'Hide password' : 'Show password';
        const icon = togglePasswordBtn.querySelector('i');
        if (icon) {
          icon.className = isHidden ? 'fas fa-eye-slash' : 'fas fa-eye';
        }
      });
    }

    // Theme toggle on login screen
    const themeBtn = document.getElementById('theme-toggle-login');
    if (themeBtn) {
      themeBtn.addEventListener('click', () => this.toggleTheme());
    }
  }

  // Bind main layout elements (sidebar navigation, profile dropdown, logout, notifications)
  bindShellEvents() {
    // Menu navigation click
    document.querySelectorAll('.menu-item').forEach(item => {
      item.addEventListener('click', () => {
        const view = item.getAttribute('data-view');
        this.navigateTo(view);
        
        // Hide sidebar on mobile/tablet after clicking
        const sidebar = document.querySelector('.sidebar');
        if (sidebar && window.innerWidth <= 992) {
          sidebar.classList.remove('active');
        }
      });
    });

    // Sidebar Mobile Toggle
    const sidebarToggle = document.getElementById('sidebar-toggle');
    if (sidebarToggle) {
      sidebarToggle.addEventListener('click', () => {
        const sidebar = document.querySelector('.sidebar');
        if (sidebar) sidebar.classList.toggle('active');
      });
    }

    // Theme toggle
    const themeToggle = document.getElementById('theme-toggle-app');
    if (themeToggle) {
      themeToggle.addEventListener('click', () => this.toggleTheme());
    }

    // Profile Dropdown
    const userBadge = document.getElementById('user-badge-action');
    if (userBadge) {
      userBadge.addEventListener('click', () => {
        const dropdown = document.getElementById('profile-dropdown');
        if (dropdown) dropdown.classList.toggle('d-none');
      });
      
      // Close dropdown if clicking outside
      document.addEventListener('click', (e) => {
        if (!userBadge.contains(e.target)) {
          const dropdown = document.getElementById('profile-dropdown');
          if (dropdown) dropdown.classList.add('d-none');
        }
      });
    }

    // About & Privacy modal triggers
    const aboutAppBtn = document.getElementById('about-app-btn');
    if (aboutAppBtn) {
      aboutAppBtn.addEventListener('click', () => {
        const dropdown = document.getElementById('profile-dropdown');
        if (dropdown) dropdown.classList.add('d-none');
        openAboutAppModal(UI);
      });
    }
    const footerAboutBtn = document.getElementById('footer-about-btn');
    if (footerAboutBtn) {
      footerAboutBtn.addEventListener('click', () => openAboutAppModal(UI));
    }

    // Change Password button
    const changePwdBtn = document.getElementById('change-password-btn');
    if (changePwdBtn) {
      changePwdBtn.addEventListener('click', () => {
        const dropdown = document.getElementById('profile-dropdown');
        if (dropdown) dropdown.classList.add('d-none');
        openChangePasswordModal(UI, this, { forced: false });
      });
    }

    // Sign out button
    const logoutBtn = document.getElementById('logout-btn');
    if (logoutBtn) {
      logoutBtn.addEventListener('click', () => Auth.logout());
    }

    // Header search
    const globalSearchInput = document.getElementById('global-search-input');
    if (globalSearchInput) {
      globalSearchInput.addEventListener('keypress', (e) => {
        if (e.key === 'Enter') {
          const query = globalSearchInput.value.trim();
          if (query) {
            this.searchQuery = query;
            this.navigateTo('global_search');
          }
        }
      });
    }
  }
}

// Instantiate and initialize global app
const app = new App();
window.app = app;
window.appController = app;

if (document.readyState === 'loading') {
  window.addEventListener('DOMContentLoaded', () => app.init());
} else {
  app.init();
}

export { app };
export default app;
