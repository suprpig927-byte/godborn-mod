package com.godborn.client;

import com.godborn.God;
import com.godborn.Godborn;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;

/** Shared drawing helpers for the menus. */
final class Draw {
    private Draw() {}

    static final int GOLD = 0xFFF2A95E, WHITE = 0xFFFFFFFF, GRAY = 0xFFC8B4A4, DIM = 0xFF8C7468, GREEN = 0xFF8BE08B, RED = 0xFFF08080;

    /** A dark panel with a gold frame, colored like painted pottery. */
    static void panel(GuiGraphicsExtractor g, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, 0xF0221818);
        g.outline(x, y, w, h, 0xFFD47034);
        g.outline(x + 2, y + 2, w - 4, h - 4, 0x80D47034);
    }

    static void sigil(GuiGraphicsExtractor g, God god, int x, int y, int size) { icon(g, god.id(), x, y, size); }

    static void icon(GuiGraphicsExtractor g, String name, int x, int y, int size) {
        g.blit(Godborn.id("textures/gui/" + name + ".png"), x, y, x + size, y + size, 0f, 1f, 0f, 1f);
    }

    static int wrapped(GuiGraphicsExtractor g, Font font, String text, int x, int y, int width, int color) {
        for (FormattedCharSequence line : font.split(Component.literal(text), width)) {
            g.text(font, line, x, y, color, false);
            y += 10;
        }
        return y;
    }

    static boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= x && my >= y && mx < x + w && my < y + h; }

    static void button(GuiGraphicsExtractor g, Font font, String label, int x, int y, int w, int h, boolean enabled, int mx, int my) {
        boolean over = enabled && in(mx, my, x, y, w, h);
        g.fill(x, y, x + w, y + h, !enabled ? 0xFF2C2120 : over ? 0xFF8A4A24 : 0xFF4A2C1E);
        g.outline(x, y, w, h, !enabled ? 0xFF4A3834 : over ? GOLD : 0xFFD47034);
        g.centeredText(font, label, x + w / 2, y + (h - 8) / 2, !enabled ? DIM : over ? WHITE : GOLD);
    }
}
