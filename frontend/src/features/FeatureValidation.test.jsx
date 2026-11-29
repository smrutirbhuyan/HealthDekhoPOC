import { readFileSync } from 'node:fs';
import { join } from 'node:path';
import { useState } from 'react';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Payments from './payments/Payments.jsx';
import PolicySearch from './search/PolicySearch.jsx';
import Recommendations from './recommendations/Recommendations.jsx';
import Overview from './dashboard/Overview.jsx';
import RegistrationDialog from './policies/RegistrationDialog.jsx';
import PolicyTable from '../shared/components/PolicyTable.jsx';

const { mockRequest } = vi.hoisted(() => ({ mockRequest: vi.fn() }));

vi.mock('../api.js', () => ({
  request: mockRequest,
  displayDate: (value) => value || '-',
  errorMessage: () => 'Request failed',
  money: (value) => String(value || 0),
}));

describe('feature form validation', () => {
  it('keeps tables in containers and defines mobile overflow controls', () => {
    const css = readFileSync(join(process.cwd(), 'src/styles.css'), 'utf8');
    expect(css).toContain('.table-wrap { width: 100%; overflow-x: auto;');
    expect(css).toContain('@media (max-width: 760px)');
    expect(css).toContain('.table-wrap table { min-width: 720px; }');
    expect(css).not.toContain('html { overflow-x: hidden; }');
  });

  it('stacks recommendations and keeps account controls available on phones', () => {
    const css = readFileSync(join(process.cwd(), 'src/styles.css'), 'utf8');

    expect(css).toContain('.recommend-layout { grid-template-columns: minmax(0, 1fr); }');
    expect(css).toContain('.sidebar-bottom { display: block;');
    expect(css).toContain('.app-shell.sidebar-closed .sidebar { display: flex; }');
    expect(css).toContain('.app-shell.sidebar-closed .primary-nav');
    expect(css).toContain('.app-shell.sidebar-closed { grid-template-columns: 76px minmax(0, 1fr); }');
  });

  it('shows available products as cards and keeps ineligible products unavailable', async () => {
    const user = userEvent.setup();
    const onRegister = vi.fn();
    const eligibleProduct = {
      productCode: 'HD-HEALTH-001',
      policyName: 'Health Guard',
      policyType: 'HEALTH',
      termMonths: 12,
      sumInsured: 500000,
      premiumFrequency: 'MONTHLY',
      premiumAmount: 1200,
      eligible: true,
    };
    render(<Overview policies={[]} products={[
      eligibleProduct,
      { ...eligibleProduct, productCode: 'HD-HEALTH-002', policyName: 'Family Care', eligible: false },
    ]} profile={{ fullName: 'Amaya Rao' }} onRegister={onRegister} onPay={vi.fn()} onExplore={vi.fn()} />);

    expect(screen.getByRole('heading', { name: 'Health Guard' })).toBeTruthy();
    expect(screen.getAllByText('Eligible to apply')).toHaveLength(1);
    expect(screen.getAllByText('Not eligible')).toHaveLength(1);
    const detailButtons = screen.getAllByRole('button', { name: 'View details' });
    expect(detailButtons[0].disabled).toBe(false);
    expect(detailButtons[1].disabled).toBe(true);

    await user.click(detailButtons[0]);
    expect(onRegister).toHaveBeenCalledWith(eligibleProduct);
  });

  beforeEach(() => mockRequest.mockResolvedValue({}));
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('blocks future-date recommendation requests', async () => {
    const user = userEvent.setup();
    render(<Recommendations credentials={{ email: 'customer@example.com' }} profile={{ dateOfBirth: '1995-06-12' }} onRegister={vi.fn()} />);

    fireEvent.change(screen.getByLabelText('Date of birth'), { target: { value: '2999-01-01' } });
    await user.click(screen.getByRole('button', { name: 'Get recommendations' }));

    expect(screen.getByText('Enter a valid date of birth that is not in the future.')).toBeTruthy();
    expect(mockRequest).not.toHaveBeenCalled();
  });

  it('preserves recommendation values and displays safe API errors', async () => {
    const user = userEvent.setup();
    mockRequest.mockRejectedValueOnce(new Error('provider unavailable'));
    render(<Recommendations credentials={{ email: 'customer@example.com' }} profile={{ dateOfBirth: '1995-06-12' }} onRegister={vi.fn()} />);

    const goals = screen.getByLabelText('What would you like to protect?');
    await user.type(goals, 'Family health coverage');
    await user.click(screen.getByRole('button', { name: 'Get recommendations' }));

    expect((await screen.findByRole('alert')).textContent).toContain('Request failed');
    expect(goals.value).toBe('Family health coverage');
  });

  it('blocks registration for a past start date', async () => {
    const user = userEvent.setup();
    mockRequest.mockResolvedValue({
      customerName: 'Amaya Rao', dateOfBirth: '1995-06-12', phone: '9876501001', policyType: 'TERM',
      termMonths: 12, premiumFrequency: 'MONTHLY', premiumAmount: 100, sumInsured: 50000,
      maturityDate: '2027-11-23', totalPremiumPayable: 1200, eligible: true,
    });
    render(<RegistrationDialog product={{ productCode: 'HD-TERM-001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, premiumFrequency: 'MONTHLY', premiumAmount: 100, sumInsured: 50000 }} credentials={{ email: 'customer@example.com' }} onClose={vi.fn()} onRegistered={vi.fn()} />);

    expect(await screen.findByDisplayValue('Amaya Rao')).toBeTruthy();
    fireEvent.change(screen.getByLabelText('Policy start date'), { target: { value: '2026-11-23' } });
    await user.click(screen.getByRole('button', { name: 'Confirm registration' }));

    expect(screen.getByText('Policy start date cannot be before today.')).toBeTruthy();
    expect(mockRequest.mock.calls.some(([path]) => path === '/api/policies')).toBe(false);
  });

  it('blocks payments above selected installment balances', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/policies/HDP-2026-0001') return { policyNumber: 'HDP-2026-0001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, totalPremiumPayable: 1200, totalPremiumPaid: 0, remainingPremium: 1200 };
      if (typeof path === 'string' && path.endsWith('/installments')) return [{ installmentId: 1, installmentNumber: 1, scheduledAmount: 100, paidAmount: 0, remainingAmount: 100, dueDate: '2026-11-24', gracePeriodEndDate: '2026-12-24', paymentStatus: 'PENDING', paymentHistory: [] }];
      return {};
    });
    render(<Payments credentials={{ email: 'customer@example.com' }} policies={[]} initialPolicy={{ policyNumber: 'HDP-2026-0001' }} onPolicyRefresh={vi.fn()} />);

    await user.click(await screen.findByRole('checkbox', { name: 'Select installment 1' }));
    fireEvent.change(screen.getByRole('spinbutton'), { target: { value: '100.01' } });
    await user.click(screen.getByRole('button', { name: 'Record payment' }));

    expect(screen.getByText('Amount cannot exceed the selected installments’ remaining total.')).toBeTruthy();
    expect(mockRequest.mock.calls.some(([path]) => typeof path === 'string' && path.endsWith('/payments'))).toBe(false);
  });

  it('submits overdue payments without requiring a reason the form cannot collect', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/policies/HDP-2026-0001') return { policyNumber: 'HDP-2026-0001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, totalPremiumPayable: 1200, totalPremiumPaid: 0, remainingPremium: 1200 };
      if (typeof path === 'string' && path.endsWith('/installments')) return [{ installmentId: 1, installmentNumber: 1, scheduledAmount: 100, paidAmount: 0, remainingAmount: 100, dueDate: '2020-01-01', gracePeriodEndDate: '2020-01-31', paymentStatus: 'OVERDUE', paymentHistory: [] }];
      if (typeof path === 'string' && path.endsWith('/payments')) return { paymentAmount: 50, transactions: [{ transactionReference: 'TX-OVERDUE' }] };
      return {};
    });
    render(<Payments credentials={{ email: 'customer@example.com' }} policies={[]} initialPolicy={{ policyNumber: 'HDP-2026-0001' }} onPolicyRefresh={vi.fn()} />);

    await user.click(await screen.findByRole('checkbox', { name: 'Select installment 1' }));
    fireEvent.change(screen.getByRole('spinbutton'), { target: { value: '50' } });
    await user.click(screen.getByRole('button', { name: 'Record payment' }));

    const paymentCall = mockRequest.mock.calls.find(([path]) => typeof path === 'string' && path.endsWith('/payments'));
    expect(paymentCall[2].data).toMatchObject({ amount: 50, installmentIds: [1], paymentMethod: 'UPI' });
  });

  it('explains that an installment must be selected before payment', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/policies/HDP-2026-0001') return { policyNumber: 'HDP-2026-0001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, totalPremiumPayable: 1200, totalPremiumPaid: 0, remainingPremium: 1200 };
      if (typeof path === 'string' && path.endsWith('/installments')) return [];
      return {};
    });
    render(<Payments credentials={{ email: 'customer@example.com' }} policies={[]} initialPolicy={{ policyNumber: 'HDP-2026-0001' }} onPolicyRefresh={vi.fn()} />);

    await user.click(await screen.findByRole('button', { name: 'Record payment' }));

    expect(screen.getByText('Select at least one installment.')).toBeTruthy();
    expect(screen.getByText('Enter an amount with no more than two decimal places.')).toBeTruthy();
    expect(mockRequest.mock.calls.some(([path]) => typeof path === 'string' && path.endsWith('/payments'))).toBe(false);
  });

  it('blocks empty policy searches before making a request', async () => {
    const user = userEvent.setup();
    render(<PolicySearch credentials={{ email: 'operator@example.com' }} onPay={vi.fn()} />);

    await user.click(screen.getByRole('button', { name: 'Search policies' }));

    expect(screen.getByText('Enter a policy identifier, customer name, or policy identifier with date of birth.')).toBeTruthy();
    expect(mockRequest).not.toHaveBeenCalled();
  });

  it('keeps policy search pagination server-driven', async () => {
    const user = userEvent.setup();
    const policy = (policyNumber) => ({
      policyNumber,
      policyType: 'TERM',
      customerName: 'Amaya Rao',
      dateOfBirth: '1995-06-12',
      policyName: 'Secure Term',
      termMonths: 120,
      startDate: '2026-01-01',
      maturityDate: '2036-01-01',
      totalPremiumPayable: 1200,
      totalPremiumPaid: 0,
      remainingPremium: 1200,
      status: 'ACTIVE',
    });
    mockRequest
      .mockResolvedValueOnce({ content: [policy('HDP-2026-0001')], page: 0, totalPages: 2, totalElements: 11 })
      .mockResolvedValueOnce({ content: [policy('HDP-2026-0011')], page: 1, totalPages: 2, totalElements: 11 });
    render(<PolicySearch credentials={{ email: 'operator@example.com' }} onPay={vi.fn()} />);

    await user.type(screen.getByLabelText('Policy identifier'), 'HDP-2026');
    await user.click(screen.getByRole('button', { name: 'Search policies' }));
    expect(await screen.findByText('HDP-2026-0001')).toBeTruthy();
    expect(mockRequest.mock.calls[0][0]).toContain('page=0');
    expect(mockRequest.mock.calls[0][0]).toContain('size=10');

    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('HDP-2026-0011')).toBeTruthy();
    expect(mockRequest.mock.calls[1][0]).toContain('page=1');
    expect(mockRequest.mock.calls[1][0]).toContain('size=10');
  });

  it('disables registration for an age-ineligible dashboard product', () => {
    render(<Overview
      policies={[]}
      products={[{ productCode: 'HD-SENIOR-001', policyName: 'Senior Cover', policyType: 'HEALTH', termMonths: 12, sumInsured: 500000, premiumFrequency: 'YEARLY', premiumAmount: 30000, eligible: false }]}
      profile={{ fullName: 'Amaya Rao' }}
      onRegister={vi.fn()}
      onPay={vi.fn()}
      onExplore={vi.fn()}
    />);

    expect(screen.getByRole('button', { name: 'View details' }).disabled).toBe(true);
  });

  it('renders successful recommendation result fields and registration action', async () => {
    const user = userEvent.setup();
    const onRegister = vi.fn();
    const recommendation = {
      recommendationItemId: 1,
      productCode: 'HD-HEALTH-001',
      policyName: 'Family Health',
      policyType: 'HEALTH',
      termMonths: 12,
      sumInsured: 1000000,
      premiumFrequency: 'YEARLY',
      premiumAmount: 18000,
      recommendationReason: 'Matches family health needs',
      suitability: 'HIGH',
    };
    mockRequest.mockResolvedValueOnce({ recommendations: [recommendation] });
    render(<Recommendations credentials={{ email: 'customer@example.com' }} profile={{ dateOfBirth: '1995-06-12' }} onRegister={onRegister} />);

    await user.click(screen.getByRole('button', { name: 'Get recommendations' }));

    expect(await screen.findByText('Family Health')).toBeTruthy();
    expect(screen.getByText('Matches family health needs')).toBeTruthy();
    expect(screen.getByText('HIGH match')).toBeTruthy();
    expect(screen.getByText('Sum insured')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Register' }));
    expect(onRegister).toHaveBeenCalledWith(recommendation);
  });

  it('paginates dashboard products and recommendation results', async () => {
    const user = userEvent.setup();
    const products = Array.from({ length: 11 }, (_, index) => ({ productCode: `HD-${index + 1}`, policyName: `Product ${index + 1}`, policyType: 'TERM', termMonths: 12, sumInsured: 50000, premiumFrequency: 'YEARLY', premiumAmount: 1000, eligible: true }));
    render(<Overview policies={[]} products={products} profile={{ fullName: 'Amaya Rao' }} onRegister={vi.fn()} onPay={vi.fn()} onExplore={vi.fn()} />);
    expect(screen.queryByText('Product 11')).toBeNull();
    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('Product 11')).toBeTruthy();

    cleanup();
    const recommendations = Array.from({ length: 11 }, (_, index) => ({ recommendationItemId: index + 1, productCode: `REC-${index + 1}`, policyName: `Recommendation ${index + 1}`, policyType: 'TERM', termMonths: 12, sumInsured: 50000, premiumFrequency: 'YEARLY', premiumAmount: 1000, recommendationReason: 'Fits goals', suitability: 'HIGH' }));
    const refreshedRecommendations = recommendations.map((item) => ({ ...item, policyName: `${item.policyName} updated` }));
    mockRequest.mockResolvedValueOnce({ recommendations }).mockResolvedValueOnce({ recommendations: refreshedRecommendations });
    render(<Recommendations credentials={{ email: 'customer@example.com' }} profile={{ dateOfBirth: '1995-06-12' }} onRegister={vi.fn()} />);
    await user.click(screen.getByRole('button', { name: 'Get recommendations' }));
    expect(await screen.findByText('Recommendation 1')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('Recommendation 11')).toBeTruthy();
    await user.click(screen.getByRole('button', { name: 'Get recommendations' }));
    expect(await screen.findByText('Recommendation 1 updated')).toBeTruthy();
    expect(screen.queryByText('Recommendation 11 updated')).toBeNull();
  });

  it('resets policy and product pagination when row arrays change', async () => {
    const user = userEvent.setup();
    const policies = Array.from({ length: 11 }, (_, index) => ({ policyNumber: `POL-${index + 1}`, policyName: `Policy ${index + 1}`, policyType: 'TERM', termMonths: 12, sumInsured: 50000, premiumFrequency: 'YEARLY', premiumAmount: 1000, status: 'ACTIVE' }));
    const products = Array.from({ length: 11 }, (_, index) => ({ productCode: `HD-${index + 1}`, policyName: `Product ${index + 1}`, policyType: 'TERM', termMonths: 12, sumInsured: 50000, premiumFrequency: 'YEARLY', premiumAmount: 1000, eligible: true }));
    const props = { profile: { fullName: 'Amaya Rao' }, onRegister: vi.fn(), onPay: vi.fn(), onExplore: vi.fn() };
    const { rerender } = render(<Overview {...props} policies={policies} products={products} />);
    await user.click(screen.getAllByRole('button', { name: 'Next' })[0]);
    await user.click(screen.getAllByRole('button', { name: 'Next' })[1]);
    expect(await screen.findByText('Policy 11')).toBeTruthy();
    expect(await screen.findByText('Product 11')).toBeTruthy();

    rerender(<Overview
      {...props}
      policies={policies.map((policy) => ({ ...policy, policyName: `${policy.policyName} updated` }))}
      products={products.map((product) => ({ ...product, policyName: `${product.policyName} updated` }))}
    />);
    expect(await screen.findByText('Policy 1 updated')).toBeTruthy();
    expect(await screen.findByText('Product 1 updated')).toBeTruthy();
  });

  it('shows the first and eleventh policy on the corresponding pages', async () => {
    const user = userEvent.setup();
    const rows = Array.from({ length: 11 }, (_, index) => ({ policyNumber: `POL-${index + 1}`, policyName: `Policy ${index + 1}`, policyType: 'TERM', termMonths: 12, sumInsured: 50000, premiumFrequency: 'YEARLY', premiumAmount: 1000, status: 'ACTIVE' }));
    const { queryByText } = render(<PolicyTable rows={rows} onPay={vi.fn()} />);

    expect(screen.getByText('Policy 1')).toBeTruthy();
    expect(screen.getByText('Policy 10')).toBeTruthy();
    expect(queryByText('Policy 11')).toBeNull();
    expect(screen.getByText('1–10 of 11')).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('Policy 11')).toBeTruthy();
    expect(queryByText('Policy 1')).toBeNull();
    expect(screen.getByText('11–11 of 11')).toBeTruthy();
  });

  it('paginates payment history across 11 transactions with accurate ranges', async () => {
    const user = userEvent.setup();
    const paymentHistory = Array.from({ length: 11 }, (_, index) => ({
      transactionReference: `TX-${index + 1}`,
      paymentDate: '2026-11-24',
      amountPaid: 100,
      penaltyAmount: 0,
      paymentMethod: 'UPI',
    }));
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/policies/HDP-2026-0001') return { policyNumber: 'HDP-2026-0001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, totalPremiumPayable: 100, totalPremiumPaid: 0, remainingPremium: 100 };
      if (typeof path === 'string' && path.endsWith('/installments')) return [{ installmentId: 1, installmentNumber: 1, scheduledAmount: 100, paidAmount: 0, remainingAmount: 100, dueDate: '2026-11-24', gracePeriodEndDate: '2026-12-24', paymentStatus: 'PENDING', paymentHistory }];
      return {};
    });
    render(<Payments credentials={{ email: 'customer@example.com' }} policies={[]} initialPolicy={{ policyNumber: 'HDP-2026-0001' }} onPolicyRefresh={vi.fn()} />);

    expect(await screen.findByText('TX-1')).toBeTruthy();
    expect(screen.getByText('TX-10')).toBeTruthy();
    expect(screen.queryByText('TX-11')).toBeNull();
    expect(screen.getByText('1–10 of 11')).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Next' }));
    expect(await screen.findByText('TX-11')).toBeTruthy();
    expect(screen.queryByText('TX-1')).toBeNull();
    expect(screen.getByText('11–11 of 11')).toBeTruthy();
  });

  it('traps registration dialog focus, closes with Escape, and restores its opener', async () => {
    const user = userEvent.setup();
    mockRequest.mockResolvedValue({
      customerName: 'Amaya Rao', dateOfBirth: '1995-06-12', phone: '9876501001', policyType: 'TERM',
      termMonths: 12, premiumFrequency: 'MONTHLY', premiumAmount: 100, sumInsured: 50000,
      maturityDate: '2027-11-23', totalPremiumPayable: 1200, eligible: true,
    });

    function DialogHarness() {
      const [open, setOpen] = useState(false);
      return (
        <>
          <button type="button" onClick={() => setOpen(true)}>Open registration</button>
          {open && <RegistrationDialog
            product={{ productCode: 'HD-TERM-001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, premiumFrequency: 'MONTHLY', premiumAmount: 100, sumInsured: 50000 }}
            credentials={{ email: 'customer@example.com' }}
            onClose={() => setOpen(false)}
            onRegistered={vi.fn()}
          />}
        </>
      );
    }

    render(<DialogHarness />);
    await user.click(screen.getByRole('button', { name: 'Open registration' }));

    const dialog = await screen.findByRole('dialog', { name: 'Secure Term' });
    expect(document.activeElement).toBe(dialog);

    fireEvent.keyDown(dialog, { key: 'Tab', shiftKey: true });
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Confirm registration' }));

    fireEvent.keyDown(dialog, { key: 'Tab' });
    expect(document.activeElement).toBe(screen.getByRole('button', { name: 'Close registration' }));

    fireEvent.keyDown(dialog, { key: 'Escape' });
    expect(screen.queryByRole('dialog', { name: 'Secure Term' })).toBeNull();
    const opener = await screen.findByRole('button', { name: 'Open registration' });
    await waitFor(() => expect(document.activeElement).toBe(opener));
  });

  it('moves focus to the registration success heading', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (typeof path === 'string' && path.includes('/registration-preview')) return {
        customerName: 'Amaya Rao', dateOfBirth: '1995-06-12', phone: '9876501001', policyType: 'TERM',
        termMonths: 12, premiumFrequency: 'MONTHLY', premiumAmount: 100, sumInsured: 50000,
        maturityDate: '2027-11-23', totalPremiumPayable: 1200, eligible: true,
      };
      if (path === '/api/policies') return { message: 'Policy registered.', policyNumber: 'HDP-2026-0001' };
      return {};
    });
    render(<RegistrationDialog
      product={{ productCode: 'HD-TERM-001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, premiumFrequency: 'MONTHLY', premiumAmount: 100, sumInsured: 50000 }}
      credentials={{ email: 'customer@example.com' }}
      onClose={vi.fn()}
      onRegistered={vi.fn()}
    />);

    await screen.findByDisplayValue('Amaya Rao');
    await user.click(screen.getByRole('button', { name: 'Confirm registration' }));

    const heading = await screen.findByRole('heading', { name: 'Registration complete' });
    await waitFor(() => expect(document.activeElement).toBe(heading));
  });

  it('preserves installments selected across payment pages when submitting', async () => {
    const user = userEvent.setup();
    const installments = Array.from({ length: 11 }, (_, index) => ({ installmentId: index + 1, installmentNumber: index + 1, scheduledAmount: 100, paidAmount: 0, remainingAmount: 100, dueDate: '2026-11-24', gracePeriodEndDate: '2026-12-24', paymentStatus: 'PENDING', paymentHistory: [] }));
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/policies/HDP-2026-0001') return { policyNumber: 'HDP-2026-0001', policyName: 'Secure Term', policyType: 'TERM', termMonths: 12, totalPremiumPayable: 1100, totalPremiumPaid: 0, remainingPremium: 1100 };
      if (typeof path === 'string' && path.endsWith('/installments')) return installments;
      if (typeof path === 'string' && path.endsWith('/payments')) return { paymentAmount: 200, transactions: [{ transactionReference: 'TX-1' }] };
      return {};
    });
    render(<Payments credentials={{ email: 'customer@example.com' }} policies={[]} initialPolicy={{ policyNumber: 'HDP-2026-0001' }} onPolicyRefresh={vi.fn()} />);
    await user.click(await screen.findByRole('checkbox', { name: 'Select installment 1' }));
    await user.click(screen.getByRole('button', { name: 'Next' }));
    await user.click(await screen.findByRole('checkbox', { name: 'Select installment 11' }));
    fireEvent.change(screen.getByRole('spinbutton'), { target: { value: '200' } });
    await user.click(screen.getByRole('button', { name: 'Record payment' }));
    const paymentCall = mockRequest.mock.calls.find(([path]) => typeof path === 'string' && path.endsWith('/payments'));
    expect(paymentCall[2].data.installmentIds).toEqual([1, 11]);
  });
});