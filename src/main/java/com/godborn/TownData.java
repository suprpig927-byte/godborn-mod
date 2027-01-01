package com.godborn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

/** Remembers which ruined towns have been saved, and rebuilds them one building at a time. */
public final class TownData extends SavedData {
    private static final int TICKS_PER_BUILDING = 100;
    /** A job with this name mends a stretch of road, described by its "people" text. */
    private static final String ROAD = "road";

    private record Job(BlockPos at, String building, String people, String god) {
        static final Codec<Job> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("at").forGetter(Job::at),
                Codec.STRING.fieldOf("building").forGetter(Job::building),
                Codec.STRING.fieldOf("people").forGetter(Job::people),
                Codec.STRING.fieldOf("god").forGetter(Job::god)
        ).apply(i, Job::new));
    }

    private record Site(BlockPos center, String name, List<Job> left) {
        static final Codec<Site> CODEC = RecordCodecBuilder.create(i -> i.group(
                BlockPos.CODEC.fieldOf("center").forGetter(Site::center),
                Codec.STRING.fieldOf("name").forGetter(Site::name),
                Job.CODEC.listOf().fieldOf("left").forGetter(Site::left)
        ).apply(i, (c, n, l) -> new Site(c, n, new ArrayList<>(l))));
    }

    private static final Codec<TownData> CODEC = RecordCodecBuilder.create(i -> i.group(
            BlockPos.CODEC.listOf().fieldOf("saved").forGetter(d -> List.copyOf(d.saved)),
            Site.CODEC.listOf().fieldOf("sites").forGetter(d -> d.sites)
    ).apply(i, TownData::new));
    private static final SavedDataType<TownData> TYPE = new SavedDataType<>(Godborn.id("towns"), TownData::new, CODEC);

    private final Set<BlockPos> saved;
    private final List<Site> sites;

    private TownData() { this(List.of(), List.of()); }

    private TownData(List<BlockPos> saved, List<Site> sites) {
        this.saved = new HashSet<>(saved);
        this.sites = new ArrayList<>(sites);
    }

    static TownData of(ServerLevel level) { return level.getDataStorage().computeIfAbsent(TYPE); }

    // ------------------------------------------------------------------ finding towns

    public record Here(Town town, God god, BlockPos center, boolean alive) {}

    /** The town around this spot, or null. */
    static Here at(ServerLevel level, BlockPos pos) {
        StructureStart start = level.structureManager().getStructureWithPieceAt(pos, s -> s.value() instanceof Town);
        if (start == null || !(start.getStructure() instanceof Town town)) return null;
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof Town.Building b) return new Here(town, b.info.god(), b.info.center(), !town.ruined || of(level).saved.contains(b.info.center()));
        }
        return null;
    }

    private static final Map<UUID, BlockPos> LAST = new ConcurrentHashMap<>();

    /** Called every couple of seconds: greets players who walk into a town. */
    static void visit(ServerPlayer p) {
        Here here = at(p.level(), p.blockPosition());
        if (here == null) return;                       // walking between buildings doesn't count as leaving
        if (here.center.equals(LAST.put(p.getUUID(), here.center))) return;
        Component line = here.alive
                ? Component.literal(here.town.title() + ", watched over by " + here.god.title).withStyle(ChatFormatting.GOLD)
                : Component.literal("The ruins of " + here.town.title()).withStyle(ChatFormatting.RED);
        p.sendOverlayMessage(line);
    }

    static void forget(ServerPlayer p) { LAST.remove(p.getUUID()); }

    // ------------------------------------------------------------------ saving a ruined town

    /** The monster is dead: start rebuilding, from the middle of town outwards. */
    static void save(ServerLevel level, BlockPos center) {
        TownData data = of(level);
        if (data.saved.contains(center)) return;
        // The square can sit a little above or below the middle's own height on a slope, so look up and down for it.
        StructureStart start = null;
        for (int i = 0; i < 24 && start == null; i++) {
            start = level.structureManager().getStructureWithPieceAt(center.above(i % 2 == 0 ? i : -i), s -> s.value() instanceof Town t && t.ruined);
        }
        if (start == null || !(start.getStructure() instanceof Town town)) return;
        List<Job> jobs = new ArrayList<>();
        for (StructurePiece piece : start.getPieces()) {
            if (piece instanceof Town.Building b) jobs.add(new Job(b.templatePosition(), b.id(), b.info.people(), b.info.god().id()));
            else if (piece instanceof Town.Road r && r.tops().length > 0) jobs.add(new Job(new BlockPos(r.box().minX(), r.box().minY(), r.box().minZ()), ROAD, writeRoad(r), ""));
        }
        jobs.sort(Comparator.comparingDouble(j -> j.at.distSqr(center)));
        data.saved.add(center);
        data.sites.add(new Site(center, town.title(), jobs));
        data.setDirty();
        tell(level, center, Component.literal("You saved " + town.title() + "! The townsfolk are coming back to rebuild.").withStyle(ChatFormatting.GOLD));
    }

    private static void tell(ServerLevel level, BlockPos center, Component message) {
        for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(center) < 160 * 160) p.sendSystemMessage(message);
    }

    static void tick(ServerLevel level) {
        long time = level.getGameTime();
        if (time % 20 != 0) return;
        boolean roads = time % TICKS_PER_BUILDING != 0;                 // roads go quicker, in between the buildings
        TownData data = of(level);
        for (Site site : List.copyOf(data.sites)) {
            // Only where somebody is around to see it.
            Job next = null;
            for (Job j : site.left) if (j.building.equals(ROAD) == roads && ready(level, j)) {
                next = j;
                break;
            }
            if (next != null) {
                if (roads) mendRoad(level, next);
                else build(level, site.center, next);
                site.left.remove(next);
                data.setDirty();
            }
            if (site.left.isEmpty()) {
                data.sites.remove(site);
                data.setDirty();
                tell(level, site.center, Component.literal(site.name + " is whole again.").withStyle(ChatFormatting.GREEN));
                for (ServerPlayer p : level.players()) if (p.blockPosition().distSqr(site.center) < 160 * 160) Progress.addFavor(p, 150);
            }
        }
    }

    private static String writeRoad(Town.Road r) {
        StringBuilder b = new StringBuilder().append(r.alongX() ? 1 : 0).append(' ').append(r.box().maxX()).append(' ').append(r.box().maxZ());
        for (int top : r.tops()) b.append(' ').append(top);
        return b.toString();
    }

    private static void mendRoad(ServerLevel level, Job j) {
        int[] n = Arrays.stream(j.people.split(" ")).mapToInt(Integer::parseInt).toArray();
        BoundingBox box = new BoundingBox(j.at.getX(), j.at.getY(), j.at.getZ(), n[1], j.at.getY(), n[2]);
        int[] tops = Arrays.copyOfRange(n, 3, n.length);
        Town.Road.mend(level, box, n[0] == 1, tops);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, (box.minX() + box.maxX()) / 2.0, tops[0] / 2.0 + 1.5, (box.minZ() + box.maxZ()) / 2.0, 12, 2, 0.3, 2, 0);
        level.levelEvent(2001, new BlockPos((box.minX() + box.maxX()) / 2, tops[0] / 2 + 1, (box.minZ() + box.maxZ()) / 2), net.minecraft.world.level.block.Block.getId(Content.PAVING.get().defaultBlockState()));
    }

    private static boolean ready(ServerLevel level, Job j) {
        if (j.building.equals(ROAD)) return level.isLoaded(j.at) && level.isLoaded(j.at.offset(6, 0, 6));
        Vec3i size = level.getStructureTemplateManager().getOrEmpty(Identifier.parse(j.building)).getSize();
        return level.isLoaded(j.at) && level.isLoaded(j.at.offset(size.getX(), 0, 0)) && level.isLoaded(j.at.offset(0, 0, size.getZ()))
                && level.isLoaded(j.at.offset(size.getX(), 0, size.getZ()));
    }

    private static void build(ServerLevel level, BlockPos center, Job j) {
        God god = God.byId(j.god).orElse(God.ATHENA);
        var template = level.getStructureTemplateManager().getOrEmpty(Identifier.parse(j.building));
        var info = new Town.Info(false, 0, god, center, j.people);
        template.placeInWorld(level, j.at, j.at, info.settings(j.building), level.getRandom(), 2);
        BlockPos middle = j.at.offset(template.getSize().getX() / 2, 2, template.getSize().getZ() / 2);
        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, middle.getX(), middle.getY(), middle.getZ(), 60, template.getSize().getX() / 2.5, 2, template.getSize().getZ() / 2.5, 0);
        level.playSound(null, middle, SoundEvents.ANVIL_USE, SoundSource.BLOCKS, 0.6f, 1.2f);
        for (String person : j.people.split(" ")) if (!person.isEmpty() && !person.startsWith("!")) Townsfolk.settle(level, j.at, person, god, center);
    }
}
