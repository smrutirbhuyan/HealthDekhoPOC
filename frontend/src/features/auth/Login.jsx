import { useState } from 'react';
import { ArrowRight, CircleAlert, HeartPulse, ShieldCheck } from 'lucide-react';
import FormField from '../../shared/components/FormField.jsx';
import { validateLogin } from '../../shared/validation.js';

function readFormValue(formData, name) {
  const value = formData.get(name);
  return typeof value === 'string' ? value : '';
}

export default function Login({ onLogin, busy, error }) {
  const [email, setEmail] = useState('');
  const [password, setPassword] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});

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
    };
    const errors = validateLogin(values);
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;

    const auth = { email: String(values.email).trim(), password: String(values.password) };
    await onLogin(auth);
  }

  const buttonLabel = busy ? 'Signing in…' : 'Sign in';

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
          <p className="eyebrow">CUSTOMER AND OPERATOR ACCESS</p>
          <h2>Welcome back</h2>
          <p className="muted">Sign in to continue to your insurance desk.</p>
          {error && <div className="inline-error" role="alert"><CircleAlert size={17} />{error}</div>}
          <FormField id="email" label="Email address" error={fieldErrors.email}>
            <input name="email" type="email" autoComplete="username" required value={email} onChange={(event) => { setEmail(event.target.value); clearFieldError(event); }} placeholder="name@example.com" />
          </FormField>
          <FormField id="password" label="Password" error={fieldErrors.password}>
            <input name="password" type="password" autoComplete="current-password" required value={password} onChange={(event) => { setPassword(event.target.value); clearFieldError(event); }} placeholder="Enter your password" />
          </FormField>
          <button type="submit" className="button button-primary button-wide" disabled={busy}>{buttonLabel}<ArrowRight size={17} /></button>
          <p className="login-footnote"><ShieldCheck size={15} />Use the password configured for your account.</p>
        </form>
      </section>
    </main>
  );
}