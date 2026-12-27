import { apiRequest } from './client';
import type {
  AtualizarClienteRequest,
  ClienteResponse,
  ContaResponse,
  DashboardClienteResponse,
  DashboardGestorResponse,
  ExtratoQueryParams,
  GestorResponse,
  LoginRequest,
  LoginResponse,
  PaginaResponse,
  SimulacaoEmprestimoDto,
  SimularEmprestimoRequest,
  TitularResumoResponse,
  TransacaoResponse,
  TransferenciaRequest,
  TransferenciaResponse,
  UsuarioAutenticado,
  ValorOperacaoRequest,
} from './types';

export interface PaginationParams {
  apenasAtivos?: boolean;
  page?: number;
  size?: number;
}

function buildPaginationQuery(params: PaginationParams = {}): string {
  const search = new URLSearchParams();
  if (params.apenasAtivos !== undefined) {
    search.set('apenasAtivos', String(params.apenasAtivos));
  }
  if (params.page !== undefined) {
    search.set('page', String(params.page));
  }
  if (params.size !== undefined) {
    search.set('size', String(params.size));
  }
  const query = search.toString();
  return query ? `?${query}` : '';
}

export function login(credentials: LoginRequest): Promise<LoginResponse> {
  return apiRequest<LoginResponse>('/api/v1/auth/login', {
    method: 'POST',
    body: credentials,
    skipAuthHandler: true,
  });
}

export function getMe(options: { signal?: AbortSignal } = {}): Promise<UsuarioAutenticado> {
  return apiRequest<UsuarioAutenticado>('/api/v1/auth/me', { signal: options.signal });
}

export function listGestores(
  params: PaginationParams = {},
  options: { signal?: AbortSignal } = {},
): Promise<PaginaResponse<GestorResponse>> {
  return apiRequest<PaginaResponse<GestorResponse>>(
    `/api/v1/auth/gestores${buildPaginationQuery(params)}`,
    { signal: options.signal },
  );
}

export function listClientes(
  params: PaginationParams = {},
  options: { signal?: AbortSignal } = {},
): Promise<PaginaResponse<ClienteResponse>> {
  return apiRequest<PaginaResponse<ClienteResponse>>(
    `/api/v1/clientes${buildPaginationQuery(params)}`,
    { signal: options.signal },
  );
}

export function simulateLoan(
  payload: SimularEmprestimoRequest,
  options: { signal?: AbortSignal } = {},
): Promise<SimulacaoEmprestimoDto> {
  return apiRequest<SimulacaoEmprestimoDto>('/api/v1/produtos/emprestimos/simulacao', {
    method: 'POST',
    body: payload,
    signal: options.signal,
  });
}

function encodeNumeroConta(numeroConta: number): string {
  if (!Number.isSafeInteger(numeroConta) || numeroConta <= 0) {
    throw new Error('Número da conta inválido.');
  }
  return encodeURIComponent(String(numeroConta));
}

function encodeClienteId(clienteId: string): string {
  const trimmed = clienteId.trim();
  if (trimmed.length === 0) {
    throw new Error('Identificador do cliente inválido.');
  }
  return encodeURIComponent(trimmed);
}

function buildExtratoQuery(params: ExtratoQueryParams = {}): string {
  const search = new URLSearchParams();
  if (params.inicio) {
    search.set('inicio', params.inicio);
  }
  if (params.fim) {
    search.set('fim', params.fim);
  }
  if (params.tipo) {
    search.set('tipo', params.tipo);
  }
  if (params.page !== undefined) {
    if (!Number.isSafeInteger(params.page) || params.page < 0) {
      throw new Error('Número da página inválido.');
    }
    search.set('page', String(params.page));
  }
  if (params.size !== undefined) {
    if (!Number.isSafeInteger(params.size) || params.size < 1 || params.size > 100) {
      throw new Error('Tamanho da página inválido.');
    }
    search.set('size', String(params.size));
  }
  const query = search.toString();
  return query ? `?${query}` : '';
}

export function getTitularResumo(
  numeroConta: number,
  options: { signal?: AbortSignal } = {},
): Promise<TitularResumoResponse> {
  return apiRequest<TitularResumoResponse>(
    `/api/v1/contas/${encodeNumeroConta(numeroConta)}/titular-resumo`,
    { signal: options.signal },
  );
}

export function listContasByCliente(
  clienteId: string,
  options: { signal?: AbortSignal } = {},
): Promise<ContaResponse[]> {
  return apiRequest<ContaResponse[]>(
    `/api/v1/contas/cliente/${encodeClienteId(clienteId)}`,
    { signal: options.signal },
  );
}

export function depositar(
  numeroConta: number,
  payload: ValorOperacaoRequest,
): Promise<ContaResponse> {
  return apiRequest<ContaResponse>(
    `/api/v1/contas/${encodeNumeroConta(numeroConta)}/depositos`,
    {
      method: 'POST',
      body: payload,
    },
  );
}

export function sacar(
  numeroConta: number,
  payload: ValorOperacaoRequest,
): Promise<ContaResponse> {
  return apiRequest<ContaResponse>(
    `/api/v1/contas/${encodeNumeroConta(numeroConta)}/saques`,
    {
      method: 'POST',
      body: payload,
    },
  );
}

export function transferir(payload: TransferenciaRequest): Promise<TransferenciaResponse> {
  return apiRequest<TransferenciaResponse>('/api/v1/contas/transferencias', {
    method: 'POST',
    body: payload,
  });
}

export function getExtrato(
  numeroConta: number,
  params: ExtratoQueryParams = {},
  options: { signal?: AbortSignal } = {},
): Promise<PaginaResponse<TransacaoResponse>> {
  return apiRequest<PaginaResponse<TransacaoResponse>>(
    `/api/v1/contas/${encodeNumeroConta(numeroConta)}/extrato${buildExtratoQuery(params)}`,
    { signal: options.signal },
  );
}

export function getCliente(
  clienteId: string,
  options: { signal?: AbortSignal } = {},
): Promise<ClienteResponse> {
  return apiRequest<ClienteResponse>(
    `/api/v1/clientes/${encodeClienteId(clienteId)}`,
    { signal: options.signal },
  );
}

export function atualizarCliente(
  clienteId: string,
  payload: AtualizarClienteRequest,
): Promise<ClienteResponse> {
  return apiRequest<ClienteResponse>(
    `/api/v1/clientes/${encodeClienteId(clienteId)}`,
    {
      method: 'PUT',
      body: payload,
    },
  );
}

export function getDashboardCliente(
  clienteId: string,
  options: { signal?: AbortSignal } = {},
): Promise<DashboardClienteResponse> {
  return apiRequest<DashboardClienteResponse>(
    `/api/v1/dashboard/cliente/${encodeURIComponent(clienteId)}`,
    { signal: options.signal },
  );
}

export function getDashboardGestor(
  options: { signal?: AbortSignal } = {},
): Promise<DashboardGestorResponse> {
  return apiRequest<DashboardGestorResponse>('/api/v1/dashboard/gestor', {
    signal: options.signal,
  });
}
