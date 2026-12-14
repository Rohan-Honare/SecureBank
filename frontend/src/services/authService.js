import api, { data } from './api';

export const login = (body) => data(api.post('/auth/login', body));
export const register = (body) => data(api.post('/auth/register', body));
export const logout = () => api.post('/auth/logout');
export const getProfile = () => data(api.get('/profile'));
export const updateProfile = (body) => data(api.put('/profile', body));
export const changePassword = (body) => data(api.put('/profile/password', body));
export const loginHistory = () => data(api.get('/profile/login-history'));
