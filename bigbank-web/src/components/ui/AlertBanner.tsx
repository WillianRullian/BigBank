import { AlertCircle, AlertTriangle, CheckCircle2, Info, RotateCw } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import type { ReactNode } from 'react';

export type AlertVariant = 'error' | 'warning' | 'info' | 'success';

export interface AlertBannerProps {
  variant?: AlertVariant;
  title?: string;
  children: ReactNode;
  onRetry?: () => void;
  retryLabel?: string;
  action?: ReactNode;
  className?: string;
}

const VARIANT_STYLES: Record<
  AlertVariant,
  { container: string; iconColor: string; role: 'alert' | 'status'; Icon: LucideIcon }
> = {
  error: {
    container: 'bg-[var(--bb-danger-soft)] border-[var(--bb-danger)]/30 text-[var(--bb-fg-primary)]',
    iconColor: 'text-[var(--bb-danger)]',
    role: 'alert',
    Icon: AlertCircle,
  },
  warning: {
    container: 'bg-[var(--bb-warning-soft)] border-[var(--bb-warning)]/30 text-[var(--bb-fg-primary)]',
    iconColor: 'text-[var(--bb-warning)]',
    role: 'alert',
    Icon: AlertTriangle,
  },
  info: {
    container: 'bg-[var(--bb-info-soft)] border-[var(--bb-info)]/30 text-[var(--bb-fg-primary)]',
    iconColor: 'text-[var(--bb-info)]',
    role: 'status',
    Icon: Info,
  },
  success: {
    container: 'bg-[var(--bb-success-soft)] border-[var(--bb-success)]/30 text-[var(--bb-fg-primary)]',
    iconColor: 'text-[var(--bb-success)]',
    role: 'status',
    Icon: CheckCircle2,
  },
};

export function AlertBanner({
  variant = 'info',
  title,
  children,
  onRetry,
  retryLabel = 'Tentar novamente',
  action,
  className = '',
}: AlertBannerProps) {
  const { container, iconColor, role, Icon } = VARIANT_STYLES[variant];

  return (
    <div
      role={role}
      className={[
        'flex items-start gap-3 rounded-[var(--bb-radius-md)] border px-4 py-3 text-sm',
        container,
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      <Icon className={['mt-0.5 h-4 w-4 shrink-0', iconColor].join(' ')} aria-hidden="true" />

      <div className="min-w-0 flex-1 space-y-1">
        {title && <p className="font-semibold text-[var(--bb-fg-primary)]">{title}</p>}
        <div className="text-[var(--bb-fg-secondary)]">{children}</div>
      </div>

      {(onRetry || action) && (
        <div className="flex shrink-0 items-center gap-2">
          {onRetry && (
            <button
              type="button"
              onClick={onRetry}
              className={[
                'inline-flex min-h-[38px] items-center gap-1.5 rounded-[var(--bb-radius-sm)]',
                'border border-[var(--bb-border-strong)] bg-[var(--bb-surface)] px-3 py-1.5',
                'text-xs font-medium text-[var(--bb-fg-primary)] cursor-pointer',
                'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                'hover:bg-[var(--bb-elevated)]',
              ].join(' ')}
            >
              <RotateCw className="h-3.5 w-3.5" aria-hidden="true" />
              <span>{retryLabel}</span>
            </button>
          )}
          {action}
        </div>
      )}
    </div>
  );
}
