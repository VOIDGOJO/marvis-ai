package marvis.alerts;

import marvis.config.MarvisConfig;
import marvis.core.Marvis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.sounds.SoundEvents;
import java.util.HashMap;
import java.util.Map;

/** Priority alerts: cooldown-based duplicate suppression, visual banner + optional sound. */
public class AlertManager {
    public enum Level { CRITICAL, WARNING, INFO, SCANNER, INVENTORY, AI }
    public record Alert(Level level, String title, String text, long tick) {}

    private static final Map<String, Long> lastFired = new HashMap<>();
    private static Alert current;

    public static void fire(String key, Level level, String title, String text) {
        MarvisConfig c = MarvisConfig.get();
        Long last = lastFired.get(key);
        if (last != null && Marvis.tick - last < c.alertCooldownSeconds * 20L) return;
        lastFired.put(key, Marvis.tick);
        long dur = c.alertDurationSeconds * 20L;
        if (current == null || Marvis.tick - current.tick() > dur || level.ordinal() <= current.level().ordinal())
            current = new Alert(level, title, text, Marvis.tick);
        if (c.alertSound && !c.silentMode && !c.mute && (level == Level.CRITICAL || level == Level.WARNING)) {
            try {
                Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(
                    level == Level.CRITICAL ? SoundEvents.ANVIL_LAND : SoundEvents.EXPERIENCE_ORB_PICKUP, 1.0F));
            } catch (Throwable ignored) {}
        }
    }

    public static Alert current() {
        if (current == null) return null;
        if (Marvis.tick - current.tick() > MarvisConfig.get().alertDurationSeconds * 20L) return null;
        return MarvisConfig.get().alertVisual ? current : null;
    }
    public static void tickNoop() {}
    public static void clear() { current = null; lastFired.clear(); }
}
