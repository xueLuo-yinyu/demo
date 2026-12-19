'use client';

import { usePathname, useRouter } from 'next/navigation';
import { ReactNode, useEffect } from 'react';
import { homeFor, useAuth } from '@/lib/auth';
import type { Role } from '@/lib/types';

interface Props {
  role?: Role;
  children: ReactNode;
}

export default function RequireRole({ role = 'EMPLOYEE', children }: Props) {
  const { user, loading } = useAuth();
  const router = useRouter();
  const pathname = usePathname();

  useEffect(() => {
    if (loading) return;
    if (!user) {
      router.replace('/login');
      return;
    }
    if (user.role !== role) {
      router.replace(homeFor(user.role));
    }
  }, [user, loading, role, router, pathname]);

  if (loading) {
    return <div className="container">Loading...</div>;
  }
  if (!user || user.role !== role) {
    return <div className="container">Redirecting...</div>;
  }
  return <>{children}</>;
}
