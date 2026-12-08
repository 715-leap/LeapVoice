package uz.leap.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.widget.*;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import org.vosk.android.SpeechService;
import org.vosk.android.StorageService;
import java.util.Map;

public class MainActivity extends Activity implements RecognitionListener {
    private static final Map<String, String> ALIASES = Map.of(
            "ютуб", "youtube", "yutub", "youtube", "яндекс навигатор", "навигатор",
            "яндекс карты", "карты", "телеграм", "telegram", "спотифай", "spotify");
    private TextView status;
    private Model model;
    private SpeechService speech;
    private int generation;

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);
        status = new TextView(this);
        status.setTextSize(28);
        status.setText("Выберите язык / Tilni tanlang / Choose language");
        root.addView(status);
        String[][] langs = {{"Русский", "model-ru"}, {"Oʻzbekcha", "model-uz"}, {"English", "model-en"}};
        for (String[] l : langs) {
            Button btn = new Button(this);
            btn.setText(l[0]);
            btn.setTextSize(24);
            btn.setOnClickListener(v -> load(l[1]));
            root.addView(btn);
        }
        setContentView(root);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
    }

    private void stop() {
        if (speech != null) { speech.stop(); speech.shutdown(); speech = null; }
        if (model != null) { model.close(); model = null; }
    }

    private void load(String name) {
        stop();
        int mine = ++generation;
        status.setText("...");
        StorageService.unpack(this, name, name, m -> {
            if (mine != generation) { m.close(); return; }
            model = m;
            try {
                speech = new SpeechService(new Recognizer(m, 16000f), 16000f);
                speech.startListening(this);
                status.setText("🎤");
            } catch (Exception e) { status.setText(e.toString()); }
        }, e -> status.setText(e.toString()));
    }

    private void run(Command c) {
        switch (c.type) {
            case APP_OPEN: openApp(c.arg); break;
            case HOME:
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                break;
            case UNKNOWN: status.setText("? " + c.arg); break;
            default:
                // Управление кузовом ещё не подключено: нужен API машины Leapmotor
                status.setText(c.type + ": управление машиной пока не подключено");
        }
    }

    private void openApp(String spoken) {
        String want = ALIASES.getOrDefault(spoken, spoken);
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
            if (!want.isEmpty() && Command.normalize(r.loadLabel(pm).toString()).contains(want)) {
                Intent i = pm.getLaunchIntentForPackage(r.activityInfo.packageName);
                if (i != null) { startActivity(i); return; }
            }
        }
        status.setText("Не найдено: " + spoken);
    }

    @Override public void onResult(String json) {
        try {
            String text = new JSONObject(json).optString("text");
            if (!text.isEmpty()) { status.setText(text); run(Command.parse(text)); }
        } catch (Exception e) { status.setText(e.toString()); }
    }
    @Override public void onPartialResult(String s) {}
    @Override public void onFinalResult(String s) {}
    @Override public void onError(Exception e) { status.setText(e.toString()); }
    @Override public void onTimeout() {}
    @Override protected void onDestroy() { generation++; stop(); super.onDestroy(); }
}
