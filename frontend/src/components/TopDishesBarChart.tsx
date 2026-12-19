'use client';

import { formatPrice } from '@/lib/money';

interface Props {
  data: { name: string; quantity: number; revenue: string }[];
}

function truncateName(name: string): string {
  return name.length > 26 ? `${name.slice(0, 25)}…` : name;
}

export default function TopDishesBarChart({ data }: Props) {
  if (data.length === 0) {
    return (
      <p className="muted" style={{ margin: 0 }}>
        No order data yet.
      </p>
    );
  }

  const width = 720;
  const labelWidth = 190;
  const valueWidth = 56;
  const plotWidth = width - labelWidth - valueWidth - 12;
  const rowHeight = 34;
  const chartHeight = data.length * rowHeight + 8;
  const maxQuantity = Math.max(1, ...data.map((item) => item.quantity));

  return (
    <svg
      viewBox={`0 0 ${width} ${chartHeight}`}
      width="100%"
      role="img"
      aria-label="Top 10 dishes by portions sold"
      style={{ display: 'block', maxHeight: 400 }}
    >
      {data.map((item, index) => {
        const y = index * rowHeight + 8;
        const barWidth = item.quantity > 0 ? (item.quantity / maxQuantity) * plotWidth : 0;
        return (
          <g key={`${item.name}-${index}`}>
            <title>{`${item.name}: ${item.quantity} portion(s) sold, ${formatPrice(item.revenue)}`}</title>
            <text
              x={labelWidth - 10}
              y={y + 13}
              textAnchor="end"
              fontSize={12}
              fill="#3a4759"
            >
              {truncateName(item.name)}
            </text>
            <rect
              x={labelWidth}
              y={y}
              width={plotWidth}
              height={18}
              rx={4}
              fill="#edf1f5"
            />
            <rect
              x={labelWidth}
              y={y}
              width={barWidth}
              height={18}
              rx={4}
              fill="#1f7a5c"
            />
            <text
              x={labelWidth + plotWidth + 8}
              y={y + 13}
              fontSize={12}
              fontWeight={700}
              fill="#1c2430"
            >
              {item.quantity}
            </text>
          </g>
        );
      })}
    </svg>
  );
}
