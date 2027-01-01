package com.godborn.client;

import com.godborn.Ability;
import com.godborn.God;
import com.godborn.GodData;
import com.godborn.Powers;
import com.godborn.Progress;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Bottom right of the screen, clear of the chat: your favor and your two powers, with a shade that drains as they recharge. */
final class PowerHud {
    private PowerHud() {}

    static void draw(GuiGraphicsExtractor g) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || mc.player.isSpectator()) return;
        GodData d = GodData.of(mc.player);
        God god = d.parent();
        if (god == null) return;
        Font font = mc.font;
        int x = g.guiWidth() - 102, y = g.guiHeight() - 48;
        long now = mc.level.getGameTime();
        for (int i = 0; i < 2; i++) {
            Ability a = god.abilities.get(i);
            boolean locked = i == 1 && d.level() < Ability.SECOND_LEVEL;
            long left = d.ready().get(i) - now;
            int row = y + i * 15, w = 96;
            g.fill(x, row, x + w, row + 13, 0x90101218);
            if (left > 0) g.fill(x, row, x + (int) Math.min(w, w * left / Math.max(1, Powers.cooldown(a, d))), row + 13, 0x60FFFFFF);
            g.fill(x, row, x + 2, row + 13, locked ? Draw.DIM : god.color);
            String key = GodbornClient.POWERS[i].getTranslatedKeyMessage().getString();
            g.text(font, locked ? "Level " + Ability.SECOND_LEVEL : key + "  " + a.title, x + 6, row + 3, locked ? Draw.DIM : left > 0 ? Draw.GRAY : Draw.WHITE);
            if (left > 0) g.text(font, String.valueOf((left + 19) / 20), x - 4 - font.width(String.valueOf((left + 19) / 20)), row + 3, Draw.WHITE);
        }
        int need = Progress.favorNeeded(d.level()), by = y + 32;
        g.fill(x, by, x + 96, by + 4, 0x90101218);
        g.fill(x, by, x + 96 * Math.min(d.favor(), need) / need, by + 4, Draw.GOLD);
        g.text(font, "Lv " + d.level() + (d.points() > 0 ? "  +" + d.points() : ""), x, by + 6, d.points() > 0 ? Draw.GREEN : Draw.GOLD);
    }
}
