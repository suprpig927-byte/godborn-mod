package com.godborn;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.attachment.AttachmentType;

/** A monster hunt from a town's notice board. Each player can be on one at a time, and friends nearby share the kill. */
public record Hunt(int beast, BlockPos den, Stage stage) {
    public enum Stage { NONE, SEARCHING, FIGHTING, DONE }

    private record Beast(String name, String rumor, Supplier<EntityType<? extends Mob>> type, double health, double damage, double scale, int emeralds, int favor) {}

    private static final Beast[] BEASTS = {
            new Beast("The Grave Warden", "digs up the old tombs", () -> EntityTypes.ZOMBIE, 70, 7, 1.5, 8, 60),
            new Beast("Arachne's Daughter", "has been stealing lambs", () -> EntityTypes.SPIDER, 60, 6, 1.9, 8, 60),
            new Beast("The Bone Archer", "shoots at anyone on the road", () -> EntityTypes.SKELETON, 55, 5, 1.35, 9, 70),
            new Beast("The Night Witch", "poisoned the well", () -> EntityTypes.WITCH, 65, 4, 1.2, 10, 75),
            new Beast("The Iron Brigand", "robs every cart that passes", () -> EntityTypes.VINDICATOR, 65, 7, 1.25, 12, 90)};

    private static final Hunt NOTHING = new Hunt(0, BlockPos.ZERO, Stage.NONE);
    private static final MapCodec<Hunt> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.INT.fieldOf("beast").forGetter(Hunt::beast),
            BlockPos.CODEC.fieldOf("den").forGetter(Hunt::den),
            Codec.INT.fieldOf("stage").forGetter(h -> h.stage.ordinal())
    ).apply(i, (b, d, s) -> new Hunt(Math.floorMod(b, BEASTS.length), d, Stage.values()[Math.floorMod(s, Stage.values().length)])));
    static final Supplier<AttachmentType<Hunt>> TYPE = GodData.ATTACHMENTS.register("hunt",
            () -> AttachmentType.builder(() -> NOTHING).serialize(CODEC).copyOnDeath().build());
    private static final String TAG = "godborn_hunt";

    /** Loads this class early, so its attachment is registered in time. */
    static void init() {}

    private Hunt at(Stage next) { return new Hunt(beast, den, next); }

    /** Right-clicking a notice board: take a hunt, hear about yours again, or collect the reward. */
    static void read(ServerPlayer p, BlockPos board) {
        Hunt hunt = p.getData(TYPE);
        Beast b = BEASTS[hunt.beast];
        ServerLevel level = p.level();
        if (hunt.stage == Stage.DONE) {
            ItemStack pay = new ItemStack(Items.EMERALD, b.emeralds);
            if (!p.getInventory().add(pay)) p.spawnAtLocation(level, pay);
            Progress.addFavor(p, b.favor);
            p.setData(TYPE, NOTHING);
            say(p, "Hunt complete! " + b.emeralds + " emeralds and " + b.favor + " favor.", ChatFormatting.GOLD);
            return;
        }
        if (hunt.stage != Stage.NONE) {
            say(p, "You're already hunting " + b.name + ". It was seen " + way(p, hunt.den) + ".", ChatFormatting.YELLOW);
            return;
        }
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            say(p, "No monsters to hunt in Peaceful mode.", ChatFormatting.GRAY);
            return;
        }
        int pick = p.getRandom().nextInt(BEASTS.length);
        double angle = p.getRandom().nextDouble() * Math.PI * 2, far = 110 + p.getRandom().nextInt(50);
        BlockPos den = board.offset((int) (Math.cos(angle) * far), 0, (int) (Math.sin(angle) * far));
        p.setData(TYPE, new Hunt(pick, den, Stage.SEARCHING));
        say(p, "WANTED: " + BEASTS[pick].name + ", who " + BEASTS[pick].rumor + ". Last seen " + way(p, den) + ". Reward: " + BEASTS[pick].emeralds + " emeralds.", ChatFormatting.GOLD);
    }

    /** Called every couple of seconds: points the way, and brings the beast out when you get close. */
    static void tick(ServerPlayer p) {
        Hunt hunt = p.getData(TYPE);
        if (hunt.stage != Stage.SEARCHING && hunt.stage != Stage.FIGHTING) return;
        ServerLevel level = p.level();
        double dx = hunt.den.getX() - p.getX(), dz = hunt.den.getZ() - p.getZ(), d = Math.sqrt(dx * dx + dz * dz);
        Beast b = BEASTS[hunt.beast];
        if (hunt.stage == Stage.FIGHTING) {
            // It despawned, fell in lava or was left behind: search again.
            if (d < 48 && level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(64), m -> m.entityTags().contains(TAG)).isEmpty()) p.setData(TYPE, hunt.at(Stage.SEARCHING));
            return;
        }
        p.sendOverlayMessage(Component.literal(b.name + ": " + way(p, hunt.den)).withStyle(ChatFormatting.YELLOW));
        if (d > 24 || level.getDifficulty() == Difficulty.PEACEFUL || !level.isLoaded(hunt.den)) return;
        BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, hunt.den);
        if (!level.getFluidState(at.below()).isEmpty()) {             // in a lake: wait on the shore instead
            p.setData(TYPE, new Hunt(hunt.beast, p.blockPosition().offset(p.getRandom().nextInt(25) - 12, 0, p.getRandom().nextInt(25) - 12), Stage.SEARCHING));
            return;
        }
        Mob mob = b.type.get().create(level, EntitySpawnReason.EVENT);
        if (mob == null) return;
        mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0, 0);
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.EVENT, null);
        set(mob, Attributes.MAX_HEALTH, b.health);
        set(mob, Attributes.ATTACK_DAMAGE, b.damage);
        set(mob, Attributes.SCALE, b.scale);
        mob.setHealth(mob.getMaxHealth());
        mob.setCustomName(Component.literal(b.name).withStyle(ChatFormatting.RED));
        mob.setCustomNameVisible(true);
        mob.setPersistenceRequired();
        mob.addTag(TAG);
        // Daylight shouldn't finish the hunt for you.
        if (mob.getItemBySlot(net.minecraft.world.entity.EquipmentSlot.HEAD).isEmpty()) mob.setItemSlot(net.minecraft.world.entity.EquipmentSlot.HEAD, new ItemStack(Items.IRON_HELMET));
        mob.setTarget(p);
        level.addFreshEntity(mob);
        p.setData(TYPE, hunt.at(Stage.FIGHTING));
        say(p, b.name + " is here!", ChatFormatting.RED);
    }

    /** Everyone nearby who was after this beast gets the kill. */
    static void onKill(ServerLevel level, LivingEntity dead) {
        if (!dead.entityTags().contains(TAG)) return;
        for (ServerPlayer p : level.players()) {
            Hunt hunt = p.getData(TYPE);
            if (p.distanceToSqr(dead) > 64 * 64 || hunt.stage != Stage.FIGHTING && hunt.stage != Stage.SEARCHING) continue;
            if (!dead.getDisplayName().getString().equals(BEASTS[hunt.beast].name)) continue;
            p.setData(TYPE, hunt.at(Stage.DONE));
            say(p, BEASTS[hunt.beast].name + " is dead. Go back to a notice board for your reward.", ChatFormatting.GOLD);
        }
    }

    private static void set(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double value) {
        var a = mob.getAttribute(what);
        if (a != null) a.setBaseValue(value);
    }

    private static void say(ServerPlayer p, String text, ChatFormatting color) { p.sendSystemMessage(Component.literal(text).withStyle(color)); }

    /** "120 blocks north-east" */
    private static String way(ServerPlayer p, BlockPos to) {
        double dx = to.getX() - p.getX(), dz = to.getZ() - p.getZ();
        String[] names = {"east", "south-east", "south", "south-west", "west", "north-west", "north", "north-east"};
        int i = Math.floorMod((int) Math.round(Math.atan2(dz, dx) / (Math.PI / 4)), 8);
        return Math.round(Math.sqrt(dx * dx + dz * dz)) + " blocks " + names[i];
    }
}
