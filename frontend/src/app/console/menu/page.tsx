'use client';

import { useCallback, useEffect, useMemo, useState } from 'react';
import { api } from '@/lib/api';
import { formatPrice } from '@/lib/money';
import type { AdminDailyMenu, AdminDish } from '@/lib/types';

function tomorrowString() {
  const now = new Date();
  now.setDate(now.getDate() + 1);
  const y = now.getFullYear();
  const m = String(now.getMonth() + 1).padStart(2, '0');
  const d = String(now.getDate()).padStart(2, '0');
  return `${y}-${m}-${d}`;
}

export default function ConsoleMenuPage() {
  const [date, setDate] = useState(tomorrowString());
  const [dishes, setDishes] = useState<AdminDish[]>([]);
  const [current, setCurrent] = useState<AdminDailyMenu | null>(null);
  const [selection, setSelection] = useState<Record<number, string>>({});
  const [loading, setLoading] = useState(true);
  const [saving, setSaving] = useState(false);
  const [error, setError] = useState('');
  const [toast, setToast] = useState('');

  const loadMenu = useCallback(async (targetDate: string) => {
    setLoading(true);
    setError('');
    try {
      const data = await api.get<AdminDailyMenu>(
        `/api/admin/daily-menu?date=${encodeURIComponent(targetDate)}`,
      );
      setCurrent(data);
      const next: Record<number, string> = {};
      for (const item of data.items) {
        next[item.dishId] = String(item.totalStock);
      }
      setSelection(next);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load daily menu.');
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    api
      .get<AdminDish[]>('/api/admin/dishes')
      .then(setDishes)
      .catch((err) => setError(err instanceof Error ? err.message : 'Failed to load dishes.'));
  }, []);

  useEffect(() => {
    void loadMenu(date);
  }, [date, loadMenu]);

  const currentByDish = useMemo(() => {
    const map: Record<number, number> = {};
    for (const item of current?.items || []) map[item.dishId] = item.remainingStock;
    return map;
  }, [current]);

  function toggleDish(dishId: number) {
    setSelection((prev) => {
      const next = { ...prev };
      if (dishId in next) {
        delete next[dishId];
      } else {
        next[dishId] = '20';
      }
      return next;
    });
  }

  async function handleSave() {
    setError('');
    const items: { dishId: number; quantity: number }[] = [];
    for (const [dishIdStr, value] of Object.entries(selection)) {
      const quantity = Number(value);
      if (!Number.isInteger(quantity) || quantity < 0) {
        setError('Supply quantity must be a non-negative whole number.');
        return;
      }
      items.push({ dishId: Number(dishIdStr), quantity });
    }
    setSaving(true);
    try {
      const data = await api.put<AdminDailyMenu>('/api/admin/daily-menu', { date, items });
      setCurrent(data);
      const next: Record<number, string> = {};
      for (const item of data.items) next[item.dishId] = String(item.totalStock);
      setSelection(next);
      setToast(`Daily menu saved for ${date}`);
      setTimeout(() => setToast(''), 2600);
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to save daily menu.');
    } finally {
      setSaving(false);
    }
  }

  return (
    <div>
      <div className="section-head">
        <div>
          <h1>Daily Menu</h1>
          <p className="muted" style={{ margin: 0 }}>
            Choose which dishes appear on a date and set their supply quantity. Defaults to tomorrow.
          </p>
        </div>
      </div>

      {error && <div className="banner banner-danger">{error}</div>}

      <div className="card">
        <div className="toolbar" style={{ marginBottom: 0 }}>
          <div className="field" style={{ marginBottom: 0 }}>
            <label htmlFor="menuDate">Menu date</label>
            <input
              id="menuDate"
              className="input"
              type="date"
              value={date}
              onChange={(e) => setDate(e.target.value)}
            />
          </div>
          <div style={{ alignSelf: 'flex-end' }}>
            <button className="btn" onClick={handleSave} disabled={saving || loading}>
              {saving ? 'Saving...' : 'Save Daily Menu'}
            </button>
          </div>
        </div>
        {current && (
          <div className="small muted" style={{ marginTop: 12 }}>
            Currently scheduled for {current.date}: {current.items.length} dish(es)
            {current.items.length > 0 &&
              ` — ${current.items
                .map((i) => `${i.name} (stock ${i.remainingStock}/${i.totalStock})`)
                .join(', ')}`}
          </div>
        )}
      </div>

      <div className="card table-wrap" style={{ marginTop: 14 }}>
        {loading ? (
          'Loading menu...'
        ) : dishes.length === 0 ? (
          'No dishes available. Create dishes first.'
        ) : (
          <table>
            <thead>
              <tr>
                <th>Include</th>
                <th>Dish</th>
                <th>Category</th>
                <th>Price</th>
                <th>Shelf</th>
                <th>Remaining Stock</th>
                <th>Supply Qty</th>
              </tr>
            </thead>
            <tbody>
              {dishes.map((dish) => {
                const included = dish.id in selection;
                return (
                  <tr key={dish.id}>
                    <td>
                      <input
                        type="checkbox"
                        checked={included}
                        onChange={() => toggleDish(dish.id)}
                        style={{ accentColor: '#1f7a5c', width: 16, height: 16 }}
                      />
                    </td>
                    <td style={{ fontWeight: 600 }}>{dish.name}</td>
                    <td>{dish.category}</td>
                    <td>{formatPrice(dish.price)}</td>
                    <td>
                      <span className={`badge ${dish.onShelf ? 'badge-green' : 'badge-grey'}`}>
                        {dish.onShelf ? 'On shelf' : 'Off shelf'}
                      </span>
                    </td>
                    <td>{dish.id in currentByDish ? currentByDish[dish.id] : '-'}</td>
                    <td>
                      <input
                        className="input"
                        type="number"
                        min="0"
                        step="1"
                        style={{ maxWidth: 100 }}
                        disabled={!included}
                        value={included ? selection[dish.id] : ''}
                        onChange={(e) =>
                          setSelection((prev) => ({ ...prev, [dish.id]: e.target.value }))
                        }
                      />
                    </td>
                  </tr>
                );
              })}
            </tbody>
          </table>
        )}
      </div>
      {toast && <div className="toast">{toast}</div>}
    </div>
  );
}
