package com.godborn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;

/** Launching ships, and waking up on board the Argo. */
public final class Ships {
    private Ships() {}

    /** The ship a player wakes up on, and where it was last seen. */
    public record Home(UUID ship, GlobalPos at) {
        static final com.mojang.serialization.MapCodec<Home> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                UUIDUtil.CODEC.fieldOf("ship").forGetter(Home::ship), GlobalPos.CODEC.fieldOf("at").forGetter(Home::at)).apply(i, Home::new));
    }
    static final Supplier<AttachmentType<Home>> HOME = GodData.ATTACHMENTS.register("home_ship",
            () -> AttachmentType.<Home>builder(() -> new Home(new UUID(0, 0), GlobalPos.of(Level.OVERWORLD, net.minecraft.core.BlockPos.ZERO))).serialize(Home.CODEC).copyOnDeath().build());

    /** Players who just woke up and are waiting for their ship to load, and until when. */
    private static final Map<UUID, Long> WAKING = new HashMap<>();

    static void init() {}

    static void clear() { WAKING.clear(); }

    static void makeHome(ServerPlayer p, Ship ship) {
        p.setData(HOME, new Home(ship.getUUID(), GlobalPos.of(ship.level().dimension(), ship.blockPosition())));
        p.sendOverlayMessage(Component.literal("The Argo is your home now. If you fall, you'll wake up on board.").withStyle(ChatFormatting.GOLD));
        Powers.sound(p, SoundEvents.BELL_BLOCK, 1f, 1.2f);
    }

    /** Keeps each owner's map up to date with where their ship is. */
    static void remember(Ship ship, ServerLevel level) {
        for (ServerPlayer p : level.getServer().getPlayerList().getPlayers()) {
            if (p.hasData(HOME) && p.getData(HOME).ship.equals(ship.getUUID())) p.setData(HOME, new Home(ship.getUUID(), GlobalPos.of(level.dimension(), ship.blockPosition())));
        }
    }

    static void onRespawn(ServerPlayer p) {
        if (!p.hasData(HOME)) return;
        GlobalPos at = p.getData(HOME).at;
        ServerLevel level = p.level().getServer().getLevel(at.dimension());
        if (level == null) return;
        p.teleportTo(level, at.pos().getX() + 0.5, at.pos().getY() + 4, at.pos().getZ() + 0.5, java.util.Set.of(), p.getYRot(), 0, true);
        Powers.softLand(p, 200);
        WAKING.put(p.getUUID(), level.getGameTime() + 160);
    }

    static void tick(ServerPlayer p) {
        Long until = WAKING.get(p.getUUID());
        if (until == null) return;
        ServerLevel level = p.level();
        if (level.getEntity(p.getData(HOME).ship) instanceof Ship ship) {
            WAKING.remove(p.getUUID());
            if (!p.startRiding(ship, true, true)) p.teleportTo(ship.getX(), ship.spot(0, ship.kind.deck + 0.1, 0).y, ship.getZ());
            p.sendSystemMessage(Component.literal("You wake up on board the Argo.").withStyle(ChatFormatting.GOLD));
        } else if (level.getGameTime() > until) {        // it sank, or somebody took it
            WAKING.remove(p.getUUID());
            p.removeData(HOME);
            p.teleport(p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING));
            p.sendSystemMessage(Component.literal("Your ship is gone.").withStyle(ChatFormatting.GRAY));
        } else p.setDeltaMovement(Vec3.ZERO);
    }

    /** A ship in your pocket. Use it on open water. */
    public static final class ShipItem extends Item {
        private final ShipKind kind;

        public ShipItem(ShipKind kind, Properties props) {
            super(props.stacksTo(1).component(net.minecraft.core.component.DataComponents.LORE, new net.minecraft.world.item.component.ItemLore(List.of(
                    Component.literal(kind.about).withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GRAY)),
                    Component.literal(kind.seats.size() + " players. Use it on open water.").withStyle(s -> s.withItalic(false).withColor(ChatFormatting.GOLD))))));
            this.kind = kind;
        }

        @Override
        public InteractionResult use(Level level, Player p, InteractionHand hand) {
            BlockHitResult hit = getPlayerPOVHitResult(level, p, ClipContext.Fluid.ANY);
            if (hit.getType() != HitResult.Type.BLOCK) return InteractionResult.PASS;
            if (!(level instanceof ServerLevel server)) return InteractionResult.SUCCESS;
            ItemStack stack = p.getItemInHand(hand);
            Vec3 look = p.getLookAngle().multiply(1, 0, 1), ahead = look.lengthSqr() < 0.001 ? new Vec3(0, 0, 1) : look.normalize();
            boolean wet = !level.getFluidState(hit.getBlockPos()).isEmpty();
            for (double far = kind.width; wet && far < kind.width + 8; far++) for (float turn : new float[]{90, 0}) {     // side on first, so it's easy to board
                Ship ship = Content.SHIP_TYPES.get(kind).get().create(server, EntitySpawnReason.SPAWN_ITEM_USE);
                if (ship == null) return InteractionResult.FAIL;
                Vec3 at = hit.getLocation().add(ahead.scale(turn == 0 ? far + kind.length - kind.width : far));
                ship.snapTo(at.x, hit.getLocation().y - ShipKind.DRAFT, at.z, p.getYRot() + turn, 0);
                if (!ship.fits() || level.getFluidState(net.minecraft.core.BlockPos.containing(at.x, hit.getLocation().y - 0.3, at.z)).isEmpty()) continue;
                if (stack.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME)) ship.setCustomName(stack.getHoverName());
                level.addFreshEntity(ship);
                stack.consume(1, p);
                ship.playSound(SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 0.7f);
                return InteractionResult.SUCCESS_SERVER;
            }
            if (p instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal(wet ? "There isn't enough room for a ship here." : "Launch your ship on open water.").withStyle(ChatFormatting.GRAY));
            return InteractionResult.FAIL;
        }
    }
}
