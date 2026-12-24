import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/problemDetail';
import type { LoginResponse, SimulacaoEmprestimoDto, UsuarioAutenticado } from '@/api/types';
import { SimulatorPage } from '@/features/simulator/SimulatorPage';
import { AuthProvider, SESSION_STORAGE_KEY } from '../AuthContext';
import { LoginPage } from '../LoginPage';
import { RequireAuth } from '../RequireAuth';

const mockLogin = vi.fn<(...args: unknown[]) => Promise<LoginResponse>>();
const mockGetMe = vi.fn<() => Promise<UsuarioAutenticado>>();
const mockSimulateLoan = vi.fn<(...args: unknown[]) => Promise<SimulacaoEmprestimoDto>>();

vi.mock('@/api/endpoints', () => ({
  login: (...args: unknown[]) => mockLogin(...args),
  getMe: () => mockGetMe(),
  simulateLoan: (...args: unknown[]) => mockSimulateLoan(...args),
}));

function renderWithRoutes(initialPath: string) {
  return render(
    <MemoryRouter initialEntries={[initialPath]}>
      <AuthProvider>
        <Routes>
          <Route path="/login" element={<LoginPage />} />
          <Route path="/simulador" element={<SimulatorPage />} />
          <Route element={<RequireAuth allowedRoles={['CLIENTE']} />}>
            <Route path="/app" element={<div>Portal Cliente</div>} />
          </Route>
          <Route element={<RequireAuth allowedRoles={['GESTOR']} />}>
            <Route path="/backoffice" element={<div>Backoffice Gestor</div>} />
          </Route>
        </Routes>
      </AuthProvider>
    </MemoryRouter>,
  );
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
});
