package marvis.player;

import marvis.alerts.AlertManager;
import marvis.alerts.AlertManager.Level;
import marvis.config.MarvisConfig;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

public class PlayerMonitor {
    public static final EquipmentSlot[] ARMOR = { EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET };

    public static int durabilityPercent(ItemStack s) {
        if (s.isEmpty() || !s.isDamageableItem()) return -1;
        int max = s.getMaxDamage();
        return Math.round(100f * (max - s.getDamageValue()) / max);
    }

    public static int lowestArmorPercent(Player p) {
        int low = -1;
        for (EquipmentSlot slot : ARMOR) {
            int d = durabilityPercent(p.getItemBySlot(slot));
            if (d >= 0 && (low < 0 || d < low)) low = d;
        }
        return low;
    }

    public static String dimensionName() {
        var level = Minecraft.getInstance().level;
        if (level == null) return "unknown";
        String s = level.dimension().toString();
        int i = s.lastIndexOf(' ');
        String id = s.substring(i + 1).replace("]", "");
        return id.replace("minecraft:", "");
    }

    public static String biomeName() {
        var mc = Minecraft.getInstance();
        if (mc.level == null || mc.player == null) return "unknown";
        try { return mc.level.getBiome(mc.player.blockPosition()).getRegisteredName().replace("minecraft:", ""); }
        catch (Throwable t) { return "unknown"; }
    }

    public static void tick(Player p) {
        MarvisConfig c = MarvisConfig.get();
        float hpPct = 100f * p.getHealth() / p.getMaxHealth();
        if (hpPct <= c.lowHealthPercent)
            AlertManager.fire("health", Level.CRITICAL, "LOW HEALTH!", "Get to cover or use a healing item!");
        if (p.getFoodData().getFoodLevel() <= c.lowHungerPoints)
            AlertManager.fire("hunger", Level.WARNING, "LOW FOOD", "You are running low on food.");
        int armor = lowestArmorPercent(p);
        if (armor >= 0 && armor <= c.lowDurabilityPercent)
            AlertManager.fire("armor", Level.WARNING, "ARMOR DAMAGED", "Your armor durability is getting low (" + armor + "%).");
        int held = durabilityPercent(p.getMainHandItem());
        if (held >= 0 && held <= c.lowDurabilityPercent)
            AlertManager.fire("held", Level.WARNING, "TOOL DAMAGED", p.getMainHandItem().getHoverName().getString() + " is nearly broken (" + held + "%).");
        if (p.isEyeInFluid(FluidTags.WATER) && p.getAirSupply() < p.getMaxAirSupply() / 3)
            AlertManager.fire("air", Level.CRITICAL, "LOW AIR", "You are running out of air!");
        if (p.isOnFire()) AlertManager.fire("fire", Level.CRITICAL, "ON FIRE", "You are on fire! Find water.");
    }

    public static String effects(Player p) {
        StringBuilder sb = new StringBuilder();
        for (MobEffectInstance e : p.getActiveEffects()) {
            if (sb.length() > 0) sb.append(", ");
            sb.append(e.getEffect().value().getDisplayName().getString()).append(' ').append(e.getDuration() / 20).append('s');
        }
        return sb.length() == 0 ? "none" : sb.toString();
    }

    public static String statusReport(Player p) {
        StringBuilder sb = new StringBuilder();
        sb.append("Health ").append(Math.round(p.getHealth())).append('/').append(Math.round(p.getMaxHealth()));
        sb.append(", food ").append(p.getFoodData().getFoodLevel()).append("/20");
        sb.append(", XP level ").append(p.experienceLevel);
        int armor = lowestArmorPercent(p);
        sb.append(", armor ").append(armor < 0 ? "none" : "lowest piece " + armor + "%");
        ItemStack h = p.getMainHandItem();
        sb.append(", holding ").append(h.isEmpty() ? "nothing" : h.getHoverName().getString());
        int hd = durabilityPercent(h);
        if (hd >= 0) sb.append(" (").append(hd).append("%)");
        sb.append(", hotbar slot ").append(p.getInventory().getSelectedSlot() + 1);
        sb.append(", effects: ").append(effects(p));
        return sb.toString();
    }
}
