package marvis.entity;

import marvis.core.Marvis;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import java.util.ArrayDeque;
import java.util.Deque;

/** Infers who hurt you from health drops + nearest threat (estimate, not server truth). */
public class CombatTracker {
    public record Hit(String who, float amount, long tick) {}
    public static final Deque<Hit> hits = new ArrayDeque<>();
    public static long underAttackUntil = 0;
    public static String lastAttacker = "";
    private static float lastHealth = -1;

    public static boolean underAttack() { return Marvis.tick < underAttackUntil; }

    public static void tick(Player p) {
        float h = p.getHealth();
        if (lastHealth >= 0 && h < lastHealth - 0.4f) {
            LivingEntity best = null; float bd = 7f;
            var level = Minecraft.getInstance().level;
            for (var e : level.entitiesForRendering()) {
                if (e == p || !(e instanceof LivingEntity le) || !le.isAlive()) continue;
                if (!(e instanceof Player) && !(e instanceof Enemy)) continue;
                float d = e.distanceTo(p);
                if (d < bd) { bd = d; best = le; }
            }
            if (best != null) {
                lastAttacker = best.getName().getString();
                hits.addFirst(new Hit(lastAttacker, lastHealth - h, Marvis.tick));
                while (hits.size() > 3) hits.removeLast();
                underAttackUntil = Marvis.tick + 100;
            }
        }
        lastHealth = h;
        while (!hits.isEmpty() && Marvis.tick - hits.peekLast().tick() > 160) hits.removeLast();
    }
    public static void reset() { hits.clear(); underAttackUntil = 0; lastHealth = -1; }
}
