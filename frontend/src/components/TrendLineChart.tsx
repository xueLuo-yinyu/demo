'use client';

import { formatCents, formatPrice, parseCents } from '@/lib/money';
import type { TrendPoint } from '@/lib/types';

interface Props {
  data: TrendPoint[];
}

const ORDERS_COLOR = '#1f7a5c';
const REVENUE_COLOR = '#e07a2f';

export default function TrendLineChart({ data }: Props) {
  if (data.length === 0) {
    return (
      <p className="muted" style={{ margin: 0 }}>
        No trend data yet.
      </p>
    );
  }

  const width = 760;
  const height = 280;
  const margin = { top: 22, right: 68, bottom: 38, left: 50 };
  const plotWidth = width - margin.left - margin.right;
  const plotHeight = height - margin.top - margin.bottom;

  const maxOrders = Math.max(1, ...data.map((point) => point.orderCount));
  const maxRevenueCents = Math.max(1, ...data.map((point) => parseCents(point.revenue)));

  const xFor = (index: number) =>
    margin.left + (data.length === 1 ? plotWidth / 2 : (index * plotWidth) / (data.length - 1));
  const yFor = (ratio: number) => margin.top + plotHeight * (1 - ratio);
  const orderRatio = (point: TrendPoint) => point.orderCount / maxOrders;
  const revenueRatio = (point: TrendPoint) => parseCents(point.revenue) / maxRevenueCents;

  const orderPoints = data
    .map((point, index) => `${xFor(index)},${yFor(orderRatio(point))}`)
    .join(' ');
  const revenuePoints = data
    .map((point, index) => `${xFor(index)},${yFor(revenueRatio(point))}`)
    .join(' ');

  const ticks = [0, 0.25, 0.5, 0.75, 1];

  return (
    <svg
      viewBox={`0 0 ${width} ${height}`}
      width="100%"
      role="img"
      aria-label="7-day order count and revenue trend"
      style={{ display: 'block' }}
    >
      {ticks.map((tick) => {
        const y = yFor(tick);
        return (
          <g key={tick}>
            <line
              x1={margin.left}
              x2={margin.left + plotWidth}
              y1={y}
              y2={y}
              stroke="#e3e6ea"
              strokeWidth={1}
            />
            <text
              x={margin.left - 8}
              y={y + 4}
              textAnchor="end"
              fontSize={11}
              fill={ORDERS_COLOR}
            >
              {Math.round(maxOrders * tick)}
            </text>
            <text
              x={margin.left + plotWidth + 8}
              y={y + 4}
              textAnchor="start"
              fontSize={11}
              fill={REVENUE_COLOR}
            >
              {formatCents(Math.round(maxRevenueCents * tick))}
            </text>
          </g>
        );
      })}

      <polyline
        points={revenuePoints}
        fill="none"
        stroke={REVENUE_COLOR}
        strokeWidth={2.5}
        strokeLinejoin="round"
        strokeLinecap="round"
      />
      <polyline
        points={orderPoints}
        fill="none"
        stroke={ORDERS_COLOR}
        strokeWidth={2.5}
        strokeLinejoin="round"
        strokeLinecap="round"
      />

      {data.map((point, index) => {
        const x = xFor(index);
        const orderY = yFor(orderRatio(point));
        const revenueY = yFor(revenueRatio(point));
        return (
          <g key={`${point.date}-${index}`}>
            <circle cx={x} cy={orderY} r={4} fill={ORDERS_COLOR}>
              <title>{`${point.date}: ${point.orderCount} orders`}</title>
            </circle>
            <circle cx={x} cy={revenueY} r={4} fill={REVENUE_COLOR}>
              <title>{`${point.date}: ${formatPrice(point.revenue)} revenue`}</title>
            </circle>
            <text
              x={x}
              y={height - 14}
              textAnchor="middle"
              fontSize={11}
              fill="#637083"
            >
              {point.date.length >= 10 ? point.date.slice(5) : point.date}
            </text>
          </g>
        );
      })}
    </svg>
  );
}
