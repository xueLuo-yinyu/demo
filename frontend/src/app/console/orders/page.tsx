'use client';

import { useCallback, useEffect, useState } from 'react';
import { api } from '@/lib/api';
import { ORDER_STATUSES } from '@/lib/constants';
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

export default function ConsoleOrdersPage() {
  const [orders, setOrders] = useState<Order[]>([]);
  const [status, setStatus] = useState('');
  const [date, setDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [busyId, setBusyId] = useState<number | null>(null);
  const [toast, setToast] = useState('');

  const load = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = new URLSearchParams();
      if (status) params.set('status', status);
      if (date) params.set('date', date);
      const qs = params.toString();
      const data = await api.get<Order[]>(`/api/admin/orders${qs ? `?${qs}` : ''}`);
      setOrders(data);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load orders.');
    } finally {
      setLoading(false);
    }
  }, [status, date]);

  useEffect(() => {
    void load();
  }, [load]);

  async function updateStatus(order: Order, nextStatus: string) {
    if (nextStatus === 'Cancelled' && !window.confirm(`Cancel order ${order.orderNo}?`)) return;
    setBusyId(order.id);
    setError('');
    try {
      await api.patch<Order>(`/api/admin/orders/${order.id}/status`, { status: nextStatus });
      setToast(`Order ${order.orderNo} updated to ${nextStatus}`);
      setTimeout(() => setToast(''), 2600);
      await load();
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to update order status.');
    } finally {
      setBusyId(null);
    }
  }

  return (
    <div>
      <div className="section-head">
        <div>
          <h1>Order Management</h1>
          <p className="muted" style={{ margin: 0 }}>
            Review incoming orders and update their status.
          </p>
        </div>
      </div>

      {error && <div className="banner banner-danger">{error}</div>}

      <div className="toolbar">
        <select className="select" value={status} onChange={(e) => setStatus(e.target.value)}>
          <option value="">All statuses</option>
          {ORDER_STATUSES.map((s) => (
            <option key={s} value={s}>
              {s}
            </option>
          ))}
        </select>
        <input
          className="input"
          type="date"
          value={date}
          onChange={(e) => setDate(e.target.value)}
        />
        {(status || date) && (
          <button
            className="btn btn-secondary btn-small"
            onClick={() => {
              setStatus('');
              setDate('');
            }}
          >
            Clear Filters
          </button>
        )}
      </div>

      <div className="card table-wrap">
        {loading ? (
          'Loading orders...'
        ) : orders.length === 0 ? (
          'No orders found.'
        ) : (
          <table>
            <thead>
              <tr>
                <th>Order No.</th>
                <th>Delivery</th>
                <th>Address</th>
                <th>Items</th>
                <th>Total</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              {orders.map((order) => (
                <tr key={order.id}>
                  <td style={{ fontWeight: 600 }}>{order.orderNo}</td>
                  <td>
                    {order.deliveryDate}
                    <div className="small muted">{order.mealPeriod}</div>
                  </td>
                  <td>{order.address}</td>
                  <td className="small">
                    {order.items.map((i) => `${i.dishName} x${i.quantity}`).join(', ')}
                  </td>
                  <td>{formatPrice(order.totalAmount)}</td>
                  <td>{statusBadge(order.status)}</td>
                  <td>
                    <div style={{ display: 'flex', gap: 6, flexWrap: 'wrap' }}>
                      {order.status === 'Pending' && (
                        <button
                          className="btn btn-small"
                          disabled={busyId === order.id}
                          onClick={() => updateStatus(order, 'Confirmed')}
                        >
                          Confirm
                        </button>
                      )}
                      {order.status === 'Confirmed' && (
                        <button
                          className="btn btn-small"
                          disabled={busyId === order.id}
                          onClick={() => updateStatus(order, 'Completed')}
                        >
                          Complete
                        </button>
                      )}
                      {(order.status === 'Pending' || order.status === 'Confirmed') && (
                        <button
                          className="btn btn-danger btn-small"
                          disabled={busyId === order.id}
                          onClick={() => updateStatus(order, 'Cancelled')}
                        >
                          Cancel
                        </button>
                      )}
                      {(order.status === 'Completed' || order.status === 'Cancelled') && (
                        <span className="small muted">No actions</span>
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}
