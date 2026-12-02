package marvis.ai.online;

import java.net.http.HttpClient;
import java.net.http.HttpResponse;
import java.time.Duration;

public final class Http {
    public static final HttpClient CLIENT = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    /** Maps HTTP errors to short messages. Never includes keys. */
    public static void check(HttpResponse<String> r) {
        int s = r.statusCode();
        if (s >= 200 && s < 300) return;
        if (s == 401 || s == 403) throw new RuntimeException("API key rejected");
        if (s == 429) throw new RuntimeException("rate limited, try again shortly");
        if (s == 404) throw new RuntimeException("endpoint or model not found");
        throw new RuntimeException("HTTP " + s);
    }
}
