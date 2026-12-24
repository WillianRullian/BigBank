export type ThemeMode = 'light' | 'dark';

const THEME_STORAGE_KEY = 'bb-theme';

function isThemeMode(value: unknown): value is ThemeMode {
  return value === 'light' || value === 'dark';
}

export function getInitialTheme(): ThemeMode {
  if (typeof document !== 'undefined') {
    const attrTheme = document.documentElement.dataset.theme;
    if (isThemeMode(attrTheme)) {
      return attrTheme;
    }
  }

  if (typeof window !== 'undefined') {
    try {
      const stored = window.localStorage.getItem(THEME_STORAGE_KEY);
      if (isThemeMode(stored)) {
        return stored;
      }
    } catch {
      // Ignore storage access restrictions (e.g., private browsing).
    }

    if (window.matchMedia && window.matchMedia('(prefers-color-scheme: dark)').matches) {
      return 'dark';
    }
  }

  return 'light';
}

export function applyTheme(theme: ThemeMode): void {
  if (typeof document !== 'undefined') {
    document.documentElement.dataset.theme = theme;
  }

  if (typeof window !== 'undefined') {
    try {
      window.localStorage.setItem(THEME_STORAGE_KEY, theme);
    } catch {
      // Ignore storage access restrictions.
    }
  }
}
