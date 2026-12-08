package uz.leap.voice;

import java.util.Locale;

public final class Command {
    public enum Type { WINDOW_OPEN, WINDOW_CLOSE, MIRROR_FOLD, MIRROR_UNFOLD, APP_OPEN, HOME, UNKNOWN }
    public final Type type;
    public final String arg;
    private Command(Type t, String a) { type = t; arg = a; }

    static String normalize(String s) {
        return s.toLowerCase(Locale.ROOT).replace('ё', 'е')
                .replaceAll("['`’‘ʻʼ]", "").replaceAll("\\s+", " ").trim();
    }

    private static boolean has(String text, String... stems) {
        for (String s : stems) if ((" " + text).contains(" " + s)) return true;
        return false;
    }

    public static Command parse(String raw) {
        String t = normalize(raw);
        boolean window = has(t, "окно", "окна", "стекл", "window", "oyna", "deraza");
        boolean mirror = has(t, "зеркал", "mirror", "kozgu", "yon oyna");
        boolean open = has(t, "открой", "открыть", "опусти", "open", "lower", "och", "tushir");
        boolean close = has(t, "закрой", "закрыть", "подними", "close", "raise", "yop", "kotar");
        if (mirror) {
            // unfold проверяется первым
            if (has(t, "разложи", "раскрой", "открой", "unfold", "open", "och", "yoy")) return new Command(Type.MIRROR_UNFOLD, "");
            if (has(t, "сложи", "закрой", "fold", "close", "yig", "yop")) return new Command(Type.MIRROR_FOLD, "");
        }
        if (window && open) return new Command(Type.WINDOW_OPEN, "");
        if (window && close) return new Command(Type.WINDOW_CLOSE, "");
        if (has(t, "домой", "главный экран", "go home", "home screen", "bosh ekran", "uyga")) return new Command(Type.HOME, "");
        // русский и английский: глагол впереди; узбекский: глагол в конце
        for (String v : new String[]{"открой ", "запусти ", "включи ", "open ", "launch ", "start "})
            if (t.startsWith(v)) return new Command(Type.APP_OPEN, t.substring(v.length()));
        for (String v : new String[]{" ni och", " och", " ni ishga tushir", " ishga tushir"})
            if (t.endsWith(v)) return new Command(Type.APP_OPEN, t.substring(0, t.length() - v.length()));
        return new Command(Type.UNKNOWN, t);
    }
}
