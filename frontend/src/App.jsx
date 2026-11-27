import { useEffect, useMemo, useState } from 'react';
import {
  CircleAlert, CreditCard, HeartPulse, LayoutDashboard, LogOut, Search, ShieldCheck, Sparkles, X,
} from 'lucide-react';
import { clearAuthToken, errorMessage, request, saveAuthToken } from './api.js';
import Login from './features/auth/Login.jsx';
import Overview from './features/dashboard/Overview.jsx';
import Payments from './features/payments/Payments.jsx';
import PolicySearch from './features/search/PolicySearch.jsx';
import Recommendations from './features/recommendations/Recommendations.jsx';
import RegistrationDialog from './features/policies/RegistrationDialog.jsx';

const NAV_ITEMS = [
  { id: 'overview', label: 'My dashboard', icon: LayoutDashboard, customerOnly: true },
  { id: 'recommend', label: 'Recommendations', icon: Sparkles, customerOnly: true },
  { id: 'payments', label: 'Premium payments', icon: CreditCard },
  { id: 'search', label: 'Policy search', icon: Search },
];

export default function App() {
  const [profile, setProfile] = useState(null);
  const [policies, setPolicies] = useState([]);
  const [products, setProducts] = useState([]);
  const [tab, setTab] = useState('overview');
  const [restoring, setRestoring] = useState(true);
  const [authBusy, setAuthBusy] = useState(false);
  const [authError, setAuthError] = useState('');
  const [pageError, setPageError] = useState('');
  const [dialogProduct, setDialogProduct] = useState(null);
  const [sidebarOpen, setSidebarOpen] = useState(true);
  const [paymentPolicy, setPaymentPolicy] = useState(null);
  const [busy, setBusy] = useState(false);
  const isOperator = profile?.roles?.includes('OPERATOR');
  const navItems = useMemo(() => NAV_ITEMS.filter((item) => !item.customerOnly || !isOperator), [isOperator]);

  async function loadCustomerData(currentProfile) {
    if (currentProfile.roles?.includes('OPERATOR')) {
      setPolicies([]);
      setProducts([]);
      return;
    }
    const [myPolicies, availableProducts] = await Promise.all([
      request('/api/policies/mine', null),
      request('/api/products/available', null),
    ]);
    setPolicies(myPolicies);
    setProducts(availableProducts);
  }

  async function completeAuthentication(currentProfile) {
    setSidebarOpen(true);
    setProfile(currentProfile);
    setTab(currentProfile.roles?.includes('OPERATOR') ? 'search' : 'overview');
    try { await loadCustomerData(currentProfile); }
    catch (error_) { setPageError(errorMessage(error_)); }
  }

  async function signIn(auth) {
    setAuthBusy(true);
    setAuthError('');
    try {
      const currentProfile = await request('/api/auth/login', null, { method: 'POST', data: auth });
      saveAuthToken(currentProfile.token);
      await completeAuthentication(currentProfile);
    } catch (error_) { setAuthError(errorMessage(error_)); }
    finally { setAuthBusy(false); }
  }

  async function signUp(auth, registration) {
    setAuthBusy(true);
    setAuthError('');
    try {
      await request('/api/auth/signup', null, { method: 'POST', data: registration });
      const currentProfile = await request('/api/auth/login', null, { method: 'POST', data: auth });
      saveAuthToken(currentProfile.token);
      await completeAuthentication(currentProfile);
    } catch (error_) { setAuthError(errorMessage(error_)); }
    finally { setAuthBusy(false); }
  }

  useEffect(() => {
    let active = true;
    async function restoreSession() {
      try {
        const currentProfile = await request('/api/auth/me', null);
        if (active) await completeAuthentication(currentProfile);
      } catch (error_) {
        if (active) {
          if (error_?.response?.status !== 401) setAuthError(errorMessage(error_));
        }
      } finally {
        if (active) setRestoring(false);
      }
    }
    restoreSession();
    return () => { active = false; };
  }, []);

  useEffect(() => {
    function handleAuthExpired() {
      const storageFailed = signOut();
      if (!storageFailed) setAuthError('Your sign-in has expired. Please sign in again.');
    }
    window.addEventListener('healthdekho:auth-expired', handleAuthExpired);
    return () => window.removeEventListener('healthdekho:auth-expired', handleAuthExpired);
  }, []);

  async function refreshData() {
    if (isOperator) return;
    setBusy(true);
    try { await loadCustomerData(profile); }
    catch (error_) { setPageError(errorMessage(error_)); }
    finally { setBusy(false); }
  }

  function openPayments(policy) {
    setPaymentPolicy(policy);
    setTab('payments');
  }

  function updatePolicy(updated) {
    setPolicies((current) => current.map((policy) => policy.policyNumber === updated.policyNumber ? updated : policy));
  }

  function signOut() {
    let storageFailed = false;
    try { clearAuthToken(); }
    catch { storageFailed = true; }
    setProfile(null);
    setPolicies([]);
    setProducts([]);
    setDialogProduct(null);
    setPaymentPolicy(null);
    setSidebarOpen(true);
    setRestoring(false);
    setAuthError(storageFailed
      ? 'Could not clear the saved sign-in token. Close this tab before leaving this device.'
      : '');
    return storageFailed;
  }

  if (restoring) {
    return <main className="startup-state" aria-live="polite"><span className="spinner" />Restoring your account…</main>;
  }

  if (!profile) {
    return <Login onLogin={signIn} onSignup={signUp} onModeChange={() => setAuthError('')} busy={authBusy} error={authError} />;
  }

  const activeNav = navItems.find((item) => item.id === tab);
  const ActiveIcon = activeNav?.icon || LayoutDashboard;

  return (
    <div className={`app-shell ${sidebarOpen ? "" : "sidebar-closed"}`}>
      <a className="skip-link" href="#workspace-main">Skip to main content</a>
      <aside className="sidebar" id="workspace-sidebar">
        <div className="brand-lockup"><span className="brand-mark"><HeartPulse size={21} /></span><span>HealthDekho</span></div>
        <div className="workspace-label">INSURANCE DESK</div>
        <nav className="primary-nav" aria-label="Primary navigation">
          {navItems.map(({ id, label, icon: Icon }) => (
            <button key={id} type="button" className={`nav-item ${tab === id ? 'nav-active' : ''}`} aria-current={tab === id ? 'page' : undefined} title={label} onClick={() => { setTab(id); setPageError(''); }}>
              <Icon size={18} /><span>{label}</span>
              {id === 'payments' && policies.some((policy) => Number(policy.remainingPremium) > 0) && <span className="nav-dot" />}
            </button>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="account-card">
            <span className="avatar">{profile.fullName.split(' ').map((part) => part[0]).join('').slice(0, 2).toUpperCase()}</span>
            <div><strong>{profile.fullName}</strong><span>{isOperator ? 'Operator' : 'Customer'}</span></div>
            <button className="icon-button sidebar-logout" title="Sign out" aria-label="Sign out" onClick={signOut}><LogOut size={17} /></button>
          </div>
          <p className="sidebar-version">HEALTHDEKHO | SECURE ACCOUNT</p>
        </div>
      </aside>

      <main className="main-area" id="workspace-main" tabIndex="-1">
        <header className="topbar">
          <div className="topbar-left">
            <button type="button" className={`icon-button sidebar-toggle ${sidebarOpen ? 'sidebar-toggle-open' : ''}`} aria-label={sidebarOpen ? 'Close sidebar' : 'Open sidebar'} aria-expanded={sidebarOpen} aria-controls="workspace-sidebar" onClick={() => setSidebarOpen((open) => !open)}>
              <span className="hamburger-icon" aria-hidden="true"><span /><span /><span /></span>
            </button>
            <div className="breadcrumb"><span>Workspace</span><span className="breadcrumb-divider">/</span><strong>{activeNav?.label || 'Insurance desk'}</strong></div>
          </div>
          <div className="topbar-actions"><span className="secure-label"><ShieldCheck size={15} />Secure session</span><span className="topbar-avatar">{profile.fullName.split(' ').map((part) => part[0]).join('').slice(0, 2).toUpperCase()}</span></div>
        </header>
        {pageError && <div className="inline-error page-alert" role="alert"><CircleAlert size={17} />{pageError}<button className="icon-button" onClick={() => setPageError('')} aria-label="Dismiss alert"><X size={15} /></button></div>}
        {tab === 'overview' && <Overview policies={policies} products={products} profile={profile} onRegister={setDialogProduct} onPay={openPayments} onExplore={() => document.querySelector('.product-section')?.scrollIntoView({ behavior: typeof window.matchMedia === 'function' && window.matchMedia('(prefers-reduced-motion: reduce)').matches ? 'auto' : 'smooth' })} />}
        {tab === 'recommend' && <Recommendations credentials={null} profile={profile} onRegister={setDialogProduct} />}
        {tab === 'payments' && <Payments credentials={null} policies={policies} initialPolicy={paymentPolicy} onPolicyRefresh={updatePolicy} />}
        {tab === 'search' && <PolicySearch credentials={null} onPay={openPayments} />}
        <footer className="app-footer"><span><ActiveIcon size={14} />{activeNav?.label || 'Insurance desk'}</span><span>Need help? Contact your insurance administrator.</span></footer>
      </main>
      {dialogProduct && <RegistrationDialog product={dialogProduct} credentials={null} onClose={() => setDialogProduct(null)} onRegistered={refreshData} />}
      {busy && <output className="sync-indicator"><span className="spinner" />Updating account…</output>}
    </div>
  );
}