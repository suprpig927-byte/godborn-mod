package com.godborn;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.item.component.ItemLore;

/** What the gods give their own children: two weapons and a relic each, earned in this order. */
public enum Gift {
    KERAUNOS(God.ZEUS, 4, -2.7f, 7, "Sparks jump to one more enemy.", "Hurl a bolt through everything in a line."),
    STORM_FEATHER(God.ZEUS, 240, "You never take fall damage.", "Call a thunderstorm."),
    TEMPEST_SICKLE(God.ZEUS, 3, -2.2f, 10, "Every third hit strikes with lightning.", "A whirlwind throws enemies into the air."),

    TIDEBREAKER(God.POSEIDON, 4, -2.7f, 10, "Hits harder while you're wet.", "A whirlpool drags enemies together."),
    TRITONS_CONCH(God.POSEIDON, 60, "You can see and dig underwater.", "Heal your friends and blow monsters back."),
    CORAL_BLADE(God.POSEIDON, 2, -1.8f, 20, "Slows down whoever you hit.", "Wash away fire, poison and curses for you and your friends."),

    SOUL_REAPER(God.HADES, 5, -2.8f, 8, "Steals a little life with every hit.", "Spin, cutting everyone around you."),
    HELM_OF_DARKNESS(God.HADES, 60, "The undead leave you alone unless you attack.", "Turn invisible, and monsters lose track of you."),
    BIDENT(God.HADES, 4, -2.7f, 12, "Hits harder on slowed enemies.", "Hands of the dead hold enemies in place."),

    WARBRINGER(God.ARES, 6, -2.9f, 9, "Each hit in a row hits harder, up to five.", "Leap, then crash down."),
    GIRDLE_OF_WAR(God.ARES, 45, "Saves you from a killing blow every 5 minutes.", "Dare every monster nearby to fight you, and take less damage."),
    DRAKON_SPEAR(God.ARES, 4, -2.6f, 6, "Longer reach.", "Lunge forward, stabbing everyone in your way."),

    PALLAS_SPEAR(God.ATHENA, 4, -2.6f, 9, "Longer reach. Enemies you hit take more damage from everyone.", "Owls of light strike four enemies."),
    OLIVE_WREATH(God.ATHENA, 60, "Slowly heals you and friends nearby.", "Give you and your friends golden hearts."),
    GORGON_AEGIS(God.ATHENA, 3, -2.8f, 18, "You take less damage while holding it.", "Medusa's stare turns enemies to stone."),

    VOLCANO_HAMMER(God.HEPHAESTUS, 7, -3.2f, 9, "Sets enemies on fire.", "Smash the ground in a ring of fire."),
    EMBER_OF_LEMNOS(God.HEPHAESTUS, 30, "Slowly repairs everything you carry.", "Smelt the ore and cook the food you carry."),
    FURNACE_BLADE(God.HEPHAESTUS, 5, -2.5f, 20, "Heats up as you fight. Every fifth hit explodes.", "Overheat: every hit explodes for 5 seconds.");

    public final God god;
    public final boolean relic;
    public final float damage, speed;
    public final int cooldown;          // seconds
    public final String always, use;

    Gift(God god, float damage, float speed, int cooldown, String always, String use) { this(god, false, damage, speed, cooldown, always, use); }

    Gift(God god, int cooldown, String always, String use) { this(god, true, 0, 0, cooldown, always, use); }

    Gift(God god, boolean relic, float damage, float speed, int cooldown, String always, String use) {
        this.god = god;
        this.relic = relic;
        this.damage = damage;
        this.speed = speed;
        this.cooldown = cooldown;
        this.always = always;
        this.use = use;
    }

    public String id() { return name().toLowerCase(Locale.ROOT); }

    public boolean longReach() { return this == DRAKON_SPEAR || this == PALLAS_SPEAR; }

    /** The gifts of one god, in the order they're earned. */
    public static List<Gift> of(God god) { return java.util.Arrays.stream(values()).filter(g -> g.god == god).toList(); }

    private static MutableComponent line(String text, ChatFormatting color) { return Component.literal(text).withStyle(s -> s.withItalic(false).withColor(color)); }

    ItemLore lore() {
        return new ItemLore(List.of(
                Component.literal((relic ? "Relic" : "Weapon") + " for children of " + god.title).withStyle(s -> s.withItalic(false).withColor(god.color & 0xFFFFFF)),
                line(always + (relic ? " Works anywhere in your inventory." : ""), ChatFormatting.GRAY),
                line("Right-click: ", ChatFormatting.GOLD).append(line(use, ChatFormatting.GRAY))));
    }
}
