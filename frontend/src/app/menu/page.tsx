'use client';

import Link from 'next/link';
import { useCallback, useEffect, useRef, useState } from 'react';
import AppHeader from '@/components/AppHeader';
import AiAssistant from '@/components/AiAssistant';
import DishModal from '@/components/DishModal';
import RequireRole from '@/components/RequireRole';
import { api, ApiError } from '@/lib/api';
import { useAuth } from '@/lib/auth';
import { CATEGORIES } from '@/lib/constants';
import { formatPrice } from '@/lib/money';
import { streamSse } from '@/lib/sse';
import type { MenuItem, MenuResponse, Preference, StockSnapshot } from '@/lib/types';

function todayString() {
  const now = new Date();
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

function MenuContent() {
  const { user } = useAuth();
  const [items, setItems] = useState<MenuItem[]>([]);
  const [menuDate, setMenuDate] = useState('');
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [keyword, setKeyword] = useState('');
  const [categories, setCategories] = useState<string[]>([]);
  const [recommended, setRecommended] = useState(false);
  const [pref, setPref] = useState<Preference | null>(null);
  const [selectedDishId, setSelectedDishId] = useState<number | null>(null);
  const [toast, setToast] = useState('');
  const toastTimer = useRef<ReturnType<typeof setTimeout> | null>(null);

  const showToast = useCallback((message: string) => {
    setToast(message);
    if (toastTimer.current) clearTimeout(toastTimer.current);
    toastTimer.current = setTimeout(() => setToast(''), 2600);
  }, []);

  useEffect(() => {
    api
      .get<Preference>('/api/preferences')
      .then((data) => {
        setPref(data);
        setRecommended(data.recommendEnabled);
      })
      .catch(() => setPref(null));
  }, [user?.id]);

  useEffect(() => {
    let stopped = false;
    let controller: AbortController | null = null;
    let reconnectTimer: ReturnType<typeof setTimeout> | null = null;

    async function connect() {
      if (stopped) return;
      const localController = new AbortController();
      controller = localController;
      try {
        await streamSse(
          `/api/menu/stock/stream?date=${encodeURIComponent(todayString())}`,
          { signal: localController.signal },
          (eventName, data) => {
            if (stopped || eventName !== 'stock') return;
            const snapshot = data as StockSnapshot;
            if (!snapshot || !Array.isArray(snapshot.items)) return;
            const byId = new Map(snapshot.items.map((item) => [item.dishId, item]));
            setItems((prev) =>
              prev.map((item) => {
                const live = byId.get(item.id);
                if (!live) return item;
                return {
                  ...item,
                  remainingStock: live.remainingStock,
                  soldOut: live.soldOut,
                  lowStock: live.lowStock,
                };
              }),
            );
          },
        );
      } catch (err) {
        if (stopped || localController.signal.aborted) return;
        if (err instanceof ApiError && err.status === 401) return;
      }
      if (!stopped) {
        reconnectTimer = setTimeout(() => void connect(), 3000);
      }
    }

    void connect();

    return () => {
      stopped = true;
      controller?.abort();
      if (reconnectTimer) clearTimeout(reconnectTimer);
    };
  }, []);

  const loadMenu = useCallback(async () => {
    setLoading(true);
    setError('');
    try {
      const params = new URLSearchParams();
      params.set('date', todayString());
      for (const c of categories) params.append('categories', c);
      const trimmed = keyword.trim();
      if (trimmed) params.set('keyword', trimmed);
      if (recommended) params.set('recommended', 'true');
      const data = await api.get<MenuResponse>(`/api/menu?${params.toString()}`);
      setItems(data.items);
      setMenuDate(data.date);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load the menu.');
      setItems([]);
    } finally {
      setLoading(false);
    }
  }, [categories, keyword, recommended]);

  useEffect(() => {
    const timer = setTimeout(() => {
      void loadMenu();
    }, 200);
    return () => clearTimeout(timer);
  }, [loadMenu]);

  function toggleCategory(category: string) {
    setCategories((prev) =>
      prev.includes(category) ? prev.filter((c) => c !== category) : [...prev, category],
    );
  }

  const flaggedAllergens = pref?.allergens || [];

  return (
    <>
      <AppHeader />
      <div className="container">
        <div className="section-head">
          <div>
            <h1>Today&apos;s Menu</h1>
            <div className="muted small">
              {menuDate ? `Serving on ${menuDate}` : 'Fresh dishes prepared daily'}
            </div>
          </div>
          <label className="chip" style={{ display: 'inline-flex', alignItems: 'center', gap: 8 }}>
            <input
              type="checkbox"
              checked={recommended}
              onChange={(e) => setRecommended(e.target.checked)}
              style={{ accentColor: '#1f7a5c' }}
            />
            Recommended for Me
          </label>
        </div>

        <AiAssistant
          onManageOptions={(dishId) => setSelectedDishId(dishId)}
          onToast={showToast}
        />

        <div className="card" style={{ marginBottom: 18 }}>
          <div className="field" style={{ marginBottom: 12 }}>
            <label htmlFor="search">Search dishes</label>
            <input
              id="search"
              className="input"
              placeholder="Search by dish name or description (max 50 characters)"
              maxLength={50}
              value={keyword}
              onChange={(e) => setKeyword(e.target.value.slice(0, 50))}
            />
            <span className="small muted">{keyword.length}/50</span>
          </div>
          <div className="small muted" style={{ marginBottom: 6, fontWeight: 600 }}>
            Filter by cuisine (multi-select)
          </div>
          <div className="filter-chips">
            {CATEGORIES.map((cat) => (
              <button
                key={cat}
                type="button"
                className={`chip ${categories.includes(cat) ? 'active' : ''}`}
                onClick={() => toggleCategory(cat)}
              >
                {cat}
              </button>
            ))}
            {categories.length > 0 && (
              <button type="button" className="chip" onClick={() => setCategories([])}>
                Clear filters
              </button>
            )}
          </div>
        </div>

        {error && <div className="banner banner-danger">{error}</div>}

        {loading ? (
          <div className="card">Loading menu...</div>
        ) : items.length === 0 ? (
          <div className="card">
            <p style={{ margin: 0 }}>No dishes match your filters.</p>
          </div>
        ) : (
          <div className="menu-grid">
            {items.map((item) => {
              const isRecommended = recommended && (item.recommendationScore ?? 0) > 0;
              return (
                <article
                  key={item.id}
                  className={`dish-card ${isRecommended ? 'recommended' : ''} ${
                    item.soldOut ? 'sold-out' : item.lowStock ? 'low-stock' : ''
                  }`}
                  onClick={() => setSelectedDishId(item.id)}
                >
                  <div className="stock-flags">
                    {item.soldOut && <span className="badge badge-red">Sold out</span>}
                    {!item.soldOut && item.lowStock && (
                      <span className="badge badge-orange">Low stock</span>
                    )}
                    {isRecommended && !item.soldOut && (
                      <span className="badge badge-green">Recommended</span>
                    )}
                  </div>
                  <img className="dish-image" src={item.imageUrl} alt={item.name} />
                  <div className="dish-body">
                    <div className="dish-title-row">
                      <span className="dish-name">{item.name}</span>
                      <span className="dish-price">{formatPrice(item.price)}</span>
                    </div>
                    <span className="badge badge-green" style={{ alignSelf: 'flex-start' }}>
                      {item.category}
                    </span>
                    <div className="dish-desc">{item.description}</div>
                    {isRecommended && item.recommendationReason && (
                      <div className="recommend-reason">{item.recommendationReason}</div>
                    )}
                    <div
                      className={`small ${
                        item.lowStock && !item.soldOut ? 'low-stock-text' : 'muted'
                      }`}
                      style={{ marginTop: 'auto' }}
                    >
                      {item.soldOut
                        ? 'Sold out'
                        : item.lowStock
                          ? `Only ${item.remainingStock} left`
                          : `${item.remainingStock} portion(s) left`}
                    </div>
                  </div>
                </article>
              );
            })}
          </div>
        )}

        <div style={{ marginTop: 22 }}>
          <Link href="/cart" className="btn">
            Go to Cart
          </Link>
        </div>
      </div>

      {selectedDishId !== null && (
        <DishModal
          dishId={selectedDishId}
          flaggedAllergens={flaggedAllergens}
          onClose={() => setSelectedDishId(null)}
          onToast={showToast}
        />
      )}
      {toast && <div className="toast">{toast}</div>}
    </>
  );
}

export default function MenuPage() {
  return (
    <RequireRole role="EMPLOYEE">
      <MenuContent />
    </RequireRole>
  );
}
