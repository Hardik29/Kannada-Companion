import { sarvamRequest } from './sarvam.js';

export type LanguageCode = 'kn-IN' | 'hi-IN';
export interface TranslationService { translate(input: string, source: LanguageCode, target: LanguageCode): Promise<string>; }

export class MayuraTranslationService implements TranslationService {
  async translate(input: string, source: LanguageCode, target: LanguageCode): Promise<string> {
    const response = await sarvamRequest('/translate', {
      method: 'POST', headers: { 'content-type': 'application/json' },
      body: JSON.stringify({ input, source_language_code: source, target_language_code: target, model: 'mayura:v1', mode: 'modern-colloquial', output_script: 'fully-native' })
    });
    const data = await response.json() as { translated_text?: string };
    if (typeof data.translated_text !== 'string') throw new Error('Translation returned no text.');
    return data.translated_text;
  }
}
