package marvis.voice.tts;

import marvis.config.MarvisConfig;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/** Uses the operating system's speech engine: Windows SAPI, macOS say, Linux espeak. */
public class TextToSpeech {
    private static volatile Process current;
    private static boolean warned = false;

    public static void stop() { Process p = current; if (p != null) p.destroyForcibly(); current = null; }

    public static void speak(String text) {
        MarvisConfig c = MarvisConfig.get();
        if (c.mute || c.silentMode || !c.voiceResponses || text == null || text.isBlank()) return;
        stop();
        final String t = text.replaceAll("§.", "");
        Thread th = new Thread(() -> {
            try {
                String os = System.getProperty("os.name").toLowerCase();
                ProcessBuilder pb;
                String voice = c.ttsVoice.replaceAll("[^A-Za-z0-9 .\\-]", "");
                if (os.contains("win")) {
                    int rate = Math.max(-10, Math.min(10, Math.round((c.ttsSpeed - 1f) * 10)));
                    String script = "Add-Type -AssemblyName System.Speech; $s=New-Object System.Speech.Synthesis.SpeechSynthesizer;"
                        + "$s.Rate=" + rate + "; $s.Volume=" + c.ttsVolume + ";"
                        + (voice.isEmpty() ? "" : "try{$s.SelectVoice('" + voice + "')}catch{};")
                        + "$s.Speak([Console]::In.ReadToEnd())";
                    pb = new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", script);
                } else if (os.contains("mac")) {
                    pb = voice.isEmpty() ? new ProcessBuilder("say", "-r", String.valueOf(Math.round(175 * c.ttsSpeed)))
                        : new ProcessBuilder("say", "-v", voice, "-r", String.valueOf(Math.round(175 * c.ttsSpeed)));
                } else {
                    pb = new ProcessBuilder("espeak", "-s", String.valueOf(Math.round(160 * c.ttsSpeed)),
                        "-a", String.valueOf(c.ttsVolume * 2), "--stdin");
                }
                pb.redirectErrorStream(true);
                Process p = pb.start(); current = p;
                try (OutputStream os2 = p.getOutputStream()) { os2.write(t.getBytes(StandardCharsets.UTF_8)); }
                p.getInputStream().transferTo(java.io.OutputStream.nullOutputStream());
                p.waitFor();
            } catch (Throwable e) {
                if (!warned) { warned = true; System.err.println("[MARVIS] Text-to-speech unavailable: " + e.getMessage()); }
            }
        }, "marvis-tts");
        th.setDaemon(true); th.start();
    }
}
