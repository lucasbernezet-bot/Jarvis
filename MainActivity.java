package com.lucas.jarvis;

import android.app.Activity;
import android.content.*;
import android.content.pm.ResolveInfo;
import android.graphics.*;
import android.os.*;
import android.speech.RecognizerIntent;
import android.speech.tts.TextToSpeech;
import android.view.*;
import android.widget.*;
import java.text.Normalizer;
import java.util.*;

public class MainActivity extends Activity {
    static final int CYAN = Color.rgb(0, 229, 255);
    TextToSpeech tts;
    TextView status;
    LinearLayout list;
    List<ResolveInfo> apps = new ArrayList<>();

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.BLACK);
        root.setFitsSystemWindows(true);

        TextClock clock = new TextClock(this);
        clock.setFormat24Hour("HH:mm");
        clock.setFormat12Hour("HH:mm");
        style(clock, 48);
        root.addView(clock);

        status = new TextView(this);
        style(status, 16);
        root.addView(status);

        Reactor reactor = new Reactor(this);
        reactor.setOnClickListener(v -> listen());
        root.addView(reactor, new LinearLayout.LayoutParams(-1, 600));

        list = new LinearLayout(this);
        list.setOrientation(LinearLayout.VERTICAL);
        ScrollView scroll = new ScrollView(this);
        scroll.addView(list);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(root);

        tts = new TextToSpeech(this, s -> {
            if (s == TextToSpeech.SUCCESS) tts.setLanguage(Locale.FRANCE);
        });
    }

    void style(TextView t, int size) {
        t.setTextColor(CYAN);
        t.setTextSize(size);
        t.setGravity(Gravity.CENTER);
        t.setTypeface(Typeface.MONOSPACE);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BatteryManager bm = (BatteryManager) getSystemService(BATTERY_SERVICE);
        status.setText("BATTERIE " + bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) + " %");
        loadApps();
    }

    void loadApps() {
        Intent i = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        apps = getPackageManager().queryIntentActivities(i, 0);
        apps.sort(Comparator.comparing(a -> clean(name(a))));
        list.removeAllViews();
        for (ResolveInfo a : apps) {
            TextView t = new TextView(this);
            style(t, 18);
            t.setText(name(a));
            t.setPadding(0, 28, 0, 28);
            t.setOnClickListener(v -> open(a));
            list.addView(t);
        }
    }

    String name(ResolveInfo a) {
        return a.loadLabel(getPackageManager()).toString();
    }

    String clean(String s) {
        return Normalizer.normalize(s.toLowerCase(Locale.FRANCE), Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "").trim();
    }

    void open(ResolveInfo a) {
        startActivity(new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_LAUNCHER)
                .setClassName(a.activityInfo.packageName, a.activityInfo.name)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
    }

    void listen() {
        Intent i = new Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fr-FR");
        try {
            startActivityForResult(i, 1);
        } catch (ActivityNotFoundException e) {
            say("Reconnaissance vocale indisponible");
        }
    }

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req != 1 || res != RESULT_OK || data == null) return;
        String c = clean(data.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS).get(0));
        if (c.startsWith("ouvre ") || c.startsWith("lance ")) {
            String wanted = c.substring(6);
            for (ResolveInfo a : apps) {
                if (clean(name(a)).contains(wanted)) {
                    say("J'ouvre " + name(a));
                    open(a);
                    return;
                }
            }
            say("Je ne trouve pas " + wanted);
        } else if (c.contains("heure")) {
            Calendar now = Calendar.getInstance();
            say("Il est " + now.get(Calendar.HOUR_OF_DAY) + " heures " + now.get(Calendar.MINUTE));
        } else if (c.contains("batterie")) {
            say(status.getText().toString());
        } else {
            say("Commande non reconnue, monsieur");
        }
    }

    void say(String s) {
        Toast.makeText(this, s, Toast.LENGTH_SHORT).show();
        tts.speak(s, TextToSpeech.QUEUE_FLUSH, null, "j");
    }

    @Override
    public void onBackPressed() { }

    @Override
    protected void onDestroy() {
        tts.shutdown();
        super.onDestroy();
    }

    static class Reactor extends View {
        final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);

        Reactor(Context c) { super(c); }

        @Override
        protected void onDraw(Canvas c) {
            float x = getWidth() / 2f, y = getHeight() / 2f;
            float r = Math.min(x, y) * 0.85f;
            float angle = (SystemClock.uptimeMillis() / 20) % 360;
            p.setColor(CYAN);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(6);
            c.drawCircle(x, y, r, p);
            c.drawCircle(x, y, r * 0.45f, p);
            p.setStrokeWidth(30);
            for (int i = 0; i < 8; i++)
                c.drawArc(x - r * .72f, y - r * .72f, x + r * .72f, y + r * .72f,
                        angle + i * 45, 28, false, p);
            p.setStyle(Paint.Style.FILL);
            c.drawCircle(x, y, r * 0.25f, p);
            postInvalidateDelayed(30);
        }
    }
}
