'use client';

import Link from 'next/link';
import { useState } from 'react';
import AppHeader from '@/components/AppHeader';
import RequireRole from '@/components/RequireRole';
import { useCart } from '@/lib/cart';
import { MAX_PORTIONS } from '@/lib/constants';
import { formatCents } from '@/lib/money';

function CartContent() {
  const { lines, totalPortions, totalCents, updateQuantity, removeLine } = useCart();
  const [error, setError] = useState('');

  function changeQty(key: string, quantity: number) {
    setError('');
    const res = updateQuantity(key, quantity);
    if (!res.ok && res.message) setError(res.message);
  }

  const limitReached = totalPortions >= MAX_PORTIONS;

  return (
    <>
      <AppHeader />
      <div className="container" style={{ maxWidth: 880 }}>
        <h1>Shopping Cart</h1>
        {error && <div className="banner banner-danger">{error}</div>}
        {lines.length === 0 ? (
          <div className="card">
            <p>Your cart is empty.</p>
            <Link href="/menu" className="btn">
              Browse Today&apos;s Menu
            </Link>
          </div>
        ) : (
          <>
            <div className="card">
              {lines.map((line) => (
                <div className="cart-line" key={line.key}>
                  <img className="cart-thumb" src={line.imageUrl} alt={line.name} />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div style={{ fontWeight: 700 }}>{line.name}</div>
                    {line.options.length > 0 && (
                      <div className="small muted">
                        {line.options.map((o) => o.name).join(' + ')}
                      </div>
                    )}
                    <div className="small">
                      {formatCents(line.unitPriceCents)} each &middot; Subtotal:{' '}
                      <strong>{formatCents(line.unitPriceCents * line.quantity)}</strong>
                    </div>
                  </div>
                  <div className="qty-control">
                    <button
                      type="button"
                      className="qty-btn"
                      onClick={() => changeQty(line.key, line.quantity - 1)}
                      aria-label="Decrease quantity"
                    >
                      -
                    </button>
                    <span style={{ minWidth: 22, textAlign: 'center', fontWeight: 700 }}>
                      {line.quantity}
                    </span>
                    <button
                      type="button"
                      className="qty-btn"
                      onClick={() => changeQty(line.key, line.quantity + 1)}
                      disabled={limitReached}
                      title={
                        limitReached
                          ? `An order can contain at most ${MAX_PORTIONS} meal portions`
                          : undefined
                      }
                      aria-label="Increase quantity"
                    >
                      +
                    </button>
                  </div>
                  <button
                    type="button"
                    className="btn btn-secondary btn-small"
                    onClick={() => removeLine(line.key)}
                  >
                    Remove
                  </button>
                </div>
              ))}
              <div className="row-between" style={{ marginTop: 16 }}>
                <div className="small muted">
                  {totalPortions} / {MAX_PORTIONS} meal portions
                  {limitReached && ' — maximum reached for one order'}
                </div>
                <div style={{ fontSize: 20, fontWeight: 800 }}>
                  Total: {formatCents(totalCents)}
                </div>
              </div>
            </div>
            <div className="row-between" style={{ marginTop: 16 }}>
              <Link href="/menu" className="btn btn-secondary">
                Continue Shopping
              </Link>
              <Link href="/checkout" className="btn">
                Proceed to Checkout
              </Link>
            </div>
          </>
        )}
      </div>
    </>
  );
}

export default function CartPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <CartContent />
    </RequireRole>
  );
}
