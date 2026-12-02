package marvis.util;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

public class Draw {
    public static final int CYAN = 0xFF00E5FF, BLUE = 0xFF4FC3F7, WHITE = 0xFFFFFFFF, RED = 0xFFFF3B3B,
        ORANGE = 0xFFFFB74D, GREEN = 0xFF4CFF6A, PURPLE = 0xFFB052FF, GREY = 0xFF9FB3C8;

    public static void rect(GuiGraphics g, int x, int y, int w, int h, int c) { g.fill(x, y, x + w, y + h, c); }

    public static void outline(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x, y, x + w, y + 1, c); g.fill(x, y + h - 1, x + w, y + h, c);
        g.fill(x, y, x + 1, y + h, c); g.fill(x + w - 1, y, x + w, y + h, c);
    }

    public static void panel(GuiGraphics g, int x, int y, int w, int h, int opacity, int accent) {
        g.fill(x, y, x + w, y + h, (opacity << 24) | 0x020C1A);
        int dim = (accent & 0x00FFFFFF) | 0x88000000;
        outline(g, x, y, w, h, dim);
        int L = 8;
        g.fill(x, y, x + L, y + 1, accent); g.fill(x, y, x + 1, y + L, accent);
        g.fill(x + w - L, y + h - 1, x + w, y + h, accent); g.fill(x + w - 1, y + h - L, x + w, y + h, accent);
    }

    public static void text(GuiGraphics g, String s, int x, int y, int c) {
        g.drawString(Minecraft.getInstance().font, s, x, y, c, false);
    }
    public static void textCentered(GuiGraphics g, String s, int cx, int y, int c) {
        text(g, s, cx - Minecraft.getInstance().font.width(s) / 2, y, c);
    }
    public static void big(GuiGraphics g, String s, int x, int y, float scale, int c) {
        g.pose().pushMatrix(); g.pose().translate(x, y); g.pose().scale(scale, scale);
        text(g, s, 0, 0, c); g.pose().popMatrix();
    }
    public static int width(String s) { return Minecraft.getInstance().font.width(s); }

    public static void circle(GuiGraphics g, int cx, int cy, int r, int c) {
        for (int d = 0; d < 360; d += 3) {
            int px = cx + (int) Math.round(r * Math.cos(Math.toRadians(d)));
            int py = cy + (int) Math.round(r * Math.sin(Math.toRadians(d)));
            g.fill(px, py, px + 1, py + 1, c);
        }
    }
    public static void bar(GuiGraphics g, int x, int y, int w, int h, float frac, int c) {
        g.fill(x, y, x + w, y + h, 0xAA0A1A2A);
        g.fill(x, y, x + (int) (w * Math.max(0, Math.min(1, frac))), y + h, c);
    }
}
