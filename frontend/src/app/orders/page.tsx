'use client';

import Link from 'next/link';
import { useCallback, useEffect, useState } from 'react';
import AppHeader from '@/components/AppHeader';
import RequireRole from '@/components/RequireRole';
import { api } from '@/lib/api';
import { formatPrice } from '@/lib/money';
import type { Order } from '@/lib/types';

function statusBadge(status: string) {
  const cls =
    status === 'Pending'
      ? 'badge-orange'
      : status === 'Confirmed'
      ? 'badge-green'
      : status === 'Completed'
      ? 'badge'
      : 'badge-red';
  return <span className={`badge ${cls}`}>{status}</span>;
}

function OrdersContent() {
  const [orders, setOrders] = useState<Order[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busyId, setBusyId] = useState<number | null>(null);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await api.get<Order[]>('/api/orders');
      setOrders(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load orders.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  async function cancelOrder(order: Order) {
    if (!window.confirm(`Cancel order ${order.orderNo}?`)) return;
    setBusyId(order.id);
    setError('');
    try {
      await api.post<Order>(`/api/orders/${order.id}/cancel`);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to cancel order.');
    } finally {
      setBusyId(null);
    }
  }

  return (
    <>
      <AppHeader />
      <div className="container" style={{ maxWidth: 960 }}>
        <div className="section-head">
          <h1>My Orders</h1>
          <Link href="/menu" className="btn btn-secondary btn-small">
            Order More
          </Link>
        </div>
        {error && <div className="banner banner-danger">{error}</div>}
        {loading ? (
          <div className="card">Loading orders...</div>
        ) : orders.length === 0 ? (
          <div className="card">
            <p>You have no orders yet.</p>
            <Link href="/menu" className="btn">
              Browse Today&apos;s Menu
            </Link>
          </div>
        ) : (
          orders.map((order) => (
            <div className="card" key={order.id}>
              <div className="row-between">
                <div>
                  <div style={{ fontWeight: 700 }}>{order.orderNo}</div>
                  <div className="small muted">
                    {order.deliveryDate} &middot; {order.mealPeriod} &middot; {order.address}
                  </div>
                </div>
                <div style={{ display: 'flex', gap: 10, alignItems: 'center', flexWrap: 'wrap' }}>
                  {statusBadge(order.status)}
                  <span style={{ fontWeight: 800 }}>{formatPrice(order.totalAmount)}</span>
                </div>
              </div>
              <div className="small muted" style={{ marginTop: 8 }}>
                {order.items
                  .map((item) => `${item.dishName} x${item.quantity}`)
                  .join(', ')}
              </div>
              <div style={{ marginTop: 12, display: 'flex', gap: 8, flexWrap: 'wrap' }}>
                <Link href={`/orders/${order.id}`} className="btn btn-secondary btn-small">
                  View Details
                </Link>
                {order.status === 'Pending' && (
                  <button
                    className="btn btn-danger btn-small"
                    disabled={busyId === order.id}
                    onClick={() => cancelOrder(order)}
                  >
                    {busyId === order.id ? 'Cancelling...' : 'Cancel Order'}
                  </button>
                )}
              </div>
            </div>
          ))
        )}
      </div>
    </>
  );
}

export default function OrdersPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <OrdersContent />
    </RequireRole>
  );
}
