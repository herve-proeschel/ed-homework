import { afterEach, describe, expect, it, vi } from 'vitest';

afterEach(() => {
  vi.unstubAllEnvs();
  vi.unstubAllGlobals();
  vi.resetModules();
});

async function setupNative(responses) {
  vi.stubEnv('MODE', 'android');
  vi.resetModules();
  const calls = [];
  const mockWindow = {
    AndroidNative: {
      request(id, raw) {
        calls.push(JSON.parse(raw));
        const response = responses.shift();
        queueMicrotask(() => mockWindow.receiveNativeResponse(id, response));
      },
    },
  };
  vi.stubGlobal('window', mockWindow);
  const { EdClient } = await import('./edClient');
  return { client: new EdClient(), calls };
}

function nativeResponse(status, body = '', headers = {}) {
  const bytes = new TextEncoder().encode(body);
  return { status, body: btoa(String.fromCharCode(...bytes)), headers };
}

describe('Android native transport', () => {
  it('initializes GTK and forwards login, session headers and document bytes', async () => {
    const { client, calls } = await setupNative([
      nativeResponse(200, '', { 'x-all-cookies': 'GTK=abc; session=xyz' }),
      nativeResponse(200, JSON.stringify({ code: 200, token: 'auth-token' }), { '2fa-token': 'two-factor' }),
      nativeResponse(200, 'PDF', { 'Content-Type': 'application/pdf' }),
    ]);

    await client.initGtk();
    expect(client.savedGtk).toBe('abc');
    await client.login(' user ', 'password', []);
    const document = await client.downloadDocument(42);

    expect(calls[0].path).toContain('/v3/login.awp?gtk=1');
    expect(calls[1].method).toBe('POST');
    expect(calls[1].headers['x-gtk']).toBe('abc');
    expect(calls[1].headers['x-cookies']).toBe('GTK=abc; session=xyz');
    expect(JSON.parse(new URLSearchParams(calls[1].body).get('data')).identifiant).toBe('user');
    expect(calls[2].headers['X-Token']).toBe('auth-token');
    expect(await document.text()).toBe('PDF');
    expect(document.type).toBe('application/pdf');
  });

  it('stops before login when initialization is refused', async () => {
    const { client, calls } = await setupNative([
      nativeResponse(403, JSON.stringify({ message: 'Accès refusé' })),
    ]);
    await expect(client.initGtk()).rejects.toThrow('Accès refusé');
    expect(calls).toHaveLength(1);
  });

  it('propagates native network errors', async () => {
    const { client } = await setupNative([{ error: 'Réseau indisponible' }]);
    await expect(client.initGtk()).rejects.toThrow('Réseau indisponible');
  });
});
