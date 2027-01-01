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
    private static final int W = 400, H = 226, CARD = 58, GAP = 5;
    private static final String FATE = "random";

    private String picked = "";

    public GodScreen() { super(Component.literal("Choose your godly parent")); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int cardX(int i) { return left() + 12 + (i % 3) * (CARD + GAP); }
    private int cardY(int i) { return top() + 28 + (i / 3) * (CARD + 12 + GAP); }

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
            boolean over = Draw.in(mx, my, cx, cy, CARD, CARD + 12), chosen = picked.equals(god.id());
            if (over) shown = god.id();
            g.fill(cx, cy, cx + CARD, cy + CARD + 12, over || chosen ? 0xFF452C22 : 0xFF2E2020);
            g.outline(cx, cy, CARD, CARD + 12, chosen ? god.color : over ? 0xFFB9BECC : 0xFF3A3D4A);
            Draw.sigil(g, god, cx + 9, cy + 6, 40);
            g.centeredText(font, god.title, cx + CARD / 2, cy + CARD - 1, god.color);
        }
        int fateY = y + H - 42;
        if (Draw.in(mx, my, x + 12, fateY, 184, 26)) shown = FATE;
        Draw.button(g, font, picked.equals(FATE) ? "> Let the Fates decide <" : "Let the Fates decide", x + 12, fateY, 184, 26, true, mx, my);

        int rx = x + 212, rw = W - 224, ry = y + 30;
        g.fill(rx - 8, y + 28, rx - 7, y + H - 16, 0x80D47034);
        God god = God.byId(shown).orElse(null);
        if (god != null) {
            g.text(font, god.title + ", " + god.epithet, rx, ry, god.color);
            ry = Draw.wrapped(g, font, "+ " + god.blessing, rx, ry + 15, rw, Draw.GREEN);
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
        if (!picked.isEmpty()) g.text(font, "This choice is permanent.", rx, y + H - 54, Draw.DIM, false);
        Draw.button(g, font, "This is my destiny", rx, fateY, rw, 26, !picked.isEmpty(), mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        for (int i = 0; i < God.values().length; i++) {
            if (Draw.in(mx, my, cardX(i), cardY(i), CARD, CARD + 12)) picked = God.values()[i].id();
        }
        int fateY = top() + H - 42;
        if (Draw.in(mx, my, left() + 12, fateY, 184, 26)) picked = FATE;
        if (!picked.isEmpty() && Draw.in(mx, my, left() + 212, fateY, W - 224, 26)) {
            ClientPacketDistributor.sendToServer(new Net.MenuAction(Net.MenuAction.CHOOSE, picked));
        }
        return true;
    }
}
