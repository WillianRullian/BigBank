import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { apiRequest } from '@/api/client';
import { ApiError } from '@/api/problemDetail';
import type { LoginResponse, SimulacaoEmprestimoDto, UsuarioAutenticado } from '@/api/types';
import { SimulatorPage } from '@/features/simulator/SimulatorPage';
import { AuthProvider, SESSION_STORAGE_KEY, useAuth } from '../AuthContext';
import { LoginPage } from '../LoginPage';
import { RequireAuth } from '../RequireAuth';

const mockLogin = vi.fn<(...args: unknown[]) => Promise<LoginResponse>>();
const mockGetMe = vi.fn<(...args: unknown[]) => Promise<UsuarioAutenticado>>();
const mockSimulateLoan = vi.fn<(...args: unknown[]) => Promise<SimulacaoEmprestimoDto>>();

vi.mock('@/api/endpoints', async (importOriginal) => {
  const actual = await importOriginal<typeof import('@/api/endpoints')>();
  return {
    ...actual,
    login: (...args: unknown[]) => mockLogin(...args),
    getMe: (...args: unknown[]) => mockGetMe(...args),
    simulateLoan: (...args: unknown[]) => mockSimulateLoan(...args),
  };
});

function createTestQueryClient() {
  return new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });
}

function SignOutButton() {
  const { signOut } = useAuth();
  return (
    <button type="button" onClick={signOut}>
      Sair
    </button>
  );
}

function renderWithRoutes(
  initialPath: string,
  queryClient: QueryClient = createTestQueryClient(),
) {
  return {
    queryClient,
    ...render(
      <QueryClientProvider client={queryClient}>
        <MemoryRouter initialEntries={[initialPath]}>
          <AuthProvider>
            <Routes>
              <Route path="/login" element={<LoginPage />} />
              <Route path="/simulador" element={<SimulatorPage />} />
              <Route element={<RequireAuth allowedRoles={['CLIENTE']} />}>
                <Route
                  path="/app"
                  element={
                    <div>
                      Portal Cliente
                      <SignOutButton />
                    </div>
                  }
                />
              </Route>
              <Route element={<RequireAuth allowedRoles={['GESTOR']} />}>
                <Route path="/backoffice" element={<div>Backoffice Gestor</div>} />
              </Route>
            </Routes>
          </AuthProvider>
        </MemoryRouter>
      </QueryClientProvider>,
    ),
  };
}

describe('Auth flow, Route Guard and Simulator', () => {
  beforeEach(() => {
    window.sessionStorage.clear();
    mockLogin.mockReset();
    mockGetMe.mockReset();
    mockSimulateLoan.mockReset();
  });

  afterEach(() => {
    cleanup();
    vi.useRealTimers();
  });

  it('toggles password visibility and maps HTTP 400 field errors on LoginPage', async () => {
    const user = userEvent.setup();
    mockLogin.mockRejectedValueOnce(
      new ApiError({
        status: 400,
        title: 'Dados inválidos',
        detail: 'Revise os campos informados.',
        campos: {
          identificador: 'Informe o identificador.',
          senha: 'Informe a senha.',
        },
      }),
    );

    renderWithRoutes('/login');

    const senhaInput = screen.getByLabelText(/senha/i, { selector: 'input' });
    expect(senhaInput).toHaveAttribute('type', 'password');

    await user.click(screen.getByRole('button', { name: 'Mostrar senha' }));
    expect(senhaInput).toHaveAttribute('type', 'text');

    await user.click(screen.getByRole('button', { name: 'Entrar' }));

    expect(await screen.findByText('Informe o identificador.')).toBeInTheDocument();
    expect(screen.getByText('Informe a senha.')).toBeInTheDocument();
    expect(screen.getByText('Revise os campos informados.')).toBeInTheDocument();
  });

  it('signs in as CLIENTE and navigates to /app, redirecting if accessing /backoffice', async () => {
    const user = userEvent.setup();
    const clienteUser: UsuarioAutenticado = {
      id: 'cli-1',
      identificador: 'teste@bigbank.dev',
      nome: 'Cliente Teste',
      perfil: 'CLIENTE',
    };
    const expiresAt = new Date(Date.now() + 30 * 60_000).toISOString();

    mockLogin.mockResolvedValueOnce({
      accessToken: 'jwt-token-cliente',
      tokenType: 'Bearer',
      expiresAt,
      usuario: clienteUser,
    });

    renderWithRoutes('/login');

    await user.type(screen.getByLabelText(/identificador/i), 'teste@bigbank.dev');
    await user.type(screen.getByLabelText(/senha/i, { selector: 'input' }), 'Teste@BigBank2026');
    await user.click(screen.getByRole('button', { name: 'Entrar' }));

    expect(await screen.findByText('Portal Cliente')).toBeInTheDocument();
    expect(window.sessionStorage.getItem(SESSION_STORAGE_KEY)).toContain('jwt-token-cliente');
  });

  it('clears already-expired session on mount without calling getMe', async () => {
    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: 'expired-token',
        expiresAt: new Date(Date.now() - 10_000).toISOString(),
        usuario: {
          id: 'cli-1',
          identificador: 'teste@bigbank.dev',
          nome: 'Cliente Teste',
          perfil: 'CLIENTE',
        },
      }),
    );

    renderWithRoutes('/app');

    expect(await screen.findByRole('heading', { name: 'Acesse sua conta' })).toBeInTheDocument();
    expect(mockGetMe).not.toHaveBeenCalled();
    expect(window.sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('flags sessionExpired when getMe returns 401 during hydration', async () => {
    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: 'revoked-token',
        expiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
        usuario: {
          id: 'cli-1',
          identificador: 'teste@bigbank.dev',
          nome: 'Cliente Teste',
          perfil: 'CLIENTE',
        },
      }),
    );

    mockGetMe.mockRejectedValueOnce(
      new ApiError({
        status: 401,
        title: 'Não autenticado',
        detail: 'Token inválido.',
      }),
    );

    renderWithRoutes('/app');

    expect(
      await screen.findByText(/Sua sessão expirou ou foi encerrada/i),
    ).toBeInTheDocument();
    expect(window.sessionStorage.getItem(SESSION_STORAGE_KEY)).toBeNull();
  });

  it('redirects CLIENTE away from GESTOR backoffice route', async () => {
    const clienteUser: UsuarioAutenticado = {
      id: 'cli-1',
      identificador: 'teste@bigbank.dev',
      nome: 'Cliente Teste',
      perfil: 'CLIENTE',
    };
    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: 'valid-token',
        expiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
        usuario: clienteUser,
      }),
    );
    mockGetMe.mockResolvedValueOnce(clienteUser);

    renderWithRoutes('/backoffice');

    expect(await screen.findByText('Portal Cliente')).toBeInTheDocument();
  });

  it('auto-simulates loan on mount and updates on preset click', async () => {
    const user = userEvent.setup();
    mockSimulateLoan
      .mockResolvedValueOnce({
        valorPrincipal: 10000,
        taxaJurosMensalPercentual: 2.5,
        parcelas: 24,
        valorParcela: 559.13,
        valorTotal: 13419.12,
        totalJuros: 3419.12,
      })
      .mockResolvedValueOnce({
        valorPrincipal: 10000,
        taxaJurosMensalPercentual: 2.5,
        parcelas: 48,
        valorParcela: 360.06,
        valorTotal: 17282.88,
        totalJuros: 7282.88,
      });

    renderWithRoutes('/simulador');

    expect(await screen.findByText(/559,13/)).toBeInTheDocument();
    expect(screen.getByRole('img', { name: /Composição do total a pagar/i })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: '48x' }));

    await waitFor(() => {
      expect(mockSimulateLoan).toHaveBeenCalledWith(
        {
          valorPrincipal: 10000,
          taxaJurosMensalPercentual: 2.5,
          parcelas: 48,
        },
        expect.objectContaining({ signal: expect.any(AbortSignal) }),
      );
    });
    expect(await screen.findByText(/360,06/)).toBeInTheDocument();
  });

  it('clears QueryClient cache and bb_hide_balances on signOut', async () => {
    const user = userEvent.setup();
    const queryClient = createTestQueryClient();
    const clearSpy = vi.spyOn(queryClient, 'clear');
    const clienteUser: UsuarioAutenticado = {
      id: 'cli-1',
      identificador: 'teste@bigbank.dev',
      nome: 'Cliente Teste',
      perfil: 'CLIENTE',
    };

    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: 'valid-token',
        expiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
        usuario: clienteUser,
      }),
    );
    window.sessionStorage.setItem('bb_hide_balances', 'true');
    queryClient.setQueryData(['dashboard', 'cliente', 'cli-1'], { saldoTotalContas: 500 });
    mockGetMe.mockResolvedValueOnce(clienteUser);

    renderWithRoutes('/app', queryClient);

    expect(await screen.findByText('Portal Cliente')).toBeInTheDocument();
    await user.click(screen.getByRole('button', { name: 'Sair' }));

    expect(await screen.findByRole('heading', { name: 'Acesse sua conta' })).toBeInTheDocument();
    expect(clearSpy).toHaveBeenCalled();
    expect(queryClient.getQueryData(['dashboard', 'cliente', 'cli-1'])).toBeUndefined();
    expect(window.sessionStorage.getItem('bb_hide_balances')).toBeNull();
  });

  it('ignores a stale 401 from a previous token after signing in as a new user', async () => {
    const user = userEvent.setup();
    let resolveStaleFetch!: (response: Response) => void;
    const fetchSpy = vi.spyOn(globalThis, 'fetch').mockImplementationOnce(
      () =>
        new Promise<Response>((resolve) => {
          resolveStaleFetch = resolve;
        }),
    );

    const oldUser: UsuarioAutenticado = {
      id: 'cli-old',
      identificador: 'old@bigbank.dev',
      nome: 'Old User',
      perfil: 'CLIENTE',
    };
    const newUser: UsuarioAutenticado = {
      id: 'cli-new',
      identificador: 'new@bigbank.dev',
      nome: 'New User',
      perfil: 'CLIENTE',
    };

    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: 'old-token',
        expiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
        usuario: oldUser,
      }),
    );
    mockGetMe.mockResolvedValueOnce(oldUser);
    mockLogin.mockResolvedValueOnce({
      accessToken: 'new-token',
      tokenType: 'Bearer',
      expiresAt: new Date(Date.now() + 30 * 60_000).toISOString(),
      usuario: newUser,
    });

    try {
      renderWithRoutes('/app');
      expect(await screen.findByText('Portal Cliente')).toBeInTheDocument();

      // Fire an in-flight request while old-token is active.
      const pendingRequest = apiRequest('/api/v1/dashboard/cliente/cli-old').catch(() => undefined);

      // Switch session to new-token.
      await user.click(screen.getByRole('button', { name: 'Sair' }));
      await screen.findByRole('heading', { name: 'Acesse sua conta' });
      await user.type(screen.getByLabelText(/identificador/i), 'new@bigbank.dev');
      await user.type(screen.getByLabelText(/senha/i, { selector: 'input' }), 'New@Pass2026');
      await user.click(screen.getByRole('button', { name: 'Entrar' }));
      expect(await screen.findByText('Portal Cliente')).toBeInTheDocument();

      // Resolve the old request with 401 — must NOT invalidate the new session.
      resolveStaleFetch(
        new Response(JSON.stringify({ title: 'Não autenticado', detail: 'Expirado' }), {
          status: 401,
          headers: { 'Content-Type': 'application/problem+json' },
        }),
      );
      await pendingRequest;

      expect(screen.getByText('Portal Cliente')).toBeInTheDocument();
      expect(window.sessionStorage.getItem(SESSION_STORAGE_KEY)).toContain('new-token');
    } finally {
      fetchSpy.mockRestore();
    }
  });

  it('shows a retry gate screen when getMe fails with non-401 during hydration', async () => {
    const user = userEvent.setup();
    const clienteUser: UsuarioAutenticado = {
      id: 'cli-1',
      identificador: 'teste@bigbank.dev',
      nome: 'Cliente Teste',
      perfil: 'CLIENTE',
    };

    window.sessionStorage.setItem(
      SESSION_STORAGE_KEY,
      JSON.stringify({
        accessToken: 'valid-token',
        expiresAt: new Date(Date.now() + 10 * 60_000).toISOString(),
        usuario: clienteUser,
      }),
    );

    mockGetMe
      .mockRejectedValueOnce(
        new ApiError({
          status: 503,
          title: 'Indisponível',
          detail: 'Serviço temporariamente indisponível.',
        }),
      )
      .mockResolvedValueOnce(clienteUser);

    renderWithRoutes('/app');

    expect(
      await screen.findByText('Não foi possível validar sua sessão'),
    ).toBeInTheDocument();
    expect(screen.queryByText('Portal Cliente')).not.toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Ir para o login' })).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Tentar novamente' }));
    expect(await screen.findByText('Portal Cliente')).toBeInTheDocument();
  });

  it('cancels pending debounce when clicking "Simular agora"', async () => {
    vi.useFakeTimers({ shouldAdvanceTime: true });
    const user = userEvent.setup({ advanceTimers: vi.advanceTimersByTime });
    mockSimulateLoan.mockResolvedValue({
      valorPrincipal: 10000,
      taxaJurosMensalPercentual: 2.5,
      parcelas: 24,
      valorParcela: 559.13,
      valorTotal: 13419.12,
      totalJuros: 3419.12,
    });

    renderWithRoutes('/simulador');
    await waitFor(() => expect(mockSimulateLoan).toHaveBeenCalledTimes(1));

    mockSimulateLoan.mockClear();

    await user.click(screen.getByRole('button', { name: '48x' }));
    await user.click(screen.getByRole('button', { name: 'Simular agora' }));

    await waitFor(() => expect(mockSimulateLoan).toHaveBeenCalledTimes(1));

    vi.advanceTimersByTime(500);
    expect(mockSimulateLoan).toHaveBeenCalledTimes(1);
  });
});
