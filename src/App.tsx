import { useEffect, useRef, useState } from 'react';
import { ArrowDownUp, ArrowRight, Check, CircleHelp, Clock3, Headphones, Mic, MicOff, Moon, Play, Send, ShieldCheck, Sparkles, Sun, Trash2, Volume2, X } from 'lucide-react';
import { appendTurn, makeTurn, type ConversationTurn } from './core/conversation';
import { ApiSpeechService, ApiTranslationService, ApiVoiceService } from './services/api';

const speech = new ApiSpeechService();
const translate = new ApiTranslationService();
const voice = new ApiVoiceService();
type Work = 'idle' | 'recording' | 'transcribing' | 'translating-in' | 'translating-out' | 'speaking';

export default function App() {
  const [mode, setMode] = useState<'loading' | 'live' | 'demo' | 'unavailable'>('loading');
  const [work, setWork] = useState<Work>('idle');
  const [turns, setTurns] = useState<ConversationTurn[]>([]);
  const [reply, setReply] = useState('');
  const [dark, setDark] = useState(false);
  const [error, setError] = useState('');
  const [canRetryReply, setCanRetryReply] = useState(false);
  const [demoOpened, setDemoOpened] = useState(false);
  const [recordSeconds, setRecordSeconds] = useState(0);
  const [audioUrl, setAudioUrl] = useState('');
  const mediaRef = useRef<MediaRecorder | null>(null);
  const streamRef = useRef<MediaStream | null>(null);
  const chunksRef = useRef<BlobPart[]>([]);
  const timerRef = useRef<number | undefined>(undefined);
  const audioRef = useRef<HTMLAudioElement>(null);

  useEffect(() => { fetch('/api/status').then(r => { if (!r.ok) throw new Error(); return r.json(); }).then(d => setMode(d.mode)).catch(() => setMode('unavailable')); }, []);
  useEffect(() => { document.documentElement.dataset.theme = dark ? 'dark' : 'light'; }, [dark]);
  useEffect(() => () => { window.clearInterval(timerRef.current); streamRef.current?.getTracks().forEach(t => t.stop()); if (audioUrl) URL.revokeObjectURL(audioUrl); }, [audioUrl]);

  const stopRecording = () => {
    window.clearInterval(timerRef.current);
    const recorder = mediaRef.current;
    if (recorder?.state === 'recording') recorder.stop();
  };
  const startRecording = async () => {
    setError('');
    if (mode !== 'live') { setError(mode === 'demo' ? 'Add your Sarvam key to the Node server to enable live speech. Use the sample conversation to preview the interface.' : 'The translation server is unavailable. Start the Node server and try again.'); return; }
    if (!navigator.mediaDevices?.getUserMedia || !window.MediaRecorder) { setError('This browser cannot record audio. Try a current version of Chrome or Safari over HTTPS.'); return; }
    try {
      const stream = await navigator.mediaDevices.getUserMedia({ audio: true });
      streamRef.current = stream;
      const mime = ['audio/webm;codecs=opus', 'audio/mp4', 'audio/webm'].find(type => MediaRecorder.isTypeSupported(type));
      const recorder = new MediaRecorder(stream, mime ? { mimeType: mime } : undefined);
      mediaRef.current = recorder; chunksRef.current = []; setRecordSeconds(0); setWork('recording');
      recorder.ondataavailable = event => { if (event.data.size) chunksRef.current.push(event.data); };
      recorder.onstop = async () => {
        stream.getTracks().forEach(track => track.stop()); streamRef.current = null;
        const blob = new Blob(chunksRef.current, { type: recorder.mimeType || 'audio/webm' });
        if (!blob.size) { setWork('idle'); return; }
        setWork('transcribing');
        try {
          const original = await speech.transcribe(blob);
          if (!original.trim()) throw new Error('No speech was detected. Move closer to the speaker and try again.');
          setWork('translating-in');
          const translated = await translate.kannadaToHindi(original);
          setTurns(current => appendTurn(current, makeTurn('incoming', original, translated)));
        } catch (e) { setError(e instanceof Error ? e.message : 'Could not process that recording.'); }
        finally { setWork('idle'); }
      };
      recorder.start();
      timerRef.current = window.setInterval(() => setRecordSeconds(s => { if (s >= 29) { stopRecording(); return 30; } return s + 1; }), 1000);
    } catch (e) {
      const denied = e instanceof DOMException && (e.name === 'NotAllowedError' || e.name === 'PermissionDeniedError');
      setError(denied ? 'Microphone access is blocked. Allow microphone access in your browser settings, then try again.' : 'Could not open the microphone. Check that it is connected and available.');
      setWork('idle');
    }
  };
  const submitReply = async () => {
    const text = reply.trim(); if (!text || work !== 'idle') return;
    if (mode !== 'live') { setError(mode === 'demo' ? 'Add your Sarvam key to the Node server to enable reply translation. Demo mode does not generate translations.' : 'The translation server is unavailable. Start the Node server and try again.'); return; }
    setError(''); setCanRetryReply(false); setWork('translating-out');
    try {
      const translated = await translate.hindiToKannada(text);
      setTurns(current => appendTurn(current, makeTurn('reply', text, translated)));
      setReply('');
    } catch (e) { setCanRetryReply(true); setError(e instanceof Error ? e.message : 'Translation failed.'); }
    finally { setWork('idle'); }
  };
  const speak = async (text: string) => {
    if (mode !== 'live') { setError(mode === 'demo' ? 'Add your Sarvam key to the Node server to enable Kannada audio.' : 'The translation server is unavailable. Start the Node server and try again.'); return; }
    setError(''); setWork('speaking');
    try {
      if (audioUrl) URL.revokeObjectURL(audioUrl);
      const url = URL.createObjectURL(await voice.speakKannada(text)); setAudioUrl(url);
      window.setTimeout(() => { audioRef.current?.play().catch(() => setError('Audio playback was blocked. Tap play in the audio controls.')); }, 0);
    } catch (e) { setError(e instanceof Error ? e.message : 'Could not make Kannada audio.'); }
    finally { setWork('idle'); }
  };
  const loadSample = () => {
    setTurns([makeTurn('incoming', 'ನಮಸ್ಕಾರ, ನಿಮಗೆ ಯಾವ ಸಹಾಯ ಬೇಕು?', 'नमस्ते, आपको किस चीज़ में मदद चाहिए?')]);
    setDemoOpened(true); setError('');
  };
  const clear = () => { setTurns([]); setReply(''); setError(''); setDemoOpened(false); if (audioUrl) { URL.revokeObjectURL(audioUrl); setAudioUrl(''); } };
  const busy = work !== 'idle' && work !== 'recording';
  const statusText = work === 'recording' ? `Listening · 00:${String(recordSeconds).padStart(2, '0')}` : work === 'transcribing' ? 'Writing down Kannada…' : work === 'translating-in' ? 'Translating to Hindi…' : work === 'translating-out' ? 'Translating to Kannada…' : work === 'speaking' ? 'Preparing Kannada voice…' : '';

  return <div className="app-shell">
    <header className="topbar">
      <a className="brand" href="#home" aria-label="Kannada Companion home"><span className="brand-mark select-none"><span>ಕ</span></span><span><b>Kannada Companion</b><small>Your Bengaluru bridge</small></span></a>
      <div className="header-actions"><span className={`mode-pill ${mode}`}><i />{mode === 'loading' ? 'Checking service' : mode === 'live' ? 'Live translation' : mode === 'demo' ? 'Demo mode' : 'Service offline'}</span><button className="icon-button theme-btn" onClick={() => setDark(v => !v)} aria-label={`Switch to ${dark ? 'light' : 'dark'} theme`}>{dark ? <Sun size={19}/> : <Moon size={19}/>}</button></div>
    </header>
    <main id="home" className="page-wrap">
      <section className="intro"><div><div className="eyebrow"><span className="eyebrow-line"/>MADE FOR EVERYDAY BENGALURU</div><h1>Every conversation,<br/><em>a little closer.</em></h1><p>Listen in Kannada. Understand in Hindi. Reply with confidence.</p></div><div className="intro-doodle" aria-hidden="true"><span className="doodle-bubble bubble-kn">ನಮಸ್ಕಾರ</span><ArrowDownUp size={25}/><span className="doodle-bubble bubble-hi">नमस्ते</span></div></section>
      <section className="translator-card">
        <div className="direction"><div className="lang"><span className="lang-dot kn-dot">ಕ</span><span><b>Kannada</b><small>ಕನ್ನಡ · kn-IN</small></span></div><span className="direction-arrow"><ArrowRight size={17}/><ArrowRight size={17}/></span><div className="lang"><span className="lang-dot hi-dot">अ</span><span><b>Hindi</b><small>हिन्दी · hi-IN</small></span></div><span className="secure-note"><ShieldCheck size={15}/> Private by design</span></div>
        <div className="listen-panel"><div className="listen-copy"><span className={`listen-icon ${work === 'recording' ? 'live' : ''}`}><Headphones size={20}/></span><div><h2>{work === 'recording' ? 'I’m listening…' : 'Hear what they’re saying'}</h2><p>{work === 'recording' ? 'Keep your phone nearby. Tap stop when they finish.' : 'Hold your phone close to the speaker, then tap listen.'}</p></div></div><button className={`listen-button ${work === 'recording' ? 'stop' : ''}`} onClick={work === 'recording' ? stopRecording : startRecording} disabled={busy || mode === 'loading'}>{work === 'recording' ? <><MicOff size={20}/> Stop listening</> : <><Mic size={20}/> Listen</>}</button></div>
        {statusText && <div className={`status-row ${work === 'recording' ? 'recording-status' : ''}`}><span className="status-indicator">{work === 'recording' ? <span className="pulse-dot"/> : <span className="mini-spinner"/>}</span>{statusText}{work === 'recording' && <span className="wave-bars"><i/><i/><i/><i/><i/></span>}</div>}
        <div className="conversation-area">
          {turns.length === 0 ? <div className="empty-state"><div className="empty-illustration"><span className="empty-card card-one">ಕನ್ನಡ</span><span className="empty-card card-two">हिन्दी</span><Sparkles size={19}/></div><h3>Your conversation starts here</h3><p>Tap Listen and the next Kannada sentence will appear in Hindi.</p>{mode === 'demo' && <button className="sample-link" onClick={loadSample}><Play size={14} fill="currentColor"/> Preview a sample conversation</button>}</div> : <div className="turn-list" aria-live="polite">{turns.map((turn, index) => <article key={turn.id} className={`turn ${turn.kind} turn-in`}><div className="turn-meta"><span className={`speaker-dot ${turn.kind}`}>{turn.kind === 'incoming' ? 'K' : 'H'}</span><b>{turn.kind === 'incoming' ? 'They said' : 'You replied'}</b><span className="turn-time"><Clock3 size={12}/>{new Date(turn.createdAt).toLocaleTimeString([], { hour: 'numeric', minute: '2-digit' })}</span>{turn.kind === 'reply' && <button className="tiny-play" aria-label="Speak Kannada translation" onClick={() => speak(turn.translation)} disabled={busy}><Volume2 size={15}/></button>}</div><div className="original-text" lang={turn.kind === 'incoming' ? 'kn' : 'hi'}>{turn.original}</div><div className="translation-line"><span className="translated-label">{turn.kind === 'incoming' ? 'HINDI' : 'KANNADA'}</span><p lang={turn.kind === 'incoming' ? 'hi' : 'kn'}>{turn.translation}</p>{turn.kind === 'reply' && <button className="play-translation" aria-label="Speak Kannada translation" onClick={() => speak(turn.translation)} disabled={busy}><Volume2 size={17}/></button>}</div>{index < turns.length - 1 && <div className="turn-divider"/>}</article>)}</div>}
        </div>
        {audioUrl && <div className="audio-player"><Volume2 size={16}/><span>Kannada audio</span><audio ref={audioRef} controls src={audioUrl}/><button className="bare-icon" aria-label="Close audio player" onClick={() => { URL.revokeObjectURL(audioUrl); setAudioUrl(''); }}><X size={16}/></button></div>}
        <div className="reply-area"><div className="reply-heading"><label htmlFor="reply">YOUR TURN <span>Hindi → Kannada</span></label><span className="reply-count">{reply.length}/1000</span></div><div className="reply-box"><textarea id="reply" maxLength={1000} value={reply} onChange={e => setReply(e.target.value)} placeholder="Type your reply in Hindi…" rows={2} lang="hi"/><button className="send-button" onClick={submitReply} disabled={!reply.trim() || busy || mode === 'loading'}>{work === 'translating-out' ? <span className="mini-spinner light"/> : <Send size={17}/>}<span>{work === 'translating-out' ? 'Translating' : 'Translate'}</span><ArrowRight size={15}/></button></div><div className="reply-hint"><span><Volume2 size={13}/> Your Kannada translation will be ready to play aloud</span><button className="speak-text-btn" onClick={() => { const latest = [...turns].reverse().find(t => t.kind === 'reply'); if (latest) speak(latest.translation); }} disabled={busy || !turns.some(t => t.kind === 'reply')}><Volume2 size={14}/> Speak latest</button></div></div>
        {error && <div className="error-box" role="alert"><span className="error-symbol">!</span><span>{error}</span>{canRetryReply && <button className="retry-button" onClick={() => { setError(''); void submitReply(); }}>Retry</button>}<button onClick={() => { setError(''); setCanRetryReply(false); }} aria-label="Dismiss error"><X size={16}/></button></div>}
        {demoOpened && <div className="demo-note"><Sparkles size={14}/><span>Sample preview · This example is local and is not a live translation.</span></div>}
        <div className="card-footer"><span><ShieldCheck size={14}/> History stays in this tab only</span>{turns.length > 0 && <button className="clear-button" onClick={clear}><Trash2 size={14}/> Clear conversation</button>}</div>
      </section>
      <div className="below-card"><span><CircleHelp size={15}/> Microphone access is requested only when you tap Listen.</span><button onClick={() => (document.getElementById('help-modal') as HTMLDialogElement | null)?.showModal()}>How it works <ArrowRight size={14}/></button></div>
      <section className="steps-row"><div><span>01</span><p><b>Listen</b><small>Capture up to 30 seconds</small></p></div><div><span>02</span><p><b>Understand</b><small>Kannada becomes Hindi</small></p></div><div><span>03</span><p><b>Respond</b><small>Translate and play aloud</small></p></div></section>
    </main>
    <footer className="site-footer"><span>Designed for small moments and big city days.</span><span>Kannada <i>↔</i> Hindi · ಬೆಂಗಳೂರು</span></footer>
    <dialog id="help-modal" className="help-modal"><button className="modal-close" onClick={() => (document.getElementById('help-modal') as HTMLDialogElement | null)?.close()} aria-label="Close"><X size={18}/></button><span className="modal-icon"><Mic size={21}/></span><h2>A quick note on listening</h2><p>Your browser asks for microphone access the first time you press Listen. Choose <b>Allow</b> to record a short clip (up to 30 seconds). Audio and text are sent to the app server and forwarded to Sarvam for transcription, translation, or voice generation. This app doesn’t save conversation data.</p><p>Microphone recording requires HTTPS, except on localhost. If access was denied, update this site’s microphone permission in your browser settings and try again.</p><button className="modal-done" onClick={() => (document.getElementById('help-modal') as HTMLDialogElement | null)?.close()}><Check size={16}/> Got it</button></dialog>
    <audio className="hidden-audio" />
  </div>;
}
