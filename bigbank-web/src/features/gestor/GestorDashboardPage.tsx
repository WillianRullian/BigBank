import { Calculator } from 'lucide-react';
import { Link } from 'react-router-dom';
import { StatusBadge } from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';

export function GestorDashboardPage() {
  const { usuario } = useAuth();

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <StatusBadge tone="brass">Backoffice do Gestor</StatusBadge>
        <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
          Bem-vindo, {usuario?.nome ?? 'Gestor'}
        </h1>
        <p className="max-w-2xl text-sm text-[var(--bb-fg-secondary)]">
          Sessão administrativa autenticada. Os indicadores executivos de custódia, clientes,
          contas e transações das últimas 24h serão exibidos no próximo milestone.
        </p>
      </div>

      <section className="flex flex-col items-start justify-between gap-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] sm:flex-row sm:items-center">
        <div className="space-y-1">
          <h2 className="text-base font-semibold">Simulação rápida de crédito</h2>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Consulte cenários de empréstimo pela Tabela Price para atendimento aos clientes.
          </p>
        </div>

        <Link
          to="/simulador"
          className={[
            'inline-flex min-h-[44px] shrink-0 items-center gap-2 rounded-[var(--bb-radius-md)]',
            'bg-[var(--bb-accent)] px-4 py-2.5 text-sm font-medium text-[var(--bb-accent-fg)]',
            'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
            'hover:bg-[var(--bb-accent-hover)]',
          ].join(' ')}
        >
          <Calculator className="h-4 w-4 shrink-0" aria-hidden="true" />
          <span>Abrir simulador</span>
        </Link>
      </section>
    </div>
  );
}
