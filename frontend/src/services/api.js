import axios from 'axios';

// Tokens live in HttpOnly cookies, so JavaScript never sees them.
// Axios copies the XSRF-TOKEN cookie into the X-XSRF-TOKEN header by default.
const api = axios.create({ baseURL: '/api', withCredentials: true });

const hasCsrfCookie = () => document.cookie.includes('XSRF-TOKEN=');

api.interceptors.request.use(async (config) => {
  if (config.method !== 'get' && !hasCsrfCookie()) await axios.get('/api/auth/csrf', { withCredentials: true });
  return config;
});

let refreshing = null;

api.interceptors.response.use((res) => res, async (error) => {
  const { config, response } = error;
  if (response?.status !== 401 || config._retried || config.url.startsWith('/auth/')) throw error;
  config._retried = true;
  // One shared refresh: parallel calls must not rotate the token twice.
  refreshing ??= api.post('/auth/refresh').finally(() => { refreshing = null; });
  try {
    await refreshing;
  } catch {
    window.dispatchEvent(new Event('auth:expired'));
    throw error;
  }
  return api(config);
});

export const errorMessage = (error) => {
  const data = error?.response?.data;
  const fields = data?.fieldErrors && Object.entries(data.fieldErrors).map(([k, v]) => `${k}: ${v}`).join('; ');
  return fields || data?.message || 'Cannot reach the server. Please try again.';
};

export const data = (promise) => promise.then((res) => res.data);

export async function download(url, filename, params) {
  const res = await api.get(url, { params, responseType: 'blob' });
  const link = document.createElement('a');
  link.href = URL.createObjectURL(res.data);
  link.download = filename;
  link.click();
  URL.revokeObjectURL(link.href);
}

export default api;
