'use client';

import Link from 'next/link';
import { useParams, useRouter } from 'next/navigation';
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

function OrderDetailContent() {
  const params = useParams<{ id: string }>();
  const router = useRouter();
  const [order, setOrder] = useState<Order | null>(null);
  const [error, setError] = useState('');
  const [loading, setLoading] = useState(true);
  const [cancelling, setCancelling] = useState(false);

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const data = await api.get<Order>(`/api/orders/${params.id}`);
      setOrder(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load order.');
    } finally {
      setLoading(false);
    }
  }, [params.id]);

  useEffect(() => {
    void load();
  }, [load]);

  async function cancelOrder() {
    if (!order) return;
    if (!window.confirm(`Cancel order ${order.orderNo}?`)) return;
    setCancelling(true);
    setError('');
    try {
      const updated = await api.post<Order>(`/api/orders/${order.id}/cancel`);
      setOrder(updated);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to cancel order.');
    } finally {
      setCancelling(false);
    }
  }

  return (
    <>
      <AppHeader />
      <div className="container" style={{ maxWidth: 820 }}>
        <div className="section-head">
          <h1>Order Details</h1>
          <Link href="/orders" className="btn btn-secondary btn-small">
            Back to My Orders
          </Link>
        </div>
        {error && <div className="banner banner-danger">{error}</div>}
        {loading && !order ? (
          <div className="card">Loading order...</div>
        ) : (
          order && (
            <>
              <div className="card">
                <div className="row-between">
                  <div>
                    <div style={{ fontWeight: 800, fontSize: 18 }}>{order.orderNo}</div>
                    <div className="small muted">Placed at {order.createdAt}</div>
                  </div>
                  {statusBadge(order.status)}
                </div>
                <div className="grid" style={{ gridTemplateColumns: '1fr 1fr', marginTop: 14 }}>
                  <div>
                    <div className="small muted">Delivery</div>
                    <div>
                      {order.deliveryDate} &middot; {order.mealPeriod}
                    </div>
                  </div>
                  <div>
                    <div className="small muted">Address</div>
                    <div>{order.address}</div>
                  </div>
                </div>
              </div>

              <div className="card">
                <h3>Items</h3>
                {order.items.map((item) => (
                  <div
                    className="row-between"
                    key={item.id}
                    style={{
                      padding: '10px 0',
                      borderBottom: '1px solid var(--border)',
                      alignItems: 'flex-start',
                    }}
                  >
                    <div>
                      <div style={{ fontWeight: 700 }}>
                        {item.dishName} &times; {item.quantity}
                      </div>
                      {item.options.length > 0 && (
                        <div className="small muted">
                          {item.options
                            .map((o) =>
                              o.priceDelta && o.priceDelta !== '0.00'
                                ? `${o.name} (+${formatPrice(o.priceDelta)})`
                                : o.name,
                            )
                            .join(' + ')}
                        </div>
                      )}
                      <div className="small muted">
                        Unit price {formatPrice(item.unitPrice)}
                        {item.optionsPrice !== '0.00' &&
                          ` (includes ${formatPrice(item.optionsPrice)} options)`}
                      </div>
                    </div>
                    <div style={{ fontWeight: 700 }}>{formatPrice(item.subtotal)}</div>
                  </div>
                ))}
                <div className="row-between" style={{ marginTop: 14, fontSize: 18, fontWeight: 800 }}>
                  <span>Total</span>
                  <span>{formatPrice(order.totalAmount)}</span>
                </div>
              </div>

              {order.status === 'Pending' && (
                <div style={{ marginTop: 16 }}>
                  <button className="btn btn-danger" onClick={cancelOrder} disabled={cancelling}>
                    {cancelling ? 'Cancelling...' : 'Cancel Order'}
                  </button>
                  <div className="small muted" style={{ marginTop: 6 }}>
                    Only orders in Pending status can be cancelled.
                  </div>
                </div>
              )}
            </>
          )
        )}
      </div>
    </>
  );
}

export default function OrderDetailPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <OrderDetailContent />
    </RequireRole>
  );
}
