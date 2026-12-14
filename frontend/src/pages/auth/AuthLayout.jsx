import { motion } from 'framer-motion';
import { ShieldCheck } from 'lucide-react';

export default function AuthLayout({ title, children }) {
  return (
    <div className="flex min-h-screen items-center justify-center bg-gradient-to-br from-navy-950 via-navy-800 to-navy-500 p-4">
      <motion.div initial={{ opacity: 0, y: 20 }} animate={{ opacity: 1, y: 0 }}
        className="w-full max-w-md rounded-3xl border border-white/20 bg-white/95 p-8 shadow-2xl backdrop-blur dark:bg-navy-900/90">
        <div className="mb-1 flex items-center gap-2 text-navy-700 dark:text-sky-300"><ShieldCheck /><strong>SecureBank</strong></div>
        <h1 className="mb-6 text-2xl font-bold">{title}</h1>
        {children}
      </motion.div>
    </div>
  );
}
