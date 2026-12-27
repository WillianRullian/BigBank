import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, fireEvent, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/problemDetail';
import type {
  ContaResponse,
  ExtratoQueryParams,
  PaginaResponse,
  TipoTransacao,
  TransacaoResponse,
  UsuarioAutenticado,
} from '@/api/types';
import { ClientStatementPage } from '../ClientStatementPage';

const mockListContasByCliente = vi.fn<
  (clienteId: string, options?: { signal?: AbortSignal }) => Promise<ContaResponse[]>
>();
const mockGetExtrato = vi.fn<
  (
    numeroConta: number,
    params?: ExtratoQueryParams,
    options?: { signal?: AbortSignal },
  ) => Promise<PaginaResponse<TransacaoResponse>>
>();

const mockUsuario: UsuarioAutenticado = {
  id: 'cli-1',
  identificador: 'maria@bigbank.dev',
  nome: 'Maria Clara Teste',
  perfil: 'CLIENTE',
};

vi.mock('@/api/endpoints', () => ({
  listContasByCliente: (clienteId: string, options?: { signal?: AbortSignal }) =>
    mockListContasByCliente(clienteId, options),
  getExtrato: (
    numeroConta: number,
    params?: ExtratoQueryParams,
    options?: { signal?: AbortSignal },
  ) => mockGetExtrato(numeroConta, params, options),
}));

vi.mock('@/features/auth/AuthContext', () => ({
  useAuth: () => ({
    usuario: mockUsuario,
  }),
}));

const sampleContas: ContaResponse[] = [
  {
    id: 'cta-1',
    numeroConta: 100012,
    clienteId: 'cli-1',
    tipo: 'CONTA_CORRENTE',
    saldo: 10250.75,
    saldoDisponivelParaSaque: 12750.75,
    limiteChequeEspecial: 2500,
    taxaManutencaoMensal: 29.9,
    taxaRendimentoMensalDecimal: null,
    diaRendimento: null,
    dataUltimoRendimento: null,
    ativa: true,
    criadaEm: '2025-01-10T10:00:00Z',
  },
  {
    id: 'cta-2',
    numeroConta: 100020,
    clienteId: 'cli-1',
    tipo: 'CONTA_POUPANCA',
    saldo: 5000,
    saldoDisponivelParaSaque: 5000,
    limiteChequeEspecial: null,
    taxaManutencaoMensal: null,
    taxaRendimentoMensalDecimal: 0.005,
    diaRendimento: 10,
    dataUltimoRendimento: '2026-12-10',
    ativa: true,
    criadaEm: '2025-01-10T10:05:00Z',
  },
];

const samplePage0: PaginaResponse<TransacaoResponse> = {
  itens: [
    {
      id: 'tx-1',
      numeroConta: 100012,
      tipo: 'DEPOSITO',
      valor: 1500,
      saldoAnterior: 8750.75,
      saldoPosterior: 10250.75,
      descricao: 'Depósito salário',
      referenciaTransferenciaId: null,
      ocorridaEm: '2026-12-20T14:30:00Z',
    },
    {
      id: 'tx-2',
      numeroConta: 100012,
      tipo: 'TRANSFERENCIA_ENVIADA',
      valor: 250,
      saldoAnterior: 9000.75,
      saldoPosterior: 8750.75,
      descricao: 'Aluguel dezembro',
      referenciaTransferenciaId: 'a1b2c3d4-e5f6-7890-abcd-ef1234567890',
      ocorridaEm: '2026-12-19T09:15:00Z',
    },
  ],
  pagina: 0,
  tamanho: 10,
  totalElementos: 12,
  totalPaginas: 2,
  possuiProxima: true,
  possuiAnterior: false,
};

const samplePage1: PaginaResponse<TransacaoResponse> = {
  itens: [
    {
      id: 'tx-3',
      numeroConta: 100012,
      tipo: 'TAXA_MANUTENCAO',
      valor: 29.9,
      saldoAnterior: 9030.65,
      saldoPosterior: 9000.75,
      descricao: 'Pacote mensal',
      referenciaTransferenciaId: null,
      ocorridaEm: '2026-12-01T08:00:00Z',
    },
  ],
  pagina: 1,
  tamanho: 10,
  totalElementos: 12,
  totalPaginas: 2,
  possuiProxima: false,
  possuiAnterior: true,
};

function renderStatementPage(initialEntry = '/app/extrato') {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <MemoryRouter initialEntries={[initialEntry]}>
        <Routes>
          <Route path="/app/extrato" element={<ClientStatementPage />} />
          <Route path="/app/contas" element={<div>Página de Contas</div>} />
        </Routes>
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('ClientStatementPage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockListContasByCliente.mockResolvedValue(sampleContas);
    mockGetExtrato.mockResolvedValue(samplePage0);
  });

  afterEach(() => {
    cleanup();
  });

  it('defaults to the ?conta= query param when owned and switches accounts cleanly', async () => {
    const user = userEvent.setup();
    renderStatementPage('/app/extrato?conta=100020');

    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenCalledWith(
        100020,
        expect.objectContaining({ page: 0, size: 10 }),
        expect.objectContaining({ signal: expect.any(AbortSignal) }),
      );
    });

    const select = screen.getByLabelText('Conta') as HTMLSelectElement;
    expect(select.value).toBe('100020');

    await user.selectOptions(select, '100012');

    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenLastCalledWith(
        100012,
        expect.objectContaining({ page: 0, size: 10 }),
        expect.objectContaining({ signal: expect.any(AbortSignal) }),
      );
    });

    // Correlation pill shows first 8 chars with full UUID title.
    const refPills = screen.getAllByTitle('a1b2c3d4-e5f6-7890-abcd-ef1234567890');
    expect(refPills.length).toBeGreaterThan(0);
    expect(refPills[0]!.textContent).toContain('a1b2c3d4');
  });

  it('paginates forward and backward and resets page to 0 when toggling a TipoTransacao chip', async () => {
    const user = userEvent.setup();
    mockGetExtrato.mockImplementation(async (_numeroConta, params) => {
      if (params?.page === 1) {
        return samplePage1;
      }
      return samplePage0;
    });

    renderStatementPage('/app/extrato');

    expect(await screen.findByText('Página 1 de 2 · 12 lançamento(s)')).toBeInTheDocument();

    const prevBtn = screen.getByRole('button', { name: 'Anterior' });
    const nextBtn = screen.getByRole('button', { name: 'Próxima' });
    expect(prevBtn).toBeDisabled();
    expect(nextBtn).toBeEnabled();

    await user.click(nextBtn);

    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenLastCalledWith(
        100012,
        expect.objectContaining({ page: 1, size: 10 }),
        expect.any(Object),
      );
    });
    expect(await screen.findByText('Página 2 de 2 · 12 lançamento(s)')).toBeInTheDocument();

    await user.click(screen.getByRole('button', { name: 'Anterior' }));
    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenLastCalledWith(
        100012,
        expect.objectContaining({ page: 0, size: 10 }),
        expect.any(Object),
      );
    });

    // Move to page 1 again, then toggle type chip -> must reset page to 0 and include tipo.
    await user.click(screen.getByRole('button', { name: 'Próxima' }));
    await screen.findByText('Página 2 de 2 · 12 lançamento(s)');

    const chipGroup = screen.getByRole('group', { name: 'Filtrar por tipo de movimentação' });
    const depositoChip = within(chipGroup).getByRole('button', { name: 'Depósito' });
    expect(depositoChip).toHaveAttribute('aria-pressed', 'false');

    await user.click(depositoChip);
    expect(depositoChip).toHaveAttribute('aria-pressed', 'true');

    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenLastCalledWith(
        100012,
        expect.objectContaining({ tipo: 'DEPOSITO', page: 0, size: 10 }),
        expect.any(Object),
      );
    });

    // Clicking active chip again clears tipo filter.
    await user.click(depositoChip);
    expect(depositoChip).toHaveAttribute('aria-pressed', 'false');
    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenLastCalledWith(
        100012,
        expect.objectContaining({ tipo: undefined, page: 0, size: 10 }),
        expect.any(Object),
      );
    });
  });

  it('shows validation alert and pauses statement query when inicio > fim', async () => {
    renderStatementPage('/app/extrato');

    await screen.findByText('Página 1 de 2 · 12 lançamento(s)');
    const callsBeforeInvalidRange = mockGetExtrato.mock.calls.length;

    const inicioInput = screen.getByLabelText('Data inicial');
    const fimInput = screen.getByLabelText('Data final');

    fireEvent.change(inicioInput, { target: { value: '2026-12-25' } });
    fireEvent.change(fimInput, { target: { value: '2026-12-10' } });

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Período inválido');
    expect(alert).toHaveTextContent('A data inicial não pode ser posterior à data final.');

    // No call with inverted dates should ever be issued.
    const callsAfterInvalidRange = mockGetExtrato.mock.calls.slice(callsBeforeInvalidRange);
    for (const [, params] of callsAfterInvalidRange) {
      if (params?.inicio && params?.fim) {
        expect(Date.parse(params.inicio)).toBeLessThanOrEqual(Date.parse(params.fim));
      }
    }
  });

  it('renders empty state with Limpar filtros CTA and resets active filters', async () => {
    const user = userEvent.setup();
    mockGetExtrato.mockImplementation(async (_numeroConta, params) => {
      if (params?.tipo === 'RENDIMENTO') {
        return {
          itens: [],
          pagina: 0,
          tamanho: 10,
          totalElementos: 0,
          totalPaginas: 0,
          possuiProxima: false,
          possuiAnterior: false,
        };
      }
      return samplePage0;
    });

    renderStatementPage('/app/extrato');
    await screen.findByText('Página 1 de 2 · 12 lançamento(s)');

    const chipGroup = screen.getByRole('group', { name: 'Filtrar por tipo de movimentação' });
    await user.click(within(chipGroup).getByRole('button', { name: 'Rendimento' }));

    expect(
      await screen.findByText('Nenhum lançamento encontrado com esses filtros'),
    ).toBeInTheDocument();

    const clearButtons = screen.getAllByRole('button', { name: 'Limpar filtros' });
    await user.click(clearButtons[clearButtons.length - 1]!);

    await waitFor(() => {
      expect(mockGetExtrato).toHaveBeenLastCalledWith(
        100012,
        expect.objectContaining({
          inicio: undefined,
          fim: undefined,
          tipo: undefined,
          page: 0,
          size: 10,
        }),
        expect.any(Object),
      );
    });
    expect(await screen.findByText('Página 1 de 2 · 12 lançamento(s)')).toBeInTheDocument();
  });

  it('renders RFC 9457 error banner and recovers on retry', async () => {
    const user = userEvent.setup();
    mockGetExtrato
      .mockRejectedValueOnce(
        new ApiError({
          status: 500,
          title: 'Falha temporária no extrato',
          detail: 'Serviço de histórico indisponível.',
        }),
      )
      .mockResolvedValueOnce(samplePage0);

    renderStatementPage('/app/extrato');

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Falha temporária no extrato');
    expect(alert).toHaveTextContent('Serviço de histórico indisponível.');

    await user.click(screen.getByRole('button', { name: 'Tentar novamente' }));

    expect(await screen.findByText('Página 1 de 2 · 12 lançamento(s)')).toBeInTheDocument();
    expect(mockGetExtrato).toHaveBeenCalledTimes(2);
  });

  it('handles unknown TipoTransacao values safely without crashing', async () => {
    mockGetExtrato.mockResolvedValueOnce({
      itens: [
        {
          id: 'tx-unknown',
          numeroConta: 100012,
          tipo: 'ESTORNO_ESPECIAL' as TipoTransacao,
          valor: 42.5,
          saldoAnterior: 100,
          saldoPosterior: 142.5,
          descricao: 'Ajuste operacional',
          referenciaTransferenciaId: null,
          ocorridaEm: '2026-12-22T12:00:00Z',
        },
      ],
      pagina: 0,
      tamanho: 10,
      totalElementos: 1,
      totalPaginas: 1,
      possuiProxima: false,
      possuiAnterior: false,
    });

    renderStatementPage('/app/extrato');

    const badges = await screen.findAllByText('ESTORNO_ESPECIAL');
    expect(badges.length).toBeGreaterThan(0);

    const amountCells = screen.getAllByText((content) => content.replace(/\u00a0/g, ' ').trim() === 'R$ 42,50');
    expect(amountCells.length).toBeGreaterThan(0);
    for (const el of amountCells) {
      expect(el.textContent).not.toMatch(/^[+-]/);
      expect(el.className).toContain('text-[var(--bb-fg-primary)]');
    }
  });
});
