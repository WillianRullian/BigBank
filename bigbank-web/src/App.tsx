import { ThemeToggle, StatusBadge } from '@/components/ui';

export function App() {
  return (
    <div className="min-h-screen bg-[var(--bb-bg)] text-[var(--bb-fg-primary)]">
      <header className="border-b border-[var(--bb-border)] bg-[var(--bb-surface)]">
        <div className="mx-auto flex max-w-5xl items-center justify-between px-6 py-4">
          <div className="flex items-center gap-3">
            <span className="font-display text-lg font-bold tracking-tight text-[var(--bb-accent)]">
              BigBank
            </span>
            <StatusBadge tone="brass">Internet Banking</StatusBadge>
          </div>
          <ThemeToggle />
        </div>
      </header>

      <main className="mx-auto flex max-w-5xl flex-col gap-4 px-6 py-12">
        <h1 className="text-3xl font-bold text-[var(--bb-fg-primary)]">
          BigBank — Fundação Web pronta
        </h1>
        <p className="max-w-2xl text-sm text-[var(--bb-fg-secondary)]">
          Estrutura base do frontend configurada com design system Private Banking Ledger,
          camada de API tipada e componentes acessíveis. As rotas e telas de autenticação
          serão adicionadas no próximo milestone.
        </p>
      </main>
    </div>
  );
}

export default App;
