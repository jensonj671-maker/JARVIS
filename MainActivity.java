package com.example.jarvis;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.Cursor;
import android.net.Uri;
import android.os.Bundle;
import android.provider.ContactsContract.CommonDataKinds.Phone;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.*;

public class MainActivity extends Activity {
    private TextToSpeech tts;
    private TextView log;
    private SharedPreferences prefs;
    private boolean tamil;
    private final JSONArray history = new JSONArray();

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("jarvis", MODE_PRIVATE);
        tamil = prefs.getBoolean("tamil", false);
        tts = new TextToSpeech(this, status -> { });

        if (getActionBar() != null) getActionBar().hide();
        getWindow().setStatusBarColor(BG);
        getWindow().setNavigationBarColor(BG);

        LinearLayout page = new LinearLayout(this);
        page.setOrientation(LinearLayout.VERTICAL);
        page.setGravity(Gravity.CENTER_HORIZONTAL);
        page.setPadding(dp(24), dp(32), dp(24), dp(24));

        TextView title = new TextView(this);
        title.setText("J.A.R.V.I.S");
        title.setTextSize(32);
        title.setTypeface(Typeface.DEFAULT_BOLD);
        title.setLetterSpacing(0.2f);
        title.setTextColor(BLUE);
        title.setGravity(Gravity.CENTER);
        title.setShadowLayer(24, 0, 0, BLUE);
        page.addView(title, space(-1, -2, 0));

        Button talk = button(page, "TALK", 210, 210, 40);
        talk.setTextSize(30);
        GradientDrawable core = new GradientDrawable();
        core.setShape(GradientDrawable.OVAL);
        core.setGradientType(GradientDrawable.RADIAL_GRADIENT);
        core.setGradientRadius(dp(105));
        core.setColors(new int[]{Color.parseColor("#0A84C6"), Color.parseColor("#062A45")});
        core.setStroke(dp(6), BLUE);
        talk.setBackground(core);
        talk.setElevation(dp(12));
        talk.setOnClickListener(v -> listen());

        Button lang = button(page, tamil ? "தமிழ்" : "English", 160, 48, 32);
        lang.setOnClickListener(v -> {
            tamil = !tamil;
            prefs.edit().putBoolean("tamil", tamil).apply();
            lang.setText(tamil ? "தமிழ்" : "English");
        });

        log = new TextView(this);
        log.setTextSize(18);
        log.setTextColor(Color.WHITE);
        log.setGravity(Gravity.CENTER);
        log.setPadding(dp(20), dp(20), dp(20), dp(20));
        log.setBackground(box(20));
        log.setText("Tap TALK. Say: call Amma, open YouTube, or ask anything.");
        page.addView(log, space(-1, -2, 24));

        LinearLayout settings = new LinearLayout(this);
        settings.setOrientation(LinearLayout.VERTICAL);
        settings.setGravity(Gravity.CENTER_HORIZONTAL);
        EditText key = new EditText(this);
        key.setHint("Gemini API key (for questions)");
        key.setHintTextColor(Color.GRAY);
        key.setTextColor(Color.WHITE);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(prefs.getString("key", ""));
        settings.addView(key, space(-1, -2, 8));
        Button save = button(settings, "Save key", 160, 48, 8);
        save.setOnClickListener(v -> {
            prefs.edit().putString("key", key.getText().toString().trim()).apply();
            say("Saved");
            settings.setVisibility(View.GONE);
        });
        settings.setVisibility(prefs.getString("key", "").isEmpty() ? View.VISIBLE : View.GONE);

        Button gear = button(page, "⚙ Settings", 160, 48, 24);
        gear.setOnClickListener(v -> settings.setVisibility(
                settings.getVisibility() == View.GONE ? View.VISIBLE : View.GONE));
        page.addView(settings, space(-1, -2, 8));

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(BG);
        scroll.setFillViewport(true);
        scroll.setFitsSystemWindows(true);
        scroll.addView(page);
        setContentView(scroll);

        requestPermissions(new String[]{Manifest.permission.CALL_PHONE,
                Manifest.permission.READ_CONTACTS}, 1);
    }

    private static final int BG = Color.parseColor("#050B14");
    private static final int BLUE = Color.parseColor("#33D6FF");

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private LinearLayout.LayoutParams space(int width, int height, int top) {
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(width, height);
        p.topMargin = dp(top);
        return p;
    }

    private GradientDrawable box(int radius) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(Color.parseColor("#0D1B2E"));
        d.setCornerRadius(dp(radius));
        d.setStroke(dp(1), BLUE);
        return d;
    }

    private Button button(LinearLayout page, String text, int width, int height, int top) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setBackground(box(24));
        page.addView(b, space(dp(width), dp(height), top));
        return b;
    }

    private void listen() {
        tts.stop();
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM);
        i.putExtra(RecognizerIntent.EXTRA_LANGUAGE, tamil ? "ta-IN" : "en-IN");
        try {
            startActivityForResult(i, 2);
        } catch (Exception e) {
            say("Voice input is not available. Install the Google app.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        if (request != 2 || result != RESULT_OK || data == null) return;
        ArrayList<String> words = data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS);
        if (words != null && !words.isEmpty()) handle(words.get(0));
    }

    private void say(String text) {
        log.setText(text);
        tts.setLanguage(Locale.forLanguageTag(tamil ? "ta-IN" : "en-IN"));
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "reply");
    }

    private void handle(String heard) {
        String q = heard.toLowerCase(Locale.ROOT).trim();
        if (q.startsWith("call ") || q.contains("கால் பண்ணு") || q.contains("கூப்பிடு")) {
            call(q.replaceFirst("^call ", "").replace("கால் பண்ணு", "").replace("கூப்பிடு", "").trim());
        } else if (q.startsWith("open ") || q.contains("ஓபன் பண்ணு") || q.endsWith(" திற")) {
            open(q.replaceFirst("^open ", "").replace("ஓபன் பண்ணு", "").replaceFirst(" திற$", "").trim());
        } else {
            ask(heard);
        }
    }

    private void call(String who) {
        String digits = who.replaceAll("[\\s-]", "");
        if (digits.matches("\\+?[0-9]{3,}")) {
            confirm(digits, digits);
            return;
        }
        if (checkSelfPermission(Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) {
            say("Please allow contacts in app settings.");
            return;
        }
        LinkedHashMap<String, String> exact = new LinkedHashMap<>();
        LinkedHashMap<String, String> close = new LinkedHashMap<>();
        try (Cursor c = getContentResolver().query(Phone.CONTENT_URI,
                new String[]{Phone.DISPLAY_NAME, Phone.NUMBER}, null, null, null)) {
            while (c != null && c.moveToNext()) {
                String name = c.getString(0);
                String number = c.getString(1);
                if (name == null || number == null || who.isEmpty()) continue;
                String n = name.toLowerCase(Locale.ROOT).trim();
                if (n.isEmpty()) continue;
                String entry = name + " " + number;
                if (n.equals(who)) exact.put(entry, number);
                else if (n.contains(who) || who.startsWith(n)) close.put(entry, number);
            }
        }
        LinkedHashMap<String, String> found = exact.isEmpty() ? close : exact;
        if (found.isEmpty()) {
            say("I could not find " + who + " in your contacts.");
        } else if (exact.size() == 1) {
            Map.Entry<String, String> one = exact.entrySet().iterator().next();
            dial(one.getValue(), one.getKey());
        } else {
            String[] names = found.keySet().toArray(new String[0]);
            new AlertDialog.Builder(this).setTitle("Call who?")
                    .setItems(names, (d, i) -> dial(found.get(names[i]), names[i])).show();
        }
    }

    private void confirm(String number, String label) {
        new AlertDialog.Builder(this).setTitle("Call " + label + "?")
                .setPositiveButton("Call", (d, w) -> dial(number, label))
                .setNegativeButton("Cancel", null).show();
    }

    private void dial(String number, String label) {
        boolean allowed = checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED;
        say("Calling " + label.replaceAll(" [+0-9 ()-]+$", ""));
        startActivity(new Intent(allowed ? Intent.ACTION_CALL : Intent.ACTION_DIAL,
                Uri.fromParts("tel", number, null)));
    }

    private void open(String app) {
        PackageManager pm = getPackageManager();
        Intent launchers = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        String best = null;
        for (ResolveInfo r : pm.queryIntentActivities(launchers, 0)) {
            String label = r.loadLabel(pm).toString().toLowerCase(Locale.ROOT);
            if (label.equals(app)) {
                best = r.activityInfo.packageName;
                break;
            }
            if (best == null && !app.isEmpty() && label.contains(app)) best = r.activityInfo.packageName;
        }
        Intent start = best == null ? null : pm.getLaunchIntentForPackage(best);
        if (start == null) {
            say("I could not find the app " + app);
        } else {
            say("Opening " + app);
            startActivity(start);
        }
    }

    private void ask(String question) {
        String key = prefs.getString("key", "");
        if (key.isEmpty()) {
            say("Add your Gemini key first.");
            return;
        }
        log.setText("Thinking...");
        String language = tamil ? "Tamil" : "English";
        new Thread(() -> {
            String reply;
            try {
                JSONObject turn = message("user", question);
                JSONArray contents = new JSONArray();
                synchronized (history) {
                    for (int i = 0; i < history.length(); i++) contents.put(history.get(i));
                }
                contents.put(turn);
                JSONObject body = new JSONObject()
                        .put("system_instruction", new JSONObject().put("parts", parts(
                                "You are Jarvis, a friendly voice assistant. Answer in " + language
                                        + " in 1 to 3 short plain sentences.")))
                        .put("contents", contents);
                HttpURLConnection c;
                int tries = 0;
                while (true) {
                    c = (HttpURLConnection) new URL(
                            "https://generativelanguage.googleapis.com/v1beta/models/gemini-flash-latest:generateContent")
                            .openConnection();
                    c.setConnectTimeout(15000);
                    c.setReadTimeout(30000);
                    c.setDoOutput(true);
                    c.setRequestProperty("Content-Type", "application/json");
                    c.setRequestProperty("x-goog-api-key", key);
                    try (OutputStream out = c.getOutputStream()) {
                        out.write(body.toString().getBytes("UTF-8"));
                    }
                    if (c.getResponseCode() != 503 || ++tries == 3) break;
                    c.disconnect();
                    Thread.sleep(2000);
                }
                if (c.getResponseCode() != 200) throw new IOException("error " + c.getResponseCode());
                StringBuilder text = new StringBuilder();
                try (BufferedReader in = new BufferedReader(new InputStreamReader(c.getInputStream(), "UTF-8"))) {
                    String line;
                    while ((line = in.readLine()) != null) text.append(line);
                }
                reply = new JSONObject(text.toString()).getJSONArray("candidates").getJSONObject(0)
                        .getJSONObject("content").getJSONArray("parts").getJSONObject(0).getString("text");
                synchronized (history) {
                    history.put(turn);
                    history.put(message("model", reply));
                    while (history.length() > 10) history.remove(0);
                }
            } catch (Exception e) {
                reply = "I could not get an answer. " + e.getMessage();
            }
            String answer = reply;
            runOnUiThread(() -> {
                if (!isDestroyed()) say(answer);
            });
        }).start();
    }

    private static JSONArray parts(String text) throws JSONException {
        return new JSONArray().put(new JSONObject().put("text", text));
    }

    private static JSONObject message(String role, String text) throws JSONException {
        return new JSONObject().put("role", role).put("parts", parts(text));
    }

    @Override
    protected void onDestroy() {
        tts.shutdown();
        super.onDestroy();
    }
}
