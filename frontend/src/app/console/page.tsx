'use client';

import { useCallback, useEffect, useState } from 'react';
import TopDishesBarChart from '@/components/TopDishesBarChart';
import TrendLineChart from '@/components/TrendLineChart';
import { api } from '@/lib/api';
import { formatPrice } from '@/lib/money';
import type { Dashboard } from '@/lib/types';

const AUTO_REFRESH_MS = 15000;

export default function ConsoleDashboardPage() {
  const [data, setData] = useState<Dashboard | null>(null);
  const [loading, setLoading] = useState(true);
  const [refreshing, setRefreshing] = useState(false);
  const [error, setError] = useState('');
  const [lastUpdated, setLastUpdated] = useState<Date | null>(null);
  const [autoRefresh, setAutoRefresh] = useState(true);

  const loadDashboard = useCallback(async (manual = false) => {
    if (manual) setRefreshing(true);
    setError('');
    try {
      const result = await api.get<Dashboard>('/api/admin/dashboard');
      setData(result);
      setLastUpdated(new Date());
    } catch (err) {
      setError(err instanceof Error ? err.message : 'Failed to load dashboard.');
    } finally {
      setLoading(false);
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    void loadDashboard();
  }, [loadDashboard]);

  useEffect(() => {
    if (!autoRefresh) return;
    const timer = setInterval(() => {
      void loadDashboard();
    }, AUTO_REFRESH_MS);
    return () => clearInterval(timer);
  }, [autoRefresh, loadDashboard]);

  const mealTotal = data
    ? data.mealDistribution.lunch + data.mealDistribution.dinner
    : 0;
  const lunchPercent =
    data && mealTotal > 0 ? Math.round((data.mealDistribution.lunch / mealTotal) * 100) : 0;
  const dinnerPercent = mealTotal > 0 ? 100 - lunchPercent : 0;

  return (
    <div>
      <div className="section-head">
        <div>
          <h1>Dashboard</h1>
          <div className="muted small">
            Today&apos;s overview of orders, revenue, meal periods, trends, and stock.
          </div>
        </div>
        <div className="dashboard-controls">
          {lastUpdated && (
            <span className="small muted">
              Last updated: {lastUpdated.toLocaleTimeString()}
            </span>
          )}
          <label
            className="chip"
            style={{ display: 'inline-flex', alignItems: 'center', gap: 6, padding: '6px 10px' }}
          >
            <input
              type="checkbox"
              checked={autoRefresh}
              onChange={(e) => setAutoRefresh(e.target.checked)}
              style={{ accentColor: '#1f7a5c' }}
            />
            Auto-refresh (15s)
          </label>
          <button
            type="button"
            className="btn btn-small"
            onClick={() => void loadDashboard(true)}
            disabled={refreshing}
          >
            {refreshing ? 'Refreshing...' : 'Refresh'}
          </button>
        </div>
      </div>

      {error && <div className="banner banner-danger">{error}</div>}
      {loading && !data && <div className="card">Loading dashboard...</div>}

      {data && (
        <>
          <div className="section-head" style={{ marginBottom: 10 }}>
            <h3 style={{ margin: 0 }}>Today&apos;s Overview ({data.today})</h3>
          </div>
          <div className="stat-grid" style={{ marginBottom: 16 }}>
            <div className="stat">
              <div className="stat-label">Today&apos;s Orders</div>
              <div className="stat-value">{data.todayOverview.totalOrders}</div>
            </div>
            <div className="stat">
              <div className="stat-label">Today&apos;s Revenue</div>
              <div className="stat-value">{formatPrice(data.todayOverview.totalRevenue)}</div>
            </div>
            <div className="stat">
              <div className="stat-label">Completed</div>
              <div className="stat-value">{data.todayOverview.completedOrders}</div>
            </div>
            <div className="stat">
              <div className="stat-label">Pending</div>
              <div className="stat-value">{data.todayOverview.pendingOrders}</div>
            </div>
            <div className="stat">
              <div className="stat-label">Cancelled</div>
              <div className="stat-value">{data.todayOverview.cancelledOrders}</div>
            </div>
          </div>

          <div className="dashboard-grid" style={{ marginBottom: 16 }}>
            <div className="card">
              <div className="row-between" style={{ marginBottom: 12 }}>
                <h3 style={{ margin: 0 }}>Top 10 Dishes by Sales</h3>
                <span className="small muted">Portions sold (non-cancelled orders)</span>
              </div>
              <TopDishesBarChart data={data.topDishes} />
            </div>

            <div className="card">
              <h3>Meal Period Distribution</h3>
              <div className="small muted" style={{ marginBottom: 12 }}>
                Today&apos;s non-cancelled orders
              </div>
              {mealTotal === 0 ? (
                <p className="muted" style={{ margin: 0 }}>
                  No orders yet today.
                </p>
              ) : (
                <>
                  <div className="meal-bar" aria-label="Meal period distribution bar">
                    <div
                      className="meal-bar-segment meal-bar-lunch"
                      style={{ width: `${lunchPercent}%` }}
                      title={`Lunch: ${data.mealDistribution.lunch} order(s)`}
                    />
                    <div
                      className="meal-bar-segment meal-bar-dinner"
                      style={{ width: `${dinnerPercent}%` }}
                      title={`Dinner: ${data.mealDistribution.dinner} order(s)`}
                    />
                  </div>
                  <div className="meal-row">
                    <span className="meal-label">
                      <span className="legend-dot" style={{ background: '#1f7a5c' }} />
                      Lunch
                    </span>
                    <strong>
                      {data.mealDistribution.lunch} ({lunchPercent}%)
                    </strong>
                  </div>
                  <div className="meal-row">
                    <span className="meal-label">
                      <span className="legend-dot" style={{ background: '#e07a2f' }} />
                      Dinner
                    </span>
                    <strong>
                      {data.mealDistribution.dinner} ({dinnerPercent}%)
                    </strong>
                  </div>
                </>
              )}
            </div>
          </div>

          <div className="card" style={{ marginBottom: 16 }}>
            <div className="row-between" style={{ marginBottom: 10 }}>
              <h3 style={{ margin: 0 }}>7-Day Order &amp; Revenue Trend</h3>
              <div className="legend">
                <span className="legend-item">
                  <span className="legend-dot" style={{ background: '#1f7a5c' }} />
                  Orders
                </span>
                <span className="legend-item">
                  <span className="legend-dot" style={{ background: '#e07a2f' }} />
                  Revenue
                </span>
              </div>
            </div>
            <TrendLineChart data={data.trend} />
          </div>

          <div className="card">
            <div className="row-between" style={{ marginBottom: 12 }}>
              <h3 style={{ margin: 0 }}>Low Stock Warnings</h3>
              <span className="small muted">
                Today&apos;s dishes with 3 or fewer portions remaining
              </span>
            </div>
            {data.lowStockDishes.length === 0 ? (
              <p className="muted" style={{ margin: 0 }}>
                All of today&apos;s dishes have sufficient stock.
              </p>
            ) : (
              <div className="table-wrap">
                <table>
                  <thead>
                    <tr>
                      <th>Dish</th>
                      <th>Remaining</th>
                      <th>Total Stock</th>
                      <th>Status</th>
                    </tr>
                  </thead>
                  <tbody>
                    {data.lowStockDishes.map((dish) => (
                      <tr key={dish.dishId}>
                        <td>{dish.name}</td>
                        <td>{dish.remainingStock}</td>
                        <td>{dish.totalStock}</td>
                        <td>
                          {dish.soldOut ? (
                            <span className="badge badge-red">Sold out</span>
                          ) : (
                            <span className="badge badge-orange">Low stock</span>
                          )}
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>
            )}
          </div>
        </>
      )}
    </div>
  );
}
