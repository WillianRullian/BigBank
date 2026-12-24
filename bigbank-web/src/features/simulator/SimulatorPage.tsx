import { ArrowLeft, Calculator, RefreshCw } from 'lucide-react';
import { useCallback, useEffect, useRef, useState } from 'react';
import { Link } from 'react-router-dom';
import { simulateLoan } from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type { SimulacaoEmprestimoDto } from '@/api/types';
import { BigBankBrand } from '@/components/layout/BigBankBrand';
import { AlertBanner, Button, Input, Skeleton, StatusBadge, ThemeToggle } from '@/components/ui';
import { getHomePathForRole, useAuth } from '@/features/auth/AuthContext';
import { formatBRL, formatPercent } from '@/lib/format';

const INSTALLMENT_PRESETS = [12, 24, 36, 48, 60] as const;

const PRINCIPAL_MIN = 1000;
const PRINCIPAL_MAX = 200000;
const PRINCIPAL_STEP = 500;

const RATE_MIN = 0;
const RATE_MAX = 10;
const RATE_STEP = 0.1;

const INSTALLMENTS_MIN = 1;
const INSTALLMENTS_MAX = 360;
const INSTALLMENTS_STEP = 1;

const DEBOUNCE_MS = 250;

function parseNumericInput(raw: string): number | null {
  const normalized = raw.trim().replace(',', '.');
  if (!normalized) {
    return null;
  }
  const value = Number(normalized);
  return Number.isFinite(value) ? value : null;
}

function clamp(value: number, min: number, max: number): number {
  return Math.min(max, Math.max(min, value));
}

export function SimulatorPage() {
  const { isAuthenticated, usuario } = useAuth();

  const [valorPrincipalInput, setValorPrincipalInput] = useState('10000');
  const [taxaInput, setTaxaInput] = useState('2.5');
  const [parcelasInput, setParcelasInput] = useState('24');

  const [result, setResult] = useState<SimulacaoEmprestimoDto | null>(null);
  const [isLoading, setIsLoading] = useState(true);
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const abortControllerRef = useRef<AbortController | null>(null);
  const debounceRef = useRef<number | null>(null);
  const requestIdRef = useRef(0);

  const valorPrincipal = parseNumericInput(valorPrincipalInput);
  const taxaJurosMensalPercentual = parseNumericInput(taxaInput);
  const parcelasRaw = parseNumericInput(parcelasInput);
  const parcelas =
    parcelasRaw !== null && Number.isInteger(parcelasRaw) ? parcelasRaw : null;

  const isPayloadValid =
    valorPrincipal !== null &&
    valorPrincipal > 0 &&
    taxaJurosMensalPercentual !== null &&
    taxaJurosMensalPercentual >= 0 &&
    parcelas !== null &&
    parcelas >= INSTALLMENTS_MIN &&
    parcelas <= INSTALLMENTS_MAX;

  const executeSimulation = useCallback(
    async (payload: {
      valorPrincipal: number;
      taxaJurosMensalPercentual: number;
      parcelas: number;
    }) => {
      abortControllerRef.current?.abort();
      const controller = new AbortController();
      abortControllerRef.current = controller;
      const currentRequestId = ++requestIdRef.current;

      setIsLoading(true);
      setError(null);
      setFieldErrors({});

      try {
        const data = await simulateLoan(payload, { signal: controller.signal });
        if (currentRequestId !== requestIdRef.current) {
          return;
        }
        setResult(data);
        setIsLoading(false);
      } catch (err) {
        if (err instanceof DOMException && err.name === 'AbortError') {
          return;
        }
        if (currentRequestId !== requestIdRef.current) {
          return;
        }
        if (err instanceof ApiError) {
          if (err.campos) {
            setFieldErrors(err.campos);
          }
          setError(err.detail);
        } else {
          setError('Não foi possível calcular a simulação agora. Tente novamente.');
        }
        setIsLoading(false);
      }
    },
    [],
  );

  // Auto-simulate on mount and whenever valid parameters change (debounced 250ms).
  useEffect(() => {
    if (
      !isPayloadValid ||
      valorPrincipal === null ||
      taxaJurosMensalPercentual === null ||
      parcelas === null
    ) {
      abortControllerRef.current?.abort();
      setIsLoading(false);
      return;
    }

    const delay = requestIdRef.current === 0 ? 0 : DEBOUNCE_MS;
    const timeoutId = window.setTimeout(() => {
      debounceRef.current = null;
      void executeSimulation({
        valorPrincipal,
        taxaJurosMensalPercentual,
        parcelas,
      });
    }, delay);
    debounceRef.current = timeoutId;

    return () => {
      window.clearTimeout(timeoutId);
      if (debounceRef.current === timeoutId) {
        debounceRef.current = null;
      }
    };
  }, [isPayloadValid, valorPrincipal, taxaJurosMensalPercentual, parcelas, executeSimulation]);

  // Abort any in-flight request on unmount.
  useEffect(() => {
    return () => {
      if (debounceRef.current !== null) {
        window.clearTimeout(debounceRef.current);
        debounceRef.current = null;
      }
      abortControllerRef.current?.abort();
    };
  }, []);

  const handleManualSimulate = () => {
    if (debounceRef.current !== null) {
      window.clearTimeout(debounceRef.current);
      debounceRef.current = null;
    }

    const nextFieldErrors: Record<string, string> = {};
    if (valorPrincipal === null || valorPrincipal <= 0) {
      nextFieldErrors.valorPrincipal = 'Informe um valor principal positivo.';
    }
    if (taxaJurosMensalPercentual === null || taxaJurosMensalPercentual < 0) {
      nextFieldErrors.taxaJurosMensalPercentual = 'Informe uma taxa de juros válida.';
    }
    if (parcelas === null || parcelas < INSTALLMENTS_MIN || parcelas > INSTALLMENTS_MAX) {
      nextFieldErrors.parcelas = `Informe um número inteiro entre ${INSTALLMENTS_MIN} e ${INSTALLMENTS_MAX}.`;
    }

    if (Object.keys(nextFieldErrors).length > 0) {
      abortControllerRef.current?.abort();
      setIsLoading(false);
      setFieldErrors(nextFieldErrors);
      return;
    }

    void executeSimulation({
      valorPrincipal: valorPrincipal!,
      taxaJurosMensalPercentual: taxaJurosMensalPercentual!,
      parcelas: parcelas!,
    });
  };

  const principalSliderValue = clamp(valorPrincipal ?? 10000, PRINCIPAL_MIN, PRINCIPAL_MAX);
  const rateSliderValue = clamp(taxaJurosMensalPercentual ?? 2.5, RATE_MIN, RATE_MAX);
  const installmentsSliderValue = clamp(parcelas ?? 24, INSTALLMENTS_MIN, INSTALLMENTS_MAX);

  const totalValue = result?.valorTotal ?? 0;
  const principalRatio =
    result && totalValue > 0 ? clamp((result.valorPrincipal / totalValue) * 100, 0, 100) : 0;
  const interestRatio = result && totalValue > 0 ? Math.max(0, 100 - principalRatio) : 0;

  const principalPctText = formatPercent(principalRatio);
  const interestPctText = formatPercent(interestRatio);

  const backHref = isAuthenticated && usuario ? getHomePathForRole(usuario.perfil) : '/login';
  const backLabel = isAuthenticated && usuario ? 'Ir para minha conta' : 'Voltar ao login';

  return (
    <div className="flex min-h-screen flex-col bg-[var(--bb-bg)] text-[var(--bb-fg-primary)]">
      <header className="border-b border-[var(--bb-border)] bg-[var(--bb-surface)]">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <Link to={backHref} className="rounded-[var(--bb-radius-sm)]">
            <BigBankBrand subtitle="Simulador público" />
          </Link>

          <div className="flex items-center gap-2 sm:gap-3">
            <Link
              to={backHref}
              className={[
                'inline-flex min-h-[44px] items-center gap-2 rounded-[var(--bb-radius-md)]',
                'border border-[var(--bb-border-strong)] bg-[var(--bb-surface)] px-3.5 text-sm font-medium',
                'text-[var(--bb-fg-primary)] transition-colors duration-[var(--bb-duration-fast)]',
                'ease-[var(--bb-ease)] hover:bg-[var(--bb-elevated)]',
              ].join(' ')}
            >
              <ArrowLeft className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span>{backLabel}</span>
            </Link>
            <ThemeToggle />
          </div>
        </div>
      </header>

      <main className="mx-auto w-full max-w-6xl flex-1 px-4 py-8 sm:px-6 lg:py-10">
        <div className="mb-8 space-y-2">
          <StatusBadge tone="brass">Tabela Price</StatusBadge>
          <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
            Simulador de Empréstimo
          </h1>
          <p className="max-w-2xl text-sm text-[var(--bb-fg-secondary)]">
            Ajuste valor, taxa mensal e prazo para visualizar parcelas fixas, custo total e
            composição de juros em tempo real — sem necessidade de cadastro.
          </p>
        </div>

        <div className="grid grid-cols-1 items-start gap-6 lg:grid-cols-[1.05fr_0.95fr]">
          {/* Inputs Panel */}
          <section
            aria-label="Parâmetros da simulação"
            className="space-y-6 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] sm:p-8"
          >
            {/* Valor Principal */}
            <div className="space-y-3">
              <Input
                name="valorPrincipal"
                label="Valor principal (R$)"
                type="number"
                inputMode="decimal"
                min={PRINCIPAL_MIN}
                max={PRINCIPAL_MAX}
                step={PRINCIPAL_STEP}
                value={valorPrincipalInput}
                onChange={(event) => {
                  setValorPrincipalInput(event.target.value);
                  setFieldErrors((prev) => {
                    const next = { ...prev };
                    delete next.valorPrincipal;
                    return next;
                  });
                }}
                error={fieldErrors.valorPrincipal}
                className="tabular-nums"
              />
              <div className="space-y-1.5">
                <input
                  type="range"
                  aria-label="Ajustar valor principal"
                  min={PRINCIPAL_MIN}
                  max={PRINCIPAL_MAX}
                  step={PRINCIPAL_STEP}
                  value={principalSliderValue}
                  onChange={(event) => setValorPrincipalInput(event.target.value)}
                  className="bb-slider"
                />
                <div className="flex justify-between text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  <span>{formatBRL(PRINCIPAL_MIN)}</span>
                  <span>{formatBRL(PRINCIPAL_MAX)}</span>
                </div>
              </div>
            </div>

            <div className="border-t border-[var(--bb-border)] pt-6 space-y-3">
              <Input
                name="taxaJurosMensalPercentual"
                label="Taxa de juros mensal (%)"
                type="number"
                inputMode="decimal"
                min={RATE_MIN}
                max={RATE_MAX}
                step={RATE_STEP}
                value={taxaInput}
                onChange={(event) => {
                  setTaxaInput(event.target.value);
                  setFieldErrors((prev) => {
                    const next = { ...prev };
                    delete next.taxaJurosMensalPercentual;
                    return next;
                  });
                }}
                error={fieldErrors.taxaJurosMensalPercentual}
                className="tabular-nums"
              />
              <div className="space-y-1.5">
                <input
                  type="range"
                  aria-label="Ajustar taxa de juros mensal"
                  min={RATE_MIN}
                  max={RATE_MAX}
                  step={RATE_STEP}
                  value={rateSliderValue}
                  onChange={(event) => setTaxaInput(event.target.value)}
                  className="bb-slider"
                />
                <div className="flex justify-between text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  <span>{formatPercent(RATE_MIN)}</span>
                  <span>{formatPercent(RATE_MAX)}</span>
                </div>
              </div>
            </div>

            <div className="border-t border-[var(--bb-border)] pt-6 space-y-3">
              <Input
                name="parcelas"
                label="Número de parcelas"
                type="number"
                inputMode="numeric"
                min={INSTALLMENTS_MIN}
                max={INSTALLMENTS_MAX}
                step={INSTALLMENTS_STEP}
                value={parcelasInput}
                onChange={(event) => {
                  setParcelasInput(event.target.value);
                  setFieldErrors((prev) => {
                    const next = { ...prev };
                    delete next.parcelas;
                    return next;
                  });
                }}
                error={fieldErrors.parcelas}
                className="tabular-nums"
              />
              <div className="space-y-1.5">
                <input
                  type="range"
                  aria-label="Ajustar número de parcelas"
                  min={INSTALLMENTS_MIN}
                  max={INSTALLMENTS_MAX}
                  step={INSTALLMENTS_STEP}
                  value={installmentsSliderValue}
                  onChange={(event) => setParcelasInput(event.target.value)}
                  className="bb-slider"
                />
                <div className="flex justify-between text-xs text-[var(--bb-fg-muted)] tabular-nums">
                  <span>{INSTALLMENTS_MIN} mês</span>
                  <span>{INSTALLMENTS_MAX} meses</span>
                </div>
              </div>

              <div className="flex flex-wrap gap-2 pt-2" role="group" aria-label="Prazos rápidos">
                {INSTALLMENT_PRESETS.map((preset) => {
                  const isActive = parcelas === preset;
                  return (
                    <button
                      key={preset}
                      type="button"
                      aria-pressed={isActive}
                      onClick={() => setParcelasInput(String(preset))}
                      className={[
                        'inline-flex min-h-[44px] items-center justify-center rounded-[var(--bb-radius-full)]',
                        'border px-4 text-sm font-medium tabular-nums cursor-pointer',
                        'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                        isActive
                          ? 'border-[var(--bb-accent)] bg-[var(--bb-accent-soft)] text-[var(--bb-accent)]'
                          : 'border-[var(--bb-border-strong)] bg-[var(--bb-surface)] text-[var(--bb-fg-secondary)] hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
                      ].join(' ')}
                    >
                      {preset}x
                    </button>
                  );
                })}
              </div>
            </div>

            <div className="border-t border-[var(--bb-border)] pt-6">
              <Button
                variant="secondary"
                className="w-full"
                loading={isLoading && result !== null}
                leftIcon={<Calculator className="h-4 w-4" aria-hidden="true" />}
                onClick={handleManualSimulate}
              >
                Simular agora
              </Button>
            </div>
          </section>

          {/* Results Panel */}
          <section
            aria-label="Resultado da simulação"
            className="flex flex-col gap-6 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] sm:p-8"
          >
            <div className="flex items-center justify-between gap-3">
              <h2 className="text-lg font-semibold">Resumo estimado</h2>
              {isLoading && result && (
                <span className="inline-flex items-center gap-1.5 text-xs text-[var(--bb-fg-muted)]">
                  <RefreshCw className="h-3.5 w-3.5 animate-spin" aria-hidden="true" />
                  Atualizando...
                </span>
              )}
            </div>

            {error && (
              <AlertBanner
                variant="error"
                title="Não foi possível simular"
                onRetry={handleManualSimulate}
              >
                {error}
              </AlertBanner>
            )}

            {!result && isLoading && (
              <div className="space-y-5" aria-busy="true">
                <div className="space-y-2">
                  <Skeleton className="h-4 w-32" />
                  <Skeleton className="h-12 w-56" />
                </div>
                <div className="grid grid-cols-2 gap-4 border-t border-[var(--bb-border)] pt-5">
                  <Skeleton className="h-14 w-full" />
                  <Skeleton className="h-14 w-full" />
                </div>
                <Skeleton className="h-4 w-full" rounded="full" />
                <Skeleton className="h-10 w-full" />
              </div>
            )}

            {result && (
              <div
                aria-live="polite"
                className={[
                  'space-y-6 transition-opacity duration-[var(--bb-duration-fast)]',
                  isLoading ? 'opacity-60' : 'opacity-100',
                ].join(' ')}
              >
                <div className="space-y-1">
                  <p className="text-xs font-medium tracking-wider uppercase text-[var(--bb-fg-muted)]">
                    Valor da parcela
                  </p>
                  <p className="font-display text-4xl font-bold tracking-tight text-[var(--bb-accent)] tabular-nums sm:text-5xl">
                    {formatBRL(result.valorParcela)}
                  </p>
                  <p className="text-xs text-[var(--bb-fg-secondary)] tabular-nums">
                    {result.parcelas} parcelas fixas mensais a {formatPercent(result.taxaJurosMensalPercentual)} a.m.
                  </p>
                </div>

                <dl className="grid grid-cols-1 gap-4 border-t border-[var(--bb-border)] pt-5 sm:grid-cols-2">
                  <div className="space-y-1">
                    <dt className="text-xs font-medium text-[var(--bb-fg-muted)]">Total a pagar</dt>
                    <dd className="font-display text-xl font-bold text-[var(--bb-fg-primary)] tabular-nums">
                      {formatBRL(result.valorTotal)}
                    </dd>
                  </div>
                  <div className="space-y-1">
                    <dt className="text-xs font-medium text-[var(--bb-fg-muted)]">Total de juros</dt>
                    <dd className="font-display text-xl font-bold text-[var(--bb-accent-brass)] tabular-nums">
                      {formatBRL(result.totalJuros)}
                    </dd>
                  </div>
                </dl>

                {/* Principal vs. Juros Stacked Bar */}
                <div className="space-y-3 border-t border-[var(--bb-border)] pt-5">
                  <div className="flex items-center justify-between text-xs font-medium text-[var(--bb-fg-secondary)]">
                    <span>Composição: Principal vs. Juros</span>
                    <span className="tabular-nums">{formatBRL(result.valorTotal)}</span>
                  </div>

                  <div
                    role="img"
                    aria-label={`Composição do total a pagar: ${principalPctText} de principal e ${interestPctText} de juros.`}
                    className="flex h-3.5 w-full overflow-hidden rounded-[var(--bb-radius-full)] bg-[var(--bb-elevated)]"
                  >
                    <div
                      className="h-full bg-[var(--bb-accent)] transition-all duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]"
                      style={{ width: `${principalRatio}%` }}
                    />
                    <div
                      className="h-full bg-[var(--bb-accent-brass)] transition-all duration-[var(--bb-duration-normal)] ease-[var(--bb-ease)]"
                      style={{ width: `${interestRatio}%` }}
                    />
                  </div>

                  <div className="flex flex-wrap items-center justify-between gap-4 text-xs">
                    <div className="flex items-center gap-2">
                      <span
                        aria-hidden="true"
                        className="h-2.5 w-2.5 shrink-0 rounded-[var(--bb-radius-full)] bg-[var(--bb-accent)]"
                      />
                      <span className="text-[var(--bb-fg-secondary)]">Principal:</span>
                      <span className="font-medium text-[var(--bb-fg-primary)] tabular-nums">
                        {formatBRL(result.valorPrincipal)} ({principalPctText})
                      </span>
                    </div>

                    <div className="flex items-center gap-2">
                      <span
                        aria-hidden="true"
                        className="h-2.5 w-2.5 shrink-0 rounded-[var(--bb-radius-full)] bg-[var(--bb-accent-brass)]"
                      />
                      <span className="text-[var(--bb-fg-secondary)]">Juros:</span>
                      <span className="font-medium text-[var(--bb-fg-primary)] tabular-nums">
                        {formatBRL(result.totalJuros)} ({interestPctText})
                      </span>
                    </div>
                  </div>
                </div>
              </div>
            )}

            <p className="border-t border-[var(--bb-border)] pt-4 text-xs leading-relaxed text-[var(--bb-fg-muted)]">
              Cálculo pela Tabela Price (parcelas fixas mensais). Simulação ilustrativa sem
              compromisso.
            </p>
          </section>
        </div>
      </main>
    </div>
  );
}
