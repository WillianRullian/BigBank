import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  ArrowDownLeft,
  ArrowLeftRight,
  ArrowUpRight,
  Check,
  CheckCircle2,
  Copy,
  FileText,
  Landmark,
  Loader2,
  PiggyBank,
  RefreshCw,
  Search,
  Wallet,
} from 'lucide-react';
import { useCallback, useEffect, useId, useMemo, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import {
  depositar,
  getTitularResumo,
  listContasByCliente,
  sacar,
  transferir,
} from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type {
  ContaResponse,
  TipoConta,
  TitularResumoResponse,
  TransferenciaResponse,
} from '@/api/types';
import {
  AlertBanner,
  Button,
  Drawer,
  EmptyState,
  Input,
  MoneyInput,
  Skeleton,
  StatusBadge,
  parseBrlInput,
  useToast,
} from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';
import {
  formatAccountNumber,
  formatBRL,
  formatDate,
  formatPercent,
} from '@/lib/format';

type OperationKind = 'deposito' | 'saque' | 'transferencia';

interface OperationDrawerState {
  kind: OperationKind;
  initialConta: number | null;
}

interface TransferReceipt {
  transferenciaId: string;
  contaOrigem: number;
  contaDestino: number;
  destinatarioNome: string;
  destinatarioCpf: string;
  valor: number | string;
  descricao: string;
}

const VALID_ACOES: ReadonlySet<string> = new Set<OperationKind>([
  'deposito',
  'saque',
  'transferencia',
]);

const LOOKUP_DEBOUNCE_MS = 350;
const MAX_DESCRICAO_LENGTH = 140;

function parseAcaoParam(raw: string | null): OperationKind | null {
  if (!raw) {
    return null;
  }
  const normalized = raw.trim().toLowerCase();
  return VALID_ACOES.has(normalized) ? (normalized as OperationKind) : null;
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

function parseDestinationAccount(raw: string): number | null {
  const trimmed = raw.trim();
  if (!trimmed) {
    return null;
  }
  // Allow only digits with an optional single check-digit hyphen (e.g. 10002-0).
  if (!/^\d+(-\d)?$/.test(trimmed)) {
    return null;
  }
  const digits = trimmed.replace(/-/g, '');
  if (!digits || !/^\d+$/.test(digits)) {
    return null;
  }
  const parsed = Number(digits);
  return Number.isSafeInteger(parsed) && parsed > 0 ? parsed : null;
}

function getAccountTypeLabel(tipo: TipoConta): string {
  return tipo === 'CONTA_CORRENTE' ? 'Conta Corrente' : 'Conta Poupança';
}

function getErrorCopy(
  error: unknown,
  fallbackTitle = 'Não foi possível concluir a operação',
): { title: string; detail: string; campos?: Record<string, string> } {
  if (error instanceof ApiError) {
    return { title: error.title, detail: error.detail, campos: error.campos };
  }
  return {
    title: fallbackTitle,
    detail: 'Ocorreu um erro inesperado ao comunicar com o servidor. Tente novamente.',
  };
}

function resolveDefaultAccountNumber(
  contasAtivas: ContaResponse[],
  preferred: number | null,
): number | null {
  if (contasAtivas.length === 0) {
    return null;
  }
  if (preferred !== null && contasAtivas.some((c) => c.numeroConta === preferred)) {
    return preferred;
  }
  return contasAtivas[0].numeroConta;
}

function isAbortError(error: unknown): boolean {
  return (error instanceof DOMException || error instanceof Error) && error.name === 'AbortError';
}

function ClientAccountsSkeleton() {
  return (
    <div className="space-y-6" aria-busy="true">
      <span className="sr-only" role="status">
        Carregando suas contas...
      </span>

      <div className="flex flex-wrap items-start justify-between gap-4">
        <div className="space-y-2">
          <Skeleton className="h-8 w-48" />
          <Skeleton className="h-4 w-80 max-w-full" />
        </div>
        <div className="flex flex-wrap items-center gap-2">
          <Skeleton className="h-11 w-28" rounded="md" />
          <Skeleton className="h-11 w-24" rounded="md" />
          <Skeleton className="h-11 w-28" rounded="md" />
          <Skeleton className="h-11 w-28" rounded="md" />
        </div>
      </div>

      <div className="grid grid-cols-1 gap-4 lg:grid-cols-2">
        {Array.from({ length: 2 }).map((_, index) => (
          <div
            key={index}
            className="space-y-5 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)]"
          >
            <div className="flex items-start justify-between gap-3">
              <div className="flex items-center gap-3">
                <Skeleton className="h-10 w-10" rounded="md" />
                <div className="space-y-1.5">
                  <Skeleton className="h-4 w-36" />
                  <Skeleton className="h-3.5 w-24" />
                </div>
              </div>
              <Skeleton className="h-5 w-16" rounded="full" />
            </div>

            <div className="grid grid-cols-2 gap-4 border-t border-[var(--bb-border)] pt-4">
              <Skeleton className="h-11 w-full" />
              <Skeleton className="h-11 w-full" />
              <Skeleton className="h-11 w-full" />
              <Skeleton className="h-11 w-full" />
            </div>

            <div className="flex flex-wrap gap-2 border-t border-[var(--bb-border)] pt-4">
              <Skeleton className="h-11 w-24" rounded="md" />
              <Skeleton className="h-11 w-20" rounded="md" />
              <Skeleton className="h-11 w-24" rounded="md" />
              <Skeleton className="h-11 w-28" rounded="md" />
            </div>
          </div>
        ))}
      </div>
    </div>
  );
}

function AccountMetric({ label, value }: { label: string; value: string }) {
  return (
    <div className="min-w-0 space-y-0.5">
      <dt className="text-xs font-medium text-[var(--bb-fg-muted)]">{label}</dt>
      <dd className="truncate text-sm font-semibold text-[var(--bb-fg-primary)] tabular-nums">
        {value}
      </dd>
    </div>
  );
}

interface AccountCardProps {
  conta: ContaResponse;
  onOpenOperation: (kind: OperationKind, numeroConta: number) => void;
}

function AccountCard({ conta, onOpenOperation }: AccountCardProps) {
  const isCorrente = conta.tipo === 'CONTA_CORRENTE';
  const Icon = isCorrente ? Landmark : PiggyBank;
  const label = getAccountTypeLabel(conta.tipo);
  const formattedNumber = formatAccountNumber(conta.numeroConta);

  return (
    <article className="flex flex-col gap-5 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)]">
      <div className="flex items-start justify-between gap-3">
        <div className="flex min-w-0 items-center gap-3">
          <div className="flex h-10 w-10 shrink-0 items-center justify-center rounded-[var(--bb-radius-md)] bg-[var(--bb-elevated)] text-[var(--bb-accent)]">
            <Icon className="h-5 w-5" aria-hidden="true" />
          </div>
          <div className="min-w-0">
            <h2 className="text-base font-semibold text-[var(--bb-fg-primary)]">{label}</h2>
            <p className="font-mono text-xs text-[var(--bb-fg-muted)] tabular-nums">
              Nº {formattedNumber}
            </p>
          </div>
        </div>

        <StatusBadge tone={conta.ativa ? 'success' : 'neutral'}>
          {conta.ativa ? 'Ativa' : 'Encerrada'}
        </StatusBadge>
      </div>

      <dl className="grid grid-cols-2 gap-x-4 gap-y-4 border-t border-[var(--bb-border)] pt-4">
        <AccountMetric label="Saldo atual" value={formatBRL(conta.saldo)} />
        {isCorrente ? (
          <>
            <AccountMetric
              label="Disponível para saque"
              value={formatBRL(conta.saldoDisponivelParaSaque)}
            />
            <AccountMetric
              label="Cheque especial"
              value={
                conta.limiteChequeEspecial !== null ? formatBRL(conta.limiteChequeEspecial) : '—'
              }
            />
            <AccountMetric
              label="Tarifa mensal"
              value={
                conta.taxaManutencaoMensal !== null ? formatBRL(conta.taxaManutencaoMensal) : '—'
              }
            />
          </>
        ) : (
          <>
            <AccountMetric
              label="Rendimento mensal"
              value={
                conta.taxaRendimentoMensalDecimal !== null
                  ? formatPercent(conta.taxaRendimentoMensalDecimal, true)
                  : '—'
              }
            />
            <AccountMetric
              label="Dia-base"
              value={conta.diaRendimento !== null ? `Dia ${conta.diaRendimento}` : '—'}
            />
            {conta.dataUltimoRendimento && (
              <AccountMetric
                label="Último rendimento"
                value={formatDate(conta.dataUltimoRendimento)}
              />
            )}
          </>
        )}
      </dl>

      <div className="flex flex-wrap items-center gap-2 border-t border-[var(--bb-border)] pt-4">
        <Button
          variant="primary"
          disabled={!conta.ativa}
          onClick={() => onOpenOperation('deposito', conta.numeroConta)}
          leftIcon={<ArrowDownLeft className="h-4 w-4" aria-hidden="true" />}
        >
          Depositar
        </Button>
        <Button
          variant="secondary"
          disabled={!conta.ativa}
          onClick={() => onOpenOperation('saque', conta.numeroConta)}
          leftIcon={<ArrowUpRight className="h-4 w-4" aria-hidden="true" />}
        >
          Sacar
        </Button>
        <Button
          variant="secondary"
          disabled={!conta.ativa}
          onClick={() => onOpenOperation('transferencia', conta.numeroConta)}
          leftIcon={<ArrowLeftRight className="h-4 w-4" aria-hidden="true" />}
        >
          Transferir
        </Button>
        <Link
          to={`/app/extrato?conta=${encodeURIComponent(String(conta.numeroConta))}`}
          className={[
            'inline-flex min-h-[44px] items-center gap-1.5 rounded-[var(--bb-radius-md)]',
            'px-3 py-2 text-sm font-medium text-[var(--bb-accent)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'hover:bg-[var(--bb-accent-soft)] whitespace-nowrap',
          ].join(' ')}
        >
          <FileText className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Ver extrato</span>
        </Link>
      </div>
    </article>
  );
}

interface OperationDrawerProps {
  open: boolean;
  onClose: () => void;
  contasAtivas: ContaResponse[];
  initialConta: number | null;
  onSuccess: () => Promise<void>;
}

function AccountSelectField({
  id,
  label,
  contasAtivas,
  value,
  onChange,
  disabled,
  error,
  showAvailable = false,
}: {
  id: string;
  label: string;
  contasAtivas: ContaResponse[];
  value: number | null;
  onChange: (numeroConta: number) => void;
  disabled?: boolean;
  error?: string;
  showAvailable?: boolean;
}) {
  const errorId = error ? `${id}-error` : undefined;

  return (
    <div className="flex flex-col gap-1.5">
      <label htmlFor={id} className="text-sm font-medium text-[var(--bb-fg-primary)]">
        {label}
      </label>
      <select
        id={id}
        value={value ?? ''}
        disabled={disabled || contasAtivas.length === 0}
        aria-invalid={error ? true : undefined}
        aria-describedby={errorId}
        onChange={(event) => onChange(Number(event.target.value))}
        className={[
          'w-full min-h-[44px] rounded-[var(--bb-radius-md)] border bg-[var(--bb-surface)]',
          'px-3.5 py-2.5 text-sm font-medium text-[var(--bb-fg-primary)] tabular-nums',
          'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
          'disabled:cursor-not-allowed disabled:bg-[var(--bb-elevated)] disabled:opacity-70',
          error
            ? 'border-[var(--bb-danger)] focus-visible:outline-[var(--bb-danger)]'
            : 'border-[var(--bb-border-strong)] hover:border-[var(--bb-fg-muted)]',
        ].join(' ')}
      >
        {contasAtivas.map((conta) => {
          const typeLabel = getAccountTypeLabel(conta.tipo);
          const numberLabel = formatAccountNumber(conta.numeroConta);
          const balanceValue = showAvailable ? conta.saldoDisponivelParaSaque : conta.saldo;
          const balanceLabel = showAvailable ? 'Disp.' : 'Saldo';
          return (
            <option key={conta.id} value={conta.numeroConta}>
              {`${typeLabel} • ${numberLabel} (${balanceLabel}: ${formatBRL(balanceValue)})`}
            </option>
          );
        })}
      </select>
      {error && (
        <p id={errorId} role="alert" className="text-xs font-medium text-[var(--bb-danger)]">
          {error}
        </p>
      )}
    </div>
  );
}

function DepositDrawer({
  open,
  onClose,
  contasAtivas,
  initialConta,
  onSuccess,
}: OperationDrawerProps) {
  const { notify } = useToast();
  const selectId = useId();
  const formId = useId();

  const [selectedConta, setSelectedConta] = useState<number | null>(null);
  const [valorInput, setValorInput] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [bannerError, setBannerError] = useState<{ title: string; detail: string } | null>(null);

  const contasAtivasRef = useRef(contasAtivas);
  contasAtivasRef.current = contasAtivas;

  useEffect(() => {
    if (!open) {
      return;
    }
    setSelectedConta(resolveDefaultAccountNumber(contasAtivasRef.current, initialConta));
    setValorInput('');
    setFieldErrors({});
    setBannerError(null);
  }, [open, initialConta]);

  const mutation = useMutation({
    mutationFn: ({ numeroConta, valor }: { numeroConta: number; valor: number }) =>
      depositar(numeroConta, { valor }),
    onSuccess: async (updatedConta, variables) => {
      await onSuccess();
      notify({
        tone: 'success',
        title: 'Depósito realizado',
        description: `${formatBRL(variables.valor)} creditado na conta ${formatAccountNumber(updatedConta.numeroConta)}.`,
      });
      onClose();
    },
    onError: (error) => {
      const parsed = getErrorCopy(error, 'Falha ao realizar depósito');
      if (parsed.campos) {
        setFieldErrors(parsed.campos);
      }
      setBannerError({ title: parsed.title, detail: parsed.detail });
    },
  });

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setBannerError(null);

    const errors: Record<string, string> = {};
    if (selectedConta === null) {
      errors.numeroConta = 'Selecione uma conta ativa.';
    }

    const parsedValor = parseBrlInput(valorInput);
    if (parsedValor === null || parsedValor <= 0) {
      errors.valor = 'Informe um valor de depósito maior que R$ 0,00.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0 || selectedConta === null || parsedValor === null) {
      return;
    }

    mutation.mutate({ numeroConta: selectedConta, valor: parsedValor });
  };

  return (
    <Drawer
      open={open}
      onClose={() => {
        if (!mutation.isPending) {
          onClose();
        }
      }}
      title="Depositar"
      subtitle="Credite um valor diretamente em uma de suas contas ativas."
      footer={
        <div className="flex items-center justify-end gap-2">
          <Button variant="secondary" onClick={onClose} disabled={mutation.isPending}>
            Cancelar
          </Button>
          <Button type="submit" form={formId} loading={mutation.isPending}>
            Confirmar depósito
          </Button>
        </div>
      }
    >
      <form id={formId} onSubmit={handleSubmit} noValidate className="space-y-5">
        {bannerError && (
          <AlertBanner variant="error" title={bannerError.title}>
            {bannerError.detail}
          </AlertBanner>
        )}

        <AccountSelectField
          id={selectId}
          label="Conta de destino"
          contasAtivas={contasAtivas}
          value={selectedConta}
          onChange={setSelectedConta}
          disabled={mutation.isPending}
          error={fieldErrors.numeroConta}
        />

        <MoneyInput
          label="Valor do depósito"
          name="valor"
          value={valorInput}
          onChange={(next) => {
            setValorInput(next);
            if (fieldErrors.valor) {
              setFieldErrors((prev) => ({ ...prev, valor: '' }));
            }
          }}
          error={fieldErrors.valor || undefined}
          hint="Exemplo: 1.500,00"
          disabled={mutation.isPending}
          autoFocus
        />
      </form>
    </Drawer>
  );
}

function WithdrawDrawer({
  open,
  onClose,
  contasAtivas,
  initialConta,
  onSuccess,
}: OperationDrawerProps) {
  const { notify } = useToast();
  const selectId = useId();
  const formId = useId();

  const [selectedConta, setSelectedConta] = useState<number | null>(null);
  const [valorInput, setValorInput] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [bannerError, setBannerError] = useState<{ title: string; detail: string } | null>(null);

  const contasAtivasRef = useRef(contasAtivas);
  contasAtivasRef.current = contasAtivas;

  useEffect(() => {
    if (!open) {
      return;
    }
    setSelectedConta(resolveDefaultAccountNumber(contasAtivasRef.current, initialConta));
    setValorInput('');
    setFieldErrors({});
    setBannerError(null);
  }, [open, initialConta]);

  const activeConta = useMemo(
    () => contasAtivas.find((c) => c.numeroConta === selectedConta) ?? null,
    [contasAtivas, selectedConta],
  );

  const mutation = useMutation({
    mutationFn: ({ numeroConta, valor }: { numeroConta: number; valor: number }) =>
      sacar(numeroConta, { valor }),
    onSuccess: async (updatedConta, variables) => {
      await onSuccess();
      notify({
        tone: 'success',
        title: 'Saque realizado',
        description: `${formatBRL(variables.valor)} debitado da conta ${formatAccountNumber(updatedConta.numeroConta)}.`,
      });
      onClose();
    },
    onError: (error) => {
      const parsed = getErrorCopy(error, 'Falha ao realizar saque');
      if (parsed.campos) {
        setFieldErrors(parsed.campos);
      }
      setBannerError({ title: parsed.title, detail: parsed.detail });
    },
  });

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setBannerError(null);

    const errors: Record<string, string> = {};
    if (selectedConta === null) {
      errors.numeroConta = 'Selecione uma conta ativa.';
    }

    const parsedValor = parseBrlInput(valorInput);
    if (parsedValor === null || parsedValor <= 0) {
      errors.valor = 'Informe um valor de saque maior que R$ 0,00.';
    }

    setFieldErrors(errors);
    if (Object.keys(errors).length > 0 || selectedConta === null || parsedValor === null) {
      return;
    }

    mutation.mutate({ numeroConta: selectedConta, valor: parsedValor });
  };

  return (
    <Drawer
      open={open}
      onClose={() => {
        if (!mutation.isPending) {
          onClose();
        }
      }}
      title="Sacar"
      subtitle="Retire valores respeitando o saldo disponível para saque."
      footer={
        <div className="flex items-center justify-end gap-2">
          <Button variant="secondary" onClick={onClose} disabled={mutation.isPending}>
            Cancelar
          </Button>
          <Button type="submit" form={formId} loading={mutation.isPending}>
            Confirmar saque
          </Button>
        </div>
      }
    >
      <form id={formId} onSubmit={handleSubmit} noValidate className="space-y-5">
        {bannerError && (
          <AlertBanner variant="error" title={bannerError.title}>
            {bannerError.detail}
          </AlertBanner>
        )}

        <AccountSelectField
          id={selectId}
          label="Conta de origem"
          contasAtivas={contasAtivas}
          value={selectedConta}
          onChange={setSelectedConta}
          disabled={mutation.isPending}
          error={fieldErrors.numeroConta}
          showAvailable
        />

        {activeConta && (
          <div className="space-y-1.5 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-elevated)] px-4 py-3">
            <div className="flex items-center justify-between gap-2 text-sm">
              <span className="text-[var(--bb-fg-secondary)]">Disponível para saque</span>
              <span className="font-semibold text-[var(--bb-fg-primary)] tabular-nums">
                {formatBRL(activeConta.saldoDisponivelParaSaque)}
              </span>
            </div>
            {activeConta.tipo === 'CONTA_CORRENTE' && (
              <p className="text-xs text-[var(--bb-fg-muted)]">
                Saques em conta corrente possuem tarifa de 0,2%.
              </p>
            )}
          </div>
        )}

        <MoneyInput
          label="Valor do saque"
          name="valor"
          value={valorInput}
          onChange={(next) => {
            setValorInput(next);
            if (fieldErrors.valor) {
              setFieldErrors((prev) => ({ ...prev, valor: '' }));
            }
          }}
          error={fieldErrors.valor || undefined}
          hint="Exemplo: 250,00"
          disabled={mutation.isPending}
          autoFocus
        />
      </form>
    </Drawer>
  );
}

type LookupStatus = 'idle' | 'loading' | 'verified' | 'error';

function TransferDrawer({
  open,
  onClose,
  contasAtivas,
  initialConta,
  onSuccess,
}: OperationDrawerProps) {
  const { notify } = useToast();
  const originSelectId = useId();
  const destInputId = useId();
  const formId = useId();

  const [contaOrigem, setContaOrigem] = useState<number | null>(null);
  const [contaDestinoRaw, setContaDestinoRaw] = useState('');
  const [valorInput, setValorInput] = useState('');
  const [descricao, setDescricao] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [bannerError, setBannerError] = useState<{ title: string; detail: string } | null>(null);

  const [lookupStatus, setLookupStatus] = useState<LookupStatus>('idle');
  const [titular, setTitular] = useState<TitularResumoResponse | null>(null);
  const [lookupError, setLookupError] = useState<string | null>(null);

  const [receipt, setReceipt] = useState<TransferReceipt | null>(null);
  const [copiedId, setCopiedId] = useState(false);

  const debounceRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  const abortRef = useRef<AbortController | null>(null);
  const lookupSeqRef = useRef(0);
  const copyResetRef = useRef<ReturnType<typeof setTimeout> | null>(null);

  const cancelLookup = useCallback(() => {
    if (debounceRef.current !== null) {
      clearTimeout(debounceRef.current);
      debounceRef.current = null;
    }
    if (abortRef.current) {
      abortRef.current.abort();
      abortRef.current = null;
    }
    lookupSeqRef.current += 1;
  }, []);

  const contasAtivasRef = useRef(contasAtivas);
  contasAtivasRef.current = contasAtivas;

  const resetForm = useCallback(
    (preferredOrigem: number | null) => {
      cancelLookup();
      setContaOrigem(resolveDefaultAccountNumber(contasAtivasRef.current, preferredOrigem));
      setContaDestinoRaw('');
      setValorInput('');
      setDescricao('');
      setFieldErrors({});
      setBannerError(null);
      setLookupStatus('idle');
      setTitular(null);
      setLookupError(null);
      setReceipt(null);
      setCopiedId(false);
    },
    [cancelLookup],
  );

  useEffect(() => {
    if (!open) {
      cancelLookup();
      return;
    }
    resetForm(initialConta);
  }, [open, initialConta, resetForm, cancelLookup]);

  useEffect(() => {
    return () => {
      cancelLookup();
      if (copyResetRef.current !== null) {
        clearTimeout(copyResetRef.current);
      }
    };
  }, [cancelLookup]);

  const executeLookup = useCallback(
    async (numero: number, currentOrigem: number | null) => {
      cancelLookup();

      if (currentOrigem !== null && numero === currentOrigem) {
        setTitular(null);
        setLookupStatus('error');
        setLookupError('A conta de destino deve ser diferente da conta de origem.');
        return;
      }

      const seq = lookupSeqRef.current;
      const controller = new AbortController();
      abortRef.current = controller;

      setLookupStatus('loading');
      setTitular(null);
      setLookupError(null);

      try {
        const result = await getTitularResumo(numero, { signal: controller.signal });
        if (controller.signal.aborted || seq !== lookupSeqRef.current) {
          return;
        }
        if (!result.ativa) {
          setTitular(result);
          setLookupStatus('error');
          setLookupError('Esta conta está encerrada e não pode receber transferências.');
          return;
        }
        setTitular(result);
        setLookupStatus('verified');
        setLookupError(null);
      } catch (error) {
        if (controller.signal.aborted || isAbortError(error) || seq !== lookupSeqRef.current) {
          return;
        }
        setTitular(null);
        setLookupStatus('error');
        if (error instanceof ApiError && error.status === 404) {
          setLookupError('Conta de destino não encontrada. Verifique o número digitado.');
        } else if (error instanceof ApiError) {
          setLookupError(error.detail);
        } else {
          setLookupError('Não foi possível verificar o titular da conta.');
        }
      } finally {
        if (abortRef.current === controller) {
          abortRef.current = null;
        }
      }
    },
    [cancelLookup],
  );

  // Debounced lookup when destination account number or origin account changes.
  useEffect(() => {
    if (!open || receipt !== null) {
      return;
    }

    cancelLookup();
    setTitular(null);
    setLookupStatus('idle');
    setLookupError(null);

    const trimmed = contaDestinoRaw.trim();
    if (!trimmed) {
      return;
    }

    const numero = parseDestinationAccount(trimmed);
    if (numero === null) {
      setTitular(null);
      setLookupStatus('error');
      setLookupError('Informe um número de conta válido.');
      return;
    }

    if (contaOrigem !== null && numero === contaOrigem) {
      setTitular(null);
      setLookupStatus('error');
      setLookupError('A conta de destino deve ser diferente da conta de origem.');
      return;
    }

    debounceRef.current = setTimeout(() => {
      debounceRef.current = null;
      void executeLookup(numero, contaOrigem);
    }, LOOKUP_DEBOUNCE_MS);

    return () => {
      if (debounceRef.current !== null) {
        clearTimeout(debounceRef.current);
        debounceRef.current = null;
      }
    };
  }, [open, receipt, contaDestinoRaw, contaOrigem, cancelLookup, executeLookup]);

  const handleManualVerify = () => {
    const numero = parseDestinationAccount(contaDestinoRaw);
    if (numero === null) {
      setTitular(null);
      setLookupStatus('error');
      setLookupError('Informe um número de conta válido.');
      return;
    }
    void executeLookup(numero, contaOrigem);
  };

  const mutation = useMutation({
    mutationFn: (payload: {
      contaOrigem: number;
      contaDestino: number;
      valor: number;
      descricao: string;
    }) => transferir(payload),
    onSuccess: (response: TransferenciaResponse, variables) => {
      const destinatarioNome =
        titular?.nomeTitular ?? `Conta ${formatAccountNumber(variables.contaDestino)}`;
      const destinatarioCpf = titular?.cpfMascarado ?? '';
      setReceipt({
        transferenciaId: response.transferenciaId,
        contaOrigem: response.contaOrigem,
        contaDestino: response.contaDestino,
        destinatarioNome,
        destinatarioCpf,
        valor: response.valor,
        descricao: variables.descricao,
      });
      notify({
        tone: 'success',
        title: 'Transferência realizada',
        description: `${formatBRL(response.valor)} enviado para ${destinatarioNome}.`,
      });
      void onSuccess();
    },
    onError: (error) => {
      const parsed = getErrorCopy(error, 'Falha ao realizar transferência');
      if (parsed.campos) {
        setFieldErrors(parsed.campos);
      }
      setBannerError({ title: parsed.title, detail: parsed.detail });
    },
  });

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setBannerError(null);

    const errors: Record<string, string> = {};
    if (contaOrigem === null) {
      errors.contaOrigem = 'Selecione uma conta de origem ativa.';
    }

    const numeroDestino = parseDestinationAccount(contaDestinoRaw);
    if (numeroDestino === null) {
      errors.contaDestino = 'Informe um número de conta de destino válido.';
    } else if (contaOrigem !== null && numeroDestino === contaOrigem) {
      errors.contaDestino = 'A conta de destino deve ser diferente da conta de origem.';
    } else if (lookupStatus !== 'verified' || !titular || titular.numeroConta !== numeroDestino) {
      errors.contaDestino =
        lookupError ?? 'Verifique os dados do titular da conta de destino antes de transferir.';
    }

    const parsedValor = parseBrlInput(valorInput);
    if (parsedValor === null || parsedValor <= 0) {
      errors.valor = 'Informe um valor de transferência maior que R$ 0,00.';
    }

    const trimmedDescricao = descricao.trim();
    if (!trimmedDescricao) {
      errors.descricao = 'Informe uma descrição para a transferência.';
    } else if (trimmedDescricao.length > MAX_DESCRICAO_LENGTH) {
      errors.descricao = `A descrição deve ter no máximo ${MAX_DESCRICAO_LENGTH} caracteres.`;
    }

    setFieldErrors(errors);
    if (
      Object.keys(errors).length > 0 ||
      contaOrigem === null ||
      numeroDestino === null ||
      parsedValor === null
    ) {
      return;
    }

    mutation.mutate({
      contaOrigem,
      contaDestino: numeroDestino,
      valor: parsedValor,
      descricao: trimmedDescricao,
    });
  };

  const handleCopyId = async () => {
    if (!receipt) {
      return;
    }

    let copied = false;
    try {
      if (navigator.clipboard?.writeText) {
        await navigator.clipboard.writeText(receipt.transferenciaId);
        copied = true;
      }
    } catch {
      copied = false;
    }

    if (!copied) {
      const textarea = document.createElement('textarea');
      try {
        textarea.value = receipt.transferenciaId;
        textarea.setAttribute('readonly', '');
        textarea.style.position = 'fixed';
        textarea.style.top = '-9999px';
        textarea.style.left = '-9999px';
        textarea.style.opacity = '0';
        document.body.appendChild(textarea);
        textarea.focus();
        textarea.select();
        copied = document.execCommand('copy');
      } catch {
        copied = false;
      } finally {
        textarea.remove();
      }
    }

    if (copied) {
      setCopiedId(true);
      if (copyResetRef.current !== null) {
        clearTimeout(copyResetRef.current);
      }
      copyResetRef.current = setTimeout(() => {
        setCopiedId(false);
        copyResetRef.current = null;
      }, 2500);
      return;
    }

    notify({
      tone: 'error',
      title: 'Não foi possível copiar o ID',
      description: 'Selecione e copie o código manualmente.',
    });
  };

  const isReceiptView = receipt !== null;

  return (
    <Drawer
      open={open}
      onClose={() => {
        if (!mutation.isPending) {
          onClose();
        }
      }}
      title={isReceiptView ? 'Comprovante de Transferência' : 'Transferência Atômica'}
      subtitle={
        isReceiptView
          ? 'Operação registrada com sucesso entre as contas informadas.'
          : 'Envie valores instantaneamente com verificação prévia do destinatário.'
      }
      footer={
        isReceiptView ? (
          <div className="flex items-center justify-end gap-2">
            <Button variant="secondary" onClick={() => resetForm(contaOrigem)}>
              Nova transferência
            </Button>
            <Button variant="primary" onClick={onClose}>
              Concluir
            </Button>
          </div>
        ) : (
          <div className="flex items-center justify-end gap-2">
            <Button variant="secondary" onClick={onClose} disabled={mutation.isPending}>
              Cancelar
            </Button>
            <Button type="submit" form={formId} loading={mutation.isPending}>
              Confirmar transferência
            </Button>
          </div>
        )
      }
    >
      {isReceiptView && receipt ? (
        <div className="space-y-5">
          <div className="flex items-center gap-3 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-success-soft)] px-4 py-3">
            <CheckCircle2 className="h-5 w-5 shrink-0 text-[var(--bb-success)]" aria-hidden="true" />
            <div className="min-w-0">
              <p className="text-sm font-semibold text-[var(--bb-fg-primary)]">
                Transferência concluída
              </p>
              <p className="text-xs text-[var(--bb-fg-secondary)]">
                Os saldos das contas foram atualizados imediatamente.
              </p>
            </div>
          </div>

          <div className="space-y-2 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-elevated)] p-4">
            <p className="text-xs font-medium text-[var(--bb-fg-muted)]">
              ID da transferência
            </p>
            <div className="flex items-center justify-between gap-2">
              <code className="min-w-0 break-all font-mono text-xs font-medium text-[var(--bb-fg-primary)]">
                {receipt.transferenciaId}
              </code>
              <Button
                variant="secondary"
                size="sm"
                onClick={() => {
                  void handleCopyId();
                }}
                className="min-h-[44px] shrink-0"
                leftIcon={
                  copiedId ? (
                    <Check className="h-3.5 w-3.5 text-[var(--bb-success)]" aria-hidden="true" />
                  ) : (
                    <Copy className="h-3.5 w-3.5" aria-hidden="true" />
                  )
                }
              >
                {copiedId ? 'ID copiado' : 'Copiar ID'}
              </Button>
            </div>
            <span className="sr-only" aria-live="polite">
              {copiedId ? 'ID da transferência copiado para a área de transferência.' : ''}
            </span>
          </div>

          <dl className="divide-y divide-[var(--bb-border)] border-t border-b border-[var(--bb-border)] text-sm">
            <div className="flex items-center justify-between gap-4 py-3">
              <dt className="text-[var(--bb-fg-muted)]">Valor transferido</dt>
              <dd className="font-display text-base font-bold text-[var(--bb-fg-primary)] tabular-nums">
                {formatBRL(receipt.valor)}
              </dd>
            </div>
            <div className="flex items-center justify-between gap-4 py-3">
              <dt className="text-[var(--bb-fg-muted)]">Conta de origem</dt>
              <dd className="font-mono font-medium text-[var(--bb-fg-primary)] tabular-nums">
                {formatAccountNumber(receipt.contaOrigem)}
              </dd>
            </div>
            <div className="flex items-start justify-between gap-4 py-3">
              <dt className="text-[var(--bb-fg-muted)]">Destinatário</dt>
              <dd className="min-w-0 text-right">
                <p className="font-semibold text-[var(--bb-fg-primary)]">
                  {receipt.destinatarioNome}
                </p>
                <p className="font-mono text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  Conta {formatAccountNumber(receipt.contaDestino)}
                  {receipt.destinatarioCpf ? ` • CPF ${receipt.destinatarioCpf}` : ''}
                </p>
              </dd>
            </div>
            <div className="flex items-start justify-between gap-4 py-3">
              <dt className="text-[var(--bb-fg-muted)]">Descrição</dt>
              <dd className="max-w-[240px] break-words text-right text-[var(--bb-fg-secondary)]">
                {receipt.descricao}
              </dd>
            </div>
          </dl>
        </div>
      ) : (
        <form id={formId} onSubmit={handleSubmit} noValidate className="space-y-5">
          {bannerError && (
            <AlertBanner variant="error" title={bannerError.title}>
              {bannerError.detail}
            </AlertBanner>
          )}

          <AccountSelectField
            id={originSelectId}
            label="Conta de origem"
            contasAtivas={contasAtivas}
            value={contaOrigem}
            onChange={(next) => {
              setContaOrigem(next);
              if (fieldErrors.contaOrigem) {
                setFieldErrors((prev) => ({ ...prev, contaOrigem: '' }));
              }
            }}
            disabled={mutation.isPending}
            error={fieldErrors.contaOrigem}
            showAvailable
          />

          <div className="space-y-2">
            <div className="flex flex-col gap-1.5">
              <label
                htmlFor={destInputId}
                className="text-sm font-medium text-[var(--bb-fg-primary)]"
              >
                Número da conta de destino
              </label>
              <div className="flex items-stretch gap-2">
                <input
                  id={destInputId}
                  name="contaDestino"
                  type="text"
                  inputMode="numeric"
                  autoComplete="off"
                  data-autofocus="true"
                  disabled={mutation.isPending}
                  value={contaDestinoRaw}
                  placeholder="Ex: 100020"
                  aria-invalid={fieldErrors.contaDestino ? true : undefined}
                  aria-describedby={
                    fieldErrors.contaDestino ? `${destInputId}-error` : undefined
                  }
                  onChange={(event) => {
                    setContaDestinoRaw(event.target.value);
                    if (fieldErrors.contaDestino) {
                      setFieldErrors((prev) => ({ ...prev, contaDestino: '' }));
                    }
                  }}
                  className={[
                    'min-h-[44px] min-w-0 flex-1 rounded-[var(--bb-radius-md)] border bg-[var(--bb-surface)]',
                    'px-3.5 py-2.5 font-mono text-sm text-[var(--bb-fg-primary)] tabular-nums',
                    'placeholder:font-sans placeholder:text-[var(--bb-fg-muted)]',
                    'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                    'disabled:cursor-not-allowed disabled:bg-[var(--bb-elevated)] disabled:opacity-70',
                    fieldErrors.contaDestino
                      ? 'border-[var(--bb-danger)] focus-visible:outline-[var(--bb-danger)]'
                      : 'border-[var(--bb-border-strong)] hover:border-[var(--bb-fg-muted)]',
                  ].join(' ')}
                />
                <Button
                  variant="secondary"
                  disabled={mutation.isPending || lookupStatus === 'loading'}
                  onClick={handleManualVerify}
                  leftIcon={<Search className="h-4 w-4" aria-hidden="true" />}
                >
                  Verificar
                </Button>
              </div>
              {fieldErrors.contaDestino && (
                <p
                  id={`${destInputId}-error`}
                  role="alert"
                  className="text-xs font-medium text-[var(--bb-danger)]"
                >
                  {fieldErrors.contaDestino}
                </p>
              )}
            </div>

            {lookupStatus === 'loading' && (
              <div
                role="status"
                className="flex items-center gap-2 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-elevated)] px-3.5 py-3 text-xs text-[var(--bb-fg-secondary)]"
              >
                <Loader2 className="h-4 w-4 shrink-0 animate-spin text-[var(--bb-accent)]" aria-hidden="true" />
                <span>Consultando titular da conta...</span>
              </div>
            )}

            {lookupStatus === 'verified' && titular && (
              <div
                role="status"
                className="space-y-1 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-elevated)] px-4 py-3"
              >
                <div className="flex items-center justify-between gap-2">
                  <p className="truncate text-sm font-semibold text-[var(--bb-fg-primary)]">
                    {titular.nomeTitular}
                  </p>
                  <StatusBadge tone="success">Verificado</StatusBadge>
                </div>
                <p className="text-xs text-[var(--bb-fg-secondary)]">
                  {getAccountTypeLabel(titular.tipo)} •{' '}
                  <span className="font-mono tabular-nums">
                    #{formatAccountNumber(titular.numeroConta)}
                  </span>
                </p>
                <p className="font-mono text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  CPF {titular.cpfMascarado}
                </p>
              </div>
            )}

            {lookupStatus === 'error' && lookupError && (
              <div
                role="alert"
                className="rounded-[var(--bb-radius-md)] border border-[var(--bb-danger)]/30 bg-[var(--bb-danger-soft)] px-3.5 py-2.5 text-xs font-medium text-[var(--bb-danger)]"
              >
                {lookupError}
              </div>
            )}
          </div>

          <MoneyInput
            label="Valor da transferência"
            name="valor"
            value={valorInput}
            onChange={(next) => {
              setValorInput(next);
              if (fieldErrors.valor) {
                setFieldErrors((prev) => ({ ...prev, valor: '' }));
              }
            }}
            error={fieldErrors.valor || undefined}
            hint="Exemplo: 500,00"
            disabled={mutation.isPending}
          />

          <Input
            label="Descrição"
            name="descricao"
            value={descricao}
            maxLength={MAX_DESCRICAO_LENGTH}
            placeholder="Ex: Aluguel do mês"
            required
            disabled={mutation.isPending}
            error={fieldErrors.descricao || undefined}
            hint={`${descricao.length}/${MAX_DESCRICAO_LENGTH} caracteres`}
            onChange={(event) => {
              setDescricao(event.target.value);
              if (fieldErrors.descricao) {
                setFieldErrors((prev) => ({ ...prev, descricao: '' }));
              }
            }}
          />
        </form>
      )}
    </Drawer>
  );
}

export function ClientAccountsPage() {
  const { usuario } = useAuth();
  const queryClient = useQueryClient();
  const [searchParams, setSearchParams] = useSearchParams();
  const [activeDrawer, setActiveDrawer] = useState<OperationDrawerState | null>(null);

  const clienteId = usuario?.id ?? '';

  const contasQuery = useQuery<ContaResponse[]>({
    queryKey: ['contas', 'cliente', clienteId],
    queryFn: ({ signal }) => listContasByCliente(clienteId, { signal }),
    enabled: clienteId.length > 0,
  });

  const contas = contasQuery.data ?? [];
  const contasAtivas = useMemo(() => contas.filter((conta) => conta.ativa), [contas]);
  const hasActiveAccounts = contasAtivas.length > 0;

  // Open drawer when URL contains ?acao=deposito|saque|transferencia(&conta=1001).
  const acaoParam = parseAcaoParam(searchParams.get('acao'));
  const contaParam = parseContaParam(searchParams.get('conta'));

  useEffect(() => {
    if (!acaoParam || !hasActiveAccounts) {
      return;
    }
    setActiveDrawer({ kind: acaoParam, initialConta: contaParam });
  }, [acaoParam, contaParam, hasActiveAccounts]);

  const handleOpenOperation = useCallback(
    (kind: OperationKind, numeroConta: number | null = null) => {
      if (!hasActiveAccounts) {
        return;
      }
      setActiveDrawer({ kind, initialConta: numeroConta });
    },
    [hasActiveAccounts],
  );

  const handleCloseDrawer = useCallback(() => {
    setActiveDrawer(null);
    if (searchParams.has('acao') || searchParams.has('conta')) {
      const nextParams = new URLSearchParams(searchParams);
      nextParams.delete('acao');
      nextParams.delete('conta');
      setSearchParams(nextParams, { replace: true });
    }
  }, [searchParams, setSearchParams]);

  const invalidateAfterOperation = useCallback(async () => {
    await Promise.all([
      queryClient.invalidateQueries({ queryKey: ['contas', 'cliente', clienteId] }),
      queryClient.invalidateQueries({ queryKey: ['dashboard', 'cliente', clienteId] }),
      queryClient.invalidateQueries({ queryKey: ['extrato', clienteId] }),
    ]);
  }, [queryClient, clienteId]);

  if (contasQuery.isPending) {
    return <ClientAccountsSkeleton />;
  }

  if (contasQuery.isError && !contasQuery.data) {
    const { title, detail } = getErrorCopy(contasQuery.error, 'Não foi possível carregar as contas');
    return (
      <div className="space-y-6">
        <div className="space-y-1">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Minhas Contas</h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte saldos e realize depósitos, saques e transferências
          </p>
        </div>

        <AlertBanner
          variant="error"
          title={title}
          onRetry={() => {
            void contasQuery.refetch();
          }}
          retryLabel="Tentar novamente"
        >
          {detail}
        </AlertBanner>
      </div>
    );
  }

  return (
    <div className="space-y-6">
      <header className="flex flex-col gap-4 lg:flex-row lg:items-start lg:justify-between">
        <div className="min-w-0 space-y-1">
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">Minhas Contas</h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte saldos e realize depósitos, saques e transferências
          </p>
        </div>

        <div className="flex flex-wrap items-center gap-2">
          <Button
            variant="primary"
            disabled={!hasActiveAccounts}
            onClick={() => handleOpenOperation('deposito')}
            leftIcon={<ArrowDownLeft className="h-4 w-4" aria-hidden="true" />}
          >
            Depositar
          </Button>
          <Button
            variant="secondary"
            disabled={!hasActiveAccounts}
            onClick={() => handleOpenOperation('saque')}
            leftIcon={<ArrowUpRight className="h-4 w-4" aria-hidden="true" />}
          >
            Sacar
          </Button>
          <Button
            variant="secondary"
            disabled={!hasActiveAccounts}
            onClick={() => handleOpenOperation('transferencia')}
            leftIcon={<ArrowLeftRight className="h-4 w-4" aria-hidden="true" />}
          >
            Transferir
          </Button>
          <Button
            variant="ghost"
            onClick={() => {
              void contasQuery.refetch();
            }}
            loading={contasQuery.isFetching}
            leftIcon={<RefreshCw className="h-4 w-4" aria-hidden="true" />}
            aria-label="Atualizar contas"
          >
            {contasQuery.isFetching ? 'Atualizando...' : 'Atualizar'}
          </Button>
        </div>
      </header>

      {contasQuery.isError && (
        <AlertBanner
          variant="warning"
          title="Não foi possível atualizar as contas"
          onRetry={() => {
            void contasQuery.refetch();
          }}
          retryLabel="Tentar novamente"
        >
          Exibindo a última leitura disponível em tela.
        </AlertBanner>
      )}

      {contas.length === 0 ? (
        <EmptyState
          icon={Wallet}
          title="Nenhuma conta cadastrada"
          description="Você ainda não possui contas bancárias vinculadas ao seu perfil para realizar movimentações."
        />
      ) : (
        <section aria-label="Lista de contas" className="grid grid-cols-1 gap-4 lg:grid-cols-2">
          {contas.map((conta) => (
            <AccountCard
              key={conta.id}
              conta={conta}
              onOpenOperation={(kind, num) => handleOpenOperation(kind, num)}
            />
          ))}
        </section>
      )}

      <DepositDrawer
        open={activeDrawer?.kind === 'deposito'}
        onClose={handleCloseDrawer}
        contasAtivas={contasAtivas}
        initialConta={activeDrawer?.kind === 'deposito' ? activeDrawer.initialConta : null}
        onSuccess={invalidateAfterOperation}
      />

      <WithdrawDrawer
        open={activeDrawer?.kind === 'saque'}
        onClose={handleCloseDrawer}
        contasAtivas={contasAtivas}
        initialConta={activeDrawer?.kind === 'saque' ? activeDrawer.initialConta : null}
        onSuccess={invalidateAfterOperation}
      />

      <TransferDrawer
        open={activeDrawer?.kind === 'transferencia'}
        onClose={handleCloseDrawer}
        contasAtivas={contasAtivas}
        initialConta={activeDrawer?.kind === 'transferencia' ? activeDrawer.initialConta : null}
        onSuccess={invalidateAfterOperation}
      />
    </div>
  );
}
