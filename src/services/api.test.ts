import { afterEach, describe, expect, it, vi } from 'vitest';
import { ApiTranslationService } from './api';

describe('Mayura translation adapter', () => {
  afterEach(() => vi.unstubAllGlobals());

  it('sends Kannada input to the Kannada to Hindi endpoint', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ translatedText: 'नमस्ते' }), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);
    await expect(new ApiTranslationService().kannadaToHindi('ನಮಸ್ಕಾರ')).resolves.toBe('नमस्ते');
    expect(fetchMock).toHaveBeenCalledWith('/api/translation/kannada-to-hindi', expect.objectContaining({ method: 'POST', body: JSON.stringify({ text: 'ನಮಸ್ಕಾರ' }) }));
  });

  it('sends Hindi input to the Hindi to Kannada endpoint', async () => {
    const fetchMock = vi.fn().mockResolvedValue(new Response(JSON.stringify({ translatedText: 'ನಮಸ್ಕಾರ' }), { status: 200 }));
    vi.stubGlobal('fetch', fetchMock);
    await expect(new ApiTranslationService().hindiToKannada('नमस्ते')).resolves.toBe('ನಮಸ್ಕಾರ');
    expect(fetchMock).toHaveBeenCalledWith('/api/translation/hindi-to-kannada', expect.objectContaining({ method: 'POST', body: JSON.stringify({ text: 'नमस्ते' }) }));
  });

  it('surfaces API errors for retry and correction in the UI', async () => {
    vi.stubGlobal('fetch', vi.fn().mockResolvedValue(new Response(JSON.stringify({ error: 'Rate limit reached.' }), { status: 429 })));
    await expect(new ApiTranslationService().kannadaToHindi('ನಮಸ್ಕಾರ')).rejects.toThrow('Rate limit reached.');
  });
});
