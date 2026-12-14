import api, { data } from './api';

export const listAlerts = (params) => data(api.get('/fraud/alerts', { params }));
export const getAlert = (id) => data(api.get(`/fraud/alerts/${id}`));
export const setAlertStatus = (id, status, note) => data(api.patch(`/fraud/alerts/${id}/status`, { status, note }));
export const addNote = (id, note) => data(api.post(`/fraud/alerts/${id}/notes`, { note }));
export const decide = (id, action, note) => data(api.post(`/fraud/alerts/${id}/${action}`, { note }));
