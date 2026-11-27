/** @typedef {'TERM'|'HEALTH'|'SAVINGS'} PolicyType */
/** @typedef {'MONTHLY'|'QUARTERLY'|'HALF_YEARLY'|'YEARLY'} PremiumFrequency */
/** @typedef {'ACTIVE'|'FULLY_PAID'|'MATURED'} PolicyStatus */
/** @typedef {'PENDING'|'PARTIALLY_PAID'|'PAID'|'OVERDUE'} PaymentStatus */

/**
 * @typedef {Object} PolicyView
 * @property {string} policyNumber
 * @property {string} customerName
 * @property {string} dateOfBirth
 * @property {string} productCode
 * @property {string} policyName
 * @property {PolicyType} policyType
 * @property {number} termMonths
 * @property {string} startDate
 * @property {string} maturityDate
 * @property {PremiumFrequency} premiumFrequency
 * @property {number|string} premiumAmount
 * @property {number|string} sumInsured
 * @property {number|string} totalPremiumPayable
 * @property {PolicyStatus} status
 * @property {number|string} totalPremiumPaid
 * @property {number|string} remainingPremium
 */

/**
 * @typedef {Object} RecommendationRequest
 * @property {string} dateOfBirth
 * @property {string|null} [insuranceGoals]
 * @property {string|null} [preferredTerm]
 * @property {PolicyType|null} [preferredPolicyType]
 */

/**
 * @typedef {Object} PaymentRequest
 * @property {number|string} amount
 * @property {number[]} installmentIds
 * @property {'UPI'|'NET_BANKING'|'CARD'|'CASH'|'OTHER'} paymentMethod
 */
