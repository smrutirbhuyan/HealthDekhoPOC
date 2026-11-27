import { useState } from 'react';
import { ArrowRight, CircleAlert, HeartPulse, ShieldCheck } from 'lucide-react';
import FormField from '../../shared/components/FormField.jsx';
import { todayInputValue, validateLogin, validateSignup } from '../../shared/validation.js';

function readFormValue(formData, name) {
  const value = formData.get(name);
  return typeof value === 'string' ? value : '';
}

export default function Login({ onLogin, onSignup, busy, error, onModeChange }) {
  const [mode, setMode] = useState('login');
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const signingUp = mode === 'signup';

  function clearFieldError(event) {
    const { name } = event.target;
    setFieldErrors((current) => ({ ...current, [name]: undefined }));
  }

  async function submit(event) {
    event.preventDefault();
    const formData = new FormData(event.currentTarget);
    const values = {
      email: readFormValue(formData, 'email'),
      password: readFormValue(formData, 'password'),
      fullName: readFormValue(formData, 'fullName'),
      dateOfBirth: readFormValue(formData, 'dateOfBirth'),
      phone: readFormValue(formData, 'phone'),
    };
    const errors = signingUp ? validateSignup(values) : validateLogin(values);
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;

    const auth = { email: String(values.email).trim(), password: String(values.password) };
    if (signingUp) {
      await onSignup(auth, {
        ...auth,
        fullName: String(values.fullName).trim(),
        dateOfBirth: String(values.dateOfBirth),
        phone: String(values.phone).trim(),
      });
    } else {
      await onLogin(auth);
    }
  }

  function changeMode() {
    setMode(signingUp ? 'login' : 'signup');
    setFieldErrors({});
    onModeChange();
  }

  const buttonLabels = {
    login: { idle: 'Sign in', busy: 'Signing in…' },
    signup: { idle: 'Create account', busy: 'Creating account…' },
  };
  const buttonLabel = buttonLabels[mode][busy ? 'busy' : 'idle'];

  return (
    <main className="login-shell">
      <section className="login-aside">
        <div className="brand-lockup"><span className="brand-mark"><HeartPulse size={22} /></span><span>HealthDekho</span></div>
        <div className="login-message">
          <p className="eyebrow">INSURANCE, IN GOOD ORDER</p>
          <h1>Cover that keeps up with life.</h1>
          <p>One clear place for your policies, premiums and next steps.</p>
        </div>
        <div className="login-assurance"><ShieldCheck size={18} /><span>Your account is protected with secure sign-in.</span></div>
      </section>
      <section className="login-panel">
        <form className="login-form" noValidate onSubmit={submit}>
          <div className="mobile-brand brand-lockup"><span className="brand-mark"><HeartPulse size={22} /></span><span>HealthDekho</span></div>
          <p className="eyebrow">{signingUp ? 'CUSTOMER ACCOUNT' : 'CUSTOMER AND OPERATOR ACCESS'}</p>
          <h2>{signingUp ? 'Create your account' : 'Welcome back'}</h2>
          <p className="muted">{signingUp ? 'Set up your profile to explore your insurance options.' : 'Sign in to continue to your insurance desk.'}</p>
          {error && <div className="inline-error" role="alert"><CircleAlert size={17} />{error}</div>}
          {signingUp && <FormField id="fullName" label="Full name" error={fieldErrors.fullName}>
            <input name="fullName" autoComplete="name" maxLength="120" onChange={clearFieldError} placeholder="Your full name" />
          </FormField>}
          <FormField id="email" label="Email address" error={fieldErrors.email}>
            <input name="email" type="email" autoComplete="username" required value={email} onChange={(event) => { setEmail(event.target.value); clearFieldError(event); }} placeholder="name@example.com" />
          </FormField>
          {signingUp && <>
            <FormField id="dateOfBirth" label="Date of birth" error={fieldErrors.dateOfBirth}>
              <input name="dateOfBirth" type="date" autoComplete="bday" max={todayInputValue()} onChange={clearFieldError} />
            </FormField>
            <FormField id="phone" label="Phone number" error={fieldErrors.phone}>
              <input name="phone" type="tel" autoComplete="tel" maxLength="20" onChange={clearFieldError} placeholder="Your contact number" />
            </FormField>
          </>}
          <FormField id="password" label="Password" error={fieldErrors.password}>
            <input name="password" type="password" autoComplete={signingUp ? 'new-password' : 'current-password'} minLength={signingUp ? 8 : undefined} maxLength={signingUp ? 72 : undefined} required value={password} onChange={(event) => { setPassword(event.target.value); clearFieldError(event); }} placeholder={signingUp ? 'At least 8 characters' : 'Enter your password'} />
          </FormField>
          <button type="submit" className="button button-primary button-wide" disabled={busy}>{buttonLabel}<ArrowRight size={17} /></button>
          <p className="login-switch">{signingUp ? 'Already have an account?' : 'New to HealthDekho?'} <button type="button" className="text-button" onClick={changeMode}>{signingUp ? 'Sign in' : 'Create account'}</button></p>
          {!signingUp && <p className="login-footnote"><ShieldCheck size={15} />Credentials are used only for this session.</p>}
        </form>
      </section>
    </main>
  );
}