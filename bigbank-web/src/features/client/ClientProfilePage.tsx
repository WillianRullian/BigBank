import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { Lock, RotateCcw, Save } from 'lucide-react';
import { useEffect, useRef, useState } from 'react';
import type { FormEvent } from 'react';
import { atualizarCliente, getCliente } from '@/api/endpoints';
import { ApiError } from '@/api/problemDetail';
import type { AtualizarClienteRequest, ClienteResponse } from '@/api/types';
import {
  AlertBanner,
  Button,
  Input,
  Skeleton,
  StatusBadge,
  useToast,
} from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';
import { formatDate } from '@/lib/format';

type ProfileFieldKey = keyof AtualizarClienteRequest;

type FieldErrors = Partial<Record<ProfileFieldKey, string>>;

const PROFILE_FIELDS: ReadonlySet<string> = new Set<ProfileFieldKey>([
  'nome',
  'email',
  'telefone',
  'endereco',
]);

function toFormValues(cliente: ClienteResponse): AtualizarClienteRequest {
  return {
    nome: cliente.nome,
    email: cliente.email,
    telefone: cliente.telefone,
    endereco: cliente.endereco,
  };
}

function getErrorCopy(error: unknown, fallbackTitle: string): { title: string; detail: string } {
  if (error instanceof ApiError) {
    return { title: error.title, detail: error.detail };
  }
  return {
    title: fallbackTitle,
    detail: 'Não foi possível concluir a solicitação. Tente novamente.',
  };
}

function ProfileSkeleton() {
  return (
    <div className="space-y-6" aria-busy="true">
      <span className="sr-only" role="status">
        Carregando dados do perfil...
      </span>

      <div className="space-y-2">
        <Skeleton className="h-8 w-40" />
        <Skeleton className="h-4 w-72 max-w-full" />
      </div>

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[0.85fr_1.15fr]">
        <div className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] space-y-5">
          <Skeleton className="h-6 w-44" />
          <div className="space-y-4">
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-12 w-full" />
            <Skeleton className="h-16 w-full" />
          </div>
        </div>

        <div className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] space-y-5">
          <Skeleton className="h-6 w-48" />
          <div className="space-y-4">
            <Skeleton className="h-[68px] w-full" />
            <Skeleton className="h-[68px] w-full" />
            <Skeleton className="h-[68px] w-full" />
            <Skeleton className="h-[68px] w-full" />
          </div>
          <div className="flex gap-3 pt-2">
            <Skeleton className="h-[44px] w-40" />
            <Skeleton className="h-[44px] w-28" />
          </div>
        </div>
      </div>
    </div>
  );
}

export function ClientProfilePage() {
  const { usuario, refreshSession } = useAuth();
  const queryClient = useQueryClient();
  const { notify } = useToast();

  const clienteQuery = useQuery({
    queryKey: ['cliente', usuario?.id ?? ''],
    queryFn: ({ signal }) => getCliente(usuario!.id, { signal }),
    enabled: Boolean(usuario?.id),
  });

  const cliente = clienteQuery.data;

  const [formValues, setFormValues] = useState<AtualizarClienteRequest>({
    nome: '',
    email: '',
    telefone: '',
    endereco: '',
  });
  const activeUserId = usuario?.id ?? null;
  const activeUserIdRef = useRef<string | null>(activeUserId);
  activeUserIdRef.current = activeUserId;
  const initializedClienteIdRef = useRef<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({});
  const [bannerError, setBannerError] = useState<{ title: string; detail: string } | null>(null);

  useEffect(() => {
    if (
      initializedClienteIdRef.current !== null &&
      initializedClienteIdRef.current !== activeUserId
    ) {
      initializedClienteIdRef.current = null;
      setFormValues({ nome: '', email: '', telefone: '', endereco: '' });
      setFieldErrors({});
      setBannerError(null);
    }

    if (cliente && activeUserId && initializedClienteIdRef.current !== activeUserId) {
      setFormValues(toFormValues(cliente));
      setFieldErrors({});
      setBannerError(null);
      initializedClienteIdRef.current = activeUserId;
    }
  }, [cliente, activeUserId]);

  const isDirty = Boolean(
    cliente &&
      (formValues.nome.trim() !== cliente.nome.trim() ||
        formValues.email.trim() !== cliente.email.trim() ||
        formValues.telefone.trim() !== cliente.telefone.trim() ||
        formValues.endereco.trim() !== cliente.endereco.trim()),
  );

  const mutation = useMutation({
    mutationFn: ({
      clienteId,
      payload,
    }: {
      clienteId: string;
      payload: AtualizarClienteRequest;
    }) => atualizarCliente(clienteId, payload),
    onSuccess: async (updated, variables) => {
      const submitUserId = variables.clienteId;
      queryClient.setQueryData(['cliente', submitUserId], updated);
      void queryClient.invalidateQueries({ queryKey: ['dashboard', 'cliente', submitUserId] });
      if (activeUserIdRef.current !== submitUserId) {
        return;
      }
      setFormValues(toFormValues(updated));
      setFieldErrors({});
      setBannerError(null);
      try {
        await refreshSession();
      } catch {
        // Non-fatal: the profile update succeeded; sidebar will resync on next hydration.
      }
      if (activeUserIdRef.current !== submitUserId) {
        return;
      }
      notify({
        tone: 'success',
        title: 'Perfil atualizado com sucesso',
      });
    },
    onError: (error: unknown, variables) => {
      if (activeUserIdRef.current !== variables.clienteId) {
        return;
      }
      if (error instanceof ApiError) {
        if (error.campos) {
          const mapped: FieldErrors = {};
          let hasUnmappedField = false;
          for (const [key, message] of Object.entries(error.campos)) {
            if (PROFILE_FIELDS.has(key)) {
              mapped[key as ProfileFieldKey] = message;
            } else {
              hasUnmappedField = true;
            }
          }
          setFieldErrors(mapped);
          if (hasUnmappedField || Object.keys(mapped).length === 0) {
            setBannerError({ title: error.title, detail: error.detail });
          } else {
            setBannerError(null);
          }
          return;
        }
        setFieldErrors({});
        setBannerError({ title: error.title, detail: error.detail });
        return;
      }

      setFieldErrors({});
      setBannerError(getErrorCopy(error, 'Não foi possível salvar as alterações'));
    },
  });

  const handleFieldChange = (field: ProfileFieldKey, value: string) => {
    setFormValues((prev) => ({ ...prev, [field]: value }));
    if (fieldErrors[field]) {
      setFieldErrors((prev) => {
        const next = { ...prev };
        delete next[field];
        return next;
      });
    }
    if (bannerError) {
      setBannerError(null);
    }
  };

  const handleDiscard = () => {
    if (!cliente) {
      return;
    }
    setFormValues(toFormValues(cliente));
    setFieldErrors({});
    setBannerError(null);
  };

  const handleSubmit = (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    const submitUserId = usuario?.id;
    if (!cliente || !submitUserId || !isDirty || mutation.isPending) {
      return;
    }
    setFieldErrors({});
    setBannerError(null);
    mutation.mutate({
      clienteId: submitUserId,
      payload: {
        nome: formValues.nome.trim(),
        email: formValues.email.trim(),
        telefone: formValues.telefone.trim(),
        endereco: formValues.endereco.trim(),
      },
    });
  };

  if (clienteQuery.isPending) {
    return <ProfileSkeleton />;
  }

  if (clienteQuery.isError && !cliente) {
    const err = getErrorCopy(clienteQuery.error, 'Não foi possível carregar seu perfil');
    return (
      <div className="space-y-6">
        <header className="space-y-1">
          <h1
            className="text-2xl font-bold tracking-[-0.025em] text-[var(--bb-fg-primary)] sm:text-3xl"
            style={{ fontFamily: 'var(--bb-font-display)' }}
          >
            Perfil
          </h1>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte seus dados cadastrais e mantenha suas informações de contato atualizadas.
          </p>
        </header>

        <AlertBanner
          variant="error"
          title={err.title}
          onRetry={() => {
            void clienteQuery.refetch();
          }}
        >
          {err.detail}
        </AlertBanner>
      </div>
    );
  }

  if (!cliente) {
    return null;
  }

  const backgroundError =
    clienteQuery.isError && clienteQuery.error
      ? getErrorCopy(clienteQuery.error, 'Não foi possível atualizar os dados cadastrais')
      : null;

  return (
    <div className="space-y-6">
      <header className="space-y-1">
        <h1
          className="text-2xl font-bold tracking-[-0.025em] text-[var(--bb-fg-primary)] sm:text-3xl"
          style={{ fontFamily: 'var(--bb-font-display)' }}
        >
          Perfil
        </h1>
        <p className="text-sm text-[var(--bb-fg-secondary)]">
          Consulte seus dados cadastrais e mantenha suas informações de contato atualizadas.
        </p>
      </header>

      {backgroundError && (
        <AlertBanner
          variant="warning"
          title={backgroundError.title}
          onRetry={() => {
            void clienteQuery.refetch();
          }}
        >
          Não foi possível sincronizar agora ({backgroundError.detail}). Exibindo os últimos dados
          carregados.
        </AlertBanner>
      )}

      <div className="grid grid-cols-1 gap-6 lg:grid-cols-[0.85fr_1.15fr] lg:items-start">
        {/* Left: Read-only Identity Card */}
        <section
          aria-labelledby="identidade-cadastral-heading"
          className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] space-y-5"
        >
          <div className="flex flex-wrap items-start justify-between gap-3">
            <h2
              id="identidade-cadastral-heading"
              className="text-lg font-semibold text-[var(--bb-fg-primary)]"
              style={{ fontFamily: 'var(--bb-font-display)' }}
            >
              Dados cadastrais
            </h2>
            <StatusBadge tone={cliente.ativo ? 'success' : 'danger'}>
              {cliente.ativo ? 'Ativo' : 'Inativo'}
            </StatusBadge>
          </div>

          <dl className="divide-y divide-[var(--bb-border)]">
            <div className="py-3 first:pt-0">
              <dt className="text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
                Nome completo
              </dt>
              <dd className="mt-1 text-sm font-medium text-[var(--bb-fg-primary)]">
                {cliente.nome}
              </dd>
            </div>

            <div className="py-3">
              <dt className="text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
                Situação cadastral
              </dt>
              <dd className="mt-1 text-sm text-[var(--bb-fg-secondary)]">
                {cliente.ativo ? 'Ativo' : 'Inativo'}
              </dd>
            </div>

            <div className="py-3">
              <dt className="text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
                CPF
              </dt>
              <dd className="mt-1 font-mono text-sm font-medium text-[var(--bb-fg-primary)] tabular-nums">
                {cliente.cpfFormatado}
              </dd>
            </div>

            <div className="py-3 last:pb-0">
              <dt className="text-xs font-medium uppercase tracking-wider text-[var(--bb-fg-muted)]">
                Data de nascimento
              </dt>
              <dd className="mt-1 text-sm font-medium text-[var(--bb-fg-primary)] tabular-nums">
                {formatDate(cliente.dataNascimento)}
              </dd>
            </div>
          </dl>

          <div className="flex items-start gap-2.5 rounded-[var(--bb-radius-md)] bg-[var(--bb-elevated)] px-3.5 py-3 text-xs text-[var(--bb-fg-secondary)]">
            <Lock
              className="mt-0.5 h-3.5 w-3.5 shrink-0 text-[var(--bb-fg-muted)]"
              aria-hidden="true"
            />
            <p>
              Por segurança, CPF e data de nascimento não podem ser alterados pelo autosserviço.
              Caso precise corrigi-los, procure seu gerente.
            </p>
          </div>
        </section>

        {/* Right: Editable Profile Form */}
        <section
          aria-labelledby="editar-contato-heading"
          className="rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] space-y-5"
        >
          <div className="space-y-1">
            <h2
              id="editar-contato-heading"
              className="text-lg font-semibold text-[var(--bb-fg-primary)]"
              style={{ fontFamily: 'var(--bb-font-display)' }}
            >
              Informações de contato
            </h2>
            <p className="text-sm text-[var(--bb-fg-secondary)]">
              Atualize seu nome de exibição, e-mail, telefone e endereço.
            </p>
          </div>

          {bannerError && (
            <AlertBanner variant="error" title={bannerError.title}>
              {bannerError.detail}
            </AlertBanner>
          )}

          <form onSubmit={handleSubmit} noValidate className="space-y-4">
            <Input
              label="Nome completo"
              name="nome"
              autoComplete="name"
              value={formValues.nome}
              onChange={(event) => handleFieldChange('nome', event.target.value)}
              error={fieldErrors.nome}
              disabled={mutation.isPending}
              required
            />

            <Input
              label="E-mail"
              name="email"
              type="email"
              autoComplete="email"
              value={formValues.email}
              onChange={(event) => handleFieldChange('email', event.target.value)}
              error={fieldErrors.email}
              disabled={mutation.isPending}
              required
            />

            <Input
              label="Telefone"
              name="telefone"
              type="tel"
              autoComplete="tel"
              value={formValues.telefone}
              onChange={(event) => handleFieldChange('telefone', event.target.value)}
              error={fieldErrors.telefone}
              disabled={mutation.isPending}
              required
            />

            <Input
              label="Endereço"
              name="endereco"
              autoComplete="street-address"
              value={formValues.endereco}
              onChange={(event) => handleFieldChange('endereco', event.target.value)}
              error={fieldErrors.endereco}
              disabled={mutation.isPending}
              required
            />

            <div className="flex flex-wrap items-center gap-3 pt-2">
              <Button
                type="submit"
                variant="primary"
                loading={mutation.isPending}
                disabled={!isDirty || mutation.isPending}
                leftIcon={<Save className="h-4 w-4" aria-hidden="true" />}
              >
                Salvar alterações
              </Button>

              <Button
                type="button"
                variant="secondary"
                disabled={!isDirty || mutation.isPending}
                onClick={handleDiscard}
                leftIcon={<RotateCcw className="h-4 w-4" aria-hidden="true" />}
              >
                Descartar
              </Button>
            </div>
          </form>
        </section>
      </div>
    </div>
  );
}
