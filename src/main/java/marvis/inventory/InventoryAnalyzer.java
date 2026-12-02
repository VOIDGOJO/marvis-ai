package marvis.inventory;

import marvis.player.PlayerMonitor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import java.util.*;

/** Read-only analysis. Never moves, drops or equips anything. */
public class InventoryAnalyzer {
    public static String path(ItemStack s) { return BuiltInRegistries.ITEM.getKey(s.getItem()).getPath(); }

    public static int count(Player p, String idContains) {
        int n = 0; var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && path(s).contains(idContains)) n += s.getCount();
        }
        return n;
    }

    public static boolean isTool(String pa) {
        return pa.endsWith("sword") || pa.endsWith("pickaxe") || pa.endsWith("_axe") || pa.endsWith("shovel")
            || pa.endsWith("hoe") || pa.equals("bow") || pa.equals("crossbow") || pa.equals("trident") || pa.equals("mace");
    }
    public static boolean isArmor(String pa) {
        return pa.endsWith("_helmet") || pa.endsWith("_chestplate") || pa.endsWith("_leggings") || pa.endsWith("_boots") || pa.equals("elytra");
    }

    public static List<String> analyse(Player p) {
        var inv = p.getInventory();
        Map<String, Integer> totals = new TreeMap<>();
        List<String> low = new ArrayList<>(), tools = new ArrayList<>(), food = new ArrayList<>();
        int used = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (s.isEmpty()) continue;
            used++;
            String name = s.getHoverName().getString();
            totals.merge(name, s.getCount(), Integer::sum);
            int d = PlayerMonitor.durabilityPercent(s);
            if (d >= 0 && d <= 30) low.add(name + " (" + d + "%)");
            if (isTool(path(s))) tools.add(name);
            if (s.has(DataComponents.FOOD)) food.add(name + " x" + s.getCount());
        }
        List<String> out = new ArrayList<>();
        out.add("Inventory: " + used + "/" + inv.getContainerSize() + " slots used, " + totals.size() + " distinct items.");
        totals.entrySet().stream().sorted((a, b) -> b.getValue() - a.getValue()).limit(6)
            .forEach(e -> out.add("- " + e.getKey() + " x" + e.getValue()));
        if (!tools.isEmpty()) out.add("Tools/weapons: " + String.join(", ", tools));
        if (!food.isEmpty()) out.add("Food: " + String.join(", ", food));
        if (!low.isEmpty()) out.add("Needs repair: " + String.join(", ", low));
        List<String> dupes = new ArrayList<>();
        Map<String, Integer> stacks = new HashMap<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.getMaxStackSize() > 1 && s.getCount() < s.getMaxStackSize()) stacks.merge(s.getHoverName().getString(), 1, Integer::sum);
        }
        stacks.forEach((k, v) -> { if (v > 1) dupes.add(k + " (" + v + " partial stacks)"); });
        if (!dupes.isEmpty()) out.add("Mergeable stacks: " + String.join(", ", dupes));
        out.add("Iron ingots: " + count(p, "iron_ingot") + ", gold: " + count(p, "gold_ingot") + ", diamonds: " + count(p, "diamond") + ".");
        return out;
    }

    static int tier(String pa) {
        if (pa.startsWith("netherite")) return 5; if (pa.startsWith("diamond")) return 4; if (pa.startsWith("iron")) return 3;
        if (pa.startsWith("chainmail")) return 2; if (pa.startsWith("golden") || pa.startsWith("turtle")) return 1; return 0;
    }

    public static List<String> equipment(Player p) {
        List<String> out = new ArrayList<>();
        EquipmentSlot[] slots = PlayerMonitor.ARMOR; String[] suf = {"_helmet", "_chestplate", "_leggings", "_boots"};
        var inv = p.getInventory();
        for (int k = 0; k < 4; k++) {
            ItemStack worn = p.getItemBySlot(slots[k]);
            String wp = worn.isEmpty() ? "" : path(worn);
            int wt = worn.isEmpty() ? -1 : tier(wp);
            if (!worn.isEmpty()) {
                int d = PlayerMonitor.durabilityPercent(worn);
                out.add(worn.getHoverName().getString() + (d >= 0 ? " (" + d + "%)" : ""));
            } else out.add("No " + suf[k].substring(1) + " equipped");
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && path(s).endsWith(suf[k]) && tier(path(s)) > wt)
                    { out.add("Suggestion: equip " + s.getHoverName().getString() + " (better than current)."); break; }
            }
        }
        return out;
    }

    public static List<String> hotbarSuggestion(Player p) {
        String[] order = {"sword", "pickaxe", "_axe", "shovel", "bow"};
        List<String> out = new ArrayList<>();
        var inv = p.getInventory();
        int slot = 1;
        for (String key : order) {
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (!s.isEmpty() && path(s).contains(key)) {
                    if (i != slot - 1) out.add("Put " + s.getHoverName().getString() + " in slot " + slot + (i < 9 ? " (now slot " + (i + 1) + ")." : " (from inventory)."));
                    slot++; break;
                }
            }
        }
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && s.has(DataComponents.FOOD) && i >= 9) { out.add("Move " + s.getHoverName().getString() + " into the hotbar."); break; }
        }
        if (out.isEmpty()) out.add("Your hotbar is already sensibly arranged.");
        out.add("I only suggest; nothing is moved without you.");
        return out;
    }

    /** Hotbar slot (0-8) of best healing item, or -1. */
    public static int healingSlot(Player p) {
        int best = -1, bestScore = 0;
        for (int i = 0; i < 9; i++) {
            ItemStack s = p.getInventory().getItem(i);
            if (s.isEmpty()) continue;
            String pa = path(s); int sc = 0;
            if (pa.equals("enchanted_golden_apple")) sc = 5; else if (pa.equals("golden_apple")) sc = 4;
            else if (pa.equals("potion")) sc = 3; else if (s.has(DataComponents.FOOD)) sc = 2;
            if (sc > bestScore) { bestScore = sc; best = i; }
        }
        return best;
    }

    public static final Map<String, Map<String, Integer>> TASKS = new LinkedHashMap<>();
    static {
        TASKS.put("nether portal", Map.of("obsidian", 10, "flint_and_steel", 1));
        TASKS.put("iron armor", Map.of("iron_ingot", 24));
        TASKS.put("diamond pickaxe", Map.of("diamond", 3, "stick", 2));
        TASKS.put("diamond sword", Map.of("diamond", 2, "stick", 1));
        TASKS.put("shelter", Map.of("planks", 20, "torch", 4, "door", 1));
        TASKS.put("furnace", Map.of("cobblestone", 8));
        TASKS.put("enchanting table", Map.of("obsidian", 4, "diamond", 2, "book", 1));
    }

    public static String missingFor(Player p, String task) {
        for (var e : TASKS.entrySet()) if (task.contains(e.getKey())) {
            List<String> missing = new ArrayList<>();
            for (var r : e.getValue().entrySet()) {
                int have = count(p, r.getKey());
                if (have < r.getValue()) missing.add((r.getValue() - have) + " more " + r.getKey().replace('_', ' '));
            }
            return missing.isEmpty() ? "You have everything needed for a " + e.getKey() + "."
                : "For a " + e.getKey() + " you still need " + String.join(", ", missing) + ".";
        }
        return null;
    }
}
