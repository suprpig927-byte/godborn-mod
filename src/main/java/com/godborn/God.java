package com.godborn;

import java.util.List;
import java.util.Optional;
import net.minecraft.util.StringRepresentable;

/** Every god you can be born from. New pantheons are added by giving their gods a different {@link Pantheon}. */
public enum God implements StringRepresentable {
    ZEUS(Pantheon.GREEK, "Zeus", "King of the Gods", 0xFFFFE066,
            "Lightning can't hurt you. Your powers surge in rain and storms.",
            "Your powers are weaker when you can't see the sky.",
            Ability.THUNDERBOLT, Ability.WIND_LEAP),
    POSEIDON(Pantheon.GREEK, "Poseidon", "Lord of the Sea", 0xFF4FB8E8,
            "Breathe and swim like a dolphin. Your powers surge in water and rain.",
            "Your powers are weaker in deserts and the Nether.",
            Ability.TIDAL_WAVE, Ability.RIPTIDE),
    HADES(Pantheon.GREEK, "Hades", "Ruler of the Underworld", 0xFFA66BE0,
            "See in the dark. Your powers surge at night and in the Nether.",
            "Your powers are weaker in direct sunlight.",
            Ability.SHADOW_STEP, Ability.RAISE_DEAD),
    ARES(Pantheon.GREEK, "Ares", "God of War", 0xFFE0463C,
            "The lower your health, the harder you hit (up to +40%).",
            "You can't heal while War Cry is active.",
            Ability.BLOOD_RUSH, Ability.WAR_CRY),
    ATHENA(Pantheon.GREEK, "Athena", "Goddess of Wisdom", 0xFFC9D6E8,
            "Your armor of wisdom blocks 12% of all damage.",
            "You deal 10% less damage with weapons.",
            Ability.OWLS_INSIGHT, Ability.AEGIS),
    HEPHAESTUS(Pantheon.GREEK, "Hephaestus", "God of the Forge", 0xFFF08A3C,
            "Fire and lava can't burn you.",
            "You walk 8% slower.",
            Ability.FORGE_FIRE, Ability.AUTOMATON),
    HERA(Pantheon.GREEK, "Hera", "Queen of the Gods", 0xFF3CCBA8,
            "You and friends near you take 10% less damage.",
            "You deal 10% less damage with weapons when no friend is near.",
            Ability.ROYAL_DECREE, Ability.SACRED_BOND),
    DEMETER(Pantheon.GREEK, "Demeter", "Goddess of the Harvest", 0xFFA9C94A,
            "Crops near you grow faster, and you get hungry slower.",
            "Your powers are weaker in cold places and the Nether.",
            Ability.GRASPING_ROOTS, Ability.HARVEST_FEAST),
    APOLLO(Pantheon.GREEK, "Apollo", "God of the Sun", 0xFFFFB83A,
            "Your arrows hit 25% harder. Your powers surge in daylight.",
            "Your powers are weaker at night.",
            Ability.SUNBEAM, Ability.HEALING_HYMN),
    ARTEMIS(Pantheon.GREEK, "Artemis", "Goddess of the Hunt", 0xFFA9B8F0,
            "Your first hit on an unhurt enemy does 40% more damage.",
            "You take 10% more damage from attacks up close.",
            Ability.ARROW_STORM, Ability.HUNTING_HOUNDS),
    APHRODITE(Pantheon.GREEK, "Aphrodite", "Goddess of Love", 0xFFFFA0C8,
            "Attackers miss you 15% of the time. Every town gives you better prices.",
            "You deal 10% less damage with weapons.",
            Ability.CHARM, Ability.HEARTSTRINGS),
    HERMES(Pantheon.GREEK, "Hermes", "Messenger of the Gods", 0xFFC8F060,
            "You run 12% faster and take half the fall damage.",
            "You have 2 fewer hearts.",
            Ability.QUICKSILVER, Ability.TRICKSTER_SWAP),
    DIONYSUS(Pantheon.GREEK, "Dionysus", "God of Wine", 0xFFD8508A,
            "Eating and drinking heal you. Poison can't hurt you. Your powers surge when you're full.",
            "Your powers are weaker when you're hungry.",
            Ability.VINE_LASH, Ability.GRAND_REVEL),
    HESTIA(Pantheon.GREEK, "Hestia", "Goddess of the Hearth", 0xFFFFD0A0,
            "Near a lit campfire, you and your friends heal and your powers surge.",
            "Your powers are weaker in the rain.",
            Ability.HEARTHFIRE, Ability.HOMECOMING);

    public enum Pantheon {
        GREEK("Greek");
        public final String title;
        Pantheon(String title) { this.title = title; }
    }

    public final Pantheon pantheon;
    public final String title, epithet, blessing, weakness;
    public final int color;
    public final List<Ability> abilities;

    God(Pantheon pantheon, String title, String epithet, int color, String blessing, String weakness, Ability first, Ability second) {
        this.pantheon = pantheon;
        this.title = title;
        this.epithet = epithet;
        this.color = color;
        this.blessing = blessing;
        this.weakness = weakness;
        this.abilities = List.of(first, second);
    }

    public String id() { return name().toLowerCase(java.util.Locale.ROOT); }

    @Override public String getSerializedName() { return id(); }

    public static Optional<God> byId(String id) {
        for (God g : values()) if (g.id().equals(id)) return Optional.of(g);
        return Optional.empty();
    }
}
