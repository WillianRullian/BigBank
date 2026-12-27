import { keepPreviousData, useQuery } from '@tanstack/react-query';
import {
  ChevronLeft,
  ChevronRight,
  FilterX,
  ReceiptText,
  RefreshCw,
  Wallet,
} from 'lucide-react';
import { useId, useMemo, useState } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { getExtrato, listContasByCliente } from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type { TipoConta, TipoTransacao, TransacaoResponse } from '@/api/types';
import {
  AlertBanner,
  Button,
  EmptyState,
  Input,
  Skeleton,
  StatusBadge,
} from '@/components/ui';
import type { StatusTone } from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';
import { formatAccountNumber, formatBRL, formatDateTime } from '@/lib/format';

const PAGE_SIZE = 10;

interface TipoTransacaoMeta {
  label: string;
  isCredit: boolean | null;
  tone: StatusTone;
}

const TIPO_TRANSACAO_ORDER: readonly TipoTransacao[] = [
  'DEPOSITO',
  'SAQUE',
  'TAXA_SAQUE',
  'TAXA_MANUTENCAO',
  'RENDIMENTO',
  'TRANSFERENCIA_ENVIADA',
  'TRANSFERENCIA_RECEBIDA',
  'PAGAMENTO_FATURA',
];

const TIPO_TRANSACAO_META: Record<TipoTransacao, TipoTransacaoMeta> = {
  DEPOSITO: { label: 'Depósito', isCredit: true, tone: 'success' },
  SAQUE: { label: 'Saque', isCredit: false, tone: 'danger' },
  TAXA_SAQUE: { label: 'Taxa de saque', isCredit: false, tone: 'danger' },
  TAXA_MANUTENCAO: { label: 'Taxa de manutenção', isCredit: false, tone: 'danger' },
  RENDIMENTO: { label: 'Rendimento', isCredit: true, tone: 'success' },
  TRANSFERENCIA_ENVIADA: { label: 'Transf. enviada', isCredit: false, tone: 'danger' },
  TRANSFERENCIA_RECEBIDA: { label: 'Transf. recebida', isCredit: true, tone: 'success' },
  PAGAMENTO_FATURA: { label: 'Pagamento fatura', isCredit: false, tone: 'danger' },
};

function getTipoMeta(tipo: TipoTransacao | string): TipoTransacaoMeta {
  if (Object.prototype.hasOwnProperty.call(TIPO_TRANSACAO_META, tipo)) {
    return TIPO_TRANSACAO_META[tipo as TipoTransacao];
  }
  return {
    label: String(tipo),
    isCredit: null,
    tone: 'neutral',
  };
}

function getAccountTypeLabel(tipo: TipoConta): string {
  return tipo === 'CONTA_CORRENTE' ? 'Conta Corrente' : 'Conta Poupança';
}

function parseContaParam(raw: string | null): number | null {
  if (!raw) {
    return null;
  }
  const trimmed = raw.trim();
  if (!/^\d+$/.test(trimmed)) {
    return null;
  }
  const parsed = Number(trimmed);
  return Number.isSafeInteger(parsed) && parsed > 0 ? parsed : null;
}

function parseLocalDateInput(value: string): { year: number; month: number; day: number } | null {
  const match = /^(\d{4})-(\d{2})-(\d{2})$/.exec(value.trim());
  if (!match) {
    return null;
  }
  const year = Number(match[1]);
  const month = Number(match[2]);
  const day = Number(match[3]);
  const check = new Date(year, month - 1, day);
  if (
    check.getFullYear() !== year ||
    check.getMonth() !== month - 1 ||
    check.getDate() !== day
  ) {
    return null;
  }
  return { year, month, day };
}

function toStartOfDayIso(value: string): string | undefined {
  const parts = parseLocalDateInput(value);
  if (!parts) {
    return undefined;
  }
  return new Date(parts.year, parts.month - 1, parts.day, 0, 0, 0, 0).toISOString();
}

function toEndOfDayIso(value: string): string | undefined {
  const parts = parseLocalDateInput(value);
  if (!parts) {
    return undefined;
  }
  return new Date(parts.year, parts.month - 1, parts.day, 23, 59, 59, 999).toISOString();
}

function getErrorCopy(error: unknown, fallbackTitle: string): { title: string; detail: string } {
  if (error instanceof ApiError) {
    return { title: error.title, detail: error.detail };
  }
  return {
    title: fallbackTitle,
    detail: 'Ocorreu um erro inesperado ao consultar os dados. Tente novamente.',
  };
}

function formatTransactionAmount(valor: number, isCredit: boolean | null): string {
  if (isCredit === null) {
    return formatBRL(Math.abs(valor));
  }
  const sign = isCredit ? '+' : '-';
  return `${sign} ${formatBRL(Math.abs(valor))}`;
}

function getRefPill(refId: string | null): { short: string; full: string } | null {
  if (!refId || !refId.trim()) {
    return null;
  }
  const full = refId.trim();
  return {
    short: full.slice(0, 8),
    full,
  };
}

function StatementRowsSkeleton() {
  return (
    <div aria-busy="true" className="divide-y divide-[var(--bb-border)]">
      <span className="sr-only" role="status">
        Carregando movimentações do extrato...
      </span>
      {Array.from({ length: 5 }).map((_, index) => (
        <div
          key={index}
          className="flex flex-col gap-2 px-5 py-4 md:grid md:grid-cols-[1.1fr_1.1fr_1.6fr_0.9fr_1.3fr_0.7fr] md:items-center md:gap-4"
        >
          <Skeleton className="h-4 w-28" />
          <Skeleton className="h-5 w-24 rounded-[var(--bb-radius-full)]" />
          <Skeleton className="h-4 w-44" />
          <Skeleton className="h-4 w-24 md:justify-self-end" />
          <Skeleton className="h-4 w-36 md:justify-self-end" />
          <Skeleton className="h-5 w-16 rounded-[var(--bb-radius-full)] md:justify-self-end" />
        </div>
      ))}
    </div>
  );
}

function DesktopLedgerRow({ transacao }: { transacao: TransacaoResponse }) {
  const meta = getTipoMeta(transacao.tipo);
  const refPill = getRefPill(transacao.referenciaTransferenciaId);
  const amountColor =
    meta.isCredit === null
      ? 'text-[var(--bb-fg-primary)]'
      : meta.isCredit
        ? 'text-[var(--bb-success)]'
        : 'text-[var(--bb-danger)]';

  return (
    <tr className="border-b border-[var(--bb-border)] last:border-b-0 hover:bg-[var(--bb-elevated)]/50 transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]">
      <td className="px-5 py-3.5 text-sm text-[var(--bb-fg-secondary)] tabular-nums whitespace-nowrap">
        {formatDateTime(transacao.ocorridaEm)}
      </td>
      <td className="px-4 py-3.5 whitespace-nowrap">
        <StatusBadge tone={meta.tone}>{meta.label}</StatusBadge>
      </td>
      <td className="px-4 py-3.5 text-sm text-[var(--bb-fg-primary)] max-w-[280px]">
        <span className="line-clamp-2">{transacao.descricao || '—'}</span>
      </td>
      <td
        className={[
          'px-4 py-3.5 text-right text-sm font-semibold tabular-nums whitespace-nowrap',
          amountColor,
        ].join(' ')}
      >
        {formatTransactionAmount(transacao.valor, meta.isCredit)}
      </td>
      <td className="px-4 py-3.5 text-right text-xs text-[var(--bb-fg-secondary)] tabular-nums whitespace-nowrap">
        <span>{formatBRL(transacao.saldoAnterior)}</span>
        <span className="mx-1.5 text-[var(--bb-fg-muted)]" aria-hidden="true">
          →
        </span>
        <span className="font-medium text-[var(--bb-fg-primary)]">
          {formatBRL(transacao.saldoPosterior)}
        </span>
      </td>
      <td className="px-5 py-3.5 text-right whitespace-nowrap">
        {refPill ? (
          <span
            title={refPill.full}
            className="inline-flex items-center rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)] px-2.5 py-0.5 font-mono text-xs text-[var(--bb-fg-secondary)] tabular-nums"
          >
            {refPill.short}
          </span>
        ) : (
          <span className="text-xs text-[var(--bb-fg-muted)]">—</span>
        )}
      </td>
    </tr>
  );
}

function MobileLedgerItem({ transacao }: { transacao: TransacaoResponse }) {
  const meta = getTipoMeta(transacao.tipo);
  const refPill = getRefPill(transacao.referenciaTransferenciaId);
  const amountColor =
    meta.isCredit === null
      ? 'text-[var(--bb-fg-primary)]'
      : meta.isCredit
        ? 'text-[var(--bb-success)]'
        : 'text-[var(--bb-danger)]';

  return (
    <li className="space-y-2 px-4 py-4">
      <div className="flex items-start justify-between gap-3">
        <div className="min-w-0 space-y-1">
          <StatusBadge tone={meta.tone}>{meta.label}</StatusBadge>
          <p className="text-xs text-[var(--bb-fg-muted)] tabular-nums">
            {formatDateTime(transacao.ocorridaEm)}
          </p>
        </div>

        <p
          className={[
            'shrink-0 text-sm font-semibold tabular-nums whitespace-nowrap',
            amountColor,
          ].join(' ')}
        >
          {formatTransactionAmount(transacao.valor, meta.isCredit)}
        </p>
      </div>

      {transacao.descricao && (
        <p className="text-sm text-[var(--bb-fg-primary)] break-words">{transacao.descricao}</p>
      )}

      <div className="flex flex-wrap items-center justify-between gap-2 pt-0.5 text-xs text-[var(--bb-fg-secondary)] tabular-nums">
        <span>
          {formatBRL(transacao.saldoAnterior)}{' '}
          <span className="text-[var(--bb-fg-muted)]" aria-hidden="true">
            →
          </span>{' '}
          <strong className="font-medium text-[var(--bb-fg-primary)]">
            {formatBRL(transacao.saldoPosterior)}
          </strong>
        </span>

        {refPill && (
          <span
            title={refPill.full}
            className="inline-flex items-center rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)] px-2 py-0.5 font-mono text-[11px] text-[var(--bb-fg-secondary)]"
          >
            Ref. {refPill.short}
          </span>
        )}
      </div>
    </li>
  );
}

export function ClientStatementPage() {
  const { usuario } = useAuth();
  const [searchParams, setSearchParams] = useSearchParams();
  const accountSelectId = useId();

  const [inicio, setInicio] = useState('');
  const [fim, setFim] = useState('');
  const [tipo, setTipo] = useState<TipoTransacao | undefined>(undefined);
  const [page, setPage] = useState(0);

  const contasQuery = useQuery({
    queryKey: ['contas', 'cliente', usuario?.id ?? ''],
    queryFn: ({ signal }) => listContasByCliente(usuario!.id, { signal }),
    enabled: Boolean(usuario?.id),
  });

  const contas = contasQuery.data ?? [];
  const contaParam = parseContaParam(searchParams.get('conta'));

  const selectedConta = useMemo<number | null>(() => {
    if (contas.length === 0) {
      return null;
    }
    if (contaParam !== null && contas.some((conta) => conta.numeroConta === contaParam)) {
      return contaParam;
    }
    return contas[0]!.numeroConta;
  }, [contas, contaParam]);

  const activeAccount = useMemo(
    () => contas.find((conta) => conta.numeroConta === selectedConta) ?? null,
    [contas, selectedConta],
  );

  const inicioIso = useMemo(() => (inicio ? toStartOfDayIso(inicio) : undefined), [inicio]);
  const fimIso = useMemo(() => (fim ? toEndOfDayIso(fim) : undefined), [fim]);

  const hasInvalidDateFormat = Boolean((inicio && !inicioIso) || (fim && !fimIso));

  const isDateRangeInvalid = useMemo(() => {
    if (!inicioIso || !fimIso) {
      return false;
    }
    return Date.parse(inicioIso) > Date.parse(fimIso);
  }, [inicioIso, fimIso]);

  const hasDateValidationError = hasInvalidDateFormat || isDateRangeInvalid;

  const hasActiveFilters = Boolean(inicio || fim || tipo);

  const extratoQuery = useQuery({
    queryKey: [
      'extrato',
      usuario?.id ?? '',
      selectedConta ?? '',
      inicioIso ?? '',
      fimIso ?? '',
      tipo ?? '',
      page,
    ],
    queryFn: ({ signal }) =>
      getExtrato(
        selectedConta!,
        {
          inicio: inicioIso,
          fim: fimIso,
          tipo,
          page,
          size: PAGE_SIZE,
        },
        { signal },
      ),
    placeholderData: keepPreviousData,
    enabled: Boolean(usuario?.id) && selectedConta !== null && !hasDateValidationError,
  });

  const handleAccountChange = (nextRaw: string) => {
    const nextNumero = Number(nextRaw);
    if (!Number.isSafeInteger(nextNumero) || nextNumero <= 0) {
      return;
    }
    setPage(0);
    const nextParams = new URLSearchParams(searchParams);
    nextParams.set('conta', String(nextNumero));
    setSearchParams(nextParams, { replace: true });
  };

  const handleInicioChange = (nextValue: string) => {
    setInicio(nextValue);
    setPage(0);
  };

  const handleFimChange = (nextValue: string) => {
    setFim(nextValue);
    setPage(0);
  };

  const handleTipoToggle = (nextTipo: TipoTransacao | undefined) => {
    setTipo(nextTipo);
    setPage(0);
  };

  const handleClearFilters = () => {
    setInicio('');
    setFim('');
    setTipo(undefined);
    setPage(0);
  };

  if (contasQuery.isPending) {
    return (
      <div className="space-y-6">
        <header className="space-y-1">
          <h1
            className="text-2xl font-bold tracking-[-0.025em] text-[var(--bb-fg-primary)] sm:text-3xl"
            style={{ fontFamily: 'var(--bb-font-display)' }}
          >
            Extrato
          </h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte lançamentos, filtros por período e comprovantes de transferência.
          </p>
        </header>

        <section className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)] space-y-4">
          <div className="grid grid-cols-1 gap-4 md:grid-cols-3">
            <Skeleton className="h-[44px] w-full" />
            <Skeleton className="h-[44px] w-full" />
            <Skeleton className="h-[44px] w-full" />
          </div>
          <div className="flex flex-wrap gap-2">
            {Array.from({ length: 5 }).map((_, idx) => (
              <Skeleton key={idx} className="h-[44px] w-24 rounded-[var(--bb-radius-full)]" />
            ))}
          </div>
        </section>

        <section className="overflow-hidden rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] shadow-[var(--bb-shadow-card)]">
          <StatementRowsSkeleton />
        </section>
      </div>
    );
  }

  if (contasQuery.isError && !contasQuery.data) {
    const err = getErrorCopy(contasQuery.error, 'Não foi possível carregar suas contas');
    return (
      <div className="space-y-6">
        <header className="space-y-1">
          <h1
            className="text-2xl font-bold tracking-[-0.025em] text-[var(--bb-fg-primary)] sm:text-3xl"
            style={{ fontFamily: 'var(--bb-font-display)' }}
          >
            Extrato
          </h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte lançamentos, filtros por período e comprovantes de transferência.
          </p>
        </header>

        <AlertBanner
          variant="error"
          title={err.title}
          onRetry={() => {
            void contasQuery.refetch();
          }}
        >
          {err.detail}
        </AlertBanner>
      </div>
    );
  }

  if (contas.length === 0) {
    return (
      <div className="space-y-6">
        <header className="space-y-1">
          <h1
            className="text-2xl font-bold tracking-[-0.025em] text-[var(--bb-fg-primary)] sm:text-3xl"
            style={{ fontFamily: 'var(--bb-font-display)' }}
          >
            Extrato
          </h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte lançamentos, filtros por período e comprovantes de transferência.
          </p>
        </header>

        <EmptyState
          icon={Wallet}
          title="Nenhuma conta disponível"
          description="Você ainda não possui contas vinculadas para consultar movimentações."
          action={
            <Link
              to="/app/contas"
              className={[
                'inline-flex min-h-[44px] items-center justify-center rounded-[var(--bb-radius-md)]',
                'bg-[var(--bb-accent)] px-4 py-2.5 text-sm font-medium text-[var(--bb-accent-fg)]',
                'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                'hover:bg-[var(--bb-accent-hover)]',
              ].join(' ')}
            >
              Ver minhas contas
            </Link>
          }
        />
      </div>
    );
  }

  const extratoData = extratoQuery.data;
  const statementItems = extratoData?.itens ?? [];
  const totalPaginas = extratoData ? Math.max(extratoData.totalPaginas, 1) : 1;
  const statementError =
    extratoQuery.isError && extratoQuery.error
      ? getErrorCopy(extratoQuery.error, 'Não foi possível carregar o extrato')
      : null;

  return (
    <div className="space-y-6">
      <header className="flex flex-wrap items-end justify-between gap-4">
        <div className="space-y-1">
          <h1
            className="text-2xl font-bold tracking-[-0.025em] text-[var(--bb-fg-primary)] sm:text-3xl"
            style={{ fontFamily: 'var(--bb-font-display)' }}
          >
            Extrato
          </h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Acompanhe cada entrada, saída e tarifa com histórico completo de saldos.
          </p>
        </div>

        <Button
          variant="secondary"
          onClick={() => {
            void extratoQuery.refetch();
          }}
          loading={
            extratoQuery.isFetching && !extratoQuery.isPlaceholderData && !hasDateValidationError
          }
          disabled={hasDateValidationError}
          leftIcon={<RefreshCw className="h-4 w-4" aria-hidden="true" />}
        >
          Atualizar
        </Button>
      </header>

      {/* Filter Toolbar (Single Surface) */}
      <section
        aria-label="Filtros do extrato"
        className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)] space-y-5"
      >
        <div className="grid grid-cols-1 gap-4 md:grid-cols-[1.35fr_1fr_1fr]">
          <div className="flex flex-col gap-1.5">
            <label
              htmlFor={accountSelectId}
              className="text-sm font-medium text-[var(--bb-fg-primary)]"
            >
              Conta
            </label>
            <select
              id={accountSelectId}
              value={selectedConta ?? ''}
              onChange={(event) => handleAccountChange(event.target.value)}
              className={[
                'w-full min-h-[44px] rounded-[var(--bb-radius-md)] border border-[var(--bb-border-strong)]',
                'bg-[var(--bb-surface)] px-3.5 py-2.5 text-sm text-[var(--bb-fg-primary)]',
                'font-medium tabular-nums cursor-pointer',
                'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                'hover:border-[var(--bb-fg-muted)]',
              ].join(' ')}
            >
              {contas.map((conta) => (
                <option key={conta.id} value={conta.numeroConta}>
                  {getAccountTypeLabel(conta.tipo)} · {formatAccountNumber(conta.numeroConta)}
                </option>
              ))}
            </select>
          </div>

          <Input
            label="Data inicial"
            type="date"
            value={inicio}
            onChange={(event) => handleInicioChange(event.target.value)}
            max={fim || undefined}
            className="tabular-nums"
          />

          <Input
            label="Data final"
            type="date"
            value={fim}
            onChange={(event) => handleFimChange(event.target.value)}
            min={inicio || undefined}
            className="tabular-nums"
          />
        </div>

        <div className="border-t border-[var(--bb-border)] pt-4 space-y-3">
          <div className="flex flex-wrap items-center justify-between gap-2">
            <span className="text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
              Tipo de movimentação
            </span>

            {hasActiveFilters && (
              <Button
                variant="ghost"
                size="sm"
                className="min-h-[44px]"
                onClick={handleClearFilters}
                leftIcon={<FilterX className="h-3.5 w-3.5" aria-hidden="true" />}
              >
                Limpar filtros
              </Button>
            )}
          </div>

          <div
            role="group"
            aria-label="Filtrar por tipo de movimentação"
            className="flex flex-wrap gap-2"
          >
            <button
              type="button"
              aria-pressed={tipo === undefined}
              onClick={() => handleTipoToggle(undefined)}
              className={[
                'inline-flex min-h-[44px] items-center justify-center rounded-[var(--bb-radius-full)]',
                'border px-3.5 py-2 text-xs font-medium cursor-pointer whitespace-nowrap',
                'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                tipo === undefined
                  ? 'border-[var(--bb-accent)] bg-[var(--bb-accent-soft)] text-[var(--bb-accent)]'
                  : 'border-[var(--bb-border-strong)] bg-[var(--bb-surface)] text-[var(--bb-fg-secondary)] hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
              ].join(' ')}
            >
              Todos
            </button>

            {TIPO_TRANSACAO_ORDER.map((item) => {
              const isSelected = tipo === item;
              return (
                <button
                  key={item}
                  type="button"
                  aria-pressed={isSelected}
                  onClick={() => handleTipoToggle(isSelected ? undefined : item)}
                  className={[
                    'inline-flex min-h-[44px] items-center justify-center rounded-[var(--bb-radius-full)]',
                    'border px-3.5 py-2 text-xs font-medium cursor-pointer whitespace-nowrap',
                    'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                    isSelected
                      ? 'border-[var(--bb-accent)] bg-[var(--bb-accent-soft)] text-[var(--bb-accent)]'
                      : 'border-[var(--bb-border-strong)] bg-[var(--bb-surface)] text-[var(--bb-fg-secondary)] hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
                  ].join(' ')}
                >
                  {TIPO_TRANSACAO_META[item].label}
                </button>
              );
            })}
          </div>
        </div>
      </section>

      {/* Date Range Validation Error */}
      {hasInvalidDateFormat ? (
        <AlertBanner variant="warning" title="Data inválida">
          Informe datas válidas no formato AAAA-MM-DD para consultar o extrato.
        </AlertBanner>
      ) : isDateRangeInvalid ? (
        <AlertBanner variant="warning" title="Período inválido">
          A data inicial não pode ser posterior à data final. Ajuste as datas para consultar o
          extrato.
        </AlertBanner>
      ) : null}

      {/* Background Refetch Error (with cached rows visible) */}
      {!hasDateValidationError && statementError && extratoData && (
        <AlertBanner
          variant="warning"
          title={statementError.title}
          onRetry={() => {
            void extratoQuery.refetch();
          }}
        >
          Não foi possível atualizar os lançamentos agora ({statementError.detail}). Exibindo os
          últimos dados carregados.
        </AlertBanner>
      )}

      {/* Statement Ledger Surface */}
      {!hasDateValidationError && (
        <>
          {extratoQuery.isPending ? (
            <section className="overflow-hidden rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] shadow-[var(--bb-shadow-card)]">
              <StatementRowsSkeleton />
            </section>
          ) : statementError && !extratoData ? (
            <AlertBanner
              variant="error"
              title={statementError.title}
              onRetry={() => {
                void extratoQuery.refetch();
              }}
            >
              {statementError.detail}
            </AlertBanner>
          ) : statementItems.length === 0 ? (
            <EmptyState
              icon={ReceiptText}
              title={
                hasActiveFilters
                  ? 'Nenhum lançamento encontrado com esses filtros'
                  : 'Nenhum lançamento registrado'
              }
              description={
                hasActiveFilters
                  ? 'Tente ampliar o período ou remover os filtros selecionados para visualizar mais movimentações.'
                  : 'Esta conta ainda não possui movimentações. Realize um depósito ou transferência para acompanhar o extrato.'
              }
              action={
                hasActiveFilters ? (
                  <Button
                    variant="secondary"
                    onClick={handleClearFilters}
                    leftIcon={<FilterX className="h-4 w-4" aria-hidden="true" />}
                  >
                    Limpar filtros
                  </Button>
                ) : (
                  <Link
                    to="/app/contas"
                    className={[
                      'inline-flex min-h-[44px] items-center justify-center rounded-[var(--bb-radius-md)]',
                      'bg-[var(--bb-accent)] px-4 py-2.5 text-sm font-medium text-[var(--bb-accent-fg)]',
                      'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                      'hover:bg-[var(--bb-accent-hover)]',
                    ].join(' ')}
                  >
                    Ir para contas
                  </Link>
                )
              }
            />
          ) : (
            <section
              aria-label="Lançamentos do extrato"
              className={[
                'overflow-hidden rounded-[var(--bb-radius-md)] border border-[var(--bb-border)]',
                'bg-[var(--bb-surface)] shadow-[var(--bb-shadow-card)]',
                'transition-opacity duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                extratoQuery.isPlaceholderData ? 'opacity-70' : 'opacity-100',
              ].join(' ')}
            >
              {activeAccount && (
                <div className="flex flex-wrap items-center justify-between gap-2 border-b border-[var(--bb-border)] bg-[var(--bb-elevated)]/60 px-4 py-3 sm:px-5">
                  <div className="flex flex-wrap items-center gap-2 text-sm">
                    <span className="font-semibold text-[var(--bb-fg-primary)]">
                      {getAccountTypeLabel(activeAccount.tipo)}
                    </span>
                    <span className="font-mono text-xs text-[var(--bb-fg-muted)] tabular-nums">
                      {formatAccountNumber(activeAccount.numeroConta)}
                    </span>
                  </div>
                  <p className="text-xs text-[var(--bb-fg-secondary)] tabular-nums">
                    Saldo atual:{' '}
                    <span className="font-semibold text-[var(--bb-fg-primary)]">
                      {formatBRL(activeAccount.saldo)}
                    </span>
                  </p>
                </div>
              )}

              {/* Desktop Ledger Table */}
              <div className="hidden overflow-x-auto md:block">
                <table className="w-full border-collapse text-left">
                  <thead>
                    <tr className="border-b border-[var(--bb-border)] bg-[var(--bb-elevated)]/40 text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
                      <th scope="col" className="px-5 py-3">
                        Data/Hora
                      </th>
                      <th scope="col" className="px-4 py-3">
                        Tipo
                      </th>
                      <th scope="col" className="px-4 py-3">
                        Descrição
                      </th>
                      <th scope="col" className="px-4 py-3 text-right">
                        Valor
                      </th>
                      <th scope="col" className="px-4 py-3 text-right">
                        Saldo
                      </th>
                      <th scope="col" className="px-5 py-3 text-right">
                        Ref.
                      </th>
                    </tr>
                  </thead>
                  <tbody>
                    {statementItems.map((tx) => (
                      <DesktopLedgerRow key={tx.id} transacao={tx} />
                    ))}
                  </tbody>
                </table>
              </div>

              {/* Mobile Compact List */}
              <ul className="divide-y divide-[var(--bb-border)] md:hidden">
                {statementItems.map((tx) => (
                  <MobileLedgerItem key={tx.id} transacao={tx} />
                ))}
              </ul>

              {/* Pagination Footer */}
              {extratoData && (
                <footer className="flex flex-col gap-3 border-t border-[var(--bb-border)] px-4 py-3.5 sm:flex-row sm:items-center sm:justify-between sm:px-5">
                  <p className="text-xs text-[var(--bb-fg-secondary)] tabular-nums">
                    Página {extratoData.pagina + 1} de {totalPaginas} ·{' '}
                    {extratoData.totalElementos} lançamento(s)
                  </p>

                  <div className="flex items-center gap-2">
                    <Button
                      variant="secondary"
                      disabled={!extratoData.possuiAnterior}
                      onClick={() => setPage((prev) => Math.max(0, prev - 1))}
                      leftIcon={<ChevronLeft className="h-4 w-4" aria-hidden="true" />}
                      className="flex-1 sm:flex-none"
                    >
                      Anterior
                    </Button>
                    <Button
                      variant="secondary"
                      disabled={!extratoData.possuiProxima}
                      onClick={() => setPage((prev) => prev + 1)}
                      rightIcon={<ChevronRight className="h-4 w-4" aria-hidden="true" />}
                      className="flex-1 sm:flex-none"
                    >
                      Próxima
                    </Button>
                  </div>
                </footer>
              )}
            </section>
          )}
        </>
      )}
    </div>
  );
}
