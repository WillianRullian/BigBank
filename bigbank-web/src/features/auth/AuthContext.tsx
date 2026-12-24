import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useLayoutEffect,
  useMemo,
  useRef,
  useState,
} from 'react';
import type { ReactNode } from 'react';
import { configureApiAuth } from '@/api/client';
import { getMe, login } from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type { PerfilAcesso, UsuarioAutenticado } from '@/api/types';

export const SESSION_STORAGE_KEY = 'bb_session';
const EXPIRING_SOON_THRESHOLD_MS = 120_000;
const COUNTDOWN_INTERVAL_MS = 15_000;

interface StoredSession {
  accessToken: string;
  expiresAt: string;
  usuario: UsuarioAutenticado;
}

interface ExpirationState {
  expired: boolean;
  expiringSoon: boolean;
  minutesRemaining: number | null;
}

export interface AuthContextValue {
  usuario: UsuarioAutenticado | null;
  accessToken: string | null;
  expiresAt: string | null;
  isAuthenticated: boolean;
  isHydrating: boolean;
  sessionExpired: boolean;
  expiringSoon: boolean;
  minutesRemaining: number | null;
  signIn: (identificador: string, senha: string) => Promise<UsuarioAutenticado>;
  signOut: () => void;
  clearSessionNotice: () => void;
}

const AuthContext = createContext<AuthContextValue | null>(null);

export function getHomePathForRole(perfil: PerfilAcesso): string {
  return perfil === 'GESTOR' ? '/backoffice' : '/app';
}

function isPerfilAcesso(value: unknown): value is PerfilAcesso {
  return value === 'CLIENTE' || value === 'GESTOR';
}

function isUsuarioAutenticado(value: unknown): value is UsuarioAutenticado {
  if (typeof value !== 'object' || value === null) {
    return false;
  }
  const candidate = value as Record<string, unknown>;
  return (
    typeof candidate.id === 'string' &&
    typeof candidate.identificador === 'string' &&
    typeof candidate.nome === 'string' &&
    isPerfilAcesso(candidate.perfil)
  );
}

function readStoredSession(): StoredSession | null {
  if (typeof window === 'undefined') {
    return null;
  }
  try {
    const raw = window.sessionStorage.getItem(SESSION_STORAGE_KEY);
    if (!raw) {
      return null;
    }
    const parsed: unknown = JSON.parse(raw);
    if (typeof parsed !== 'object' || parsed === null) {
      return null;
    }
    const record = parsed as Record<string, unknown>;
    if (
      typeof record.accessToken !== 'string' ||
      record.accessToken.trim().length === 0 ||
      typeof record.expiresAt !== 'string' ||
      !isUsuarioAutenticado(record.usuario)
    ) {
      return null;
    }
    return {
      accessToken: record.accessToken,
      expiresAt: record.expiresAt,
      usuario: record.usuario,
    };
  } catch {
    return null;
  }
}

function writeStoredSession(session: StoredSession): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.sessionStorage.setItem(SESSION_STORAGE_KEY, JSON.stringify(session));
  } catch {
    // Ignore storage access restrictions (e.g. private browsing).
  }
}

function removeStoredSession(): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.sessionStorage.removeItem(SESSION_STORAGE_KEY);
  } catch {
    // Ignore storage access restrictions.
  }
}

function computeExpirationState(expiresAt: string | null): ExpirationState {
  if (!expiresAt) {
    return { expired: false, expiringSoon: false, minutesRemaining: null };
  }
  const expiresAtMs = Date.parse(expiresAt);
  if (!Number.isFinite(expiresAtMs)) {
    return { expired: true, expiringSoon: false, minutesRemaining: 0 };
  }
  const remainingMs = expiresAtMs - Date.now();
  if (remainingMs <= 0) {
    return { expired: true, expiringSoon: false, minutesRemaining: 0 };
  }
  return {
    expired: false,
    expiringSoon: remainingMs < EXPIRING_SOON_THRESHOLD_MS,
    minutesRemaining: Math.max(1, Math.ceil(remainingMs / 60_000)),
  };
}

function loadInitialSession(): StoredSession | null {
  const stored = readStoredSession();
  if (!stored) {
    return null;
  }
  const expiration = computeExpirationState(stored.expiresAt);
  if (expiration.expired) {
    removeStoredSession();
    return null;
  }
  return stored;
}

export function AuthProvider({ children }: { children: ReactNode }) {
  const initialSessionRef = useRef<StoredSession | null | undefined>(undefined);
  if (initialSessionRef.current === undefined) {
    initialSessionRef.current = loadInitialSession();
  }

  const [session, setSession] = useState<StoredSession | null>(() => initialSessionRef.current ?? null);
  const [isHydrating, setIsHydrating] = useState<boolean>(() => initialSessionRef.current !== null);
  const [sessionExpired, setSessionExpired] = useState<boolean>(false);
  const [expiration, setExpiration] = useState<ExpirationState>(() =>
    computeExpirationState(initialSessionRef.current?.expiresAt ?? null),
  );

  const tokenRef = useRef<string | null>(initialSessionRef.current?.accessToken ?? null);
  const sessionRef = useRef<StoredSession | null>(initialSessionRef.current ?? null);

  const clearSession = useCallback((markExpired: boolean) => {
    tokenRef.current = null;
    sessionRef.current = null;
    removeStoredSession();
    setSession(null);
    setExpiration({ expired: false, expiringSoon: false, minutesRemaining: null });
    setSessionExpired(markExpired);
  }, []);

  const handleUnauthorized = useCallback(() => {
    if (tokenRef.current !== null || sessionRef.current !== null) {
      clearSession(true);
    }
  }, [clearSession]);

  useLayoutEffect(() => {
    configureApiAuth({
      getToken: () => tokenRef.current,
      onUnauthorized: handleUnauthorized,
    });
  }, [handleUnauthorized]);

  // Verify stored token against /api/v1/auth/me on initial mount.
  useEffect(() => {
    const initial = initialSessionRef.current;
    if (!initial) {
      return;
    }

    let cancelled = false;
    tokenRef.current = initial.accessToken;
    sessionRef.current = initial;

    getMe()
      .then((freshUsuario) => {
        if (cancelled) {
          return;
        }
        const current = sessionRef.current;
        if (!current || current.accessToken !== initial.accessToken) {
          return;
        }
        const updated: StoredSession = {
          accessToken: current.accessToken,
          expiresAt: current.expiresAt,
          usuario: freshUsuario,
        };
        sessionRef.current = updated;
        writeStoredSession(updated);
        setSession(updated);
        setIsHydrating(false);
      })
      .catch((error: unknown) => {
        if (cancelled) {
          return;
        }
        if (
          error instanceof ApiError &&
          (error.status === 401 || error.status === 403 || error.status === 404)
        ) {
          clearSession(true);
        }
        setIsHydrating(false);
      });

    return () => {
      cancelled = true;
    };
  }, [clearSession]);

  // Track expiration countdown every 15s while a session is active.
  useEffect(() => {
    const expiresAt = session?.expiresAt ?? null;
    if (!expiresAt) {
      setExpiration({ expired: false, expiringSoon: false, minutesRemaining: null });
      return;
    }

    const evaluate = () => {
      const next = computeExpirationState(expiresAt);
      if (next.expired) {
        clearSession(true);
        return;
      }
      setExpiration(next);
    };

    evaluate();
    const intervalId = window.setInterval(evaluate, COUNTDOWN_INTERVAL_MS);
    return () => {
      window.clearInterval(intervalId);
    };
  }, [session?.expiresAt, clearSession]);

  const signIn = useCallback(async (identificador: string, senha: string) => {
    const response = await login({ identificador, senha });
    const nextSession: StoredSession = {
      accessToken: response.accessToken,
      expiresAt: response.expiresAt,
      usuario: response.usuario,
    };
    tokenRef.current = nextSession.accessToken;
    sessionRef.current = nextSession;
    writeStoredSession(nextSession);
    setSessionExpired(false);
    setExpiration(computeExpirationState(nextSession.expiresAt));
    setSession(nextSession);
    setIsHydrating(false);
    return response.usuario;
  }, []);

  const signOut = useCallback(() => {
    clearSession(false);
  }, [clearSession]);

  const clearSessionNotice = useCallback(() => {
    setSessionExpired(false);
  }, []);

  const value = useMemo<AuthContextValue>(
    () => ({
      usuario: session?.usuario ?? null,
      accessToken: session?.accessToken ?? null,
      expiresAt: session?.expiresAt ?? null,
      isAuthenticated: session !== null && !expiration.expired,
      isHydrating,
      sessionExpired,
      expiringSoon: session !== null && expiration.expiringSoon,
      minutesRemaining: session !== null ? expiration.minutesRemaining : null,
      signIn,
      signOut,
      clearSessionNotice,
    }),
    [
      session,
      expiration,
      isHydrating,
      sessionExpired,
      signIn,
      signOut,
      clearSessionNotice,
    ],
  );

  return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>;
}

export function useAuth(): AuthContextValue {
  const ctx = useContext(AuthContext);
  if (!ctx) {
    throw new Error('useAuth deve ser utilizado dentro de um AuthProvider.');
  }
  return ctx;
}
