import { AlertCircle, CheckCircle2, Info, X } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import type { ReactNode } from 'react';

export type ToastTone = 'success' | 'info' | 'error';

export interface ToastInput {
  tone: ToastTone;
  title: string;
  description?: string;
}

interface ToastItem extends ToastInput {
  id: string;
}

export interface ToastContextValue {
  notify: (toast: ToastInput) => void;
}

const MAX_TOASTS = 4;
const AUTO_DISMISS_MS = 5_000;

const TONE_META: Record<ToastTone, { Icon: LucideIcon; iconClass: string; badgeClass: string }> = {
  success: {
    Icon: CheckCircle2,
    iconClass: 'text-[var(--bb-success)]',
    badgeClass: 'bg-[var(--bb-success-soft)]',
  },
  info: {
    Icon: Info,
    iconClass: 'text-[var(--bb-info)]',
    badgeClass: 'bg-[var(--bb-info-soft)]',
  },
  error: {
    Icon: AlertCircle,
    iconClass: 'text-[var(--bb-danger)]',
    badgeClass: 'bg-[var(--bb-danger-soft)]',
  },
};

const ToastContext = createContext<ToastContextValue | null>(null);

export function ToastProvider({ children }: { children: ReactNode }) {
  const [toasts, setToasts] = useState<ToastItem[]>([]);
  const timersRef = useRef<Map<string, ReturnType<typeof setTimeout>>>(new Map());
  const counterRef = useRef(0);

  const dismiss = useCallback((id: string) => {
    const timer = timersRef.current.get(id);
    if (timer !== undefined) {
      clearTimeout(timer);
      timersRef.current.delete(id);
    }
    setToasts((prev) => prev.filter((item) => item.id !== id));
  }, []);

  const notify = useCallback(
    (toast: ToastInput) => {
      counterRef.current += 1;
      const id = `bb-toast-${counterRef.current}`;

      setToasts((prev) => {
        const next = [...prev, { ...toast, id }];
        if (next.length <= MAX_TOASTS) {
          return next;
        }
        const evicted = next.slice(0, next.length - MAX_TOASTS);
        for (const item of evicted) {
          const timer = timersRef.current.get(item.id);
          if (timer !== undefined) {
            clearTimeout(timer);
            timersRef.current.delete(item.id);
          }
        }
        return next.slice(next.length - MAX_TOASTS);
      });

      const timer = setTimeout(() => {
        timersRef.current.delete(id);
        setToasts((prev) => prev.filter((item) => item.id !== id));
      }, AUTO_DISMISS_MS);

      timersRef.current.set(id, timer);
    },
    [],
  );

  useEffect(() => {
    const timers = timersRef.current;
    return () => {
      for (const timer of timers.values()) {
        clearTimeout(timer);
      }
      timers.clear();
    };
  }, []);

  const value = useMemo<ToastContextValue>(() => ({ notify }), [notify]);

  return (
    <ToastContext.Provider value={value}>
      {children}

      <div
        aria-live="polite"
        aria-atomic="false"
        className="pointer-events-none fixed right-4 bottom-20 z-[60] flex w-[calc(100vw-2rem)] max-w-sm flex-col gap-2.5 xl:bottom-6"
      >
        {toasts.map((toast) => {
          const { Icon, iconClass, badgeClass } = TONE_META[toast.tone];
          return (
            <div
              key={toast.id}
              role="status"
              className={[
                'pointer-events-auto flex items-start gap-3 rounded-[var(--bb-radius-md)]',
                'border border-[var(--bb-border)] bg-[var(--bb-surface)] p-3.5',
                'shadow-[var(--bb-shadow-overlay)]',
              ].join(' ')}
            >
              <div
                className={[
                  'mt-0.5 flex h-8 w-8 shrink-0 items-center justify-center rounded-[var(--bb-radius-full)]',
                  badgeClass,
                ].join(' ')}
              >
                <Icon className={['h-4 w-4', iconClass].join(' ')} aria-hidden="true" />
              </div>

              <div className="min-w-0 flex-1 space-y-0.5 pt-0.5">
                <p className="text-sm font-semibold text-[var(--bb-fg-primary)]">{toast.title}</p>
                {toast.description && (
                  <p className="text-xs text-[var(--bb-fg-secondary)]">{toast.description}</p>
                )}
              </div>

              <button
                type="button"
                onClick={() => dismiss(toast.id)}
                aria-label="Fechar notificação"
                className={[
                  '-my-1 -mr-1 inline-flex min-h-[44px] min-w-[44px] shrink-0 items-center justify-center',
                  'rounded-[var(--bb-radius-md)] text-[var(--bb-fg-muted)] cursor-pointer',
                  'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                  'hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
                ].join(' ')}
              >
                <X className="h-4 w-4" aria-hidden="true" />
              </button>
            </div>
          );
        })}
      </div>
    </ToastContext.Provider>
  );
}

export function useToast(): ToastContextValue {
  const ctx = useContext(ToastContext);
  if (!ctx) {
    throw new Error('useToast deve ser utilizado dentro de um ToastProvider.');
  }
  return ctx;
}
