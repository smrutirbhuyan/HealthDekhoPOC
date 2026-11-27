import { BadgeCheck, CalendarDays, FilePlus2, HeartPulse, ShieldCheck, WalletCards } from 'lucide-react';
import { money } from '../../api.js';
import Metric from '../../shared/components/Metric.jsx';
import PolicyTable from '../../shared/components/PolicyTable.jsx';
import Pagination, { usePagination } from '../../shared/components/Pagination.jsx';

const FREQUENCY_LABELS = { MONTHLY: 'Monthly', QUARTERLY: 'Quarterly', HALF_YEARLY: 'Half-yearly', YEARLY: 'Yearly' };
const POLICY_TYPE_LABELS = { LIFE: 'Life', HEALTH: 'Health', MOTOR: 'Motor', TERM: 'Term life', SAVINGS: 'Savings' };

export default function Overview({ policies, products, profile, onRegister, onPay, onExplore }) {
  const totalCover = policies.reduce((sum, policy) => sum + Number(policy.sumInsured || 0), 0);
  const outstanding = policies.reduce((sum, policy) => sum + Number(policy.remainingPremium || 0), 0);
  const productPagination = usePagination(products, products);

  return (
    <div className="page-content">
      <section className="welcome-row dashboard-hero">
        <div className="dashboard-hero-copy">
          <p className="eyebrow">YOUR COVERAGE AT A GLANCE</p>
          <h1>Good to see you, {profile.fullName.split(' ')[0]}.</h1>
          <p className="muted">Keep your cover close. Your details and next steps, all in one place.</p>
        </div>
        <div className="dashboard-hero-side">
          <div className="today-chip"><CalendarDays size={16} />{new Intl.DateTimeFormat('en-IN', { dateStyle: 'medium' }).format(new Date())}</div>
          <div className="hero-illustration" aria-hidden="true"><ShieldCheck size={56} strokeWidth={1.2} /><HeartPulse size={27} strokeWidth={1.5} /></div>
        </div>
      </section>

      <section className="metric-grid">
        <Metric label="Active policies" value={policies.length} note="Across your account" icon={ShieldCheck} tone="green" />
        <Metric label="Total cover" value={money(totalCover)} note="Combined sum insured" icon={HeartPulse} tone="lime" />
        <Metric label="Premium remaining" value={money(outstanding)} note="Across all policies" icon={WalletCards} tone="coral" />
      </section>

      <section className="section-block">
        <div className="section-heading">
          <div><p className="eyebrow">YOUR POLICIES</p><h2>Coverage you hold</h2></div>
          <button className="button button-outline" onClick={onExplore}><FilePlus2 size={16} />Browse products</button>
        </div>
        <PolicyTable rows={policies} onPay={onPay} onRegister={onExplore} emptyTitle="Your cover starts here" emptyText="Compare eligible products and register a policy when you're ready." />
      </section>

      <section className="section-block product-section">
        <div className="section-heading">
          <div><p className="eyebrow">AVAILABLE TO YOU</p><h2>Explore insurance products</h2></div>
          <span className="count-label">{products.length} products</span>
        </div>
        {products.length ? (
          <>
            <div className="product-grid">
              {productPagination.pagedItems.map((product) => {
                const ProductIcon = product.policyType === 'HEALTH'
                  ? HeartPulse
                  : product.policyType === 'TERM' ? ShieldCheck : BadgeCheck;
                return (
                  <article className={`product-tile ${product.eligible ? '' : 'product-unavailable'}`} key={product.productCode}>
                    <div className="product-top">
                      <span className="product-symbol"><ProductIcon size={18} /></span>
                      <span className="product-code">{product.productCode}</span>
                    </div>
                    <h3>{product.policyName}</h3>
                    <p className="product-description">{POLICY_TYPE_LABELS[product.policyType] || product.policyType} · {product.termMonths} months</p>
                    <div className="product-price"><strong>{money(product.premiumAmount)}</strong><span>/ {FREQUENCY_LABELS[product.premiumFrequency]?.toLowerCase()} premium</span></div>
                    <div className="product-meta"><span>Sum insured</span><strong>{money(product.sumInsured)}</strong></div>
                    <div className="product-card-footer">
                      <span className={product.eligible ? 'eligible-text' : 'ineligible-text'}>
                        {product.eligible ? 'Eligible to apply' : 'Not eligible'}
                      </span>
                      <button type="button" className="button button-dark" disabled={!product.eligible} onClick={() => onRegister(product)}>View details</button>
                    </div>
                  </article>
                );
              })}
            </div>
            <Pagination totalCount={products.length} page={productPagination.page} onPageChange={productPagination.setPage} />
          </>
        ) : (
          <div className="empty-state compact"><BadgeCheck size={22} /><strong>You're all caught up</strong><span>No additional active products are available for registration.</span></div>
        )}
      </section>
    </div>
  );
}
