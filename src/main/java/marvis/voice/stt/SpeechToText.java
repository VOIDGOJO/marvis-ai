package marvis.voice.stt;

import com.google.gson.JsonParser;
import marvis.ai.online.Http;
import marvis.config.MarvisConfig;
import java.io.ByteArrayOutputStream;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.CompletableFuture;

/** OpenAI-compatible /audio/transcriptions (OpenAI, Groq, etc.). */
public class SpeechToText {
    public static boolean configured() {
        MarvisConfig c = MarvisConfig.get();
        return !(c.sttApiKey.isBlank() && c.apiKey.isBlank());
    }

    public static CompletableFuture<String> transcribe(byte[] wav) {
        MarvisConfig c = MarvisConfig.get();
        String key = c.sttApiKey.isBlank() ? c.apiKey : c.sttApiKey;
        String boundary = "----marvis" + System.nanoTime();
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        try {
            field(o, boundary, "model", c.sttModel);
            if (!c.sttLanguage.isBlank()) field(o, boundary, "language", c.sttLanguage);
            o.write(("--" + boundary + "\r\nContent-Disposition: form-data; name=\"file\"; filename=\"audio.wav\"\r\nContent-Type: audio/wav\r\n\r\n").getBytes());
            o.write(wav); o.write(("\r\n--" + boundary + "--\r\n").getBytes());
        } catch (Exception e) { return CompletableFuture.failedFuture(e); }
        HttpRequest req = HttpRequest.newBuilder(URI.create(c.sttBaseUrl.replaceAll("/+$", "") + "/audio/transcriptions"))
            .timeout(Duration.ofSeconds(c.timeoutSeconds))
            .header("Authorization", "Bearer " + key)
            .header("Content-Type", "multipart/form-data; boundary=" + boundary)
            .POST(HttpRequest.BodyPublishers.ofByteArray(o.toByteArray())).build();
        return Http.CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            Http.check(r);
            return JsonParser.parseString(r.body()).getAsJsonObject().get("text").getAsString().trim();
        });
    }
    private static void field(ByteArrayOutputStream o, String b, String name, String val) throws Exception {
        o.write(("--" + b + "\r\nContent-Disposition: form-data; name=\"" + name + "\"\r\n\r\n" + val + "\r\n").getBytes("UTF-8"));
    }
}
