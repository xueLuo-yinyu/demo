'use client';

import Link from 'next/link';
import { usePathname, useRouter } from 'next/navigation';
import { useAuth } from '@/lib/auth';
import { useCart } from '@/lib/cart';

export default function AppHeader() {
  const pathname = usePathname();
  const router = useRouter();
  const { user, logout } = useAuth();
  const { totalPortions } = useCart();

  async function handleLogout() {
    await logout();
    router.replace('/login');
  }

  function linkClass(href: string) {
    return pathname === href || pathname.startsWith(`${href}/`) ? 'nav-link active' : 'nav-link';
  }

  return (
    <header className="topbar">
      <div className="topbar-inner">
        <Link href="/menu" className="brand" style={{ textDecoration: 'none' }}>
          We<span>Box</span>
        </Link>
        <nav className="nav-links">
          <Link href="/menu" className={linkClass('/menu')}>
            Menu
          </Link>
          <Link href="/orders" className={linkClass('/orders')}>
            My Orders
          </Link>
          <Link href="/cart" className={linkClass('/cart')}>
            Cart
            {totalPortions > 0 && <span className="cart-badge">{totalPortions}</span>}
          </Link>
          <Link href="/settings" className={linkClass('/settings')}>
            Settings
          </Link>
        </nav>
        <div className="nav-spacer" />
        {user && <span className="nav-user">{user.email}</span>}
        <button className="btn btn-secondary btn-small" onClick={handleLogout}>
          Sign out
        </button>
      </div>
    </header>
  );
}
