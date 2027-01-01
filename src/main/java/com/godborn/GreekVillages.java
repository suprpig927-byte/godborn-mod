package com.godborn;

import com.mojang.serialization.MapCodec;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.pools.SinglePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessorList;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.neoforged.neoforge.event.server.ServerAboutToStartEvent;

/**
 * Makes every village look ancient Greek: plaster walls on stone, marble columns and orange tiled roofs. Instead of replacing the
 * village buildings, it swaps their materials while they're being built, so it works in every biome.
 */
public final class GreekVillages {
    private GreekVillages() {}

    private static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove", "cherry", "pale_oak");
    private static Map<Block, Block> swaps;

    /** Adds our material swap to every village building, before any land is made. */
    static void onServerStart(ServerAboutToStartEvent event) {
        int count = 0;
        var pools = event.getServer().registryAccess().lookupOrThrow(Registries.TEMPLATE_POOL);
        for (Holder.Reference<StructureTemplatePool> pool : pools.listElements().toList()) {
            if (!pool.key().identifier().getPath().startsWith("village/")) continue;
            for (var entry : pool.value().getTemplates()) count += restyle(entry.getFirst());
        }
        Godborn.LOGGER.info("Godborn: {} village pieces will look Greek", count);
    }

    private static int restyle(StructurePoolElement element) {
        if (!(element instanceof SinglePoolElement single)) return 0;
        List<StructureProcessor> list = single.processors.value().list();
        if (list.contains(Hellenize.INSTANCE)) return 0;
        List<StructureProcessor> longer = new ArrayList<>(list);
        longer.add(Hellenize.INSTANCE);
        single.processors = Holder.direct(new StructureProcessorList(List.copyOf(longer)));
        return 1;
    }

    private static synchronized Map<Block, Block> swaps() {
        if (swaps == null) {
            Map<Block, Block> m = new HashMap<>();
            for (Block b : BuiltInRegistries.BLOCK) {
                Identifier id = BuiltInRegistries.BLOCK.getKey(b);
                if (!id.getNamespace().equals("minecraft")) continue;
                Block to = swap(id.getPath());
                if (to != null) m.put(b, to);
            }
            swaps = m;
        }
        return swaps;
    }

    private static Block swap(String name) {
        for (String wood : WOODS) {
            if (name.equals(wood + "_planks")) return Content.PLASTER.get();
            if (name.equals(wood + "_log") || name.equals(wood + "_wood") || name.equals("stripped_" + wood + "_log") || name.equals("stripped_" + wood + "_wood")) return Content.MARBLE_PILLAR.get();
            if (name.equals(wood + "_stairs")) return Content.ROOF_TILE_STAIRS.get();
            if (name.equals(wood + "_slab")) return Content.ROOF_TILE_SLAB.get();
            if (name.equals(wood + "_fence")) return Blocks.BIRCH_FENCE;
            if (name.equals(wood + "_fence_gate")) return Blocks.BIRCH_FENCE_GATE;
            if (name.equals(wood + "_door")) return Blocks.BIRCH_DOOR;
            if (name.equals(wood + "_trapdoor")) return Blocks.BIRCH_TRAPDOOR;
        }
        if (name.endsWith("glazed_terracotta")) return null;
        if (name.endsWith("terracotta")) return Content.PLASTER.get();
        if (name.contains("cobblestone") || name.contains("sandstone") || name.contains("stone_brick") || name.startsWith("smooth_stone") || name.equals("stone")
                || name.startsWith("stone_slab") || name.startsWith("stone_stairs")) {
            if (name.startsWith("infested")) return null;
            if (name.endsWith("_stairs")) return Content.MARBLE_STAIRS.get();
            if (name.endsWith("_slab")) return Content.MARBLE_SLAB.get();
            if (name.endsWith("_wall")) return Blocks.DIORITE_WALL;
            return Content.FIELDSTONE.get();
        }
        return null;
    }

    public static final class Hellenize implements StructureProcessor {
        public static final Hellenize INSTANCE = new Hellenize();
        public static final MapCodec<Hellenize> CODEC = MapCodec.unit(INSTANCE);

        private Hellenize() {}

        @Override
        public StructureTemplate.StructureBlockInfo processBlock(LevelReader level, BlockPos target, BlockPos reference, BlockPos relative,
                                                                 StructureTemplate.StructureBlockInfo info, StructurePlaceSettings settings) {
            Block to = swaps().get(info.state().getBlock());
            // Keeps which way stairs face, whether doors are open, and so on.
            return to == null ? info : new StructureTemplate.StructureBlockInfo(info.pos(), to.withPropertiesOf(info.state()), info.nbt());
        }

        @Override public MapCodec<Hellenize> codec() { return CODEC; }
    }
}
