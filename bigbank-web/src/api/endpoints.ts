import { apiRequest } from './client';
import type {
  ClienteResponse,
  DashboardClienteResponse,
  DashboardGestorResponse,
  GestorResponse,
  LoginRequest,
  LoginResponse,
  PaginaResponse,
  SimulacaoEmprestimoDto,
  SimularEmprestimoRequest,
  TitularResumoResponse,
  UsuarioAutenticado,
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

export function getMe(): Promise<UsuarioAutenticado> {
  return apiRequest<UsuarioAutenticado>('/api/v1/auth/me');
}

export function listGestores(params: PaginationParams = {}): Promise<PaginaResponse<GestorResponse>> {
  return apiRequest<PaginaResponse<GestorResponse>>(
    `/api/v1/auth/gestores${buildPaginationQuery(params)}`,
  );
}

export function listClientes(
  params: PaginationParams = {},
): Promise<PaginaResponse<ClienteResponse>> {
  return apiRequest<PaginaResponse<ClienteResponse>>(
    `/api/v1/clientes${buildPaginationQuery(params)}`,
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

export function getTitularResumo(numeroConta: number): Promise<TitularResumoResponse> {
  return apiRequest<TitularResumoResponse>(`/api/v1/contas/${numeroConta}/titular-resumo`);
}

export function getDashboardCliente(clienteId: string): Promise<DashboardClienteResponse> {
  return apiRequest<DashboardClienteResponse>(
    `/api/v1/dashboard/cliente/${encodeURIComponent(clienteId)}`,
  );
}

export function getDashboardGestor(): Promise<DashboardGestorResponse> {
  return apiRequest<DashboardGestorResponse>('/api/v1/dashboard/gestor');
}
