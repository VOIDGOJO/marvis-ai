package marvis.ai.local;

import marvis.entity.EntityMonitor;
import marvis.inventory.InventoryAnalyzer;
import marvis.player.PlayerMonitor;
import marvis.scanner.world.WorldScanner;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.List;

/** Offline intelligence: answers from real game data. Returns null if the question isn't a data question. */
public class LocalAi {
    public static String offlineFallback() {
        var p = Minecraft.getInstance().player;
        String base = "I'm running on local intelligence only. ";
        return p == null ? base : base + PlayerMonitor.statusReport(p) + ". Nearby: " + EntityMonitor.summary() + ".";
    }

    public static String answer(String q) {
        var mc = Minecraft.getInstance(); Player p = mc.player;
        if (p == null || mc.level == null) return null;
        String s = q.toLowerCase();

        if (s.matches(".*(how (much|many)) .*")) {
            String w = s.replaceAll(".*how (much|many) ", "").replaceAll("[?.!]|do i have|have i|i have|of my|in my inventory|are there", "").trim();
            if (!w.isEmpty()) {
                String key = w.replace(' ', '_');
                if (key.endsWith("s") && key.length() > 3) key = key.substring(0, key.length() - 1);
                int n = InventoryAnalyzer.count(p, key.equals("iron") ? "iron_ingot" : key);
                return "You have " + n + " " + w + " in your inventory.";
            }
        }
        String missing = s.matches(".*(need|missing|require|build|craft|make).*") ? InventoryAnalyzer.missingFor(p, s) : null;
        if (missing != null) return missing;
        if (s.matches(".*(hotbar|organi[sz]e).*")) return String.join(" ", InventoryAnalyzer.hotbarSuggestion(p));
        if (s.matches(".*(repair|durab).*")) {
            StringBuilder sb = new StringBuilder();
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack st = inv.getItem(i); int d = PlayerMonitor.durabilityPercent(st);
                if (d >= 0 && d <= 40) sb.append(st.getHoverName().getString()).append(" ").append(d).append("%, ");
            }
            for (var sl : PlayerMonitor.ARMOR) {
                ItemStack st = p.getItemBySlot(sl); int d = PlayerMonitor.durabilityPercent(st);
                if (d >= 0 && d <= 40) sb.append(st.getHoverName().getString()).append(" ").append(d).append("%, ");
            }
            return sb.length() == 0 ? "Nothing you carry needs repair yet." : "Needs repair: " + sb.substring(0, sb.length() - 2) + ".";
        }
        if (s.matches(".*(armor|armour|equip).*")) {
            List<String> eq = InventoryAnalyzer.equipment(p);
            ItemStack h = p.getMainHandItem(); int hd = PlayerMonitor.durabilityPercent(h);
            String tool = h.isEmpty() ? "" : " Your held " + h.getHoverName().getString() + (hd >= 0 ? " is at " + hd + "%." : ".");
            return "Equipment: " + String.join("; ", eq) + "." + tool;
        }
        if (s.matches(".*(inventor|what do i have|useful items|what items).*"))
            return String.join(" ", InventoryAnalyzer.analyse(p));
        if (s.matches(".*(scan|surround|around me|what('s| is) nearby|danger|see around).*")) {
            WorldScanner.requestScan(true);
            return "Scanning. Entities: " + EntityMonitor.summary() + ". " + WorldScanner.summary;
        }
        if (s.matches(".*(status|how am i|how is my|health|hungry|hunger|effects).*"))
            return PlayerMonitor.statusReport(p) + ".";
        if (s.matches(".*(where am i|coordinates|position|biome|dimension).*"))
            return "You are in the " + PlayerMonitor.dimensionName() + ", biome " + PlayerMonitor.biomeName()
                + ", at " + p.getBlockX() + ", " + p.getBlockY() + ", " + p.getBlockZ() + ".";
        return null;
    }
}
