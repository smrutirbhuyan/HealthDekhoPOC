import { useEffect, useState } from 'react';
import { ArrowRight, Check, CircleAlert, Search } from 'lucide-react';
import { displayDate, errorMessage, money, request } from '../../api.js';
import FormField from '../../shared/components/FormField.jsx';
import Status from '../../shared/components/Status.jsx';
import Pagination, { usePagination } from '../../shared/components/Pagination.jsx';
import { validatePayment } from '../../shared/validation.js';

export default function Payments({ credentials, policies, initialPolicy, onPolicyRefresh }) {
  const [policyNumber, setPolicyNumber] = useState(initialPolicy?.policyNumber || policies[0]?.policyNumber || '');
  const [policy, setPolicy] = useState(initialPolicy || null);
  const [installments, setInstallments] = useState([]);
  const [selected, setSelected] = useState([]);
  const [amount, setAmount] = useState('');
  const [method, setMethod] = useState('UPI');
  const [reason, setReason] = useState('');
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [message, setMessage] = useState('');
  const [paymentReset, setPaymentReset] = useState(0);

  async function load(number = policyNumber) {
    if (!number) return;
    setBusy(true);
    setError('');
    try {
      const [policyData, rows] = await Promise.all([
        request(`/api/policies/${encodeURIComponent(number)}`, credentials),
        request(`/api/policies/${encodeURIComponent(number)}/installments`, credentials),
      ]);
      setPolicy(policyData);
      setInstallments(rows);
      setSelected([]);
      setPaymentReset((current) => current + 1);
      onPolicyRefresh(policyData);
    } catch (error_) {
      setError(errorMessage(error_));
      setPolicy(null);
      setInstallments([]);
    } finally { setBusy(false); }
  }

  useEffect(() => { if (policyNumber) void load(policyNumber); }, []);

  const paymentHistory = installments.flatMap((row) => (row.paymentHistory || []).map((payment) => ({ ...payment, installmentNumber: row.installmentNumber, installmentId: row.installmentId })));
  const installmentPagination = usePagination(installments, paymentReset);
  const historyPagination = usePagination(paymentHistory, paymentReset);

  const selectedRows = installments.filter((row) => selected.includes(row.installmentId));
  
  const today = new Date();
  today.setHours(0, 0, 0, 0);
  
  const calculateAmounts = () => {
    let totalDue = 0;
    let totalOverdue = 0;
    
    selectedRows.forEach((row) => {
      const gracePeriodEndDate = new Date(row.gracePeriodEndDate);
      gracePeriodEndDate.setHours(0, 0, 0, 0);
      
      const remaining = Number(row.remainingAmount || 0);
      const penalty = Number(row.penaltyAmount || 0);
      
      if (today > gracePeriodEndDate) {
        totalOverdue += penalty > 0 ? penalty : 0;
        totalDue += remaining;
      } else {
        totalDue += remaining;
      }
    });
    
    return { totalDue, totalOverdue };
  };
  
  const { totalDue, totalOverdue } = calculateAmounts();
  const selectedDue = totalDue;
  const selectedOverdue = totalOverdue;

  function findPolicy(event) {
    event.preventDefault();
    if (!policyNumber.trim()) {
      setFieldErrors((current) => ({ ...current, policyNumber: 'Enter a policy identifier.' }));
      return;
    }
    setFieldErrors((current) => ({ ...current, policyNumber: undefined }));
    void load(policyNumber.trim());
  }

  async function pay(event) {
    event.preventDefault();
    const errors = validatePayment({ amount, installmentIds: selected, remainingAmount: selectedDue + selectedOverdue });
    
    if (selectedOverdue > 0 && !reason.trim()) {
      errors.reason = 'Please provide a reason for the late payment.';
    }
    
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;
    setBusy(true);
    setError('');
    setMessage('');
    try {
      const result = await request(`/api/policies/${encodeURIComponent(policyNumber)}/payments`, credentials, {
        method: 'POST',
        data: { amount: Number(amount), installmentIds: selected, paymentMethod: method },
      });
      setMessage(`Payment of ${money(result.paymentAmount)} recorded. Reference ${result.transactions[0]?.transactionReference || 'created'}.`);
      setAmount('');
      setReason('');
      setFieldErrors({});
      await load(policyNumber);
    } catch (error_) { setError(errorMessage(error_)); }
    finally { setBusy(false); }
  }

  return (
    <div className="page-content">
      <section className="page-intro"><p className="eyebrow">PREMIUM MANAGEMENT</p><h1>Payments and schedule.</h1><p className="muted">Review installment due dates, grace periods and payment history.</p></section>
      <form className="policy-lookup" noValidate onSubmit={findPolicy}>
        <FormField id="payment-policy-number" label="Policy identifier" error={fieldErrors.policyNumber}><input value={policyNumber} onChange={(event) => { setPolicyNumber(event.target.value); setFieldErrors((current) => ({ ...current, policyNumber: undefined })); }} placeholder="HDP-0000000001" required /></FormField>
        <button type="submit" className="button button-dark" disabled={busy}><Search size={16} />Find policy</button>
        {policies.length > 0 && <select aria-label="Choose one of your policies" value={policies.some((item) => item.policyNumber === policyNumber) ? policyNumber : ''} onChange={(event) => { setPolicyNumber(event.target.value); void load(event.target.value); }}><option value="">Choose your policy</option>{policies.map((item) => <option key={item.policyNumber} value={item.policyNumber}>{item.policyNumber}</option>)}</select>}
      </form>
      {error && <div className="inline-error page-alert" role="alert"><CircleAlert size={17} />{error}</div>}
      {message && <output className="inline-success page-alert"><Check size={17} />{message}</output>}
      {policy && <>
        <section className="payment-summary"><div><p className="eyebrow">POLICY SUMMARY</p><h2>{policy.policyName}</h2><span className="table-sub">{policy.policyNumber} · {policy.policyType} · {Math.round(policy.termMonths / 12)} years</span></div><div><span>Total premium</span><strong>{money(policy.totalPremiumPayable)}</strong></div><div><span>Paid so far</span><strong>{money(policy.totalPremiumPaid)}</strong></div><div><span>Remaining</span><strong>{money(policy.remainingPremium)}</strong></div></section>
        <section className="section-block">
          <div className="section-heading"><div><p className="eyebrow">INSTALLMENTS</p><h2>Payment schedule</h2></div><span className="count-label">{installments.length} installments</span></div>
          <div className="table-wrap"><table><thead><tr><th>Select</th><th>No.</th><th>Scheduled</th><th>Paid</th><th>Remaining</th><th>Due date</th><th>Grace ends</th><th>Status</th></tr></thead><tbody>{installmentPagination.pagedItems.map((row) => {
            const gracePeriodEndDate = new Date(row.gracePeriodEndDate);
            gracePeriodEndDate.setHours(0, 0, 0, 0);
            const isOverdue = new Date() > gracePeriodEndDate && row.paymentStatus !== 'PAID';
            return (
              <tr key={row.installmentId} style={isOverdue ? { backgroundColor: '#ffe6e6' } : {}}>
                <td><input aria-label={`Select installment ${row.installmentNumber}`} type="checkbox" disabled={row.paymentStatus === 'PAID'} checked={selected.includes(row.installmentId)} onChange={(event) => { setSelected(event.target.checked ? [...selected, row.installmentId] : selected.filter((id) => id !== row.installmentId)); setFieldErrors((current) => ({ ...current, installmentIds: undefined })); }} /></td>
                <td>#{row.installmentNumber}</td>
                <td>{money(row.scheduledAmount)}</td>
                <td>{money(row.paidAmount)}</td>
                <td><strong style={isOverdue ? { color: '#dc3545' } : {}}>{money(row.remainingAmount)}</strong></td>
                <td>{displayDate(row.dueDate)}</td>
                <td>{displayDate(row.gracePeriodEndDate)}</td>
                <td><Status value={row.paymentStatus} /> {isOverdue && <span style={{ marginLeft: '0.5rem', color: '#dc3545', fontWeight: 'bold' }}>⚠️ OVERDUE</span>}</td>
              </tr>
            );
          })}</tbody></table></div>
          <Pagination totalCount={installments.length} page={installmentPagination.page} onPageChange={installmentPagination.setPage} />
          {fieldErrors.installmentIds && <p className="field-error selection-error" role="alert">{fieldErrors.installmentIds}</p>}
          {!selected.length && !fieldErrors.installmentIds && <p className="selection-help">Select at least one installment to record a payment.</p>}
        </section>
        <section className="payment-form-section">
          <div><p className="eyebrow">MAKE A PAYMENT</p><h2>Settle selected installments</h2><p className="muted">Payments are allocated to the earliest due selected installment first.</p></div>
          <form className="payment-form" noValidate onSubmit={pay}>
            {selectedOverdue > 0 && (
              <div className="payment-breakdown" style={{
                marginBottom: '1rem',
                padding: '1rem',
                backgroundColor: '#fff3cd',
                border: '1px solid #ffc107',
                borderRadius: '4px'
              }}>
                <p style={{ fontSize: '0.875rem', color: '#856404', margin: '0 0 0.5rem 0' }}>⚠️ Overdue Payment Detected</p>
                <div style={{ display: 'grid', gridTemplateColumns: '1fr 1fr', gap: '1rem', fontSize: '0.875rem', marginBottom: '0.75rem' }}>
                  <div>
                    <span style={{ color: '#666' }}>Regular Due:</span>
                    <strong style={{ display: 'block', color: '#333' }}>{money(selectedDue - selectedOverdue)}</strong>
                  </div>
                  <div>
                    <span style={{ color: '#856404' }}>Overdue Penalty:</span>
                    <strong style={{ display: 'block', color: '#dc3545' }}>{money(selectedOverdue)}</strong>
                  </div>
                </div>
                <div style={{ paddingTop: '0.75rem', borderTop: '1px solid #ffc107', display: 'flex', justifyContent: 'space-between', alignItems: 'center' }}>
                  <div>
                    <span style={{ color: '#856404' }}>Total to Pay:</span>
                    <strong style={{ display: 'block', color: '#dc3545', fontSize: '1.1rem' }}>{money(selectedDue + selectedOverdue)}</strong>
                  </div>
                  <button
                    type="button"
                    onClick={() => { setAmount(String(selectedDue + selectedOverdue)); setFieldErrors((current) => ({ ...current, amount: undefined })); }}
                    style={{
                      padding: '0.5rem 1rem',
                      backgroundColor: '#ffc107',
                      border: 'none',
                      borderRadius: '4px',
                      cursor: 'pointer',
                      fontWeight: 'bold',
                      color: '#333'
                    }}
                  >
                    Pay Full Amount
                  </button>
                </div>
              </div>
            )}
            <FormField id="payment-amount" label="Amount" error={fieldErrors.amount}><input type="number" step="0.01" min="0.01" max={selectedDue + selectedOverdue || undefined} value={amount} onChange={(event) => { setAmount(event.target.value); setFieldErrors((current) => ({ ...current, amount: undefined })); }} placeholder="0.00" required /></FormField>
            <FormField id="payment-method" label="Payment method"><select value={method} onChange={(event) => setMethod(event.target.value)}><option>UPI</option><option>NET_BANKING</option><option>CARD</option><option>CASH</option><option>OTHER</option></select></FormField>
            {selectedOverdue > 0 && (
              <FormField id="payment-reason" label="Reason for late payment" error={fieldErrors.reason}>
                <textarea
                  id="payment-reason"
                  value={reason}
                  onChange={(event) => { setReason(event.target.value); setFieldErrors((current) => ({ ...current, reason: undefined })); }}
                  placeholder="Provide reason for delayed payment (e.g., temporary financial difficulty, processing delay)"
                  rows={3}
                  style={{ width: '100%', padding: '0.5rem', borderRadius: '4px', border: '1px solid #ccc', fontFamily: 'inherit' }}
                />
              </FormField>
            )}
            {!selectedOverdue && selectedDue > 0 && (
              <div className="payment-total"><span>Amount due</span><strong>{money(selectedDue)}</strong></div>
            )}
            <button type="submit" className="button button-primary" disabled={busy}>Record payment <ArrowRight size={16} /></button>
          </form>
        </section>
        <section className="section-block">
          <div className="section-heading"><div><p className="eyebrow">TRANSACTIONS</p><h2>Payment history</h2></div></div>
          <div className="table-wrap"><table><thead><tr><th>Transaction</th><th>Installment</th><th>Paid on</th><th>Amount</th><th>Penalty</th><th>Method</th></tr></thead><tbody>{historyPagination.pagedItems.map((payment) => (
            <tr key={`${payment.transactionReference}-${payment.installmentId}`}><td>{payment.transactionReference}</td><td>#{payment.installmentNumber}</td><td>{displayDate(payment.paymentDate)}</td><td>{money(payment.amountPaid)}</td><td>{money(payment.penaltyAmount)}</td><td>{payment.paymentMethod}</td></tr>
          ))}</tbody></table><Pagination totalCount={paymentHistory.length} page={historyPagination.page} onPageChange={historyPagination.setPage} />{installments.every((row) => !(row.paymentHistory || []).length) && <div className="table-empty">No payments have been recorded for this policy.</div>}</div>
        </section>
      </>}
    </div>
  );
}