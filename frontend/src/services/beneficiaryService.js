import api, { data } from './api';

export const listBeneficiaries = () => data(api.get('/beneficiaries'));
export const addBeneficiary = (body) => data(api.post('/beneficiaries', body));
export const renameBeneficiary = (id, nickname) => data(api.put(`/beneficiaries/${id}`, { nickname }));
export const verifyBeneficiary = (id, password) => data(api.post(`/beneficiaries/${id}/verify`, { password }));
export const deleteBeneficiary = (id) => api.delete(`/beneficiaries/${id}`);
