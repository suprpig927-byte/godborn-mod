package com.godborn;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Messages between the player's game and the server. The server checks everything it's asked to do. */
public final class Net {
    private Net() {}

    /** "I pressed the key for power 1 or 2" (slot 0 or 1). */
    public record UsePower(int slot) implements CustomPacketPayload {
        public static final Type<UsePower> TYPE = new Type<>(Godborn.id("use_power"));
        public static final StreamCodec<RegistryFriendlyByteBuf, UsePower> CODEC = ByteBufCodecs.VAR_INT.map(UsePower::new, UsePower::slot).cast();
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A menu button: choose a god, buy a skill, or reset your skills. */
    public record MenuAction(int action, String arg) implements CustomPacketPayload {
        public static final int CHOOSE = 0, BUY = 1, RESPEC = 2;
        public static final Type<MenuAction> TYPE = new Type<>(Godborn.id("menu_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, MenuAction> CODEC = StreamCodec.of(
                (RegistryFriendlyByteBuf buf, MenuAction m) -> {
                    buf.writeVarInt(m.action);
                    buf.writeUtf(m.arg);
                },
                buf -> new MenuAction(buf.readVarInt(), buf.readUtf()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** Server to player: push yourself. A player's own game controls their movement, so it has to do the pushing. */
    public record Impulse(double x, double y, double z) implements CustomPacketPayload {
        public static final Type<Impulse> TYPE = new Type<>(Godborn.id("impulse"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Impulse> CODEC = StreamCodec.of(
                (RegistryFriendlyByteBuf buf, Impulse m) -> {
                    buf.writeDouble(m.x);
                    buf.writeDouble(m.y);
                    buf.writeDouble(m.z);
                },
                buf -> new Impulse(buf.readDouble(), buf.readDouble(), buf.readDouble()));
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** "I pressed jump on a ship." */
    public record ShipAction() implements CustomPacketPayload {
        public static final Type<ShipAction> TYPE = new Type<>(Godborn.id("ship_action"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ShipAction> CODEC = StreamCodec.unit(new ShipAction());
        @Override public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar r = event.registrar("1");
        r.playToServer(UsePower.TYPE, UsePower.CODEC, (m, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p) Powers.use(p, m.slot());
        });
        r.playToServer(MenuAction.TYPE, MenuAction.CODEC, (m, ctx) -> {
            if (!(ctx.player() instanceof ServerPlayer p)) return;
            switch (m.action()) {
                case MenuAction.CHOOSE -> Progress.choose(p, m.arg());
                case MenuAction.BUY -> Skill.byId(m.arg()).ifPresent(s -> Progress.buy(p, s));
                case MenuAction.RESPEC -> Progress.respec(p);
                default -> {}
            }
        });
        r.playToServer(ShipAction.TYPE, ShipAction.CODEC, (m, ctx) -> {
            if (ctx.player() instanceof ServerPlayer p && p.getVehicle() instanceof Ship s) s.action(p);
        });
        r.playToClient(Impulse.TYPE, Impulse.CODEC, (m, ctx) -> ctx.player().setDeltaMovement(new Vec3(m.x(), m.y(), m.z())));
    }
}
