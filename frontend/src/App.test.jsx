import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { cleanup, fireEvent, render, screen } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import App from './App.jsx';

const { mockRequest, mockSaveAuthToken, mockClearAuthToken } = vi.hoisted(() => ({
  mockRequest: vi.fn(),
  mockSaveAuthToken: vi.fn(),
  mockClearAuthToken: vi.fn(),
}));

vi.mock('./api.js', () => ({
  request: mockRequest,
  saveAuthToken: mockSaveAuthToken,
  clearAuthToken: mockClearAuthToken,
  displayDate: (value) => value || '-',
  errorMessage: () => 'Request failed',
  money: (value) => String(value || 0),
}));

describe('customer signup', () => {
  beforeEach(() => {
    mockSaveAuthToken.mockReset();
    mockClearAuthToken.mockReset();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/signup') {
        return {
          customerId: 101,
          email: 'amaya.rao@example.com',
          fullName: 'Amaya Rao',
          dateOfBirth: '1995-06-12',
          phone: '+91 98765 43210',
          roles: ['CUSTOMER'],
        };
      }
      if (path === '/api/auth/login') {
        return { token: 'test-jwt', customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      }
      if (path === '/api/auth/me') throw { response: { status: 401 } };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
  });

  afterEach(() => {
    cleanup();
    vi.clearAllMocks();
  });

  it('creates an account and opens the customer dashboard', async () => {
    const user = userEvent.setup();
    render(<App />);

    await screen.findByRole('button', { name: 'Sign in' });
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    await user.type(screen.getByLabelText('Full name'), 'Amaya Rao');
    await user.type(screen.getByLabelText('Email address'), 'amaya.rao@example.com');
    fireEvent.change(screen.getByLabelText('Date of birth'), { target: { value: '1995-06-12' } });
    await user.type(screen.getByLabelText('Phone number'), '+91 98765 43210');
    await user.type(screen.getByLabelText('Password'), 'secure-password');
    await user.click(screen.getByRole('button', { name: 'Create account', exact: true }));

    expect(await screen.findByRole('heading', { name: 'Good to see you, Amaya.' })).toBeTruthy();
    expect(mockRequest).toHaveBeenCalledWith('/api/auth/signup', null, {
      method: 'POST',
      data: {
        email: 'amaya.rao@example.com',
        password: 'secure-password',
        fullName: 'Amaya Rao',
        dateOfBirth: '1995-06-12',
        phone: '+91 98765 43210',
      },
    });
    expect(mockRequest).toHaveBeenCalledWith('/api/auth/login', null, {
      method: 'POST',
      data: { email: 'amaya.rao@example.com', password: 'secure-password' },
    });
    expect(mockSaveAuthToken).toHaveBeenCalledWith('test-jwt');
    expect(mockRequest).toHaveBeenCalledWith('/api/policies/mine', null);
  });

  it('restores an existing session on startup', async () => {
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') return { customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
    render(<App />);
    expect(await screen.findByRole('heading', { name: 'Good to see you, Amaya.' })).toBeTruthy();
  });

  it('treats unauthorized startup restoration as signed out', async () => {
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') throw { response: { status: 401 } };
      throw new Error(`Unexpected request: ${path}`);
    });
    render(<App />);
    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeTruthy();
  });

  it('shows unexpected startup errors instead of treating them as signed out', async () => {
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') throw { response: { status: 500 } };
      throw new Error(`Unexpected request: ${path}`);
    });
    render(<App />);

    expect(await screen.findByText('Request failed')).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Sign in' })).toBeTruthy();
  });

  it('clears the stored token and account data on sign out', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') return { customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
    render(<App />);

    await screen.findByRole('heading', { name: 'Good to see you, Amaya.' });
    await user.click(screen.getByRole('button', { name: 'Sign out' }));

    expect(mockClearAuthToken).toHaveBeenCalled();
    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeTruthy();
  });

  it('clears the app state and reports a storage failure on sign out', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') return { customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
    mockClearAuthToken.mockImplementation(() => { throw new Error('Storage is unavailable'); });
    render(<App />);

    await screen.findByRole('heading', { name: 'Good to see you, Amaya.' });
    await user.click(screen.getByRole('button', { name: 'Sign out' }));

    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeTruthy();
    expect(screen.getByText('Could not clear the saved sign-in token. Close this tab before leaving this device.')).toBeTruthy();
  });

  it('returns to login when a protected API request reports an expired token', async () => {
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') return { customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
    render(<App />);

    await screen.findByRole('heading', { name: 'Good to see you, Amaya.' });
    window.dispatchEvent(new Event('healthdekho:auth-expired'));

    expect(await screen.findByRole('button', { name: 'Sign in' })).toBeTruthy();
    expect(screen.getByText('Your sign-in has expired. Please sign in again.')).toBeTruthy();
    expect(mockClearAuthToken).toHaveBeenCalled();
  });

  it('toggles the authenticated sidebar and preserves navigation', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') return { customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
    const { container } = render(<App />);

    await screen.findByRole('heading', { name: 'Good to see you, Amaya.' });
    expect(screen.getByRole('link', { name: 'Skip to main content' }).getAttribute('href')).toBe('#workspace-main');
    expect(screen.getByRole('button', { name: 'My dashboard' }).getAttribute('aria-current')).toBe('page');
    const closeButton = screen.getByRole('button', { name: 'Close sidebar' });
    expect(closeButton.getAttribute('aria-expanded')).toBe('true');
    expect(container.querySelector('.sidebar-toggle').classList.contains('sidebar-toggle-open')).toBe(true);

    await user.click(closeButton);
    expect(screen.getByRole('button', { name: 'Open sidebar' }).getAttribute('aria-expanded')).toBe('false');
    expect(container.querySelector('.sidebar-toggle').classList.contains('sidebar-toggle-open')).toBe(false);
    expect(container.querySelector('.app-shell').classList.contains('sidebar-closed')).toBe(true);
    expect(screen.getByRole('heading', { name: 'Good to see you, Amaya.' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Policy search' })).toBeTruthy();

    await user.click(screen.getByRole('button', { name: 'Open sidebar' }));
    expect(screen.getByRole('button', { name: 'Close sidebar' }).getAttribute('aria-expanded')).toBe('true');
    await user.click(screen.getByRole('button', { name: 'Recommendations' }));
    expect(await screen.findByRole('heading', { name: 'Find cover that fits.' })).toBeTruthy();
    expect(screen.getByRole('button', { name: 'Recommendations' }).getAttribute('aria-current')).toBe('page');
  });

  it('uses automatic dashboard scrolling for reduced motion', async () => {
    const user = userEvent.setup();
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') return { customerId: 101, email: 'amaya.rao@example.com', fullName: 'Amaya Rao', roles: ['CUSTOMER'] };
      if (path === '/api/policies/mine' || path === '/api/products/available') return [];
      throw new Error(`Unexpected request: ${path}`);
    });
    window.matchMedia = vi.fn().mockReturnValue({ matches: true });
    const scrollIntoView = vi.fn();
    vi.spyOn(document, 'querySelector').mockReturnValue({ scrollIntoView });
    render(<App />);

    await screen.findByRole('heading', { name: 'Good to see you, Amaya.' });
    await user.click(screen.getByRole('button', { name: 'Browse products' }));

    expect(scrollIntoView).toHaveBeenCalledWith({ behavior: 'auto' });
  });
  it('does not render the workspace sidebar toggle while signed out', async () => {
    mockRequest.mockImplementation(async (path) => {
      if (path === '/api/auth/me') throw { response: { status: 401 } };
      throw new Error(`Unexpected request: ${path}`);
    });
    render(<App />);

    await screen.findByRole('button', { name: 'Sign in' });
    expect(screen.queryByRole('button', { name: 'Close sidebar' })).toBeNull();
    expect(screen.queryByRole('button', { name: 'Open sidebar' })).toBeNull();
  });

  it('blocks invalid signup and associates inline errors with their fields', async () => {
    const user = userEvent.setup();
    render(<App />);

    await screen.findByRole('button', { name: 'Sign in' });
    await user.click(screen.getByRole('button', { name: 'Create account' }));
    await user.click(screen.getByRole('button', { name: 'Create account', exact: true }));

    const email = screen.getByLabelText('Email address');
    expect(screen.getByText('Enter your email address.')).toBeTruthy();
    expect(email.getAttribute('aria-invalid')).toBe('true');
    expect(email.getAttribute('aria-describedby')).toContain('email-error');
    expect(screen.getByText('Date of birth cannot be in the future.')).toBeTruthy();
    expect(mockRequest).not.toHaveBeenCalledWith('/api/auth/signup', expect.anything(), expect.anything());
  });
});