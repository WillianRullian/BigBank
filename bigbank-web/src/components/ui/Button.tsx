import { Loader2 } from 'lucide-react';
import type { ButtonHTMLAttributes, ReactNode } from 'react';

export type ButtonVariant = 'primary' | 'secondary' | 'ghost' | 'danger';
export type ButtonSize = 'md' | 'sm';

export interface ButtonProps extends ButtonHTMLAttributes<HTMLButtonElement> {
  variant?: ButtonVariant;
  size?: ButtonSize;
  loading?: boolean;
  leftIcon?: ReactNode;
  rightIcon?: ReactNode;
}

const VARIANT_CLASSES: Record<ButtonVariant, string> = {
  primary:
    'bg-[var(--bb-accent)] text-[var(--bb-accent-fg)] border border-transparent hover:bg-[var(--bb-accent-hover)]',
  secondary:
    'bg-[var(--bb-surface)] text-[var(--bb-fg-primary)] border border-[var(--bb-border-strong)] hover:bg-[var(--bb-elevated)]',
  ghost:
    'bg-transparent text-[var(--bb-fg-secondary)] border border-transparent hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
  danger:
    'bg-[var(--bb-danger)] text-[var(--bb-danger-fg)] border border-transparent hover:opacity-90',
};

const SIZE_CLASSES: Record<ButtonSize, string> = {
  md: 'min-h-[44px] px-4 py-2.5 text-sm gap-2',
  sm: 'min-h-[38px] px-3 py-1.5 text-xs gap-1.5',
};

export function Button({
  variant = 'primary',
  size = 'md',
  loading = false,
  disabled = false,
  leftIcon,
  rightIcon,
  className = '',
  type = 'button',
  children,
  ...rest
}: ButtonProps) {
  const isDisabled = disabled || loading;

  return (
    <button
      type={type}
      disabled={isDisabled}
      aria-busy={loading || undefined}
      className={[
        'inline-flex items-center justify-center rounded-[var(--bb-radius-md)] font-medium',
        'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
        'cursor-pointer disabled:cursor-not-allowed disabled:opacity-55',
        'whitespace-nowrap select-none',
        VARIANT_CLASSES[variant],
        SIZE_CLASSES[size],
        className,
      ]
        .filter(Boolean)
        .join(' ')}
      {...rest}
    >
      {loading ? (
        <Loader2 className="h-4 w-4 shrink-0 animate-spin" aria-hidden="true" />
      ) : (
        leftIcon
      )}
      <span>{children}</span>
      {!loading && rightIcon}
    </button>
  );
}
