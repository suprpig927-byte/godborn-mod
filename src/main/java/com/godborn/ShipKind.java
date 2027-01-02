package com.godborn;

import java.util.List;
import java.util.Locale;
import net.minecraft.world.phys.Vec3;

/** The six ships. Places on a ship are (towards the bow, up from the waterline, towards the right side). The first seat is the captain's. */
public enum ShipKind {
    FISHING_SKIFF("Fishing Skiff", 2.6, 0.95, 0.36f, 4.2f, 1f, 0, 0.3, "Catches fish while you sail.", "", seat(-1.5, 0.3, 0), seat(-0.5, 0.3, 0)),
    MERCHANT_SHIP("Merchant Ship", 6, 2.4, 0.3f, 1.7f, 4f, 54, 1.1, "A huge cargo hold for carrying goods.", "E opens the cargo.",
            seat(-3.5, 2.68, 0), seat(0, 1.1, 1.6), seat(0, 1.1, -1.6), seat(-2.5, 1.1, 0), seat(4.9, 1.1, 0)),
    WAR_TRIREME("War Trireme", 11, 1.6, 0.56f, 2f, 6f, 0, 1.35, "A bronze ram, and a crossbow as long as you are.", "Jump fires the crossbow. Ram enemies at full speed!",
            seat(-7.4, 2.78, 0), seat(1.8, 1.35, 0.7), seat(1.8, 1.35, -0.7), seat(-2, 1.35, 0), seat(-5, 1.35, 0), seat(9, 1.35, 0)),
    ARGO("The Argo", 8.3, 2.1, 0.48f, 2.4f, 6f, 27, 1.25, "The ship of heroes. Wake up on board when you fall.", "E opens the hold. Jump makes this ship your home.",
            seat(-5.05, 2.9, 0), seat(1.2, 1.25, 1.2), seat(1.2, 1.25, -1.2), seat(-2.6, 1.25, 1), seat(-2.6, 1.25, -1), seat(6.4, 1.25, 0)),
    CHARONS_FERRY("Charon's Ferry", 7, 1.7, 0.42f, 2.6f, 5f, 0, 0.95, "Glows in the dark. Sails on water and lava.", "It sails on lava, and fire can't hurt anyone on board.",
            seat(-5.6, 0.95, 0), seat(-1.5, 0.95, 0.8), seat(-1.5, 0.95, -0.8), seat(2.6, 0.95, 0)),
    POSEIDONS_CHARIOT("Poseidon's Chariot", 4.8, 1.5, 0.74f, 4f, 3f, 0, 0.75, "The fastest of all. It can dive.", "Look down and go forward to dive. Jump to rise.",
            seat(-4, 0.75, 0.5), seat(-4, 0.75, -0.55));

    /** How deep a ship's middle sits below the waterline. */
    public static final double DRAFT = 0.4;

    public final String title, about, controls;
    public final double length, width, deck;      // half the length and width
    public final float speed, turn, tough;
    public final int slots;
    public final List<Vec3> seats;

    ShipKind(String title, double length, double width, float speed, float turn, float tough, int slots, double deck, String about, String controls, Vec3... seats) {
        this.title = title;
        this.length = length;
        this.width = width;
        this.speed = speed;
        this.turn = turn;
        this.tough = tough;
        this.slots = slots;
        this.deck = deck;
        this.about = about;
        this.controls = controls;
        this.seats = List.of(seats);
    }

    private static Vec3 seat(double forward, double up, double right) { return new Vec3(forward, up, right); }

    public String id() { return name().toLowerCase(Locale.ROOT); }
}
