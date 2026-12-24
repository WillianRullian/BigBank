import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { MemoryRouter } from 'react-router-dom';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/problemDetail';
import type { DashboardClienteResponse, UsuarioAutenticado } from '@/api/types';
import { formatBRL } from '@/lib/format';
import { ClientDashboardPage } from '../ClientDashboardPage';

const brl = (value: number) => formatBRL(value).replace(/\u00a0/g, ' ');

const mockGetDashboardCliente = vi.fn<(id: string) => Promise<DashboardClienteResponse>>();
const mockUsuario: UsuarioAutenticado = {
  id: 'cli-1',
  identificador: 'maria@bigbank.dev',
  nome: 'Maria Clara Teste',
  perfil: 'CLIENTE',
};

vi.mock('@/api/endpoints', () => ({
  getDashboardCliente: (id: string) => mockGetDashboardCliente(id),
}));

vi.mock('@/features/auth/AuthContext', () => ({
  useAuth: () => ({
    usuario: mockUsuario,
  }),
}));

const sampleDashboard: DashboardClienteResponse = {
  cliente: {
    id: 'cli-1',
    nome: 'Maria Clara Teste',
    cpfFormatado: '529.982.247-25',
    dataNascimento: '1995-04-12',
    endereco: 'Rua das Flores, 100',
    telefone: '77999999999',
    email: 'maria@bigbank.dev',
    ativo: true,
  },
  saldoTotalContas: 15250.75,
  quantidadeContasAtivas: 2,
  faturaTotalCartoes: 6800,
  limiteDisponivelTotalCartoes: 1200,
  quantidadeProdutosAtivos: 4,
  contas: [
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
  ],
  produtos: [
    {
      id: 'prod-1',
      clienteId: 'cli-1',
      tipo: 'CARTAO_CREDITO',
      descricao: 'BigBank Platinum',
      ativo: true,
      validadeCartao: '2029-08',
      limiteTotal: 8000,
      faturaAtual: 6800,
      limiteDisponivel: 1200,
      valorPrincipal: null,
      taxaJurosMensalDecimal: null,
      parcelas: null,
      parcelasPagas: null,
      valorParcela: null,
      nomeAtivo: null,
      valorInicial: null,
      taxaRendimentoMensalDecimal: null,
      tipoSeguro: null,
      valorMensal: null,
      cobertura: null,
    },
    {
      id: 'prod-2',
      clienteId: 'cli-1',
      tipo: 'EMPRESTIMO',
      descricao: 'Crédito Pessoal',
      ativo: true,
      validadeCartao: null,
      limiteTotal: null,
      faturaAtual: null,
      limiteDisponivel: null,
      valorPrincipal: 10000,
      taxaJurosMensalDecimal: 0.025,
      parcelas: 24,
      parcelasPagas: 6,
      valorParcela: 559.13,
      nomeAtivo: null,
      valorInicial: null,
      taxaRendimentoMensalDecimal: null,
      tipoSeguro: null,
      valorMensal: null,
      cobertura: null,
    },
    {
      id: 'prod-3',
      clienteId: 'cli-1',
      tipo: 'INVESTIMENTO',
      descricao: 'Renda Fixa',
      ativo: true,
      validadeCartao: null,
      limiteTotal: null,
      faturaAtual: null,
      limiteDisponivel: null,
      valorPrincipal: null,
      taxaJurosMensalDecimal: null,
      parcelas: null,
      parcelasPagas: null,
      valorParcela: null,
      nomeAtivo: 'Tesouro Selic 2029',
      valorInicial: 3500,
      taxaRendimentoMensalDecimal: 0.0085,
      tipoSeguro: null,
      valorMensal: null,
      cobertura: null,
    },
    {
      id: 'prod-4',
      clienteId: 'cli-1',
      tipo: 'SEGURO',
      descricao: 'Proteção Completa',
      ativo: true,
      validadeCartao: null,
      limiteTotal: null,
      faturaAtual: null,
      limiteDisponivel: null,
      valorPrincipal: null,
      taxaJurosMensalDecimal: null,
      parcelas: null,
      parcelasPagas: null,
      valorParcela: null,
      nomeAtivo: null,
      valorInicial: null,
      taxaRendimentoMensalDecimal: null,
      tipoSeguro: 'Seguro Vida',
      valorMensal: 49.9,
      cobertura: 150000,
    },
  ],
  ultimasTransacoes: [
    {
      id: 'tx-1',
      numeroConta: 100012,
      tipo: 'DEPOSITO',
      valor: 3000,
      saldoAnterior: 7250.75,
      saldoPosterior: 10250.75,
      descricao: 'Salário mensal',
      referenciaTransferenciaId: null,
      ocorridaEm: '2026-12-20T12:00:00Z',
    },
    {
      id: 'tx-2',
      numeroConta: 100012,
      tipo: 'SAQUE',
      valor: 200,
      saldoAnterior: 7450.75,
      saldoPosterior: 7250.75,
      descricao: 'Saque caixa eletrônico',
      referenciaTransferenciaId: null,
      ocorridaEm: '2026-12-19T15:30:00Z',
    },
    {
      id: 'tx-3',
      numeroConta: 100012,
      tipo: 'TRANSFERENCIA_ENVIADA',
      valor: 500,
      saldoAnterior: 7950.75,
      saldoPosterior: 7450.75,
      descricao: 'Envio para poupança',
      referenciaTransferenciaId: 'ref-1',
      ocorridaEm: '2026-12-18T11:20:00Z',
    },
    {
      id: 'tx-4',
      numeroConta: 100020,
      tipo: 'TRANSFERENCIA_RECEBIDA',
      valor: 500,
      saldoAnterior: 4500,
      saldoPosterior: 5000,
      descricao: 'Recebido de conta corrente',
      referenciaTransferenciaId: 'ref-1',
      ocorridaEm: '2026-12-18T11:20:00Z',
    },
    {
      id: 'tx-5',
      numeroConta: 100012,
      tipo: 'PAGAMENTO_FATURA',
      valor: 1200,
      saldoAnterior: 9150.75,
      saldoPosterior: 7950.75,
      descricao: 'Pagamento parcial fatura',
      referenciaTransferenciaId: null,
      ocorridaEm: '2026-12-15T09:10:00Z',
    },
  ],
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
      <MemoryRouter>
        <ClientDashboardPage />
      </MemoryRouter>
    </QueryClientProvider>,
  );
}

describe('ClientDashboardPage', () => {
  beforeEach(() => {
    window.sessionStorage.clear();
    mockGetDashboardCliente.mockReset();
  });

  afterEach(() => {
    cleanup();
  });

  it('renders loading skeleton while fetching dashboard data', () => {
    mockGetDashboardCliente.mockReturnValue(new Promise(() => undefined));

    renderPage();

    expect(screen.getByRole('status')).toHaveTextContent('Carregando painel do cliente...');
  });

  it('renders greeting, hero balance, accounts, products and 5 recent transactions', async () => {
    mockGetDashboardCliente.mockResolvedValueOnce(sampleDashboard);

    renderPage();

    expect(await screen.findByRole('heading', { name: 'Olá, Maria' })).toBeInTheDocument();
    expect(screen.getByText('CPF 529.982.247-25')).toBeInTheDocument();
    expect(screen.getByText(brl(15250.75))).toBeInTheDocument();

    // Accounts
    expect(screen.getByText('Conta Corrente')).toBeInTheDocument();
    expect(screen.getByText('Conta Poupança')).toBeInTheDocument();
    expect(screen.getByText('Nº 10001-2')).toBeInTheDocument();
    expect(screen.getByText('Dia 10')).toBeInTheDocument();

    // Products + accessible progressbars
    expect(screen.getByText('Cartão de Crédito')).toBeInTheDocument();
    expect(screen.getByText('08/2029')).toBeInTheDocument();
    const cardProgress = screen.getByRole('progressbar', {
      name: 'Utilização do limite do cartão',
    });
    expect(cardProgress).toHaveAttribute('aria-valuenow', '85');

    const loanProgress = screen.getByRole('progressbar', {
      name: 'Progresso de pagamento do empréstimo',
    });
    expect(loanProgress).toHaveAttribute('aria-valuenow', '25');
    expect(screen.getByText('6/24')).toBeInTheDocument();
    expect(screen.getByText('Tesouro Selic 2029')).toBeInTheDocument();
    expect(screen.getByText('Seguro Vida')).toBeInTheDocument();

    // Transactions
    expect(screen.getAllByText('Salário mensal').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText('Pagamento parcial fatura').length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText(`+ ${brl(3000)}`).length).toBeGreaterThanOrEqual(1);
    expect(screen.getAllByText(`- ${brl(1200)}`).length).toBeGreaterThanOrEqual(1);
  });

  it('toggles privacy mask and persists preference in sessionStorage', async () => {
    const user = userEvent.setup();
    mockGetDashboardCliente.mockResolvedValueOnce(sampleDashboard);

    renderPage();

    expect(await screen.findByText(brl(15250.75))).toBeInTheDocument();

    const toggleButton = screen.getByRole('button', { name: 'Ocultar saldos' });
    await user.click(toggleButton);

    expect(window.sessionStorage.getItem('bb_hide_balances')).toBe('true');
    expect(screen.queryByText(brl(15250.75))).not.toBeInTheDocument();
    expect(screen.getAllByText('R$ •••••').length).toBeGreaterThan(5);

    const showButton = screen.getByRole('button', { name: 'Mostrar saldos' });
    await user.click(showButton);

    expect(window.sessionStorage.getItem('bb_hide_balances')).toBe('false');
    expect(screen.getByText(brl(15250.75))).toBeInTheDocument();
  });

  it('renders empty states with simulator CTA when client has no accounts, products or transactions', async () => {
    mockGetDashboardCliente.mockResolvedValueOnce({
      ...sampleDashboard,
      saldoTotalContas: 0,
      quantidadeContasAtivas: 0,
      faturaTotalCartoes: 0,
      limiteDisponivelTotalCartoes: 0,
      quantidadeProdutosAtivos: 0,
      contas: [],
      produtos: [],
      ultimasTransacoes: [],
    });

    renderPage();

    expect(await screen.findByText('Nenhuma conta cadastrada')).toBeInTheDocument();
    expect(screen.getByText('Nenhum produto ativo')).toBeInTheDocument();
    expect(screen.getByText('Sem movimentações recentes')).toBeInTheDocument();
    expect(screen.getByRole('link', { name: 'Simular empréstimo' })).toHaveAttribute(
      'href',
      '/simulador',
    );
  });

  it('shows AlertBanner on error and recovers on retry', async () => {
    const user = userEvent.setup();
    mockGetDashboardCliente
      .mockRejectedValueOnce(
        new ApiError({
          status: 500,
          title: 'Erro no servidor',
          detail: 'Falha temporária ao carregar dados.',
        }),
      )
      .mockResolvedValueOnce(sampleDashboard);

    renderPage();

    expect(await screen.findByRole('alert')).toHaveTextContent(
      'Falha temporária ao carregar dados.',
    );

    await user.click(screen.getByRole('button', { name: 'Tentar novamente' }));

    await waitFor(() => {
      expect(screen.getByRole('heading', { name: 'Olá, Maria' })).toBeInTheDocument();
    });
    expect(mockGetDashboardCliente).toHaveBeenCalledTimes(2);
  });
});
