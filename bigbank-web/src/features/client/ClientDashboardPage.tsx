import { Calculator } from 'lucide-react';
import { Link } from 'react-router-dom';
import { StatusBadge } from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';

export function ClientDashboardPage() {
  const { usuario } = useAuth();

  return (
    <div className="space-y-6">
      <div className="space-y-2">
        <StatusBadge tone="neutral">Portal do Cliente</StatusBadge>
        <h1 className="text-2xl font-bold tracking-tight sm:text-3xl">
          Olá, {usuario?.nome ?? 'Cliente'}
        </h1>
        <p className="max-w-2xl text-sm text-[var(--bb-fg-secondary)]">
          Seu acesso está autenticado com segurança. O painel completo de contas, produtos e
          últimas movimentações será liberado no próximo milestone.
        </p>
      </div>

      <section className="flex flex-col items-start justify-between gap-4 rounded-[var(--bb-radius-md)] border border-[var(--bb-border)] bg-[var(--bb-surface)] p-6 shadow-[var(--bb-shadow-card)] sm:flex-row sm:items-center">
        <div className="space-y-1">
          <h2 className="text-base font-semibold">Planeje seu próximo crédito</h2>
          <p className="text-sm text-[var(--bb-fg-secondary)]">
            Utilize o simulador pela Tabela Price para projetar parcelas e juros estimados.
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
