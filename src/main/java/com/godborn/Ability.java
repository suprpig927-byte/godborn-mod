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
    AUTOMATON("Automaton", "Build a bronze guardian that fights beside you for 45 seconds.", 60);

    public static final int SECOND_LEVEL = 3;

    public final String title, description;
    public final int cooldownSeconds;

    Ability(String title, String description, int cooldownSeconds) {
        this.title = title;
        this.description = description;
        this.cooldownSeconds = cooldownSeconds;
    }
}
