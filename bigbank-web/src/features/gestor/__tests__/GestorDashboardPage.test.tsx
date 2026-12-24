import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/problemDetail';
import type {
  ClienteResponse,
  DashboardGestorResponse,
  GestorResponse,
  PaginaResponse,
} from '@/api/types';
import { formatBRL } from '@/lib/format';
import { GestorDashboardPage } from '../GestorDashboardPage';

const brl = (value: number) => formatBRL(value).replace(/\u00a0/g, ' ');

const mockGetDashboardGestor = vi.fn<() => Promise<DashboardGestorResponse>>();
const mockListClientes = vi.fn<(params: unknown) => Promise<PaginaResponse<ClienteResponse>>>();
const mockListGestores = vi.fn<(params: unknown) => Promise<PaginaResponse<GestorResponse>>>();

vi.mock('@/api/endpoints', () => ({
  getDashboardGestor: () => mockGetDashboardGestor(),
  listClientes: (params: unknown) => mockListClientes(params),
  listGestores: (params: unknown) => mockListGestores(params),
}));

vi.mock('@/features/auth/AuthContext', () => ({
  useAuth: () => ({
    usuario: {
      id: 'ges-1',
      identificador: 'admin.bigbank',
      nome: 'Administrador Principal',
      perfil: 'GESTOR',
    },
  }),
}));

const sampleDashboard: DashboardGestorResponse = {
  totalClientesAtivos: 42,
  totalContasAtivas: 60,
  saldoTotalSobCustodia: 985420.5,
  contasPorTipo: [
    { tipo: 'CONTA_CORRENTE', quantidade: 38, saldoTotal: 615420.5 },
    { tipo: 'CONTA_POUPANCA', quantidade: 22, saldoTotal: 370000 },
  ],
  totalProdutosAtivos: 50,
  produtosPorTipo: [
    { tipo: 'CARTAO_CREDITO', quantidade: 20 },
    { tipo: 'EMPRESTIMO', quantidade: 10 },
    { tipo: 'INVESTIMENTO', quantidade: 12 },
    { tipo: 'SEGURO', quantidade: 8 },
  ],
  transacoesUltimas24h: 128,
  volumeUltimas24h: 45300.25,
};

const sampleClientes: PaginaResponse<ClienteResponse> = {
  itens: [
    {
      id: 'cli-1',
      nome: 'Ana Beatriz Silva',
      cpfFormatado: '111.222.333-44',
      dataNascimento: '1990-02-15',
      endereco: 'Av. Brasil, 500',
      telefone: '77988887777',
      email: 'ana@bigbank.dev',
      ativo: true,
    },
    {
      id: 'cli-2',
      nome: 'Bruno Costa',
      cpfFormatado: '555.666.777-88',
      dataNascimento: '1988-07-22',
      endereco: 'Rua Central, 12',
      telefone: '77977776666',
      email: 'bruno@bigbank.dev',
      ativo: true,
    },
  ],
  pagina: 0,
  tamanho: 5,
  totalElementos: 42,
  totalPaginas: 9,
  possuiProxima: true,
  possuiAnterior: false,
};

const sampleGestores: PaginaResponse<GestorResponse> = {
  itens: [
    {
      id: 'ges-1',
      matriculaFuncional: 'MAT-001',
      nome: 'Administrador Principal',
      login: 'admin.bigbank',
      ativo: true,
    },
  ],
  pagina: 0,
  tamanho: 5,
  totalElementos: 3,
  totalPaginas: 1,
  possuiProxima: false,
  possuiAnterior: false,
};

function renderPage() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <GestorDashboardPage />
    </QueryClientProvider>,
  );
}

describe('GestorDashboardPage', () => {
  beforeEach(() => {
    mockGetDashboardGestor.mockReset();
    mockListClientes.mockReset();
    mockListGestores.mockReset();
  });

  afterEach(() => {
    cleanup();
  });

  it('renders 4 executive KPIs, type breakdowns and paginated preview tables', async () => {
    mockGetDashboardGestor.mockResolvedValueOnce(sampleDashboard);
    mockListClientes.mockResolvedValueOnce(sampleClientes);
    mockListGestores.mockResolvedValueOnce(sampleGestores);

    renderPage();

    expect(await screen.findByText('42')).toBeInTheDocument();
    expect(screen.getByText(brl(985420.5))).toBeInTheDocument();
    expect(screen.getByText('60')).toBeInTheDocument();
    expect(screen.getByText('128')).toBeInTheDocument();
    expect(screen.getByText(`Volume bruto: ${brl(45300.25)}`)).toBeInTheDocument();

    // Breakdown panels
    expect(screen.getByText('Conta Corrente')).toBeInTheDocument();
    expect(screen.getByText('Conta Poupança')).toBeInTheDocument();
    expect(screen.getByText('Cartão de Crédito')).toBeInTheDocument();
    expect(screen.getByText('Empréstimo')).toBeInTheDocument();
    expect(screen.getByText('Investimento')).toBeInTheDocument();
    expect(screen.getByText('Seguro')).toBeInTheDocument();

    // Preview tables + pagination captions
    expect(await screen.findByText('Exibindo 2 de 42')).toBeInTheDocument();
    expect(screen.getAllByText('Ana Beatriz Silva').length).toBeGreaterThanOrEqual(1);
    expect(screen.getByText('Exibindo 1 de 3')).toBeInTheDocument();
    expect(screen.getAllByText('Administrador Principal').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('admin.bigbank').length).toBeGreaterThanOrEqual(1);
  });

  it('degrades gracefully when listGestores fails without breaking KPIs or clients table, and recovers on retry', async () => {
    const user = userEvent.setup();
    mockGetDashboardGestor.mockResolvedValueOnce(sampleDashboard);
    mockListClientes.mockResolvedValueOnce(sampleClientes);
    mockListGestores
      .mockRejectedValueOnce(
        new ApiError({
          status: 503,
          title: 'Serviço indisponível',
          detail: 'Falha ao consultar gestores ativos.',
        }),
      )
      .mockResolvedValueOnce(sampleGestores);

    renderPage();

    // KPIs and clientes still render cleanly
    expect(await screen.findByText(brl(985420.5))).toBeInTheDocument();
    expect(await screen.findByText('Exibindo 2 de 42')).toBeInTheDocument();

    // Gestores widget shows isolated error alert with retry
    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Falha ao consultar gestores ativos.');

    await user.click(screen.getByRole('button', { name: 'Tentar novamente' }));

    await waitFor(() => {
      expect(screen.getByText('Exibindo 1 de 3')).toBeInTheDocument();
    });
    expect(screen.getAllByText('Administrador Principal').length).toBeGreaterThanOrEqual(1);
    expect(mockListGestores).toHaveBeenCalledTimes(2);
    expect(mockGetDashboardGestor).toHaveBeenCalledTimes(1);
    expect(mockListClientes).toHaveBeenCalledTimes(1);
  });
});
