const API_BASE_URL = process.env.REACT_APP_API_BASE_URL ?? 'http://localhost:5000';
const AUTH_TOKEN_KEY = 'aaltareeq_admin_token';
const AUTH_EXPIRED_EVENT = 'aaltareeq-admin-auth-expired';

let authToken = null;

export function setAuthToken(token) {
  authToken = token;
}

export async function api(path, options = {}) {
  const headers = {
    Accept: 'application/json',
    ...(options.body ? { 'Content-Type': 'application/json' } : {}),
    ...(authToken ? { Authorization: `Bearer ${authToken}` } : {})
  };

  const response = await fetch(`${API_BASE_URL}${path}`, {
    method: options.method ?? 'GET',
    headers,
    body: options.body ? JSON.stringify(options.body) : undefined
  });

  if (!response.ok) {
    const message = await response.text();
    if (response.status === 401 && authToken) {
      setAuthToken(null);
      localStorage.removeItem(AUTH_TOKEN_KEY);
      window.dispatchEvent(new Event(AUTH_EXPIRED_EVENT));
    }

    throw new Error(message || `Request failed with status ${response.status}`);
  }

  if (response.status === 204) {
    return null;
  }

  return response.json();
}

export { AUTH_EXPIRED_EVENT, AUTH_TOKEN_KEY };
