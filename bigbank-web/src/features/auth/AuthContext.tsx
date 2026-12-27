import { useQueryClient } from '@tanstack/react-query';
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
const HIDE_BALANCES_STORAGE_KEY = 'bb_hide_balances';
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
  hydrationError: string | null;
  sessionExpired: boolean;
  expiringSoon: boolean;
  minutesRemaining: number | null;
  signIn: (identificador: string, senha: string) => Promise<UsuarioAutenticado>;
  signOut: () => void;
  refreshSession: () => Promise<void>;
  retryHydration: () => void;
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
    window.sessionStorage.removeItem(HIDE_BALANCES_STORAGE_KEY);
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
  const queryClient = useQueryClient();
  const initialSessionRef = useRef<StoredSession | null | undefined>(undefined);
  if (initialSessionRef.current === undefined) {
    initialSessionRef.current = loadInitialSession();
  }

  const [session, setSession] = useState<StoredSession | null>(() => initialSessionRef.current ?? null);
  const [isHydrating, setIsHydrating] = useState<boolean>(() => initialSessionRef.current !== null);
  const [hydrationError, setHydrationError] = useState<string | null>(null);
  const [hydrationAttempt, setHydrationAttempt] = useState<number>(0);
  const [sessionExpired, setSessionExpired] = useState<boolean>(false);
  const [expiration, setExpiration] = useState<ExpirationState>(() =>
    computeExpirationState(initialSessionRef.current?.expiresAt ?? null),
  );

  const tokenRef = useRef<string | null>(initialSessionRef.current?.accessToken ?? null);
  const sessionRef = useRef<StoredSession | null>(initialSessionRef.current ?? null);
  const needsHydrationRef = useRef<boolean>(initialSessionRef.current !== null);

  const clearSession = useCallback(
    (markExpired: boolean) => {
      needsHydrationRef.current = false;
      tokenRef.current = null;
      sessionRef.current = null;
      removeStoredSession();
      void queryClient.cancelQueries();
      queryClient.clear();
      setSession(null);
      setHydrationError(null);
      setIsHydrating(false);
      setExpiration({ expired: false, expiringSoon: false, minutesRemaining: null });
      setSessionExpired(markExpired);
    },
    [queryClient],
  );

  const handleUnauthorized = useCallback(
    (failedToken: string | null) => {
      if (!failedToken || failedToken !== tokenRef.current) {
        return;
      }
      clearSession(true);
    },
    [clearSession],
  );

  useLayoutEffect(() => {
    configureApiAuth({
      getToken: () => tokenRef.current,
      onUnauthorized: handleUnauthorized,
    });
  }, [handleUnauthorized]);

  // Verify stored token against /api/v1/auth/me on initial mount (and on retry).
  useEffect(() => {
    if (!needsHydrationRef.current) {
      return;
    }

    const target = sessionRef.current ?? initialSessionRef.current;
    if (!target) {
      needsHydrationRef.current = false;
      setIsHydrating(false);
      return;
    }

    const controller = new AbortController();
    tokenRef.current = target.accessToken;
    sessionRef.current = target;

    getMe({ signal: controller.signal })
      .then((freshUsuario) => {
        if (controller.signal.aborted) {
          return;
        }
        const current = sessionRef.current;
        if (!current || current.accessToken !== target.accessToken) {
          return;
        }
        const updated: StoredSession = {
          accessToken: current.accessToken,
          expiresAt: current.expiresAt,
          usuario: freshUsuario,
        };
        needsHydrationRef.current = false;
        sessionRef.current = updated;
        writeStoredSession(updated);
        setSession(updated);
        setHydrationError(null);
        setIsHydrating(false);
      })
      .catch((error: unknown) => {
        if (
          controller.signal.aborted ||
          (error instanceof DOMException && error.name === 'AbortError')
        ) {
          return;
        }
        if (
          error instanceof ApiError &&
          (error.status === 401 || error.status === 403 || error.status === 404)
        ) {
          clearSession(true);
          return;
        }
        setHydrationError(
          error instanceof ApiError
            ? error.detail
            : 'Não foi possível validar sua sessão com o servidor. Tente novamente.',
        );
        setIsHydrating(false);
      });

    return () => {
      controller.abort();
    };
  }, [clearSession, hydrationAttempt]);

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

  const signIn = useCallback(
    async (identificador: string, senha: string) => {
      const response = await login({ identificador, senha });
      void queryClient.cancelQueries();
      queryClient.clear();
      const nextSession: StoredSession = {
        accessToken: response.accessToken,
        expiresAt: response.expiresAt,
        usuario: response.usuario,
      };
      needsHydrationRef.current = false;
      tokenRef.current = nextSession.accessToken;
      sessionRef.current = nextSession;
      writeStoredSession(nextSession);
      setSessionExpired(false);
      setHydrationError(null);
      setExpiration(computeExpirationState(nextSession.expiresAt));
      setSession(nextSession);
      setIsHydrating(false);
      return response.usuario;
    },
    [queryClient],
  );

  const signOut = useCallback(() => {
    clearSession(false);
  }, [clearSession]);

  const refreshSession = useCallback(async () => {
    const activeToken = tokenRef.current;
    if (!activeToken) {
      return;
    }
    const freshUsuario = await getMe();
    if (!tokenRef.current || tokenRef.current !== activeToken) {
      return;
    }
    const current = sessionRef.current;
    if (!current || current.accessToken !== activeToken) {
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
  }, []);

  const retryHydration = useCallback(() => {
    if (!sessionRef.current) {
      clearSession(false);
      return;
    }
    needsHydrationRef.current = true;
    setHydrationError(null);
    setIsHydrating(true);
    setHydrationAttempt((prev) => prev + 1);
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
      hydrationError,
      sessionExpired,
      expiringSoon: session !== null && expiration.expiringSoon,
      minutesRemaining: session !== null ? expiration.minutesRemaining : null,
      signIn,
      signOut,
      refreshSession,
      retryHydration,
      clearSessionNotice,
    }),
    [
      session,
      expiration,
      isHydrating,
      hydrationError,
      sessionExpired,
      signIn,
      signOut,
      refreshSession,
      retryHydration,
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
