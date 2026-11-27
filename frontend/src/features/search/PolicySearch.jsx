import { useState } from 'react';
import { ArrowDownLeft, ArrowRight, CircleAlert, CreditCard, Search } from 'lucide-react';
import { displayDate, errorMessage, money, request } from '../../api.js';
import FormField from '../../shared/components/FormField.jsx';
import Status from '../../shared/components/Status.jsx';
import { validatePolicySearch } from '../../shared/validation.js';

export default function PolicySearch({ credentials, onPay }) {
  const [policyNumber, setPolicyNumber] = useState('');
  const [customerName, setCustomerName] = useState('');
  const [dateOfBirth, setDateOfBirth] = useState('');
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});

  async function submit(event, pageNumber = 0) {
    event?.preventDefault();
    const criteria = { policyNumber, customerName, dateOfBirth };
    const errors = validatePolicySearch(criteria);
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;

    setBusy(true);
    setError('');
    setPage(pageNumber);
    const query = new URLSearchParams({ page: String(pageNumber), size: '10' });
    if (policyNumber.trim()) query.set('policyNumber', policyNumber.trim());
    if (customerName.trim()) query.set('customerName', customerName.trim());
    if (dateOfBirth) query.set('dateOfBirth', dateOfBirth);
    try { setResult(await request(`/api/policies/search?${query}`, credentials)); }
    catch (error_) { setError(errorMessage(error_)); setResult(null); }
    finally { setBusy(false); }
  }

  return (
    <div className="page-content">
      <section className="page-intro"><p className="eyebrow">POLICY DIRECTORY</p><h1>Search policies.</h1><p className="muted">Find records by policy number, customer name, or policy number and date of birth.</p></section>
      <form className="search-panel" noValidate onSubmit={submit}>
        <FormField id="search-policy-number" label="Policy identifier" error={fieldErrors.policyNumber}><input value={policyNumber} onChange={(event) => setPolicyNumber(event.target.value)} placeholder="HDP-0000000001" /></FormField>
        <FormField id="search-customer-name" label="Customer name" error={fieldErrors.customerName}><input value={customerName} onChange={(event) => setCustomerName(event.target.value)} placeholder="Search by name" /></FormField>
        <FormField id="search-date-of-birth" label="Date of birth" error={fieldErrors.dateOfBirth}><input type="date" value={dateOfBirth} onChange={(event) => setDateOfBirth(event.target.value)} /></FormField>
        <button type="submit" className="button button-primary" disabled={busy}><Search size={16} />{busy ? 'Searching…' : 'Search policies'}</button>
        {fieldErrors.criteria && <p className="field-error search-error" role="alert">{fieldErrors.criteria}</p>}
      </form>
      {error && <div className="inline-error page-alert" role="alert"><CircleAlert size={17} />{error}</div>}
      {result && <section className="section-block search-results">
        <div className="section-heading"><div><p className="eyebrow">SEARCH RESULTS</p><h2>{result.totalElements} {result.totalElements === 1 ? 'policy' : 'policies'} found</h2></div><span className="count-label">Page {result.page + 1} of {Math.max(result.totalPages, 1)}</span></div>
        {result.content.length ? <>
          <div className="table-wrap"><table><thead><tr><th>Policy</th><th>Customer</th><th>Product</th><th>Dates</th><th>Total premium</th><th>Paid</th><th>Remaining</th><th>Status</th><th>Manage</th></tr></thead><tbody>{result.content.map((policy) => (
            <tr key={policy.policyNumber}><td><strong>{policy.policyNumber}</strong><span className="table-sub">{policy.policyType}</span></td><td>{policy.customerName}<span className="table-sub">DOB {displayDate(policy.dateOfBirth)}</span></td><td>{policy.policyName}<span className="table-sub">{Math.round(policy.termMonths / 12)} years</span></td><td>{displayDate(policy.startDate)}<span className="table-sub">to {displayDate(policy.maturityDate)}</span></td><td>{money(policy.totalPremiumPayable)}</td><td>{money(policy.totalPremiumPaid)}</td><td>{money(policy.remainingPremium)}</td><td><Status value={policy.status} /></td><td><button className="icon-button" title="Manage payments" aria-label={`Manage payments for ${policy.policyNumber}`} onClick={() => onPay(policy)}><CreditCard size={16} /></button></td></tr>
          ))}</tbody></table></div>
          <div className="pagination"><button className="button button-quiet" disabled={page === 0 || busy} onClick={() => submit(null, page - 1)}><ArrowDownLeft size={15} />Previous</button><span>{result.totalElements} records</span><button className="button button-quiet" disabled={page + 1 >= result.totalPages || busy} onClick={() => submit(null, page + 1)}>Next<ArrowRight size={15} /></button></div>
        </> : <div className="empty-state"><Search size={22} /><strong>No matching policies</strong><span>Check the details and try another search.</span></div>}
      </section>}
    </div>
  );
}