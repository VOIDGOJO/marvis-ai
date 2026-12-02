package marvis.ai.context;

import marvis.config.MarvisConfig;
import marvis.entity.EntityMonitor;
import marvis.inventory.InventoryAnalyzer;
import marvis.player.PlayerMonitor;
import marvis.scanner.world.WorldScanner;
import net.minecraft.client.Minecraft;

/** Sends only what the question needs. Inventory/position only if asked or permitted. */
public class ContextBuilder {
    public static String system(MarvisConfig c) {
        String len = switch (c.responseLength) {
            case "LONG" -> "Answer in up to 8 sentences.";
            case "MEDIUM" -> "Answer in up to 4 sentences.";
            default -> "Answer in at most 2 short sentences.";
        };
        return "You are MARVIS, an in-game assistant for Minecraft Java Edition 1.21. Personality: " + c.personality
            + ". " + len + " Use ONLY the live game data provided; if something is not in it, say you cannot see it. "
            + "Plain text, no markdown. Speak naturally because replies may be read aloud.";
    }

    public static String context(String q) {
        MarvisConfig c = MarvisConfig.get();
        var mc = Minecraft.getInstance(); var p = mc.player;
        if (p == null || mc.level == null) return "No world loaded.";
        String lq = q.toLowerCase();
        StringBuilder sb = new StringBuilder();
        sb.append(PlayerMonitor.statusReport(p)).append('\n');
        sb.append("Dimension: ").append(PlayerMonitor.dimensionName()).append(", biome: ").append(PlayerMonitor.biomeName()).append('\n');
        sb.append("Nearby entities: ").append(EntityMonitor.summary()).append('\n');
        if (lq.matches(".*(scan|around|nearby|surround|see|danger|ore|cave|resource|find).*"))
            sb.append("Scanner: ").append(WorldScanner.summary).append('\n');
        boolean invAsked = lq.matches(".*(inventor|item|have|armor|tool|iron|diamond|craft|need|equip|hotbar|food).*");
        if (c.sendInventoryToAi || invAsked) for (String l : InventoryAnalyzer.analyse(p)) sb.append(l).append('\n');
        if (c.sendPositionToAi && !c.hideCoordsFromAi)
            sb.append("Position: ").append(p.getBlockX()).append(' ').append(p.getBlockY()).append(' ').append(p.getBlockZ()).append('\n');
        return sb.toString();
    }
}
