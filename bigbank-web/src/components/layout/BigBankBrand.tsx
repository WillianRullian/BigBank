import type { ReactNode } from 'react';

export interface BigBankBrandProps {
  inverted?: boolean;
  subtitle?: string;
  trailing?: ReactNode;
}

export function BigBankBrand({ inverted = false, subtitle, trailing }: BigBankBrandProps) {
  const wordmarkColor = inverted ? 'text-[var(--bb-accent-fg)]' : 'text-[var(--bb-fg-primary)]';
  const markBg = inverted
    ? 'bg-[var(--bb-accent-fg)] text-[var(--bb-accent)]'
    : 'bg-[var(--bb-accent)] text-[var(--bb-accent-fg)]';
  const subtitleColor = inverted
    ? 'text-[var(--bb-accent-fg)]/80'
    : 'text-[var(--bb-fg-muted)]';

  return (
    <div className="flex items-center gap-2.5">
      <span
        aria-hidden="true"
        className={[
          'inline-flex h-9 w-9 shrink-0 items-center justify-center rounded-[var(--bb-radius-sm)]',
          markBg,
        ].join(' ')}
      >
        <svg
          width="20"
          height="20"
          viewBox="0 0 24 24"
          fill="none"
          xmlns="http://www.w3.org/2000/svg"
        >
          <path
            d="M4 20H20M6 17V10M10.5 17V10M13.5 17V10M18 17V10M3 8.5L12 4L21 8.5H3Z"
            stroke="currentColor"
            strokeWidth="1.9"
            strokeLinecap="round"
            strokeLinejoin="round"
          />
        </svg>
      </span>
      <div className="flex min-w-0 flex-col">
        <div className="flex items-center gap-2">
          <span className={['font-display text-lg leading-none font-bold tracking-tight', wordmarkColor].join(' ')}>
            BigBank
          </span>
          {trailing}
        </div>
        {subtitle && <span className={['mt-0.5 text-xs leading-none', subtitleColor].join(' ')}>{subtitle}</span>}
      </div>
    </div>
  );
}
