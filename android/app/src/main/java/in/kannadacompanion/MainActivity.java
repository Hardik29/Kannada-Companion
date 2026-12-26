package in.kannadacompanion;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.content.Context;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {
    private static final int REQUEST_OVERLAY = 100;
    private static final int REQUEST_MICROPHONE = 101;
    private static final int REQUEST_NOTIFICATIONS = 102;
    private static final String PREFS = "kannada_companion";
    private static final String API_URL = "api_base_url";
    private EditText apiUrl;
    private TextView status;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildScreen();
    }

    private void buildScreen() {
        int ink = Color.rgb(39, 59, 53);
        int green = Color.rgb(40, 91, 80);
        int muted = Color.rgb(112, 128, 119);
        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_VERTICAL);
        page.setPadding(dp(26), dp(28), dp(26), dp(28));
        page.setBackgroundColor(Color.rgb(246, 247, 243));

        TextView mark = new TextView(this);
        mark.setText("ಕ ↔ हि");
        mark.setTextColor(Color.WHITE);
        mark.setTextSize(22);
        mark.setGravity(Gravity.CENTER);
        mark.setBackground(round(green, 20));
        page.addView(mark, new LinearLayout.LayoutParams(dp(96), dp(58)));

        TextView title = new TextView(this);
        title.setText("Kannada Companion");
        title.setTextColor(ink);
        title.setTextSize(25);
        title.setTypeface(null, 1);
        LinearLayout.LayoutParams titleParams = new LinearLayout.LayoutParams(-1, -2);
        titleParams.topMargin = dp(22);
        page.addView(title, titleParams);

        TextView description = new TextView(this);
        description.setText("Keep a small translator above your other apps. Listen in Kannada, reply in Hindi, and speak the Kannada translation.");
        description.setTextColor(muted);
        description.setTextSize(15);
        description.setLineSpacing(dp(4), 1f);
        LinearLayout.LayoutParams descParams = new LinearLayout.LayoutParams(-1, -2);
        descParams.topMargin = dp(8);
        page.addView(description, descParams);

        TextView label = new TextView(this);
        label.setText("TRANSLATION SERVER");
        label.setTextColor(green);
        label.setTextSize(11);
        label.setTypeface(null, 1);
        label.setLetterSpacing(.08f);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(-1, -2);
        labelParams.topMargin = dp(28);
        page.addView(label, labelParams);

        apiUrl = new EditText(this);
        apiUrl.setSingleLine(true);
        apiUrl.setTextSize(14);
        apiUrl.setHint("https://your-project.vercel.app");
        apiUrl.setInputType(android.text.InputType.TYPE_CLASS_TEXT | android.text.InputType.TYPE_TEXT_VARIATION_URI);
        apiUrl.setPadding(dp(13), 0, dp(13), 0);
        apiUrl.setBackground(round(Color.WHITE, 12));
        SharedPreferences preferences = getSharedPreferences(PREFS, MODE_PRIVATE);
        apiUrl.setText(preferences.getString(API_URL, ""));
        LinearLayout.LayoutParams inputParams = new LinearLayout.LayoutParams(-1, dp(52));
        inputParams.topMargin = dp(8);
        page.addView(apiUrl, inputParams);

        TextView note = new TextView(this);
        note.setText("Use the HTTPS URL of your deployed Node API. Your Sarvam key stays on that server.");
        note.setTextColor(muted);
        note.setTextSize(12);
        LinearLayout.LayoutParams noteParams = new LinearLayout.LayoutParams(-1, -2);
        noteParams.topMargin = dp(7);
        page.addView(note, noteParams);

        status = new TextView(this);
        status.setText("Overlay permission and microphone access are requested when you start.");
        status.setTextColor(muted);
        status.setTextSize(12);
        status.setLineSpacing(dp(3), 1f);
        LinearLayout.LayoutParams statusParams = new LinearLayout.LayoutParams(-1, -2);
        statusParams.topMargin = dp(22);
        page.addView(status, statusParams);

        Button start = new Button(this);
        start.setText("Start floating translator");
        start.setAllCaps(false);
        start.setTextColor(Color.WHITE);
        start.setTextSize(15);
        start.setBackground(round(green, 14));
        LinearLayout.LayoutParams startParams = new LinearLayout.LayoutParams(-1, dp(54));
        startParams.topMargin = dp(14);
        page.addView(start, startParams);
        start.setOnClickListener(v -> beginStartFlow());

        Button stop = new Button(this);
        stop.setText("Stop floating translator");
        stop.setAllCaps(false);
        stop.setTextColor(ink);
        LinearLayout.LayoutParams stopParams = new LinearLayout.LayoutParams(-1, dp(48));
        page.addView(stop, stopParams);
        stop.setOnClickListener(v -> {
            stopService(new Intent(this, OverlayService.class));
            status.setText("Floating translator stopped.");
        });

        setContentView(page);
    }

    private void beginStartFlow() {
        String value = apiUrl.getText().toString().trim().replaceAll("/+$", "");
        if (!value.startsWith("https://")) {
            status.setText("Enter an HTTPS server URL first.");
            apiUrl.requestFocus();
            return;
        }
        getSharedPreferences(PREFS, MODE_PRIVATE).edit().putString(API_URL, value).apply();
        ((InputMethodManager) getSystemService(Context.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(apiUrl.getWindowToken(), 0);
        if (!Settings.canDrawOverlays(this)) {
            status.setText("Allow display over other apps, then return here.");
            Intent permission = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()));
            startActivityForResult(permission, REQUEST_OVERLAY);
            return;
        }
        requestRuntimePermissions();
    }

    private void requestRuntimePermissions() {
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, REQUEST_MICROPHONE);
            return;
        }
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQUEST_NOTIFICATIONS);
            return;
        }
        startOverlay();
    }

    private void startOverlay() {
        Intent service = new Intent(this, OverlayService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(service);
        else startService(service);
        status.setText("Floating translator is on. You can switch to another app.");
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_OVERLAY) {
            if (Settings.canDrawOverlays(this)) requestRuntimePermissions();
            else status.setText("Overlay access is needed to show the floating translator.");
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_MICROPHONE) {
            if (grantResults.length > 0 && grantResults[0] == PackageManager.PERMISSION_GRANTED) requestRuntimePermissions();
            else status.setText("Allow microphone access to use voice translation.");
        } else if (requestCode == REQUEST_NOTIFICATIONS) {
            startOverlay();
        }
    }

    private android.graphics.drawable.GradientDrawable round(int color, int radius) {
        android.graphics.drawable.GradientDrawable drawable = new android.graphics.drawable.GradientDrawable();
        drawable.setColor(color);
        drawable.setCornerRadius(dp(radius));
        return drawable;
    }

    private int dp(int value) { return Math.round(value * getResources().getDisplayMetrics().density); }
}
