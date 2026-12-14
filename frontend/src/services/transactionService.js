import api, { data, download } from './api';

export const listTransactions = (params) => data(api.get('/transactions', { params }));
export const exportTransactions = (params) => download('/transactions/export.csv', 'transactions.csv', params);
export const submitTransfer = (body, key) => data(api.post('/transfers', body, { headers: { 'Idempotency-Key': key } }));
export const transferStatus = (ref) => data(api.get(`/transfers/${ref}`));
export const verifyTransfer = (ref, password) => data(api.post(`/transfers/${ref}/verify`, { password }));
