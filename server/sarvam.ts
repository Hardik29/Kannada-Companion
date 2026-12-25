const BASE = 'https://api.sarvam.ai';

export class SarvamError extends Error {
  constructor(message: string, readonly status = 502) { super(message); this.name = 'SarvamError'; }
}

async function request(path: string, init: RequestInit): Promise<Response> {
  const key = process.env.SARVAM_API_KEY;
  if (!key) throw new SarvamError('Sarvam API is not configured. Add SARVAM_API_KEY to the server environment.', 503);
  const headers = new Headers(init.headers);
  headers.set('api-subscription-key', key);
  const response = await fetch(`${BASE}${path}`, { ...init, headers, signal: AbortSignal.timeout(45_000) });
  if (!response.ok) {
    let detail = '';
    try { const body = await response.json() as { error?: { message?: string }; message?: string }; detail = body.error?.message ?? body.message ?? ''; } catch { /* provider may return plain text */ }
    throw new SarvamError(detail || `Sarvam request failed (${response.status}).`, response.status >= 400 && response.status < 500 ? response.status : 502);
  }
  return response;
}

export const sarvamRequest = request;
