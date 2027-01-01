package com.godborn;

/** Active powers. Each god has two: the first works right away, the second at level {@link #SECOND_LEVEL}. */
public enum Ability {
    THUNDERBOLT("Thunderbolt", "Call lightning down on whatever you're looking at.", 8),
    WIND_LEAP("Wind Leap", "Launch yourself into the air and land softly.", 10),
    TIDAL_WAVE("Tidal Wave", "A wall of water crashes into everything in front of you.", 9),
    RIPTIDE("Riptide", "Dash the way you're looking. Much stronger in water.", 7),
    SHADOW_STEP("Shadow Step", "Vanish and reappear up to 18 blocks away.", 8),
    RAISE_DEAD("Raise Dead", "Two skeletons fight for you for 30 seconds.", 45),
    BLOOD_RUSH("Blood Rush", "Charge forward, cutting down everything in your path.", 8),
    WAR_CRY("War Cry", "You and nearby friends hit harder for 10 seconds.", 35),
    OWLS_INSIGHT("Owl's Insight", "Reveal enemies through walls and weaken them.", 20),
    AEGIS("Aegis", "For 6 seconds, take half damage and send some of it back.", 25),
    FORGE_FIRE("Forge Fire", "Breathe a cone of flame from the forge.", 9),
    AUTOMATON("Automaton", "Build a bronze guardian that fights beside you for 45 seconds.", 60),
    ROYAL_DECREE("Royal Decree", "Enemies in front of you are forced to their knees.", 10),
    SACRED_BOND("Sacred Bond", "You and nearby friends take 40% less damage for 10 seconds.", 35),
    GRASPING_ROOTS("Grasping Roots", "Roots burst from the ground and hold enemies in place.", 9),
    HARVEST_FEAST("Harvest Feast", "Ripen the crops around you, and heal and feed your friends.", 45),
    SUNBEAM("Sunbeam", "A beam of sunlight burns and blinds everything in a line.", 8),
    HEALING_HYMN("Healing Hymn", "Your song heals you and nearby friends.", 35),
    ARROW_STORM("Arrow Storm", "Silver arrows rain down where you're looking.", 11),
    HUNTING_HOUNDS("Hunting Hounds", "Three wolves hunt beside you for 30 seconds.", 45),
    CHARM("Charm", "Up to three monsters fight for you for 10 seconds.", 18),
    HEARTSTRINGS("Heartstrings", "Pull whoever you're looking at to you. Friends are healed.", 8),
    QUICKSILVER("Quicksilver", "For 5 seconds you're very fast, and enemies are very slow.", 16),
    TRICKSTER_SWAP("Trickster Swap", "Trade places with whoever you're looking at. Enemies are blinded.", 10),
    VINE_LASH("Vine Lash", "Poisonous grape vines drag enemies towards you.", 9),
    GRAND_REVEL("Grand Revel", "Enemies stumble and weaken, while friends get stronger.", 35),
    HEARTHFIRE("Hearthfire", "A ring of fire heals friends and burns monsters for 12 seconds.", 25),
    HOMECOMING("Homecoming", "Go home to your bed. Friends sneaking next to you come too.", 300);

    public static final int SECOND_LEVEL = 3;

    public final String title, description;
    public final int cooldownSeconds;

    Ability(String title, String description, int cooldownSeconds) {
        this.title = title;
        this.description = description;
        this.cooldownSeconds = cooldownSeconds;
    }
}
