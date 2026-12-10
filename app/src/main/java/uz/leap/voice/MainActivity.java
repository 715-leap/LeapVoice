package uz.leap.voice;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.widget.*;
import org.json.JSONObject;
import org.vosk.Model;
import org.vosk.Recognizer;
import org.vosk.android.RecognitionListener;
import org.vosk.android.SpeechService;
import org.vosk.android.StorageService;
import java.util.Locale;
import java.util.Map;

public class MainActivity extends Activity implements RecognitionListener {
    private static final Map<String, String> ALIASES = Map.of(
            "ютуб", "youtube", "yutub", "youtube", "яндекс навигатор", "навигатор",
            "яндекс карты", "карты", "телеграм", "telegram", "спотифай", "spotify");
    private TextView status;
    private Model model;
    private SpeechService speech;
    private int generation;
    private TextToSpeech tts;
    private boolean ttsInit, ttsOk;
    private String lang = "ru";

    @Override public void onCreate(Bundle b) {
        super.onCreate(b);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(48, 48, 48, 48);
        status = new TextView(this);
        status.setTextSize(28);
        status.setText("Выберите язык / Tilni tanlang / Choose language");
        root.addView(status);
        String[][] langs = {{"Русский", "ru"}, {"Oʻzbekcha", "uz"}, {"English", "en"}};
        for (String[] l : langs) {
            Button btn = new Button(this);
            btn.setText(l[0]);
            btn.setTextSize(24);
            btn.setOnClickListener(v -> load(l[1]));
            root.addView(btn);
        }
        Button test = new Button(this);
        test.setText("Тест нажатия (220, 330) через 5 с");
        test.setTextSize(20);
        test.setOnClickListener(v -> {
            status.setText("Откройте Настройки, нажатие через 5 секунд");
            new android.os.Handler(getMainLooper()).postDelayed(
                    () -> status.setText(TapService.tap(220, 330)
                            ? "Нажатие отправлено" : "Служба нажатий не включена"), 5000);
        });
        root.addView(test);
        setContentView(root);
        if (checkSelfPermission(Manifest.permission.RECORD_AUDIO) != PackageManager.PERMISSION_GRANTED)
            requestPermissions(new String[]{Manifest.permission.RECORD_AUDIO}, 1);
        tts = new TextToSpeech(this, st -> {
            ttsInit = st == TextToSpeech.SUCCESS;
            if (ttsInit) tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
                @Override public void onStart(String id) {}
                @Override public void onDone(String id) { resume(); }
                @Override public void onError(String id) { resume(); }
            });
        });
    }

    // пока машина говорит, микрофон на паузе, чтобы не слышать самого себя
    private void resume() { runOnUiThread(() -> { if (speech != null) speech.setPause(false); }); }

    private void say(String text) {
        status.setText(text);
        if (!ttsInit || !ttsOk) return;
        if (speech != null) speech.setPause(true);
        tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "u");
    }

    private String t(String ru, String en, String uz) {
        return lang.equals("en") ? en : lang.equals("uz") ? uz : ru;
    }

    private void stop() {
        if (speech != null) { speech.stop(); speech.shutdown(); speech = null; }
        if (model != null) { model.close(); model = null; }
    }

    private void load(String code) {
        stop();
        lang = code;
        ttsOk = false;
        if (ttsInit) {
            Locale loc = code.equals("uz") ? new Locale("uz", "UZ")
                    : code.equals("en") ? Locale.US : new Locale("ru", "RU");
            int r = tts.setLanguage(loc);
            ttsOk = r != TextToSpeech.LANG_MISSING_DATA && r != TextToSpeech.LANG_NOT_SUPPORTED;
        }
        int mine = ++generation;
        status.setText("...");
        String name = "model-" + code;
        StorageService.unpack(this, name, name, m -> {
            if (mine != generation) { m.close(); return; }
            model = m;
            try {
                speech = new SpeechService(new Recognizer(m, 16000f), 16000f);
                speech.startListening(this);
                if (ttsOk) say(t("Слушаю", "Listening", "Eshitaman"));
                else status.setText("🎤" + (ttsInit ? "  (нет голоса для этого языка)" : "  (нет синтезатора речи)"));
            } catch (Exception e) { status.setText(e.toString()); }
        }, e -> status.setText(e.toString()));
    }

    private void run(Command c) {
        switch (c.type) {
            case APP_OPEN:
                if (openApp(c.arg)) say(t("Открываю " + c.arg, "Opening " + c.arg, c.arg + " ochilmoqda"));
                else say(t("Приложение не найдено", "App not found", "Ilova topilmadi"));
                break;
            case HOME:
                startActivity(new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
                say(t("Главный экран", "Home screen", "Bosh ekran"));
                break;
            case UNKNOWN:
                say(t("Не понял", "Didn't catch that", "Tushunmadim"));
                break;
            default:
                // Управление кузовом ещё не подключено: нужен API машины Leapmotor
                say(t("Управление окнами и зеркалами пока не подключено",
                        "Window and mirror control is not connected yet",
                        "Oyna va koʻzgu boshqaruvi hali ulanmagan"));
        }
    }

    private boolean openApp(String spoken) {
        String want = ALIASES.getOrDefault(spoken, spoken);
        PackageManager pm = getPackageManager();
        Intent query = new Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER);
        for (ResolveInfo r : pm.queryIntentActivities(query, 0)) {
            if (!want.isEmpty() && Command.normalize(r.loadLabel(pm).toString()).contains(want)) {
                Intent i = pm.getLaunchIntentForPackage(r.activityInfo.packageName);
                if (i != null) { startActivity(i); return true; }
            }
        }
        return false;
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
    @Override protected void onDestroy() {
        generation++; stop();
        if (tts != null) { tts.stop(); tts.shutdown(); }
        super.onDestroy();
    }
}
