import type { LucideIcon } from 'lucide-react';
import type { ReactNode } from 'react';

export interface EmptyStateProps {
  icon: LucideIcon;
  title: string;
  description: string;
  action?: ReactNode;
  className?: string;
}

export function EmptyState({
  icon: Icon,
  title,
  description,
  action,
  className = '',
}: EmptyStateProps) {
  return (
    <div
      className={[
        'flex flex-col items-center justify-center gap-3 rounded-[var(--bb-radius-md)]',
        'border border-dashed border-[var(--bb-border-strong)] bg-[var(--bb-surface)]',
        'px-6 py-10 text-center',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      <div className="flex h-11 w-11 items-center justify-center rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)] text-[var(--bb-fg-muted)]">
        <Icon className="h-5 w-5" aria-hidden="true" />
      </div>

      <div className="max-w-sm space-y-1">
        <h3 className="text-base font-semibold text-[var(--bb-fg-primary)]">{title}</h3>
        <p className="text-sm text-[var(--bb-fg-muted)]">{description}</p>
      </div>

      {action && <div className="pt-1">{action}</div>}
    </div>
  );
}
