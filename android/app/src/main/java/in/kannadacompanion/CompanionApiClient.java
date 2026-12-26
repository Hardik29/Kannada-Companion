package in.kannadacompanion;

import android.content.Context;
import android.content.SharedPreferences;
import android.util.Base64;

import org.json.JSONObject;

import java.io.BufferedReader;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;

final class CompanionApiClient {
    private final Context context;

    CompanionApiClient(Context context) { this.context = context.getApplicationContext(); }

    String transcribe(File audio, String language) throws Exception {
        String boundary = "----KannadaCompanion" + System.nanoTime();
        HttpURLConnection connection = open("/api/speech/transcribe");
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "multipart/form-data; boundary=" + boundary);
        try (OutputStream raw = connection.getOutputStream(); DataOutputStream out = new DataOutputStream(raw)) {
            field(out, boundary, "language_code", language);
            out.writeBytes("--" + boundary + "\r\n");
            out.writeBytes("Content-Disposition: form-data; name=\"audio\"; filename=\"reply.m4a\"\r\n");
            out.writeBytes("Content-Type: audio/mp4\r\n\r\n");
            try (FileInputStream in = new FileInputStream(audio)) {
                byte[] buffer = new byte[8192];
                int count;
                while ((count = in.read(buffer)) != -1) out.write(buffer, 0, count);
            }
            out.writeBytes("\r\n--" + boundary + "--\r\n");
        }
        JSONObject result = readJson(connection);
        return result.optString("transcript", "");
    }

    String translate(String path, String text) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("text", text);
        HttpURLConnection connection = open(path);
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream out = connection.getOutputStream()) {
            out.write(payload.toString().getBytes(StandardCharsets.UTF_8));
        }
        return readJson(connection).optString("translatedText", "");
    }

    byte[] speakKannada(String text) throws Exception {
        JSONObject payload = new JSONObject();
        payload.put("text", text);
        HttpURLConnection connection = open("/api/voice/kannada");
        connection.setRequestMethod("POST");
        connection.setDoOutput(true);
        connection.setRequestProperty("Content-Type", "application/json; charset=utf-8");
        try (OutputStream out = connection.getOutputStream()) {
            out.write(payload.toString().getBytes(StandardCharsets.UTF_8));
        }
        String encoded = readJson(connection).optString("audio", "");
        if (encoded.isEmpty()) throw new Exception("The voice service returned no audio.");
        return Base64.decode(encoded, Base64.DEFAULT);
    }

    private HttpURLConnection open(String path) throws Exception {
        SharedPreferences prefs = context.getSharedPreferences("kannada_companion", Context.MODE_PRIVATE);
        String base = prefs.getString("api_base_url", "");
        if (base == null || !base.startsWith("https://")) throw new Exception("Set an HTTPS translation server URL in the app first.");
        HttpURLConnection connection = (HttpURLConnection) new URL(base + path).openConnection();
        connection.setConnectTimeout(15000);
        connection.setReadTimeout(60000);
        connection.setRequestProperty("Accept", "application/json");
        return connection;
    }

    private JSONObject readJson(HttpURLConnection connection) throws Exception {
        int code = connection.getResponseCode();
        InputStream stream = code >= 200 && code < 300 ? connection.getInputStream() : connection.getErrorStream();
        StringBuilder body = new StringBuilder();
        if (stream != null) {
            try (BufferedReader reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) body.append(line);
            }
        }
        connection.disconnect();
        JSONObject json = body.length() == 0 ? new JSONObject() : new JSONObject(body.toString());
        if (code < 200 || code >= 300) throw new Exception(json.optString("error", "Translation request failed (" + code + ")."));
        return json;
    }

    private void field(DataOutputStream out, String boundary, String name, String value) throws Exception {
        out.writeBytes("--" + boundary + "\r\n");
        out.writeBytes("Content-Disposition: form-data; name=\"" + name + "\"\r\n\r\n");
        out.write(value.getBytes(StandardCharsets.UTF_8));
        out.writeBytes("\r\n");
    }
}
