import { useState } from 'react';
import { ArrowRight, CircleAlert, CircleHelp, Sparkles } from 'lucide-react';
import { errorMessage, money, request } from '../../api.js';
import FormField from '../../shared/components/FormField.jsx';
import Pagination, { usePagination } from '../../shared/components/Pagination.jsx';
import { todayInputValue, validateRecommendation } from '../../shared/validation.js';

const FREQUENCY_LABELS = { MONTHLY: 'Monthly', QUARTERLY: 'Quarterly', HALF_YEARLY: 'Half-yearly', YEARLY: 'Yearly' };
const POLICY_TYPE_LABELS = { LIFE: 'Life', HEALTH: 'Health', MOTOR: 'Motor', TERM: 'Term life', SAVINGS: 'Savings' };

export default function Recommendations({ credentials, profile, onRegister }) {
  const [dateOfBirth, setDateOfBirth] = useState(profile.dateOfBirth || '');
  const [goals, setGoals] = useState('');
  const [term, setTerm] = useState('');
  const [type, setType] = useState('');
  const [result, setResult] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState('');
  const [fieldErrors, setFieldErrors] = useState({});
  const [recommendationReset, setRecommendationReset] = useState(0);

  async function submit(event) {
    event.preventDefault();
    const errors = validateRecommendation({ dateOfBirth, insuranceGoals: goals, preferredTerm: term || null });
    setFieldErrors(errors);
    if (Object.keys(errors).length) return;
    setBusy(true);
    setError('');
    try {
      const nextResult = await request('/api/recommendations', credentials, {
        method: 'POST',
        data: { dateOfBirth, insuranceGoals: goals || null, preferredTerm: term || null, preferredPolicyType: type || null },
      });
      setRecommendationReset((current) => current + 1);
      setResult(nextResult);
    } catch (error_) { setError(errorMessage(error_)); }
    finally { setBusy(false); }
  }

  const recommendations = Array.isArray(result?.recommendations) ? result.recommendations : [];
  const recommendationPagination = usePagination(recommendations, recommendationReset);

  return (
    <div className="page-content">
      <section className="page-intro"><p className="eyebrow">PERSONALIZED GUIDANCE</p><h1>Find cover that fits.</h1><p className="muted">Recommendations are selected from active products you can apply for. Eligibility is checked before the model is consulted.</p></section>
      <section className="recommend-layout">
        <form className="preference-panel" noValidate onSubmit={submit}>
          <div className="panel-title"><span className="product-symbol"><Sparkles size={18} /></span><div><h2>Your priorities</h2><p>Share what matters to you.</p></div></div>
          <FormField id="recommendation-dob" label="Date of birth" error={fieldErrors.dateOfBirth}>
            <input name="dateOfBirth" type="date" required max={todayInputValue()} value={dateOfBirth} onChange={(event) => { setDateOfBirth(event.target.value); setFieldErrors((current) => ({ ...current, dateOfBirth: undefined })); }} />
          </FormField>
          <FormField id="insuranceGoals" label="What would you like to protect?" error={fieldErrors.insuranceGoals}>
            <textarea name="insuranceGoals" maxLength={500} rows={4} value={goals} onChange={(event) => { setGoals(event.target.value); setFieldErrors((current) => ({ ...current, insuranceGoals: undefined })); }} placeholder="For example: health coverage for my family, or long-term income protection" />
          </FormField>
          <FormField id="preferredTerm" label="Preferred policy term" error={fieldErrors.preferredTerm}>
            <select name="preferredTerm" value={term} onChange={(event) => setTerm(event.target.value)}><option value="">No preference</option><option value="1 year">1 year</option><option value="5 years">5 years</option><option value="10 years">10 years</option><option value="20 years">20 years</option></select>
          </FormField>
          <FormField id="preferredPolicyType" label="Insurance type">
            <select name="preferredPolicyType" value={type} onChange={(event) => setType(event.target.value)}><option value="">Any type</option><option value="TERM">Term</option><option value="HEALTH">Health</option><option value="SAVINGS">Savings</option></select>
          </FormField>
          <button type="submit" className="button button-primary button-wide" disabled={busy}>{busy ? 'Considering your options…' : 'Get recommendations'}<Sparkles size={16} /></button>
          <p className="fine-print">AI explains suitability; it does not determine eligibility or calculate premiums.</p>
        </form>

        <div className="recommend-results">
          {error && <div className="inline-error" role="alert"><CircleAlert size={17} />{error}</div>}
          {result ? (
            <>
              <div className="section-heading">
                <div><p className="eyebrow">YOUR MATCHES</p><h2>{recommendations.length ? 'Recommended for you' : 'No matches this time'}</h2></div>
                <span className="count-label">{recommendations.length} options</span>
              </div>
              {recommendations.length ? (
                <>
                  <div className="recommendation-grid">
                    {recommendationPagination.pagedItems.map((item) => (
                      <article className="recommend-card" key={item.recommendationItemId}>
                        <div className="recommend-card-head">
                          <div className="recommend-card-title">
                            <span className="product-code">{item.productCode}</span>
                            <h3>{item.policyName}</h3>
                          </div>
                          <span className="suitability"><Sparkles size={13} />{item.suitability} match</span>
                        </div>
                        <dl className="recommend-card-details">
                          <div><dt>Cover type</dt><dd>{POLICY_TYPE_LABELS[item.policyType] || item.policyType}</dd></div>
                          <div><dt>Policy term</dt><dd>{item.termMonths} months</dd></div>
                          <div><dt>Sum insured</dt><dd>{money(item.sumInsured)}</dd></div>
                          <div><dt>Premium</dt><dd>{money(item.premiumAmount)}</dd><small>{FREQUENCY_LABELS[item.premiumFrequency]}</small></div>
                        </dl>
                        <div className="recommend-card-reason">
                          <p className="eyebrow"><Sparkles size={13} />WHY IT MATCHES</p>
                          <p>{item.recommendationReason}</p>
                        </div>
                        <div className="recommend-card-actions">
                          <button type="button" className="button button-dark" onClick={() => onRegister(item)}>Register <ArrowRight size={15} /></button>
                        </div>
                      </article>
                    ))}
                  </div>
                  <Pagination totalCount={recommendations.length} page={recommendationPagination.page} onPageChange={recommendationPagination.setPage} />
                </>
              ) : <div className="empty-state"><CircleHelp size={22} /><strong>Try a different preference</strong><span>Active products that meet the eligibility checks may change over time.</span></div>}
            </>
          ) : (
            <div className="recommend-placeholder"><div className="placeholder-icon"><Sparkles size={22} /></div><h2>Your options, thoughtfully matched</h2><p>Tell us a little about your goals to see eligible products with a clear explanation for each match.</p></div>
          )}
        </div>
      </section>
    </div>
  );
}
