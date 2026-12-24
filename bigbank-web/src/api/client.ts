import { ApiError, parseProblemDetail } from './problemDetail';

export const API_BASE_URL = (import.meta.env.VITE_API_URL || 'http://localhost:8080').replace(
  /\/+$/,
  '',
);

export interface ApiAuthConfig {
  getToken: () => string | null;
  onUnauthorized: () => void;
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

  const token = authConfig.getToken();
  if (token && !headers.has('Authorization')) {
    headers.set('Authorization', `Bearer ${token}`);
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
    authConfig.onUnauthorized();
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
