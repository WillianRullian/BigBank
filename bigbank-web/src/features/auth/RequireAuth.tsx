import { Loader2 } from 'lucide-react';
import { Navigate, Outlet, useLocation } from 'react-router-dom';
import type { PerfilAcesso } from '@/api/types';
import { BigBankBrand } from '@/components/layout/BigBankBrand';
import { AlertBanner, Button, Skeleton } from '@/components/ui';
import { getHomePathForRole, useAuth } from './AuthContext';

export interface RequireAuthProps {
  allowedRoles?: PerfilAcesso[];
}

export function AuthLoadingScreen() {
  return (
    <div
      role="status"
      aria-live="polite"
      className="flex min-h-screen flex-col items-center justify-center bg-[var(--bb-bg)] px-6"
    >
      <div className="flex w-full max-w-sm flex-col items-center gap-6 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-8 shadow-[var(--bb-shadow-card)]">
        <BigBankBrand subtitle="Verificando sessão" />
        <div className="flex w-full flex-col gap-3">
          <Skeleton className="h-3 w-full" />
          <Skeleton className="h-3 w-4/5" />
          <Skeleton className="h-3 w-2/3" />
        </div>
        <div className="flex items-center gap-2 text-xs text-[var(--bb-fg-muted)]">
          <Loader2 className="h-4 w-4 animate-spin text-[var(--bb-accent)]" aria-hidden="true" />
          <span>Validando suas credenciais com segurança...</span>
        </div>
      </div>
    </div>
  );
}

export function AuthHydrationErrorScreen({
  message,
  onRetry,
  onBackToLogin,
}: {
  message: string;
  onRetry: () => void;
  onBackToLogin: () => void;
}) {
  return (
    <div className="flex min-h-screen flex-col items-center justify-center bg-[var(--bb-bg)] px-6">
      <div className="flex w-full max-w-md flex-col items-center gap-6 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-8 shadow-[var(--bb-shadow-card)]">
        <BigBankBrand subtitle="Validação pendente" />
        <div className="w-full space-y-4">
          <AlertBanner
            variant="error"
            title="Não foi possível validar sua sessão"
            onRetry={onRetry}
            retryLabel="Tentar novamente"
          >
            {message}
          </AlertBanner>
          <Button variant="secondary" className="w-full" onClick={onBackToLogin}>
            Ir para o login
          </Button>
        </div>
      </div>
    </div>
  );
}

export function RequireAuth({ allowedRoles }: RequireAuthProps) {
  const { isAuthenticated, isHydrating, hydrationError, retryHydration, signOut, usuario } =
    useAuth();
  const location = useLocation();

  if (isHydrating) {
    return <AuthLoadingScreen />;
  }

  if (hydrationError) {
    return (
      <AuthHydrationErrorScreen
        message={hydrationError}
        onRetry={retryHydration}
        onBackToLogin={signOut}
      />
    );
  }

  if (!isAuthenticated || !usuario) {
    return <Navigate to="/login" state={{ from: location }} replace />;
  }

  if (allowedRoles && !allowedRoles.includes(usuario.perfil)) {
    return <Navigate to={getHomePathForRole(usuario.perfil)} replace />;
  }

  return <Outlet />;
}
