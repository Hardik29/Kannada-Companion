import express from 'express';
import multer from 'multer';
import { existsSync } from 'node:fs';
import { z } from 'zod';
import { SaarasSpeechService } from './server/speechService.js';
import { MayuraTranslationService } from './server/translationService.js';
import { BulbulVoiceService } from './server/voiceService.js';
import { SarvamError } from './server/sarvam.js';

if (existsSync('.env')) process.loadEnvFile('.env');

const app = express();
const upload = multer({ storage: multer.memoryStorage(), limits: { fileSize: 12 * 1024 * 1024, files: 1 } });
const speech = new SaarasSpeechService();
const translation = new MayuraTranslationService();
const voice = new BulbulVoiceService();
const textInput = z.object({ text: z.string().trim().min(1).max(1000) });
app.disable('x-powered-by');
app.use(express.json({ limit: '16kb' }));

app.get('/api/status', (_req, res) => res.json({ mode: process.env.SARVAM_API_KEY ? 'live' : 'demo' }));

app.post('/api/speech/transcribe', upload.single('audio'), async (req, res, next) => {
  try {
    if (!req.file) { res.status(400).json({ error: 'An audio recording is required.' }); return; }
    const language = z.enum(['kn-IN', 'hi-IN']).safeParse(req.body.language_code || 'kn-IN');
    if (!language.success) { res.status(400).json({ error: 'Choose Kannada or Hindi speech input.' }); return; }
    const transcript = await speech.transcribe(req.file.buffer, req.file.originalname || 'recording.webm', req.file.mimetype || 'audio/webm', language.data);
    res.json({ transcript });
  } catch (error) { next(error); }
});

app.post('/api/translation/kannada-to-hindi', async (req, res, next) => {
  try {
    const { text } = textInput.parse(req.body);
    res.json({ translatedText: await translation.translate(text, 'kn-IN', 'hi-IN') });
  } catch (error) { next(error); }
});
app.post('/api/translation/hindi-to-kannada', async (req, res, next) => {
  try {
    const { text } = textInput.parse(req.body);
    res.json({ translatedText: await translation.translate(text, 'hi-IN', 'kn-IN') });
  } catch (error) { next(error); }
});
app.post('/api/voice/kannada', async (req, res, next) => {
  try {
    const { text } = textInput.parse(req.body);
    res.json({ audio: await voice.speak(text) });
  } catch (error) { next(error); }
});

app.use((error: unknown, _req: express.Request, res: express.Response, _next: express.NextFunction) => {
  if (error instanceof z.ZodError) { res.status(400).json({ error: 'Enter between 1 and 1,000 characters.' }); return; }
  if (error instanceof multer.MulterError) { res.status(413).json({ error: 'Recording is too large. Keep clips under 30 seconds.' }); return; }
  if (error instanceof SarvamError) { res.status(error.status).json({ error: error.message }); return; }
  console.error('Request failed:', error instanceof Error ? error.message : 'Unknown error');
  res.status(500).json({ error: 'Something went wrong. Please try again.' });
});

const port = Number(process.env.PORT || 3001);
app.listen(port, () => console.info(`Kannada Companion API listening on :${port} (${process.env.SARVAM_API_KEY ? 'live' : 'demo'})`));
export default app;
