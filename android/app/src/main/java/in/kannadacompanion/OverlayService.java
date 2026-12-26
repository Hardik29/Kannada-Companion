package in.kannadacompanion;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.drawable.GradientDrawable;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class OverlayService extends Service {
    private static final String CHANNEL_ID = "translator_overlay";
    private static final int NOTIFICATION_ID = 4102;
    private static final int GREEN = Color.rgb(40, 91, 80);
    private static final int INK = Color.rgb(39, 59, 53);
    private static final int SOFT = Color.rgb(247, 249, 246);
    private final Handler main = new Handler(Looper.getMainLooper());
    private final ExecutorService network = Executors.newSingleThreadExecutor();
    private WindowManager windowManager;
    private WindowManager.LayoutParams windowParams;
    private FrameLayout root;
    private LinearLayout expandedPanel;
    private TextView collapsedBubble;
    private TextView status;
    private TextView translated;
    private TextView listenButton;
    private TextView spokenButton;
    private EditText replyInput;
    private MediaRecorder recorder;
    private File recordingFile;
    private String recordingLanguage = "kn-IN";
    private String latestKannada = "";
    private boolean expanded = false;
    private boolean recording = false;
    private float dragStartX;
    private float dragStartY;
    private int dragParamX;
    private int dragParamY;
    private MediaPlayer player;
    private CompanionApiClient api;

    @Override public void onCreate() {
        super.onCreate();
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        api = new CompanionApiClient(this);
        createNotificationChannel();
    }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return START_NOT_STICKY; }
        Notification notification = buildNotification();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MICROPHONE);
        } else {
            startForeground(NOTIFICATION_ID, notification);
        }
        if (root == null) createOverlay();
        return START_NOT_STICKY;
    }

    private void createOverlay() {
        root = new FrameLayout(this);
        root.setBackground(round(Color.TRANSPARENT, 20, Color.TRANSPARENT));
        collapsedBubble = new TextView(this);
        collapsedBubble.setText("K ↔ H");
        collapsedBubble.setTextColor(Color.WHITE);
        collapsedBubble.setTextSize(14);
        collapsedBubble.setTypeface(null, 1);
        collapsedBubble.setGravity(Gravity.CENTER);
        collapsedBubble.setBackground(round(GREEN, 30, Color.rgb(230, 239, 233)));
        collapsedBubble.setElevation(dp(8));
        collapsedBubble.setOnClickListener(v -> setExpanded(true));
        root.addView(collapsedBubble, new FrameLayout.LayoutParams(dp(64), dp(56), Gravity.CENTER));

        expandedPanel = buildExpandedPanel();
        root.addView(expandedPanel);
        expandedPanel.setVisibility(View.GONE);

        int width = Math.min(getResources().getDisplayMetrics().widthPixels - dp(28), dp(360));
        windowParams = new WindowManager.LayoutParams(
                dp(64), dp(56), WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                PixelFormat.TRANSLUCENT);
        windowParams.gravity = Gravity.TOP | Gravity.END;
        windowParams.x = dp(12);
        windowParams.y = dp(132);
        root.setTag(width);
        windowManager.addView(root, windowParams);
    }

    private LinearLayout buildExpandedPanel() {
        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setPadding(dp(15), dp(12), dp(15), dp(14));
        panel.setBackground(round(Color.WHITE, 20, Color.rgb(224, 232, 225)));
        panel.setElevation(dp(12));

        LinearLayout header = new LinearLayout(this);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setOrientation(LinearLayout.HORIZONTAL);
        TextView heading = text("Kannada ↔ Hindi", 16, INK, true);
        header.addView(heading, new LinearLayout.LayoutParams(0, dp(38), 1));
        TextView minimize = action("−", false);
        header.addView(minimize, new LinearLayout.LayoutParams(dp(38), dp(36)));
        minimize.setOnClickListener(v -> setExpanded(false));
        TextView close = action("×", false);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(dp(38), dp(36));
        closeParams.leftMargin = dp(6);
        header.addView(close, closeParams);
        close.setOnClickListener(v -> stopSelf());
        header.setOnTouchListener(this::dragHeader);
        panel.addView(header);

        status = text("Ready · Kannada ↔ Hindi", 11, Color.rgb(112, 128, 119), false);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(5);
        status.setPadding(0, 0, 0, dp(7));
        panel.addView(status, statusParams);

        LinearLayout voiceRow = new LinearLayout(this);
        voiceRow.setOrientation(LinearLayout.HORIZONTAL);
        listenButton = action("Listen Kannada", true);
        spokenButton = action("Speak Hindi", false);
        voiceRow.addView(listenButton, new LinearLayout.LayoutParams(0, dp(42), 1));
        LinearLayout.LayoutParams secondVoice = new LinearLayout.LayoutParams(0, dp(42), 1);
        secondVoice.leftMargin = dp(7);
        voiceRow.addView(spokenButton, secondVoice);
        panel.addView(voiceRow);
        listenButton.setOnClickListener(v -> toggleRecording("kn-IN"));
        spokenButton.setOnClickListener(v -> toggleRecording("hi-IN"));

        TextView section = text("HINDI REPLY", 9, GREEN, true);
        section.setLetterSpacing(.08f);
        LinearLayout.LayoutParams sectionParams = new LinearLayout.LayoutParams(-1, -2);
        sectionParams.topMargin = dp(13);
        panel.addView(section, sectionParams);

        replyInput = new EditText(this);
        replyInput.setHint("Type your reply in Hindi…");
        replyInput.setTextSize(14);
        replyInput.setSingleLine(false);
        replyInput.setMinLines(2);
        replyInput.setMaxLines(3);
        replyInput.setGravity(Gravity.TOP | Gravity.START);
        replyInput.setPadding(dp(10), dp(8), dp(10), dp(8));
        replyInput.setBackground(round(SOFT, 10, Color.rgb(231, 236, 231)));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, -2);
        inputParams.topMargin = dp(6);
        panel.addView(replyInput, inputParams);

        TextView translateButton = action("Translate to Kannada", true);
        LinearLayout.LayoutParams translateParams = new LinearLayout.LayoutParams(-1, dp(40));
        translateParams.topMargin = dp(7);
        panel.addView(translateButton, translateParams);
        translateButton.setOnClickListener(v -> translateTypedReply());

        ScrollView resultScroll = new ScrollView(this);
        resultScroll.setFillViewport(false);
        translated = text("Your translation will appear here.", 14, INK, false);
        translated.setPadding(dp(10), dp(9), dp(10), dp(9));
        translated.setBackground(round(SOFT, 10, Color.TRANSPARENT));
        LinearLayout.LayoutParams resultParams = new LinearLayout.LayoutParams(-1, dp(78));
        resultParams.topMargin = dp(9);
        resultScroll.addView(translated);
        panel.addView(resultScroll, resultParams);

        TextView speakButton = action("Speak Kannada", false);
        LinearLayout.LayoutParams speakParams = new LinearLayout.LayoutParams(-1, dp(39));
        speakParams.topMargin = dp(7);
        panel.addView(speakButton, speakParams);
        speakButton.setOnClickListener(v -> speakLatest());
        return panel;
    }

    private void toggleRecording(String language) {
        if (recording) {
            if (recordingLanguage.equals(language)) stopRecording();
            else setStatus("Finish the current recording first.");
            return;
        }
        recordingLanguage = language;
        try {
            recordingFile = File.createTempFile("companion-", ".m4a", getCacheDir());
            recorder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ? new MediaRecorder(this) : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(16000);
            recorder.setAudioEncodingBitRate(64000);
            recorder.setMaxDuration(30000);
            recorder.setOutputFile(recordingFile.getAbsolutePath());
            recorder.setOnInfoListener((mediaRecorder, what, extra) -> {
                if (what == MediaRecorder.MEDIA_RECORDER_INFO_MAX_DURATION_REACHED) main.post(this::stopRecording);
            });
            recorder.prepare();
            recorder.start();
            recording = true;
            listenButton.setText(language.equals("kn-IN") ? "Stop Kannada" : "Listen Kannada");
            spokenButton.setText(language.equals("hi-IN") ? "Stop Hindi" : "Speak Hindi");
            setStatus(language.equals("kn-IN") ? "Listening in Kannada · max 30 sec" : "Listening to your Hindi reply · max 30 sec");
        } catch (Exception error) {
            releaseRecorder();
            if (recordingFile != null) recordingFile.delete();
            setStatus("Could not start the microphone. Check Android microphone access.");
        }
    }

    private void stopRecording() {
        if (!recording) return;
        recording = false;
        File file = recordingFile;
        String language = recordingLanguage;
        try { recorder.stop(); } catch (RuntimeException ignored) { }
        releaseRecorder();
        listenButton.setText("Listen Kannada");
        spokenButton.setText("Speak Hindi");
        setStatus("Transcribing speech…");
        network.execute(() -> {
            try {
                String transcript = api.transcribe(file, language);
                if (transcript.trim().isEmpty()) throw new Exception("No speech was detected. Try again closer to the speaker.");
                String translation;
                if (language.equals("kn-IN")) {
                    main.post(() -> setStatus("Translating to Hindi…"));
                    translation = api.translate("/api/translation/kannada-to-hindi", transcript);
                    String result = "Kannada\n" + transcript + "\n\nHindi\n" + translation;
                    main.post(() -> { translated.setText(result); setStatus("Kannada translated to Hindi."); });
                } else {
                    main.post(() -> setStatus("Translating to Kannada…"));
                    translation = api.translate("/api/translation/hindi-to-kannada", transcript);
                    latestKannada = translation;
                    String result = "Hindi\n" + transcript + "\n\nKannada\n" + translation;
                    main.post(() -> { translated.setText(result); setStatus("Hindi reply translated. Tap Speak Kannada."); });
                }
            } catch (Exception error) {
                main.post(() -> setStatus(error.getMessage() == null ? "Could not translate that recording. Try again." : error.getMessage()));
            } finally {
                if (file != null) file.delete();
            }
        });
    }

    private void translateTypedReply() {
        String text = replyInput.getText().toString().trim();
        if (text.isEmpty()) { setStatus("Type a Hindi reply or tap Speak Hindi."); return; }
        if (text.length() > 1000) { setStatus("Keep replies under 1,000 characters."); return; }
        setStatus("Translating to Kannada…");
        network.execute(() -> {
            try {
                String result = api.translate("/api/translation/hindi-to-kannada", text);
                latestKannada = result;
                main.post(() -> { translated.setText("Hindi\n" + text + "\n\nKannada\n" + result); setStatus("Reply translated. Tap Speak Kannada."); });
            } catch (Exception error) {
                main.post(() -> setStatus(error.getMessage() == null ? "Translation failed. Try again." : error.getMessage()));
            }
        });
    }

    private void speakLatest() {
        if (latestKannada.isEmpty()) { setStatus("Translate a reply first."); return; }
        String text = latestKannada;
        setStatus("Preparing Kannada voice…");
        network.execute(() -> {
            File audio = null;
            try {
                byte[] bytes = api.speakKannada(text);
                audio = File.createTempFile("companion-voice-", ".mp3", getCacheDir());
                try (FileOutputStream out = new FileOutputStream(audio)) { out.write(bytes); }
                File ready = audio;
                main.post(() -> playAudio(ready));
            } catch (Exception error) {
                if (audio != null) audio.delete();
                main.post(() -> setStatus(error.getMessage() == null ? "Could not prepare Kannada audio." : error.getMessage()));
            }
        });
    }

    private void playAudio(File file) {
        try {
            if (player != null) { player.release(); player = null; }
            player = new MediaPlayer();
            player.setDataSource(file.getAbsolutePath());
            player.setOnPreparedListener(MediaPlayer::start);
            player.setOnCompletionListener(mediaPlayer -> {
                mediaPlayer.release();
                if (player == mediaPlayer) player = null;
                file.delete();
                setStatus("Kannada audio finished.");
            });
            player.setOnErrorListener((mediaPlayer, what, extra) -> {
                mediaPlayer.release();
                player = null;
                file.delete();
                setStatus("Audio playback failed.");
                return true;
            });
            player.prepareAsync();
            setStatus("Playing Kannada audio…");
        } catch (Exception error) {
            file.delete();
            setStatus("Audio playback failed.");
        }
    }

    private void setExpanded(boolean value) {
        if (root == null || expanded == value) return;
        expanded = value;
        collapsedBubble.setVisibility(value ? View.GONE : View.VISIBLE);
        expandedPanel.setVisibility(value ? View.VISIBLE : View.GONE);
        int width = value ? Math.min(getResources().getDisplayMetrics().widthPixels - dp(28), dp(360)) : dp(64);
        int height = value ? WindowManager.LayoutParams.WRAP_CONTENT : dp(56);
        windowParams.width = width;
        windowParams.height = height;
        windowParams.flags = WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN |
                (value ? WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL : WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE);
        try { windowManager.updateViewLayout(root, windowParams); } catch (Exception ignored) { }
    }

    private boolean dragHeader(View view, MotionEvent event) {
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                dragStartX = event.getRawX();
                dragStartY = event.getRawY();
                dragParamX = windowParams.x;
                dragParamY = windowParams.y;
                return true;
            case MotionEvent.ACTION_MOVE:
                windowParams.x = dragParamX - (int) (event.getRawX() - dragStartX);
                windowParams.y = dragParamY + (int) (event.getRawY() - dragStartY);
                try { windowManager.updateViewLayout(root, windowParams); } catch (Exception ignored) { }
                return true;
            case MotionEvent.ACTION_UP:
                return true;
            default:
                return false;
        }
    }

    private TextView action(String label, boolean primary) {
        TextView view = text(label, 11, primary ? Color.WHITE : GREEN, true);
        view.setGravity(Gravity.CENTER);
        view.setBackground(round(primary ? GREEN : Color.rgb(233, 241, 236), 10, Color.TRANSPARENT));
        view.setClickable(true);
        view.setFocusable(true);
        return view;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView view = new TextView(this);
        view.setText(value);
        view.setTextSize(size);
        view.setTextColor(color);
        if (bold) view.setTypeface(null, 1);
        view.setGravity(Gravity.CENTER_VERTICAL);
        return view;
    }

    private GradientDrawable round(int fill, int radius, int stroke) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(radius));
        if (stroke != Color.TRANSPARENT) drawable.setStroke(dp(1), stroke);
        return drawable;
    }

    private void setStatus(String message) {
        if (status != null) status.setText(message);
    }

    private void releaseRecorder() {
        if (recorder != null) {
            try { recorder.reset(); } catch (Exception ignored) { }
            try { recorder.release(); } catch (Exception ignored) { }
            recorder = null;
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(CHANNEL_ID, "Floating translator", NotificationManager.IMPORTANCE_LOW);
            channel.setDescription("Keeps the Kannada Companion overlay available while you use other apps.");
            ((NotificationManager) getSystemService(NOTIFICATION_SERVICE)).createNotificationChannel(channel);
        }
    }

    private Notification buildNotification() {
        Intent open = new Intent(this, MainActivity.class);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT | (Build.VERSION.SDK_INT >= 23 ? PendingIntent.FLAG_IMMUTABLE : 0);
        PendingIntent pending = PendingIntent.getActivity(this, 1, open, flags);
        Notification.Builder builder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O
                ? new Notification.Builder(this, CHANNEL_ID) : new Notification.Builder(this);
        return builder.setSmallIcon(android.R.drawable.ic_btn_speak_now)
                .setContentTitle("Kannada Companion is ready")
                .setContentText("Tap the floating translator to listen or reply.")
                .setContentIntent(pending)
                .setOngoing(true)
                .build();
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }

    @Override public void onDestroy() {
        if (recording) {
            try { recorder.stop(); } catch (Exception ignored) { }
        }
        releaseRecorder();
        if (player != null) { player.release(); player = null; }
        if (root != null && windowManager != null) {
            try { windowManager.removeView(root); } catch (Exception ignored) { }
            root = null;
        }
        network.shutdownNow();
        super.onDestroy();
    }

    @Override public IBinder onBind(Intent intent) { return null; }
}
