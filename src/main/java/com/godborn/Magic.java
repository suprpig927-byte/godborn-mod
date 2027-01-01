package com.godborn;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.BonemealSource;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.StemBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.portal.TeleportTransition;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;

/** Powers and blessings of Hera, Demeter, Apollo, Artemis, Aphrodite, Hermes, Dionysus and Hestia, and everything that lasts a while. */
public final class Magic {
    private Magic() {}

    static final String ARROW = "godborn_arrow";

    /** A monster that's fighting for someone. */
    private record Charmed(Mob mob, UUID owner, long until) {}
    private static final Map<UUID, Charmed> CHARMED = new HashMap<>();

    private enum Kind { HEARTH, WARD, ARROWS }
    /** Something happening in one place for a while. */
    private record Spot(Kind kind, ServerLevel level, Vec3 at, UUID owner, long until, float power) {}
    private static final List<Spot> SPOTS = new ArrayList<>();
    /** When each child of Hestia was last near a fire. */
    private static final Map<UUID, Long> WARM = new HashMap<>();

    static void clear() {
        CHARMED.clear();
        SPOTS.clear();
        WARM.clear();
    }

    // ------------------------------------------------------------------ powers

    static boolean cast(ServerPlayer p, Ability a, float power) {
        ServerLevel level = p.level();
        long now = level.getGameTime();
        switch (a) {
            case ROYAL_DECREE -> {
                for (LivingEntity e : Powers.cone(p, 11, 0.5)) {
                    Powers.hurt(p, e, 5 * power);
                    Gifts.hold(p, e, Gifts.tough(e) ? 30 : 70);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 1), p);
                    Gifts.trail(level, e.position().add(0, e.getBbHeight() + 2, 0), e.position().add(0, e.getBbHeight(), 0), ParticleTypes.GLOW, 0.15);
                }
                Powers.fan(p, 10, ParticleTypes.GLOW, 4);
                Powers.sound(p, SoundEvents.BELL_BLOCK, 1.5f, 0.6f);
            }
            case SACRED_BOND -> {
                for (ServerPlayer f : Gifts.friends(p, 14)) {
                    f.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1), p);
                    if (f != p) Gifts.trail(level, p.getBoundingBox().getCenter(), f.getBoundingBox().getCenter(), ParticleTypes.GLOW, 0.05);
                    Powers.particles(f, ParticleTypes.GLOW, 30, 0.5, 0.05);
                }
                Powers.sound(p, SoundEvents.BEACON_ACTIVATE, 1f, 1.3f);
            }
            case GRASPING_ROOTS -> {
                Vec3 at = Powers.aim(p, 26);
                for (LivingEntity e : Powers.near(p, at, 4.5)) {
                    Powers.hurt(p, e, 6 * power);
                    Gifts.hold(p, e, Gifts.tough(e) ? 40 : 90);
                }
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), at.x, at.y + 0.5, at.z, 200, 2.2, 0.6, 2.2, 0.15);
                level.playSound(null, BlockPos.containing(at), SoundEvents.CAVE_VINES_PICK_BERRIES, p.getSoundSource(), 1.6f, 0.6f);
            }
            case HARVEST_FEAST -> {
                for (ServerPlayer f : Gifts.friends(p, 12)) {
                    f.heal(6 * power);
                    f.getFoodData().eat(8, 0.6f);
                    Powers.particles(f, ParticleTypes.HAPPY_VILLAGER, 20, 0.5, 0.05);
                }
                for (BlockPos at : BlockPos.betweenClosed(p.blockPosition().offset(-8, -2, -8), p.blockPosition().offset(8, 3, 8))) {
                    for (int i = 0; i < 5; i++) {
                        BlockState s = level.getBlockState(at);
                        if (!crop(s) || !(s.getBlock() instanceof BonemealableBlock b) || !b.isValidBonemealTarget(level, at, s, BonemealSource.INTERACTION)) break;
                        b.performBonemeal(level, level.getRandom(), at.immutable(), s, BonemealSource.INTERACTION);
                        level.sendParticles(ParticleTypes.HAPPY_VILLAGER, at.getX() + 0.5, at.getY() + 0.6, at.getZ() + 0.5, 2, 0.3, 0.2, 0.3, 0);
                    }
                }
                Powers.sound(p, SoundEvents.BONE_MEAL_USE, 1.5f, 0.8f);
            }
            case SUNBEAM -> {
                Vec3 eye = p.getEyePosition(), end = Powers.look(p, 28).getLocation();
                for (LivingEntity e : Powers.near(p, p.position(), 30)) {
                    if (e.getBoundingBox().inflate(0.8).clip(eye, end).isEmpty()) continue;
                    Powers.hurt(p, e, (e.is(net.minecraft.tags.EntityTypeTags.UNDEAD) ? 12 : 8) * power);
                    e.igniteForSeconds(5);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0), p);
                }
                Gifts.trail(level, eye.subtract(0, 0.3, 0), end, ParticleTypes.FLAME, 0.1);
                Gifts.trail(level, eye.subtract(0, 0.3, 0), end, ParticleTypes.END_ROD, 0.04);
                Powers.sound(p, SoundEvents.BEACON_POWER_SELECT, 1.2f, 1.7f);
            }
            case HEALING_HYMN -> {
                for (ServerPlayer f : Gifts.friends(p, 14)) {
                    f.heal(4 * power);
                    f.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1), p);
                    Powers.particles(f, ParticleTypes.NOTE, 10, 0.6, 1);
                }
                for (float pitch : new float[]{1f, 1.26f, 1.5f, 2f}) Powers.sound(p, SoundEvents.NOTE_BLOCK_HARP.value(), 1.5f, pitch);
            }
            case ARROW_STORM -> {
                SPOTS.add(new Spot(Kind.ARROWS, level, Powers.aim(p, 32), p.getUUID(), now + 40, power));
                Powers.sound(p, SoundEvents.ARROW_SHOOT, 1.2f, 0.6f);
            }
            case HUNTING_HOUNDS -> {
                for (int i = -1; i <= 1; i++) {
                    Mob m = Allies.summon(p, EntityTypes.WOLF, i == 0 ? p.position() : Powers.beside(p, i), 600, "Hound");
                    if (m == null) continue;
                    var bite = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE);
                    if (bite != null) bite.setBaseValue(5 * power);
                    var health = m.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
                    if (health != null) health.setBaseValue(24);
                    Allies.toughen(m, power);
                    Powers.particles(m, ParticleTypes.END_ROD, 15, 0.4, 0.05);
                }
                Powers.sound(p, SoundEvents.ALLAY_AMBIENT_WITH_ITEM, 1f, 0.6f);
            }
            case CHARM -> {
                List<LivingEntity> foes = new ArrayList<>(Powers.cone(p, 14, 0.45));
                foes.removeIf(e -> !(e instanceof Mob));
                if (foes.isEmpty()) return nobody(p);
                foes.sort(Comparator.comparingDouble(p::distanceToSqr));
                for (LivingEntity e : foes.subList(0, Math.min(3, foes.size()))) charm(p, (Mob) e, Math.round(200 * Math.min(1.5f, power)));
            }
            case HEARTSTRINGS -> {
                LivingEntity e = pick(p, 24, x -> x != p);
                if (e == null) return nobody(p);
                pull(e, p.position(), Gifts.tough(e) ? 0.5 : 1.6);
                Gifts.trail(level, p.getBoundingBox().getCenter(), e.getBoundingBox().getCenter(), ParticleTypes.HEART, 0.02);
                if (Powers.canHit(p, e)) Powers.hurt(p, e, 5 * power);
                else e.heal(6 * power);
                Powers.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.5f);
            }
            case QUICKSILVER -> {
                for (LivingEntity e : Powers.near(p, p.position(), 14)) if (Powers.hostile(e) || e instanceof Player) e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, Math.round(100 * Math.min(1.5f, power)), Gifts.tough(e) ? 1 : 3), p);
                p.addEffect(new MobEffectInstance(MobEffects.SPEED, 100, 3), p);
                p.addEffect(new MobEffectInstance(MobEffects.HASTE, 100, 2), p);
                Gifts.ring(p, 3, ParticleTypes.CLOUD, 30);
                Powers.sound(p, SoundEvents.BREEZE_JUMP, 1f, 1.8f);
            }
            case TRICKSTER_SWAP -> {
                LivingEntity e = pick(p, 24, x -> x != p);
                if (e == null) return nobody(p);
                Vec3 mine = p.position(), theirs = e.position();
                Powers.particles(p, ParticleTypes.POOF, 20, 0.4, 0.05);
                Powers.particles(e, ParticleTypes.POOF, 20, 0.4, 0.05);
                p.teleportTo(theirs.x, theirs.y, theirs.z);
                e.teleportTo(mine.x, mine.y, mine.z);
                p.fallDistance = 0;
                if (Powers.canHit(p, e)) {
                    Powers.hurt(p, e, 5 * power);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 80, 0), p);
                    Gifts.hold(p, e, Gifts.tough(e) ? 20 : 40);
                }
                Powers.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 1.6f);
            }
            case VINE_LASH -> {
                for (LivingEntity e : Powers.cone(p, 11, 0.5)) {
                    Powers.hurt(p, e, 6 * power);
                    pull(e, p.position(), Gifts.tough(e) ? 0.4 : 0.9);
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), p);
                    Gifts.trail(level, p.getEyePosition().subtract(0, 0.6, 0), e.getBoundingBox().getCenter(), new BlockParticleOption(ParticleTypes.BLOCK, Blocks.VINE.defaultBlockState()), 0.08);
                }
                Powers.fan(p, 9, ParticleTypes.WITCH, 3);
                Powers.sound(p, SoundEvents.CAVE_VINES_PICK_BERRIES, 1.5f, 0.6f);
            }
            case GRAND_REVEL -> {
                for (LivingEntity e : Powers.near(p, p.position(), 11)) {
                    if (!Powers.hostile(e)) continue;
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 160, 2), p);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 160, 1), p);
                }
                for (ServerPlayer f : Gifts.friends(p, 12)) {
                    f.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, power > 1.4f ? 1 : 0), p);
                    f.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 0), p);
                    Powers.particles(f, ParticleTypes.NOTE, 8, 0.6, 1);
                }
                for (int r = 2; r <= 10; r += 2) Gifts.ring(p, r, ParticleTypes.WITCH, r * 8);
                Powers.sound(p, SoundEvents.NOTE_BLOCK_FLUTE.value(), 1.5f, 1f);
                Powers.sound(p, SoundEvents.GENERIC_DRINK.value(), 1f, 0.8f);
            }
            case HEARTHFIRE -> hearth(p, 240, false);
            case HOMECOMING -> {
                if (p.getLastHurtByMob() != null && p.tickCount - p.getLastHurtByMobTimestamp() < 120) {
                    p.sendOverlayMessage(Component.literal("You can't go home in the middle of a fight.").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                TeleportTransition home = p.findRespawnPositionAndUseSpawnBlock(false, TeleportTransition.DO_NOTHING);
                List<ServerPlayer> party = new ArrayList<>(Gifts.friends(p, 5));
                for (ServerPlayer f : party) {
                    if (f != p && !f.isShiftKeyDown()) continue;
                    Powers.particles(f, ParticleTypes.FLAME, 50, 0.4, 0.05);
                    f.stopRiding();
                    f.teleport(home);
                    f.fallDistance = 0;
                    Powers.particles(f, ParticleTypes.FLAME, 50, 0.4, 0.05);
                }
                Powers.sound(p, SoundEvents.FIRECHARGE_USE, 1f, 0.6f);
            }
            default -> { return false; }
        }
        return true;
    }

    private static boolean nobody(ServerPlayer p) {
        p.sendOverlayMessage(Component.literal("There's nobody there.").withStyle(ChatFormatting.GRAY));
        return false;
    }

    /** The creature you're looking at, or null. */
    static LivingEntity pick(ServerPlayer p, double range, Predicate<LivingEntity> ok) {
        Vec3 eye = p.getEyePosition();
        var wall = Powers.look(p, range);
        Vec3 end = wall.getType() == HitResult.Type.MISS ? eye.add(p.getLookAngle().scale(range)) : wall.getLocation();
        return p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1.5), e -> e != p && e.isAlive() && !e.isSpectator() && ok.test(e)
                && e.getBoundingBox().inflate(0.5).clip(eye, end).isPresent()).stream().min(Comparator.comparingDouble(p::distanceToSqr)).orElse(null);
    }

    static void pull(LivingEntity e, Vec3 to, double strength) {
        Vec3 way = to.subtract(e.position());
        double far = way.horizontalDistance();
        if (far < 1.5) return;
        Powers.push(e, way.multiply(1, 0, 1).normalize().scale(Math.min(strength, far * 0.2)).add(0, 0.3, 0));
    }

    // ------------------------------------------------------------------ charmed monsters

    /** Bosses don't fall in love, but it does distract them. */
    static void charm(ServerPlayer p, Mob m, int ticks) {
        Powers.particles(m, ParticleTypes.HEART, 10, 0.5, 0);
        Powers.sound(m, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.7f);
        if (Gifts.tough(m)) {
            Gifts.hold(p, m, 50);
            m.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 0), p);
            return;
        }
        CHARMED.put(m.getUUID(), new Charmed(m, p.getUUID(), p.level().getGameTime() + ticks));
        m.setTarget(null);
    }

    static void onTarget(LivingChangeTargetEvent e) {
        if (CHARMED.containsKey(e.getEntity().getUUID()) && e.getNewAboutToBeSetTarget() instanceof Player) e.setCanceled(true);
    }

    // ------------------------------------------------------------------ places

    /** A fire of home: it heals friends and burns monsters, or keeps them out. */
    static void hearth(ServerPlayer p, int ticks, boolean ward) {
        long now = p.level().getGameTime();
        SPOTS.add(new Spot(ward ? Kind.WARD : Kind.HEARTH, p.level(), p.position(), p.getUUID(), now + ticks, Powers.strength(p, GodData.of(p))));
        Powers.sound(p, SoundEvents.FIRECHARGE_USE, 1f, 0.6f);
    }

    static void tick(ServerLevel level) {
        long now = level.getGameTime();
        SPOTS.removeIf(s -> s.level == level && now >= s.until);
        for (Spot s : List.copyOf(SPOTS)) if (s.level == level && level.getServer().getPlayerList().getPlayer(s.owner) instanceof ServerPlayer p) tick(s, p, now);
        if (now % 10 != 0) return;
        CHARMED.values().removeIf(c -> c.mob.level() == level && (now >= c.until || !c.mob.isAlive() || c.mob.isRemoved()));
        for (Charmed c : List.copyOf(CHARMED.values())) {
            if (c.mob.level() != level) continue;
            level.sendParticles(ParticleTypes.HEART, c.mob.getX(), c.mob.getY() + c.mob.getBbHeight() + 0.3, c.mob.getZ(), 1, 0.2, 0.1, 0.2, 0);
            LivingEntity t = c.mob.getTarget();
            if (t != null && t.isAlive() && !(t instanceof Player) && !CHARMED.containsKey(t.getUUID())) continue;
            c.mob.setTarget(level.getEntitiesOfClass(LivingEntity.class, c.mob.getBoundingBox().inflate(16), e -> e != c.mob && e.isAlive() && !(e instanceof Player) && Powers.hostile(e) && !CHARMED.containsKey(e.getUUID()) && !Allies.isAlly(e))
                    .stream().min(Comparator.comparingDouble(c.mob::distanceToSqr)).orElse(null));
        }
    }

    private static void tick(Spot s, ServerPlayer p, long now) {
        ServerLevel level = s.level;
        if (s.kind == Kind.ARROWS) {
            for (int i = 0; i < 4; i++) {
                double a = level.getRandom().nextDouble() * Math.PI * 2, r = Math.sqrt(level.getRandom().nextDouble()) * 4.5, x = s.at.x + Math.cos(a) * r, z = s.at.z + Math.sin(a) * r;
                for (int y = 0; y < 6; y++) level.sendParticles(ParticleTypes.END_ROD, x, s.at.y + 0.3 + y * 0.35, z, 1, 0, 0, 0, 0);
                level.sendParticles(ParticleTypes.CRIT, x, s.at.y + 0.2, z, 3, 0.1, 0.1, 0.1, 0.2);
            }
            if (now % 10 == 0) {
                for (LivingEntity e : Powers.near(p, s.at, 4.8)) Powers.hurt(p, e, 3.5f * s.power);
                level.playSound(null, BlockPos.containing(s.at), SoundEvents.ARROW_HIT, p.getSoundSource(), 1f, 1.3f);
            }
            return;
        }
        boolean ward = s.kind == Kind.WARD;
        double radius = 6;
        if (now % 4 == 0) {
            for (int i = 0; i < 20; i++) {
                double a = (i + now % 16 / 16.0) * Math.PI / 10;
                level.sendParticles(ward && i % 2 == 0 ? ParticleTypes.END_ROD : ParticleTypes.FLAME, s.at.x + Math.cos(a) * radius, s.at.y + 0.2, s.at.z + Math.sin(a) * radius, 1, 0.05, 0.1, 0.05, 0.005);
            }
            level.sendParticles(ParticleTypes.FLAME, s.at.x, s.at.y + 0.4, s.at.z, 8, 0.2, 0.3, 0.2, 0.01);
        }
        for (LivingEntity e : Powers.near(p, s.at, radius + 0.5)) {
            if (!Powers.hostile(e)) continue;
            if (ward) Powers.knock(e, s.at, Gifts.tough(e) ? 0.35 : 0.6, 0.1);
            else if (now % 20 == 0) {
                Powers.hurt(p, e, 2.5f * s.power);
                e.igniteForSeconds(3);
            }
        }
        if (now % 20 == 0) for (ServerPlayer f : Gifts.friends(p, 64)) if (f.distanceToSqr(s.at) < radius * radius) f.heal(ward ? 0.5f : 1.5f);
    }

    // ------------------------------------------------------------------ blessings

    private static boolean crop(BlockState s) { return s.getBlock() instanceof CropBlock || s.getBlock() instanceof StemBlock; }

    static boolean byHearth(ServerPlayer p) { return WARM.getOrDefault(p.getUUID(), 0L) > p.level().getGameTime(); }

    /** Every tick, for a player with a god. */
    static void tick(ServerPlayer p, GodData d) {
        ServerLevel level = p.level();
        switch (d.parent()) {
            case DEMETER -> {
                if (p.tickCount % 20 == 0) for (int i = 0; i < 14; i++) {
                    BlockPos at = p.blockPosition().offset(p.getRandom().nextInt(17) - 8, p.getRandom().nextInt(4) - 2, p.getRandom().nextInt(17) - 8);
                    BlockState s = level.getBlockState(at);
                    if (crop(s)) for (int k = 0; k < 4; k++) level.getBlockState(at).randomTick(level, at, level.getRandom());
                }
                if (p.tickCount % 900 == 0 && p.getFoodData().getFoodLevel() < 20) p.getFoodData().eat(1, 0.5f);
            }
            case DIONYSUS -> {
                if (p.tickCount % 10 == 0) {
                    p.removeEffect(MobEffects.POISON);
                    p.removeEffect(MobEffects.NAUSEA);
                }
            }
            case HESTIA -> {
                if (p.tickCount % 40 != 0) return;
                BlockPos at = p.blockPosition();
                boolean fire = false;
                for (BlockPos q : BlockPos.betweenClosed(at.offset(-8, -3, -8), at.offset(8, 3, 8))) if (CampfireBlock.isLitCampfire(level.getBlockState(q))) { fire = true; break; }
                if (!fire) return;
                WARM.put(p.getUUID(), level.getGameTime() + 60);
                for (ServerPlayer f : Gifts.friends(p, 10)) if (f.getHealth() < f.getMaxHealth()) f.heal(1);
            }
            default -> {}
        }
    }

    static boolean nearHera(ServerPlayer p) {
        if (GodData.of(p).is(God.HERA)) return true;
        for (ServerPlayer f : Gifts.friends(p, 12)) if (GodData.of(f).is(God.HERA)) return true;
        return false;
    }

    /** True if Aphrodite's charm or her mirror stops this hit. */
    static boolean spared(ServerPlayer p, GodData d, DamageSource source, float amount) {
        if (!d.is(God.APHRODITE) || !(source.getEntity() instanceof LivingEntity by) || by == p) return false;
        if (Gifts.mirrored(p) && !Powers.powerDamage) {
            Powers.hurt(p, by, amount);
            Powers.particles(p, ParticleTypes.END_ROD, 12, 0.4, 0.1);
            return true;
        }
        if (p.getRandom().nextFloat() >= (Gifts.relic(p, Gift.MIRROR_OF_APHRODITE) ? 0.3f : 0.15f)) return false;
        Powers.particles(by, ParticleTypes.HEART, 3, 0.3, 0);
        return true;
    }

    /** Children of Dionysus heal when they eat or drink. */
    static void onEat(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !GodData.of(p).is(God.DIONYSUS)) return;
        if (e.getItem().has(DataComponents.FOOD) || e.getItem().has(DataComponents.POTION_CONTENTS)) p.heal(4);
    }
}
