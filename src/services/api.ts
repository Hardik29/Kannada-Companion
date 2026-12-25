import type { SpeechRecognitionService, TextToSpeechService, TranslationService } from './interfaces';

async function jsonRequest<T>(url: string, init?: RequestInit): Promise<T> {
  let response: Response;
  try { response = await fetch(url, init); } catch { throw new Error('Could not reach the translation service. Check your connection and try again.'); }
  const data = await response.json().catch(() => ({})) as { error?: string } & T;
  if (!response.ok) throw new Error(data.error || `Request failed (${response.status}).`);
  return data;
}
const post = (text: string) => ({ method: 'POST', headers: { 'content-type': 'application/json' }, body: JSON.stringify({ text }) });

export class ApiSpeechService implements SpeechRecognitionService {
  async transcribe(recording: Blob): Promise<string> {
    const form = new FormData();
    const ext = recording.type.includes('mp4') ? 'm4a' : recording.type.includes('ogg') ? 'ogg' : 'webm';
    form.append('audio', recording, `recording.${ext}`);
    return (await jsonRequest<{ transcript: string }>('/api/speech/transcribe', { method: 'POST', body: form })).transcript;
  }
}
export class ApiTranslationService implements TranslationService {
  async kannadaToHindi(text: string) { return (await jsonRequest<{ translatedText: string }>('/api/translation/kannada-to-hindi', post(text))).translatedText; }
  async hindiToKannada(text: string) { return (await jsonRequest<{ translatedText: string }>('/api/translation/hindi-to-kannada', post(text))).translatedText; }
}
export class ApiVoiceService implements TextToSpeechService {
  async speakKannada(text: string): Promise<Blob> {
    const encoded = (await jsonRequest<{ audio: string }>('/api/voice/kannada', post(text))).audio;
    const bytes = Uint8Array.from(atob(encoded), c => c.charCodeAt(0));
    return new Blob([bytes], { type: 'audio/mpeg' });
  }
}
