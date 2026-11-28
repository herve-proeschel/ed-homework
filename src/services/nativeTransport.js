let nextId = 0;
const pending = new Map();

export function requestNative(path, options = {}) {
  if (!window.AndroidNative) {
    return Promise.reject(new Error('Le composant réseau Android est indisponible.'));
  }
  return new Promise((resolve, reject) => {
    const id = ++nextId;
    pending.set(id, { resolve, reject });
    try {
      window.AndroidNative.request(id, JSON.stringify({
        path,
        method: options.method || 'GET',
        headers: options.headers || {},
        body: options.body || '',
      }));
    } catch (error) {
      pending.delete(id);
      reject(error);
    }
  });
}

if (import.meta.env.MODE === 'android') {
  window.receiveNativeResponse = (id, result) => {
    const request = pending.get(id);
    if (!request) return;
    pending.delete(id);
    if (result.error) {
      request.reject(new Error(result.error));
      return;
    }
    try {
      const binary = atob(result.body);
      const bytes = Uint8Array.from(binary, (char) => char.charCodeAt(0));
      request.resolve(new Response(bytes.length ? bytes : null, {
        status: result.status,
        headers: result.headers,
      }));
    } catch (error) {
      request.reject(error);
    }
  };
}
