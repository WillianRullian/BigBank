import { useId } from 'react';
import type { InputHTMLAttributes, ReactNode } from 'react';

export interface InputProps extends Omit<InputHTMLAttributes<HTMLInputElement>, 'id'> {
  id?: string;
  label: string;
  hint?: string;
  error?: string;
  rightAdornment?: ReactNode;
  containerClassName?: string;
}

export function Input({
  id,
  label,
  hint,
  error,
  rightAdornment,
  containerClassName = '',
  className = '',
  required,
  ...rest
}: InputProps) {
  const generatedId = useId();
  const inputId = id ?? generatedId;
  const hintId = hint ? `${inputId}-hint` : undefined;
  const errorId = error ? `${inputId}-error` : undefined;

  const describedBy = [errorId, hintId].filter(Boolean).join(' ') || undefined;

  return (
    <div className={['flex flex-col gap-1.5', containerClassName].filter(Boolean).join(' ')}>
      <label
        htmlFor={inputId}
        className="text-sm font-medium text-[var(--bb-fg-primary)]"
      >
        {label}
        {required && (
          <span className="ml-0.5 text-[var(--bb-danger)]" aria-hidden="true">
            *
          </span>
        )}
      </label>

      <div className="relative flex items-center">
        <input
          id={inputId}
          required={required}
          aria-invalid={error ? true : undefined}
          aria-describedby={describedBy}
          className={[
            'w-full min-h-[44px] rounded-[var(--bb-radius-md)] border bg-[var(--bb-surface)]',
            'px-3.5 py-2.5 text-sm text-[var(--bb-fg-primary)]',
            'placeholder:text-[var(--bb-fg-muted)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'disabled:cursor-not-allowed disabled:bg-[var(--bb-elevated)] disabled:opacity-70',
            error
              ? 'border-[var(--bb-danger)] focus-visible:outline-[var(--bb-danger)]'
              : 'border-[var(--bb-border-strong)] hover:border-[var(--bb-fg-muted)]',
            rightAdornment ? 'pr-11' : '',
            className,
          ]
            .filter(Boolean)
            .join(' ')}
          {...rest}
        />

        {rightAdornment && (
          <div className="absolute right-2 flex items-center justify-center text-[var(--bb-fg-muted)]">
            {rightAdornment}
          </div>
        )}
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
