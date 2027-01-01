package com.godborn;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Blocks that give a town its character: shop signs, the god's banners and statue, and the notice board. */
public final class TownBlocks {
    private TownBlocks() {}

    public static final EnumProperty<Direction> FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<God> GOD = EnumProperty.create("god", God.class);

    /** Something that faces a direction. Flat ones hang at the back of their space. */
    public static class Facing extends Block {
        private final VoxelShape north, south, east, west;
        private final boolean solid;

        public Facing(Properties props, boolean flat) {
            super(props);
            this.solid = !flat;
            this.south = flat ? box(1, 0, 0, 15, 16, 2) : box(1, 0, 1, 15, 16, 15);
            this.north = flat ? box(1, 0, 14, 15, 16, 16) : south;
            this.east = flat ? box(0, 0, 1, 2, 16, 15) : south;
            this.west = flat ? box(14, 0, 1, 16, 16, 15) : south;
            registerDefaultState(defaultBlockState().setValue(FACING, Direction.SOUTH));
        }

        @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING); }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) { return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite()); }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return switch (state.getValue(FACING)) {
                case NORTH -> north;
                case EAST -> east;
                case WEST -> west;
                default -> south;
            };
        }

        @Override
        protected VoxelShape getCollisionShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            return solid ? super.getCollisionShape(state, level, pos, context) : Shapes.empty();
        }
    }

    /** Shows one of the gods. Placing it yourself shows your own parent; right-click to change it. */
    public static class OfGod extends Facing {
        private final boolean statue;

        public OfGod(Properties props, boolean statue) {
            super(props, !statue);
            this.statue = statue;
            registerDefaultState(defaultBlockState().setValue(GOD, God.ATHENA));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            super.createBlockStateDefinition(b);
            b.add(GOD);
        }

        @Override
        public BlockState getStateForPlacement(BlockPlaceContext context) {
            BlockState state = super.getStateForPlacement(context);
            God god = context.getPlayer() == null ? null : GodData.of(context.getPlayer()).parent();
            return god == null ? state : state.setValue(GOD, god);
        }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (!statue) return InteractionResult.PASS;
            if (player instanceof ServerPlayer p) {
                God god = state.getValue(GOD);
                boolean yours = GodData.of(p).is(god);
                p.sendOverlayMessage(Component.literal(yours ? "Your parent, " + god.title + ", watches over this place. Prices are lower and offerings count double."
                        : "This place follows " + god.title + ", " + god.epithet + ".").withStyle(ChatFormatting.GOLD));
            }
            return InteractionResult.SUCCESS;
        }
    }

    /** Take a monster hunt here, then come back to any notice board for the reward. */
    public static class NoticeBoard extends Facing {
        public NoticeBoard(Properties props) { super(props, false); }

        @Override
        protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
            if (player instanceof ServerPlayer p) Hunt.read(p, pos);
            return InteractionResult.SUCCESS;
        }
    }
}
