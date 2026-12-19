export function parseCents(value: string | number | null | undefined): number {
  if (value === null || value === undefined || value === '') return 0;
  const text = String(value).trim();
  const match = /^(-?)(\d+)(?:\.(\d+))?$/.exec(text);
  if (!match) return Math.round(Number(text) * 100);
  const sign = match[1] === '-' ? -1 : 1;
  const whole = parseInt(match[2], 10);
  const frac = (match[3] || '').padEnd(2, '0').slice(0, 2);
  return sign * (whole * 100 + parseInt(frac, 10));
}

export function formatCents(cents: number): string {
  const sign = cents < 0 ? '-' : '';
  const abs = Math.abs(cents);
  const whole = Math.floor(abs / 100);
  const frac = String(abs % 100).padStart(2, '0');
  return `${sign}¥${whole}.${frac}`;
}

export function formatPrice(value: string | null | undefined): string {
  return formatCents(parseCents(value));
}
