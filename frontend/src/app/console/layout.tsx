'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { ReactNode } from 'react';
import RequireRole from '@/components/RequireRole';
import { useAuth } from '@/lib/auth';

const LINKS = [
  { href: '/console', label: 'Dashboard', exact: true },
  { href: '/console/dishes', label: 'Dishes' },
  { href: '/console/menu', label: 'Daily Menu' },
  { href: '/console/orders', label: 'Orders' },
];

function ConsoleShell({ children }: { children: ReactNode }) {
  const pathname = usePathname();
  const router = useRouter();
  const { user, logout } = useAuth();

  async function handleLogout() {
    await logout();
    router.replace('/login');
  }

  return (
    <div className="console-shell">
      <aside className="console-sidebar">
        <div className="brand">
          We<span>Box</span> Console
        </div>
        {LINKS.map((link) => {
          const active = link.exact ? pathname === link.href : pathname.startsWith(link.href);
          return (
            <Link
              key={link.href}
              href={link.href}
              className={`console-link ${active ? 'active' : ''}`}
            >
              {link.label}
            </Link>
          );
        })}
      </aside>
      <div className="console-main">
        <div className="console-topbar">
          {user && <span className="nav-user">{user.email} (Admin)</span>}
          <button className="btn btn-secondary btn-small" onClick={handleLogout}>
            Sign out
          </button>
        </div>
        <div className="console-content">{children}</div>
      </div>
    </div>
  );
}

export default function ConsoleLayout({ children }: { children: ReactNode }) {
  return (
    <RequireRole role="ADMIN">
      <ConsoleShell>{children}</ConsoleShell>
    </RequireRole>
  );
}
