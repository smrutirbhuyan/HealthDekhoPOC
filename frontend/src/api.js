import axios from 'axios';

const client = axios.create({
  baseURL: import.meta.env.VITE_API_URL || '',
  headers: { 'Content-Type': 'application/json' },
});

const TOKEN_KEY = 'healthdekho.authToken';

export function saveAuthToken(token) {
  localStorage.setItem(TOKEN_KEY, token);
}

export function clearAuthToken() {
  localStorage.removeItem(TOKEN_KEY);
}

export async function request(path, credentials, config = {}) {
  const isLoginRequest = path === '/api/auth/login' || path === '/api/auth/signup';
  const token = isLoginRequest ? null : localStorage.getItem(TOKEN_KEY);
  try {
    const response = await client.request({
      url: path,
      ...config,
      headers: {
        ...config.headers,
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      auth: !token && credentials ? { username: credentials.email, password: credentials.password } : undefined,
    });
    return response.data;
  } catch (error) {
    if (error?.response?.status === 401) {
      if (token) window.dispatchEvent(new Event('healthdekho:auth-expired'));
      clearAuthToken();
    }
    throw error;
  }
}

export function errorMessage(error) {
  return error?.response?.data?.message || error?.response?.data?.detail || 'The request could not be completed.';
}

export function money(value) {
  return new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR', maximumFractionDigits: 2 }).format(Number(value || 0));
}

export function displayDate(value) {
  if (!value) return '—';
  return new Intl.DateTimeFormat('en-IN', { day: '2-digit', month: 'short', year: 'numeric' }).format(new Date(`${value}T00:00:00`));
}

export const api = {
  login: (data) => request('/api/auth/login', null, { method: 'POST', data }),
  signup: (data) => request('/api/auth/signup', null, { method: 'POST', data }),
  profile: () => request('/api/auth/me'),
  mine: () => request('/api/policies/mine'),
  availableProducts: () => request('/api/products/available'),
  registrationPreview: (productCode, startDate) => {
    const query = new URLSearchParams({ productCode });
    if (startDate) query.set('startDate', startDate);
    return request(`/api/policies/registration-preview?${query}`);
  },
  registerPolicy: (data) => request('/api/policies', null, { method: 'POST', data }),
  recommendations: (data) => request('/api/recommendations', null, { method: 'POST', data }),
  policy: (policyNumber) => request(`/api/policies/${encodeURIComponent(policyNumber)}`),
  installments: (policyNumber) => request(`/api/policies/${encodeURIComponent(policyNumber)}/installments`),
  pay: (policyNumber, data) => request(`/api/policies/${encodeURIComponent(policyNumber)}/payments`, null, { method: 'POST', data }),
  searchPolicies: (params) => {
    const query = new URLSearchParams({ page: String(params.page ?? 0), size: String(params.size ?? 20) });
    if (params.policyNumber?.trim()) query.set('policyNumber', params.policyNumber.trim());
    if (params.customerName?.trim()) query.set('customerName', params.customerName.trim());
    if (params.dateOfBirth) query.set('dateOfBirth', params.dateOfBirth);
    return request(`/api/policies/search?${query}`);
  },
};