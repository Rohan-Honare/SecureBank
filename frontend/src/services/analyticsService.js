import api, { data } from './api';

export const analytics = (path, params) => data(api.get(`/analytics/${path}`, { params }));
