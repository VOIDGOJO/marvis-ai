package marvis.scanner.world;

import marvis.alerts.AlertManager;
import marvis.alerts.AlertManager.Level;
import marvis.config.MarvisConfig;
import marvis.core.Marvis;
import marvis.util.Names;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/**
 * Incremental, budgeted scan around the player. Never loads chunks (checks hasChunk).
 * On servers only EXPOSED blocks (touching air/transparent) are recorded, so nothing hidden is revealed.
 */
public class WorldScanner {
    public static List<Found> found = new ArrayList<>();
    public static String summary = "No scan yet.";
    public static float progress = 1f;
    public static boolean sweeping = false;
    public static long lastCompleteTick = -1000;
    public static boolean announce = false;
    public static double nearestLava = 999;

    private static final Map<Block, Category> MAP = new HashMap<>();
    private static boolean mapBuilt = false;
    private static List<Found> pending = new ArrayList<>();
    private static Map<Category, Integer> counts = new EnumMap<>(Category.class);
    private static int cursor, total, side, radius;
    private static BlockPos origin;
    private static long nextSweep = 0;

    private static void buildMap() {
        mapBuilt = true;
        for (Block b : BuiltInRegistries.BLOCK) {
            String p = BuiltInRegistries.BLOCK.getKey(b).getPath();
            Category c = null;
            if (p.contains("diamond_ore")) c = Category.DIAMOND;
            else if (p.contains("iron_ore")) c = Category.IRON;
            else if (p.contains("gold_ore") || p.equals("nether_gold_ore")) c = Category.GOLD;
            else if (p.contains("coal_ore")) c = Category.COAL;
            else if (p.contains("copper_ore")) c = Category.COPPER;
            else if (p.contains("redstone_ore")) c = Category.REDSTONE;
            else if (p.contains("lapis_ore")) c = Category.LAPIS;
            else if (p.contains("emerald_ore")) c = Category.EMERALD;
            else if (p.equals("ancient_debris")) c = Category.DEBRIS;
            else if (p.equals("nether_portal") || p.equals("spawner") || p.equals("trial_spawner") || p.equals("end_portal_frame")
                || p.equals("bell") || p.equals("chest") || p.equals("end_portal") || p.equals("vault")) c = Category.LANDMARK;
            else if (p.equals("lava")) c = Category.LAVA;
            if (c != null) MAP.put(b, c);
        }
    }

    public static boolean isServer() { return Minecraft.getInstance().getSingleplayerServer() == null; }

    public static void requestScan(boolean announceResult) {
        nextSweep = 0; announce = announceResult;
    }

    public static void tick(Minecraft mc, Player p) {
        MarvisConfig c = MarvisConfig.get();
        var level = mc.level;
        if (!c.scannerEnabled || level == null) return;
        if (!mapBuilt) buildMap();
        if (!sweeping) {
            if (Marvis.tick < nextSweep) return;
            origin = p.blockPosition(); radius = c.scanRange; side = radius * 2 + 1; total = side * side * side;
            cursor = 0; pending = new ArrayList<>(); counts = new EnumMap<>(Category.class); nearestLava = 999; sweeping = true;
        }
        boolean server = isServer();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos(), n = new BlockPos.MutableBlockPos();
        int budget = c.scanBudgetPerTick;
        while (budget-- > 0 && cursor < total) {
            int idx = cursor++;
            int x = idx % side - radius, z = (idx / side) % side - radius, y = idx / (side * side) - radius;
            pos.set(origin.getX() + x, origin.getY() + y, origin.getZ() + z);
            if (level.isOutsideBuildHeight(pos)) continue;
            if (!level.getChunkSource().hasChunk(pos.getX() >> 4, pos.getZ() >> 4)) continue;
            BlockState st = level.getBlockState(pos);
            if (st.isAir()) continue;
            Category cat = MAP.get(st.getBlock());
            if (cat == null) continue;
            if (cat == Category.LAVA) {
                double d = Math.sqrt(pos.distToCenterSqr(p.getX(), p.getY(), p.getZ()));
                if (d < nearestLava) nearestLava = d;
                counts.merge(cat, 1, Integer::sum); continue;
            }
            if (server) {                                 // never reveal buried blocks on servers
                boolean exposed = false;
                for (Direction dir : Direction.values()) {
                    n.set(pos).move(dir);
                    if (!level.getBlockState(n).canOcclude()) { exposed = true; break; }
                }
                if (!exposed) continue;
            }
            String name = Names.pretty(BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath());
            pending.add(new Found(pos.immutable(), cat, name));
            counts.merge(cat, 1, Integer::sum);
        }
        progress = total == 0 ? 1f : (float) cursor / total;
        if (cursor >= total) finish(p, c);
    }

    private static void finish(Player p, MarvisConfig c) {
        Vec3 pv = p.position();
        pending.sort(Comparator.comparingDouble(f -> f.pos().distToCenterSqr(pv.x, pv.y, pv.z)));
        found = pending;
        sweeping = false; progress = 1f; lastCompleteTick = Marvis.tick;
        nextSweep = Marvis.tick + c.scanIntervalSeconds * 20L;
        StringBuilder sb = new StringBuilder("Within " + radius + " blocks: ");
        boolean any = false;
        for (Category cat : Category.values()) {
            int n = counts.getOrDefault(cat, 0);
            if (n > 0 && cat != Category.LAVA) { sb.append(n).append(' ').append(cat.label).append(", "); any = true; }
        }
        if (!any) sb.append("no notable resources, ");
        if (nearestLava < 999) sb.append("lava ").append(Math.round(nearestLava)).append("m away, ");
        sb.append(isServer() ? "(server: exposed blocks only)." : "(single-player).");
        summary = sb.toString();
        if (announce) {
            announce = false;
            AlertManager.fire("scan-done", Level.SCANNER, "SCAN COMPLETE", "Surroundings scanned successfully!");
        }
    }

    /** Local fall/lava hazard checks. Cheap; called ~2x per second. */
    public static void hazards(Minecraft mc, Player p) {
        var level = mc.level;
        if (level == null) return;
        if (nearestLava < 4) AlertManager.fire("lava", Level.CRITICAL, "LAVA NEARBY", "Lava is " + Math.round(nearestLava) + " blocks away.");
        if (!p.onGround() || p.isShiftKeyDown()) return;
        double yawR = Math.toRadians(p.getYRot());
        double lx = -Math.sin(yawR), lz = Math.cos(yawR);
        for (int d = 1; d <= 3; d++) {
            BlockPos base = BlockPos.containing(p.getX() + lx * d, p.getY() - 0.5, p.getZ() + lz * d);
            int air = 0;
            for (int dy = 0; dy < 6; dy++) {
                BlockState st = level.getBlockState(base.below(dy));
                if (st.canOcclude() || !st.getFluidState().isEmpty()) break;
                air++;
            }
            if (air >= 5) { AlertManager.fire("drop", Level.WARNING, "DROP AHEAD", "Watch out, there is a drop ahead."); return; }
        }
    }

    public static void reset() { found = new ArrayList<>(); sweeping = false; nextSweep = 0; summary = "No scan yet."; progress = 1f; nearestLava = 999; }
}
