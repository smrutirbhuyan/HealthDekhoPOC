import { useEffect, useState } from 'react';
import { Check, CircleAlert, FileCheck2, Search, X } from 'lucide-react';
import { displayDate, errorMessage, money, request } from '../../api.js';
import FormField from '../../shared/components/FormField.jsx';
import Status from '../../shared/components/Status.jsx';
import { todayInputValue } from '../../shared/validation.js';

export default function Claims({ profile, policies }) {
  const isOperator = profile.roles?.includes('OPERATOR');
  const [claims, setClaims] = useState([]);
  const [policyNumber, setPolicyNumber] = useState(policies[0]?.policyNumber || '');
  const [claimDate, setClaimDate] = useState(todayInputValue());
  const [claimAmount, setClaimAmount] = useState('');
  const [description, setDescription] = useState('');
  const [documentsAttached, setDocumentsAttached] = useState(false);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [message, setMessage] = useState('');

  async function loadClaims() {
    setBusy(true);
    setError('');
    try {
      setClaims(await request('/api/claims'));
    } catch (error_) {
      setError(errorMessage(error_));
    } finally {
      setBusy(false);
    }
  }

  useEffect(() => { void loadClaims(); }, []);

  async function submit(event) {
    event.preventDefault();
    setBusy(true);
    setError('');
    setMessage('');
    try {
      const created = await request('/api/claims', null, {
        method: 'POST',
        data: {
          policyNumber,
          claimDate,
          claimAmount: Number(claimAmount),
          claimDescription: description,
          documentsAttached,
        },
      });
      setMessage(`Claim ${created.claimNumber} submitted.`);
      setClaimAmount('');
      setDescription('');
      setDocumentsAttached(false);
      await loadClaims();
    } catch (error_) {
      setError(errorMessage(error_));
    } finally {
      setBusy(false);
    }
  }

  async function review(claim, decision) {
    setBusy(true);
    setError('');
    setMessage('');
    try {
      await request(`/api/claims/${encodeURIComponent(claim.claimNumber)}/review`, null, {
        method: 'PUT',
        data: {
          documentStatus: decision === 'REJECT' ? 'REJECTED' : 'VERIFIED',
          decision,
          decisionReason: decision === 'REJECT' ? 'Rejected during operator review.' : undefined,
        },
      });
      setMessage(`Claim ${claim.claimNumber} updated.`);
      await loadClaims();
    } catch (error_) {
      setError(errorMessage(error_));
    } finally {
      setBusy(false);
    }
  }

  return (
    <div className="page-content">
      <section className="page-intro">
        <p className="eyebrow">CLAIMS MANAGEMENT</p>
        <h1>Insurance claims.</h1>
        <p className="muted">Track submitted claims, policy validity, premium compliance and document review.</p>
      </section>

      {!isOperator && (
        <section className="section-block">
          <div className="section-heading"><div><p className="eyebrow">NEW CLAIM</p><h2>Submit a claim</h2></div></div>
          {policies.length ? (
            <form className="search-panel" noValidate onSubmit={submit}>
              <FormField id="claim-policy" label="Policy">
                <select required value={policyNumber} onChange={(event) => setPolicyNumber(event.target.value)}>
                  <option value="">Select a policy</option>
                  {policies.map((policy) => <option key={policy.policyNumber} value={policy.policyNumber}>{policy.policyNumber} · {policy.policyName}</option>)}
                </select>
              </FormField>
              <FormField id="claim-date" label="Claim date">
                <input type="date" required max={todayInputValue()} value={claimDate} onChange={(event) => setClaimDate(event.target.value)} />
              </FormField>
              <FormField id="claim-amount" label="Claim amount">
                <input type="number" required min="0.01" step="0.01" value={claimAmount} onChange={(event) => setClaimAmount(event.target.value)} placeholder="0.00" />
              </FormField>
              <FormField id="claim-description" label="Description">
                <textarea required maxLength="4000" rows={3} value={description} onChange={(event) => setDescription(event.target.value)} placeholder="Describe the event and expenses" />
              </FormField>
              <label className="claim-document-toggle">
                <input type="checkbox" checked={documentsAttached} onChange={(event) => setDocumentsAttached(event.target.checked)} />
                Supporting documents are available for review
              </label>
              <button type="submit" className="button button-primary" disabled={busy || !policyNumber}>Submit claim</button>
            </form>
          ) : <div className="empty-state compact"><FileCheck2 size={22} /><strong>No policy available</strong><span>You need a registered policy before you can submit a claim.</span></div>}
        </section>
      )}

      {error && <div className="inline-error page-alert" role="alert"><CircleAlert size={17} />{error}</div>}
      {message && <output className="inline-success page-alert"><Check size={17} />{message}</output>}

      <section className="section-block">
        <div className="section-heading">
          <div><p className="eyebrow">{isOperator ? 'ALL CUSTOMER CLAIMS' : 'YOUR CLAIMS'}</p><h2>Claim history</h2></div>
          <button type="button" className="button button-quiet" onClick={() => void loadClaims()} disabled={busy}><Search size={15} />Refresh</button>
        </div>
        {claims.length ? (
          <div className="table-wrap">
            <table><thead><tr><th>Claim</th>{isOperator && <th>Customer</th>}<th>Policy</th><th>Date</th><th>Amount</th><th>Documents</th><th>Premium check</th><th>Status</th><th>Decision</th>{isOperator && <th>Review</th>}</tr></thead>
              <tbody>{claims.map((claim) => (
                <tr key={claim.claimNumber}>
                  <td><strong>{claim.claimNumber}</strong><span className="table-sub">{claim.claimDescription}</span></td>
                  {isOperator && <td>{claim.customerName}</td>}
                  <td>{claim.policyNumber}</td>
                  <td>{displayDate(claim.claimDate)}</td>
                  <td>{money(claim.claimAmount)}</td>
                  <td><Status value={claim.documentStatus} /></td>
                  <td><Status value={claim.premiumComplianceStatus} /></td>
                  <td><Status value={claim.claimStatus} /></td>
                  <td>{claim.decisionReason || claim.aiAssessmentSummary || 'Awaiting review'}</td>
                  {isOperator && <td>
                    {['APPROVED', 'REJECTED'].includes(claim.claimStatus) ? 'Final' : (
                      <div className="claim-review-actions">
                        <button className="icon-button" title="Verify documents and approve if eligible" aria-label={`Approve ${claim.claimNumber}`} onClick={() => void review(claim, 'APPROVE')} disabled={busy}><Check size={16} /></button>
                        <button className="icon-button" title="Reject claim" aria-label={`Reject ${claim.claimNumber}`} onClick={() => void review(claim, 'REJECT')} disabled={busy}><X size={16} /></button>
                      </div>
                    )}
                  </td>}
                </tr>
              ))}</tbody>
            </table>
          </div>
        ) : <div className="empty-state compact"><FileCheck2 size={22} /><strong>No claims yet</strong><span>Submitted claims and review decisions will appear here.</span></div>}
      </section>
    </div>
  );
}
