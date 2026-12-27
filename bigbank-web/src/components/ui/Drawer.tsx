import { X } from 'lucide-react';
import { useEffect, useId, useRef } from 'react';
import type { MouseEvent, ReactNode } from 'react';
import { createPortal } from 'react-dom';

export interface DrawerProps {
  open: boolean;
  onClose: () => void;
  title: string;
  subtitle?: string;
  children: ReactNode;
  footer?: ReactNode;
}

const FOCUSABLE_SELECTOR = [
  'a[href]',
  'button:not([disabled])',
  'input:not([disabled])',
  'select:not([disabled])',
  'textarea:not([disabled])',
  '[tabindex]:not([tabindex="-1"])',
].join(', ');

function getFocusableElements(container: HTMLElement): HTMLElement[] {
  return Array.from(container.querySelectorAll<HTMLElement>(FOCUSABLE_SELECTOR)).filter(
    (el) => !el.hasAttribute('disabled') && el.getAttribute('aria-hidden') !== 'true',
  );
}

export function Drawer({ open, onClose, title, subtitle, children, footer }: DrawerProps) {
  const titleId = useId();
  const subtitleId = useId();
  const panelRef = useRef<HTMLDivElement>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);
  const onCloseRef = useRef(onClose);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    if (!open) {
      return;
    }

    previousFocusRef.current =
      document.activeElement instanceof HTMLElement ? document.activeElement : null;

    const previousOverflow = document.body.style.overflow;
    document.body.style.overflow = 'hidden';

    const panel = panelRef.current;
    if (panel) {
      const explicitTarget = panel.querySelector<HTMLElement>('[data-autofocus], [autofocus]');
      const focusable = getFocusableElements(panel);
      const initialTarget = explicitTarget ?? focusable[0] ?? panel;
      initialTarget.focus();
    }

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        event.stopPropagation();
        onCloseRef.current();
        return;
      }

      if (event.key !== 'Tab' || !panelRef.current) {
        return;
      }

      const focusable = getFocusableElements(panelRef.current);
      if (focusable.length === 0) {
        event.preventDefault();
        panelRef.current.focus();
        return;
      }

      const first = focusable[0];
      const last = focusable[focusable.length - 1];
      const active = document.activeElement;

      if (event.shiftKey) {
        if (active === first || active === panelRef.current || !panelRef.current.contains(active)) {
          event.preventDefault();
          last.focus();
        }
      } else if (
        active === last ||
        active === panelRef.current ||
        !panelRef.current.contains(active)
      ) {
        event.preventDefault();
        first.focus();
      }
    };

    document.addEventListener('keydown', handleKeyDown);

    return () => {
      document.removeEventListener('keydown', handleKeyDown);
      document.body.style.overflow = previousOverflow;
      const previous = previousFocusRef.current;
      if (previous && previous.isConnected) {
        previous.focus();
      }
      previousFocusRef.current = null;
    };
  }, [open]);

  if (!open) {
    return null;
  }

  const handleBackdropClick = (event: MouseEvent<HTMLDivElement>) => {
    if (event.target === event.currentTarget) {
      onClose();
    }
  };

  return createPortal(
    <div
      className={[
        'fixed inset-0 z-50 flex justify-end bg-black/45',
        'transition-opacity duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]',
      ].join(' ')}
      onClick={handleBackdropClick}
    >
      <div
        ref={panelRef}
        role="dialog"
        aria-modal="true"
        aria-labelledby={titleId}
        aria-describedby={subtitle ? subtitleId : undefined}
        tabIndex={-1}
        className={[
          'flex h-full w-full max-w-[460px] flex-col border-l border-[var(--bb-border)]',
          'bg-[var(--bb-surface)] text-[var(--bb-fg-primary)] shadow-[var(--bb-shadow-overlay)]',
          'transition-transform duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]',
          'outline-none',
        ].join(' ')}
      >
        <header className="flex shrink-0 items-start justify-between gap-4 border-b border-[var(--bb-border)] px-6 py-5">
          <div className="min-w-0 space-y-1">
            <h2
              id={titleId}
              className="font-display text-lg font-bold tracking-tight text-[var(--bb-fg-primary)]"
            >
              {title}
            </h2>
            {subtitle && (
              <p id={subtitleId} className="text-sm text-[var(--bb-fg-secondary)]">
                {subtitle}
              </p>
            )}
          </div>

          <button
            type="button"
            onClick={onClose}
            aria-label="Fechar painel"
            className={[
              'inline-flex min-h-[44px] min-w-[44px] shrink-0 items-center justify-center',
              'rounded-[var(--bb-radius-md)] border border-transparent text-[var(--bb-fg-secondary)]',
              'cursor-pointer transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
              'hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
            ].join(' ')}
          >
            <X className="h-5 w-5" aria-hidden="true" />
          </button>
        </header>

        <div className="min-h-0 flex-1 overflow-y-auto px-6 py-5">{children}</div>

        {footer && (
          <footer className="shrink-0 border-t border-[var(--bb-border)] bg-[var(--bb-surface)] px-6 py-4">
            {footer}
          </footer>
        )}
      </div>
    </div>,
    document.body,
  );
}
