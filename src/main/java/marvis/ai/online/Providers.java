package marvis.ai.online;

import marvis.config.MarvisConfig;

public class Providers {
    public static AiProvider create(MarvisConfig c) {
        return c.providerType.equals("ANTHROPIC") ? new AnthropicProvider(c) : new OpenAiCompatProvider(c);
    }
}
