import { afterEach, describe, expect, it, vi } from 'vitest';
import { cleanup, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import Claims from './Claims.jsx';

const { mockRequest } = vi.hoisted(() => ({ mockRequest: vi.fn() }));

vi.mock('../../api.js', () => ({
  request: mockRequest,
  displayDate: (value) => value || '-',
  errorMessage: () => 'Request failed',
  money: (value) => String(value || 0),
}));

describe('customer claims', () => {
  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('submits a claim for an existing policy and refreshes the claim list', async () => {
    const user = userEvent.setup();
    let submitted = false;
    const savedClaim = {
      claimNumber: 'CLM-TEST-1',
      policyNumber: 'HDK-TEST-1',
      customerName: 'Test Customer',
      claimDate: '2026-11-27',
      claimAmount: 1000,
      claimDescription: 'Hospitalization',
      documentsAttached: true,
      documentStatus: 'PENDING',
      premiumComplianceStatus: 'COMPLIANT',
      claimStatus: 'PENDING_REVIEW',
    };
    mockRequest.mockImplementation(async (path, _credentials, config) => {
      if (path === '/api/claims' && !config) return submitted ? [savedClaim] : [];
      if (path === '/api/claims' && config?.method === 'POST') {
        submitted = true;
        return { claimNumber: 'CLM-TEST-1' };
      }
      throw new Error(`Unexpected request: ${path}`);
    });

    render(<Claims
      profile={{ roles: ['CUSTOMER'] }}
      policies={[{ policyNumber: 'HDK-TEST-1', policyName: 'Health Cover' }]}
    />);
    await screen.findByRole('heading', { name: 'Claim history' });
    await user.type(screen.getByLabelText('Claim amount'), '1000');
    await user.type(screen.getByLabelText('Description'), 'Hospitalization');
    await user.click(screen.getByLabelText('Supporting documents are available for review'));
    await user.click(screen.getByRole('button', { name: 'Submit claim' }));

    expect(await screen.findByText('Claim CLM-TEST-1 submitted.')).toBeTruthy();
    expect(mockRequest).toHaveBeenCalledWith('/api/claims', null, expect.objectContaining({
      method: 'POST',
      data: expect.objectContaining({
        policyNumber: 'HDK-TEST-1',
        claimAmount: 1000,
        claimDescription: 'Hospitalization',
        documentsAttached: true,
      }),
    }));
    expect(await screen.findByText('CLM-TEST-1')).toBeTruthy();
  });
});
