import { sarvamRequest } from './sarvam.js';

export interface TextToSpeechService { speak(text: string): Promise<string>; }

export class BulbulVoiceService implements TextToSpeechService {
  async speak(text: string): Promise<string> {
    const response = await sarvamRequest('/text-to-speech', {
      method: 'POST', headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ text, language_code: 'kn-IN', model: 'bulbul:v3', speaker: 'shubh', output_audio_codec: 'mp3' })
    });
    const data = await response.json() as { audios?: string[] };
    if (!data.audios?.[0]) throw new Error('Voice service returned no audio.');
    return data.audios[0];
  }
}
