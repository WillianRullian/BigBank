import type { ProblemDetail } from './types';

export interface ApiErrorOptions {
  status: number;
  title: string;
  detail: string;
  type?: string;
  campos?: Record<string, string>;
}

export class ApiError extends Error {
  readonly status: number;
  readonly title: string;
  readonly detail: string;
  readonly type?: string;
  readonly campos?: Record<string, string>;

  constructor(options: ApiErrorOptions) {
    super(options.detail || options.title);
    this.name = 'ApiError';
    this.status = options.status;
    this.title = options.title;
    this.detail = options.detail;
    this.type = options.type;
    this.campos = options.campos;
  }
}

function defaultMessageForStatus(status: number): { title: string; detail: string } {
  switch (status) {
    case 400:
      return {
        title: 'Requisição inválida',
        detail: 'Verifique os dados informados e tente novamente.',
      };
    case 401:
      return {
        title: 'Não autenticado',
        detail: 'Sua sessão expirou ou as credenciais são inválidas.',
      };
    case 403:
      return {
        title: 'Acesso negado',
        detail: 'Você não tem permissão para realizar esta operação.',
      };
    case 404:
      return {
        title: 'Recurso não encontrado',
        detail: 'O registro solicitado não foi encontrado.',
      };
    case 409:
      return {
        title: 'Conflito de dados',
        detail: 'A operação entra em conflito com o estado atual do registro.',
      };
    case 422:
      return {
        title: 'Regra de negócio violada',
        detail: 'A operação não pôde ser concluída pelas regras bancárias vigentes.',
      };
    default:
      if (status >= 500) {
        return {
          title: 'Erro no servidor',
          detail: 'Não foi possível concluir a solicitação agora. Tente novamente em instantes.',
        };
      }
      return {
        title: 'Erro na solicitação',
        detail: 'Não foi possível processar sua requisição.',
      };
  }
}

function isRecord(value: unknown): value is Record<string, unknown> {
  return typeof value === 'object' && value !== null && !Array.isArray(value);
}

function extractCampos(value: unknown): Record<string, string> | undefined {
  if (!isRecord(value)) {
    return undefined;
  }
  const entries: Array<[string, string]> = [];
  for (const [key, msg] of Object.entries(value)) {
    if (typeof msg === 'string' && msg.trim().length > 0) {
      entries.push([key, msg]);
    }
  }
  return entries.length > 0 ? Object.fromEntries(entries) : undefined;
}

export async function parseProblemDetail(response: Response): Promise<ApiError> {
  const fallback = defaultMessageForStatus(response.status);
  const contentType = response.headers.get('content-type') ?? '';
  const looksJson =
    contentType.includes('application/problem+json') || contentType.includes('application/json');

  if (!looksJson) {
    return new ApiError({
      status: response.status,
      title: fallback.title,
      detail: fallback.detail,
    });
  }

  let body: unknown;
  try {
    const text = await response.text();
    if (!text.trim()) {
      return new ApiError({
        status: response.status,
        title: fallback.title,
        detail: fallback.detail,
      });
    }
    body = JSON.parse(text);
  } catch {
    return new ApiError({
      status: response.status,
      title: fallback.title,
      detail: fallback.detail,
    });
  }

  if (!isRecord(body)) {
    return new ApiError({
      status: response.status,
      title: fallback.title,
      detail: fallback.detail,
    });
  }

  const problem = body as ProblemDetail;
  const title =
    typeof problem.title === 'string' && problem.title.trim().length > 0
      ? problem.title.trim()
      : fallback.title;
  const detail =
    typeof problem.detail === 'string' && problem.detail.trim().length > 0
      ? problem.detail.trim()
      : fallback.detail;
  const type =
    typeof problem.type === 'string' && problem.type.trim().length > 0
      ? problem.type.trim()
      : undefined;
  const campos = extractCampos(problem.campos);

  return new ApiError({
    status: typeof problem.status === 'number' ? problem.status : response.status,
    title,
    detail,
    type,
    campos,
  });
}
