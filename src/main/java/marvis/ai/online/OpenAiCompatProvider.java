package marvis.ai.online;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import marvis.ai.Msg;
import marvis.config.MarvisConfig;
import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Works with OpenAI, Groq, OpenRouter, Together, Gemini (OpenAI-compat), local servers, etc. */
public class OpenAiCompatProvider implements AiProvider {
    private final MarvisConfig c;
    public OpenAiCompatProvider(MarvisConfig c) { this.c = c; }

    @Override public CompletableFuture<String> chat(String system, List<Msg> history) {
        JsonObject body = new JsonObject();
        body.addProperty("model", c.model);
        body.addProperty("max_tokens", tokens(c));
        JsonArray msgs = new JsonArray();
        msgs.add(msg("system", system));
        for (Msg m : history) msgs.add(msg(m.role(), m.content()));
        body.add("messages", msgs);
        String url = c.baseUrl.replaceAll("/+$", "") + "/chat/completions";
        HttpRequest req = HttpRequest.newBuilder(URI.create(url))
            .timeout(Duration.ofSeconds(c.timeoutSeconds))
            .header("Content-Type", "application/json")
            .header("Authorization", "Bearer " + c.apiKey)
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return Http.CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            Http.check(r);
            JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
            return o.getAsJsonArray("choices").get(0).getAsJsonObject().getAsJsonObject("message")
                .get("content").getAsString().trim();
        });
    }
    static int tokens(MarvisConfig c) { return switch (c.responseLength) { case "LONG" -> 700; case "MEDIUM" -> 300; default -> 160; }; }
    private static JsonObject msg(String role, String content) {
        JsonObject o = new JsonObject(); o.addProperty("role", role); o.addProperty("content", content); return o;
    }
}
