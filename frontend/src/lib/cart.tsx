'use client';

import { createContext, useCallback, useContext, useEffect, useMemo, useState, ReactNode } from 'react';
import { MAX_PORTIONS } from './constants';
import { useAuth } from './auth';

export interface CartOption {
  id: number;
  name: string;
  priceDeltaCents: number;
}

export interface CartLine {
  key: string;
  dishId: number;
  name: string;
  imageUrl: string;
  basePriceCents: number;
  optionIds: number[];
  options: CartOption[];
  unitPriceCents: number;
  quantity: number;
}

export interface AddToCartInput {
  dishId: number;
  name: string;
  imageUrl: string;
  basePriceCents: number;
  options: CartOption[];
  quantity: number;
}

interface CartContextValue {
  lines: CartLine[];
  totalPortions: number;
  totalCents: number;
  addLine: (input: AddToCartInput) => { ok: boolean; message?: string };
  updateQuantity: (key: string, quantity: number) => { ok: boolean; message?: string };
  removeLine: (key: string) => void;
  clearCart: () => void;
}

const CartContext = createContext<CartContextValue | null>(null);

function storageKey(userId: number) {
  return `webox_cart_${userId}`;
}

function lineKey(dishId: number, optionIds: number[]) {
  return `${dishId}:${[...optionIds].sort((a, b) => a - b).join(',')}`;
}

export function CartProvider({ children }: { children: ReactNode }) {
  const { user, loading } = useAuth();
  const [lines, setLines] = useState<CartLine[]>([]);
  const [loadedFor, setLoadedFor] = useState<number | null>(null);

  useEffect(() => {
    if (loading) return;
    if (!user) {
      setLines([]);
      setLoadedFor(null);
      return;
    }
    try {
      const raw = window.localStorage.getItem(storageKey(user.id));
      const parsed = raw ? (JSON.parse(raw) as CartLine[]) : [];
      setLines(Array.isArray(parsed) ? parsed : []);
    } catch {
      setLines([]);
    }
    setLoadedFor(user.id);
  }, [user, loading]);

  const persist = useCallback(
    (next: CartLine[]) => {
      setLines(next);
      if (user) {
        window.localStorage.setItem(storageKey(user.id), JSON.stringify(next));
      }
    },
    [user],
  );

  const totalPortions = useMemo(() => lines.reduce((sum, line) => sum + line.quantity, 0), [lines]);
  const totalCents = useMemo(
    () => lines.reduce((sum, line) => sum + line.unitPriceCents * line.quantity, 0),
    [lines],
  );

  function addLine(input: AddToCartInput) {
    if (loadedFor === null && user) {
      return { ok: false, message: 'Cart is still loading. Please try again.' };
    }
    const optionIds = input.options.map((o) => o.id);
    const key = lineKey(input.dishId, optionIds);
    const existing = lines.find((l) => l.key === key);
    const currentQty = existing ? existing.quantity : 0;
    if (!existing && totalPortions + input.quantity > MAX_PORTIONS) {
      return {
        ok: false,
        message: `An order can contain at most ${MAX_PORTIONS} meal portions. You already have ${totalPortions} in your cart.`,
      };
    }
    if (existing && totalPortions + input.quantity > MAX_PORTIONS) {
      return {
        ok: false,
        message: `An order can contain at most ${MAX_PORTIONS} meal portions. You already have ${totalPortions} in your cart.`,
      };
    }
    const unitPriceCents =
      input.basePriceCents + input.options.reduce((sum, o) => sum + o.priceDeltaCents, 0);
    if (existing) {
      persist(
        lines.map((l) =>
          l.key === key ? { ...l, quantity: currentQty + input.quantity } : l,
        ),
      );
    } else {
      persist([
        ...lines,
        {
          key,
          dishId: input.dishId,
          name: input.name,
          imageUrl: input.imageUrl,
          basePriceCents: input.basePriceCents,
          optionIds: [...optionIds].sort((a, b) => a - b),
          options: input.options,
          unitPriceCents,
          quantity: input.quantity,
        },
      ]);
    }
    return { ok: true };
  }

  function updateQuantity(key: string, quantity: number) {
    const target = lines.find((l) => l.key === key);
    if (!target) return { ok: false, message: 'Item not found' };
    if (quantity < 1) {
      removeLine(key);
      return { ok: true };
    }
    if (quantity > MAX_PORTIONS) {
      return { ok: false, message: `An order can contain at most ${MAX_PORTIONS} meal portions.` };
    }
    const others = totalPortions - target.quantity;
    if (others + quantity > MAX_PORTIONS) {
      return {
        ok: false,
        message: `An order can contain at most ${MAX_PORTIONS} meal portions in total.`,
      };
    }
    persist(lines.map((l) => (l.key === key ? { ...l, quantity } : l)));
    return { ok: true };
  }

  function removeLine(key: string) {
    persist(lines.filter((l) => l.key !== key));
  }

  function clearCart() {
    persist([]);
  }

  const value = useMemo(
    () => ({ lines, totalPortions, totalCents, addLine, updateQuantity, removeLine, clearCart }),
    [lines, totalPortions, totalCents, user, loadedFor],
  );

  return <CartContext.Provider value={value}>{children}</CartContext.Provider>;
}

export function useCart(): CartContextValue {
  const ctx = useContext(CartContext);
  if (!ctx) throw new Error('useCart must be used within CartProvider');
  return ctx;
}
