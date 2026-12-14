import { AnimatePresence, motion } from 'framer-motion';
import { ArrowLeftRight, BarChart3, Bell, FileClock, LayoutDashboard, ListChecks, LogOut, Megaphone, Menu, Moon, PanelLeft, Send, ShieldAlert, ShieldCheck, Sun, UserCircle, Users, Wallet } from 'lucide-react';
import { useState } from 'react';
import { NavLink, useLocation, useNavigate, useOutlet } from 'react-router-dom';
import { useAuth } from '../../context/AuthContext';
import { useTheme } from '../../context/ThemeContext';
import NotificationBell from '../notifications/NotificationBell';

const MENUS = {
  CUSTOMER: [['/customer', 'Dashboard', LayoutDashboard], ['/customer/accounts', 'Accounts', Wallet], ['/customer/transfer', 'Transfer', Send],
    ['/customer/beneficiaries', 'Beneficiaries', Users], ['/customer/transactions', 'Transactions', ArrowLeftRight]],
  ADMIN: [['/admin', 'Overview', LayoutDashboard], ['/admin/users', 'Users & roles', Users], ['/admin/accounts', 'Accounts', Wallet],
    ['/admin/transactions', 'Transactions', ArrowLeftRight], ['/admin/rules', 'Fraud rules', ListChecks], ['/admin/reports', 'Reports', BarChart3],
    ['/admin/audit', 'Audit logs', FileClock], ['/admin/announcements', 'Announcements', Megaphone]],
  FRAUD_ANALYST: [['/analyst', 'Fraud overview', LayoutDashboard], ['/analyst/alerts', 'Alerts', ShieldAlert]],
};

export default function AppShell() {
  const { user, logout } = useAuth();
  const { theme, toggle } = useTheme();
  const { pathname } = useLocation();
  const outlet = useOutlet();
  const navigate = useNavigate();
  const [collapsed, setCollapsed] = useState(false);
  const [mobileOpen, setMobileOpen] = useState(false);
  const menu = [...(MENUS[user.roles[0]] || []), ['/notifications', 'Notifications', Bell], ['/profile', 'Profile & security', UserCircle]];

  return (
    <div className="flex min-h-screen">
      {mobileOpen && <button aria-label="Close menu" className="fixed inset-0 z-30 bg-black/40 lg:hidden" onClick={() => setMobileOpen(false)} />}
      <aside className={`fixed inset-y-0 left-0 z-40 flex flex-col bg-gradient-to-b from-navy-900 to-navy-950 p-3 text-white transition-all lg:sticky lg:top-0 lg:h-screen lg:translate-x-0 ${mobileOpen ? 'translate-x-0' : '-translate-x-full'} ${collapsed ? 'w-60 lg:w-[72px]' : 'w-60'}`}>
        <div className="mb-6 flex items-center gap-2 px-2 pt-2 text-lg font-bold">
          <ShieldCheck className="shrink-0 text-sky-400" />
          <span className={collapsed ? 'lg:hidden' : ''}>SecureBank</span>
        </div>
        <nav className="flex-1 space-y-1 overflow-y-auto" aria-label="Main">
          {menu.map(([to, text, Icon]) => (
            <NavLink key={to} to={to} end={to.split('/').length === 2} title={text} onClick={() => setMobileOpen(false)}
              className={({ isActive }) => `flex items-center gap-3 rounded-xl px-3 py-2.5 text-sm font-medium ${isActive ? 'bg-white/15' : 'text-slate-300 hover:bg-white/10'}`}>
              <Icon size={18} className="shrink-0" /><span className={collapsed ? 'lg:hidden' : ''}>{text}</span>
            </NavLink>
          ))}
        </nav>
        <button className="hidden items-center gap-3 rounded-xl px-3 py-2 text-sm text-slate-300 hover:bg-white/10 lg:flex" onClick={() => setCollapsed(!collapsed)} aria-label="Collapse sidebar">
          <PanelLeft size={18} />{!collapsed && 'Collapse'}
        </button>
      </aside>
      <div className="min-w-0 flex-1">
        <header className="sticky top-0 z-20 flex items-center gap-2 border-b border-slate-200 bg-white/80 px-4 py-3 backdrop-blur dark:border-white/10 dark:bg-navy-950/80">
          <button className="btn btn-secondary !px-2 lg:hidden" onClick={() => setMobileOpen(true)} aria-label="Open menu"><Menu size={18} /></button>
          <div className="flex-1" />
          <button className="btn btn-secondary !px-2" onClick={toggle} aria-label="Toggle dark mode" title="Toggle dark mode">{theme === 'dark' ? <Sun size={18} /> : <Moon size={18} />}</button>
          <NotificationBell />
          <span className="hidden text-sm font-semibold sm:block">{user.fullName}</span>
          <button className="btn btn-secondary !px-2" onClick={async () => { await logout(); navigate('/login'); }} aria-label="Sign out" title="Sign out"><LogOut size={18} /></button>
        </header>
        <main className="mx-auto max-w-7xl p-4 sm:p-6">
          <AnimatePresence mode="wait">
            <motion.div key={pathname} initial={{ opacity: 0, y: 8 }} animate={{ opacity: 1, y: 0 }} exit={{ opacity: 0, y: -8 }} transition={{ duration: 0.18 }}>
              {outlet}
            </motion.div>
          </AnimatePresence>
        </main>
      </div>
    </div>
  );
}
