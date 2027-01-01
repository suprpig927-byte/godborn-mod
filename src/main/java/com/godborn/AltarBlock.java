package com.godborn;

import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Give offerings here to earn favor. Offering a Bull Idol calls the Minotaur. */
public class AltarBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(Block.box(1, 0, 1, 15, 3, 15), Block.box(3, 3, 3, 13, 11, 13), Block.box(0, 11, 0, 16, 15, 16));

    public AltarBlock(Properties props) { super(props); }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return SHAPE; }

    /** Favor any god gives for an item. */
    private static final Map<Item, Integer> OFFERINGS = Map.ofEntries(
            Map.entry(Items.BREAD, 2), Map.entry(Items.HONEY_BOTTLE, 6), Map.entry(Items.COOKED_BEEF, 3), Map.entry(Items.COOKED_MUTTON, 3),
            Map.entry(Items.CAKE, 12), Map.entry(Items.GOLD_INGOT, 10), Map.entry(Items.EMERALD, 10), Map.entry(Items.DIAMOND, 40),
            Map.entry(Items.GOLDEN_APPLE, 60), Map.entry(Items.ENCHANTED_GOLDEN_APPLE, 300), Map.entry(Items.NETHERITE_INGOT, 250));

    /** What each god likes most. */
    private static Map<Item, Integer> favorites(God god) {
        return switch (god) {
            case ZEUS -> Map.of(Items.FEATHER, 3, Items.BREEZE_ROD, 15, Items.WIND_CHARGE, 5);
            case POSEIDON -> Map.of(Items.COD, 3, Items.SALMON, 3, Items.PRISMARINE_SHARD, 6, Items.NAUTILUS_SHELL, 30);
            case HADES -> Map.of(Items.BONE, 2, Items.GHAST_TEAR, 20, Items.WITHER_SKELETON_SKULL, 100);
            case ARES -> Map.of(Items.IRON_SWORD, 15, Items.SHIELD, 10, Items.GUNPOWDER, 4);
            case ATHENA -> Map.of(Items.BOOK, 6, Items.FEATHER, 3, Items.WRITABLE_BOOK, 9);
            case HEPHAESTUS -> Map.of(Items.IRON_INGOT, 5, Items.COAL, 2, Items.BLAZE_ROD, 10, Items.LAVA_BUCKET, 12);
            case HERA -> Map.of(Items.FEATHER, 3, Items.GOLDEN_CARROT, 12, Items.AMETHYST_SHARD, 5);
            case DEMETER -> Map.of(Items.WHEAT, 2, Items.CARROT, 2, Items.PUMPKIN, 5, Items.HAY_BLOCK, 18);
            case APOLLO -> Map.of(Items.ARROW, 1, Items.SUNFLOWER, 6, Items.GLOWSTONE_DUST, 4, Items.NOTE_BLOCK, 10);
            case ARTEMIS -> Map.of(Items.LEATHER, 4, Items.RABBIT_HIDE, 4, Items.BOW, 12);
            case APHRODITE -> Map.of(Items.POPPY, 3, Items.ROSE_BUSH, 6, Items.PEONY, 6, Items.PINK_PETALS, 3);
            case HERMES -> Map.of(Items.SUGAR, 2, Items.RABBIT_FOOT, 15, Items.ENDER_PEARL, 12, Items.PAPER, 2);
            case DIONYSUS -> Map.of(Content.WINE.get(), 12, Items.SWEET_BERRIES, 2, Items.GLOW_BERRIES, 3, Content.OLIVES.get(), 3);
            case HESTIA -> Map.of(Items.CAMPFIRE, 10, Items.BAKED_POTATO, 3, Items.COOKIE, 2, Items.PUMPKIN_PIE, 10);
        };
    }

    /** Proof that you've beaten a great beast. */
    private static boolean trophy(ItemStack stack) { return stack.is(Content.MINOTAUR_HORN.get()) || stack.is(Content.CYCLOPS_EYE.get()) || stack.is(Content.SCORPION_STINGER.get()); }

    public static int value(God god, ItemStack stack) {
        if (trophy(stack)) return 150;
        return Math.max(OFFERINGS.getOrDefault(stack.getItem(), 0), favorites(god).getOrDefault(stack.getItem(), 0));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.isEmpty() || hand != InteractionHand.MAIN_HAND) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (!(level instanceof ServerLevel sl) || !(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        if (stack.is(Content.BULL_IDOL.get())) {
            if (summon(sl, pos, p) && !p.isCreative()) stack.shrink(1);
            return InteractionResult.SUCCESS;
        }
        God god = GodData.of(p).parent();
        if (god == null) return InteractionResult.TRY_WITH_EMPTY_HAND;
        int value = value(god, stack);
        TownData.Here here = TownData.at(sl, pos);
        if (here != null && here.alive() && here.god() == god) value *= 2;          // your own parent's town
        if (value == 0) {
            p.sendOverlayMessage(Component.literal(god.title + " has no use for that.").withStyle(ChatFormatting.GRAY));
            return InteractionResult.SUCCESS;
        }
        boolean trophy = trophy(stack);
        if (!p.isCreative()) stack.shrink(1);
        if (trophy) Gifts.give(p, god);
        Progress.addFavor(p, value);
        p.sendOverlayMessage(Component.literal(god.title + " accepts your offering. ").append(Component.literal("+" + value + " favor").withStyle(ChatFormatting.GOLD)));
        sl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 14, 0.2, 0.2, 0.2, 0.03);
        sl.playSound(null, pos, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 0.5f, 1.4f);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer p) {
            God god = GodData.of(p).parent();
            p.sendOverlayMessage(god == null ? Component.literal("The altar is silent. Choose your godly parent first.")
                    : Component.literal("Hold an offering and right-click. " + god.title + " likes " + hint(god) + ". A great beast's trophy earns a divine gift."));
        }
        return InteractionResult.SUCCESS;
    }

    private static String hint(God god) {
        return switch (god) {
            case ZEUS -> "feathers, wind charges and breeze rods";
            case POSEIDON -> "fish, prismarine and nautilus shells";
            case HADES -> "bones, ghast tears and wither skulls";
            case ARES -> "swords, shields and gunpowder";
            case ATHENA -> "books, quills and feathers";
            case HEPHAESTUS -> "iron, coal, blaze rods and lava";
            case HERA -> "feathers, amethyst and golden carrots";
            case DEMETER -> "wheat, carrots, pumpkins and hay bales";
            case APOLLO -> "arrows, sunflowers, glowstone and note blocks";
            case ARTEMIS -> "leather, rabbit hides and bows";
            case APHRODITE -> "poppies, roses, peonies and pink petals";
            case HERMES -> "sugar, paper, ender pearls and rabbit's feet";
            case DIONYSUS -> "wine, olives and berries";
            case HESTIA -> "campfires, baked potatoes, cookies and pies";
        };
    }

    private static boolean summon(ServerLevel level, BlockPos pos, ServerPlayer p) {
        if (level.getDifficulty() == Difficulty.PEACEFUL) {
            p.sendOverlayMessage(Component.literal("The Minotaur won't come in Peaceful mode.").withStyle(ChatFormatting.RED));
            return false;
        }
        Minotaur boss = Content.MINOTAUR.get().create(level, EntitySpawnReason.TRIGGERED);
        if (boss == null) return false;
        // Somewhere open, a few steps from the altar.
        for (int tries = 0; tries < 24; tries++) {
            double angle = tries * Math.PI / 4, r = 4 + tries / 8;
            Vec3 at = Vec3.atBottomCenterOf(pos).add(Math.cos(angle) * r, tries % 3, Math.sin(angle) * r);
            boss.snapTo(at.x, at.y, at.z, 0, 0);
            if (!level.noCollision(boss)) continue;
            boss.finalizeSpawn(level, level.getCurrentDifficultyAt(boss.blockPosition()), EntitySpawnReason.TRIGGERED, null);
            boss.setTarget(p);
            level.addFreshEntity(boss);
            Powers.particles(boss, ParticleTypes.LARGE_SMOKE, 60, 0.8, 0.05);
            Powers.sound(boss, SoundEvents.RAVAGER_ROAR, 2f, 0.6f);
            return true;
        }
        p.sendOverlayMessage(Component.literal("The altar needs more open space around it.").withStyle(ChatFormatting.RED));
        return false;
    }
}
