const brlFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'currency',
  currency: 'BRL',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

const dateFormatter = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
});

const dateTimeFormatter = new Intl.DateTimeFormat('pt-BR', {
  day: '2-digit',
  month: '2-digit',
  year: 'numeric',
  hour: '2-digit',
  minute: '2-digit',
});

const percentFormatter = new Intl.NumberFormat('pt-BR', {
  style: 'percent',
  minimumFractionDigits: 2,
  maximumFractionDigits: 2,
});

function toFiniteNumber(value: number | string): number | null {
  if (typeof value === 'number') {
    return Number.isFinite(value) ? value : null;
  }
  const normalized = value.trim().replace(',', '.');
  if (!normalized) {
    return null;
  }
  const parsed = Number(normalized);
  return Number.isFinite(parsed) ? parsed : null;
}

export function formatBRL(value: number | string): string {
  const numeric = toFiniteNumber(value);
  if (numeric === null) {
    return '—';
  }
  return brlFormatter.format(numeric);
}

export function formatPercent(value: number | string, isDecimal = false): string {
  const numeric = toFiniteNumber(value);
  if (numeric === null) {
    return '—';
  }
  const ratio = isDecimal ? numeric : numeric / 100;
  return percentFormatter.format(ratio);
}

function parseIsoDate(iso: string): Date | null {
  if (!iso || typeof iso !== 'string') {
    return null;
  }
  const trimmed = iso.trim();
  // Interpret bare YYYY-MM-DD as local calendar date to avoid UTC midnight shift.
  const dateOnlyMatch = /^(\d{4})-(\d{2})-(\d{2})$/.exec(trimmed);
  if (dateOnlyMatch) {
    const year = Number(dateOnlyMatch[1]);
    const month = Number(dateOnlyMatch[2]);
    const day = Number(dateOnlyMatch[3]);
    const localDate = new Date(year, month - 1, day);
    if (
      localDate.getFullYear() !== year ||
      localDate.getMonth() !== month - 1 ||
      localDate.getDate() !== day
    ) {
      return null;
    }
    return localDate;
  }

  const parsed = new Date(trimmed);
  return Number.isNaN(parsed.getTime()) ? null : parsed;
}

export function formatDate(iso: string): string {
  const date = parseIsoDate(iso);
  if (!date) {
    return '—';
  }
  return dateFormatter.format(date);
}

export function formatDateTime(iso: string): string {
  const date = parseIsoDate(iso);
  if (!date) {
    return '—';
  }
  return dateTimeFormatter.format(date);
}

export function formatAccountNumber(n: number): string {
  if (!Number.isFinite(n)) {
    return '—';
  }
  const digits = Math.trunc(Math.abs(n)).toString().padStart(6, '0');
  const body = digits.slice(0, -1);
  const check = digits.slice(-1);
  return `${body}-${check}`;
}

export function formatYearMonth(ym: string | null): string {
  if (!ym || typeof ym !== 'string') {
    return '—';
  }
  const match = /^(\d{4})-(\d{2})$/.exec(ym.trim());
  if (!match) {
    return '—';
  }
  const month = Number(match[2]);
  if (month < 1 || month > 12) {
    return '—';
  }
  return `${match[2]}/${match[1]}`;
}
