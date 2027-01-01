package com.godborn;

import java.util.Optional;

/** The skill tree: four branches of three skills. A skill opens once the one above it has {@link #NEEDED} ranks. */
public enum Skill {
    MIGHT(0, 0, "Might", "+1 attack damage", 5),
    FURY(0, 1, "Fury", "+6% attack speed", 5),
    MONSTER_SLAYER(0, 2, "Monster Slayer", "+10% damage to big monsters and bosses", 3),

    VITALITY(1, 0, "Vitality", "+1 heart", 10),
    BRONZE_SKIN(1, 1, "Bronze Skin", "+1 armor", 6),
    ICHOR(1, 2, "Ichor", "Golden blood slowly heals you, even when hungry", 3),

    SWIFTNESS(2, 0, "Swiftness", "+4% movement speed", 5),
    WINGED_SANDALS(2, 1, "Winged Sandals", "Jump higher and take 25% less fall damage", 3),
    REFLEXES(2, 2, "Reflexes", "5% chance to dodge an attack", 3),

    DIVINITY(3, 0, "Divinity", "+8% power strength", 8),
    FOCUS(3, 1, "Focus", "Powers recharge 6% faster", 5),
    FAVORED(3, 2, "Favored", "+15% favor from everything", 3);

    public static final int NEEDED = 2;
    public static final String[] BRANCHES = {"Strength", "Endurance", "Agility", "Divinity"};
    public static final int[] COLORS = {0xFFE0564C, 0xFF6CC56A, 0xFF58B7E8, 0xFFF2C14E};

    public final int branch, tier, max;
    public final String title, perRank;

    Skill(int branch, int tier, String title, String perRank, int max) {
        this.branch = branch;
        this.tier = tier;
        this.title = title;
        this.perRank = perRank;
        this.max = max;
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** The skill above this one, or null for the first in a branch. */
    public Skill parent() { return tier == 0 ? null : values()[ordinal() - 1]; }

    public static Optional<Skill> byId(String id) {
        for (Skill s : values()) if (s.id().equals(id)) return Optional.of(s);
        return Optional.empty();
    }
}
