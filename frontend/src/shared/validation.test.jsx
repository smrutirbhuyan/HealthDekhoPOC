import { describe, expect, it } from 'vitest';
import {
  validateLogin,
  validatePayment,
  validatePolicySearch,
  validateRecommendation,
  validateRegistration,
  validateSignup,
} from './validation.js';

describe('frontend form validation', () => {
  const today = '2026-11-24';

  it('rejects invalid login credentials before submission', () => {
    expect(validateLogin({ email: 'not-an-email', password: '' })).toMatchObject({
      email: expect.any(String),
      password: expect.any(String),
    });
  });

  it('enforces signup profile, date, and BCrypt password constraints', () => {
    expect(validateSignup({
      email: 'new@example.com', password: 'short', fullName: ' ',
      dateOfBirth: today, phone: ' ',
    }, today)).toMatchObject({
      password: expect.any(String), fullName: expect.any(String),
      phone: expect.any(String),
    });
    expect(validateSignup({
      email: 'new@example.com', password: 'secure-password', fullName: 'Amaya Rao',
      dateOfBirth: today, phone: '9876501001',
    }, today)).toEqual({});
    expect(validateSignup({
      email: 'new@example.com', password: 'é'.repeat(37), fullName: 'Amaya Rao',
      dateOfBirth: '1995-06-12', phone: '9876501001',
    }, today).password).toBeTruthy();
  });

  it('accepts a recommendation DOB today but rejects future dates and long goals', () => {
    expect(validateRecommendation({ dateOfBirth: today, insuranceGoals: 'Family cover' }, today)).toEqual({});
    expect(validateRecommendation({ dateOfBirth: '2026-11-25', insuranceGoals: 'x'.repeat(2001) }, today))
      .toMatchObject({ dateOfBirth: expect.any(String), insuranceGoals: expect.any(String) });
  });

  it('requires a current or future policy start date', () => {
    expect(validateRegistration({ startDate: '2026-11-23' }, today).startDate).toBeTruthy();
    expect(validateRegistration({ startDate: today }, today)).toEqual({});
  });

  it('requires selected installments and enforces only the payment maximum', () => {
    expect(validatePayment({ amount: '0', installmentIds: [], remainingAmount: 100 })).toEqual({
      installmentIds: 'Select at least one installment.',
    });
    expect(validatePayment({ amount: '0.00', installmentIds: [1], remainingAmount: 100 })).toEqual({});
    expect(validatePayment({ amount: '100.01', installmentIds: [1], remainingAmount: 100 }).amount).toBeTruthy();
    expect(validatePayment({ amount: '25.00', installmentIds: [1], remainingAmount: 100 })).toEqual({});
    expect(validatePayment({ amount: '', installmentIds: [1], remainingAmount: 100 }).amount).toBeTruthy();
  });

  it('accepts only supported policy search combinations', () => {
    expect(validatePolicySearch({})).toHaveProperty('criteria');
    expect(validatePolicySearch({ dateOfBirth: '1995-06-12' })).toHaveProperty('dateOfBirth');
    expect(validatePolicySearch({ policyNumber: 'HDP-1', customerName: 'Amaya' })).toHaveProperty('customerName');
    expect(validatePolicySearch({ policyNumber: 'HDP-1', dateOfBirth: '1995-06-12' })).toEqual({});
    expect(validatePolicySearch({ customerName: 'Amaya' })).toEqual({});
  });
});