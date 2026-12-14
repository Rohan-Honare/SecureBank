import api, { data } from './api';

const admin = {
  users: (params) => data(api.get('/admin/users', { params })),
  createStaff: (body) => data(api.post('/admin/users', body)),
  setActive: (id, active) => data(api.patch(`/admin/users/${id}/status`, { active })),
  setRole: (id, role) => data(api.put(`/admin/users/${id}/roles`, { role })),
  setLimit: (id, dailyLimit) => api.put(`/admin/users/${id}/daily-limit`, { dailyLimit }),
  accounts: (params) => data(api.get('/admin/accounts', { params })),
  setAccountStatus: (id, status) => api.patch(`/admin/accounts/${id}/status`, { status }),
  teller: (id, kind, body, key) => data(api.post(`/admin/accounts/${id}/${kind}`, body, { headers: { 'Idempotency-Key': key } })),
  transactions: (params) => data(api.get('/admin/transactions', { params })),
  rules: () => data(api.get('/admin/fraud-rules')),
  updateRule: (id, body) => data(api.put(`/admin/fraud-rules/${id}`, body)),
  settings: () => data(api.get('/admin/settings')),
  updateSettings: (body) => data(api.put('/admin/settings', body)),
  auditLogs: (params) => data(api.get('/admin/audit-logs', { params })),
  announce: (body) => data(api.post('/admin/announcements', body)),
  queue: () => data(api.get('/admin/system/queue')),
};

export default admin;
