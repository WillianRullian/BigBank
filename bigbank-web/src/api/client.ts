import { ApiError, parseProblemDetail } from './problemDetail';

const LOOPBACK_HOSTS = new Set(['localhost', '127.0.0.1', '[::1]', '::1']);

export function resolveApiBaseUrl(
  raw: string | undefined = import.meta.env.VITE_API_URL,
  isProd: boolean = import.meta.env.PROD,
): string {
  const trimmed = raw?.trim() ?? '';

  if (!trimmed) {
    if (isProd) {
      throw new Error(
        'VITE_API_URL deve ser configurada em produção com uma URL HTTPS válida.',
      );
    }
    return 'http://localhost:8080';
  }

  let parsed: URL;
  try {
    parsed = new URL(trimmed);
  } catch {
    throw new Error(`VITE_API_URL inválida: "${trimmed}".`);
  }

  const isHttps = parsed.protocol === 'https:';
  const isLocalHttp =
    parsed.protocol === 'http:' && LOOPBACK_HOSTS.has(parsed.hostname.toLowerCase());

  if (!isHttps && !isLocalHttp) {
    throw new Error(
      `VITE_API_URL insegura ou não suportada ("${trimmed}"). Utilize HTTPS em produção ou HTTP apenas em localhost.`,
    );
  }

  return trimmed.replace(/\/+$/, '');
}

export const API_BASE_URL = resolveApiBaseUrl();

export interface ApiAuthConfig {
  getToken: () => string | null;
  onUnauthorized?: (failedToken: string | null) => void;
}

let authConfig: ApiAuthConfig = {
  getToken: () => null,
  onUnauthorized: () => undefined,
};

export function configureApiAuth(config: ApiAuthConfig): void {
  authConfig = config;
}

export interface ApiRequestOptions extends Omit<RequestInit, 'body'> {
  body?: unknown;
  skipAuthHandler?: boolean;
}

function buildUrl(path: string): string {
  const normalizedPath = path.startsWith('/') ? path : `/${path}`;
  return `${API_BASE_URL}${normalizedPath}`;
}

export async function apiRequest<T>(path: string, options: ApiRequestOptions = {}): Promise<T> {
  const { body, headers: customHeaders, skipAuthHandler = false, ...rest } = options;

  const headers = new Headers(customHeaders);
  if (!headers.has('Accept')) {
    headers.set('Accept', 'application/json, application/problem+json');
  }

  const requestToken = authConfig.getToken();
  if (requestToken && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${requestToken}`);
  }

  const hasBody = body !== undefined;
  let serializedBody: BodyInit | undefined;
  if (hasBody) {
    if (body instanceof FormData || typeof body === 'string') {
      serializedBody = body;
    } else {
      if (!headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json');
      }
      serializedBody = JSON.stringify(body);
    }
  }

  let response: Response;
  try {
    response = await fetch(buildUrl(path), {
      ...rest,
      headers,
      body: serializedBody,
    });
  } catch (error) {
    if (error instanceof DOMException && error.name === 'AbortError') {
      throw error;
    }
    throw new ApiError({
      status: 0,
      title: 'Falha de conexão',
      detail:
        'Não foi possível se conectar ao servidor BigBank. Verifique sua conexão e tente novamente.',
    });
  }

  if (response.status === 401 && !skipAuthHandler) {
    authConfig.onUnauthorized?.(requestToken);
  }

  if (!response.ok) {
    throw await parseProblemDetail(response);
  }

  if (response.status === 204) {
    return undefined as T;
  }

  const contentType = response.headers.get('content-type') ?? '';
  if (!contentType.includes('application/json')) {
    return undefined as T;
  }

  return (await response.json()) as T;
}
