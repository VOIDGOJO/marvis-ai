package marvis.voice;

import marvis.alerts.AlertManager;
import marvis.alerts.AlertManager.Level;
import marvis.config.MarvisConfig;
import marvis.core.Marvis;
import marvis.voice.stt.MicRecorder;
import marvis.voice.stt.SpeechToText;
import marvis.voice.tts.TextToSpeech;
import net.minecraft.client.Minecraft;

public class VoiceController {
    private static MicRecorder rec;

    public static boolean recording() { return rec != null; }

    public static void start() {
        MarvisConfig c = MarvisConfig.get();
        if (rec != null) return;
        if (c.mute) { AlertManager.fire("mic-muted", Level.INFO, "MUTED", "MARVIS is muted."); return; }
        if (!MicRecorder.available()) { AlertManager.fire("mic-none", Level.WARNING, "NO MICROPHONE", "No microphone found. Use text chat (B)."); return; }
        if (!SpeechToText.configured()) { AlertManager.fire("stt-key", Level.WARNING, "VOICE SETUP", "Set an API key in MARVIS settings (U) for speech recognition, or use text chat (B)."); return; }
        try {
            TextToSpeech.stop();                       // interruptible responses
            rec = new MicRecorder(); rec.start(); Marvis.listening = true;
        } catch (Throwable t) {
            rec = null; Marvis.listening = false;
            AlertManager.fire("mic-denied", Level.WARNING, "MIC UNAVAILABLE", "Microphone could not be opened (permission or in use).");
        }
    }

    public static void stop() {
        if (rec == null) return;
        byte[] wav = rec.stop(); rec = null; Marvis.listening = false;
        var mc = Minecraft.getInstance();
        if (wav == null) return;
        Marvis.thinking = true;
        SpeechToText.transcribe(wav).whenComplete((txt, err) -> mc.execute(() -> {
            Marvis.thinking = false;
            if (err != null) {
                String m = err.getCause() != null ? err.getCause().getMessage() : err.getMessage();
                Marvis.reply("Speech recognition failed (" + m + "). You can type with B instead.");
            } else if (txt == null || txt.isBlank()) Marvis.reply("I did not catch that.");
            else Marvis.ask(txt);
        }));
    }

    public static void toggle() { if (rec == null) start(); else stop(); }
    public static void shutdown() { if (rec != null) { rec.stop(); rec = null; } Marvis.listening = false; TextToSpeech.stop(); }
}
