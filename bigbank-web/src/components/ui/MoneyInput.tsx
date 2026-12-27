import { useId } from 'react';

export interface MoneyInputProps {
  id?: string;
  label: string;
  value: string;
  onChange: (next: string) => void;
  error?: string;
  hint?: string;
  placeholder?: string;
  disabled?: boolean;
  autoFocus?: boolean;
  name?: string;
}

export function parseBrlInput(raw: string): number | null {
  if (typeof raw !== 'string') {
    return null;
  }

  const cleaned = raw.trim().replace(/^r\$\s*/i, '').trim();
  if (!cleaned) {
    return null;
  }

  if (!/^[0-9.,]+$/.test(cleaned)) {
    return null;
  }

  const hasComma = cleaned.includes(',');
  const hasDot = cleaned.includes('.');
  let normalized: string;

  if (hasComma && hasDot) {
    const lastComma = cleaned.lastIndexOf(',');
    const lastDot = cleaned.lastIndexOf('.');

    if (lastComma > lastDot) {
      // BRL format: 1.500,50
      const parts = cleaned.split(',');
      if (parts.length !== 2) {
        return null;
      }
      const [intPart, decPart] = parts;
      if (!/^\d{1,3}(\.\d{3})+$/.test(intPart) || !/^\d{1,2}$/.test(decPart)) {
        return null;
      }
      normalized = `${intPart.replace(/\./g, '')}.${decPart}`;
    } else {
      // US format: 1,500.50
      const parts = cleaned.split('.');
      if (parts.length !== 2) {
        return null;
      }
      const [intPart, decPart] = parts;
      if (!/^\d{1,3}(,\d{3})+$/.test(intPart) || !/^\d{1,2}$/.test(decPart)) {
        return null;
      }
      normalized = `${intPart.replace(/,/g, '')}.${decPart}`;
    }
  } else if (hasComma) {
    const parts = cleaned.split(',');
    if (parts.length !== 2) {
      return null;
    }
    const [intPart, decPart] = parts;
    if (!/^\d+$/.test(intPart) || !/^\d{1,2}$/.test(decPart)) {
      return null;
    }
    normalized = `${intPart}.${decPart}`;
  } else if (hasDot) {
    const parts = cleaned.split('.');
    if (parts.length !== 2) {
      return null;
    }
    const [intPart, decPart] = parts;
    if (!/^\d+$/.test(intPart) || !/^\d{1,2}$/.test(decPart)) {
      return null;
    }
    normalized = `${intPart}.${decPart}`;
  } else {
    if (!/^\d+$/.test(cleaned)) {
      return null;
    }
    normalized = cleaned;
  }

  const MAX_SAFE_BRL = Number.MAX_SAFE_INTEGER / 100;
  const parsed = Number(normalized);
  if (!Number.isFinite(parsed) || parsed < 0 || parsed > MAX_SAFE_BRL) {
    return null;
  }

  const cents = Math.round(parsed * 100);
  if (!Number.isSafeInteger(cents)) {
    return null;
  }

  return cents / 100;
}

export function MoneyInput({
  id,
  label,
  value,
  onChange,
  error,
  hint,
  placeholder = '0,00',
  disabled = false,
  autoFocus = false,
  name,
}: MoneyInputProps) {
  const generatedId = useId();
  const inputId = id ?? generatedId;
  const hintId = hint ? `${inputId}-hint` : undefined;
  const errorId = error ? `${inputId}-error` : undefined;
  const describedBy = [errorId, hintId].filter(Boolean).join(' ') || undefined;

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={inputId} className="text-sm font-medium text-[var(--bb-fg-primary)]">
        {label}
      </label>

      <div className="relative flex items-center">
        <span
          aria-hidden="true"
          className="pointer-events-none absolute left-3.5 text-sm font-medium text-[var(--bb-fg-muted)] select-none"
        >
          R$
        </span>
        <input
          id={inputId}
          name={name}
          type="text"
          inputMode="decimal"
          autoComplete="off"
          autoFocus={autoFocus}
          data-autofocus={autoFocus ? 'true' : undefined}
          disabled={disabled}
          value={value}
          placeholder={placeholder}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          onChange={(event) => onChange(event.target.value)}
          className={[
            'w-full min-h-[44px] rounded-[var(--bb-radius-md)] border bg-[var(--bb-surface)]',
            'pl-10 pr-3.5 py-2.5 text-sm font-medium text-[var(--bb-fg-primary)] tabular-nums',
            'placeholder:text-[var(--bb-fg-muted)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'disabled:cursor-not-allowed disabled:bg-[var(--bb-elevated)] disabled:opacity-70',
            error
              ? 'border-[var(--bb-danger)] focus-visible:outline-[var(--bb-danger)]'
              : 'border-[var(--bb-border-strong)] hover:border-[var(--bb-fg-muted)]',
          ].join(' ')}
        />
      </div>

      {hint && !error && (
        <p id={hintId} className="text-xs text-[var(--bb-fg-muted)]">
          {hint}
        </p>
      )}

      {error && (
        <p id={errorId} role="alert" className="text-xs font-medium text-[var(--bb-danger)]">
          {error}
        </p>
      )}
    </div>
  );
}
