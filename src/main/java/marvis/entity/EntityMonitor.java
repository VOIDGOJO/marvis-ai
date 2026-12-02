package marvis.entity;

import marvis.alerts.AlertManager;
import marvis.alerts.AlertManager.Level;
import marvis.config.MarvisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Uses only entities the client already knows about. */
public class EntityMonitor {
    public enum Kind { HOSTILE, NEUTRAL, PASSIVE, PLAYER }
    public record PlayerInfo(String name, float hp, float dist) {}

    private static final Map<Integer, Float> lastDistance = new HashMap<>();
    public static Map<String, Integer> counts = new LinkedHashMap<>();
    public static List<PlayerInfo> players = new ArrayList<>();
    public static List<Entity> radar = new ArrayList<>();
    public static int hostilesNear = 0, closeThreats = 0;
    public static String closestHostile = null;

    public static Kind kind(Entity e) {
        if (e instanceof Player) return Kind.PLAYER;
        if (e instanceof Enemy) return Kind.HOSTILE;
        if (e instanceof NeutralMob) return Kind.NEUTRAL;
        return Kind.PASSIVE;
    }

    public static String direction(Player p, Entity e) {
        Vec3 to = e.position().subtract(p.position());
        double yawTo = Math.toDegrees(Math.atan2(-to.x, to.z));
        double rel = ((yawTo - p.getYRot()) % 360 + 540) % 360 - 180;
        if (Math.abs(rel) < 45) return "ahead";
        if (Math.abs(rel) > 135) return "behind you";
        return rel > 0 ? "to your right" : "to your left";
    }

    public static void tick(Player p) {
        var level = Minecraft.getInstance().level;
        if (level == null) return;
        MarvisConfig c = MarvisConfig.get();
        int radius = Math.max(c.hostileAlertRadius, c.scanRange);
        Map<String, Integer> cnt = new HashMap<>();
        List<PlayerInfo> pl = new ArrayList<>(); List<Entity> rad = new ArrayList<>();
        Map<Integer, Float> now = new HashMap<>();
        hostilesNear = 0; closeThreats = 0; closestHostile = null; float best = 1e9f;
        for (Entity e : level.entitiesForRendering()) {
            if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
            float d = e.distanceTo(p);
            if (d > radius) continue;
            Kind k = kind(e);
            rad.add(e);
            if (k == Kind.PLAYER) pl.add(new PlayerInfo(e.getName().getString(), le.getHealth(), d));
            else cnt.merge(e.getType().getDescription().getString(), 1, Integer::sum);
            now.put(e.getId(), d);
            if (k == Kind.HOSTILE && d <= c.hostileAlertRadius) {
                hostilesNear++;
                if (d < 8) closeThreats++;
                if (d < best) { best = d; closestHostile = e.getName().getString() + " " + Math.round(d) + "m"; }
                Float prev = lastDistance.get(e.getId());
                if (c.entityMonitoring && prev != null && d < prev - 0.05f)
                    AlertManager.fire("hostile-" + e.getType().toShortString(), Level.WARNING, "HOSTILE APPROACHING",
                        e.getName().getString() + " approaching " + direction(p, e) + " (" + Math.round(d) + " blocks).");
            }
        }
        for (PlayerInfo pi : pl) if (pi.dist() < 16) closeThreats++;
        List<Map.Entry<String, Integer>> es = new ArrayList<>(cnt.entrySet());
        es.sort((a, b) -> b.getValue() - a.getValue());
        counts = new LinkedHashMap<>(); for (var en : es) counts.put(en.getKey(), en.getValue());
        pl.sort(Comparator.comparingDouble(PlayerInfo::dist));
        players = pl; radar = rad;
        lastDistance.clear(); lastDistance.putAll(now);
    }

    public static String summary() {
        if (counts.isEmpty() && players.isEmpty()) return "none nearby";
        StringBuilder sb = new StringBuilder();
        counts.forEach((k, v) -> sb.append(k).append(" x").append(v).append(", "));
        for (PlayerInfo pi : players) sb.append("player ").append(pi.name()).append(" ").append(Math.round(pi.dist())).append("m ").append(Math.round(pi.hp())).append("HP, ");
        if (closestHostile != null) sb.append("nearest hostile ").append(closestHostile);
        return sb.toString();
    }

    public static void reset() { lastDistance.clear(); counts = new LinkedHashMap<>(); players = new ArrayList<>(); radar = new ArrayList<>();
        hostilesNear = 0; closeThreats = 0; closestHostile = null; }
}
