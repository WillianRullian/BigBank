import { Calculator, LayoutDashboard, LogOut, ReceiptText, User, Wallet } from 'lucide-react';
import type { LucideIcon } from 'lucide-react';
import { NavLink, Outlet, useNavigate } from 'react-router-dom';
import type { PerfilAcesso } from '@/api/types';
import { AlertBanner, Button, StatusBadge, ThemeToggle } from '@/components/ui';
import { useAuth } from '@/features/auth/AuthContext';
import { BigBankBrand } from './BigBankBrand';

interface NavItem {
  to: string;
  label: string;
  Icon: LucideIcon;
  end?: boolean;
}

function getNavItems(perfil: PerfilAcesso): NavItem[] {
  if (perfil === 'GESTOR') {
    return [
      { to: '/backoffice', label: 'Visão Executiva', Icon: LayoutDashboard, end: true },
      { to: '/simulador', label: 'Simulador', Icon: Calculator },
    ];
  }
  return [
    { to: '/app', label: 'Visão Geral', Icon: LayoutDashboard, end: true },
    { to: '/app/contas', label: 'Contas', Icon: Wallet },
    { to: '/app/extrato', label: 'Extrato', Icon: ReceiptText },
    { to: '/app/perfil', label: 'Perfil', Icon: User },
    { to: '/simulador', label: 'Simulador', Icon: Calculator },
  ];
}

export function AppShell() {
  const { usuario, expiringSoon, minutesRemaining, signOut } = useAuth();
  const navigate = useNavigate();

  if (!usuario) {
    return null;
  }

  const navItems = getNavItems(usuario.perfil);
  const roleLabel =
    usuario.perfil === 'GESTOR' ? 'Backoffice do Gestor' : 'Portal do Cliente';
  const roleTone = usuario.perfil === 'GESTOR' ? 'brass' : 'neutral';

  const handleSignOut = () => {
    signOut();
    navigate('/login', { replace: true });
  };

  const remaining = minutesRemaining ?? 1;
  const minuteUnit = remaining === 1 ? 'minuto' : 'minutos';

  return (
    <div className="flex min-h-screen bg-[var(--bb-bg)] text-[var(--bb-fg-primary)]">
      {/* Desktop Persistent Sidebar (>= 1280px) */}
      <aside className="hidden w-[248px] shrink-0 flex-col border-r border-[var(--bb-border)] bg-[var(--bb-surface)] xl:flex">
        <div className="flex flex-col gap-3 border-b border-[var(--bb-border)] p-5">
          <BigBankBrand />
          <div>
            <StatusBadge tone={roleTone}>{roleLabel}</StatusBadge>
          </div>
        </div>

        <nav aria-label="Navegação principal" className="flex-1 space-y-1 p-3">
          {navItems.map(({ to, label, Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                [
                  'flex min-h-[44px] items-center gap-3 rounded-[var(--bb-radius-md)] px-3 text-sm font-medium',
                  'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                  isActive
                    ? 'bg-[var(--bb-accent-soft)] text-[var(--bb-accent)]'
                    : 'text-[var(--bb-fg-secondary)] hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
                ].join(' ')
              }
            >
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="truncate">{label}</span>
            </NavLink>
          ))}
        </nav>

        <div className="space-y-3 border-t border-[var(--bb-border)] p-4">
          <div className="min-w-0">
            <p className="truncate text-sm font-medium text-[var(--bb-fg-primary)]">
              {usuario.nome}
            </p>
            <p className="truncate font-mono text-xs text-[var(--bb-fg-muted)]">
              {usuario.identificador}
            </p>
          </div>

          <div className="flex items-center gap-2">
            <ThemeToggle />
            <Button
              variant="secondary"
              onClick={handleSignOut}
              leftIcon={<LogOut className="h-4 w-4" aria-hidden="true" />}
              className="flex-1"
            >
              Sair
            </Button>
          </div>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex min-w-0 flex-1 flex-col">
        {/* Tablet / Mobile Sticky Top Header (< 1280px) */}
        <header className="sticky top-0 z-20 flex items-center justify-between gap-3 border-b border-[var(--bb-border)] bg-[var(--bb-surface)] px-4 py-2.5 xl:hidden">
          <div className="flex min-w-0 items-center gap-2.5">
            <BigBankBrand />
            <StatusBadge tone={roleTone} className="hidden sm:inline-flex">
              {roleLabel}
            </StatusBadge>
          </div>

          <div className="flex shrink-0 items-center gap-2">
            <ThemeToggle />
            <button
              type="button"
              onClick={handleSignOut}
              aria-label="Sair da conta"
              title="Sair da conta"
              className={[
                'inline-flex min-h-[44px] min-w-[44px] items-center justify-center',
                'rounded-[var(--bb-radius-md)] border border-[var(--bb-border)]',
                'bg-[var(--bb-surface)] text-[var(--bb-fg-secondary)] cursor-pointer',
                'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                'hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
              ].join(' ')}
            >
              <LogOut className="h-[18px] w-[18px]" aria-hidden="true" />
            </button>
          </div>
        </header>

        <main className="mx-auto w-full max-w-[1360px] flex-1 px-4 py-6 pb-24 sm:px-6 lg:px-8 xl:py-8 xl:pb-8">
          {expiringSoon && (
            <AlertBanner
              variant="warning"
              title="Sessão próxima da expiração"
              className="mb-6"
              action={
                <Button variant="secondary" size="sm" onClick={handleSignOut}>
                  Renovar acesso
                </Button>
              }
            >
              Sua sessão expira em menos de {remaining} {minuteUnit}. Salve alterações ou faça
              login novamente.
            </AlertBanner>
          )}

          <Outlet />
        </main>

        {/* Mobile / Tablet Bottom Navigation (< 1280px) */}
        <nav
          aria-label="Navegação móvel"
          className="fixed inset-x-0 bottom-0 z-20 flex items-center justify-around border-t border-[var(--bb-border)] bg-[var(--bb-surface)] px-1 py-1 pb-[max(0.25rem,env(safe-area-inset-bottom))] sm:px-2 xl:hidden"
        >
          {navItems.map(({ to, label, Icon, end }) => (
            <NavLink
              key={to}
              to={to}
              end={end}
              className={({ isActive }) =>
                [
                  'flex min-h-[44px] min-w-0 flex-1 flex-col items-center justify-center gap-0.5',
                  'rounded-[var(--bb-radius-md)] px-0.5 py-1 text-[11px] leading-tight font-medium sm:px-2 sm:text-xs',
                  'transition-colors duration-[var(--bb-duration-fast)] ease-[var(--bb-ease)]',
                  isActive
                    ? 'bg-[var(--bb-accent-soft)] text-[var(--bb-accent)]'
                    : 'text-[var(--bb-fg-secondary)] hover:bg-[var(--bb-elevated)] hover:text-[var(--bb-fg-primary)]',
                ].join(' ')
              }
            >
              <Icon className="h-4 w-4 shrink-0" aria-hidden="true" />
              <span className="max-w-full truncate">{label}</span>
            </NavLink>
          ))}
        </nav>
      </div>
    </div>
  );
}
