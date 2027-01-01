package com.godborn;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** What each god's powers do. */
public final class Powers {
    private Powers() {}

    /** True while a power is dealing damage, so weapon bonuses don't also apply to it. */
    static boolean powerDamage;

    /** Players who landed a Wind Leap or Riptide recently don't take fall damage until this time. */
    private static final Map<UUID, Long> SOFT_LANDING = new HashMap<>();

    /** Blood Rush in progress. */
    private static final class Rush {
        int ticks = 9;
        final Set<UUID> hit = new HashSet<>();
        final float damage;
        Rush(float damage) { this.damage = damage; }
    }
    private static final Map<UUID, Rush> RUSHES = new HashMap<>();

    public static void use(ServerPlayer p, int slot) {
        GodData d = GodData.of(p);
        God god = d.parent();
        if (god == null || slot < 0 || slot > 1 || !p.isAlive() || p.isSpectator()) return;
        if (slot == 1 && d.level() < Ability.SECOND_LEVEL) {
            p.sendOverlayMessage(Component.literal("Unlocks at level " + Ability.SECOND_LEVEL).withStyle(ChatFormatting.GRAY));
            return;
        }
        long now = p.level().getGameTime();
        if (now < d.ready().get(slot)) return;
        Ability a = god.abilities.get(slot);
        if (!cast(p, a, strength(p, d))) return;
        // Casting may have changed the data (War Cry, Aegis), so read it again.
        GodData.of(p).withReady(slot, now + cooldown(a, d)).save(p);
    }

    public static int cooldown(Ability a, GodData d) {
        return Math.round(a.cooldownSeconds * 20 * (1f - 0.06f * d.rank(Skill.FOCUS)));
    }

    public static float strength(ServerPlayer p, GodData d) {
        return (1f + 0.08f * d.rank(Skill.DIVINITY)) * (1f + 0.02f * (d.level() - 1)) * surroundings(p, d);
    }

    /** Some gods are stronger or weaker depending on where you are. */
    private static float surroundings(ServerPlayer p, GodData d) {
        Level level = p.level();
        BlockPos head = BlockPos.containing(p.getEyePosition());
        boolean nether = level.dimension() == Level.NETHER;
        boolean wet = p.isInWater() || level.isRainingAt(head);
        boolean sky = level.canSeeSky(head);
        return switch (d.parent()) {
            case ZEUS -> level.isRaining() && sky ? 1.25f : sky ? 1f : 0.7f;
            case POSEIDON -> wet ? 1.25f : nether || level.getBiome(head).value().getBaseTemperature() >= 1.5f ? 0.7f : 1f;
            case HADES -> nether || level.isDarkOutside() ? 1.25f : sky && level.isBrightOutside() ? 0.7f : 1f;
            case DEMETER -> nether || level.getBiome(head).value().getBaseTemperature() < 0.2f ? 0.7f : 1f;
            case APOLLO -> level.isDarkOutside() ? 0.7f : sky && level.isBrightOutside() ? 1.25f : 1f;
            case DIONYSUS -> p.getFoodData().getFoodLevel() >= 20 ? 1.25f : p.getFoodData().getFoodLevel() < 10 ? 0.7f : 1f;
            case HESTIA -> Magic.byHearth(p) ? 1.25f : level.isRainingAt(head) ? 0.7f : 1f;
            default -> 1f;
        };
    }

    private static boolean cast(ServerPlayer p, Ability a, float power) {
        ServerLevel level = (ServerLevel) p.level();
        long now = level.getGameTime();
        switch (a) {
            case THUNDERBOLT -> {
                Vec3 at = aim(p, 40);
                LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
                bolt.setPos(at);
                bolt.setVisualOnly(true);          // the damage is ours, so friends and houses are safe
                level.addFreshEntity(bolt);
                for (LivingEntity e : near(p, at, 3.5)) hurt(p, e, 9 * power);
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, at.x, at.y + 0.5, at.z, 50, 1, 0.8, 1, 0.3);
            }
            case WIND_LEAP -> {
                Vec3 look = p.getLookAngle();
                push(p, new Vec3(look.x * 0.9, 1.15, look.z * 0.9));
                SOFT_LANDING.put(p.getUUID(), now + 120);
                particles(p, ParticleTypes.CLOUD, 30, 0.5, 0.1);
                sound(p, SoundEvents.BREEZE_JUMP, 1f, 1f);
            }
            case TIDAL_WAVE -> {
                for (LivingEntity e : cone(p, 10, 0.5)) {
                    hurt(p, e, 6 * power);
                    e.clearFire();
                    knock(e, p.position(), 1.5, 0.45);
                }
                fan(p, 10, ParticleTypes.SPLASH, 12);
                fan(p, 10, ParticleTypes.BUBBLE_POP, 4);
                sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1.2f, 0.7f);
            }
            case RIPTIDE -> {
                push(p, p.getLookAngle().scale(p.isInWater() ? 2.4 : 1.3).add(0, p.isInWater() ? 0 : 0.25, 0));
                SOFT_LANDING.put(p.getUUID(), now + 80);
                for (LivingEntity e : cone(p, 6, 0.6)) hurt(p, e, 4 * power);
                particles(p, ParticleTypes.SPLASH, 50, 0.5, 0.3);
                sound(p, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, 1f, 1.3f);
            }
            case SHADOW_STEP -> {
                Vec3 to = landing(p, 18);
                if (to == null) {
                    p.sendOverlayMessage(Component.literal("There's no room to step there.").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                particles(p, ParticleTypes.LARGE_SMOKE, 30, 0.4, 0.02);
                p.teleportTo(to.x, to.y, to.z);
                p.fallDistance = 0;
                particles(p, ParticleTypes.LARGE_SMOKE, 30, 0.4, 0.02);
                for (LivingEntity e : near(p, to, 3)) hurt(p, e, 4 * power);
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 40, 0, false, false, true));
                sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.8f, 0.6f);
            }
            case RAISE_DEAD -> {
                for (int side = -1; side <= 1; side += 2) {
                    Mob m = Allies.summon(p, EntityTypes.SKELETON, beside(p, side), 600, "Risen Soldier");
                    if (m == null) continue;
                    m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.BOW));
                    m.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.GOLDEN_HELMET));   // keeps the sun off
                    Allies.toughen(m, power);
                }
                particles(p, ParticleTypes.SOUL, 30, 1.5, 0.05);
                sound(p, SoundEvents.WITHER_SKELETON_AMBIENT, 1f, 0.7f);
            }
            case BLOOD_RUSH -> {
                RUSHES.put(p.getUUID(), new Rush(7 * power));
                Vec3 look = p.getLookAngle().multiply(1, 0, 1);
                push(p, (look.lengthSqr() < 0.001 ? look : look.normalize().scale(1.7)).add(0, 0.2, 0));
                sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.6f);
            }
            case WAR_CRY -> {
                GodData.of(p).withBuff(now + 200).save(p);
                for (Player friend : level.getEntitiesOfClass(Player.class, p.getBoundingBox().inflate(12), Player::isAlive)) {
                    if (friend != p && p.canHarmPlayer(friend) && !p.isAlliedTo(friend) && friend.getLastHurtByMob() == p) continue;
                    friend.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, friend == p && power > 1.4f ? 1 : 0), p);
                    friend.addEffect(new MobEffectInstance(MobEffects.SPEED, 200, 0), p);
                }
                particles(p, ParticleTypes.ANGRY_VILLAGER, 15, 1, 0);
                sound(p, SoundEvents.RAVAGER_ROAR, 1f, 1.2f);
            }
            case OWLS_INSIGHT -> {
                for (LivingEntity e : near(p, p.position(), 28)) {
                    if (!hostile(e)) continue;
                    e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 200, 0), p);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, Math.round(160 * power), 0), p);
                }
                particles(p, ParticleTypes.ENCHANT, 60, 1, 0.5);
                sound(p, SoundEvents.ENCHANTMENT_TABLE_USE, 1f, 1.4f);
            }
            case AEGIS -> {
                GodData.of(p).withBuff(now + 120).save(p);
                particles(p, ParticleTypes.END_ROD, 40, 0.7, 0.05);
                sound(p, SoundEvents.ARMOR_EQUIP_GOLD.value(), 1.2f, 0.7f);
            }
            case FORGE_FIRE -> {
                for (LivingEntity e : cone(p, 9, 0.7)) {
                    hurt(p, e, 6 * power);
                    e.igniteForSeconds(5);
                }
                fan(p, 9, ParticleTypes.FLAME, 10);
                fan(p, 9, ParticleTypes.LAVA, 1);
                sound(p, SoundEvents.BLAZE_SHOOT.value(), 1f, 0.7f);
            }
            case AUTOMATON -> {
                Mob m = Allies.summon(p, EntityTypes.IRON_GOLEM, beside(p, 1), 900, "Automaton");
                if (m == null) return false;
                Allies.toughen(m, power);
                particles(m, ParticleTypes.LAVA, 20, 0.6, 0.1);
                sound(p, SoundEvents.ANVIL_USE, 0.8f, 0.8f);
            }
            default -> { return Magic.cast(p, a, power); }
        }
        return true;
    }

    static void softLand(ServerPlayer p, int ticks) { SOFT_LANDING.put(p.getUUID(), p.level().getGameTime() + ticks); }

    /** Runs every tick for a player with a god. */
    static void tick(ServerPlayer p) {
        Rush rush = RUSHES.get(p.getUUID());
        if (rush == null) return;
        for (LivingEntity e : near(p, p.position(), 2.6)) {
            if (!rush.hit.add(e.getUUID())) continue;
            hurt(p, e, rush.damage);
            knock(e, p.position(), 0.6, 0.3);
        }
        particles(p, ParticleTypes.SWEEP_ATTACK, 1, 0.5, 0);
        if (--rush.ticks <= 0) RUSHES.remove(p.getUUID());
    }

    static void forget(ServerPlayer p) {
        RUSHES.remove(p.getUUID());
        SOFT_LANDING.remove(p.getUUID());
    }

    static boolean softLanding(ServerPlayer p) {
        Long until = SOFT_LANDING.remove(p.getUUID());
        return until != null && until > p.level().getGameTime();
    }

    // ------------------------------------------------------------------ finding targets

    /** Your powers leave friends, pets, villagers and summoned allies alone. */
    public static boolean canHit(ServerPlayer p, LivingEntity e) {
        if (e == p || !e.isAlive() || e.isSpectator() || p.isAlliedTo(e) || e instanceof AbstractVillager || Allies.isAlly(e)) return false;
        if (e instanceof Player other) return p.canHarmPlayer(other);
        return !(e instanceof OwnableEntity pet && pet.getOwnerReference() != null);
    }

    public static boolean hostile(LivingEntity e) {
        return e.getType().getCategory() == MobCategory.MONSTER || e instanceof Mob m && m.getTarget() instanceof Player;
    }

    static List<LivingEntity> near(ServerPlayer p, Vec3 at, double radius) {
        return p.level().getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, radius * 2, radius * 2, radius * 2),
                e -> canHit(p, e) && e.distanceToSqr(at) <= radius * radius);
    }

    static List<LivingEntity> cone(ServerPlayer p, double range, double narrow) {
        List<LivingEntity> out = new ArrayList<>();
        Vec3 eye = p.getEyePosition();
        for (LivingEntity e : near(p, p.position(), range)) {
            Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
            if ((to.length() < 1.5 || to.normalize().dot(p.getLookAngle()) >= narrow) && p.hasLineOfSight(e)) out.add(e);
        }
        return out;
    }

    static BlockHitResult look(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        return p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
    }

    /** Where you're looking: the first creature in the way, otherwise the ground. */
    static Vec3 aim(ServerPlayer p, double range) {
        Vec3 eye = p.getEyePosition();
        BlockHitResult wall = look(p, range);
        Vec3 end = wall.getType() == HitResult.Type.MISS ? eye.add(p.getLookAngle().scale(range)) : wall.getLocation();
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity e : p.level().getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1), e -> canHit(p, e))) {
            Optional<Vec3> hit = e.getBoundingBox().inflate(0.4).clip(eye, end);
            if (hit.isPresent() && eye.distanceToSqr(hit.get()) < bestDistance) {
                bestDistance = eye.distanceToSqr(hit.get());
                best = e;
            }
        }
        return best != null ? best.position() : end;
    }

    /** The farthest free spot in the direction you're looking, or null. */
    static Vec3 landing(ServerPlayer p, double range) {
        double far = look(p, range).getLocation().distanceTo(p.getEyePosition());
        for (double d = far; d >= 2; d -= 0.5) {
            Vec3 eye = p.getEyePosition().add(p.getLookAngle().scale(d));
            for (double drop : new double[]{p.getEyeHeight(), 0.1}) {
                Vec3 feet = eye.subtract(0, drop, 0);
                if (p.level().noCollision(p, p.getBoundingBox().move(feet.subtract(p.position())))) return feet;
            }
        }
        return null;
    }

    static Vec3 beside(ServerPlayer p, int side) {
        double yaw = Math.toRadians(p.getYRot());
        Vec3 at = p.position().add(Math.cos(yaw) * 2 * side, 0, Math.sin(yaw) * 2 * side);
        return p.level().noCollision(p, p.getBoundingBox().move(at.subtract(p.position()))) ? at : p.position();
    }

    // ------------------------------------------------------------------ doing things

    public static void hurt(ServerPlayer p, LivingEntity e, float amount) {
        boolean before = powerDamage;
        powerDamage = true;
        try {
            e.hurtServer((ServerLevel) p.level(), p.damageSources().indirectMagic(p, p), amount);
        } finally {
            powerDamage = before;
        }
    }

    /** Sets something's speed, for players too. */
    public static void push(Entity e, Vec3 velocity) {
        if (e instanceof ServerPlayer p) PacketDistributor.sendToPlayer(p, new Net.Impulse(velocity.x, velocity.y, velocity.z));
        else e.setDeltaMovement(velocity);
    }

    public static void knock(LivingEntity e, Vec3 from, double strength, double lift) {
        Vec3 away = e.position().subtract(from).multiply(1, 0, 1);
        if (away.lengthSqr() < 1.0E-4) return;
        push(e, away.normalize().scale(strength).add(0, lift, 0));
    }

    public static void sound(Entity at, SoundEvent sound, float volume, float pitch) {
        at.level().playSound(null, at.getX(), at.getY(), at.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    public static void particles(Entity at, ParticleOptions type, int count, double spread, double speed) {
        if (at.level() instanceof ServerLevel sl) {
            sl.sendParticles(type, at.getX(), at.getY() + at.getBbHeight() * 0.5, at.getZ(), count, spread, spread, spread, speed);
        }
    }

    /** A spray of particles in front of the player. */
    static void fan(ServerPlayer p, double range, ParticleOptions type, int perBlock) {
        ServerLevel level = (ServerLevel) p.level();
        for (double d = 1; d <= range; d++) {
            Vec3 at = p.getEyePosition().add(p.getLookAngle().scale(d)).subtract(0, 0.4, 0);
            double w = d * 0.3;
            level.sendParticles(type, at.x, at.y, at.z, perBlock, w, w * 0.5, w, 0.05);
        }
    }
}
