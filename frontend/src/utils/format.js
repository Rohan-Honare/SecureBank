// Display only. All arithmetic on money happens on the server.
export const money = (value) => new Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' }).format(Number(value ?? 0));
export const number = (value) => new Intl.NumberFormat('en-IN').format(Number(value ?? 0));
export const dateTime = (value) => (value ? new Date(value).toLocaleString('en-IN', { dateStyle: 'medium', timeStyle: 'short' }) : '-');
export const label = (value) => String(value ?? '').replaceAll('_', ' ').toLowerCase().replace(/^\w/, (c) => c.toUpperCase());
export const isoDate = (date) => new Intl.DateTimeFormat('en-CA', { timeZone: 'Asia/Kolkata' }).format(date);
export const daysAgo = (days) => isoDate(new Date(Date.now() - (days - 1) * 86400000));
export const newKey = () => (crypto.randomUUID ? crypto.randomUUID() : `${Date.now()}-${Math.random().toString(36).slice(2)}`);
