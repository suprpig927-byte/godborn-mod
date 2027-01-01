package com.godborn.client;

import com.godborn.Ability;
import com.godborn.God;
import com.godborn.GodData;
import com.godborn.Net;
import com.godborn.Progress;
import com.godborn.Skill;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;

/** Your god, your powers and the skill tree. */
public class SkillScreen extends Screen {
    private static final int W = 410, H = 232, NODE = 30;

    public SkillScreen() { super(Component.literal("Godborn")); }

    private int left() { return (width - W) / 2; }
    private int top() { return (height - H) / 2; }
    private int nodeX(Skill s) { return left() + 168 + s.branch * 60; }
    private int nodeY(Skill s) { return top() + 46 + s.tier * 46; }

    @Override public boolean isPauseScreen() { return false; }

    private static GodData data() {
        Minecraft mc = Minecraft.getInstance();
        return mc.player == null ? GodData.EMPTY : GodData.of(mc.player);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g) {
        GodData d = data();
        God god = d.parent();
        if (god == null) return;
        int mx = g.mouseX(), my = g.mouseY(), x = left(), y = top();
        Draw.panel(g, x, y, W, H);

        // ---- left: who you are ----
        Draw.sigil(g, god, x + 12, y + 12, 36);
        g.text(font, "Child of " + god.title, x + 54, y + 16, god.color);
        g.text(font, "Level " + d.level(), x + 54, y + 29, Draw.WHITE, false);
        int need = Progress.favorNeeded(d.level());
        g.fill(x + 12, y + 54, x + 140, y + 60, 0xFF2A2D3A);
        g.fill(x + 12, y + 54, x + 12 + 128 * Math.min(d.favor(), need) / need, y + 60, Draw.GOLD);
        g.text(font, d.favor() + " / " + need + " favor", x + 12, y + 64, Draw.GRAY, false);
        int ly = y + 80;
        for (int i = 0; i < 2; i++) {
            Ability a = god.abilities.get(i);
            boolean locked = i == 1 && d.level() < Ability.SECOND_LEVEL;
            String key = GodbornClient.POWERS[i].getTranslatedKeyMessage().getString();
            g.text(font, "[" + key + "] " + a.title, x + 12, ly, locked ? Draw.DIM : Draw.WHITE, false);
            ly = Draw.wrapped(g, font, locked ? "Unlocks at level " + Ability.SECOND_LEVEL + "." : a.description, x + 12, ly + 11, 132, Draw.GRAY) + 5;
        }
        Draw.wrapped(g, font, "Earn favor by slaying monsters and giving offerings at an altar.", x + 12, y + H - 48, 132, Draw.DIM);

        // ---- right: the tree ----
        g.fill(x + 152, y + 12, x + 153, y + H - 12, 0x80D47034);
        String points = d.points() + (d.points() == 1 ? " skill point" : " skill points");
        g.text(font, points, x + 164, y + 14, d.points() > 0 ? Draw.GREEN : Draw.GRAY);
        for (int b = 0; b < 4; b++) g.centeredText(font, Skill.BRANCHES[b], x + 168 + b * 60 + NODE / 2, y + 32, Skill.COLORS[b]);
        Skill over = null;
        for (Skill s : Skill.values()) {
            int nx = nodeX(s), ny = nodeY(s), color = Skill.COLORS[s.branch], rank = d.rank(s);
            boolean open = d.open(s);
            if (s.parent() != null) g.fill(nx + NODE / 2 - 1, ny - 16, nx + NODE / 2 + 1, ny, open ? color : 0xFF3A3D4A);
            boolean hover = Draw.in(mx, my, nx, ny, NODE, NODE);
            if (hover) over = s;
            g.fill(nx, ny, nx + NODE, ny + NODE, rank > 0 ? 0xFF452C22 : 0xFF2E2020);
            g.outline(nx, ny, NODE, NODE, hover && d.canBuy(s) ? Draw.WHITE : rank == s.max ? Draw.GOLD : rank > 0 ? color : 0xFF3A3D4A);
            Draw.icon(g, "skill_" + s.id(), nx + 7, ny + 3, 16);
            if (!open) g.fill(nx + 1, ny + 1, nx + NODE - 1, ny + NODE - 1, 0xA0141620);
            g.centeredText(font, rank + "/" + s.max, nx + NODE / 2, ny + NODE - 10, rank == s.max ? Draw.GOLD : open ? Draw.WHITE : Draw.DIM);
        }
        int dy = y + H - 60;
        if (over != null) {
            g.text(font, over.title, x + 164, dy, Skill.COLORS[over.branch]);
            Draw.wrapped(g, font, over.perRank + " per rank." + (d.open(over) ? "" : " Needs " + Skill.NEEDED + " ranks of " + over.parent().title + "."),
                    x + 164, dy + 11, 232, Draw.GRAY);
        } else {
            g.text(font, "Click a skill to spend a point on it.", x + 164, dy, Draw.DIM, false);
        }
        Draw.button(g, font, "Reset skills (" + Progress.RESPEC_COST + " XP levels)", x + 244, y + H - 24, 154, 16, d.spent() > 0, mx, my);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        double mx = event.x(), my = event.y();
        GodData d = data();
        for (Skill s : Skill.values()) {
            if (Draw.in(mx, my, nodeX(s), nodeY(s), NODE, NODE) && d.canBuy(s)) {
                ClientPacketDistributor.sendToServer(new Net.MenuAction(Net.MenuAction.BUY, s.id()));
            }
        }
        if (d.spent() > 0 && Draw.in(mx, my, left() + 244, top() + H - 24, 154, 16)) {
            ClientPacketDistributor.sendToServer(new Net.MenuAction(Net.MenuAction.RESPEC, ""));
        }
        return true;
    }
}
