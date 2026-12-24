import type { ReactNode } from 'react';

export type StatusTone = 'neutral' | 'success' | 'danger' | 'warning' | 'info' | 'brass';

export interface StatusBadgeProps {
  tone?: StatusTone;
  children: ReactNode;
  className?: string;
}

const TONE_CLASSES: Record<StatusTone, string> = {
  neutral:
    'bg-[var(--bb-elevated)] text-[var(--bb-fg-secondary)] border-[var(--bb-border)]',
  success:
    'bg-[var(--bb-success-soft)] text-[var(--bb-success)] border-transparent',
  danger:
    'bg-[var(--bb-danger-soft)] text-[var(--bb-danger)] border-transparent',
  warning:
    'bg-[var(--bb-warning-soft)] text-[var(--bb-warning)] border-transparent',
  info:
    'bg-[var(--bb-info-soft)] text-[var(--bb-info)] border-transparent',
  brass:
    'bg-[var(--bb-accent-brass-soft)] text-[var(--bb-accent-brass)] border-transparent',
};

export function StatusBadge({ tone = 'neutral', children, className = '' }: StatusBadgeProps) {
  return (
    <span
      className={[
        'inline-flex items-center rounded-[var(--bb-radius-full)] border px-2.5 py-0.5',
        'text-xs font-medium leading-5 whitespace-nowrap',
        TONE_CLASSES[tone],
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      {children}
    </span>
  );
}
