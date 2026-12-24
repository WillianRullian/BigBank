import { describe, expect, it } from 'vitest';
import { ApiError, parseProblemDetail } from '../problemDetail';

describe('parseProblemDetail', () => {
  it('parses RFC 9457 validation payload with campos', async () => {
    const response = new Response(
      JSON.stringify({
        type: 'https://bigbank.dev/errors/validacao-campos',
        title: 'Dados da requisição inválidos',
        status: 400,
        detail: 'Um ou mais campos falharam na validação.',
        campos: {
          identificador: 'Identificador é obrigatório',
          senha: 'Senha é obrigatória',
        },
      }),
      {
        status: 400,
        headers: { 'content-type': 'application/problem+json' },
      },
    );

    const error = await parseProblemDetail(response);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(400);
    expect(error.title).toBe('Dados da requisição inválidos');
    expect(error.detail).toBe('Um ou mais campos falharam na validação.');
    expect(error.type).toBe('https://bigbank.dev/errors/validacao-campos');
    expect(error.campos).toEqual({
      identificador: 'Identificador é obrigatório',
      senha: 'Senha é obrigatória',
    });
  });

  it('parses 422 domain rule violation detail', async () => {
    const response = new Response(
      JSON.stringify({
        type: 'https://bigbank.dev/errors/regra-negocio',
        title: 'Regra de negócio violada',
        status: 422,
        detail: 'Saldo insuficiente para realizar o saque solicitado.',
      }),
      {
        status: 422,
        headers: { 'content-type': 'application/problem+json; charset=utf-8' },
      },
    );

    const error = await parseProblemDetail(response);

    expect(error.status).toBe(422);
    expect(error.title).toBe('Regra de negócio violada');
    expect(error.detail).toBe('Saldo insuficiente para realizar o saque solicitado.');
    expect(error.message).toBe('Saldo insuficiente para realizar o saque solicitado.');
    expect(error.campos).toBeUndefined();
  });

  it('parses 401 authentication error from application/json', async () => {
    const response = new Response(
      JSON.stringify({
        title: 'Falha de autenticação',
        status: 401,
        detail: 'Credenciais inválidas.',
      }),
      {
        status: 401,
        headers: { 'content-type': 'application/json' },
      },
    );

    const error = await parseProblemDetail(response);

    expect(error.status).toBe(401);
    expect(error.title).toBe('Falha de autenticação');
    expect(error.detail).toBe('Credenciais inválidas.');
  });

  it('returns safe Portuguese fallback for non-JSON responses', async () => {
    const response = new Response('<html>502 Bad Gateway</html>', {
      status: 502,
      headers: { 'content-type': 'text/html' },
    });

    const error = await parseProblemDetail(response);

    expect(error).toBeInstanceOf(ApiError);
    expect(error.status).toBe(502);
    expect(error.title).toBe('Erro no servidor');
    expect(error.detail).toMatch(/solicitação/i);
    expect(error.campos).toBeUndefined();
  });

  it('returns safe fallback for empty or malformed JSON bodies', async () => {
    const emptyResponse = new Response('', {
      status: 403,
      headers: { 'content-type': 'application/problem+json' },
    });
    const emptyError = await parseProblemDetail(emptyResponse);
    expect(emptyError.status).toBe(403);
    expect(emptyError.title).toBe('Acesso negado');

    const malformedResponse = new Response('{not-valid-json', {
      status: 400,
      headers: { 'content-type': 'application/json' },
    });
    const malformedError = await parseProblemDetail(malformedResponse);
    expect(malformedError.status).toBe(400);
    expect(malformedError.title).toBe('Requisição inválida');
  });
});
