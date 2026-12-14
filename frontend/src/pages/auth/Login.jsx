import { useState } from 'react';
import { Link } from 'react-router-dom';
import { Button, ErrorState } from '../../components/common/ui';
import { Input, PasswordInput } from '../../components/forms/fields';
import { useAuth } from '../../context/AuthContext';
import { errorMessage } from '../../services/api';
import AuthLayout from './AuthLayout';

export default function Login() {
  const { login } = useAuth();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      await login(form); // the route redirects by role once the user is set
    } catch (err) {
      setError(errorMessage(err));
      setBusy(false);
    }
  };

  return (
    <AuthLayout title="Sign in">
      <form onSubmit={submit} className="space-y-4">
        {error && <ErrorState message={error} />}
        <Input label="Email" type="email" autoComplete="username" required value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} />
        <PasswordInput autoComplete="current-password" required value={form.password} onChange={(e) => setForm({ ...form, password: e.target.value })} />
        <Button type="submit" loading={busy} className="w-full">Sign in</Button>
        <p className="text-center text-sm">New here? <Link className="font-semibold text-navy-500 dark:text-sky-300" to="/register">Create an account</Link></p>
      </form>
    </AuthLayout>
  );
}
