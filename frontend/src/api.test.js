import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';

const { mockAxiosRequest } = vi.hoisted(() => ({ mockAxiosRequest: vi.fn() }));

vi.mock('axios', () => ({
  default: {
    create: () => ({ request: mockAxiosRequest }),
  },
}));

import { clearAuthToken, request, saveAuthToken } from './api.js';

describe('JWT API authentication', () => {
  beforeEach(() => {
    localStorage.clear();
    mockAxiosRequest.mockResolvedValue({ data: { ok: true } });
  });

  afterEach(() => {
    vi.clearAllMocks();
  });

  it('stores the token and sends it as a bearer token on protected requests', async () => {
    saveAuthToken('test-jwt');

    await request('/api/auth/me', null);

    expect(mockAxiosRequest).toHaveBeenCalledWith(expect.objectContaining({
      url: '/api/auth/me',
      headers: { Authorization: 'Bearer test-jwt' },
    }));
    expect(localStorage.getItem('healthdekho.authToken')).toBe('test-jwt');
  });

  it('removes an invalid token after an unauthorized response', async () => {
    saveAuthToken('expired-jwt');
    mockAxiosRequest.mockRejectedValue({ response: { status: 401 } });
    const handleExpired = vi.fn();
    window.addEventListener('healthdekho:auth-expired', handleExpired);

    await expect(request('/api/auth/me', null)).rejects.toMatchObject({ response: { status: 401 } });

    window.removeEventListener('healthdekho:auth-expired', handleExpired);
    expect(handleExpired).toHaveBeenCalledOnce();
    expect(localStorage.getItem('healthdekho.authToken')).toBeNull();
  });

  it('does not attach a stored token to login requests', async () => {
    saveAuthToken('old-jwt');

    await request('/api/auth/login', null, { method: 'POST', data: { email: 'user@example.com', password: 'secret' } });

    expect(mockAxiosRequest).toHaveBeenCalledWith(expect.objectContaining({
      url: '/api/auth/login',
      headers: {},
    }));
  });

  it('removes the token on sign out', () => {
    saveAuthToken('test-jwt');

    clearAuthToken();

    expect(localStorage.getItem('healthdekho.authToken')).toBeNull();
  });
});
