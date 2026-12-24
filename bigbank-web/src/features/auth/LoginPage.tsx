import { ArrowRight, Calculator, ChevronDown, Eye, EyeOff, ShieldCheck } from 'lucide-react';
import { useState } from 'react';
import type { FormEvent } from 'react';
import { Link, Navigate, useNavigate } from 'react-router-dom';
import { ApiError } from '@/api/problemDetail';
import { BigBankBrand } from '@/components/layout/BigBankBrand';
import { AlertBanner, Button, Input, StatusBadge, ThemeToggle } from '@/components/ui';
import { getHomePathForRole, useAuth } from './AuthContext';
import { AuthLoadingScreen } from './RequireAuth';

const DEV_ACCOUNTS = [
  {
    label: 'Admin (Gestor)',
    identificador: 'admin.bigbank',
    senha: 'Admin@BigBank2026',
    role: 'GESTOR',
  },
  {
    label: 'Cliente Teste',
    identificador: 'teste@bigbank.dev',
    senha: 'Teste@BigBank2026',
    role: 'CLIENTE',
  },
] as const;

export function LoginPage() {
  const {
    isAuthenticated,
    isHydrating,
    usuario,
    sessionExpired,
    signIn,
    clearSessionNotice,
  } = useAuth();
  const navigate = useNavigate();

  const [identificador, setIdentificador] = useState('');
  const [senha, setSenha] = useState('');
  const [showPassword, setShowPassword] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  if (isHydrating) {
    return <AuthLoadingScreen />;
  }

  if (isAuthenticated && usuario) {
    return <Navigate to={getHomePathForRole(usuario.perfil)} replace />;
  }

  const handleFieldChange = (field: 'identificador' | 'senha', value: string) => {
    if (field === 'identificador') {
      setIdentificador(value);
    } else {
      setSenha(value);
    }
    if (fieldErrors[field]) {
      setFieldErrors((prev) => {
        const next = { ...prev };
        delete next[field];
        return next;
      });
    }
    if (formError) {
      setFormError(null);
    }
  };

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    clearSessionNotice();
    setFormError(null);
    setFieldErrors({});

    setIsSubmitting(true);
    try {
      const authenticated = await signIn(identificador.trim(), senha);
      navigate(getHomePathForRole(authenticated.perfil), { replace: true });
    } catch (error) {
      if (error instanceof ApiError) {
        if (error.campos) {
          setFieldErrors(error.campos);
        }
        setFormError(error.detail);
      } else {
        setFormError('Não foi possível concluir o acesso agora. Tente novamente.');
      }
    } finally {
      setIsSubmitting(false);
    }
  };

  const applyDevAccount = (account: (typeof DEV_ACCOUNTS)[number]) => {
    setIdentificador(account.identificador);
    setSenha(account.senha);
    setFieldErrors({});
    setFormError(null);
    clearSessionNotice();
  };

  return (
    <div className="flex min-h-screen flex-col bg-[var(--bb-bg)] text-[var(--bb-fg-primary)]">
      <header className="border-b border-[var(--bb-border)] bg-[var(--bb-surface)]">
        <div className="mx-auto flex max-w-6xl items-center justify-between gap-4 px-4 py-3 sm:px-6">
          <Link to="/login" className="rounded-[var(--bb-radius-sm)]">
            <BigBankBrand subtitle="Internet Banking" />
          </Link>

          <div className="flex items-center gap-2 sm:gap-3">
            <Link
              to="/simulador"
              className={[
                'inline-flex min-h-[44px] items-center gap-2 rounded-[var(--bb-radius-md)]',
                'border border-[var(--bb-border)] bg-[var(--bb-surface)] px-3.5 text-sm font-medium',
                'text-[var(--bb-fg-secondary)] transition-colors duration-[var(--bb-duration-fast)]',
                'ease-[var(--bb-ease)] hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
              ].join(' ')}
            >
              <Calculator className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="hidden sm:inline">Simulador de Empréstimo</span>
              <span className="sm:hidden">Simulador</span>
            </Link>
            <ThemeToggle />
          </div>
        </div>
      </header>

      <main className="mx-auto flex w-full max-w-6xl flex-1 items-center px-4 py-8 sm:px-6 lg:py-12">
        <div className="grid w-full grid-cols-1 items-stretch gap-6 lg:grid-cols-[1.05fr_0.95fr]">
          {/* Login Surface */}
          <section
            aria-labelledby="login-heading"
            className="flex flex-col justify-center rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] sm:p-8 lg:p-10"
          >
            <div className="mb-6 space-y-2">
              <div className="mb-2">
                <StatusBadge tone="neutral">Acesso unificado</StatusBadge>
              </div>
              <h1 id="login-heading" className="text-2xl font-bold tracking-tight sm:text-3xl">
                Acesse sua conta
              </h1>
              <p className="text-sm text-[var(--bb-fg-secondary)]">
                Use seu login de gestor ou seu e-mail/CPF de cliente.
              </p>
            </div>

            <div className="space-y-4">
              {sessionExpired && (
                <AlertBanner variant="warning" title="Sessão encerrada">
                  Sua sessão expirou ou foi encerrada. Faça login novamente para continuar.
                </AlertBanner>
              )}

              {formError && (
                <AlertBanner variant="error" title="Falha na autenticação">
                  {formError}
                </AlertBanner>
              )}

              <form noValidate onSubmit={handleSubmit} className="space-y-4">
                <Input
                  name="identificador"
                  label="Identificador"
                  type="text"
                  autoComplete="username"
                  placeholder="E-mail, CPF ou login de gestor"
                  value={identificador}
                  onChange={(event) => handleFieldChange('identificador', event.target.value)}
                  error={fieldErrors.identificador}
                  disabled={isSubmitting}
                  required
                />

                <Input
                  name="senha"
                  label="Senha"
                  type={showPassword ? 'text' : 'password'}
                  autoComplete="current-password"
                  placeholder="Digite sua senha"
                  value={senha}
                  onChange={(event) => handleFieldChange('senha', event.target.value)}
                  error={fieldErrors.senha}
                  disabled={isSubmitting}
                  className="pr-12"
                  required
                  rightAdornment={
                    <button
                      type="button"
                      onClick={() => setShowPassword((prev) => !prev)}
                      aria-label={showPassword ? 'Ocultar senha' : 'Mostrar senha'}
                      aria-pressed={showPassword}
                      className={[
                        '-mr-2 inline-flex min-h-[44px] min-w-[44px] items-center justify-center',
                        'rounded-[var(--bb-radius-sm)] text-[var(--bb-fg-muted)] cursor-pointer',
                        'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                        'hover:text-[var(--bb-fg-primary)]',
                      ].join(' ')}
                    >
                      {showPassword ? (
                        <EyeOff className="h-4 w-4" aria-hidden="true" />
                      ) : (
                        <Eye className="h-4 w-4" aria-hidden="true" />
                      )}
                    </button>
                  }
                />

                <div className="pt-2">
                  <Button
                    type="submit"
                    loading={isSubmitting}
                    className="w-full"
                    rightIcon={<ArrowRight className="h-4 w-4" aria-hidden="true" />}
                  >
                    Entrar
                  </Button>
                </div>
              </form>

              {import.meta.env.DEV && (
                <details className="group mt-6 border-t border-[var(--bb-border)] pt-4">
                  <summary className="flex min-h-[44px] cursor-pointer list-none items-center justify-between gap-2 text-xs font-medium text-[var(--bb-fg-muted)] hover:text-[var(--bb-fg-primary)]">
                    <span>Acessos de desenvolvimento (perfil dev)</span>
                    <ChevronDown
                      className="h-4 w-4 shrink-0 transition-transform duration-[var(--bb-duration-fast)] group-open:rotate-180"
                      aria-hidden="true"
                    />
                  </summary>
                  <div className="mt-2 flex flex-col gap-2">
                    {DEV_ACCOUNTS.map((account) => (
                      <button
                        key={account.identificador}
                        type="button"
                        onClick={() => applyDevAccount(account)}
                        className={[
                          'flex min-h-[44px] w-full items-center justify-between gap-3',
                          'rounded-[var(--bb-radius-sm)] border border-[var(--bb-border)]',
                          'bg-[var(--bb-elevated)] px-3 py-2 text-left text-xs cursor-pointer',
                          'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                          'hover:border-[var(--bb-border-strong)] hover:text-[var(--bb-fg-primary)]',
                        ].join(' ')}
                      >
                        <span className="font-medium text-[var(--bb-fg-primary)]">
                          {account.label}
                        </span>
                        <span className="font-mono text-[var(--bb-fg-muted)]">
                          {account.identificador}
                        </span>
                      </button>
                    ))}
                  </div>
                </details>
              )}
            </div>
          </section>

          {/* Editorial Manifesto Panel */}
          <aside
            aria-label="Sobre o BigBank"
            className="flex flex-col justify-between gap-8 rounded-[var(--bb-radius-md)] bg-[var(--bb-accent)] p-6 text-[var(--bb-accent-fg)] sm:p-8 lg:p-10"
          >
            <div className="space-y-5">
              <div className="inline-flex items-center gap-2 text-xs font-medium tracking-wider uppercase text-[var(--bb-accent-fg)]/85">
                <ShieldCheck className="h-4 w-4 shrink-0" aria-hidden="true" />
                <span>Private Banking Ledger</span>
              </div>

              <h2 className="font-display text-2xl leading-tight font-bold tracking-tight text-[var(--bb-accent-fg)] sm:text-3xl">
                Precisão financeira em cada lançamento.
              </h2>

              <p className="max-w-md text-sm leading-relaxed text-[var(--bb-accent-fg)]/90">
                Arquitetura segura com autenticação estateless, transferências internas atômicas,
                simulação transparente pela Tabela Price e gestão integrada de contas e produtos
                em um único ambiente.
              </p>
            </div>

            <div className="space-y-6">
              <dl className="divide-y divide-[var(--bb-accent-fg)]/20 border-t border-b border-[var(--bb-accent-fg)]/20">
                <div className="flex items-center justify-between gap-4 py-3.5 text-sm">
                  <dt className="text-[var(--bb-accent-fg)]/80">Pix/TED Interno</dt>
                  <dd className="font-display font-semibold tabular-nums">Atômico</dd>
                </div>
                <div className="flex items-center justify-between gap-4 py-3.5 text-sm">
                  <dt className="text-[var(--bb-accent-fg)]/80">Tabela Price</dt>
                  <dd className="font-display font-semibold tabular-nums">Sem taxas ocultas</dd>
                </div>
                <div className="flex items-center justify-between gap-4 py-3.5 text-sm">
                  <dt className="text-[var(--bb-accent-fg)]/80">Segurança</dt>
                  <dd className="font-display font-semibold tabular-nums">JWT + BCrypt</dd>
                </div>
              </dl>

              <div className="space-y-3">
                <p className="text-xs text-[var(--bb-accent-fg)]/85">
                  Quer planejar um crédito antes de entrar?
                </p>
                <Link
                  to="/simulador"
                  className={[
                    'inline-flex min-h-[44px] w-full items-center justify-center gap-2',
                    'rounded-[var(--bb-radius-md)] border border-[var(--bb-accent-fg)]/45',
                    'bg-transparent px-4 py-2.5 text-sm font-semibold text-[var(--bb-accent-fg)]',
                    'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                    'hover:bg-[var(--bb-accent-fg)]/12',
                  ].join(' ')}
                >
                  <Calculator className="h-4 w-4 shrink-0" aria-hidden="true" />
                  <span>Simular empréstimo sem cadastro</span>
                </Link>
              </div>
            </div>
          </aside>
        </div>
      </main>
    </div>
  );
}
