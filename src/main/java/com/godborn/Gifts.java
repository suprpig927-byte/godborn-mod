package com.godborn;

import com.mojang.serialization.Codec;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SingleRecipeInput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/** What the divine weapons and relics do, and how they're earned. They only wake up for their own god's children. */
public final class Gifts {
    private Gifts() {}

    /** How many gifts this player's parent has given them so far. */
    static final Supplier<AttachmentType<Integer>> GIVEN = GodData.ATTACHMENTS.register("gifts",
            () -> AttachmentType.builder(() -> 0).serialize(Codec.INT.fieldOf("given")).copyOnDeath().build());
    /** Game time the Girdle of War can save this player again. */
    static final Supplier<AttachmentType<Long>> SAVED = GodData.ATTACHMENTS.register("last_stand",
            () -> AttachmentType.builder(() -> 0L).serialize(Codec.LONG.fieldOf("ready")).copyOnDeath().build());

    /** Loads this class early, so its attachments are registered in time. */
    static void init() {}

    /** Things that only matter for a few seconds, so they aren't saved. */
    private static final class Combat {
        int streak;                 // hits in a row, for Warbringer, the sickle and the Furnace Blade
        long lastHit, overheat, attacked, leapt = -1, vanished;
        int lunge;
        final java.util.Set<UUID> stabbed = new java.util.HashSet<>();
    }
    private static final Map<UUID, Combat> COMBAT = new HashMap<>();
    /** Enemies marked by the Pallas Spear, and until when. */
    private static final Map<UUID, Long> MARKED = new HashMap<>();

    private static Combat combat(ServerPlayer p) { return COMBAT.computeIfAbsent(p.getUUID(), u -> new Combat()); }

    static void forget(ServerPlayer p) { COMBAT.remove(p.getUUID()); }

    static void clear() {
        COMBAT.clear();
        MARKED.clear();
    }

    // ------------------------------------------------------------------ earning them

    /** A trophy on the altar: the next gift, or a new copy of one you've lost. False if you have them all. */
    static boolean give(ServerPlayer p, God god) {
        List<Gift> gifts = Gift.of(god);
        int given = p.getData(GIVEN);
        Gift gift = null;
        if (given < gifts.size()) {
            gift = gifts.get(given);
            p.setData(GIVEN, given + 1);
        } else for (Gift g : gifts) if (!carries(p, g)) { gift = g; break; }
        if (gift == null) return false;
        ItemStack stack = new ItemStack(Content.GIFTS.get(gift).get());
        Component name = stack.getHoverName().copy().withStyle(s -> s.withColor(god.color & 0xFFFFFF).withBold(true));
        if (!p.getInventory().add(stack)) p.spawnAtLocation(p.level(), stack);
        p.sendSystemMessage(Component.literal(god.title + " is proud of you. You received ").withStyle(ChatFormatting.GOLD).append(name).append(Component.literal("!").withStyle(ChatFormatting.GOLD)));
        Powers.particles(p, ParticleTypes.TOTEM_OF_UNDYING, 40, 0.6, 0.3);
        Powers.sound(p, SoundEvents.TOTEM_USE, 0.6f, 1.2f);
        return true;
    }

    static boolean carries(ServerPlayer p, Gift gift) { return p.getInventory().contains(s -> s.is(Content.GIFTS.get(gift).get())); }

    /** True if this is your own god's relic and you're carrying it. */
    static boolean relic(ServerPlayer p, Gift gift) { return GodData.of(p).is(gift.god) && carries(p, gift); }

    static Gift held(ServerPlayer p) { return p.getMainHandItem().getItem() instanceof GiftItem g ? g.gift : null; }

    // ------------------------------------------------------------------ right-click

    static boolean use(ServerPlayer p, Gift gift, ItemStack stack) {
        GodData d = GodData.of(p);
        if (!d.is(gift.god)) {
            p.sendOverlayMessage(Component.literal("Only the children of " + gift.god.title + " can use this.").withStyle(ChatFormatting.GRAY));
            return false;
        }
        if (p.getCooldowns().isOnCooldown(stack) || !cast(p, gift, Powers.strength(p, d))) return false;
        p.getCooldowns().addCooldown(stack, Math.round(gift.cooldown * 20 * (1f - 0.06f * d.rank(Skill.FOCUS))));
        return true;
    }

    private static boolean cast(ServerPlayer p, Gift gift, float power) {
        ServerLevel level = p.level();
        long now = level.getGameTime();
        Vec3 look = p.getLookAngle();
        switch (gift) {
            case KERAUNOS -> {
                Vec3 eye = p.getEyePosition(), end = Powers.look(p, 28).getLocation();
                for (LivingEntity e : Powers.near(p, p.position(), 30)) {
                    if (e.getBoundingBox().inflate(0.7).clip(eye, end).isEmpty()) continue;
                    Powers.hurt(p, e, 8 * power);
                    Powers.particles(e, ParticleTypes.ELECTRIC_SPARK, 20, 0.4, 0.3);
                }
                trail(level, eye.subtract(0, 0.3, 0), end, ParticleTypes.ELECTRIC_SPARK, 0.12);
                trail(level, eye.subtract(0, 0.3, 0), end, ParticleTypes.END_ROD, 0.02);
                lightning(level, end);
            }
            case STORM_FEATHER -> {
                level.getServer().setWeatherParameters(0, 20 * 90, true, true);
                lightning(level, p.position().add(look.x * 6, 0, look.z * 6));
                Powers.sound(p, SoundEvents.TRIDENT_THUNDER.value(), 1.5f, 0.8f);
            }
            case TEMPEST_SICKLE -> {
                for (LivingEntity e : Powers.near(p, p.position(), 6)) {
                    Powers.hurt(p, e, 5 * power);
                    Powers.push(e, new Vec3(0, tough(e) ? 0.45 : 1.05, 0));
                }
                ring(p, 2, ParticleTypes.CLOUD, 24);
                ring(p, 4.5, ParticleTypes.CLOUD, 50);
                ring(p, 6, ParticleTypes.ELECTRIC_SPARK, 50);
                Powers.sound(p, SoundEvents.BREEZE_JUMP, 1.2f, 0.7f);
            }
            case TIDEBREAKER -> {
                Vec3 at = Powers.aim(p, 24);
                for (LivingEntity e : Powers.near(p, at, 8)) {
                    Vec3 in = at.subtract(e.position());
                    Powers.push(e, in.scale(tough(e) ? 0.1 : 0.28).add(0, 0.25, 0));
                    Powers.hurt(p, e, 6 * power);
                    e.clearFire();
                }
                for (int i = 0; i < 90; i++) {
                    double a = i * 0.42, r = 8 - i * 0.08;
                    level.sendParticles(i % 3 == 0 ? ParticleTypes.BUBBLE_POP : ParticleTypes.SPLASH, at.x + Math.cos(a) * r, at.y + 0.3 + i * 0.015, at.z + Math.sin(a) * r, 5, 0.2, 0.1, 0.2, 0.05);
                }
                level.playSound(null, BlockPos.containing(at), SoundEvents.PLAYER_SPLASH_HIGH_SPEED, p.getSoundSource(), 1.4f, 0.6f);
            }
            case TRITONS_CONCH -> {
                for (ServerPlayer f : friends(p, 12)) {
                    f.heal(6 * power);
                    f.clearFire();
                    Powers.particles(f, ParticleTypes.HEART, 5, 0.5, 0);
                }
                for (LivingEntity e : Powers.near(p, p.position(), 9)) if (Powers.hostile(e)) Powers.knock(e, p.position(), tough(e) ? 0.6 : 1.7, 0.4);
                ring(p, 3, ParticleTypes.SPLASH, 50);
                ring(p, 7, ParticleTypes.SPLASH, 90);
                Powers.sound(p, SoundEvents.CONDUIT_ACTIVATE, 2f, 0.6f);
            }
            case CORAL_BLADE -> {
                for (ServerPlayer f : friends(p, 10)) {
                    f.clearFire();
                    for (MobEffectInstance bad : List.copyOf(f.getActiveEffects())) if (bad.getEffect().value().getCategory() == MobEffectCategory.HARMFUL) f.removeEffect(bad.getEffect());
                    f.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 100, 1), p);
                    Powers.particles(f, ParticleTypes.SPLASH, 50, 0.5, 0.1);
                }
                Powers.sound(p, SoundEvents.PLAYER_SPLASH, 1f, 1.2f);
            }
            case SOUL_REAPER -> {
                for (LivingEntity e : Powers.near(p, p.position(), 5)) {
                    Powers.hurt(p, e, 8 * power);
                    p.heal(1);
                    trail(level, e.getBoundingBox().getCenter(), p.getBoundingBox().getCenter(), ParticleTypes.SOUL, 0.05);
                }
                ring(p, 3, ParticleTypes.SWEEP_ATTACK, 9);
                ring(p, 4.6, ParticleTypes.SOUL_FIRE_FLAME, 50);
                Powers.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 0.5f);
            }
            case HELM_OF_DARKNESS -> {
                p.addEffect(new MobEffectInstance(MobEffects.INVISIBILITY, 240, 0, false, false, true));
                combat(p).vanished = now + 240;
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(32), m -> m.getTarget() == p)) m.setTarget(null);
                Powers.particles(p, ParticleTypes.LARGE_SMOKE, 60, 0.5, 0.03);
                Powers.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 0.4f);
            }
            case BIDENT -> {
                Vec3 at = Powers.aim(p, 24);
                for (LivingEntity e : Powers.near(p, at, 5)) {
                    Powers.hurt(p, e, 4 * power);
                    hold(p, e, tough(e) ? 50 : 100);
                    for (int i = 0; i < 8; i++) level.sendParticles(ParticleTypes.SOUL, e.getX(), e.getY() + 0.1, e.getZ(), 3, 0.5, 0.1, 0.5, 0.04);
                }
                level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, at.x, at.y + 0.2, at.z, 70, 2.4, 0.1, 2.4, 0.03);
                level.playSound(null, BlockPos.containing(at), SoundEvents.WITHER_SKELETON_AMBIENT, p.getSoundSource(), 1.2f, 0.5f);
            }
            case WARBRINGER -> {
                Powers.push(p, new Vec3(look.x * 0.9, 0.95, look.z * 0.9));
                combat(p).leapt = now;
                Powers.sound(p, SoundEvents.RAVAGER_ROAR, 0.8f, 1.3f);
            }
            case GIRDLE_OF_WAR -> {
                for (Mob m : level.getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(20), m -> Powers.hostile(m) && Powers.canHit(p, m))) {
                    m.setTarget(p);
                    Powers.particles(m, ParticleTypes.ANGRY_VILLAGER, 4, 0.4, 0);
                }
                p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 200, 1), p);
                Powers.sound(p, SoundEvents.RAID_HORN.value(), 8f, 1f);
            }
            case DRAKON_SPEAR -> {
                Vec3 flat = look.multiply(1, 0, 1);
                Powers.push(p, (flat.lengthSqr() < 0.001 ? flat : flat.normalize().scale(1.5)).add(0, 0.15, 0));
                Combat c = combat(p);
                c.lunge = 8;
                c.stabbed.clear();
                Powers.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1f, 0.8f);
            }
            case PALLAS_SPEAR -> {
                List<LivingEntity> foes = new ArrayList<>(Powers.near(p, p.position(), 18));
                foes.removeIf(e -> !Powers.hostile(e) || !p.hasLineOfSight(e));
                if (foes.isEmpty()) {
                    p.sendOverlayMessage(Component.literal("The owls see no enemies nearby.").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                foes.sort(Comparator.comparingDouble(p::distanceToSqr));
                for (LivingEntity e : foes.subList(0, Math.min(4, foes.size()))) {
                    trail(level, p.getEyePosition().add(0, 0.6, 0), e.getBoundingBox().getCenter(), ParticleTypes.END_ROD, 0.03);
                    Powers.hurt(p, e, 6 * power);
                    mark(e, now);
                }
                Powers.sound(p, SoundEvents.PARROT_FLY, 1.4f, 0.7f);
                Powers.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.4f, 1.2f);
            }
            case OLIVE_WREATH -> {
                for (ServerPlayer f : friends(p, 14)) {
                    f.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, power > 1.4f ? 2 : 1), p);
                    Powers.particles(f, ParticleTypes.HAPPY_VILLAGER, 20, 0.5, 0.05);
                }
                Powers.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.8f);
            }
            case GORGON_AEGIS -> {
                List<LivingEntity> seen = Powers.cone(p, 12, 0.6);
                for (LivingEntity e : seen) {
                    hold(p, e, Math.round((tough(e) ? 50 : 100) * Math.min(1.5f, power)));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 2), p);
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.STONE.defaultBlockState()),
                            e.getX(), e.getY() + e.getBbHeight() / 2, e.getZ(), 50, e.getBbWidth() / 2, e.getBbHeight() / 3, e.getBbWidth() / 2, 0.05);
                }
                Powers.fan(p, 11, ParticleTypes.HAPPY_VILLAGER, 5);
                Powers.sound(p, SoundEvents.ELDER_GUARDIAN_CURSE, 0.5f, 1.5f);
            }
            case VOLCANO_HAMMER -> {
                blast(p, p.position(), 6, 9 * power, true);
                for (int r = 1; r <= 6; r++) ring(p, r, ParticleTypes.FLAME, r * 12);
                ring(p, 3, ParticleTypes.LAVA, 24);
                Powers.sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1f, 0.7f);
                Powers.sound(p, SoundEvents.ANVIL_LAND, 0.7f, 0.6f);
            }
            case EMBER_OF_LEMNOS -> {
                int made = smelt(p, level);
                if (made == 0) {
                    p.sendOverlayMessage(Component.literal("You're not carrying anything to smelt or cook.").withStyle(ChatFormatting.GRAY));
                    return false;
                }
                p.sendOverlayMessage(Component.literal("The ember smelted " + made + (made == 1 ? " item." : " items.")).withStyle(ChatFormatting.GOLD));
                Powers.particles(p, ParticleTypes.FLAME, 40, 0.5, 0.03);
                Powers.sound(p, SoundEvents.FIRECHARGE_USE, 1f, 0.8f);
            }
            case FURNACE_BLADE -> {
                combat(p).overheat = now + 100;
                Powers.particles(p, ParticleTypes.LAVA, 25, 0.4, 0.1);
                Powers.sound(p, SoundEvents.BLAZE_SHOOT.value(), 1f, 0.5f);
            }
        }
        return true;
    }

    // ------------------------------------------------------------------ hitting something

    /** Changes how hard a divine weapon hits. In the wrong hands it's just a heavy lump of metal. */
    static float strike(ServerPlayer p, LivingEntity victim, float amount) {
        long now = p.level().getGameTime();
        Gift g = held(p);
        if (!Powers.powerDamage && g != null && !g.relic) {
            if (!GodData.of(p).is(g.god)) amount *= 0.6f;
            else if (g == Gift.WARBRINGER) { Combat c = combat(p); amount *= 1f + 0.08f * (now - c.lastHit < 80 ? Math.min(5, c.streak) : 0); }
            else if (g == Gift.TIDEBREAKER && p.isInWaterOrRain()) amount *= 1.3f;
            else if (g == Gift.BIDENT && victim.hasEffect(MobEffects.SLOWNESS)) amount *= 1.3f;
        }
        Long until = MARKED.get(victim.getUUID());
        return until != null && until > now ? amount * 1.2f : amount;
    }

    static void hit(ServerPlayer p, Gift gift, LivingEntity target) {
        if (!GodData.of(p).is(gift.god)) return;
        ServerLevel level = p.level();
        long now = level.getGameTime();
        float power = Powers.strength(p, GodData.of(p));
        Combat c = combat(p);
        c.streak = now - c.lastHit < 80 ? c.streak + 1 : 1;
        c.lastHit = now;
        target.setInvulnerableTime(0);                 // so the gift's own damage lands on top of the hit
        switch (gift) {
            case KERAUNOS -> Powers.near(p, target.position(), 6).stream().filter(e -> e != target).min(Comparator.comparingDouble(target::distanceToSqr)).ifPresent(e -> zap(p, target, e, 3 * power));
            case TEMPEST_SICKLE -> {
                if (c.streak % 3 != 0) return;
                lightning(level, target.position());
                Powers.hurt(p, target, 4 * power);
                int n = 0;
                for (LivingEntity e : Powers.near(p, target.position(), 7)) if (e != target && n++ < 4) zap(p, target, e, 4 * power);
            }
            case CORAL_BLADE -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), p);
                Powers.particles(target, ParticleTypes.SPLASH, 12, 0.3, 0.1);
            }
            case SOUL_REAPER -> {
                p.heal(1);
                Powers.particles(target, ParticleTypes.SOUL, 4, 0.3, 0.03);
            }
            case WARBRINGER -> {
                if (c.streak >= 5) Powers.particles(target, ParticleTypes.CRIT, 20, 0.4, 0.4);
            }
            case PALLAS_SPEAR -> mark(target, now);
            case VOLCANO_HAMMER -> target.igniteForSeconds(5);
            case FURNACE_BLADE -> {
                if (now >= c.overheat && c.streak % 5 != 0) {
                    Powers.particles(target, ParticleTypes.FLAME, 3 * Math.min(5, c.streak % 5), 0.3, 0.03);
                    return;
                }
                blast(p, target.position(), 3, 5 * power, true);
                level.sendParticles(ParticleTypes.EXPLOSION, target.getX(), target.getY() + 1, target.getZ(), 2, 0.4, 0.4, 0.4, 0);
                Powers.sound(target, SoundEvents.GENERIC_EXPLODE.value(), 0.6f, 1.4f);
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ every tick

    static void tick(ServerPlayer p, GodData d) {
        Combat c = COMBAT.get(p.getUUID());
        ServerLevel level = p.level();
        long now = level.getGameTime();
        if (c != null) {
            if (c.leapt >= 0 && now - c.leapt > 6 && (p.onGround() || p.isInWater())) {
                c.leapt = -1;
                blast(p, p.position(), 5, 10 * Powers.strength(p, d), false);
                ring(p, 2, ParticleTypes.CAMPFIRE_COSY_SMOKE, 16);
                ring(p, 4, ParticleTypes.CRIT, 50);
                Powers.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.2f, 0.8f);
            } else if (c.leapt >= 0 && now - c.leapt > 200) c.leapt = -1;
            if (c.lunge > 0) {
                c.lunge--;
                for (LivingEntity e : Powers.near(p, p.position().add(p.getLookAngle().multiply(1, 0, 1)), 2.6)) if (c.stabbed.add(e.getUUID())) Powers.hurt(p, e, 8 * Powers.strength(p, d));
                Powers.particles(p, ParticleTypes.CRIT, 8, 0.3, 0.1);
            }
            if (now < c.overheat && p.tickCount % 3 == 0) Powers.particles(p, ParticleTypes.FLAME, 2, 0.5, 0.02);
        }
        if (p.tickCount % 40 != 0) return;
        if (MARKED.size() > 64) MARKED.values().removeIf(until -> until < now);
        switch (d.parent()) {
            case POSEIDON -> {
                if (p.isInWater() && carries(p, Gift.TRITONS_CONCH)) p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 260, 0, true, false, false));
            }
            case ATHENA -> {
                if (p.tickCount % 80 == 0 && carries(p, Gift.OLIVE_WREATH)) for (ServerPlayer f : friends(p, 10)) if (f.getHealth() < f.getMaxHealth()) f.heal(1);
            }
            case HEPHAESTUS -> {
                if (!carries(p, Gift.EMBER_OF_LEMNOS)) return;
                var inv = p.getInventory();
                for (int i = 0; i < inv.getContainerSize(); i++) { ItemStack s = inv.getItem(i); if (s.isDamaged()) s.setDamageValue(s.getDamageValue() - 1); }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ relics that react to things

    /** The Helm of Darkness hides its wearer. */
    static void onTarget(LivingChangeTargetEvent e) {
        if (!(e.getNewAboutToBeSetTarget() instanceof ServerPlayer p) || !GodData.of(p).is(God.HADES)) return;
        long now = p.level().getGameTime();
        Combat c = combat(p);
        boolean boss = tough(e.getEntity());
        if (now < c.vanished && !boss) e.setCanceled(true);
        else if (e.getEntity().is(EntityTypeTags.UNDEAD) && !boss && now - c.attacked > 200 && carries(p, Gift.HELM_OF_DARKNESS)) e.setCanceled(true);
    }

    /** Attacking gives you away for ten seconds. */
    static void attacked(ServerPlayer p) {
        Combat c = combat(p);
        c.attacked = p.level().getGameTime();
        if (c.vanished > c.attacked) {
            c.vanished = 0;
            p.removeEffect(MobEffects.INVISIBILITY);
        }
    }

    /** The Girdle of War: a child of Ares gets back up. */
    static void onDeath(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.isCanceled() || e.getSource().is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY) || !relic(p, Gift.GIRDLE_OF_WAR)) return;
        long now = p.level().getGameTime();
        if (now < p.getData(SAVED)) return;
        p.setData(SAVED, now + 20 * 300);
        e.setCanceled(true);
        p.setHealth(Math.min(p.getMaxHealth(), 8));
        p.addEffect(new MobEffectInstance(MobEffects.STRENGTH, 200, 1), p);
        p.addEffect(new MobEffectInstance(MobEffects.RESISTANCE, 60, 2), p);
        p.sendSystemMessage(Component.literal("Ares won't let you fall. Not yet.").withStyle(ChatFormatting.RED));
        Powers.particles(p, ParticleTypes.TOTEM_OF_UNDYING, 60, 0.5, 0.4);
        Powers.sound(p, SoundEvents.TOTEM_USE, 1f, 0.7f);
    }

    // ------------------------------------------------------------------ helpers

    /** Bosses shrug off some of it. */
    private static boolean tough(LivingEntity e) { return e.getMaxHealth() >= 80; }

    private static void mark(LivingEntity e, long now) {
        MARKED.put(e.getUUID(), now + 100);
        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
    }

    private static void hold(ServerPlayer p, LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6), p);
        e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
    }

    private static void zap(ServerPlayer p, LivingEntity from, LivingEntity to, float damage) {
        trail(p.level(), from.getBoundingBox().getCenter(), to.getBoundingBox().getCenter(), ParticleTypes.ELECTRIC_SPARK, 0.05);
        Powers.hurt(p, to, damage);
    }

    /** Hurts and throws back everyone around a spot. Blocks are safe. */
    private static void blast(ServerPlayer p, Vec3 at, double radius, float damage, boolean fire) {
        for (LivingEntity e : Powers.near(p, at, radius)) {
            Powers.hurt(p, e, damage);
            Powers.knock(e, at, tough(e) ? 0.3 : 0.9, tough(e) ? 0.1 : 0.45);
            if (fire) e.igniteForSeconds(5);
        }
    }

    private static void lightning(ServerLevel level, Vec3 at) {
        LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
        bolt.setPos(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    private static void trail(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions type, double spread) {
        Vec3 way = to.subtract(from);
        int n = Math.max(1, (int) (way.length() * 3));
        for (int i = 0; i <= n; i++) { Vec3 at = from.add(way.scale((double) i / n)); level.sendParticles(type, at.x, at.y, at.z, 1, spread, spread, spread, 0); }
    }

    private static void ring(Entity at, double radius, ParticleOptions type, int count) {
        if (!(at.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            level.sendParticles(type, at.getX() + Math.cos(a) * radius, at.getY() + 0.4, at.getZ() + Math.sin(a) * radius, 1, 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** You, and every player nearby you can't or don't want to hurt. */
    private static List<ServerPlayer> friends(ServerPlayer p, double range) {
        List<ServerPlayer> out = new ArrayList<>();
        for (ServerPlayer f : p.level().players()) {
            if (!f.isAlive() || f.isSpectator() || f.distanceToSqr(p) > range * range) continue;
            if (f == p || p.isAlliedTo(f) || !p.canHarmPlayer(f) || f.getLastHurtByMob() != p && p.getLastHurtByMob() != f) out.add(f);
        }
        return out;
    }

    /** Smelts ores and cooks food in the player's inventory. Anything else is left alone. */
    private static int smelt(ServerPlayer p, ServerLevel level) {
        var inv = p.getInventory();
        int made = 0;
        for (int i = 0; i < inv.getNonEquipmentItems().size(); i++) {
            ItemStack raw = inv.getItem(i);
            String id = raw.isEmpty() ? "" : net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(raw.getItem()).getPath();
            boolean food = raw.has(net.minecraft.core.component.DataComponents.FOOD) || id.equals("potato") || id.equals("kelp");
            if (!food && !id.startsWith("raw_") && !id.endsWith("_ore") && !id.equals("ancient_debris")) continue;
            SingleRecipeInput input = new SingleRecipeInput(raw);
            var recipe = level.recipeAccess().getRecipeFor(RecipeType.SMELTING, input, level);
            if (recipe.isEmpty()) continue;
            ItemStack one = recipe.get().value().assemble(input);
            if (one.isEmpty() || one.getCount() != 1 || raw.getCount() > one.getMaxStackSize()) continue;
            inv.setItem(i, one.copyWithCount(raw.getCount()));
            made += raw.getCount();
        }
        return made;
    }
}
