import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Button, ErrorState } from '../../components/common/ui';
import { Input, PasswordInput } from '../../components/forms/fields';
import PasswordStrength from '../../components/forms/PasswordStrength';
import { useAuth } from '../../context/AuthContext';
import { errorMessage } from '../../services/api';
import { strongPassword } from '../../utils/validators';
import AuthLayout from './AuthLayout';

export default function Register() {
  const { register } = useAuth();
  const [form, setForm] = useState({ fullName: '', email: '', phone: '', password: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const field = (name) => ({ required: true, value: form[name], onChange: (e) => setForm({ ...form, [name]: e.target.value }) });

  const submit = async (e) => {
    e.preventDefault();
    if (!strongPassword(form.password)) return setError('Choose a password that meets all four conditions.');
    setBusy(true);
    try {
      await register(form);
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
    return null;
  };

  return (
    <AuthLayout title="Create your account">
      <form onSubmit={submit} className="space-y-3">
        {error && <ErrorState message={error} />}
        <Input label="Full name" maxLength={120} {...field('fullName')} />
        <Input label="Email" type="email" {...field('email')} />
        <Input label="Phone (10 digits)" pattern="\d{10}" inputMode="numeric" {...field('phone')} />
        <PasswordInput autoComplete="new-password" {...field('password')} />
        <PasswordStrength password={form.password} />
        <Button type="submit" loading={busy} className="w-full">Register</Button>
        <p className="text-center text-sm">Have an account? <Link className="font-semibold text-navy-500 dark:text-sky-300" to="/login">Sign in</Link></p>
      </form>
    </AuthLayout>
  );
}
