package marvis.gui;

import marvis.config.MarvisConfig;
import marvis.core.Marvis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.IntSupplier;
import java.util.function.Supplier;

public class SettingsScreen extends Screen {
    private static final String[] CATS = {"General", "AI Provider", "API", "Voice", "HUD", "Scanner / ESP", "Entities",
        "Inventory", "Alerts", "Key Bindings", "Privacy", "Multiplayer"};
    private final Screen parent;
    private static int cat = 0;
    private int col = 0, rowY;
    private final List<int[]> labelPos = new ArrayList<>();
    private final List<String> labelText = new ArrayList<>();
    private String status = "";

    public SettingsScreen(Screen parent) { super(Component.literal("MARVIS Settings")); this.parent = parent; }

    @Override protected void init() {
        labelPos.clear(); labelText.clear();
        for (int i = 0; i < CATS.length; i++) {
            final int idx = i;
            Button b = Button.builder(Component.literal((i == cat ? "> " : "") + CATS[i]), bt -> { cat = idx; rebuildWidgets(); })
                .bounds(8, 22 + i * 20, 104, 18).build();
            addRenderableWidget(b);
        }
        rowY = 22; col = 0;
        MarvisConfig c = MarvisConfig.get();
        switch (cat) {
            case 0 -> {
                toggle("Silent mode", () -> c.silentMode, v -> c.silentMode = v);
                toggle("Mute microphone", () -> c.mute, v -> c.mute = v);
                toggle("Voice responses", () -> c.voiceResponses, v -> c.voiceResponses = v);
                cycleStr("Voice mode", () -> c.voiceMode, () -> c.voiceMode = c.voiceMode.equals("PTT") ? "TOGGLE" : "PTT");
                cycleStr("Response length", () -> c.responseLength, () -> c.responseLength = switch (c.responseLength) { case "SHORT" -> "MEDIUM"; case "MEDIUM" -> "LONG"; default -> "SHORT"; });
                text("Personality", () -> c.personality, v -> c.personality = v, false, 300);
                button("Clear conversation", () -> { Marvis.memory.clear(); status = "Conversation cleared."; });
            }
            case 1 -> {
                toggle("Online AI", () -> c.onlineEnabled, v -> c.onlineEnabled = v);
                cycleStr("Provider", () -> c.providerType, () -> c.providerType = c.providerType.equals("ANTHROPIC") ? "OPENAI_COMPAT" : "ANTHROPIC");
                text("Base URL (OpenAI-compatible)", () -> c.baseUrl, v -> c.baseUrl = v, false, 300);
                text("Model", () -> c.model, v -> c.model = v, false, 300);
                intCycle("Timeout (s)", () -> c.timeoutSeconds, v -> c.timeoutSeconds = v, 10, 20, 30, 60);
            }
            case 2 -> {
                text("AI API key (stored locally, never logged)", () -> c.apiKey, v -> c.apiKey = v.trim(), true, 300);
                text("Speech-to-text API key (blank = same key)", () -> c.sttApiKey, v -> c.sttApiKey = v.trim(), true, 300);
                text("Speech-to-text URL", () -> c.sttBaseUrl, v -> c.sttBaseUrl = v, false, 300);
            }
            case 3 -> {
                text("Speech model", () -> c.sttModel, v -> c.sttModel = v, false, 300);
                text("Speech language (e.g. en, hi, es)", () -> c.sttLanguage, v -> c.sttLanguage = v.trim(), false, 300);
                text("TTS voice (optional, installed voice name)", () -> c.ttsVoice, v -> c.ttsVoice = v, false, 300);
                intCycle("TTS volume", () -> c.ttsVolume, v -> c.ttsVolume = v, 25, 50, 80, 100);
                intCycle("TTS speed %", () -> Math.round(c.ttsSpeed * 100), v -> c.ttsSpeed = v / 100f, 75, 100, 125, 150, 200);
            }
            case 4 -> {
                toggle("HUD visible", () -> c.hudVisible, v -> c.hudVisible = v);
                toggle("Compact mode", () -> c.compactHud, v -> c.compactHud = v);
                toggle("Radar", () -> c.showRadar, v -> c.showRadar = v);
                toggle("Coordinates", () -> c.showCoordinates, v -> c.showCoordinates = v);
                intCycle("HUD scale %", () -> Math.round(c.hudScale * 100), v -> c.hudScale = v / 100f, 50, 65, 80, 100, 125, 150, 200);
                intCycle("Opacity", () -> c.hudOpacity, v -> c.hudOpacity = v, 60, 100, 140, 170, 210, 255);
                cycleStr("Alert position", () -> c.alertPosition, () -> c.alertPosition = c.alertPosition.equals("TOP") ? "CENTER" : "TOP");
            }
            case 5 -> {
                toggle("Scanner", () -> c.scannerEnabled, v -> c.scannerEnabled = v);
                intCycle("Scan range", () -> c.scanRange, v -> c.scanRange = v, 12, 16, 24, 32, 40, 48);
                intCycle("Scan interval (s)", () -> c.scanIntervalSeconds, v -> c.scanIntervalSeconds = v, 2, 4, 6, 10, 30);
                intCycle("Scan speed", () -> c.scanBudgetPerTick, v -> c.scanBudgetPerTick = v, 1000, 3000, 6000, 12000);
                toggle("ESP enabled", () -> c.espEnabled, v -> c.espEnabled = v);
                toggle("ESP players", () -> c.espPlayers, v -> c.espPlayers = v);
                toggle("ESP mobs", () -> c.espMobs, v -> c.espMobs = v);
                toggle("ESP resources", () -> c.espResources, v -> c.espResources = v);
                toggle("Through walls (single-player)", () -> c.espThroughWalls, v -> c.espThroughWalls = v);
                intCycle("ESP distance", () -> c.espMaxDistance, v -> c.espMaxDistance = v, 24, 32, 48, 64, 96, 128);
                toggle("Diamond", () -> c.espDiamond, v -> c.espDiamond = v);
                toggle("Iron", () -> c.espIron, v -> c.espIron = v);
                toggle("Gold", () -> c.espGold, v -> c.espGold = v);
                toggle("Coal", () -> c.espCoal, v -> c.espCoal = v);
                toggle("Copper", () -> c.espCopper, v -> c.espCopper = v);
                toggle("Redstone", () -> c.espRedstone, v -> c.espRedstone = v);
                toggle("Lapis", () -> c.espLapis, v -> c.espLapis = v);
                toggle("Emerald", () -> c.espEmerald, v -> c.espEmerald = v);
                toggle("Ancient debris", () -> c.espDebris, v -> c.espDebris = v);
                toggle("Landmarks (portals, spawners...)", () -> c.espLandmarks, v -> c.espLandmarks = v);
            }
            case 6 -> {
                toggle("Entity monitoring alerts", () -> c.entityMonitoring, v -> c.entityMonitoring = v);
                intCycle("Hostile alert radius", () -> c.hostileAlertRadius, v -> c.hostileAlertRadius = v, 6, 8, 12, 16, 24);
            }
            case 7 -> {
                toggle("Inventory suggestions", () -> c.inventorySuggestions, v -> c.inventorySuggestions = v);
                intCycle("Low durability %", () -> c.lowDurabilityPercent, v -> c.lowDurabilityPercent = v, 5, 10, 15, 25, 35);
            }
            case 8 -> {
                toggle("Visual alerts", () -> c.alertVisual, v -> c.alertVisual = v);
                toggle("Alert sounds", () -> c.alertSound, v -> c.alertSound = v);
                toggle("Offer healing prompt", () -> c.proactiveHealingPrompt, v -> c.proactiveHealingPrompt = v);
                intCycle("Low health %", () -> c.lowHealthPercent, v -> c.lowHealthPercent = v, 20, 30, 35, 50);
                intCycle("Low food (points)", () -> c.lowHungerPoints, v -> c.lowHungerPoints = v, 4, 6, 8, 10);
                intCycle("Cooldown (s)", () -> c.alertCooldownSeconds, v -> c.alertCooldownSeconds = v, 5, 10, 15, 30, 60);
                intCycle("Duration (s)", () -> c.alertDurationSeconds, v -> c.alertDurationSeconds = v, 3, 5, 8, 12);
            }
            case 9 -> labelPos.add(new int[]{122, 30});
            case 10 -> {
                toggle("Send inventory with every question", () -> c.sendInventoryToAi, v -> c.sendInventoryToAi = v);
                toggle("Send position to AI", () -> c.sendPositionToAi, v -> c.sendPositionToAi = v);
                toggle("Hide coordinates from AI", () -> c.hideCoordsFromAi, v -> c.hideCoordsFromAi = v);
            }
            case 11 -> toggle("ESP on multiplayer servers (line of sight only)", () -> c.espOnServers, v -> c.espOnServers = v);
            default -> {}
        }
        int by = height - 24;
        addRenderableWidget(Button.builder(Component.literal("Done"), b -> onClose()).bounds(width - 108, by, 100, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Reset all"), b -> { MarvisConfig.reset(); rebuildWidgets(); status = "Reset to defaults."; }).bounds(width - 214, by, 100, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Export"), b -> { String p = MarvisConfig.export(); status = p == null ? "Export failed." : "Exported (no keys): " + p; }).bounds(122, by, 80, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Import"), b -> { status = MarvisConfig.importFile() ? "Imported." : "Import failed."; rebuildWidgets(); }).bounds(206, by, 80, 18).build());
    }

    private int nextX(boolean full) {
        if (full) { if (col == 1) { col = 0; rowY += 22; } return 122; }
        return 122 + col * 160;
    }
    private void advance(boolean full) { if (full) { rowY += 34; col = 0; } else { col++; if (col == 2) { col = 0; rowY += 22; } } }

    private void toggle(String label, BooleanSupplier get, Consumer<Boolean> set) {
        int x = nextX(false);
        Button b = Button.builder(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")), null).bounds(x, rowY, 154, 18).build();
        final Button[] ref = {null};
        ref[0] = Button.builder(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")), bt -> {
            set.accept(!get.getAsBoolean()); bt.setMessage(Component.literal(label + ": " + (get.getAsBoolean() ? "ON" : "OFF")));
        }).bounds(x, rowY, 154, 18).build();
        addRenderableWidget(ref[0]); advance(false);
    }
    private void cycleStr(String label, Supplier<String> get, Runnable next) {
        int x = nextX(false);
        addRenderableWidget(Button.builder(Component.literal(label + ": " + get.get()), bt -> { next.run(); bt.setMessage(Component.literal(label + ": " + get.get())); })
            .bounds(x, rowY, 154, 18).build()); advance(false);
    }
    private void intCycle(String label, IntSupplier get, IntConsumer set, int... vals) {
        int x = nextX(false);
        addRenderableWidget(Button.builder(Component.literal(label + ": " + get.getAsInt()), bt -> {
            int cur = get.getAsInt(), nv = vals[0];
            for (int i = 0; i < vals.length; i++) if (vals[i] == cur) { nv = vals[(i + 1) % vals.length]; break; }
            set.accept(nv); MarvisConfig.get().validate(); bt.setMessage(Component.literal(label + ": " + get.getAsInt()));
        }).bounds(x, rowY, 154, 18).build()); advance(false);
    }
    private void button(String label, Runnable r) {
        int x = nextX(false);
        addRenderableWidget(Button.builder(Component.literal(label), bt -> r.run()).bounds(x, rowY, 154, 18).build()); advance(false);
    }
    private void text(String label, Supplier<String> get, Consumer<String> set, boolean secret, int w) {
        int x = nextX(true);
        EditBox eb = new EditBox(font, x, rowY + 12, w, 16, Component.literal(label));
        eb.setMaxLength(300); eb.setValue(get.get());
        if (secret) eb.setFormatter((s, i) -> FormattedCharSequence.forward("*".repeat(s.length()), Style.EMPTY));
        eb.setResponder(set);
        addRenderableWidget(eb);
        labelPos.add(new int[]{x, rowY}); labelText.add(label);
        advance(true);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xE0020A14);
        g.fill(0, 0, width, 18, 0xFF04223A);
        g.drawString(font, "MARVIS  |  Settings", 8, 5, 0xFF00E5FF, false);
        for (int i = 0; i < labelText.size(); i++) g.drawString(font, labelText.get(i), labelPos.get(i)[0], labelPos.get(i)[1], 0xFF9FB3C8, false);
        if (cat == 9) {
            g.drawString(font, "Rebind every MARVIS key in:", 122, 30, 0xFFFFFFFF, false);
            g.drawString(font, "Options > Controls > Key Binds > MARVIS", 122, 44, 0xFF00E5FF, false);
            g.drawString(font, "Defaults: J HUD, V push-to-talk, K voice chat, M silent,", 122, 64, 0xFF9FB3C8, false);
            g.drawString(font, "U settings, H status, B text chat, I inventory, G scan, Y/N answer.", 122, 76, 0xFF9FB3C8, false);
        }
        g.drawString(font, status, 122, height - 40, 0xFF4CFF6A, false);
        super.render(g, mx, my, pt);
    }

    @Override public void onClose() { MarvisConfig.get().validate(); MarvisConfig.save(); Minecraft.getInstance().setScreen(parent); }
    @Override public boolean isPauseScreen() { return false; }
}
