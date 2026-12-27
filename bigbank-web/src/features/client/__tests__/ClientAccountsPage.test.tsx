import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen, waitFor, within } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter, Route, Routes } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/problemDetail';
import type {
  ContaResponse,
  TitularResumoResponse,
  TransferenciaResponse,
  UsuarioAutenticado,
  ValorOperacaoRequest,
} from '@/api/types';
import { ToastProvider, parseBrlInput } from '@/components/ui';
import { formatBRL } from '@/lib/format';
import { ClientAccountsPage } from '../ClientAccountsPage';

const brl = (value: number) => formatBRL(value).replace(/\u00a0/g, ' ');

const mockListContasByCliente = vi.fn<
  (clienteId: string, options?: { signal?: AbortSignal }) => Promise<ContaResponse[]>
>();
const mockDepositar = vi.fn<
  (numeroConta: number, payload: ValorOperacaoRequest) => Promise<ContaResponse>
>();
const mockSacar = vi.fn<
  (numeroConta: number, payload: ValorOperacaoRequest) => Promise<ContaResponse>
>();
const mockTransferir = vi.fn<
  (payload: {
    contaOrigem: number;
    contaDestino: number;
    valor: number;
    descricao: string;
  }) => Promise<TransferenciaResponse>
>();
const mockGetTitularResumo = vi.fn<
  (numeroConta: number, options?: { signal?: AbortSignal }) => Promise<TitularResumoResponse>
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
  depositar: (numeroConta: number, payload: ValorOperacaoRequest) =>
    mockDepositar(numeroConta, payload),
  sacar: (numeroConta: number, payload: ValorOperacaoRequest) =>
    mockSacar(numeroConta, payload),
  transferir: (payload: {
    contaOrigem: number;
    contaDestino: number;
    valor: number;
    descricao: string;
  }) => mockTransferir(payload),
  getTitularResumo: (numeroConta: number, options?: { signal?: AbortSignal }) =>
    mockGetTitularResumo(numeroConta, options),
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

function renderAccountsPage(initialEntry = '/app/contas') {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });
  const invalidateSpy = vi.spyOn(queryClient, 'invalidateQueries');

  const result = render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <MemoryRouter initialEntries={[initialEntry]}>
          <Routes>
            <Route path="/app/contas" element={<ClientAccountsPage />} />
          </Routes>
        </MemoryRouter>
      </ToastProvider>
    </QueryClientProvider>,
  );

  return { ...result, queryClient, invalidateSpy };
}

describe('parseBrlInput', () => {
  it('parses valid BRL and decimal strings accurately', () => {
    expect(parseBrlInput('1500')).toBe(1500);
    expect(parseBrlInput('1500,50')).toBe(1500.5);
    expect(parseBrlInput('1.500,50')).toBe(1500.5);
    expect(parseBrlInput('1500.50')).toBe(1500.5);
    expect(parseBrlInput('1,500.50')).toBe(1500.5);
    expect(parseBrlInput('0,40')).toBe(0.4);
    expect(parseBrlInput('R$ 250,00')).toBe(250);
    expect(parseBrlInput('  r$  1.234,56  ')).toBe(1234.56);
  });

  it('rejects invalid, negative, malformed and >2 decimal strings', () => {
    expect(parseBrlInput('')).toBeNull();
    expect(parseBrlInput('   ')).toBeNull();
    expect(parseBrlInput('-10')).toBeNull();
    expect(parseBrlInput('-10,50')).toBeNull();
    expect(parseBrlInput('abc')).toBeNull();
    expect(parseBrlInput('12,345')).toBeNull();
    expect(parseBrlInput('12.345')).toBeNull();
    expect(parseBrlInput('1,2,3')).toBeNull();
    expect(parseBrlInput('1.2.3')).toBeNull();
    expect(parseBrlInput('12,')).toBeNull();
    expect(parseBrlInput('12.')).toBeNull();
    expect(parseBrlInput('1.5,00')).toBeNull();
    expect(parseBrlInput('Infinity')).toBeNull();
    expect(parseBrlInput('NaN')).toBeNull();
    expect(parseBrlInput('9'.repeat(307))).toBeNull();
    expect(parseBrlInput('90071992547409.92')).toBeNull();
    expect(parseBrlInput('90071992547409,92')).toBeNull();
    expect(parseBrlInput('90071992547409,91')).toBe(90071992547409.91);
  });
});

describe('ClientAccountsPage', () => {
  beforeEach(() => {
    mockListContasByCliente.mockReset();
    mockDepositar.mockReset();
    mockSacar.mockReset();
    mockTransferir.mockReset();
    mockGetTitularResumo.mockReset();
  });

  afterEach(() => {
    cleanup();
  });

  it('renders checking and savings accounts with BRL values and action buttons', async () => {
    mockListContasByCliente.mockResolvedValueOnce(sampleContas);

    renderAccountsPage();

    expect(await screen.findByRole('heading', { name: 'Minhas Contas' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Conta Corrente' })).toBeInTheDocument();
    expect(screen.getByRole('heading', { name: 'Conta Poupança' })).toBeInTheDocument();

    expect(screen.getByText('Nº 10001-2')).toBeInTheDocument();
    expect(screen.getByText('Nº 10002-0')).toBeInTheDocument();
    expect(screen.getByText(brl(10250.75))).toBeInTheDocument();
    expect(screen.getByText(brl(12750.75))).toBeInTheDocument();
    expect(screen.getByText(brl(2500))).toBeInTheDocument();
    expect(screen.getByText(brl(29.9))).toBeInTheDocument();
    expect(screen.getByText(brl(5000))).toBeInTheDocument();
    expect(screen.getByText('Dia 10')).toBeInTheDocument();

    const extratoLinks = screen.getAllByRole('link', { name: 'Ver extrato' });
    expect(extratoLinks).toHaveLength(2);
    expect(extratoLinks[0]).toHaveAttribute('href', '/app/extrato?conta=100012');
    expect(extratoLinks[1]).toHaveAttribute('href', '/app/extrato?conta=100020');
  });

  it('completes deposit happy path, invalidates queries and shows success toast', async () => {
    const user = userEvent.setup();
    mockListContasByCliente.mockResolvedValue(sampleContas);
    mockDepositar.mockResolvedValueOnce({
      ...sampleContas[0],
      saldo: 10500.75,
      saldoDisponivelParaSaque: 13000.75,
    });

    const { invalidateSpy } = renderAccountsPage();

    await screen.findByRole('heading', { name: 'Conta Corrente' });

    const header = screen.getByRole('banner');
    await user.click(within(header).getByRole('button', { name: 'Depositar' }));

    const dialog = await screen.findByRole('dialog', { name: 'Depositar' });
    const amountInput = within(dialog).getByLabelText('Valor do depósito');
    await user.type(amountInput, 'R$ 250,00');

    await user.click(within(dialog).getByRole('button', { name: 'Confirmar depósito' }));

    await waitFor(() => {
      expect(mockDepositar).toHaveBeenCalledWith(100012, { valor: 250 });
    });

    expect(await screen.findByText('Depósito realizado')).toBeInTheDocument();
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument();

    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['contas', 'cliente', 'cli-1'] });
    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['dashboard', 'cliente', 'cli-1'] });
    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['extrato', 'cli-1'] });
  });

  it('renders inline AlertBanner on withdraw 422 error without closing drawer', async () => {
    const user = userEvent.setup();
    mockListContasByCliente.mockResolvedValueOnce(sampleContas);
    mockSacar.mockRejectedValueOnce(
      new ApiError({
        status: 422,
        title: 'Saldo insuficiente',
        detail: 'Saldo insuficiente para saque considerando a tarifa de 0,2%.',
        type: 'SaldoInsuficienteException',
      }),
    );

    renderAccountsPage();

    await screen.findByRole('heading', { name: 'Conta Corrente' });

    const header = screen.getByRole('banner');
    await user.click(within(header).getByRole('button', { name: 'Sacar' }));

    const dialog = await screen.findByRole('dialog', { name: 'Sacar' });
    expect(
      within(dialog).getByText('Saques em conta corrente possuem tarifa de 0,2%.'),
    ).toBeInTheDocument();

    const amountInput = within(dialog).getByLabelText('Valor do saque');
    await user.type(amountInput, '99999,00');
    await user.click(within(dialog).getByRole('button', { name: 'Confirmar saque' }));

    const alert = await within(dialog).findByRole('alert');
    expect(alert).toHaveTextContent('Saldo insuficiente para saque considerando a tarifa de 0,2%.');
    expect(mockSacar).toHaveBeenCalledWith(100012, { valor: 99999 });
    expect(screen.getByRole('dialog', { name: 'Sacar' })).toBeInTheDocument();
  });

  it('verifies transfer recipient, submits atomic transfer, displays receipt ID and invalidates queries', async () => {
    const user = userEvent.setup();
    mockListContasByCliente.mockResolvedValue(sampleContas);
    mockGetTitularResumo.mockResolvedValueOnce({
      numeroConta: 200045,
      tipo: 'CONTA_CORRENTE',
      ativa: true,
      nomeTitular: 'Carlos Eduardo Silva',
      cpfMascarado: '***.982.247-**',
    });
    mockTransferir.mockResolvedValueOnce({
      transferenciaId: 'trf-98765432-abcd-ef01',
      contaOrigem: 100012,
      contaDestino: 200045,
      valor: 350.5,
    });

    const { invalidateSpy } = renderAccountsPage();

    await screen.findByRole('heading', { name: 'Conta Corrente' });

    const header = screen.getByRole('banner');
    await user.click(within(header).getByRole('button', { name: 'Transferir' }));

    const dialog = await screen.findByRole('dialog', { name: 'Transferência Atômica' });
    await user.type(within(dialog).getByLabelText('Número da conta de destino'), '200045');
    await user.click(within(dialog).getByRole('button', { name: 'Verificar' }));

    expect(await within(dialog).findByText('Carlos Eduardo Silva')).toBeInTheDocument();
    expect(within(dialog).getByText('CPF ***.982.247-**')).toBeInTheDocument();
    expect(mockGetTitularResumo).toHaveBeenCalledWith(
      200045,
      expect.objectContaining({ signal: expect.any(AbortSignal) }),
    );

    await user.type(within(dialog).getByLabelText('Valor da transferência'), '350,50');
    await user.type(within(dialog).getByLabelText(/Descrição/i), 'Pagamento aluguel');
    await user.click(within(dialog).getByRole('button', { name: 'Confirmar transferência' }));

    await waitFor(() => {
      expect(mockTransferir).toHaveBeenCalledWith({
        contaOrigem: 100012,
        contaDestino: 200045,
        valor: 350.5,
        descricao: 'Pagamento aluguel',
      });
    });

    expect(
      await screen.findByRole('dialog', { name: 'Comprovante de Transferência' }),
    ).toBeInTheDocument();
    expect(screen.getByText('trf-98765432-abcd-ef01')).toBeInTheDocument();
    expect(screen.getByText('Carlos Eduardo Silva')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Copiar ID' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Nova transferência' })).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Concluir' })).toBeInTheDocument();

    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['contas', 'cliente', 'cli-1'] });
    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['dashboard', 'cliente', 'cli-1'] });
    expect(invalidateSpy).toHaveBeenCalledWith({ queryKey: ['extrato', 'cli-1'] });
  });
});
