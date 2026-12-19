'use client';

import Link from 'next/link';
import { useSearchParams } from 'next/navigation';
import { Suspense, useEffect, useState } from 'react';
import AppHeader from '@/components/AppHeader';
import RequireRole from '@/components/RequireRole';
import { api } from '@/lib/api';
import { formatPrice } from '@/lib/money';
import type { Order } from '@/lib/types';

function OrderSuccessContent() {
  const searchParams = useSearchParams();
  const id = searchParams.get('id');
  const [order, setOrder] = useState<Order | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!id) {
      setError('Order not found.');
      return;
    }
    api
      .get<Order>(`/api/orders/${id}`)
      .then(setOrder)
      .catch((err) => setError(err instanceof Error ? err.message : 'Failed to load order.'));
  }, [id]);

  return (
    <>
      <AppHeader />
      <div className="container" style={{ maxWidth: 720 }}>
        {error && <div className="banner banner-danger">{error}</div>}
        {!order && !error && <div className="card">Loading order...</div>}
        {order && (
          <div className="card">
            <div className="banner banner-info">
              Your order has been placed successfully!
            </div>
            <h1>Order Confirmed</h1>
            <p>
              <strong>Order number:</strong> {order.orderNo}
            </p>
            <p>
              <strong>Estimated delivery:</strong> {order.deliveryDate} &middot; {order.mealPeriod}
            </p>
            <p>
              <strong>Delivery address:</strong> {order.address}
            </p>
            <p>
              <strong>Total:</strong> {formatPrice(order.totalAmount)}
            </p>
            <p>
              <strong>Status:</strong> <span className="badge badge-orange">{order.status}</span>
            </p>
            <div className="row-between" style={{ marginTop: 18 }}>
              <Link href="/orders" className="btn">
                View My Orders
              </Link>
              <Link href="/menu" className="btn btn-secondary">
                Back to Menu
              </Link>
            </div>
          </div>
        )}
      </div>
    </>
  );
}

export default function OrderSuccessPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <Suspense fallback={<div className="container">Loading...</div>}>
        <OrderSuccessContent />
      </Suspense>
    </RequireRole>
  );
}
