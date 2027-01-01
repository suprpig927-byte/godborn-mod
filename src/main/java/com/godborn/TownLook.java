package com.godborn;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** Puts the town's own god on its banners and statue, and knocks buildings down if the town is ruined. */
public record TownLook(boolean ruined, long seed, God god, boolean sandy, boolean sunk) implements StructureProcessor {
    public static final MapCodec<TownLook> CODEC = MapCodec.unit(new TownLook(false, 0, God.ATHENA, false, false));

    @Override
    public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos relative,
                                                             StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
        BlockState state = info.state();
        if (state.hasProperty(TownBlocks.GOD)) state = state.setValue(TownBlocks.GOD, god);
        if (ruined) state = ruin(info.pos(), relative.getY() - (sunk ? Town.LAKE_DEPTH : 0), state);
        return state == info.state() ? info : new StructureTemplate.StructureBlockInfo(info.pos(), state, state.is(info.state().getBlock()) ? info.nbt() : null);
    }

    /** A random number from 0 to 1 that's always the same for the same spot. */
    static float at(int x, int y, int z, int s) {
        int v = x * 374761393 + y * 668265263 + z * 1274126177 + s * 974711;
        v = (v ^ (v >>> 13)) * 1103515245;
        return ((v ^ (v >>> 16)) & 0xffff) / 65536f;
    }

    /** Like {@link #at}, but changing gently from place to place, so whole corners fall down together. */
    static float smooth(int x, int z, int s) {
        int gx = Math.floorDiv(x, 6), gz = Math.floorDiv(z, 6);
        float fx = Math.floorMod(x, 6) / 6f, fz = Math.floorMod(z, 6) / 6f;
        fx = fx * fx * (3 - 2 * fx);
        fz = fz * fz * (3 - 2 * fz);
        return Mth.lerp(fz, Mth.lerp(fx, at(gx, 0, gz, s), at(gx + 1, 0, gz, s)), Mth.lerp(fx, at(gx, 0, gz + 1, s), at(gx + 1, 0, gz + 1, s)));
    }

    private BlockState ruin(BlockPos p, int height, BlockState state) {
        if (state.isAir()) return state;
        int x = p.getX(), z = p.getZ(), s = (int) seed;
        BlockState air = Blocks.AIR.defaultBlockState();
        if (sandy) {                                       // the desert took this one: wells are dry and the fields are dust
            if (state.is(Blocks.WATER)) return sunk ? air : Blocks.SAND.defaultBlockState();
            if (state.is(Blocks.CLAY)) return Blocks.PACKED_MUD.defaultBlockState();
            if (sunk && height <= 0 && state.is(Blocks.SAND)) return at(x, 3, z, s) < 0.5f ? Blocks.PACKED_MUD.defaultBlockState() : state;
            if (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.MOSS_BLOCK)) return at(x, 3, z, s) < 0.6f ? Blocks.COARSE_DIRT.defaultBlockState() : state;
            if (state.is(BlockTags.CROPS)) return at(x, 9, z, s) < 0.08f ? Blocks.DEAD_BUSH.defaultBlockState() : air;
            if (state.is(Blocks.FARMLAND)) return smooth(x, z, s + 5) < 0.5f ? Blocks.SAND.defaultBlockState() : Blocks.COARSE_DIRT.defaultBlockState();
            if (state.is(Blocks.SUGAR_CANE) || state.is(Blocks.BLUE_ORCHID) || state.is(Blocks.MOSS_CARPET) || state.is(Blocks.FLOWERING_AZALEA)) return air;
        }
        boolean burned = smooth(x, z, s + 5) < 0.62f;
        if (state.is(Blocks.WHEAT)) return burned ? at(x, 9, z, s) < 0.03f ? Blocks.CAMPFIRE.defaultBlockState() : air : state;
        if (state.is(Blocks.FARMLAND)) return burned ? Blocks.COARSE_DIRT.defaultBlockState() : state;
        if (height <= 0) return state;
        String name = BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath();
        if (name.contains("leaves") || name.endsWith("_log") && !name.startsWith("stripped") || name.contains("statue") || name.equals("altar") || name.equals("chest")) return state;
        float luck = at(x, p.getY(), z, s);
        if (height > smooth(x, z, s) * 12 + at(x, 0, z, s + 1) * 1.3f - 0.3f) return air;
        if (name.startsWith("roof") && luck < 0.3f) return air;
        if (luck < 0.6f && (name.contains("lantern") || name.contains("torch") || name.contains("potted") || name.contains("carpet") || name.contains("banner")
                || name.contains("pane"))) return air;
        if (name.endsWith("door") || name.endsWith("_bed")) return air;
        if (sandy && (name.endsWith("_candle") || name.equals("campfire") || name.equals("ladder"))) return air;                // never leave half a door or half a bed
        if (name.equals("plaster") && luck < 0.45f) return Content.SCORCHED_PLASTER.get().defaultBlockState();
        return state;
    }

    @Override public MapCodec<TownLook> codec() { return CODEC; }
}
