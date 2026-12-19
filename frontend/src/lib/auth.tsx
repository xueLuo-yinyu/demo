'use client';

import { createContext, useContext, useEffect, useMemo, useState, ReactNode } from 'react';
import { api, setToken } from './api';
import type { LoginResponse, Role, User } from './types';

interface AuthContextValue {
  user: User | null;
  loading: boolean;
  login: (email: string, password: string) => Promise<User>;
  register: (email: string, password: string) => Promise<User>;
  logout: () => Promise<void>;
  refresh: () => Promise<void>;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function homeFor(role: Role): string {
  return role === 'ADMIN' ? '/console' : '/menu';
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const [user, setUser] = useState<User | null>(null);
  const [loading, setLoading] = useState(true);

  async function refresh() {
    try {
      const me = await api.get<User>('/api/auth/me');
      setUser(me);
    } catch {
      setUser(null);
    } finally {
      setLoading(false);
    }
  }

  useEffect(() => {
    if (typeof window !== 'undefined' && !window.localStorage.getItem('webox_token')) {
      setLoading(false);
      return;
    }
    void refresh();
  }, []);

  async function login(email: string, password: string): Promise<User> {
    const res = await api.post<LoginResponse>('/api/auth/login', { email, password });
    setToken(res.token);
    setUser(res.user);
    return res.user;
  }

  async function register(email: string, password: string): Promise<User> {
    await api.post<User>('/api/auth/register', { email, password });
    return login(email, password);
  }

  async function logout() {
    try {
      await api.post('/api/auth/logout');
    } catch {
      // ignore network/logout errors
    }
    setToken(null);
    setUser(null);
  }

  const value = useMemo(
    () => ({ user, loading, login, register, logout, refresh }),
    [user, loading],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) throw new Error('useAuth must be used within AuthProvider');
  return ctx;
}
