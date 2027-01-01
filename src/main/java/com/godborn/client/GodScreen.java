package com.godborn.client;

import com.godborn.Ability;
import com.godborn.God;
import com.godborn.GodData;
import com.godborn.Net;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Choose your godly parent, or leave it to the Fates. */
public class GodScreen extends Screen {
    private static final int W = 464, H = 254, CARD = 60, TALL = 45, GAP = 4, RIGHT = 278;
    private static final String FATE = "random";

    private String picked = "";

    public GodScreen() { super(Component.literal("Choose your godly parent")); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int cardX(int i) { return left() + 12 + (i % 4) * (CARD + GAP); }
    private int cardY(int i) { return top() + 28 + (i / 4) * (TALL + GAP); }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void tick() {
        super.tick();
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null && !GodData.of(mc.player).god().isEmpty()) onClose();      // the server said yes
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        int mx = g.mouseX(), my = g.mouseY(), x = left(), y = top();
        Draw.panel(g, x, y, W, H);
        g.centeredText(font, "WHO IS YOUR GODLY PARENT?", width / 2, y + 11, Draw.GOLD);

        String shown = picked;
        for (int i = 0; i < God.values().length; i++) {
            God god = God.values()[i];
            int cx = cardX(i), cy = cardY(i);
            boolean over = Draw.in(mx, my, cx, cy, CARD, TALL), chosen = picked.equals(god.id());
            if (over) shown = god.id();
            g.fill(cx, cy, cx + CARD, cy + TALL, over || chosen ? 0xFF452C22 : 0xFF2E2020);
            g.outline(cx, cy, CARD, CARD + 12, chosen ? god.color : over ? 0xFFB9BECC : 0xFF3A3D4A);
            Draw.sigil(g, god, cx + 14, cy + 2, 32);
            g.centeredText(font, god.title, cx + CARD / 2, cy + TALL - 10, god.color);
        }
        // the last two spaces belong to the Fates
        int fx = cardX(God.values().length), fy = cardY(God.values().length), fw = x + 12 + 4 * CARD + 3 * GAP - fx, doneY = y + H - 38;
        if (Draw.in(mx, my, fx, fy, fw, TALL)) shown = FATE;
        Draw.button(g, font, picked.equals(FATE) ? "> The Fates <" : "Let Fate decide", fx, fy, fw, TALL, true, mx, my);

        int rx = x + RIGHT, rw = W - RIGHT - 12, ry = y + 30;
        g.fill(rx - 8, y + 28, rx - 7, y + H - 16, 0x80D47034);
        God god = God.byId(shown).orElse(null);
        if (god != null) {
            g.text(font, god.title, rx, ry, god.color);
            g.text(font, god.epithet, rx, ry + 10, Draw.GRAY);
            ry = Draw.wrapped(g, font, "+ " + god.blessing, rx, ry + 23, rw, Draw.GREEN);
            ry = Draw.wrapped(g, font, "- " + god.weakness, rx, ry + 3, rw, Draw.RED);
            for (int i = 0; i < 2; i++) {
                Ability a = god.abilities.get(i);
                g.text(font, a.title + (i == 1 ? " (level " + Ability.SECOND_LEVEL + ")" : ""), rx, ry + 6, Draw.WHITE);
                ry = Draw.wrapped(g, font, a.description, rx, ry + 17, rw, Draw.GRAY);
            }
        } else if (shown.equals(FATE)) {
            g.text(font, "The Fates", rx, ry, Draw.GOLD);
            Draw.wrapped(g, font, "Any god could claim you. You won't know who until it's done.", rx, ry + 15, rw, Draw.GRAY);
        } else {
            Draw.wrapped(g, font, "One of your parents is a god. Hover over a symbol to learn about them, then click to choose.", rx, ry, rw, Draw.GRAY);
        }
        g.text(font, "This choice is permanent.", x + 12, y + H - 24, Draw.DIM, false);
        Draw.button(g, font, "This is my destiny", rx, doneY, rw, 26, !picked.isEmpty(), mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = 0; i < God.values().length; i++) {
            if (Draw.in(mx, my, cardX(i), cardY(i), CARD, TALL)) picked = God.values()[i].id();
        }
        int fx = cardX(God.values().length), fy = cardY(God.values().length);
        if (Draw.in(mx, my, fx, fy, left() + 12 + 4 * CARD + 3 * GAP - fx, TALL)) picked = FATE;
        if (!picked.isEmpty() && Draw.in(mx, my, left() + RIGHT, top() + H - 38, W - RIGHT - 12, 26)) {
            ClientPacketDistributor.sendToServer(new Net.MenuAction(Net.MenuAction.CHOOSE, picked));
        }
        return true;
    }
}
