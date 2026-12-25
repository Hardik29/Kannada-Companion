export interface SpeechRecognitionService { transcribe(recording: Blob): Promise<string>; }
export interface TranslationService { kannadaToHindi(text: string): Promise<string>; hindiToKannada(text: string): Promise<string>; }
export interface TextToSpeechService { speakKannada(text: string): Promise<Blob>; }
