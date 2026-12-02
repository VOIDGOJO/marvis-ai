package marvis.core;

import marvis.ai.Msg;
import marvis.ai.context.ContextBuilder;
import marvis.ai.context.ConversationMemory;
import marvis.ai.local.LocalAi;
import marvis.ai.online.Providers;
import marvis.config.MarvisConfig;
import marvis.voice.tts.TextToSpeech;
import net.minecraft.client.Minecraft;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Central assistant state: conversation, replies, pending yes/no prompt. */
public final class Marvis {
    public record Prompt(String text, Runnable yes, long expiresTick) {}

    public static long tick = 0;
    public static final ConversationMemory memory = new ConversationMemory();
    public static volatile boolean listening = false, thinking = false;
    public static volatile boolean onlineOk = true;
    public static String lastReply = "";
    public static long replyStart = 0, replyUntil = 0;
    public static Prompt prompt;
    private static int requestId = 0;
    private static CompletableFuture<String> inFlight;

    /** Must be called on the game thread. */
    public static void reply(String text) {
        thinking = false;
        memory.add("assistant", text);
        lastReply = text; replyStart = tick; replyUntil = tick + Math.max(240, text.length() * 3L);
        MarvisConfig c = MarvisConfig.get();
        if (c.voiceResponses && !c.silentMode && !c.mute) TextToSpeech.speak(text);
    }

    public static void ask(String question) {
        question = question.trim();
        if (question.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.player == null) return;
        MarvisConfig c = MarvisConfig.get();
        String stripped = question.replaceFirst("(?i)^\\s*(hey\\s+)?marvis[,:!.]?\\s*", "");
        if (!stripped.isBlank()) question = stripped;
        memory.add("user", question);
        String local = LocalAi.answer(question);
        if (local != null) { reply(local); return; }
        if (!c.onlineEnabled || c.apiKey.isBlank()) { reply(LocalAi.offlineFallback()); return; }

        thinking = true;
        final int id = ++requestId;
        if (inFlight != null) inFlight.cancel(true);
        List<Msg> hist = memory.withContext(question, ContextBuilder.context(question));
        try {
            inFlight = Providers.create(c).chat(ContextBuilder.system(c), hist);
        } catch (Throwable t) { onlineOk = false; reply(LocalAi.offlineFallback()); return; }
        inFlight.whenComplete((txt, err) -> mc.execute(() -> {
            if (id != requestId) return;
            if (err != null) {
                onlineOk = false;
                String m = err.getCause() != null ? err.getCause().getMessage() : err.getMessage();
                reply("Online AI unavailable (" + (m == null ? "error" : m) + "). Using local intelligence only.");
            } else { onlineOk = true; reply(txt); }
        }));
    }

    public static void cancelRequest() { requestId++; if (inFlight != null) inFlight.cancel(true); thinking = false; }

    public static void prompt(String text, Runnable yes) {
        prompt = new Prompt(text, yes, tick + 400);
        lastReply = text; replyStart = tick; replyUntil = tick + 400;
    }

    public static void reset() { cancelRequest(); prompt = null; listening = false; lastReply = ""; memory.clear(); }
}
