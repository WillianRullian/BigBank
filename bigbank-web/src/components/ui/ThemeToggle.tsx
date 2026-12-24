import { Moon, Sun } from 'lucide-react';
import { useState } from 'react';
import { applyTheme, getInitialTheme } from '@/lib/theme';
import type { ThemeMode } from '@/lib/theme';

export interface ThemeToggleProps {
  className?: string;
}

export function ThemeToggle({ className = '' }: ThemeToggleProps) {
  const [theme, setTheme] = useState<ThemeMode>(() => getInitialTheme());

  const handleToggle = () => {
    const nextTheme: ThemeMode = theme === 'dark' ? 'light' : 'dark';
    applyTheme(nextTheme);
    setTheme(nextTheme);
  };

  const label = theme === 'dark' ? 'Ativar tema claro' : 'Ativar tema escuro';

  return (
    <button
      type="button"
      onClick={handleToggle}
      aria-label={label}
      title={label}
      className={[
        'inline-flex min-h-[44px] min-w-[44px] items-center justify-center',
        'rounded-[var(--bb-radius-md)] border border-[var(--bb-border)]',
        'bg-[var(--bb-surface)] text-[var(--bb-fg-secondary)] cursor-pointer',
        'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
        'hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
        className,
      ]
        .filter(Boolean)
        .join(' ')}
    >
      {theme === 'dark' ? (
        <Sun className="h-[18px] w-[18px]" aria-hidden="true" />
      ) : (
        <Moon className="h-[18px] w-[18px]" aria-hidden="true" />
      )}
    </button>
  );
}
