package marvis.util;

public class Names {
    public static String pretty(String path) {
        StringBuilder sb = new StringBuilder();
        for (String w : path.split("_")) {
            if (w.isEmpty()) continue;
            if (sb.length() > 0) sb.append(' ');
            sb.append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        }
        return sb.toString();
    }
    public static String ellipsize(String s, int n) { return s.length() <= n ? s : s.substring(0, n - 1) + "~"; }
}
