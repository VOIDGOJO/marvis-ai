package marvis.hud;

import marvis.config.MarvisConfig;
import marvis.entity.EntityMonitor;
import marvis.entity.EntityMonitor.Kind;
import marvis.scanner.world.Category;
import marvis.scanner.world.Found;
import marvis.scanner.world.WorldScanner;
import marvis.util.Draw;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * ESP overlay for entities and scanned resources (2D boxes projected on screen).
 * Single-player: optional through-walls. Servers: off by default; when enabled needs line of sight,
 * and the scanner only records exposed blocks.
 */
public class Esp {
    public static void render(GuiGraphics g, float pt) {
        MarvisConfig c = MarvisConfig.get();
        Minecraft mc = Minecraft.getInstance();
        var p = mc.player; var level = mc.level;
        if (!c.espEnabled || p == null || level == null || mc.options.hideGui) return;
        boolean sp = mc.getSingleplayerServer() != null;
        if (!sp && !c.espOnServers) return;
        boolean through = sp && c.espThroughWalls;
        Projection pr = new Projection(p, pt, g.guiWidth(), g.guiHeight(), mc.options.fov().get());
        Vec3 eye = p.getEyePosition(pt);

        int labelBudget = 40;
        for (Entity e : level.entitiesForRendering()) {
            if (e == p || !(e instanceof LivingEntity le) || !le.isAlive() || labelBudget <= 0) continue;
            double dist = e.distanceTo(p);
            if (dist > c.espMaxDistance) continue;
            Kind k = EntityMonitor.kind(e);
            if (k == Kind.PLAYER ? !c.espPlayers : !c.espMobs) continue;
            if (!through && !visible(level, p, eye, e.getBoundingBox().getCenter())) continue;
            Vec3 off = e.getPosition(pt).subtract(e.position());
            int[] r = pr.box(e.getBoundingBox().move(off));
            if (r == null) continue;
            int color = switch (k) { case HOSTILE -> Draw.RED; case PLAYER -> Draw.PURPLE; case NEUTRAL -> Draw.ORANGE; default -> Draw.GREEN; };
            drawBox(g, r, color);
            String label = e.getName().getString() + "  " + Math.round(dist) + "m";
            if (k == Kind.PLAYER) label += "  " + Math.round(le.getHealth()) + " HP";
            label(g, r, label, color);
            if (k != Kind.PASSIVE) Draw.bar(g, r[0], r[3] + 2, Math.max(10, r[2] - r[0]), 2, le.getHealth() / Math.max(1f, le.getMaxHealth()), color);
            labelBudget--;
        }

        if (!c.espResources) return;
        int shown = 0;
        for (Found f : WorldScanner.found) {
            if (shown >= 60) break;
            if (!enabled(c, f.cat())) continue;
            double dist = Math.sqrt(f.pos().distToCenterSqr(p.getX(), p.getY(), p.getZ()));
            if (dist > c.espMaxDistance) continue;
            if (!through && !visible(level, p, eye, Vec3.atCenterOf(f.pos()))) continue;
            int[] r = pr.box(new AABB(f.pos()));
            if (r == null) continue;
            drawBox(g, r, f.cat().color);
            label(g, r, f.name() + " ~" + Math.round(dist) + "m", f.cat().color);
            shown++;
        }
    }

    private static boolean enabled(MarvisConfig c, Category cat) {
        return switch (cat) {
            case DIAMOND -> c.espDiamond; case IRON -> c.espIron; case GOLD -> c.espGold; case COAL -> c.espCoal;
            case COPPER -> c.espCopper; case REDSTONE -> c.espRedstone; case LAPIS -> c.espLapis;
            case EMERALD -> c.espEmerald; case DEBRIS -> c.espDebris; case LANDMARK -> c.espLandmarks; default -> false;
        };
    }

    private static boolean visible(net.minecraft.world.level.Level level, Entity p, Vec3 from, Vec3 to) {
        try {
            HitResult hr = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            return hr.getType() == HitResult.Type.MISS || hr.getLocation().distanceToSqr(to) < 1.8;
        } catch (Throwable t) { return false; }
    }

    private static void drawBox(GuiGraphics g, int[] r, int color) {
        int w = Math.max(4, r[2] - r[0]), h = Math.max(4, r[3] - r[1]);
        Draw.outline(g, r[0], r[1], w, h, (color & 0x00FFFFFF) | 0xAA000000);
        int L = Math.max(3, Math.min(w, h) / 4);
        g.fill(r[0] - 1, r[1] - 1, r[0] + L, r[1], color); g.fill(r[0] - 1, r[1] - 1, r[0], r[1] + L, color);
        g.fill(r[0] + w - L, r[1] - 1, r[0] + w + 1, r[1], color); g.fill(r[0] + w, r[1] - 1, r[0] + w + 1, r[1] + L, color);
        g.fill(r[0] - 1, r[1] + h, r[0] + L, r[1] + h + 1, color); g.fill(r[0] - 1, r[1] + h - L, r[0], r[1] + h + 1, color);
        g.fill(r[0] + w - L, r[1] + h, r[0] + w + 1, r[1] + h + 1, color); g.fill(r[0] + w, r[1] + h - L, r[0] + w + 1, r[1] + h + 1, color);
    }

    private static void label(GuiGraphics g, int[] r, String s, int color) {
        int tw = Draw.width(s) + 6, x = (r[0] + r[2]) / 2 - tw / 2, y = r[1] - 12;
        g.fill(x, y, x + tw, y + 11, 0xB0020C1A);
        Draw.outline(g, x, y, tw, 11, color);
        Draw.text(g, s, x + 3, y + 2, 0xFFFFFFFF);
    }
}
