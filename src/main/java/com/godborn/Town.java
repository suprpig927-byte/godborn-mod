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
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelWriter;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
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
import net.minecraft.world.level.levelgen.structure.pieces.StructurePiecesBuilder;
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
    public static final DeferredHolder<StructurePieceType, StructurePieceType> DUNES = PIECES.register("town_dunes",
            () -> (StructurePieceType.ContextlessType) Dunes::new);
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
            Spot plaza = plan.buildings.getFirst();
            for (Spot s : plan.buildings) if (s.name.equals("plaza")) plaza = s;
            int square = height(ctx, plaza, cx, cz);
            boolean sandy = town.equals("oasis_town");
            BlockPos hollow = center;
            for (int[] r : plan.roads) road(ctx, b, cx + r[0], cx + r[1], cz + r[2], cz + r[3], center, square);
            for (Spot s : plan.buildings) {
                BlockPos at = new BlockPos(cx + s.x, height(ctx, s, cx, cz) - (s.name.equals("lake") ? LAKE_DEPTH : 0), cz + s.z);
                if (s.name.equals("lake")) hollow = at.offset(13, 0, 11);
                b.addPiece(new Building(ctx.structureTemplateManager(), Godborn.id(town + "/" + s.name).toString(), at, new Info(ruined, seed, god, center, s.people)));
            }
            if (sandy && ruined) b.addPiece(new Dunes(new BoundingBox(cx - 66, middle - 24, cz - 50, cx + 82, middle + 30, cz + 76), seed, center, hollow));
        }));
    }

    /** How high a building should stand to suit the land under it. */
    private int height(GenerationContext ctx, Spot s, int cx, int cz) {
        Vec3i size = ctx.structureTemplateManager().getOrEmpty(Godborn.id(town + "/" + s.name)).getSize();
        int x = cx + s.x, z = cz + s.z, w = size.getX() - 1, d = size.getZ() - 1;
        int y = Math.round((ground(ctx, x, z) + ground(ctx, x + w, z) + ground(ctx, x, z + d) + ground(ctx, x + w, z + d) + 2 * ground(ctx, x + w / 2, z + d / 2)) / 6f);
        return Math.max(y, ctx.chunkGenerator().getSeaLevel());
    }

    /**
     * Lays a road that leaves the square at the square's own height and then follows the land, never climbing more than half a block
     * per step, so you can walk it without jumping. It's cut into short pieces so the land can be shaped around each one.
     */
    private void road(GenerationContext ctx, StructurePiecesBuilder b, int x0, int x1, int z0, int z1, BlockPos center, int square) {
        boolean alongX = x1 - x0 > z1 - z0;
        int length = (alongX ? x1 - x0 : z1 - z0) + 1, step = 3;
        float[] land = new float[(length + step - 2) / step + 1];
        for (int i = 0; i < land.length; i++) {
            int a = Math.min(i * step, length - 1);
            land[i] = alongX ? ground(ctx, x0 + a, (z0 + z1) / 2) : ground(ctx, (x0 + x1) / 2, z0 + a);
        }
        boolean backwards = alongX ? x1 < center.getX() : z1 < center.getZ();      // the square is at the far end
        int[] tops = new int[length];
        int now = square * 2;
        for (int n = 0; n < length; n++) {
            int i = backwards ? length - 1 - n : n;
            float sum = 0;
            for (int k = -6; k <= 6; k++) {                                          // the average of the land nearby
                float at = Math.clamp(i + k, 0, length - 1) / (float) step;
                int low = Math.min((int) at, land.length - 1), high = Math.min(low + 1, land.length - 1);
                sum += Mth.lerp(at - low, land[low], land[high]);
            }
            float want = sum / 13f * 2;
            if (Math.abs(want - now) > 0.8f) now += want > now ? 1 : -1;
            tops[i] = now;
        }
        for (int from = 0; from < length; from += ROAD_PIECE) {
            int to = Math.min(length, from + ROAD_PIECE);
            int[] part = Arrays.copyOfRange(tops, from, to);
            int low = Arrays.stream(part).min().orElse(now) >> 1, high = Arrays.stream(part).max().orElse(now) >> 1;
            b.addPiece(new Road(alongX ? new BoundingBox(x0 + from, low - 4, z0, x0 + to - 1, high + 8, z1)
                    : new BoundingBox(x0, low - 4, z0 + from, x1, high + 8, z0 + to - 1), ruined, alongX, town.equals("oasis_town"), part));
        }
    }

    private static final int ROAD_PIECE = 6;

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
        StructurePlaceSettings settings(String building) {
            return new StructurePlaceSettings().setKnownShape(true).addProcessor(new TownLook(ruined, seed, god, sandy(building), sunk(building)));
        }
    }

    /** How many layers of the lake are below the ground. */
    static final int LAKE_DEPTH = 2;

    /** Buildings that belong in the desert. */
    static boolean sandy(String building) { return building.contains("oasis_town/"); }
    static boolean sunk(String building) { return building.endsWith("/lake"); }

    public static class Building extends TemplateStructurePiece implements PieceBeardifierModifier {
        public final Info info;

        Building(StructureTemplateManager templates, String id, BlockPos at, Info info) {
            super(BUILDING.get(), 0, templates, net.minecraft.resources.Identifier.parse(id), id, info.settings(id), at);
            this.info = info;
        }

        Building(StructureTemplateManager templates, CompoundTag tag) {
            super(BUILDING.get(), tag, templates, id -> Info.read(tag).settings(id.toString()));
            this.info = Info.read(tag);
        }

        public String id() { return templateName; }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            super.addAdditionalSaveData(context, tag);
            info.write(tag);
        }

        // The building's lowest layer is the ground itself, so the land should come up level with the next one.
        @Override public BoundingBox getBeardifierBox() {
            return !sunk(templateName) ? boundingBox : new BoundingBox(boundingBox.minX(), boundingBox.minY() + LAKE_DEPTH, boundingBox.minZ(), boundingBox.maxX(), boundingBox.maxY(), boundingBox.maxZ());
        }
        @Override public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.BEARD_THIN; }
        @Override public int getBeardifierGroundLevelDelta() { return 1; }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox area, ChunkPos chunk, BlockPos reference) {
            super.postProcess(level, structures, generator, random, area, chunk, reference);
            // Nothing should hang in the air where the land drops away.
            boolean sandy = sandy(templateName);
            BlockState fill = (sandy ? Blocks.SANDSTONE : Content.FIELDSTONE.get()).defaultBlockState(), upper = (sandy ? Blocks.SANDSTONE : Blocks.DIRT).defaultBlockState();
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = Math.max(area.minX(), boundingBox.minX()); x <= Math.min(area.maxX(), boundingBox.maxX()); x++) {
                for (int z = Math.max(area.minZ(), boundingBox.minZ()); z <= Math.min(area.maxZ(), boundingBox.maxZ()); z++) {
                    if (level.getBlockState(at.set(x, templatePosition.getY(), z)).isAir()) continue;
                    for (int d = 1; d <= 10; d++) {
                        if (level.getBlockState(at.set(x, templatePosition.getY() - d, z)).isSolidRender()) break;
                        level.setBlock(at, d < 3 ? upper : fill, 2);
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

    /** A short stretch of paving, with a plank bridge over any water. */
    public static class Road extends StructurePiece implements PieceBeardifierModifier {
        private final boolean ruined, alongX, sandy;
        /** The height of each row, counted in half blocks. Odd rows get a slab on top. Roads from the first version have none. */
        private final int[] tops;

        Road(BoundingBox box, boolean ruined, boolean alongX, boolean sandy, int[] tops) {
            super(ROAD.get(), 0, box);
            this.ruined = ruined;
            this.alongX = alongX;
            this.sandy = sandy;
            this.tops = tops;
        }

        Road(CompoundTag tag) {
            super(ROAD.get(), tag);
            this.ruined = tag.getBooleanOr("Ruined", false);
            this.alongX = tag.getBooleanOr("AlongX", false);
            this.sandy = tag.getBooleanOr("Sandy", false);
            this.tops = tag.getIntArray("Tops").orElse(new int[0]);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putBoolean("Ruined", ruined);
            tag.putBoolean("AlongX", alongX);
            tag.putBoolean("Sandy", sandy);
            tag.putIntArray("Tops", tops);
        }

        private int ground() { return tops.length == 0 ? boundingBox.minY() : tops[tops.length / 2] >> 1; }

        @Override public BoundingBox getBeardifierBox() {
            return new BoundingBox(boundingBox.minX(), ground(), boundingBox.minZ(), boundingBox.maxX(), ground() + 3, boundingBox.maxZ());
        }
        @Override public TerrainAdjustment getTerrainAdjustment() { return tops.length == 0 ? TerrainAdjustment.NONE : TerrainAdjustment.BEARD_THIN; }
        @Override public int getBeardifierGroundLevelDelta() { return 1; }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox area, ChunkPos chunk, BlockPos reference) {
            for (int x = Math.max(area.minX(), boundingBox.minX()); x <= Math.min(area.maxX(), boundingBox.maxX()); x++) {
                for (int z = Math.max(area.minZ(), boundingBox.minZ()); z <= Math.min(area.maxZ(), boundingBox.maxZ()); z++) {
                    int surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
                    int top = tops.length == 0 ? surface * 2 : tops[alongX ? x - boundingBox.minX() : z - boundingBox.minZ()];
                    boolean water = !level.getBlockState(new BlockPos(x, Math.min(surface, top >> 1), z)).getFluidState().isEmpty();
                    if (tops.length > 0) {
                        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
                        for (int y = Math.max(surface, (top >> 1) + 5); y > top >> 1; y--) {
                            if (!level.getBlockState(at.set(x, y, z)).isAir()) level.setBlock(at, Blocks.AIR.defaultBlockState(), 2);
                        }
                        for (int d = 1; d <= 12 && !water; d++) {
                            if (level.getBlockState(at.set(x, (top >> 1) - d, z)).isSolidRender()) break;
                            level.setBlock(at, (sandy ? Blocks.SANDSTONE : Blocks.DIRT).defaultBlockState(), 2);
                        }
                    }
                    pave(level, x, top, z, water, ruined && !water && random.nextInt(4) == 0, sandy);
                }
            }
        }

        private static void pave(LevelWriter level, int x, int top, int z, boolean bridge, boolean broken, boolean sandy) {
            BlockPos at = new BlockPos(x, top >> 1, z);
            Block full = bridge ? Blocks.SPRUCE_PLANKS : broken ? sandy ? Blocks.SAND : Blocks.COARSE_DIRT : Content.PAVING.get(), half = bridge ? Blocks.SPRUCE_SLAB : Content.PAVING_SLAB.get();
            level.setBlock(at, full.defaultBlockState(), 2);
            if ((top & 1) == 1 && !broken) level.setBlock(at.above(), half.defaultBlockState(), 2);
        }

        /** Mends the holes that the monster left. Anything players have put there since stays. */
        static void mend(ServerLevel level, BoundingBox box, boolean alongX, int[] tops) {
            for (int x = box.minX(); x <= box.maxX(); x++) for (int z = box.minZ(); z <= box.maxZ(); z++) {
                int row = alongX ? x - box.minX() : z - box.minZ();
                if (row >= tops.length) continue;
                BlockPos at = new BlockPos(x, tops[row] >> 1, z);
                for (int y = 1; y < 7 && level.getBlockState(at.above(y)).is(BlockTags.SAND); y++) level.setBlock(at.above(y), Blocks.AIR.defaultBlockState(), 2);      // sweep the sand off
                if (!level.getBlockState(at).is(BlockTags.DIRT) && !level.getBlockState(at).is(BlockTags.SAND) || !level.getBlockState(at.above()).canBeReplaced()) continue;
                level.setBlock(at.above(), Blocks.AIR.defaultBlockState(), 2);
                pave(level, x, tops[row], z, false, false, false);
            }
        }

        BoundingBox box() { return boundingBox; }
        boolean alongX() { return alongX; }
        int[] tops() { return tops; }
    }

    /** Sand that has blown over a ruined desert town, up against its walls and across its streets. */
    public static class Dunes extends StructurePiece implements PieceBeardifierModifier {
        private final long seed;
        private final BlockPos center, hollow;

        Dunes(BoundingBox box, long seed, BlockPos center, BlockPos hollow) {
            super(DUNES.get(), 0, box);
            this.seed = seed;
            this.center = center;
            this.hollow = hollow;
        }

        Dunes(CompoundTag tag) {
            super(DUNES.get(), tag);
            this.seed = tag.getLongOr("Seed", 0L);
            int[] at = tag.getIntArray("At").orElse(new int[4]);
            this.center = new BlockPos(at[0], 0, at[1]);
            this.hollow = new BlockPos(at[2], 0, at[3]);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putLong("Seed", seed);
            tag.putIntArray("At", new int[]{center.getX(), center.getZ(), hollow.getX(), hollow.getZ()});
        }

        // The sand lies on top of the land, so the land itself stays as it is.
        @Override public BoundingBox getBeardifierBox() { return boundingBox; }
        @Override public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.NONE; }
        @Override public int getBeardifierGroundLevelDelta() { return 0; }

        /** How deep the sand is here. Nothing in the middle of the square or in the dry lake. */
        private int depth(int x, int z) {
            float sand = (TownLook.smooth(Math.floorDiv(x, 2), Math.floorDiv(z, 2), (int) seed + 9) - 0.42f) * 13 + TownLook.at(x, 1, z, (int) seed) * 0.5f;
            double square = Math.sqrt(center.distToCenterSqr(x, center.getY(), z)) - 7, lake = Math.sqrt(hollow.distToCenterSqr(x, hollow.getY(), z)) - 15;
            double edge = Math.min(Math.min(x - boundingBox.minX(), boundingBox.maxX() - x), Math.min(z - boundingBox.minZ(), boundingBox.maxZ() - z));
            return (int) Math.min(5, sand * Math.clamp(Math.min(Math.min(square, lake), edge) / 8, 0, 1));
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox area, ChunkPos chunk, BlockPos reference) {
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = Math.max(area.minX(), boundingBox.minX()); x <= Math.min(area.maxX(), boundingBox.maxX()); x++) {
                for (int z = Math.max(area.minZ(), boundingBox.minZ()); z <= Math.min(area.maxZ(), boundingBox.maxZ()); z++) {
                    int depth = depth(x, z);
                    if (depth <= 0) continue;
                    int y = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z);
                    while (!level.getBlockState(at.set(x, y, z)).isAir()) y++;
                    BlockState ground = level.getBlockState(at.set(x, y - 1, z));
                    boolean slab = ground.is(Content.PAVING_SLAB.get());
                    if (!(slab || ground.is(Content.PAVING.get()) || ground.is(BlockTags.SAND) || ground.is(BlockTags.DIRT) || ground.is(Blocks.GRASS_BLOCK))) continue;
                    for (int i = 0; i < depth; i++) level.setBlock(at.set(x, y + i, z), Blocks.SAND.defaultBlockState(), 2);
                }
            }
        }
    }
}
