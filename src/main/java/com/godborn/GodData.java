package com.godborn;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Everything Godborn remembers about a player. It never changes in place: each "with" method makes a new copy to store.
 *
 * @param god       id of your godly parent, or "" before you've chosen
 * @param favor     favor earned towards the next level
 * @param ready     game time each of your two powers is ready again
 * @param buffUntil game time your War Cry or Aegis runs out
 */
public record GodData(String god, int level, int favor, int points, Map<String, Integer> skills, List<Long> ready, long buffUntil) {
    public static final GodData EMPTY = new GodData("", 1, 0, 0, Map.of(), List.of(0L, 0L), 0L);

    public static final MapCodec<GodData> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
            Codec.STRING.fieldOf("god").forGetter(GodData::god),
            Codec.INT.fieldOf("level").forGetter(GodData::level),
            Codec.INT.fieldOf("favor").forGetter(GodData::favor),
            Codec.INT.fieldOf("points").forGetter(GodData::points),
            Codec.unboundedMap(Codec.STRING, Codec.INT).fieldOf("skills").forGetter(GodData::skills),
            Codec.LONG.listOf().optionalFieldOf("ready", List.of(0L, 0L)).forGetter(GodData::ready),
            Codec.LONG.optionalFieldOf("buff_until", 0L).forGetter(GodData::buffUntil)
    ).apply(i, GodData::new));

    public static final StreamCodec<RegistryFriendlyByteBuf, GodData> STREAM_CODEC = StreamCodec.of(
            (RegistryFriendlyByteBuf buf, GodData d) -> {
                buf.writeUtf(d.god);
                buf.writeVarInt(d.level);
                buf.writeVarInt(d.favor);
                buf.writeVarInt(d.points);
                buf.writeVarInt(d.skills.size());
                d.skills.forEach((k, v) -> {
                    buf.writeUtf(k);
                    buf.writeVarInt(v);
                });
                buf.writeLong(d.ready.get(0));
                buf.writeLong(d.ready.get(1));
                buf.writeLong(d.buffUntil);
            },
            buf -> {
                String god = buf.readUtf();
                int level = buf.readVarInt(), favor = buf.readVarInt(), points = buf.readVarInt(), n = buf.readVarInt();
                Map<String, Integer> skills = new HashMap<>();
                for (int j = 0; j < n; j++) skills.put(buf.readUtf(), buf.readVarInt());
                long a = buf.readLong(), b = buf.readLong();
                return new GodData(god, level, favor, points, skills, List.of(a, b), buf.readLong());
            });

    public static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, Godborn.MODID);

    /** Saved with the player, kept through death, and sent to their client. */
    public static final Supplier<AttachmentType<GodData>> TYPE = ATTACHMENTS.register("data",
            () -> AttachmentType.builder(() -> EMPTY).serialize(CODEC).copyOnDeath().sync(STREAM_CODEC).build());

    public GodData {
        skills = Map.copyOf(skills);
        ready = ready.size() == 2 ? List.copyOf(ready) : List.of(0L, 0L);
    }

    public static GodData of(Player p) { return p.getData(TYPE); }

    public void save(Player p) { p.setData(TYPE, this); }

    /** Your godly parent, or null before you've chosen. */
    public God parent() { return God.byId(god).orElse(null); }

    public boolean is(God g) { return g.id().equals(god); }

    public int rank(Skill s) { return skills.getOrDefault(s.id(), 0); }

    public int spent() {
        int t = 0;
        for (int v : skills.values()) t += v;
        return t;
    }

    public boolean open(Skill s) { return s.parent() == null || rank(s.parent()) >= Skill.NEEDED; }

    public boolean canBuy(Skill s) { return !god.isEmpty() && points > 0 && open(s) && rank(s) < s.max; }

    public GodData withGod(God g) { return new GodData(g.id(), level, favor, points, skills, List.of(0L, 0L), 0L); }

    public GodData withProgress(int level, int favor, int points) { return new GodData(god, level, favor, points, skills, ready, buffUntil); }

    public GodData withSkills(Map<String, Integer> skills, int points) { return new GodData(god, level, favor, points, skills, ready, buffUntil); }

    public GodData withReady(int slot, long time) {
        return new GodData(god, level, favor, points, skills, slot == 0 ? List.of(time, ready.get(1)) : List.of(ready.get(0), time), buffUntil);
    }

    public GodData withBuff(long until) { return new GodData(god, level, favor, points, skills, ready, until); }
}
