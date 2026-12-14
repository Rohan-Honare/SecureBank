export const passwordChecks = (password) => [
  ['8 or more characters', password.length >= 8],
  ['Upper and lower case', /[a-z]/.test(password) && /[A-Z]/.test(password)],
  ['A number', /\d/.test(password)],
  ['A symbol', /[^A-Za-z0-9]/.test(password)],
];
export const strongPassword = (password) => passwordChecks(password).every(([, ok]) => ok) && password.length <= 64;
export const validAmount = (value) => /^\d{1,12}(\.\d{1,2})?$/.test(value) && Number(value) >= 1;
