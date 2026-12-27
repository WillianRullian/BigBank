import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { cleanup, render, screen, waitFor } from '@testing-library/react';
import userEvent from '@testing-library/user-event';
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest';
import { ApiError } from '@/api/problemDetail';
import type {
  AtualizarClienteRequest,
  ClienteResponse,
  UsuarioAutenticado,
} from '@/api/types';
import { ToastProvider } from '@/components/ui';
import { ClientProfilePage } from '../ClientProfilePage';

const mockGetCliente = vi.fn<
  (clienteId: string, options?: { signal?: AbortSignal }) => Promise<ClienteResponse>
>();
const mockAtualizarCliente = vi.fn<
  (clienteId: string, payload: AtualizarClienteRequest) => Promise<ClienteResponse>
>();
const mockRefreshSession = vi.fn<() => Promise<void>>();

const mockUsuario: UsuarioAutenticado = {
  id: 'cli-1',
  identificador: 'maria@bigbank.dev',
  nome: 'Maria Clara',
  perfil: 'CLIENTE',
};

vi.mock('@/api/endpoints', () => ({
  getCliente: (clienteId: string, options?: { signal?: AbortSignal }) =>
    mockGetCliente(clienteId, options),
  atualizarCliente: (clienteId: string, payload: AtualizarClienteRequest) =>
    mockAtualizarCliente(clienteId, payload),
}));

vi.mock('@/features/auth/AuthContext', () => ({
  useAuth: () => ({
    usuario: mockUsuario,
    refreshSession: mockRefreshSession,
  }),
}));

const sampleCliente: ClienteResponse = {
  id: 'cli-1',
  nome: 'Maria Clara',
  cpfFormatado: '123.456.789-01',
  dataNascimento: '1992-05-14',
  endereco: 'Av. Paulista, 1000',
  telefone: '(11) 99999-0000',
  email: 'maria@bigbank.dev',
  ativo: true,
};

function renderProfilePage() {
  const queryClient = new QueryClient({
    defaultOptions: {
      queries: {
        retry: false,
      },
    },
  });

  return render(
    <QueryClientProvider client={queryClient}>
      <ToastProvider>
        <ClientProfilePage />
      </ToastProvider>
    </QueryClientProvider>,
  );
}

describe('ClientProfilePage', () => {
  beforeEach(() => {
    vi.clearAllMocks();
    mockGetCliente.mockResolvedValue(sampleCliente);
    mockRefreshSession.mockResolvedValue(undefined);
  });

  afterEach(() => {
    cleanup();
  });

  it('renders read-only CPF, birth date, and status badge alongside populated form fields', async () => {
    renderProfilePage();

    expect(await screen.findByText('123.456.789-01')).toBeInTheDocument();
    expect(screen.getByText('14/05/1992')).toBeInTheDocument();
    expect(screen.getAllByText('Ativo').length).toBeGreaterThan(0);

    expect(screen.getByLabelText(/Nome completo/i)).toHaveValue('Maria Clara');
    expect(screen.getByLabelText(/E-mail/i)).toHaveValue('maria@bigbank.dev');
    expect(screen.getByLabelText(/Telefone/i)).toHaveValue('(11) 99999-0000');
    expect(screen.getByLabelText(/Endereço/i)).toHaveValue('Av. Paulista, 1000');

    expect(screen.getByRole('button', { name: 'Salvar alterações' })).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Descartar' })).toBeDisabled();
  });

  it('saves profile edits, refreshes auth session, and shows success toast', async () => {
    const user = userEvent.setup();
    const updatedCliente: ClienteResponse = {
      ...sampleCliente,
      nome: 'Maria Clara Souza',
      email: 'maria.souza@bigbank.dev',
    };
    mockAtualizarCliente.mockResolvedValueOnce(updatedCliente);

    renderProfilePage();

    const nameInput = await screen.findByLabelText(/Nome completo/i);
    const emailInput = screen.getByLabelText(/E-mail/i);

    await user.clear(nameInput);
    await user.type(nameInput, 'Maria Clara Souza');
    await user.clear(emailInput);
    await user.type(emailInput, 'maria.souza@bigbank.dev');

    const saveBtn = screen.getByRole('button', { name: 'Salvar alterações' });
    expect(saveBtn).toBeEnabled();
    await user.click(saveBtn);

    await waitFor(() => {
      expect(mockAtualizarCliente).toHaveBeenCalledWith('cli-1', {
        nome: 'Maria Clara Souza',
        email: 'maria.souza@bigbank.dev',
        telefone: '(11) 99999-0000',
        endereco: 'Av. Paulista, 1000',
      });
    });

    await waitFor(() => {
      expect(mockRefreshSession).toHaveBeenCalledTimes(1);
    });

    expect(await screen.findByText('Perfil atualizado com sucesso')).toBeInTheDocument();
    expect(screen.getByRole('button', { name: 'Salvar alterações' })).toBeDisabled();
  });

  it('maps RFC 9457 400 campos directly to inline field errors', async () => {
    const user = userEvent.setup();
    mockAtualizarCliente.mockRejectedValueOnce(
      new ApiError({
        status: 400,
        title: 'Dados inválidos',
        detail: 'Verifique os campos destacados.',
        campos: {
          email: 'E-mail em formato inválido.',
          telefone: 'Telefone obrigatório.',
        },
      }),
    );

    renderProfilePage();

    const emailInput = await screen.findByLabelText(/E-mail/i);
    await user.clear(emailInput);
    await user.type(emailInput, 'email-invalido');

    await user.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    expect(await screen.findByText('E-mail em formato inválido.')).toBeInTheDocument();
    expect(screen.getByText('Telefone obrigatório.')).toBeInTheDocument();
    expect(emailInput).toHaveAttribute('aria-invalid', 'true');
  });

  it('renders AlertBanner with role=alert on 409 conflict', async () => {
    const user = userEvent.setup();
    mockAtualizarCliente.mockRejectedValueOnce(
      new ApiError({
        status: 409,
        title: 'Conflito de e-mail',
        detail: 'Este e-mail já está em uso por outro cliente.',
      }),
    );

    renderProfilePage();

    const emailInput = await screen.findByLabelText(/E-mail/i);
    await user.clear(emailInput);
    await user.type(emailInput, 'duplicado@bigbank.dev');

    await user.click(screen.getByRole('button', { name: 'Salvar alterações' }));

    const alert = await screen.findByRole('alert');
    expect(alert).toHaveTextContent('Conflito de e-mail');
    expect(alert).toHaveTextContent('Este e-mail já está em uso por outro cliente.');
  });

  it('restores original server values when clicking Descartar', async () => {
    const user = userEvent.setup();
    renderProfilePage();

    const addressInput = await screen.findByLabelText(/Endereço/i);
    await user.clear(addressInput);
    await user.type(addressInput, 'Rua das Flores, 99');

    const discardBtn = screen.getByRole('button', { name: 'Descartar' });
    expect(discardBtn).toBeEnabled();
    await user.click(discardBtn);

    expect(addressInput).toHaveValue('Av. Paulista, 1000');
    expect(discardBtn).toBeDisabled();
    expect(screen.getByRole('button', { name: 'Salvar alterações' })).toBeDisabled();
  });
});
