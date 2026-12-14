import api, { data, download } from './api';

export const listAccounts = () => data(api.get('/accounts'));
export const openAccount = (type) => data(api.post('/accounts', { type }));
export const statement = (id, params) => data(api.get(`/accounts/${id}/statement`, { params }));
export const statementCsv = (id, params) => download(`/accounts/${id}/statement.csv`, 'statement.csv', params);
