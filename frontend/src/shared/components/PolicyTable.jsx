import { ArrowRight, ClipboardList } from 'lucide-react';
import { displayDate, money } from '../../api.js';
import Pagination, { usePagination } from './Pagination.jsx';
import Status from './Status.jsx';

const FREQUENCY_LABELS = { MONTHLY: 'Monthly', QUARTERLY: 'Quarterly', HALF_YEARLY: 'Half-yearly', YEARLY: 'Yearly' };

export default function PolicyTable({ rows, onPay, onRegister, emptyTitle = 'No policies to show', emptyText = 'Your registered policies will appear here.' }) {
  const pagination = usePagination(rows, rows);

  if (!rows.length) {
    return (
      <div className="empty-state">
        <ClipboardList size={23} />
        <strong>{emptyTitle}</strong>
        <span>{emptyText}</span>
        {onRegister && <button className="text-button" onClick={onRegister}>Explore products <ArrowRight size={15} /></button>}
      </div>
    );
  }

  return (
    <>
      <div className="table-wrap">
        <table>
          <thead>
            <tr><th>Policy</th><th>Coverage</th><th>Term</th><th>Start date</th><th>Maturity date</th><th>Premium</th><th>Status</th><th /></tr>
          </thead>
          <tbody>{pagination.pagedItems.map((policy) => (
            <tr key={policy.policyNumber}>
              <td><strong>{policy.policyName}</strong><span className="table-sub">{policy.policyNumber} · {policy.policyType}</span></td>
              <td>{money(policy.sumInsured)}</td>
              <td>{Math.round(policy.termMonths / 12)} years</td>
              <td>{displayDate(policy.startDate)}</td>
              <td>{displayDate(policy.maturityDate)}</td>
              <td>{money(policy.premiumAmount)}<span className="table-sub">{FREQUENCY_LABELS[policy.premiumFrequency]}</span></td>
              <td><Status value={policy.status} /></td>
              <td>
                <button className="icon-button" title="Open premium payments" aria-label={`Open payments for ${policy.policyNumber}`} onClick={() => onPay(policy)}>
                  <ArrowRight size={17} />
                </button>
              </td>
            </tr>
          ))}</tbody>
        </table>
      </div>
      <Pagination totalCount={rows.length} page={pagination.page} onPageChange={pagination.setPage} />
    </>
  );
}
