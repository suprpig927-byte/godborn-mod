package com.godborn;

import com.mojang.serialization.MapCodec;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.Optional;
import java.util.Random;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.level.ChunkPos;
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
import net.minecraft.world.level.levelgen.structure.TerrainAdjustment;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.world.PieceBeardifierModifier;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** The Minotaur's home: a marble maze, different every time, around an open arena. */
public final class Labyrinth extends Structure {
    public static final MapCodec<Labyrinth> CODEC = simpleCodec(Labyrinth::new);

    private static final DeferredRegister<StructureType<?>> TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Godborn.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Godborn.MODID);
    public static final DeferredHolder<StructureType<?>, StructureType<Labyrinth>> TYPE = TYPES.register("labyrinth", () -> () -> CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("labyrinth",
            () -> (StructurePieceType.ContextlessType) Maze::new);

    private static final ResourceKey<LootTable> LOOT = ResourceKey.create(Registries.LOOT_TABLE, Godborn.id("chests/labyrinth"));

    /** Cells along each side. Each cell is a 2x2 floor with a wall after it. */
    private static final int CELLS = 13, SIZE = CELLS * 3 + 1, HEIGHT = 5;
    /** The arena covers these cells. */
    private static final int ARENA_FROM = 4, ARENA_TO = 8;

    static void register(IEventBus bus) {
        TYPES.register(bus);
        PIECES.register(bus);
    }

    public Labyrinth(StructureSettings settings) { super(settings); }

    @Override public StructureType<?> type() { return TYPE.get(); }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext ctx) {
        ChunkPos chunk = ctx.chunkPos();
        int x0 = chunk.getMiddleBlockX() - SIZE / 2, z0 = chunk.getMiddleBlockZ() - SIZE / 2;
        var gen = ctx.chunkGenerator();
        int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE, sum = 0;
        for (int i = 0; i < 3; i++) for (int j = 0; j < 3; j++) {
            int x = x0 + (SIZE - 1) * i / 2, z = z0 + (SIZE - 1) * j / 2;
            int top = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, ctx.heightAccessor(), ctx.randomState());
            int floor = gen.getFirstOccupiedHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, ctx.heightAccessor(), ctx.randomState());
            if (floor < top || top <= gen.getSeaLevel()) return Optional.empty();      // not in water
            low = Math.min(low, top);
            high = Math.max(high, top);
            sum += top;
        }
        if (high - low > 9) return Optional.empty();                                   // not on a cliff
        BlockPos origin = new BlockPos(x0, Math.round(sum / 9f), z0);
        long seed = ctx.random().nextLong();
        return Optional.of(new GenerationStub(origin, b -> b.addPiece(new Maze(origin, seed))));
    }

    public static class Maze extends StructurePiece implements PieceBeardifierModifier {
        private final BlockPos origin;
        private final long seed;
        /** open[x][z][0]: you can walk from this cell to the next one east. [1]: to the next one south. */
        private boolean[][][] open;
        private final List<int[]> deadEnds = new ArrayList<>();

        Maze(BlockPos origin, long seed) {
            super(PIECE.get(), 0, new BoundingBox(origin.getX(), origin.getY() - 6, origin.getZ(),
                    origin.getX() + SIZE - 1, origin.getY() + HEIGHT + 5, origin.getZ() + SIZE - 1));
            this.origin = origin;
            this.seed = seed;
        }

        Maze(CompoundTag tag) {
            super(PIECE.get(), tag);
            this.origin = new BlockPos(tag.getIntOr("OX", 0), tag.getIntOr("OY", 0), tag.getIntOr("OZ", 0));
            this.seed = tag.getLongOr("Seed", 0L);
        }

        @Override
        protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
            tag.putInt("OX", origin.getX());
            tag.putInt("OY", origin.getY());
            tag.putInt("OZ", origin.getZ());
            tag.putLong("Seed", seed);
        }

        // The land should meet the maze at its floor, not at the bottom of its foundations.
        @Override public BoundingBox getBeardifierBox() {
            return new BoundingBox(boundingBox.minX(), origin.getY(), boundingBox.minZ(), boundingBox.maxX(), boundingBox.maxY(), boundingBox.maxZ());
        }
        @Override public TerrainAdjustment getTerrainAdjustment() { return TerrainAdjustment.BEARD_THIN; }
        @Override public int getBeardifierGroundLevelDelta() { return 1; }

        private static boolean arena(int cx, int cz) {
            return cx >= ARENA_FROM && cx <= ARENA_TO && cz >= ARENA_FROM && cz <= ARENA_TO;
        }

        /** Carves a random maze where every spot can be reached. The same seed always gives the same maze. */
        private void carve() {
            if (open != null) return;
            boolean[][][] o = new boolean[CELLS][CELLS][2];
            boolean[][] seen = new boolean[CELLS][CELLS];
            Random random = new Random(seed);
            for (int x = 0; x < CELLS; x++) for (int z = 0; z < CELLS; z++) if (arena(x, z)) {
                seen[x][z] = true;
                o[x][z][0] = x < ARENA_TO;
                o[x][z][1] = z < ARENA_TO;
            }
            Deque<int[]> path = new ArrayDeque<>();
            path.push(new int[]{CELLS / 2, CELLS - 1});
            seen[CELLS / 2][CELLS - 1] = true;
            boolean forward = true;
            while (!path.isEmpty()) {
                int[] c = path.peek();
                List<int[]> next = new ArrayList<>();
                for (int[] s : new int[][]{{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) {
                    int x = c[0] + s[0], z = c[1] + s[1];
                    if (x >= 0 && z >= 0 && x < CELLS && z < CELLS && !seen[x][z]) next.add(new int[]{x, z});
                }
                if (next.isEmpty()) {
                    if (forward && path.size() > 1) deadEnds.add(c);
                    forward = false;
                    path.pop();
                    continue;
                }
                forward = true;
                int[] n = next.get(random.nextInt(next.size()));
                join(o, c[0], c[1], n[0], n[1]);
                seen[n[0]][n[1]] = true;
                path.push(n);
            }
            // Two ways into the arena, both on the far side from the entrance.
            int mid = CELLS / 2;
            join(o, mid, ARENA_FROM - 1, mid, ARENA_FROM);
            join(o, random.nextBoolean() ? ARENA_FROM - 1 : ARENA_TO + 1, ARENA_FROM, random.nextBoolean() ? ARENA_FROM : ARENA_TO, ARENA_FROM);
            open = o;
        }

        private static void join(boolean[][][] o, int ax, int az, int bx, int bz) {
            if (Math.abs(ax - bx) + Math.abs(az - bz) != 1) return;
            o[Math.min(ax, bx)][Math.min(az, bz)][ax != bx ? 0 : 1] = true;
        }

        /** Is there a wall at this spot? Spots are counted from the maze's corner. */
        private boolean wall(int x, int z) {
            boolean lineX = x % 3 == 0, lineZ = z % 3 == 0;
            if (!lineX && !lineZ) return false;
            int cx = x / 3, cz = z / 3;
            if (x == 0 || z == 0 || x == SIZE - 1 || z == SIZE - 1) return !(z == SIZE - 1 && cx == CELLS / 2 && !lineX);     // the entrance
            if (lineX && lineZ) return !(arena(cx, cz) && arena(cx - 1, cz - 1));
            return lineX ? !open[cx - 1][cz][0] : !open[cx][cz - 1][1];
        }

        @Override
        public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random,
                                BoundingBox area, ChunkPos chunk, BlockPos reference) {
            carve();
            BlockState bricks = Content.MARBLE_BRICKS.get().defaultBlockState(), marble = Content.MARBLE.get().defaultBlockState(),
                    pillar = Content.MARBLE_PILLAR.get().defaultBlockState(), slab = Content.ROOF_TILE_SLAB.get().defaultBlockState(),
                    air = Blocks.AIR.defaultBlockState();
            BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
            for (int x = 0; x < SIZE; x++) for (int z = 0; z < SIZE; z++) {
                int wx = origin.getX() + x, wz = origin.getZ() + z;
                if (wx < area.minX() || wx > area.maxX() || wz < area.minZ() || wz > area.maxZ()) continue;
                boolean wall = wall(x, z), inArena = x > ARENA_FROM * 3 && x < ARENA_TO * 3 + 3 && z > ARENA_FROM * 3 && z < ARENA_TO * 3 + 3;
                boolean corner = x % 3 == 0 && z % 3 == 0;
                int y = origin.getY();
                // Fill in any gap under the floor.
                for (int d = 1; d <= 12; d++) {
                    at.set(wx, y - d, wz);
                    if (level.getBlockState(at).isSolidRender()) break;
                    level.setBlock(at, bricks, 2);
                }
                Random spot = new Random(seed ^ (x * 341873128712L + z * 132897987541L));
                level.setBlock(at.set(wx, y, wz), spot.nextInt(6) == 0 ? Blocks.MOSSY_COBBLESTONE.defaultBlockState() : inArena ? marble : bricks, 2);
                for (int h = 1; h <= HEIGHT + 5; h++) {
                    BlockState put = air;
                    if (wall && h <= HEIGHT) put = corner ? pillar : spot.nextInt(14) == 0 ? Blocks.MOSSY_STONE_BRICKS.defaultBlockState() : bricks;
                    else if (!inArena && h == HEIGHT) put = (x + z) % 7 == 0 ? Blocks.SEA_LANTERN.defaultBlockState() : bricks;
                    else if (!inArena && h == HEIGHT + 1) put = slab;
                    level.setBlock(at.set(wx, y + h, wz), put, 2);
                }
            }
            // Four pillars in the arena: good cover, and good for the Minotaur to run into.
            for (int px : new int[]{ARENA_FROM * 3 + 4, ARENA_TO * 3 - 1}) for (int pz : new int[]{ARENA_FROM * 3 + 4, ARENA_TO * 3 - 1}) {
                for (int h = 1; h <= 4; h++) put(level, area, px, h, pz, pillar);
                put(level, area, px, 5, pz, Blocks.SEA_LANTERN.defaultBlockState());
            }
            for (int i = 0; i < Math.min(4, deadEnds.size()); i++) {
                int[] c = deadEnds.get(i);
                createChest(level, area, random, origin.getX() + c[0] * 3 + 1, origin.getY() + 1, origin.getZ() + c[1] * 3 + 1, LOOT);
            }
            BlockPos middle = origin.offset(SIZE / 2, 1, SIZE / 2);
            if (area.isInside(middle)) {
                Minotaur boss = Content.MINOTAUR.get().create(level.getLevel(), EntitySpawnReason.STRUCTURE);
                if (boss != null) {
                    boss.snapTo(middle.getX() + 0.5, middle.getY(), middle.getZ() + 0.5, 0, 0);
                    boss.finalizeSpawn(level, level.getCurrentDifficultyAt(middle), EntitySpawnReason.STRUCTURE, null);
                    level.addFreshEntityWithPassengers(boss);
                }
            }
        }

        private void put(WorldGenLevel level, BoundingBox area, int x, int h, int z, BlockState state) {
            BlockPos at = origin.offset(x, h, z);
            if (area.isInside(at)) level.setBlock(at, state, 2);
        }
    }
}
