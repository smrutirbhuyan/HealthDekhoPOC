const EMAIL_PATTERN = /^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9-]+(?:\.[A-Za-z0-9-]+)+$/;
const DATE_PATTERN = /^\d{4}-\d{2}-\d{2}$/;
const MONEY_PATTERN = /^\d+(?:\.\d{1,2})?$/;

export function todayInputValue(date = new Date()) {
  const year = date.getFullYear();
  const month = String(date.getMonth() + 1).padStart(2, '0');
  const day = String(date.getDate()).padStart(2, '0');
  return `${year}-${month}-${day}`;
}

function validDate(value) {
  if (!DATE_PATTERN.test(value || '')) return false;
  const parsed = new Date(`${value}T00:00:00`);
  return !Number.isNaN(parsed.getTime()) && todayInputValue(parsed) === value;
}

function emailError(value) {
  const email = String(value || '').trim();
  if (!email) return 'Enter your email address.';
  if (email.length > 254 || !EMAIL_PATTERN.test(email)) return 'Enter a valid email address.';
  return null;
}

export function validateLogin(values) {
  const errors = {};
  const invalidEmail = emailError(values.email);
  if (invalidEmail) errors.email = invalidEmail;
  if (!String(values.password || '')) errors.password = 'Enter your password.';
  return errors;
}

export function validateSignup(values, today = todayInputValue()) {
  const errors = {};
  const invalidEmail = emailError(values.email);
  if (invalidEmail) errors.email = invalidEmail;

  const password = String(values.password || '');
  if (password.length < 8 || password.length > 72) {
    errors.password = 'Use a password between 8 and 72 characters.';
  } else if (new TextEncoder().encode(password).length > 72) {
    errors.password = 'Password must be no more than 72 UTF-8 bytes.';
  }

  const fullName = String(values.fullName || '').trim();
  if (!fullName) errors.fullName = 'Enter your full name.';
  else if (fullName.length > 120) errors.fullName = 'Name must be 120 characters or fewer.';

  if (!validDate(values.dateOfBirth) || values.dateOfBirth > today) {
    errors.dateOfBirth = 'Date of birth cannot be in the future.';
  }

  const phone = String(values.phone || '').trim();
  if (!phone) errors.phone = 'Enter your phone number.';
  else if (phone.length > 20) errors.phone = 'Phone number must be 20 characters or fewer.';
  return errors;
}

export function validateRecommendation(values, today = todayInputValue()) {
  const errors = {};
  if (!validDate(values.dateOfBirth) || values.dateOfBirth > today) {
    errors.dateOfBirth = 'Enter a valid date of birth that is not in the future.';
  }
  if (String(values.insuranceGoals || '').length > 2000) {
    errors.insuranceGoals = 'Goals must be 2,000 characters or fewer.';
  }
  if (String(values.preferredTerm || '').length > 50) errors.preferredTerm = 'Preferred term must be 50 characters or fewer.';
  return errors;
}

export function validateRegistration(values, today = todayInputValue()) {
  if (!validDate(values.startDate) || values.startDate < today) {
    return { startDate: 'Policy start date cannot be before today.' };
  }
  return {};
}

export function validatePayment(values) {
  const errors = {};
  if (!values.installmentIds?.length) errors.installmentIds = 'Select at least one installment.';
  const amount = String(values.amount || '').trim();
  if (!MONEY_PATTERN.test(amount) || Number(amount) <= 0) {
    errors.amount = 'Enter a positive amount with no more than two decimal places.';
  } else if (Number(amount) > Number(values.remainingAmount || 0)) {
    errors.amount = 'Amount cannot exceed the selected installments’ remaining total.';
  }
  return errors;
}

export function validatePolicySearch(values) {
  const hasPolicyNumber = Boolean(String(values.policyNumber || '').trim());
  const hasCustomerName = Boolean(String(values.customerName || '').trim());
  const hasDateOfBirth = Boolean(String(values.dateOfBirth || '').trim());
  const errors = {};

  if (!hasPolicyNumber && !hasCustomerName && !hasDateOfBirth) {
    errors.criteria = 'Enter a policy identifier, customer name, or policy identifier with date of birth.';
  }
  if (hasDateOfBirth && !hasPolicyNumber) {
    errors.dateOfBirth = 'Date of birth must be paired with a policy identifier.';
  }
  if (hasCustomerName && (hasPolicyNumber || hasDateOfBirth)) {
    errors.customerName = 'Search by policy identifier or customer name, not both.';
  }
  return errors;
}