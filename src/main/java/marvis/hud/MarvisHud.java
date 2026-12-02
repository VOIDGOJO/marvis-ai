package marvis.hud;

import marvis.alerts.AlertManager;
import marvis.config.MarvisConfig;
import marvis.core.Marvis;
import marvis.entity.CombatTracker;
import marvis.entity.EntityMonitor;
import marvis.inventory.InventoryAnalyzer;
import marvis.player.PlayerMonitor;
import marvis.scanner.world.WorldScanner;
import marvis.util.Draw;
import marvis.util.Names;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

public class MarvisHud {
    public static final String VERSION = "v0.2.0";
    public static List<String> suggestions = new ArrayList<>();

    /** Called ~1x/sec from the client tick. */
    public static void updateSuggestions(Player p) {
        List<String> s = new ArrayList<>();
        MarvisConfig c = MarvisConfig.get();
        boolean hostile = EntityMonitor.hostilesNear > 0;
        if (p.getHealth() / p.getMaxHealth() < 0.4f) s.add("Heal / Retreat");
        if (p.getFoodData().getFoodLevel() <= 12) s.add("Get Food");
        long dt = Minecraft.getInstance().level.getDayTime() % 24000;
        if (dt > 12500 && dt < 23000 && !hostile) s.add("Build Shelter");
        else if (hostile) s.add("Fight or Flee");
        if (InventoryAnalyzer.count(p, "_log") + InventoryAnalyzer.count(p, "planks") < 16) s.add("Collect Wood");
        if (c.inventorySuggestions) {
            int a = PlayerMonitor.lowestArmorPercent(p);
            if (a >= 0 && a <= c.lowDurabilityPercent + 10) s.add("Repair Armor");
        }
        if (InventoryAnalyzer.count(p, "pickaxe") > 0 && InventoryAnalyzer.count(p, "torch") > 0 && p.getY() < 60) s.add("Explore Cave");
        if (!WorldScanner.found.isEmpty()) s.add("Mine " + WorldScanner.found.get(0).cat().label);
        suggestions = s.size() > 4 ? new ArrayList<>(s.subList(0, 4)) : s;
    }

    public static void render(GuiGraphics g, DeltaTracker dt) {
        MarvisConfig c = MarvisConfig.get();
        Minecraft mc = Minecraft.getInstance();
        Player p = mc.player;
        if (!c.hudVisible || p == null || mc.level == null || mc.options.hideGui) return;
        float pt = dt.getGameTimeDeltaPartialTick(false);
        Esp.render(g, pt);

        float s = c.hudScale;
        int W = (int) (g.guiWidth() / s), H = (int) (g.guiHeight() / s);
        boolean combat = CombatTracker.underAttack() || EntityMonitor.closeThreats > 0;
        boolean lowHp = p.getHealth() / p.getMaxHealth() <= c.lowHealthPercent / 100f;
        int accent = combat || lowHp ? Draw.RED : Draw.CYAN;
        int op = c.hudOpacity;

        if (combat || lowHp) {
            g.fillGradient(0, 0, g.guiWidth(), 36, 0x55FF0000, 0x00FF0000);
            g.fillGradient(0, g.guiHeight() - 36, g.guiWidth(), g.guiHeight(), 0x00FF0000, 0x55FF0000);
        }

        g.pose().pushMatrix();
        g.pose().scale(s, s);

        // --- identity ---
        Draw.panel(g, 6, 6, 150, 34, op, accent);
        Draw.outline(g, 10, 10, 26, 26, accent);
        Draw.big(g, "M", 17, 14, 2.2f, accent);
        Draw.big(g, "MARVIS", 42, 9, 1.8f, 0xFFFFFFFF);
        Draw.text(g, "AI ASSISTANT", 42, 27, Draw.BLUE);

        String mode = combat ? "Combat Assist" : p.isCreative() ? "Creative" : p.isSpectator() ? "Spectator" : "Survival";
        Draw.panel(g, 6, 44, 124, 46, op, accent);
        String[][] info = {{"Version", VERSION}, {"Mode", mode}, {"Player", Names.ellipsize(p.getName().getString(), 14)}, {"World", Names.ellipsize(worldName(mc), 14)}};
        for (int i = 0; i < 4; i++) {
            Draw.text(g, info[i][0], 11, 49 + i * 10, Draw.GREY);
            Draw.text(g, ": " + info[i][1], 52, 49 + i * 10, 0xFFFFFFFF);
        }

        int y = 94;
        if (!c.compactHud) {
            Draw.panel(g, 6, y, 124, 48, op, accent);
            String ai = !c.onlineEnabled || c.apiKey.isBlank() ? "Local" : Marvis.onlineOk ? "Online" : "Degraded";
            String[][] chips = {{"AI Mode", ai}, {"Scan", c.scannerEnabled ? "On" : "Off"},
                {"Assist", c.mute ? "Muted" : c.silentMode ? "Silent" : "On"}, {"Mic", Marvis.listening ? "Listening" : "Idle"}};
            for (int i = 0; i < 4; i++) {
                Draw.text(g, chips[i][0], 11, y + 5 + i * 10, Draw.GREY);
                Draw.text(g, ": " + chips[i][1], 56, y + 5 + i * 10, Draw.CYAN);
            }
            y += 52;

            if (combat && !EntityMonitor.players.isEmpty()) {
                var pl = EntityMonitor.players;
                int rows = Math.min(4, pl.size());
                Draw.panel(g, 6, y, 130, 16 + rows * 11, op, accent);
                Draw.text(g, "NEARBY PLAYERS : " + pl.size(), 11, y + 4, Draw.CYAN);
                for (int i = 0; i < rows; i++) {
                    var pi = pl.get(i);
                    Draw.text(g, Names.ellipsize(pi.name(), 12), 11, y + 17 + i * 11, 0xFFFFFFFF);
                    String hp = Math.round(pi.hp()) + " HP";
                    Draw.text(g, hp, 132 - Draw.width(hp), y + 17 + i * 11, pi.hp() <= 14 ? Draw.RED : 0xFFFFFFFF);
                }
                y += 20 + rows * 11;
            } else {
                int rows = Math.min(5, EntityMonitor.counts.size());
                Draw.panel(g, 6, y, 124, 16 + Math.max(1, rows) * 11, op, accent);
                Draw.text(g, "DETECTED ENTITIES :", 11, y + 4, Draw.CYAN);
                if (rows == 0) Draw.text(g, "None nearby", 11, y + 17, Draw.GREY);
                int i = 0;
                for (Map.Entry<String, Integer> e : EntityMonitor.counts.entrySet()) {
                    if (i >= rows) break;
                    Draw.text(g, Names.ellipsize(e.getKey(), 14), 11, y + 17 + i * 11, 0xFFFFFFFF);
                    Draw.text(g, ": " + e.getValue(), 100, y + 17 + i * 11, Draw.CYAN);
                    i++;
                }
                y += 20 + Math.max(1, rows) * 11;
            }
            if (CombatTracker.underAttack()) {
                Draw.panel(g, 6, y, 130, 34, op, Draw.RED);
                Draw.text(g, "UNDER ATTACK!", 11, y + 5, Draw.RED);
                Draw.text(g, EntityMonitor.players.size() > 1 ? "Multiple players nearby!" : "Attacker: " + Names.ellipsize(CombatTracker.lastAttacker, 14), 11, y + 18, 0xFFFFFFFF);
                y += 38;
            }
            if (combat) {
                float hpFrac = p.getHealth() / p.getMaxHealth();
                int threats = EntityMonitor.closeThreats;
                String threat = threats >= 3 || hpFrac < 0.4f ? "HIGH" : threats == 2 ? "MEDIUM" : "LOW";
                String action = hpFrac < 0.4f ? "Retreat / Use Pot" : threats >= 3 ? "Retreat" : "Fight";
                Draw.panel(g, 6, y, 130, 46, op, accent);
                Draw.text(g, "COMBAT ANALYSIS :", 11, y + 4, Draw.CYAN);
                Draw.text(g, "Enemies : " + threats, 11, y + 16, 0xFFFFFFFF);
                Draw.text(g, "Threat Level : " + threat, 11, y + 26, threat.equals("HIGH") ? Draw.RED : Draw.ORANGE);
                Draw.text(g, "Best Action : " + action, 11, y + 36, 0xFFFFFFFF);
            }
        }

        boolean dialogue = Marvis.tick < Marvis.replyUntil && !Marvis.lastReply.isEmpty();
        if (!c.compactHud && !combat && !dialogue) blockAnalysis(g, mc, H, op, accent);

        // --- top centre status ---
        int cx = W / 2;
        if (Marvis.listening) {
            Draw.panel(g, cx - 110, 6, 220, 26, op, accent);
            for (int i = 0; i < 9; i++) {
                int bh = 4 + (int) (8 * Math.abs(Math.sin((Marvis.tick + i * 3) * 0.35)));
                Draw.rect(g, cx - 100 + i * 5, 19 - bh / 2, 3, bh, Draw.CYAN);
            }
            Draw.text(g, "Listening to you...", cx - 48, 14, 0xFFFFFFFF);
        } else if (Marvis.thinking) {
            Draw.panel(g, cx - 80, 6, 160, 22, op, accent);
            Draw.textCentered(g, "Thinking" + ".".repeat(1 + (int) (Marvis.tick / 8 % 3)), cx, 13, 0xFFFFFFFF);
        } else if (WorldScanner.sweeping && WorldScanner.announce) {
            Draw.panel(g, cx - 130, 6, 260, 30, op, accent);
            Draw.text(g, "SCANNING THE SURROUNDINGS...", cx - 122, 11, 0xFFFFFFFF);
            Draw.bar(g, cx - 122, 24, 200, 5, WorldScanner.progress, Draw.CYAN);
            Draw.text(g, Math.round(WorldScanner.progress * 100) + "%", cx + 86, 22, Draw.CYAN);
        }

        // --- alert banner ---
        var al = AlertManager.current();
        if (al != null) {
            int col = switch (al.level()) { case CRITICAL -> Draw.RED; case WARNING -> Draw.ORANGE; case INVENTORY -> Draw.GREEN; case SCANNER -> Draw.GREEN; default -> Draw.CYAN; };
            int by = c.alertPosition.equals("CENTER") ? H / 2 - 80 : 40;
            Draw.panel(g, cx - 150, by, 300, 40, op, col);
            Draw.textCentered(g, "! " + al.title() + " !", cx, by + 6, col);
            Draw.textCentered(g, Names.ellipsize(al.text(), 60), cx, by + 22, 0xFFFFFFFF);
        }

        // --- radar + coords ---
        if (c.showRadar) radar(g, p, W - 72, 70, 52, accent);
        if (c.showCoordinates) {
            String xyz = "X: " + p.getBlockX() + "  Y: " + p.getBlockY() + "  Z: " + p.getBlockZ();
            Draw.textCentered(g, xyz, W - 72, 128, 0xFFFFFFFF);
        }

        // --- right panels ---
        int hotR = (int) ((g.guiWidth() / 2 + 91) / s) + 8;
        if (Marvis.prompt != null) {
            int ox = hotR, oy = H - 80;
            Draw.panel(g, ox, oy, 112, 20, 200, Draw.CYAN);
            Draw.text(g, "[Y]  Yes, Use It", ox + 8, oy + 6, 0xFFFFFFFF);
            Draw.panel(g, ox, oy + 26, 112, 20, 200, Draw.BLUE);
            Draw.text(g, "[N]  No, I'm Fine", ox + 8, oy + 32, 0xFFFFFFFF);
        } else if (combat && !CombatTracker.hits.isEmpty()) {
            int rows = CombatTracker.hits.size();
            int ph = 8 + rows * 12;
            Draw.panel(g, W - 150, H - 40 - ph, 144, ph, op, Draw.RED);
            int i = 0;
            for (var h : CombatTracker.hits) {
                Draw.text(g, Names.ellipsize(h.who(), 11) + " hit you ~" + String.format("%.1f", h.amount()), W - 145, H - 36 - ph + i * 12, 0xFFFFFFFF);
                i++;
            }
        } else if (!c.compactHud && !suggestions.isEmpty()) {
            int ph = 16 + suggestions.size() * 12;
            Draw.panel(g, W - 128, H - 34 - ph, 122, ph, op, accent);
            Draw.text(g, "SUGGESTIONS :", W - 123, H - 30 - ph, Draw.CYAN);
            for (int i = 0; i < suggestions.size(); i++)
                Draw.text(g, "> " + suggestions.get(i), W - 123, H - 30 - ph + 13 + i * 12, 0xFFFFFFFF);
        }

        // --- dialogue box ---
        if (dialogue || Marvis.prompt != null) dialogue(g, mc, s, H, op);

        // --- bottom bars ---
        Draw.panel(g, 6, H - 24, 170, 18, op, accent);
        Draw.text(g, combat ? "MARVIS | STAY ALERT, SURVIVE!" : "MARVIS | AI. ALWAYS WITH YOU.", 12, H - 19, Draw.BLUE);
        Draw.panel(g, W - 190, H - 24, 184, 18, op, accent);
        Draw.text(g, combat ? "Analyzing... Threat: " + EntityMonitor.closeThreats + " Fighting..." : "Analyzing... Mapping... Assisting...", W - 184, H - 19, combat ? Draw.RED : Draw.BLUE);

        g.pose().popMatrix();
    }

    private static String worldName(Minecraft mc) {
        try {
            if (mc.getSingleplayerServer() != null) return mc.getSingleplayerServer().getWorldData().getLevelName();
            if (mc.getCurrentServer() != null) return mc.getCurrentServer().name;
        } catch (Throwable ignored) {}
        return "World";
    }

    private static void blockAnalysis(GuiGraphics g, Minecraft mc, int H, int op, int accent) {
        if (!(mc.hitResult instanceof BlockHitResult bhr) || bhr.getType() != HitResult.Type.BLOCK) return;
        BlockState st = mc.level.getBlockState(bhr.getBlockPos());
        if (st.isAir()) return;
        String name = Names.pretty(BuiltInRegistries.BLOCK.getKey(st.getBlock()).getPath());
        float hard = st.getDestroySpeed(mc.level, bhr.getBlockPos());
        String tool = st.is(BlockTags.MINEABLE_WITH_PICKAXE) ? "Pickaxe" : st.is(BlockTags.MINEABLE_WITH_AXE) ? "Axe"
            : st.is(BlockTags.MINEABLE_WITH_SHOVEL) ? "Shovel" : st.is(BlockTags.MINEABLE_WITH_HOE) ? "Hoe" : "Any / Hand";
        int y = H - 84;
        Draw.panel(g, 6, y, 150, 54, op, accent);
        Draw.text(g, "BLOCK ANALYSIS :", 11, y + 4, Draw.CYAN);
        int col = 0xFF000000 | st.getMapColor(mc.level, bhr.getBlockPos()).col;
        Draw.rect(g, 11, y + 18, 28, 28, col); Draw.outline(g, 11, y + 18, 28, 28, 0xFFFFFFFF);
        Draw.text(g, Names.ellipsize(name, 18), 46, y + 18, 0xFFFFFFFF);
        Draw.text(g, "Hardness : " + (hard < 0 ? "Unbreakable" : String.valueOf(hard)), 46, y + 29, Draw.BLUE);
        Draw.text(g, "Tool : " + tool, 46, y + 40, Draw.BLUE);
    }

    private static void radar(GuiGraphics g, Player p, int cx, int cy, int r, int accent) {
        Draw.rect(g, cx - r, cy - r, 2 * r, 2 * r, 0x00000000);
        for (int dy = -r; dy <= r; dy += 2) {                       // dark disc
            int hw = (int) Math.sqrt((double) r * r - (double) dy * dy);
            g.fill(cx - hw, cy + dy, cx + hw, cy + dy + 2, 0x99020C1A);
        }
        Draw.circle(g, cx, cy, r, accent); Draw.circle(g, cx, cy, r - 1, accent); Draw.circle(g, cx, cy, r / 2, 0x6600E5FF);
        g.fill(cx - r, cy, cx + r, cy + 1, 0x4400E5FF); g.fill(cx, cy - r, cx + 1, cy + r, 0x4400E5FF);
        double yaw = Math.toRadians(p.getYRot());
        double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
        String[] L = {"N", "E", "S", "W"}; int[][] D = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}};
        for (int i = 0; i < 4; i++) {
            double sx = D[i][0] * rx + D[i][1] * rz, sy = D[i][0] * fx + D[i][1] * fz;
            Draw.textCentered(g, L[i], cx + (int) (sx * (r + 9)), cy - (int) (sy * (r + 9)) - 4, 0xFFFFFFFF);
        }
        double range = Math.max(MarvisConfig.get().scanRange, 16);
        for (Entity e : EntityMonitor.radar) {
            double dx = e.getX() - p.getX(), dz = e.getZ() - p.getZ();
            double sx = (dx * rx + dz * rz) / range * r, sy = (dx * fx + dz * fz) / range * r;
            if (sx * sx + sy * sy > (r - 3) * (r - 3)) continue;
            int col = switch (EntityMonitor.kind(e)) { case HOSTILE -> Draw.RED; case PLAYER -> Draw.PURPLE; case NEUTRAL -> Draw.ORANGE; default -> Draw.GREEN; };
            Draw.rect(g, cx + (int) sx - 1, cy - (int) sy - 1, 3, 3, col);
        }
        Draw.rect(g, cx - 1, cy - 1, 3, 3, Draw.CYAN); Draw.rect(g, cx, cy - 6, 1, 5, Draw.CYAN);
    }

    private static void dialogue(GuiGraphics g, Minecraft mc, float s, int H, int op) {
        int hotL = (int) ((g.guiWidth() / 2 - 91) / s) - 10;
        int w = Math.max(160, hotL - 6), y = H - 88, h = 56;
        Draw.panel(g, 6, y, w, h, 200, Draw.BLUE);
        Draw.text(g, "MARVIS", 14, y - 10, Draw.CYAN);
        Draw.outline(g, 12, y + 8, 30, 30, Draw.CYAN); Draw.big(g, "M", 20, y + 13, 2.4f, Draw.CYAN);
        int chars = (int) Math.min(Marvis.lastReply.length(), (Marvis.tick - Marvis.replyStart + 1) * 3);
        String shown = Marvis.lastReply.substring(0, Math.max(0, chars));
        List<FormattedCharSequence> lines = mc.font.split(Component.literal(shown), w - 60);
        for (int i = 0; i < Math.min(4, lines.size()); i++)
            g.drawString(mc.font, lines.get(i), 50, y + 7 + i * 11, 0xFFFFFFFF, false);
    }
}
