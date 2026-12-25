import { sarvamRequest } from './sarvam.js';

export interface SpeechRecognitionService { transcribe(audio: Buffer, filename: string, mimeType: string): Promise<string>; }

export class SaarasSpeechService implements SpeechRecognitionService {
  async transcribe(audio: Buffer, filename: string, mimeType: string): Promise<string> {
    const form = new FormData();
    form.append('file', new Blob([new Uint8Array(audio)], { type: mimeType }), filename);
    form.append('model', 'saaras:v4');
    form.append('mode', 'transcribe');
    form.append('language_code', 'kn-IN');
    const response = await sarvamRequest('/speech-to-text', { method: 'POST', body: form });
    const data = await response.json() as { transcript?: string };
    if (typeof data.transcript !== 'string') throw new Error('Speech recognition returned no transcript.');
    return data.transcript;
  }
}
