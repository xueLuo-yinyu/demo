'use client';

import Link from 'next/link';
import { useRouter } from 'next/navigation';
import { useCallback, useEffect, useRef, useState } from 'react';
import AppHeader from '@/components/AppHeader';
import RequireRole from '@/components/RequireRole';
import { api, ApiError } from '@/lib/api';
import { useCart } from '@/lib/cart';
import { MEAL_PERIODS } from '@/lib/constants';
import { formatCents, parseCents } from '@/lib/money';
import type { CheckoutInfo, InsufficientStockData, Order, StockShortage } from '@/lib/types';

function todayString() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function newKey(): string {
  if (typeof crypto !== 'undefined' && typeof crypto.randomUUID === 'function') {
    return crypto.randomUUID();
  }
  return `key-${Date.now()}-${Math.random().toString(36).slice(2, 12)}`;
}

function CheckoutContent() {
  const router = useRouter();
  const { lines, totalPortions, totalCents, clearCart } = useCart();
  const [date, setDate] = useState(todayString());
  const [meal, setMeal] = useState('Lunch');
  const [info, setInfo] = useState<CheckoutInfo | null>(null);
  const [infoLoading, setInfoLoading] = useState(true);
  const [address, setAddress] = useState('');
  const [error, setError] = useState('');
  const [shortages, setShortages] = useState<StockShortage[]>([]);
  const [submitting, setSubmitting] = useState(false);
  const idempotencyKey = useRef<string>('');

  if (!idempotencyKey.current) {
    idempotencyKey.current = newKey();
  }

  const loadInfo = useCallback(async (selectedDate: string, selectedMeal: string) => {
    setInfoLoading(true);
    try {
      const params = new URLSearchParams({ date: selectedDate, meal: selectedMeal });
      const data = await api.get<CheckoutInfo>(`/api/orders/checkout-info?${params.toString()}`);
      setInfo(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load checkout information.');
    } finally {
      setInfoLoading(false);
    }
  }, []);

  useEffect(() => {
    setError('');
    setShortages([]);
    void loadInfo(date, meal);
  }, [date, meal, loadInfo]);

  useEffect(() => {
    if (info && info.addresses.length > 0 && !address) {
      setAddress(info.addresses[0]);
    }
  }, [info, address]);

  async function handleSubmit() {
    setError('');
    setShortages([]);
    const trimmedAddress = address.trim();
    if (!trimmedAddress) {
      setError('Please enter a delivery address.');
      return;
    }
    if (trimmedAddress.length > 200) {
      setError('Address must be at most 200 characters.');
      return;
    }
    if (lines.length === 0) {
      setError('Your cart is empty.');
      return;
    }
    setSubmitting(true);
    try {
      const order = await api.post<Order>('/api/orders', {
        idempotencyKey: idempotencyKey.current,
        deliveryDate: date,
        mealPeriod: meal,
        address: trimmedAddress,
        items: lines.map((line) => ({
          dishId: line.dishId,
          optionIds: line.optionIds,
          quantity: line.quantity,
        })),
      });
      clearCart();
      router.push(`/order-success?id=${order.id}`);
    } catch (err) {
      if (err instanceof ApiError && err.code === 'INSUFFICIENT_STOCK') {
        const data = err.data as InsufficientStockData | null;
        const items = Array.isArray(data?.items) ? data.items : [];
        setShortages(items);
        setError(items.length > 0 ? '' : err.message);
      } else {
        setShortages([]);
        setError(err instanceof Error ? err.message : 'Failed to place order. Please try again.');
      }
    } finally {
      setSubmitting(false);
    }
  }

  const budgetMaxCents = info?.budgetMax ? parseCents(info.budgetMax) : null;
  const overBudget = budgetMaxCents !== null && totalCents > budgetMaxCents;

  if (lines.length === 0) {
    return (
      <>
        <AppHeader />
        <div className="container" style={{ maxWidth: 880 }}>
          <h1>Checkout</h1>
          <div className="card">
            <p>Your cart is empty. Add some dishes before checking out.</p>
            <Link href="/menu" className="btn">
              Browse Today&apos;s Menu
            </Link>
          </div>
        </div>
      </>
    );
  }

  return (
    <>
      <AppHeader />
      <div className="container" style={{ maxWidth: 960 }}>
        <h1>Checkout</h1>
        {shortages.length > 0 && (
          <div className="banner banner-danger">
            <div style={{ fontWeight: 700, marginBottom: 6 }}>
              Some dishes no longer have enough stock. Please adjust your cart and resubmit:
            </div>
            <ul style={{ margin: '0 0 10px', paddingLeft: 20 }}>
              {shortages.map((shortage) => (
                <li key={shortage.dishId}>
                  {shortage.dishName}: requested {shortage.requestedQuantity}, only{' '}
                  {shortage.remainingStock} left
                </li>
              ))}
            </ul>
            <Link href="/cart" className="btn btn-small">
              Back to Cart to Adjust
            </Link>
          </div>
        )}
        {error && <div className="banner banner-danger">{error}</div>}

        <div className="grid" style={{ gridTemplateColumns: 'minmax(0, 1.4fr) minmax(0, 1fr)' }}>
          <div>
            <div className="card">
              <h3>Order Items</h3>
              {lines.map((line) => (
                <div className="cart-line" key={line.key} style={{ alignItems: 'flex-start' }}>
                  <img className="cart-thumb" src={line.imageUrl} alt={line.name} />
                  <div style={{ flex: 1 }}>
                    <div style={{ fontWeight: 700 }}>
                      {line.name} &times; {line.quantity}
                    </div>
                    {line.options.length > 0 && (
                      <div className="small muted">
                        {line.options.map((o) => o.name).join(' + ')}
                      </div>
                    )}
                    <div className="small muted">{formatCents(line.unitPriceCents)} each</div>
                  </div>
                  <div style={{ fontWeight: 700 }}>
                    {formatCents(line.unitPriceCents * line.quantity)}
                  </div>
                </div>
              ))}
              <div className="row-between" style={{ marginTop: 14 }}>
                <span className="small muted">
                  {totalPortions} portion(s) &middot; max 5 per order
                </span>
                <span style={{ fontSize: 19, fontWeight: 800 }}>
                  Total: {formatCents(totalCents)}
                </span>
              </div>
            </div>

            <div className="card">
              <h3>Delivery Details</h3>
              <div className="form-row">
                <div className="field">
                  <label htmlFor="deliveryDate">Delivery date</label>
                  <input
                    id="deliveryDate"
                    className="input"
                    type="date"
                    value={date}
                    onChange={(e) => setDate(e.target.value)}
                  />
                </div>
                <div className="field">
                  <label>Meal period</label>
                  <div className="filter-chips">
                    {MEAL_PERIODS.map((m) => (
                      <button
                        key={m}
                        type="button"
                        className={`chip ${meal === m ? 'active' : ''}`}
                        onClick={() => setMeal(m)}
                      >
                        {m}
                      </button>
                    ))}
                  </div>
                </div>
              </div>

              {infoLoading ? (
                <div className="small muted">Checking cutoff schedule...</div>
              ) : (
                info && (
                  <>
                    {info.autoSwitched && (
                      <div className="banner banner-warning">
                        {meal} on {date} has passed its cutoff time (Lunch 10:00, Dinner 15:00). Your
                        order will be scheduled for <strong>{info.effectiveMeal}</strong> on{' '}
                        <strong>{info.effectiveDate}</strong>.
                      </div>
                    )}
                    <div className="banner banner-info">
                      Scheduled delivery: <strong>{info.effectiveMeal}</strong> on{' '}
                      <strong>{info.effectiveDate}</strong>
                    </div>
                  </>
                )
              )}

              {info && info.addresses.length > 0 && (
                <div className="field">
                  <label htmlFor="savedAddress">Saved addresses</label>
                  <select
                    id="savedAddress"
                    className="select"
                    value={info.addresses.includes(address) ? address : ''}
                    onChange={(e) => {
                      if (e.target.value) setAddress(e.target.value);
                    }}
                  >
                    <option value="">Enter a new address below</option>
                    {info.addresses.map((a) => (
                      <option key={a} value={a}>
                        {a}
                      </option>
                    ))}
                  </select>
                </div>
              )}
              <div className="field">
                <label htmlFor="address">Delivery address</label>
                <input
                  id="address"
                  className="input"
                  placeholder="e.g. Building A, Floor 3"
                  maxLength={200}
                  value={address}
                  onChange={(e) => setAddress(e.target.value)}
                />
              </div>
            </div>
          </div>

          <div>
            <div className="card">
              <h3>Summary</h3>
              {overBudget && info?.budgetMax && (
                <div className="banner banner-warning">
                  Your cart total {formatCents(totalCents)} exceeds your single-meal budget limit of{' '}
                  {formatCents(budgetMaxCents as number)}. You can still place this order.
                </div>
              )}
              {info?.existingOrder && (
                <div className="banner banner-warning">
                  You already have an active {info.effectiveMeal} order for {info.effectiveDate}
                  : <strong>{info.existingOrder.orderNo}</strong> ({info.existingOrder.status}).
                </div>
              )}
              <div className="row-between" style={{ marginBottom: 8 }}>
                <span>Items ({totalPortions})</span>
                <span>{formatCents(totalCents)}</span>
              </div>
              <div className="row-between" style={{ fontWeight: 800, fontSize: 18 }}>
                <span>Total</span>
                <span>{formatCents(totalCents)}</span>
              </div>
              <div style={{ marginTop: 16 }}>
                {info?.existingOrder ? (
                  <Link
                    href={`/orders/${info.existingOrder.id}`}
                    className="btn btn-block"
                  >
                    View Existing Order
                  </Link>
                ) : (
                  <button
                    className="btn btn-block"
                    onClick={handleSubmit}
                    disabled={submitting || infoLoading}
                  >
                    {submitting ? 'Placing order...' : 'Place Order'}
                  </button>
                )}
              </div>
              <div style={{ marginTop: 10 }}>
                <Link href="/cart" className="btn btn-secondary btn-block">
                  Back to Cart
                </Link>
              </div>
            </div>
          </div>
        </div>
      </div>
    </>
  );
}

export default function CheckoutPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <CheckoutContent />
    </RequireRole>
  );
}
