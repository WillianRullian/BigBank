import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { BrowserRouter, Navigate, Route, Routes } from 'react-router-dom';
import { AppShell } from '@/components/layout/AppShell';
import { ToastProvider } from '@/components/ui';
import { AuthProvider, getHomePathForRole, useAuth } from '@/features/auth/AuthContext';
import { LoginPage } from '@/features/auth/LoginPage';
import {
  AuthHydrationErrorScreen,
  AuthLoadingScreen,
  RequireAuth,
} from '@/features/auth/RequireAuth';
import { ClientAccountsPage } from '@/features/client/ClientAccountsPage';
import { ClientDashboardPage } from '@/features/client/ClientDashboardPage';
import { ClientProfilePage } from '@/features/client/ClientProfilePage';
import { ClientStatementPage } from '@/features/client/ClientStatementPage';
import { GestorDashboardPage } from '@/features/gestor/GestorDashboardPage';
import { SimulatorPage } from '@/features/simulator/SimulatorPage';

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      retry: 1,
      refetchOnWindowFocus: false,
      staleTime: 15_000,
    },
  },
});

function RootRedirect() {
  const { isAuthenticated, isHydrating, hydrationError, retryHydration, signOut, usuario } =
    useAuth();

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

  if (isAuthenticated && usuario) {
    return <Navigate to={getHomePathForRole(usuario.perfil)} replace />;
  }

  return <Navigate to="/login" replace />;
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <AuthProvider>
          <ToastProvider>
            <Routes>
              <Route path="/" element={<RootRedirect />} />
              <Route path="/login" element={<LoginPage />} />
              <Route path="/simulador" element={<SimulatorPage />} />

              <Route element={<RequireAuth allowedRoles={['CLIENTE']} />}>
                <Route element={<AppShell />}>
                  <Route path="/app" element={<ClientDashboardPage />} />
                  <Route path="/app/contas" element={<ClientAccountsPage />} />
                  <Route path="/app/extrato" element={<ClientStatementPage />} />
                  <Route path="/app/perfil" element={<ClientProfilePage />} />
                </Route>
              </Route>

              <Route element={<RequireAuth allowedRoles={['GESTOR']} />}>
                <Route element={<AppShell />}>
                  <Route path="/backoffice" element={<GestorDashboardPage />} />
                </Route>
              </Route>

              <Route path="*" element={<Navigate to="/" replace />} />
            </Routes>
          </ToastProvider>
        </AuthProvider>
      </BrowserRouter>
    </QueryClientProvider>
  );
}

export default App;
