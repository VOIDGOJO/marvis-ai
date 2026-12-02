package marvis.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import java.nio.file.Files;
import java.nio.file.Path;

public class MarvisConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path DIR = FabricLoader.getInstance().getConfigDir();
    private static final Path FILE = DIR.resolve("marvis.json");
    private static MarvisConfig instance = new MarvisConfig();

    // General
    public boolean hudVisible = true, silentMode = false, mute = false, voiceResponses = true;
    public String voiceMode = "PTT";                // PTT or TOGGLE
    public String personality = "calm, precise, slightly witty, like JARVIS";
    public String responseLength = "SHORT";         // SHORT, MEDIUM, LONG
    // AI provider / API
    public boolean onlineEnabled = true;
    public String providerType = "OPENAI_COMPAT";   // OPENAI_COMPAT or ANTHROPIC
    public String baseUrl = "https://api.openai.com/v1";
    public String model = "gpt-4o-mini";
    public String apiKey = "";
    public int timeoutSeconds = 30;
    // Voice
    public String sttBaseUrl = "https://api.openai.com/v1";
    public String sttModel = "whisper-1";
    public String sttApiKey = "";                   // blank = reuse apiKey
    public String sttLanguage = "en";
    public float ttsSpeed = 1.0f;
    public int ttsVolume = 80;
    public String ttsVoice = "";
    // HUD
    public boolean compactHud = false, showCoordinates = true, showRadar = true;
    public float hudScale = 0.8f;
    public int hudOpacity = 170;
    public String alertPosition = "TOP";            // TOP or CENTER
    // Scanner / ESP
    public boolean scannerEnabled = true;
    public int scanRange = 24, scanBudgetPerTick = 3000, scanIntervalSeconds = 6;
    public boolean espEnabled = true, espPlayers = true, espMobs = true, espResources = true;
    public boolean espThroughWalls = true;          // single-player only
    public int espMaxDistance = 64;
    public boolean espDiamond = true, espIron = true, espGold = true, espCoal = false, espCopper = false,
        espRedstone = true, espLapis = true, espEmerald = true, espDebris = true, espLandmarks = true;
    // Entities
    public boolean entityMonitoring = true;
    public int hostileAlertRadius = 12;
    // Inventory
    public int lowDurabilityPercent = 15;
    public boolean inventorySuggestions = true;
    // Alerts
    public int lowHealthPercent = 35, lowHungerPoints = 6, alertCooldownSeconds = 15, alertDurationSeconds = 5;
    public boolean alertVisual = true, alertSound = true, proactiveHealingPrompt = true;
    // Privacy
    public boolean sendInventoryToAi = false, sendPositionToAi = false, hideCoordsFromAi = true;
    // Multiplayer
    public boolean espOnServers = false;            // needs line of sight when enabled

    public static MarvisConfig get() { return instance; }

    public static void load() {
        try {
            if (Files.exists(FILE)) {
                MarvisConfig c = GSON.fromJson(Files.readString(FILE), MarvisConfig.class);
                if (c != null) instance = c;
            }
        } catch (Exception e) { System.err.println("[MARVIS] Config unreadable, using defaults."); }
        instance.validate();
        save();
    }

    public void validate() {
        hudScale = clamp(hudScale, 0.5f, 2f);
        hudOpacity = clamp(hudOpacity, 0, 255);
        scanRange = clamp(scanRange, 8, 48);
        scanBudgetPerTick = clamp(scanBudgetPerTick, 500, 20000);
        scanIntervalSeconds = clamp(scanIntervalSeconds, 2, 120);
        espMaxDistance = clamp(espMaxDistance, 16, 128);
        hostileAlertRadius = clamp(hostileAlertRadius, 4, 48);
        lowDurabilityPercent = clamp(lowDurabilityPercent, 1, 100);
        lowHealthPercent = clamp(lowHealthPercent, 1, 100);
        lowHungerPoints = clamp(lowHungerPoints, 0, 20);
        alertCooldownSeconds = clamp(alertCooldownSeconds, 1, 300);
        alertDurationSeconds = clamp(alertDurationSeconds, 1, 30);
        ttsSpeed = clamp(ttsSpeed, 0.5f, 2f);
        ttsVolume = clamp(ttsVolume, 0, 100);
        timeoutSeconds = clamp(timeoutSeconds, 5, 120);
        if (!voiceMode.equals("PTT") && !voiceMode.equals("TOGGLE")) voiceMode = "PTT";
        if (!providerType.equals("ANTHROPIC")) providerType = "OPENAI_COMPAT";
        if (!alertPosition.equals("CENTER")) alertPosition = "TOP";
        if (!responseLength.equals("MEDIUM") && !responseLength.equals("LONG")) responseLength = "SHORT";
        if (baseUrl == null) baseUrl = "";
        if (apiKey == null) apiKey = "";
        if (sttApiKey == null) sttApiKey = "";
    }
    private static int clamp(int v, int a, int b) { return Math.max(a, Math.min(b, v)); }
    private static float clamp(float v, float a, float b) { return Math.max(a, Math.min(b, v)); }

    public static void save() {
        try { Files.createDirectories(DIR); Files.writeString(FILE, GSON.toJson(instance)); }
        catch (Exception e) { System.err.println("[MARVIS] Could not save config."); }
    }
    public static void reset() { instance = new MarvisConfig(); save(); }

    /** Export without any API keys. */
    public static String export() {
        try {
            MarvisConfig copy = GSON.fromJson(GSON.toJson(instance), MarvisConfig.class);
            copy.apiKey = ""; copy.sttApiKey = "";
            Path p = DIR.resolve("marvis-export.json");
            Files.writeString(p, GSON.toJson(copy));
            return p.toString();
        } catch (Exception e) { return null; }
    }
    /** Import keeps current API keys. */
    public static boolean importFile() {
        try {
            Path p = DIR.resolve("marvis-export.json");
            MarvisConfig c = GSON.fromJson(Files.readString(p), MarvisConfig.class);
            if (c == null) return false;
            c.apiKey = instance.apiKey; c.sttApiKey = instance.sttApiKey;
            c.validate(); instance = c; save(); return true;
        } catch (Exception e) { return false; }
    }
}
