import { useEffect, useRef, useState } from 'react';
import { ArrowRight, BadgeCheck, Check, CircleAlert, X } from 'lucide-react';
import { errorMessage, money, request } from '../../api.js';
import FormField from '../../shared/components/FormField.jsx';
import { todayInputValue, validateRegistration } from '../../shared/validation.js';

const FREQUENCY_LABELS = { MONTHLY: 'Monthly', QUARTERLY: 'Quarterly', HALF_YEARLY: 'Half-yearly', YEARLY: 'Yearly' };

export default function RegistrationDialog({ product, credentials, onClose, onRegistered }) {
  const [startDate, setStartDate] = useState(todayInputValue());
  const [preview, setPreview] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [done, setDone] = useState('');
  const dialogRef = useRef(null);
  const openerRef = useRef(typeof document !== 'undefined' ? document.activeElement : null);
  const successHeadingRef = useRef(null);
  const closeRef = useRef(onClose);
  closeRef.current = onClose;

  useEffect(() => {
    let active = true;
    request(`/api/policies/registration-preview?productCode=${encodeURIComponent(product.productCode)}&startDate=${startDate}`, credentials)
      .then((data) => { if (active) { setPreview(data); setError(''); } })
      .catch((error_) => { if (active) setError(errorMessage(error_)); });
    return () => { active = false; };
  }, [product.productCode, startDate, credentials]);

  useEffect(() => {
    const dialog = dialogRef.current;
    if (dialog?.showModal) {
      dialog.showModal();
    } else {
      dialog?.setAttribute('open', '');
    }
    dialog?.focus();
    return () => {
      if (dialog?.close) dialog.close();
      const opener = openerRef.current;
      if (opener && typeof opener.focus === 'function' && opener.isConnected) opener.focus();
    };
  }, []);

  useEffect(() => {
    if (done) successHeadingRef.current?.focus();
  }, [done]);

  function handleDialogKeyDown(event) {
    if (event.key === 'Escape') {
      event.preventDefault();
      closeRef.current();
      return;
    }
    if (event.key !== 'Tab') return;
    const dialog = dialogRef.current;
    const focusable = Array.from(dialog?.querySelectorAll("button:not([disabled]), input:not([disabled]), select:not([disabled]), textarea:not([disabled]), [tabindex]:not([tabindex='-1'])") || []);
    if (!focusable.length) {
      event.preventDefault();
      dialog?.focus();
      return;
    }
    const first = focusable[0];
    const last = focusable[focusable.length - 1];
    if (event.shiftKey && (document.activeElement === first || document.activeElement === dialog)) {
      event.preventDefault();
      last.focus();
    } else if (!event.shiftKey && document.activeElement === last) {
      event.preventDefault();
      first.focus();
    }
  }

  async function submit(event) {
    event.preventDefault();
    const errors = validateRegistration({ startDate });
    setFieldErrors(errors);
    if (Object.keys(errors).length || !preview?.eligible) return;
    setBusy(true);
    setError('');
    try {
      const result = await request('/api/policies', credentials, { method: 'POST', data: { productCode: product.productCode, startDate } });
      setDone(`${result.message} Policy ${result.policyNumber} is ready.`);
      onRegistered();
    } catch (error_) { setError(errorMessage(error_)); }
    finally { setBusy(false); }
  }

  return (
    <div className="dialog-backdrop" onMouseDown={(event) => { if (event.target === event.currentTarget) closeRef.current(); }}>
      <dialog ref={dialogRef} className="dialog" tabIndex={-1} aria-modal="true" aria-labelledby="register-title" onKeyDown={handleDialogKeyDown}>
        <div className="dialog-head">
          <div><p className="eyebrow">POLICY REGISTRATION</p><h2 id="register-title">{product.policyName}</h2></div>
          <button type="button" className="icon-button" title="Close" aria-label="Close registration" onClick={onClose}><X size={19} /></button>
        </div>
        {done ? (
          <div className="success-panel"><span className="success-mark"><Check size={21} /></span><h3 ref={successHeadingRef} tabIndex={-1}>Registration complete</h3><p>{done}</p><button className="button button-primary" onClick={onClose}>Done</button></div>
        ) : (
          <form noValidate onSubmit={submit}>
            {error && <div className="inline-error" role="alert"><CircleAlert size={17} />{error}</div>}
            <div className="form-grid">
              <FormField id="registration-customer" label="Customer"><input value={preview?.customerName || 'Loading…'} readOnly /></FormField>
              <FormField id="registration-dob" label="Date of birth"><input value={preview?.dateOfBirth || ''} readOnly /></FormField>
              <FormField id="registration-phone" label="Contact"><input value={preview?.phone || ''} readOnly /></FormField>
              <FormField id="registration-type" label="Policy type"><input value={preview?.policyType || product.policyType} readOnly /></FormField>
              <FormField id="registration-term" label="Policy term"><input value={preview ? `${preview.termMonths} months` : `${product.termMonths} months`} readOnly /></FormField>
              <FormField id="registration-frequency" label="Premium frequency"><input value={FREQUENCY_LABELS[preview?.premiumFrequency || product.premiumFrequency]} readOnly /></FormField>
              <FormField id="registration-premium" label="Premium per installment"><input value={money(preview?.premiumAmount ?? product.premiumAmount)} readOnly /></FormField>
              <FormField id="registration-cover" label="Sum insured"><input value={money(preview?.sumInsured ?? product.sumInsured)} readOnly /></FormField>
              <FormField id="startDate" label="Policy start date" error={fieldErrors.startDate}>
                <input name="startDate" type="date" required min={todayInputValue()} value={startDate} onChange={(event) => { setStartDate(event.target.value); setFieldErrors({}); }} />
              </FormField>
              <FormField id="registration-maturity" label="Maturity date"><input value={preview?.maturityDate || 'Calculating…'} readOnly /></FormField>
            </div>
            {preview && <div className={`eligibility-note ${preview.eligible ? 'eligible' : 'ineligible'}`}><BadgeCheck size={17} />{preview.eligible ? `Estimated total premium: ${money(preview.totalPremiumPayable)}` : preview.eligibilityMessage}</div>}
            <div className="dialog-actions"><button type="button" className="button button-quiet" onClick={onClose}>Cancel</button><button type="submit" className="button button-primary" disabled={busy || !preview?.eligible}>{busy ? 'Registering…' : 'Confirm registration'}<ArrowRight size={16} /></button></div>
          </form>
        )}
      </dialog>
    </div>
  );
}