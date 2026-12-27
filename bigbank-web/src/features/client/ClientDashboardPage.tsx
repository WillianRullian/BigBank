import { useQuery } from '@tanstack/react-query';
import {
  ArrowDownLeft,
  ArrowLeftRight,
  ArrowUpRight,
  Calculator,
  CreditCard,
  Eye,
  EyeOff,
  FileText,
  Landmark,
  PiggyBank,
  RefreshCw,
  ShieldCheck,
  TrendingUp,
  Wallet,
} from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { getDashboardCliente } from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type {
  ContaResponse,
  DashboardClienteResponse,
  ProdutoResponse,
  TipoTransacao,
  TransacaoResponse,
} from '@/api/types';
import { AlertBanner, Button, EmptyState, Skeleton, StatusBadge } from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';
import {
  formatAccountNumber,
  formatBRL,
  formatDate,
  formatDateTime,
  formatPercent,
  formatYearMonth,
} from '@/lib/format';

const HIDE_BALANCES_STORAGE_KEY = 'bb_hide_balances';
const MASKED_BRL = 'R$ •••••';
const MAX_RECENT_TRANSACTIONS = 5;

const TRANSACAO_META: Record<TipoTransacao, { label: string; isCredit: boolean }> = {
  DEPOSITO: { label: 'Depósito', isCredit: true },
  TRANSFERENCIA_RECEBIDA: { label: 'Transferência recebida', isCredit: true },
  RENDIMENTO: { label: 'Rendimento', isCredit: true },
  SAQUE: { label: 'Saque', isCredit: false },
  TAXA_SAQUE: { label: 'Tarifa de saque', isCredit: false },
  TAXA_MANUTENCAO: { label: 'Tarifa de manutenção', isCredit: false },
  TRANSFERENCIA_ENVIADA: { label: 'Transferência enviada', isCredit: false },
  PAGAMENTO_FATURA: { label: 'Pagamento de fatura', isCredit: false },
};

function getTransacaoMeta(tipo: TipoTransacao | string): { label: string; isCredit: boolean } {
  return TRANSACAO_META[tipo as TipoTransacao] ?? { label: String(tipo), isCredit: false };
}

function readHideBalances(): boolean {
  if (typeof window === 'undefined') {
    return false;
  }
  try {
    return window.sessionStorage.getItem(HIDE_BALANCES_STORAGE_KEY) === 'true';
  } catch {
    return false;
  }
}

function writeHideBalances(value: boolean): void {
  if (typeof window === 'undefined') {
    return;
  }
  try {
    window.sessionStorage.setItem(HIDE_BALANCES_STORAGE_KEY, String(value));
  } catch {
    // Ignore storage access restrictions.
  }
}

function getFirstName(fullName: string): string {
  const trimmed = fullName.trim();
  if (!trimmed) {
    return 'Cliente';
  }
  return trimmed.split(/\s+/)[0] ?? trimmed;
}

function getErrorCopy(error: unknown): { title: string; detail: string } {
  if (error instanceof ApiError) {
    return { title: error.title, detail: error.detail };
  }
  return {
    title: 'Não foi possível carregar o painel',
    detail: 'Ocorreu um erro inesperado ao consultar seus dados. Tente novamente.',
  };
}

function clampPercent(numerator: number, denominator: number): number {
  if (!Number.isFinite(numerator) || !Number.isFinite(denominator) || denominator <= 0) {
    return 0;
  }
  return Math.min(100, Math.max(0, (numerator / denominator) * 100));
}

function ClientDashboardSkeleton() {
  return (
    <div className="space-y-6" aria-busy="true">
      <span className="sr-only" role="status">
        Carregando painel do cliente...
      </span>

      <div className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)]">
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="space-y-2">
            <Skeleton className="h-8 w-52" />
            <Skeleton className="h-4 w-40" />
          </div>
          <div className="flex items-center gap-2">
            <Skeleton className="h-11 w-11" rounded="md" />
            <Skeleton className="h-11 w-28" rounded="md" />
          </div>
        </div>
        <div className="mt-6 space-y-2 border-t border-[var(--bb-border)] pt-5">
          <Skeleton className="h-4 w-48" />
          <Skeleton className="h-10 w-64" />
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        {Array.from({ length: 4 }).map((_, index) => (
          <div
            key={index}
            className="space-y-2 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]"
          >
            <Skeleton className="h-3.5 w-24" />
            <Skeleton className="h-7 w-28" />
          </div>
        ))}
      </div>

      <div className="space-y-3">
        <Skeleton className="h-6 w-36" />
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {Array.from({ length: 2 }).map((_, index) => (
            <div
              key={index}
              className="space-y-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]"
            >
              <div className="flex items-center justify-between">
                <Skeleton className="h-5 w-40" />
                <Skeleton className="h-5 w-16" rounded="full" />
              </div>
              <div className="grid grid-cols-2 gap-4 border-t border-[var(--bb-border)] pt-4">
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="space-y-3">
        <Skeleton className="h-6 w-36" />
        <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
          {Array.from({ length: 2 }).map((_, index) => (
            <div
              key={index}
              className="space-y-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]"
            >
              <div className="flex items-center justify-between">
                <Skeleton className="h-5 w-44" />
                <Skeleton className="h-5 w-16" rounded="full" />
              </div>
              <Skeleton className="h-2 w-full" rounded="full" />
              <div className="grid grid-cols-2 gap-4">
                <Skeleton className="h-10 w-full" />
                <Skeleton className="h-10 w-full" />
              </div>
            </div>
          ))}
        </div>
      </div>

      <div className="space-y-3">
        <Skeleton className="h-6 w-48" />
        <div className="space-y-3 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]">
          {Array.from({ length: 5 }).map((_, index) => (
            <Skeleton key={index} className="h-10 w-full" />
          ))}
        </div>
      </div>
    </div>
  );
}

interface MetricItemProps {
  label: string;
  value: string;
  mono?: boolean;
  tone?: 'default' | 'success' | 'danger';
}

function MetricItem({ label, value, mono = false, tone = 'default' }: MetricItemProps) {
  const valueTone =
    tone === 'success'
      ? 'text-[var(--bb-success)]'
      : tone === 'danger'
        ? 'text-[var(--bb-danger)]'
        : 'text-[var(--bb-fg-primary)]';

  return (
    <div className="min-w-0 space-y-0.5">
      <dt className="text-xs font-medium text-[var(--bb-fg-muted)]">{label}</dt>
      <dd
        className={[
          'truncate text-sm font-semibold tabular-nums',
          mono ? 'font-mono' : '',
          valueTone,
        ]
          .filter(Boolean)
          .join(' ')}
      >
        {value}
      </dd>
    </div>
  );
}

function AccountCard({
  conta,
  formatMoney,
}: {
  conta: ContaResponse;
  formatMoney: (value: number) => string;
}) {
  const isCorrente = conta.tipo === 'CONTA_CORRENTE';
  const Icon = isCorrente ? Landmark : PiggyBank;
  const label = isCorrente ? 'Conta Corrente' : 'Conta Poupança';

  return (
    <article className="flex flex-col gap-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]">
      <div className="flex items-start justify-between gap-3">
        <div className="flex min-w-0 items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-[var(--bb-radius-md)] bg-[var(--bb-elevated)] text-[var(--bb-accent)]">
            <Icon className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="min-w-0">
            <div className="flex flex-wrap items-center gap-2">
              <h3 className="text-sm font-semibold text-[var(--bb-fg-primary)]">{label}</h3>
            </div>
            <p className="font-mono text-xs text-[var(--bb-fg-muted)] tabular-nums">
              Nº {formatAccountNumber(conta.numeroConta)}
            </p>
          </div>
        </div>

        <StatusBadge tone={conta.ativa ? 'success' : 'neutral'}>
          {conta.ativa ? 'Ativa' : 'Encerrada'}
        </StatusBadge>
      </div>

      <dl className="grid grid-cols-2 gap-x-4 gap-y-3 border-t border-[var(--bb-border)] pt-4">
        <MetricItem label="Saldo" value={formatMoney(conta.saldo)} />
        {isCorrente ? (
          <>
            <MetricItem
              label="Disponível p/ saque"
              value={formatMoney(conta.saldoDisponivelParaSaque)}
            />
            <MetricItem
              label="Cheque especial"
              value={
                conta.limiteChequeEspecial !== null ? formatMoney(conta.limiteChequeEspecial) : '—'
              }
            />
            <MetricItem
              label="Tarifa mensal"
              value={
                conta.taxaManutencaoMensal !== null ? formatMoney(conta.taxaManutencaoMensal) : '—'
              }
            />
          </>
        ) : (
          <>
            <MetricItem
              label="Rendimento mensal"
              value={
                conta.taxaRendimentoMensalDecimal !== null
                  ? formatPercent(conta.taxaRendimentoMensalDecimal, true)
                  : '—'
              }
            />
            <MetricItem
              label="Dia-base"
              value={conta.diaRendimento !== null ? `Dia ${conta.diaRendimento}` : '—'}
            />
            {conta.dataUltimoRendimento && (
              <MetricItem
                label="Último rendimento"
                value={formatDate(conta.dataUltimoRendimento)}
              />
            )}
          </>
        )}
      </dl>
    </article>
  );
}

function getProductHeaderMeta(produto: ProdutoResponse): {
  title: string;
  subtitle: string;
  Icon: LucideIcon;
} {
  switch (produto.tipo) {
    case 'CARTAO_CREDITO':
      return {
        title: 'Cartão de Crédito',
        subtitle: produto.descricao,
        Icon: CreditCard,
      };
    case 'EMPRESTIMO':
      return {
        title: 'Empréstimo',
        subtitle: produto.descricao,
        Icon: Landmark,
      };
    case 'INVESTIMENTO':
      return {
        title: 'Investimento',
        subtitle: produto.nomeAtivo || produto.descricao,
        Icon: TrendingUp,
      };
    case 'SEGURO':
      return {
        title: 'Seguro',
        subtitle: produto.tipoSeguro || produto.descricao,
        Icon: ShieldCheck,
      };
  }
}

function ProductCard({
  produto,
  formatMoney,
}: {
  produto: ProdutoResponse;
  formatMoney: (value: number) => string;
}) {
  const { title, subtitle, Icon } = getProductHeaderMeta(produto);

  const faturaAtual = produto.faturaAtual ?? 0;
  const limiteTotal = produto.limiteTotal ?? 0;
  const cardUtilization = clampPercent(faturaAtual, limiteTotal);
  const roundedUtilization = Math.round(cardUtilization);
  const cardBarColor =
    cardUtilization >= 90
      ? 'bg-[var(--bb-danger)]'
      : cardUtilization >= 80
        ? 'bg-[var(--bb-warning)]'
        : 'bg-[var(--bb-accent)]';
  const cardPercentTone =
    cardUtilization >= 90
      ? 'text-[var(--bb-danger)]'
      : cardUtilization >= 80
        ? 'text-[var(--bb-warning)]'
        : 'text-[var(--bb-fg-secondary)]';

  const parcelas = produto.parcelas ?? 0;
  const parcelasPagas = produto.parcelasPagas ?? 0;
  const loanProgress = clampPercent(parcelasPagas, parcelas);
  const roundedLoanProgress = Math.round(loanProgress);

  return (
    <article className="flex flex-col gap-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]">
      <div className="flex items-start justify-between gap-3">
        <div className="flex min-w-0 items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-[var(--bb-radius-md)] bg-[var(--bb-elevated)] text-[var(--bb-accent-brass)]">
            <Icon className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="min-w-0">
            <h3 className="text-sm font-semibold text-[var(--bb-fg-primary)]">{title}</h3>
            <p className="truncate text-xs text-[var(--bb-fg-muted)]">{subtitle}</p>
          </div>
        </div>

        <StatusBadge tone={produto.ativo ? 'success' : 'neutral'}>
          {produto.ativo ? 'Ativo' : 'Inativo'}
        </StatusBadge>
      </div>

      {produto.tipo === 'CARTAO_CREDITO' && (
        <div className="space-y-4 border-t border-[var(--bb-border)] pt-4">
          <div className="space-y-1.5">
            <div className="flex items-center justify-between gap-2 text-xs">
              <span className="font-medium text-[var(--bb-fg-secondary)]">
                Utilização do limite
              </span>
              <span className={['font-semibold tabular-nums', cardPercentTone].join(' ')}>
                {roundedUtilization}%
              </span>
            </div>
            <div
              role="progressbar"
              aria-label="Utilização do limite do cartão"
              aria-valuenow={roundedUtilization}
              aria-valuemin={0}
              aria-valuemax={100}
              className="h-2 w-full overflow-hidden rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)]"
            >
              <div
                className={[
                  'h-full rounded-[var(--bb-radius-full)] transition-all duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]',
                  cardBarColor,
                ].join(' ')}
                style={{ width: `${cardUtilization}%` }}
              />
            </div>
          </div>

          <dl className="grid grid-cols-2 gap-x-4 gap-y-3">
            <MetricItem
              label="Fatura atual"
              value={produto.faturaAtual !== null ? formatMoney(produto.faturaAtual) : '—'}
              tone={cardUtilization >= 90 ? 'danger' : 'default'}
            />
            <MetricItem
              label="Limite disponível"
              value={
                produto.limiteDisponivel !== null ? formatMoney(produto.limiteDisponivel) : '—'
              }
            />
            <MetricItem
              label="Limite total"
              value={produto.limiteTotal !== null ? formatMoney(produto.limiteTotal) : '—'}
            />
            <MetricItem label="Validade" value={formatYearMonth(produto.validadeCartao)} mono />
          </dl>
        </div>
      )}

      {produto.tipo === 'EMPRESTIMO' && (
        <div className="space-y-4 border-t border-[var(--bb-border)] pt-4">
          <div className="space-y-1.5">
            <div className="flex items-center justify-between gap-2 text-xs">
              <span className="font-medium text-[var(--bb-fg-secondary)]">
                Amortização do contrato
              </span>
              <span className="font-semibold text-[var(--bb-fg-secondary)] tabular-nums">
                {roundedLoanProgress}%
              </span>
            </div>
            <div
              role="progressbar"
              aria-label="Progresso de pagamento do empréstimo"
              aria-valuenow={roundedLoanProgress}
              aria-valuemin={0}
              aria-valuemax={100}
              className="h-2 w-full overflow-hidden rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)]"
            >
              <div
                className="h-full rounded-[var(--bb-radius-full)] bg-[var(--bb-accent)] transition-all duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]"
                style={{ width: `${loanProgress}%` }}
              />
            </div>
          </div>

          <dl className="grid grid-cols-2 gap-x-4 gap-y-3">
            <MetricItem
              label="Parcela mensal"
              value={produto.valorParcela !== null ? formatMoney(produto.valorParcela) : '—'}
            />
            <MetricItem
              label="Valor principal"
              value={produto.valorPrincipal !== null ? formatMoney(produto.valorPrincipal) : '—'}
            />
            <MetricItem
              label="Parcelas pagas"
              value={
                produto.parcelasPagas !== null && produto.parcelas !== null
                  ? `${produto.parcelasPagas}/${produto.parcelas}`
                  : '—'
              }
            />
            <MetricItem
              label="Juros mensal"
              value={
                produto.taxaJurosMensalDecimal !== null
                  ? formatPercent(produto.taxaJurosMensalDecimal, true)
                  : '—'
              }
            />
          </dl>
        </div>
      )}

      {produto.tipo === 'INVESTIMENTO' && (
        <dl className="grid grid-cols-2 gap-x-4 gap-y-3 border-t border-[var(--bb-border)] pt-4">
          <MetricItem
            label="Valor inicial"
            value={produto.valorInicial !== null ? formatMoney(produto.valorInicial) : '—'}
          />
          <MetricItem
            label="Rendimento mensal"
            value={
              produto.taxaRendimentoMensalDecimal !== null
                ? formatPercent(produto.taxaRendimentoMensalDecimal, true)
                : '—'
            }
          />
        </dl>
      )}

      {produto.tipo === 'SEGURO' && (
        <dl className="grid grid-cols-2 gap-x-4 gap-y-3 border-t border-[var(--bb-border)] pt-4">
          <MetricItem
            label="Valor mensal"
            value={produto.valorMensal !== null ? formatMoney(produto.valorMensal) : '—'}
          />
          <MetricItem
            label="Cobertura"
            value={produto.cobertura !== null ? formatMoney(produto.cobertura) : '—'}
          />
        </dl>
      )}
    </article>
  );
}

function TransactionList({
  transacoes,
  formatMoney,
}: {
  transacoes: TransacaoResponse[];
  formatMoney: (value: number) => string;
}) {
  const recent = transacoes.slice(0, MAX_RECENT_TRANSACTIONS);

  if (recent.length === 0) {
    return (
      <EmptyState
        icon={ArrowLeftRight}
        title="Sem movimentações recentes"
        description="Quando houver depósitos, saques, transferências ou pagamentos, eles aparecerão aqui."
      />
    );
  }

  return (
    <div className="overflow-hidden rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] shadow-[var(--bb-shadow-card)]">
      {/* Desktop Ledger Table */}
      <div className="hidden overflow-x-auto md:block">
        <table className="w-full border-collapse text-left text-sm">
          <thead className="border-b border-[var(--bb-border)] bg-[var(--bb-elevated)] text-xs font-semibold text-[var(--bb-fg-secondary)]">
            <tr>
              <th scope="col" className="px-4 py-3">
                Data / Hora
              </th>
              <th scope="col" className="px-4 py-3">
                Operação
              </th>
              <th scope="col" className="px-4 py-3">
                Descrição
              </th>
              <th scope="col" className="px-4 py-3">
                Conta
              </th>
              <th scope="col" className="px-4 py-3 text-right">
                Saldo (ant. → pós.)
              </th>
              <th scope="col" className="px-4 py-3 text-right">
                Valor
              </th>
            </tr>
          </thead>
          <tbody className="divide-y divide-[var(--bb-border)]">
            {recent.map((tx) => {
              const meta = getTransacaoMeta(tx.tipo);
              const sign = meta.isCredit ? '+' : '-';
              const amountColor = meta.isCredit
                ? 'text-[var(--bb-success)]'
                : 'text-[var(--bb-danger)]';

              return (
                <tr key={tx.id} className="transition-colors hover:bg-[var(--bb-elevated)]/50">
                  <td className="px-4 py-3.5 text-xs whitespace-nowrap text-[var(--bb-fg-secondary)] tabular-nums">
                    {formatDateTime(tx.ocorridaEm)}
                  </td>
                  <td className="px-4 py-3.5 whitespace-nowrap">
                    <span className="inline-flex items-center gap-1.5 font-medium text-[var(--bb-fg-primary)]">
                      {meta.isCredit ? (
                        <ArrowDownLeft
                          className="h-3.5 w-3.5 shrink-0 text-[var(--bb-success)]"
                          aria-hidden="true"
                        />
                      ) : (
                        <ArrowUpRight
                          className="h-3.5 w-3.5 shrink-0 text-[var(--bb-danger)]"
                          aria-hidden="true"
                        />
                      )}
                      {meta.label}
                    </span>
                  </td>
                  <td className="max-w-[260px] truncate px-4 py-3.5 text-[var(--bb-fg-secondary)]">
                    {tx.descricao}
                  </td>
                  <td className="px-4 py-3.5 font-mono text-xs whitespace-nowrap text-[var(--bb-fg-muted)] tabular-nums">
                    {formatAccountNumber(tx.numeroConta)}
                  </td>
                  <td className="px-4 py-3.5 text-right text-xs whitespace-nowrap text-[var(--bb-fg-muted)] tabular-nums">
                    {formatMoney(tx.saldoAnterior)} → {formatMoney(tx.saldoPosterior)}
                  </td>
                  <td
                    className={[
                      'px-4 py-3.5 text-right font-semibold whitespace-nowrap tabular-nums',
                      amountColor,
                    ].join(' ')}
                  >
                    {sign} {formatMoney(Math.abs(tx.valor))}
                  </td>
                </tr>
              );
            })}
          </tbody>
        </table>
      </div>

      {/* Mobile Compact Cards */}
      <ul className="divide-y divide-[var(--bb-border)] md:hidden">
        {recent.map((tx) => {
          const meta = getTransacaoMeta(tx.tipo);
          const sign = meta.isCredit ? '+' : '-';
          const amountColor = meta.isCredit
            ? 'text-[var(--bb-success)]'
            : 'text-[var(--bb-danger)]';

          return (
            <li key={tx.id} className="space-y-2 p-4">
              <div className="flex items-start justify-between gap-3">
                <div className="min-w-0 space-y-0.5">
                  <p className="flex items-center gap-1.5 text-sm font-semibold text-[var(--bb-fg-primary)]">
                    {meta.isCredit ? (
                      <ArrowDownLeft
                        className="h-3.5 w-3.5 shrink-0 text-[var(--bb-success)]"
                        aria-hidden="true"
                      />
                    ) : (
                      <ArrowUpRight
                        className="h-3.5 w-3.5 shrink-0 text-[var(--bb-danger)]"
                        aria-hidden="true"
                      />
                    )}
                    <span className="truncate">{meta.label}</span>
                  </p>
                  <p className="truncate text-xs text-[var(--bb-fg-secondary)]">{tx.descricao}</p>
                </div>

                <p
                  className={[
                    'shrink-0 text-sm font-semibold whitespace-nowrap tabular-nums',
                    amountColor,
                  ].join(' ')}
                >
                  {sign} {formatMoney(Math.abs(tx.valor))}
                </p>
              </div>

              <div className="flex flex-wrap items-center justify-between gap-x-4 gap-y-1 text-xs text-[var(--bb-fg-muted)] tabular-nums">
                <span className="font-mono">Conta {formatAccountNumber(tx.numeroConta)}</span>
                <span>{formatDateTime(tx.ocorridaEm)}</span>
              </div>

              <p className="text-xs text-[var(--bb-fg-muted)] tabular-nums">
                Saldo: {formatMoney(tx.saldoAnterior)} → {formatMoney(tx.saldoPosterior)}
              </p>
            </li>
          );
        })}
      </ul>
    </div>
  );
}

export function ClientDashboardPage() {
  const { usuario } = useAuth();
  const [hideBalances, setHideBalances] = useState<boolean>(readHideBalances);

  const clienteId = usuario?.id ?? '';

  const dashboardQuery = useQuery<DashboardClienteResponse>({
    queryKey: ['dashboard', 'cliente', clienteId],
    queryFn: ({ signal }) => getDashboardCliente(clienteId, { signal }),
    enabled: clienteId.length > 0,
  });

  const handleTogglePrivacy = () => {
    setHideBalances((prev) => {
      const next = !prev;
      writeHideBalances(next);
      return next;
    });
  };

  const formatMoney = (value: number): string => (hideBalances ? MASKED_BRL : formatBRL(value));

  if (dashboardQuery.isPending) {
    return <ClientDashboardSkeleton />;
  }

  if (dashboardQuery.isError && !dashboardQuery.data) {
    const { title, detail } = getErrorCopy(dashboardQuery.error);
    return (
      <div className="space-y-6">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Portal do Cliente</h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Acompanhe suas contas, produtos contratados e movimentações recentes.
          </p>
        </div>

        <AlertBanner
          variant="error"
          title={title}
          onRetry={() => {
            void dashboardQuery.refetch();
          }}
          retryLabel="Tentar novamente"
        >
          {detail}
        </AlertBanner>
      </div>
    );
  }

  const data = dashboardQuery.data;
  if (!data) {
    return null;
  }

  const primeiroNome = getFirstName(data.cliente.nome);
  const privacyLabel = hideBalances ? 'Mostrar saldos' : 'Ocultar saldos';
  const PrivacyIcon = hideBalances ? EyeOff : Eye;

  return (
    <div className="space-y-8">
      {dashboardQuery.isError && (
        <AlertBanner
          variant="warning"
          title="Não foi possível atualizar os dados"
          onRetry={() => {
            void dashboardQuery.refetch();
          }}
          retryLabel="Tentar novamente"
        >
          Exibindo a última leitura disponível em tela.
        </AlertBanner>
      )}

      {/* Hero Consolidated Balance Card */}
      <section
        aria-label="Resumo patrimonial"
        className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)]"
      >
        <div className="flex flex-wrap items-start justify-between gap-4">
          <div className="min-w-0 space-y-1">
            <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
              Olá, {primeiroNome}
            </h1>
            <p className="font-mono text-xs text-[var(--bb-fg-muted)] tabular-nums sm:text-sm">
              CPF {data.cliente.cpfFormatado}
            </p>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            <button
              type="button"
              onClick={handleTogglePrivacy}
              aria-label={privacyLabel}
              aria-pressed={hideBalances}
              title={privacyLabel}
              className={[
                'inline-flex min-h-[44px] min-w-[44px] items-center justify-center',
                'rounded-[var(--bb-radius-md)] border border-[var(--bb-border-strong)]',
                'bg-[var(--bb-surface)] text-[var(--bb-fg-secondary)] cursor-pointer',
                'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                'hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
              ].join(' ')}
            >
              <PrivacyIcon className="h-[18px] w-[18px]" aria-hidden="true" />
            </button>

            <Button
              variant="secondary"
              onClick={() => {
                void dashboardQuery.refetch();
              }}
              loading={dashboardQuery.isFetching}
              leftIcon={<RefreshCw className="h-4 w-4" aria-hidden="true" />}
              aria-label="Atualizar dados do painel"
            >
              {dashboardQuery.isFetching ? 'Atualizando...' : 'Atualizar'}
            </Button>
          </div>
        </div>

        <div className="mt-6 border-t border-[var(--bb-border)] pt-5">
          <p className="text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
            Saldo total em contas
          </p>
          <p className="mt-1 font-display text-3xl font-bold tracking-tight text-[var(--bb-fg-primary)] tabular-nums sm:text-4xl">
            {formatMoney(data.saldoTotalContas)}
          </p>
        </div>
      </section>

      {/* Quick Actions Strip */}
      <nav aria-label="Ações rápidas" className="grid grid-cols-2 gap-3 sm:grid-cols-4">
        <Link
          to="/app/contas?acao=deposito"
          className={[
            'inline-flex min-h-[44px] items-center justify-center gap-2 rounded-[var(--bb-radius-md)]',
            'bg-[var(--bb-accent)] px-4 py-2.5 text-sm font-medium text-[var(--bb-accent-fg)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'hover:bg-[var(--bb-accent-hover)] whitespace-nowrap',
          ].join(' ')}
        >
          <ArrowDownLeft className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Depositar</span>
        </Link>

        <Link
          to="/app/contas?acao=saque"
          className={[
            'inline-flex min-h-[44px] items-center justify-center gap-2 rounded-[var(--bb-radius-md)]',
            'border border-[var(--bb-border-strong)] bg-[var(--bb-surface)] px-4 py-2.5',
            'text-sm font-medium text-[var(--bb-fg-primary)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'hover:bg-[var(--bb-elevated)] whitespace-nowrap',
          ].join(' ')}
        >
          <ArrowUpRight className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Sacar</span>
        </Link>

        <Link
          to="/app/contas?acao=transferencia"
          className={[
            'inline-flex min-h-[44px] items-center justify-center gap-2 rounded-[var(--bb-radius-md)]',
            'border border-[var(--bb-border-strong)] bg-[var(--bb-surface)] px-4 py-2.5',
            'text-sm font-medium text-[var(--bb-fg-primary)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'hover:bg-[var(--bb-elevated)] whitespace-nowrap',
          ].join(' ')}
        >
          <ArrowLeftRight className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Transferir</span>
        </Link>

        <Link
          to="/app/extrato"
          className={[
            'inline-flex min-h-[44px] items-center justify-center gap-2 rounded-[var(--bb-radius-md)]',
            'border border-[var(--bb-border-strong)] bg-[var(--bb-surface)] px-4 py-2.5',
            'text-sm font-medium text-[var(--bb-fg-primary)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'hover:bg-[var(--bb-elevated)] whitespace-nowrap',
          ].join(' ')}
        >
          <FileText className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Ver extrato</span>
        </Link>
      </nav>

      {/* KPI Strip */}
      <section aria-label="Indicadores principais" className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
        <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
          <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Contas Ativas</p>
          <p className="mt-2 font-display text-2xl font-bold text-[var(--bb-fg-primary)] tabular-nums">
            {data.quantidadeContasAtivas}
          </p>
        </article>

        <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
          <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Fatura Atual (Cartões)</p>
          <p className="mt-2 font-display text-xl font-bold text-[var(--bb-fg-primary)] tabular-nums sm:text-2xl">
            {formatMoney(data.faturaTotalCartoes)}
          </p>
        </article>

        <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
          <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Limite Disponível</p>
          <p className="mt-2 font-display text-xl font-bold text-[var(--bb-success)] tabular-nums sm:text-2xl">
            {formatMoney(data.limiteDisponivelTotalCartoes)}
          </p>
        </article>

        <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
          <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Produtos Ativos</p>
          <p className="mt-2 font-display text-2xl font-bold text-[var(--bb-fg-primary)] tabular-nums">
            {data.quantidadeProdutosAtivos}
          </p>
        </article>
      </section>

      {/* Minhas Contas */}
      <section aria-labelledby="heading-minhas-contas" className="space-y-4">
        <div className="flex items-baseline justify-between gap-2">
          <h2 id="heading-minhas-contas" className="text-lg font-bold tracking-tight">
            Minhas Contas
          </h2>
          <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
            {data.contas.length} {data.contas.length === 1 ? 'conta' : 'contas'}
          </span>
        </div>

        {data.contas.length === 0 ? (
          <EmptyState
            icon={Wallet}
            title="Nenhuma conta cadastrada"
            description="Você ainda não possui contas bancárias vinculadas ao seu perfil."
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {data.contas.map((conta) => (
              <AccountCard key={conta.id} conta={conta} formatMoney={formatMoney} />
            ))}
          </div>
        )}
      </section>

      {/* Meus Produtos */}
      <section aria-labelledby="heading-meus-produtos" className="space-y-4">
        <div className="flex items-baseline justify-between gap-2">
          <h2 id="heading-meus-produtos" className="text-lg font-bold tracking-tight">
            Meus Produtos
          </h2>
          <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
            {data.produtos.length} {data.produtos.length === 1 ? 'produto' : 'produtos'}
          </span>
        </div>

        {data.produtos.length === 0 ? (
          <EmptyState
            icon={CreditCard}
            title="Nenhum produto ativo"
            description="Explore opções de crédito simulando parcelas e juros pela Tabela Price."
            action={
              <Link
                to="/simulador"
                className={[
                  'inline-flex min-h-[44px] items-center gap-2 rounded-[var(--bb-radius-md)]',
                  'bg-[var(--bb-accent)] px-4 py-2.5 text-sm font-medium text-[var(--bb-accent-fg)]',
                  'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                  'hover:bg-[var(--bb-accent-hover)]',
                ].join(' ')}
              >
                <Calculator className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>Simular empréstimo</span>
              </Link>
            }
          />
        ) : (
          <div className="grid grid-cols-1 gap-4 md:grid-cols-2">
            {data.produtos.map((produto) => (
              <ProductCard key={produto.id} produto={produto} formatMoney={formatMoney} />
            ))}
          </div>
        )}
      </section>

      {/* Últimas Movimentações */}
      <section aria-labelledby="heading-ultimas-movimentacoes" className="space-y-4">
        <div className="flex items-baseline justify-between gap-2">
          <h2 id="heading-ultimas-movimentacoes" className="text-lg font-bold tracking-tight">
            Últimas Movimentações
          </h2>
          {data.ultimasTransacoes.length > 0 && (
            <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
              Até {MAX_RECENT_TRANSACTIONS} lançamentos recentes
            </span>
          )}
        </div>

        <TransactionList transacoes={data.ultimasTransacoes} formatMoney={formatMoney} />
      </section>
    </div>
  );
}
