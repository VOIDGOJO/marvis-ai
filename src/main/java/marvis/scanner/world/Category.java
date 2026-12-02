package marvis.scanner.world;

public enum Category {
    DIAMOND(0xFF3CF0FF, "Diamond"), IRON(0xFFE0B090, "Iron"), GOLD(0xFFFFD700, "Gold"), COAL(0xFF707070, "Coal"),
    COPPER(0xFFE07B4C, "Copper"), REDSTONE(0xFFFF2020, "Redstone"), LAPIS(0xFF3060FF, "Lapis"),
    EMERALD(0xFF30FF60, "Emerald"), DEBRIS(0xFF8B5A3C, "Ancient Debris"), LANDMARK(0xFFB052FF, "Landmark"),
    LAVA(0xFFFF6A00, "Lava");
    public final int color; public final String label;
    Category(int c, String l) { color = c; label = l; }
}
