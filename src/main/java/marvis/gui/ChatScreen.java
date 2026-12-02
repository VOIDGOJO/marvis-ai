package marvis.gui;

import marvis.ai.Msg;
import marvis.core.Marvis;
import marvis.voice.VoiceController;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import java.util.ArrayList;
import java.util.List;

/** Full-screen MARVIS conversation. */
public class ChatScreen extends Screen {
    private EditBox input;
    public ChatScreen() { super(Component.literal("MARVIS")); }

    @Override protected void init() {
        input = new EditBox(font, 10, height - 28, width - 250, 18, Component.literal("Ask MARVIS"));
        input.setMaxLength(300); input.setHint(Component.literal("Ask MARVIS anything..."));
        addRenderableWidget(input); setInitialFocus(input);
        addRenderableWidget(Button.builder(Component.literal("Send"), b -> send()).bounds(width - 234, height - 28, 50, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Mic"), b -> VoiceController.toggle()).bounds(width - 180, height - 28, 40, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Clear"), b -> Marvis.memory.clear()).bounds(width - 136, height - 28, 44, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Settings"), b -> Minecraft.getInstance().setScreen(new SettingsScreen(this))).bounds(width - 88, height - 28, 78, 18).build());
    }

    private void send() {
        String t = input.getValue().trim();
        if (t.isEmpty()) return;
        input.setValue(""); Marvis.ask(t);
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        g.fill(0, 0, width, height, 0xE0020A14);
        g.fill(0, 0, width, 18, 0xFF04223A);
        g.drawString(font, "MARVIS  |  Conversation" + (Marvis.listening ? "  [listening]" : Marvis.thinking ? "  [thinking]" : ""), 8, 5, 0xFF00E5FF, false);
        List<Object[]> lines = new ArrayList<>();
        for (Msg m : Marvis.memory.all()) {
            boolean me = m.role().equals("user");
            for (FormattedCharSequence l : font.split(Component.literal((me ? "You: " : "MARVIS: ") + m.content()), width - 24))
                lines.add(new Object[]{l, me ? 0xFF9FB3C8 : 0xFFFFFFFF});
        }
        int y = height - 40;
        for (int i = lines.size() - 1; i >= 0 && y > 24; i--) {
            g.drawString(font, (FormattedCharSequence) lines.get(i)[0], 12, y, (Integer) lines.get(i)[1], false);
            y -= 11;
        }
        super.render(g, mx, my, pt);
    }
    @Override public boolean isPauseScreen() { return false; }
}
