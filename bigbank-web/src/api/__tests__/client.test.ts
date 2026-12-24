import { afterEach, describe, expect, it, vi } from 'vitest';
import { apiRequest, configureApiAuth, resolveApiBaseUrl } from '../client';
import { getTitularResumo } from '../endpoints';

describe('resolveApiBaseUrl', () => {
  it('defaults to localhost in development when unset', () => {
    expect(resolveApiBaseUrl(undefined, false)).toBe('http://localhost:8080');
    expect(resolveApiBaseUrl('   ', false)).toBe('http://localhost:8080');
  });

  it('throws in production when unset', () => {
    expect(() => resolveApiBaseUrl(undefined, true)).toThrow(/VITE_API_URL/);
    expect(() => resolveApiBaseUrl('', true)).toThrow(/VITE_API_URL/);
  });

  it('allows https URLs and strips trailing slashes', () => {
    expect(resolveApiBaseUrl('https://api.bigbank.example///', true)).toBe(
      'https://api.bigbank.example',
    );
  });

  it('allows http only for loopback hosts', () => {
    expect(resolveApiBaseUrl('http://localhost:8080/', true)).toBe('http://localhost:8080');
    expect(resolveApiBaseUrl('http://127.0.0.1:8080/', true)).toBe('http://127.0.0.1:8080');
    expect(resolveApiBaseUrl('http://[::1]:8080/', true)).toBe('http://[::1]:8080');
  });

  it('rejects non-localhost http and unsupported protocols', () => {
    expect(() => resolveApiBaseUrl('http://api.bigbank.example', true)).toThrow(/insegura/i);
    expect(() => resolveApiBaseUrl('http://api.bigbank.example', false)).toThrow(/insegura/i);
    expect(() => resolveApiBaseUrl('ftp://api.bigbank.example', true)).toThrow(/insegura/i);
    expect(() => resolveApiBaseUrl('not-a-url', true)).toThrow(/inválida/i);
  });
});

describe('apiRequest onUnauthorized token capture', () => {
  afterEach(() => {
    vi.restoreAllMocks();
    configureApiAuth({ getToken: () => null, onUnauthorized: () => undefined });
  });

  it('passes the token captured before fetch even if current token changes', async () => {
    let currentToken: string | null = 'token-a';
    const onUnauthorized = vi.fn();

    configureApiAuth({
      getToken: () => currentToken,
      onUnauthorized,
    });

    vi.spyOn(globalThis, 'fetch').mockImplementationOnce(async () => {
      // Token switches while the request is in flight.
      currentToken = 'token-b';
      return new Response(JSON.stringify({ title: 'Não autenticado', detail: 'Expirado' }), {
        status: 401,
        headers: { 'Content-Type': 'application/problem+json' },
      });
    });

    await expect(apiRequest('/api/v1/auth/me')).rejects.toThrow();
    expect(onUnauthorized).toHaveBeenCalledTimes(1);
    expect(onUnauthorized).toHaveBeenCalledWith('token-a');
  });
});

describe('getTitularResumo validation', () => {
  it('rejects non-positive or non-integer account numbers', () => {
    expect(() => getTitularResumo(0)).toThrow(/Número da conta inválido/);
    expect(() => getTitularResumo(-10)).toThrow(/Número da conta inválido/);
    expect(() => getTitularResumo(12.5)).toThrow(/Número da conta inválido/);
    expect(() => getTitularResumo(Number.NaN)).toThrow(/Número da conta inválido/);
  });
});
