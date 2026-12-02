package marvis;

import com.mojang.blaze3d.platform.InputConstants;
import marvis.alerts.AlertManager;
import marvis.alerts.AlertManager.Level;
import marvis.config.MarvisConfig;
import marvis.core.Marvis;
import marvis.entity.CombatTracker;
import marvis.entity.EntityMonitor;
import marvis.gui.ChatScreen;
import marvis.gui.SettingsScreen;
import marvis.hud.MarvisHud;
import marvis.inventory.InventoryAnalyzer;
import marvis.player.PlayerMonitor;
import marvis.scanner.world.WorldScanner;
import marvis.voice.VoiceController;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.rendering.v1.hud.VanillaHudElements;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import org.lwjgl.glfw.GLFW;

public class MarvisClient implements ClientModInitializer {
    public static final String ID = "marvis";
    private static KeyMapping hudKey, pttKey, voiceKey, silentKey, settingsKey, statusKey, chatKey, invKey, scanKey, yesKey, noKey;
    private static boolean pttHeld = false;
    private static int healTicks = 0, healSlotRestore = -1;
    private static long lastHealPrompt = -10000;

    private static KeyMapping key(String name, int code, KeyMapping.Category cat) {
        return KeyBindingHelper.registerKeyBinding(new KeyMapping("key.marvis." + name, InputConstants.Type.KEYSYM, code, cat));
    }

    @Override public void onInitializeClient() {
        MarvisConfig.load();
        KeyMapping.Category cat = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(ID, "main"));
        hudKey = key("toggle_hud", GLFW.GLFW_KEY_J, cat);
        pttKey = key("push_to_talk", GLFW.GLFW_KEY_V, cat);
        voiceKey = key("voice_conversation", GLFW.GLFW_KEY_K, cat);
        silentKey = key("silent", GLFW.GLFW_KEY_M, cat);
        settingsKey = key("settings", GLFW.GLFW_KEY_U, cat);
        statusKey = key("status", GLFW.GLFW_KEY_H, cat);
        chatKey = key("chat", GLFW.GLFW_KEY_B, cat);
        invKey = key("inventory", GLFW.GLFW_KEY_I, cat);
        scanKey = key("scan", GLFW.GLFW_KEY_G, cat);
        yesKey = key("yes", GLFW.GLFW_KEY_Y, cat);
        noKey = key("no", GLFW.GLFW_KEY_N, cat);

        HudElementRegistry.attachElementAfter(VanillaHudElements.CHAT, Identifier.fromNamespaceAndPath(ID, "hud"), MarvisHud::render);
        ClientTickEvents.END_CLIENT_TICK.register(MarvisClient::tick);
        ClientPlayConnectionEvents.DISCONNECT.register((h, mc) -> mc.execute(MarvisClient::resetAll));
    }

    private static void resetAll() {
        EntityMonitor.reset(); CombatTracker.reset(); WorldScanner.reset(); AlertManager.clear();
        VoiceController.shutdown(); Marvis.reset(); healTicks = 0;
    }

    private static void tick(Minecraft mc) {
        var p = mc.player;
        if (p == null || mc.level == null) return;
        Marvis.tick++;
        MarvisConfig c = MarvisConfig.get();

        // keys that work in-game only
        if (mc.screen == null) {
            while (hudKey.consumeClick()) { c.hudVisible = !c.hudVisible; MarvisConfig.save(); }
            while (silentKey.consumeClick()) {
                c.silentMode = !c.silentMode; MarvisConfig.save();
                AlertManager.fire("silent-" + Marvis.tick, Level.INFO, "SILENT MODE", c.silentMode ? "Silent mode on." : "Silent mode off.");
            }
            while (settingsKey.consumeClick()) mc.setScreen(new SettingsScreen(null));
            while (chatKey.consumeClick()) mc.setScreen(new ChatScreen());
            while (statusKey.consumeClick()) Marvis.reply(PlayerMonitor.statusReport(p) + ". Nearby: " + EntityMonitor.summary() + ". " + WorldScanner.summary);
            while (invKey.consumeClick()) Marvis.reply(String.join(" ", InventoryAnalyzer.analyse(p)));
            while (scanKey.consumeClick()) { WorldScanner.requestScan(true); Marvis.reply("Scanning. " + EntityMonitor.summary() + ". " + WorldScanner.summary); }
            while (voiceKey.consumeClick()) VoiceController.toggle();
            while (yesKey.consumeClick()) if (Marvis.prompt != null) { Runnable r = Marvis.prompt.yes(); Marvis.prompt = null; r.run(); }
            while (noKey.consumeClick()) if (Marvis.prompt != null) { Marvis.prompt = null; Marvis.reply("Understood. Staying on standby."); }
            boolean down = pttKey.isDown();
            if (down && !pttHeld) VoiceController.start();
            if (!down && pttHeld && VoiceController.recording()) VoiceController.stop();
            pttHeld = down;
        }
        if (Marvis.prompt != null && Marvis.tick > Marvis.prompt.expiresTick()) Marvis.prompt = null;

        AlertManager.tickNoop();
        CombatTracker.tick(p);
        WorldScanner.tick(mc, p);

        // approved healing: switch to healing item and hold "use" briefly
        if (healTicks > 0) {
            mc.options.keyUse.setDown(true);
            if (--healTicks == 0) { mc.options.keyUse.setDown(false); }
        }

        if (Marvis.tick % 10 == 0) {
            PlayerMonitor.tick(p);
            EntityMonitor.tick(p);
            WorldScanner.hazards(mc, p);
            offerHealing(p, c);
        }
        if (Marvis.tick % 20 == 0) MarvisHud.updateSuggestions(p);
    }

    private static void offerHealing(net.minecraft.world.entity.player.Player p, MarvisConfig c) {
        if (!c.proactiveHealingPrompt || Marvis.prompt != null) return;
        if (p.getHealth() / p.getMaxHealth() * 100f > c.lowHealthPercent) return;
        if (Marvis.tick - lastHealPrompt < 600) return;
        int slot = InventoryAnalyzer.healingSlot(p);
        if (slot < 0) return;
        lastHealPrompt = Marvis.tick;
        String item = p.getInventory().getItem(slot).getHoverName().getString();
        Marvis.prompt("Your health is low! Should I use " + item + " for you?", () -> {
            var mc = Minecraft.getInstance();
            if (mc.player == null) return;
            mc.player.getInventory().setSelectedSlot(slot);
            healTicks = 40;
        });
    }
}
