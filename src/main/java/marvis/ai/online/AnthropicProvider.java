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

public class AnthropicProvider implements AiProvider {
    private final MarvisConfig c;
    public AnthropicProvider(MarvisConfig c) { this.c = c; }

    @Override public CompletableFuture<String> chat(String system, List<Msg> history) {
        JsonObject body = new JsonObject();
        body.addProperty("model", c.model);
        body.addProperty("max_tokens", OpenAiCompatProvider.tokens(c));
        body.addProperty("system", system);
        JsonArray msgs = new JsonArray();
        for (Msg m : history) {
            JsonObject o = new JsonObject(); o.addProperty("role", m.role()); o.addProperty("content", m.content()); msgs.add(o);
        }
        body.add("messages", msgs);
        String base = c.baseUrl.contains("anthropic.com") ? c.baseUrl.replaceAll("/+$", "") : "https://api.anthropic.com/v1";
        HttpRequest req = HttpRequest.newBuilder(URI.create(base + "/messages"))
            .timeout(Duration.ofSeconds(c.timeoutSeconds))
            .header("Content-Type", "application/json")
            .header("x-api-key", c.apiKey).header("anthropic-version", "2023-06-01")
            .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        return Http.CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString()).thenApply(r -> {
            Http.check(r);
            JsonObject o = JsonParser.parseString(r.body()).getAsJsonObject();
            StringBuilder sb = new StringBuilder();
            for (var e : o.getAsJsonArray("content")) {
                JsonObject b = e.getAsJsonObject();
                if (b.has("text")) sb.append(b.get("text").getAsString());
            }
            return sb.toString().trim();
        });
    }
}
