package com.godborn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.TemplateStructurePiece;
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * A whole Greek town. Every building is its own piece and sits at its own height, so the town follows the land. A ruined town uses
 * the same buildings, knocked down by {@link TownLook}, which is how it can be rebuilt later.
 */
public final class Town extends Structure {
    public static final MapCodec<Town> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            settingsCodec(i),
            Codec.STRING.fieldOf("town").forGetter(t -> t.town),
            Codec.BOOL.fieldOf("ruined").forGetter(t -> t.ruined)
    ).apply(i, Town::new));

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Godborn.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Godborn.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<Town>> TYPE = TYPES.register("town", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> BUILDING = PIECES.register("town_building",
            () -> (StructurePieceType.StructureTemplateType) Building::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> ROAD = PIECES.register("town_road",
            () -> (StructurePieceType.ContextlessType) Road::new);

    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
    }

    public final String town;
    public final boolean ruined;

    public Town(StructureSettings settings, String town, boolean ruined) {
        super(settings);
        this.town = town;
        this.ruined = ruined;
    }

    @Override public StructureType<?> type() { return TYPE.get(); }

    /** "olive_hills" becomes "Olive Hills". */
    public String title() {
        StringBuilder b = new StringBuilder();
        for (String w : town.split("_")) b.append(b.isEmpty() ? "" : " ").append(Character.toUpperCase(w.charAt(0))).append(w.substring(1));
        return b.toString();
    }

    // ------------------------------------------------------------------ the plan

    private record Spot(String name, int x, int z, String people) {}

    private record Plan(List<int[]> roads, List<Spot> buildings) {}

    private static final Map<String, Plan> PLANS = new ConcurrentHashMap<>();

    /** Reads where everything stands. tools/make_towns.py writes this file together with the buildings. */
    private static Plan plan(String town) {
        return PLANS.computeIfAbsent(town, t -> {
            List<int[]> roads = new ArrayList<>();
            List<Spot> buildings = new ArrayList<>();
            try (InputStream in = Town.class.getResourceAsStream("/data/godborn/town/" + t + ".txt")) {
                if (in == null) throw new IOException("no plan for the town " + t);
                BufferedReader lines = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line; (line = lines.readLine()) != null; ) {
                    String[] p = line.trim().split(" ", 4);
                    if (p.length < 3) continue;
                    if (p[0].equals("road")) {
                        String[] r = line.trim().split(" ");
                        roads.add(new int[]{Integer.parseInt(r[1]), Integer.parseInt(r[2]), Integer.parseInt(r[3]), Integer.parseInt(r[4])});
                    } else buildings.add(new Spot(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), p.length > 3 ? p[3] : ""));
                }
            } catch (IOException e) {
                Godborn.LOGGER.error("Godborn: couldn't read a town plan", e);
            }
            return new Plan(roads, buildings);
        });
    }

    private static int ground(GenerationContext ctx, int x, int z) {
        return ctx.chunkGenerator().getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        int cx = ctx.chunkPos().getMiddleBlockX(), cz = ctx.chunkPos().getMiddleBlockZ(), sea = ctx.chunkGenerator().getSeaLevel();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, wet = 0;
        for (int x = -45; x <= 75; x += 30) for (int z = -40; z <= 65; z += 35) {
            int y = ground(ctx, cx + x, cz + z);
            if (y < sea) wet++;
            low = Math.min(low, y);
            high = Math.max(high, y);
        }
        int middle = ground(ctx, cx, cz);
        if (wet > 1 || middle < sea || high - low > 22) return Optional.empty();       // needs fairly gentle, dry land
        BlockPos center = new BlockPos(cx, middle, cz);
        long seed = ctx.random().nextLong();
        God god = God.values()[Math.floorMod((int) (seed >> 8), God.values().length)];
        return Optional.of(new GenerationStub(center, b -> {
            Plan plan = plan(town);
            for (int[] r : plan.roads) b.addPiece(new Road(new BoundingBox(cx + r[0], middle - 30, cz + r[2], cx + r[1], middle + 30, cz + r[3]), ruined));
            for (Spot s : plan.buildings) {
                var id = Godborn.id(town + "/" + s.name);
                Vec3i size = ctx.structureTemplateManager().getOrEmpty(id).getSize();
                int x = cx + s.x, z = cz + s.z, w = size.getX() - 1, d = size.getZ() - 1;
                int y = Math.round((ground(ctx, x, z) + ground(ctx, x + w, z) + ground(ctx, x, z + d) + ground(ctx, x + w, z + d) + 2 * ground(ctx, x + w / 2, z + d / 2)) / 6f);
                b.addPiece(new Building(ctx.structureTemplateManager(), id.toString(), new BlockPos(x, Math.max(y, sea), z), new Info(ruined, seed, god, center, s.people)));
            }
        }));
    }

    // ------------------------------------------------------------------ pieces

    /** What a building knows about its town. */
    public record Info(boolean ruined, long seed, God god, BlockPos center, String people) {
        static Info read(CompoundTag tag) {
            return new Info(tag.getBooleanOr("Ruined", false), tag.getLongOr("Seed", 0L), God.byId(tag.getStringOr("God", "")).orElse(God.ATHENA),
                    new BlockPos(tag.getIntOr("CX", 0), tag.getIntOr("CY", 0), tag.getIntOr("CZ", 0)), tag.getStringOr("People", ""));
        }

        void write(CompoundTag tag) {
            tag.putBoolean("Ruined", ruined);
            tag.putLong("Seed", seed);
            tag.putString("God", god.id());
            tag.putInt("CX", center.getX());
            tag.putInt("CY", center.getY());
            tag.putInt("CZ", center.getZ());
            tag.putString("People", people);
        }

        /** Blocks go down exactly as drawn. Letting them react to their neighbors would pop the wheat, since new land is still dark. */
        StructurePlaceSettings settings() { return new StructurePlaceSettings().setKnownShape(true).addProcessor(new TownLook(ruined, seed, god)); }
    }

    public static class Building extends TemplateStructurePiece implements PieceBeardifierModifier {
        public final Info info;

        Building(StructureTemplateManager templates, String id, BlockPos at, Info info) {
            super(BUILDING.get(), 0, templates, net.minecraft.resources.Identifier.parse(id), id, info.settings(), at);
            this.info = info;
        }

        Building(StructureTemplateManager templates, CompoundTag tag) {
            super(BUILDING.get(), tag, templates, id -> Info.read(tag).settings());
            this.info = Info.read(tag);
        }

        public String id() { return templateName; }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            info.write(tag);
        }

        // The building's lowest layer is the ground itself, so the land should come up level with the next one.
        @Override public BoundingBox getBeardifierBox() { return boundingBox; }
        @Override public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.BEARD_THIN; }
        @Override public int getBeardifierGroundLevelDelta() { return 1; }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox area, ChunkPos chunk, BlockPos reference) {
            super.postProcess(level, structures, generator, random, area, chunk, reference);
            // Nothing should hang in the air where the land drops away.
            BlockState fill = Content.FIELDSTONE.get().defaultBlockState();
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = Math.max(area.minX(), boundingBox.minX()); x <= Math.min(area.maxX(), boundingBox.maxX()); x++) {
                for (int z = Math.max(area.minZ(), boundingBox.minZ()); z <= Math.min(area.maxZ(), boundingBox.maxZ()); z++) {
                    if (level.getBlockState(at.set(x, templatePosition.getY(), z)).isAir()) continue;
                    for (int d = 1; d <= 10; d++) {
                        if (level.getBlockState(at.set(x, templatePosition.getY() - d, z)).isSolidRender()) break;
                        level.setBlock(at, d < 3 ? Blocks.DIRT.defaultBlockState() : fill, 2);
                    }
                }
            }
            for (String person : info.people.split(" ")) {
                if (person.isEmpty() || person.startsWith("!") != info.ruined) continue;
                if (area.isInside(Townsfolk.spot(templatePosition, person))) Townsfolk.settle(level, templatePosition, person, info.god, info.center);
            }
        }

        @Override protected void handleDataMarker(String data, BlockPos pos, ServerLevelAccessor level, RandomSource random, BoundingBox area) {}
    }

    /** Paving laid on top of the land, with a plank bridge over any water. */
    public static class Road extends StructurePiece implements PieceBeardifierModifier {
        private final boolean ruined;

        Road(BoundingBox box, boolean ruined) {
            super(ROAD.get(), 0, box);
            this.ruined = ruined;
        }

        Road(CompoundTag tag) {
            super(ROAD.get(), tag);
            this.ruined = tag.getBooleanOr("Ruined", false);
        }

        @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) { tag.putBoolean("Ruined", ruined); }
        @Override public BoundingBox getBeardifierBox() { return boundingBox; }
        @Override public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.NONE; }
        @Override public int getBeardifierGroundLevelDelta() { return 0; }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox area, ChunkPos chunk, BlockPos reference) {
            for (int x = Math.max(area.minX(), boundingBox.minX()); x <= Math.min(area.maxX(), boundingBox.maxX()); x++) {
                for (int z = Math.max(area.minZ(), boundingBox.minZ()); z <= Math.min(area.maxZ(), boundingBox.maxZ()); z++) {
                    BlockPos at = new BlockPos(x, level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1, z);
                    BlockState there = level.getBlockState(at);
                    if (!there.getFluidState().isEmpty()) level.setBlock(at, Blocks.SPRUCE_PLANKS.defaultBlockState(), 2);
                    else if (!ruined || random.nextInt(4) > 0) level.setBlock(at, Content.PAVING.get().defaultBlockState(), 2);
                }
            }
        }
    }
}
