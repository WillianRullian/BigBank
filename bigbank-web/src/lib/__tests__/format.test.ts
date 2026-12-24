import { describe, expect, it } from 'vitest';
import {
  formatAccountNumber,
  formatBRL,
  formatDate,
  formatDateTime,
  formatPercent,
  formatYearMonth,
} from '../format';

function normalizeSpaces(text: string): string {
  return text.replace(/\u00a0/g, ' ');
}

describe('format helpers', () => {
  it('formats BRL values from numbers and numeric strings', () => {
    expect(normalizeSpaces(formatBRL(1234.5))).toBe('R$ 1.234,50');
    expect(normalizeSpaces(formatBRL('98765.43'))).toBe('R$ 98.765,43');
    expect(normalizeSpaces(formatBRL(-42.1))).toBe('-R$ 42,10');
    expect(formatBRL('invalido')).toBe('—');
  });

  it('formats percentages for percentage points and decimal ratios', () => {
    expect(normalizeSpaces(formatPercent(1.5))).toBe('1,50%');
    expect(normalizeSpaces(formatPercent('12.34'))).toBe('12,34%');
    expect(normalizeSpaces(formatPercent(0.015, true))).toBe('1,50%');
    expect(normalizeSpaces(formatPercent('0.0065', true))).toBe('0,65%');
    expect(formatPercent('')).toBe('—');
  });

  it('formats ISO dates and handles invalid inputs safely', () => {
    expect(formatDate('2026-04-15')).toBe('15/04/2026');
    expect(formatDate('2026-02-30')).toBe('—');
    expect(formatDate('nao-e-data')).toBe('—');
    expect(formatDate('')).toBe('—');
  });

  it('formats ISO timestamps with date and time', () => {
    const formatted = formatDateTime('2026-04-15T14:35:00Z');
    expect(formatted).toMatch(/\d{2}\/\d{2}\/2026/);
    expect(formatted).toMatch(/\d{2}:\d{2}/);
    expect(formatDateTime('invalid')).toBe('—');
  });

  it('formats account numbers with check digit separator', () => {
    expect(formatAccountNumber(123456)).toBe('12345-6');
    expect(formatAccountNumber(1001)).toBe('00100-1');
    expect(formatAccountNumber(42)).toBe('00004-2');
    expect(formatAccountNumber(Number.NaN)).toBe('—');
  });

  it('formats YearMonth strings and handles null/invalid inputs', () => {
    expect(formatYearMonth('2029-08')).toBe('08/2029');
    expect(formatYearMonth(null)).toBe('—');
    expect(formatYearMonth('2029-13')).toBe('—');
    expect(formatYearMonth('invalido')).toBe('—');
  });
});
