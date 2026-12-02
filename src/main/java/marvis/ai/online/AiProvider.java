package marvis.ai.online;

import marvis.ai.Msg;
import java.util.List;
import java.util.concurrent.CompletableFuture;

public interface AiProvider {
    CompletableFuture<String> chat(String system, List<Msg> history);
}
