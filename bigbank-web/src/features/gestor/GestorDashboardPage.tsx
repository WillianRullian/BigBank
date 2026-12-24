import { useQuery } from '@tanstack/react-query';
import { RefreshCw, Shield, Users } from 'lucide-react';
import { getDashboardGestor, listClientes, listGestores } from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type {
  ClienteResponse,
  DashboardGestorResponse,
  GestorResponse,
  PaginaResponse,
  TipoConta,
  TipoProduto,
} from '@/api/types';
import { AlertBanner, Button, EmptyState, Skeleton, StatusBadge } from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';
import { formatBRL } from '@/lib/format';

const PREVIEW_PAGE_SIZE = 5;

const TIPO_CONTA_ORDER: TipoConta[] = ['CONTA_CORRENTE', 'CONTA_POUPANCA'];
const TIPO_CONTA_LABEL: Record<TipoConta, string> = {
  CONTA_CORRENTE: 'Conta Corrente',
  CONTA_POUPANCA: 'Conta Poupança',
};

const TIPO_PRODUTO_ORDER: TipoProduto[] = [
  'CARTAO_CREDITO',
  'EMPRESTIMO',
  'INVESTIMENTO',
  'SEGURO',
];
const TIPO_PRODUTO_LABEL: Record<TipoProduto, string> = {
  CARTAO_CREDITO: 'Cartão de Crédito',
  EMPRESTIMO: 'Empréstimo',
  INVESTIMENTO: 'Investimento',
  SEGURO: 'Seguro',
};

function getErrorCopy(error: unknown, fallbackTitle: string): { title: string; detail: string } {
  if (error instanceof ApiError) {
    return { title: error.title, detail: error.detail };
  }
  return {
    title: fallbackTitle,
    detail: 'Ocorreu um erro inesperado ao consultar os dados. Tente novamente.',
  };
}

function calcSharePercent(part: number, total: number): number {
  if (!Number.isFinite(part) || !Number.isFinite(total) || total <= 0) {
    return 0;
  }
  return Math.min(100, Math.max(0, (part / total) * 100));
}

function ExecutiveKpiSkeleton() {
  return (
    <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4" aria-busy="true">
      <span className="sr-only" role="status">
        Carregando indicadores executivos...
      </span>
      {Array.from({ length: 4 }).map((_, index) => (
        <div
          key={index}
          className="space-y-2 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]"
        >
          <Skeleton className="h-3.5 w-28" />
          <Skeleton className="h-8 w-24" />
          <Skeleton className="h-3 w-32" />
        </div>
      ))}
    </div>
  );
}

function BreakdownSkeleton() {
  return (
    <div className="grid grid-cols-1 gap-4 lg:grid-cols-2" aria-busy="true">
      {Array.from({ length: 2 }).map((_, index) => (
        <div
          key={index}
          className="space-y-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]"
        >
          <Skeleton className="h-5 w-40" />
          <div className="space-y-3 border-t border-[var(--bb-border)] pt-4">
            <Skeleton className="h-8 w-full" />
            <Skeleton className="h-8 w-full" />
          </div>
        </div>
      ))}
    </div>
  );
}

function TableCardSkeleton({ rows = 4 }: { rows?: number }) {
  return (
    <div className="space-y-3 p-5" aria-busy="true">
      {Array.from({ length: rows }).map((_, index) => (
        <Skeleton key={index} className="h-9 w-full" />
      ))}
    </div>
  );
}

export function GestorDashboardPage() {
  const { usuario } = useAuth();
  const gestorId = usuario?.id;

  const dashboardQuery = useQuery<DashboardGestorResponse>({
    queryKey: ['dashboard', 'gestor', gestorId],
    queryFn: ({ signal }) => getDashboardGestor({ signal }),
  });

  const clientesQuery = useQuery<PaginaResponse<ClienteResponse>>({
    queryKey: ['clientes', 'ativos', gestorId, 0, PREVIEW_PAGE_SIZE],
    queryFn: ({ signal }) =>
      listClientes({ apenasAtivos: true, page: 0, size: PREVIEW_PAGE_SIZE }, { signal }),
  });

  const gestoresQuery = useQuery<PaginaResponse<GestorResponse>>({
    queryKey: ['gestores', 'ativos', gestorId, 0, PREVIEW_PAGE_SIZE],
    queryFn: ({ signal }) =>
      listGestores({ apenasAtivos: true, page: 0, size: PREVIEW_PAGE_SIZE }, { signal }),
  });

  const isAnyFetching =
    dashboardQuery.isFetching || clientesQuery.isFetching || gestoresQuery.isFetching;

  const handleRefreshAll = () => {
    void dashboardQuery.refetch();
    void clientesQuery.refetch();
    void gestoresQuery.refetch();
  };

  const dashboard = dashboardQuery.data;

  const contasByType = new Map(dashboard?.contasPorTipo.map((item) => [item.tipo, item]) ?? []);
  const totalContasForShare =
    dashboard?.totalContasAtivas ??
    dashboard?.contasPorTipo.reduce((sum, item) => sum + item.quantidade, 0) ??
    0;

  const produtosByType = new Map(
    dashboard?.produtosPorTipo.map((item) => [item.tipo, item]) ?? [],
  );
  const totalProdutosForShare =
    dashboard?.totalProdutosAtivos ??
    dashboard?.produtosPorTipo.reduce((sum, item) => sum + item.quantidade, 0) ??
    0;

  return (
    <div className="space-y-8">
      {/* Page Header */}
      <header className="flex flex-wrap items-start justify-between gap-4">
        <div className="min-w-0 space-y-1">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Visão Executiva</h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Indicadores consolidados da operação BigBank
          </p>
        </div>

        <Button
          variant="secondary"
          onClick={handleRefreshAll}
          loading={isAnyFetching}
          leftIcon={<RefreshCw className="h-4 w-4" aria-hidden="true" />}
        >
          {isAnyFetching ? 'Atualizando...' : 'Atualizar'}
        </Button>
      </header>

      {/* Executive KPI Strip */}
      <section aria-label="Indicadores executivos">
        {dashboardQuery.isPending ? (
          <ExecutiveKpiSkeleton />
        ) : dashboardQuery.isError && !dashboard ? (
          <AlertBanner
            variant="error"
            title={getErrorCopy(dashboardQuery.error, 'Erro ao carregar indicadores').title}
            onRetry={() => {
              void dashboardQuery.refetch();
            }}
            retryLabel="Tentar novamente"
          >
            {getErrorCopy(dashboardQuery.error, 'Erro ao carregar indicadores').detail}
          </AlertBanner>
        ) : dashboard ? (
          <div className="space-y-4">
            {dashboardQuery.isError && (
              <AlertBanner
                variant="warning"
                title="Não foi possível atualizar os indicadores"
                onRetry={() => {
                  void dashboardQuery.refetch();
                }}
                retryLabel="Tentar novamente"
              >
                Exibindo a última leitura consolidada disponível.
              </AlertBanner>
            )}

            <div className="grid grid-cols-1 gap-4 sm:grid-cols-2 lg:grid-cols-4">
              <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
                <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Clientes Ativos</p>
                <p className="mt-2 font-display text-2xl font-bold text-[var(--bb-fg-primary)] tabular-nums sm:text-3xl">
                  {dashboard.totalClientesAtivos}
                </p>
                <p className="mt-1 text-xs text-[var(--bb-fg-muted)]">Base com cadastro ativo</p>
              </article>

              <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
                <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Saldo sob Custódia</p>
                <p className="mt-2 font-display text-xl font-bold text-[var(--bb-accent)] tabular-nums sm:text-2xl">
                  {formatBRL(dashboard.saldoTotalSobCustodia)}
                </p>
                <p className="mt-1 text-xs text-[var(--bb-fg-muted)]">Soma das contas ativas</p>
              </article>

              <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
                <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Contas Ativas</p>
                <p className="mt-2 font-display text-2xl font-bold text-[var(--bb-fg-primary)] tabular-nums sm:text-3xl">
                  {dashboard.totalContasAtivas}
                </p>
                <p className="mt-1 text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  {dashboard.totalProdutosAtivos} produtos ativos
                </p>
              </article>

              <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-4 shadow-[var(--bb-shadow-card)] sm:p-5">
                <p className="text-xs font-medium text-[var(--bb-fg-muted)]">Movimentações (24h)</p>
                <p className="mt-2 font-display text-2xl font-bold text-[var(--bb-fg-primary)] tabular-nums sm:text-3xl">
                  {dashboard.transacoesUltimas24h}
                </p>
                <p className="mt-1 text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  Volume bruto: {formatBRL(dashboard.volumeUltimas24h)}
                </p>
              </article>
            </div>
          </div>
        ) : null}
      </section>

      {/* Breakdown Panels */}
      <section aria-label="Distribuição da carteira">
        {dashboardQuery.isPending ? (
          <BreakdownSkeleton />
        ) : dashboard ? (
          <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
            {/* Contas por Tipo */}
            <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]">
              <div className="flex items-baseline justify-between gap-2 pb-4">
                <h2 className="text-base font-bold tracking-tight">Contas por Tipo</h2>
                <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
                  {dashboard.totalContasAtivas} total
                </span>
              </div>

              <div className="space-y-4 border-t border-[var(--bb-border)] pt-4">
                {TIPO_CONTA_ORDER.map((tipo) => {
                  const entry = contasByType.get(tipo);
                  const quantidade = entry?.quantidade ?? 0;
                  const saldoTotal = entry?.saldoTotal ?? 0;
                  const share = calcSharePercent(quantidade, totalContasForShare);
                  const roundedShare = Math.round(share);

                  return (
                    <div key={tipo} className="space-y-1.5">
                      <div className="flex items-baseline justify-between gap-3">
                        <span className="text-sm font-medium text-[var(--bb-fg-primary)]">
                          {TIPO_CONTA_LABEL[tipo]}
                        </span>
                        <div className="flex items-baseline gap-3 text-right tabular-nums">
                          <span className="text-xs text-[var(--bb-fg-muted)]">
                            {quantidade} {quantidade === 1 ? 'conta' : 'contas'}
                          </span>
                          <span className="text-sm font-semibold text-[var(--bb-fg-primary)]">
                            {formatBRL(saldoTotal)}
                          </span>
                        </div>
                      </div>
                      <div
                        role="progressbar"
                        aria-label={`Participação de ${TIPO_CONTA_LABEL[tipo]}`}
                        aria-valuenow={roundedShare}
                        aria-valuemin={0}
                        aria-valuemax={100}
                        className="h-2 w-full overflow-hidden rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)]"
                      >
                        <div
                          className="h-full rounded-[var(--bb-radius-full)] bg-[var(--bb-accent)] transition-all duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]"
                          style={{ width: `${share}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </article>

            {/* Produtos por Tipo */}
            <article className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-5 shadow-[var(--bb-shadow-card)]">
              <div className="flex items-baseline justify-between gap-2 pb-4">
                <h2 className="text-base font-bold tracking-tight">Produtos por Tipo</h2>
                <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
                  {dashboard.totalProdutosAtivos} total
                </span>
              </div>

              <div className="space-y-3.5 border-t border-[var(--bb-border)] pt-4">
                {TIPO_PRODUTO_ORDER.map((tipo) => {
                  const entry = produtosByType.get(tipo);
                  const quantidade = entry?.quantidade ?? 0;
                  const share = calcSharePercent(quantidade, totalProdutosForShare);
                  const roundedShare = Math.round(share);

                  return (
                    <div key={tipo} className="space-y-1.5">
                      <div className="flex items-baseline justify-between gap-3">
                        <span className="text-sm font-medium text-[var(--bb-fg-primary)]">
                          {TIPO_PRODUTO_LABEL[tipo]}
                        </span>
                        <span className="text-sm font-semibold text-[var(--bb-fg-primary)] tabular-nums">
                          {quantidade}{' '}
                          <span className="text-xs font-normal text-[var(--bb-fg-muted)]">
                            ({roundedShare}%)
                          </span>
                        </span>
                      </div>
                      <div
                        role="progressbar"
                        aria-label={`Participação de ${TIPO_PRODUTO_LABEL[tipo]}`}
                        aria-valuenow={roundedShare}
                        aria-valuemin={0}
                        aria-valuemax={100}
                        className="h-2 w-full overflow-hidden rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)]"
                      >
                        <div
                          className="h-full rounded-[var(--bb-radius-full)] bg-[var(--bb-accent-brass)] transition-all duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]"
                          style={{ width: `${share}%` }}
                        />
                      </div>
                    </div>
                  );
                })}
              </div>
            </article>
          </div>
        ) : null}
      </section>

      {/* Preview Tables */}
      <section aria-label="Listagens operacionais" className="grid grid-cols-1 gap-4 xl:grid-cols-2">
        {/* Clientes Ativos */}
        <article className="min-w-0 overflow-hidden rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] shadow-[var(--bb-shadow-card)]">
          <div className="flex flex-wrap items-baseline justify-between gap-2 border-b border-[var(--bb-border)] px-5 py-4">
            <h2 className="text-base font-bold tracking-tight">Clientes Ativos</h2>
            {clientesQuery.data && (
              <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
                Exibindo {clientesQuery.data.itens.length} de {clientesQuery.data.totalElementos}
              </span>
            )}
          </div>

          {clientesQuery.isPending ? (
            <TableCardSkeleton />
          ) : clientesQuery.isError && !clientesQuery.data ? (
            <div className="p-5">
              <AlertBanner
                variant="error"
                title={getErrorCopy(clientesQuery.error, 'Erro ao carregar clientes').title}
                onRetry={() => {
                  void clientesQuery.refetch();
                }}
                retryLabel="Tentar novamente"
              >
                {getErrorCopy(clientesQuery.error, 'Erro ao carregar clientes').detail}
              </AlertBanner>
            </div>
          ) : clientesQuery.data && clientesQuery.data.itens.length === 0 ? (
            <div className="p-5">
              <EmptyState
                icon={Users}
                title="Nenhum cliente ativo"
                description="Não há clientes ativos cadastrados até o momento."
              />
            </div>
          ) : clientesQuery.data ? (
            <>
              {clientesQuery.isError && (
                <div className="border-b border-[var(--bb-border)] p-4">
                  <AlertBanner
                    variant="warning"
                    title="Não foi possível atualizar a lista de clientes"
                    onRetry={() => {
                      void clientesQuery.refetch();
                    }}
                    retryLabel="Tentar novamente"
                  >
                    Exibindo a última leitura disponível.
                  </AlertBanner>
                </div>
              )}
              <div className="hidden overflow-x-auto sm:block">
                <table className="w-full border-collapse text-left text-sm">
                  <thead className="border-b border-[var(--bb-border)] bg-[var(--bb-elevated)] text-xs font-semibold text-[var(--bb-fg-secondary)]">
                    <tr>
                      <th scope="col" className="px-4 py-3">
                        Nome
                      </th>
                      <th scope="col" className="px-4 py-3">
                        CPF
                      </th>
                      <th scope="col" className="px-4 py-3">
                        E-mail
                      </th>
                      <th scope="col" className="px-4 py-3 text-right">
                        Status
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--bb-border)]">
                    {clientesQuery.data.itens.map((cliente) => (
                      <tr
                        key={cliente.id}
                        className="transition-colors hover:bg-[var(--bb-elevated)]/50"
                      >
                        <td className="max-w-[180px] truncate px-4 py-3 font-medium text-[var(--bb-fg-primary)]">
                          {cliente.nome}
                        </td>
                        <td className="px-4 py-3 font-mono text-xs whitespace-nowrap text-[var(--bb-fg-secondary)] tabular-nums">
                          {cliente.cpfFormatado}
                        </td>
                        <td className="max-w-[200px] truncate px-4 py-3 text-xs text-[var(--bb-fg-secondary)]">
                          {cliente.email}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <StatusBadge tone={cliente.ativo ? 'success' : 'neutral'}>
                            {cliente.ativo ? 'Ativo' : 'Inativo'}
                          </StatusBadge>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <ul className="divide-y divide-[var(--bb-border)] sm:hidden">
                {clientesQuery.data.itens.map((cliente) => (
                  <li key={cliente.id} className="space-y-1.5 p-4">
                    <div className="flex items-start justify-between gap-2">
                      <p className="min-w-0 truncate text-sm font-semibold text-[var(--bb-fg-primary)]">
                        {cliente.nome}
                      </p>
                      <StatusBadge tone={cliente.ativo ? 'success' : 'neutral'}>
                        {cliente.ativo ? 'Ativo' : 'Inativo'}
                      </StatusBadge>
                    </div>
                    <p className="font-mono text-xs text-[var(--bb-fg-secondary)] tabular-nums">
                      {cliente.cpfFormatado}
                    </p>
                    <p className="truncate text-xs text-[var(--bb-fg-muted)]">{cliente.email}</p>
                  </li>
                ))}
              </ul>
            </>
          ) : null}
        </article>

        {/* Gestores Ativos */}
        <article className="min-w-0 overflow-hidden rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] shadow-[var(--bb-shadow-card)]">
          <div className="flex flex-wrap items-baseline justify-between gap-2 border-b border-[var(--bb-border)] px-5 py-4">
            <h2 className="text-base font-bold tracking-tight">Gestores Ativos</h2>
            {gestoresQuery.data && (
              <span className="text-xs font-medium text-[var(--bb-fg-muted)] tabular-nums">
                Exibindo {gestoresQuery.data.itens.length} de {gestoresQuery.data.totalElementos}
              </span>
            )}
          </div>

          {gestoresQuery.isPending ? (
            <TableCardSkeleton />
          ) : gestoresQuery.isError && !gestoresQuery.data ? (
            <div className="p-5">
              <AlertBanner
                variant="error"
                title={getErrorCopy(gestoresQuery.error, 'Erro ao carregar gestores').title}
                onRetry={() => {
                  void gestoresQuery.refetch();
                }}
                retryLabel="Tentar novamente"
              >
                {getErrorCopy(gestoresQuery.error, 'Erro ao carregar gestores').detail}
              </AlertBanner>
            </div>
          ) : gestoresQuery.data && gestoresQuery.data.itens.length === 0 ? (
            <div className="p-5">
              <EmptyState
                icon={Shield}
                title="Nenhum gestor ativo"
                description="Não há gestores ativos cadastrados até o momento."
              />
            </div>
          ) : gestoresQuery.data ? (
            <>
              {gestoresQuery.isError && (
                <div className="border-b border-[var(--bb-border)] p-4">
                  <AlertBanner
                    variant="warning"
                    title="Não foi possível atualizar a lista de gestores"
                    onRetry={() => {
                      void gestoresQuery.refetch();
                    }}
                    retryLabel="Tentar novamente"
                  >
                    Exibindo a última leitura disponível.
                  </AlertBanner>
                </div>
              )}
              <div className="hidden overflow-x-auto sm:block">
                <table className="w-full border-collapse text-left text-sm">
                  <thead className="border-b border-[var(--bb-border)] bg-[var(--bb-elevated)] text-xs font-semibold text-[var(--bb-fg-secondary)]">
                    <tr>
                      <th scope="col" className="px-4 py-3">
                        Matrícula
                      </th>
                      <th scope="col" className="px-4 py-3">
                        Nome
                      </th>
                      <th scope="col" className="px-4 py-3">
                        Login
                      </th>
                      <th scope="col" className="px-4 py-3 text-right">
                        Status
                      </th>
                    </tr>
                  </thead>
                  <tbody className="divide-y divide-[var(--bb-border)]">
                    {gestoresQuery.data.itens.map((gestor) => (
                      <tr
                        key={gestor.id}
                        className="transition-colors hover:bg-[var(--bb-elevated)]/50"
                      >
                        <td className="px-4 py-3 font-mono text-xs whitespace-nowrap text-[var(--bb-fg-secondary)] tabular-nums">
                          {gestor.matriculaFuncional}
                        </td>
                        <td className="max-w-[180px] truncate px-4 py-3 font-medium text-[var(--bb-fg-primary)]">
                          {gestor.nome}
                        </td>
                        <td className="max-w-[180px] truncate px-4 py-3 font-mono text-xs text-[var(--bb-fg-secondary)]">
                          {gestor.login}
                        </td>
                        <td className="px-4 py-3 text-right">
                          <StatusBadge tone={gestor.ativo ? 'success' : 'neutral'}>
                            {gestor.ativo ? 'Ativo' : 'Inativo'}
                          </StatusBadge>
                        </td>
                      </tr>
                    ))}
                  </tbody>
                </table>
              </div>

              <ul className="divide-y divide-[var(--bb-border)] sm:hidden">
                {gestoresQuery.data.itens.map((gestor) => (
                  <li key={gestor.id} className="space-y-1.5 p-4">
                    <div className="flex items-start justify-between gap-2">
                      <p className="min-w-0 truncate text-sm font-semibold text-[var(--bb-fg-primary)]">
                        {gestor.nome}
                      </p>
                      <StatusBadge tone={gestor.ativo ? 'success' : 'neutral'}>
                        {gestor.ativo ? 'Ativo' : 'Inativo'}
                      </StatusBadge>
                    </div>
                    <p className="font-mono text-xs text-[var(--bb-fg-secondary)] tabular-nums">
                      Matrícula: {gestor.matriculaFuncional}
                    </p>
                    <p className="truncate font-mono text-xs text-[var(--bb-fg-muted)]">
                      {gestor.login}
                    </p>
                  </li>
                ))}
              </ul>
            </>
          ) : null}
        </article>
      </section>
    </div>
  );
}
