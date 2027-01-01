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
        long lastHit, overheat, attacked, leapt = -1, vanished, mirror, flying;
        int lunge;
        final java.util.Set<UUID> stabbed = new java.util.HashSet<>();
    }
    private static final Map<UUID, Combat> COMBAT = new HashMap<>();
    /** Enemies marked by the Pallas Spear, and until when. */
    private static final Map<UUID, Long> MARKED = new HashMap<>();

    static boolean mirrored(ServerPlayer p) { Combat c = COMBAT.get(p.getUUID()); return c != null && c.mirror > p.level().getGameTime(); }

    private static Combat combat(ServerPlayer p) { return COMBAT.computeIfAbsent(p.getUUID(), u -> new Combat()); }

    static void forget(ServerPlayer p) {
        land(p);
        COMBAT.remove(p.getUUID());
    }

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
            case PEACOCK_SCEPTER -> {
                for (LivingEntity e : Powers.cone(p, 12, 0.5)) {
                    Powers.hurt(p, e, 7 * power);
                    Powers.particles(e, ParticleTypes.GLOW, 15, 0.4, 0.1);
                }
                for (int i = -4; i <= 4; i++) trail(level, p.getEyePosition().subtract(0, 0.4, 0), p.getEyePosition().add(look.yRot(i * 0.14f).scale(11)), i % 2 == 0 ? ParticleTypes.GLOW : ParticleTypes.SCRAPE, 0.06);
                Powers.sound(p, SoundEvents.PARROT_FLY, 1.5f, 0.6f);
            }
            case HESPERIDES_APPLE -> {
                p.heal(p.getMaxHealth());
                p.getFoodData().eat(8, 1f);
                Powers.particles(p, ParticleTypes.HEART, 12, 0.6, 0);
                Powers.particles(p, ParticleTypes.END_ROD, 30, 0.5, 0.05);
                Powers.sound(p, SoundEvents.PLAYER_BURP, 0.7f, 1.2f);
            }
            case ARGUS_BLADE -> {
                for (LivingEntity e : Powers.near(p, p.position(), 11)) {
                    if (!p.hasLineOfSight(e)) continue;
                    trail(level, p.getEyePosition(), e.getBoundingBox().getCenter(), ParticleTypes.GLOW, 0.03);
                    Powers.hurt(p, e, 6 * power);
                }
                ring(p, 1.5, ParticleTypes.GLOW, 30);
                Powers.sound(p, SoundEvents.ELDER_GUARDIAN_CURSE, 0.4f, 1.8f);
            }
            case HARVEST_FLAIL -> {
                Vec3 flat = look.multiply(1, 0, 1).normalize();
                for (LivingEntity e : Powers.cone(p, 12, 0.8)) {
                    Powers.hurt(p, e, 9 * power);
                    Powers.push(e, new Vec3(0, tough(e) ? 0.3 : 0.75, 0));
                }
                for (int i = 1; i <= 12; i++) {
                    Vec3 at = p.position().add(flat.scale(i));
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState()), at.x, at.y + 0.3, at.z, 22, 0.5, 0.5, 0.5, 0.1);
                }
                Powers.sound(p, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1f, 0.7f);
            }
            case CORNUCOPIA -> {
                for (ServerPlayer f : friends(p, 10)) {
                    for (ItemStack food : List.of(new ItemStack(Content.HEROS_LOAF.get()), new ItemStack(Content.HONEYED_DATES.get(), 2), new ItemStack(net.minecraft.world.item.Items.GOLDEN_CARROT, 4), new ItemStack(net.minecraft.world.item.Items.APPLE, 4)))
                        if (!f.getInventory().add(food)) f.spawnAtLocation(level, food);
                    Powers.particles(f, ParticleTypes.HAPPY_VILLAGER, 20, 0.5, 0.05);
                }
                Powers.sound(p, SoundEvents.ITEM_PICKUP, 1f, 0.7f);
            }
            case BRIAR_STAFF -> {
                for (LivingEntity e : Powers.near(p, p.position(), 6.5)) {
                    Powers.hurt(p, e, 6 * power);
                    hold(p, e, tough(e) ? 30 : 60);
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), p);
                }
                for (int r = 2; r <= 6; r += 2) ring(p, r, new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.BLOCK, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState()), r * 16);
                Powers.sound(p, SoundEvents.CAVE_VINES_PICK_BERRIES, 1.5f, 0.5f);
            }
            case SUNBOW -> shoot(p, 0, 3.2f, 3.2 * power, true);
            case MOONBOW -> { for (int i = -1; i <= 1; i++) shoot(p, i * 7, 3f, 2.4 * power, false); }
            case SUN_DISC -> {
                for (LivingEntity e : Powers.near(p, p.position(), 14)) {
                    boolean dead = e.is(EntityTypeTags.UNDEAD);
                    Powers.hurt(p, e, (dead ? 12 : 5) * power);
                    if (dead) e.igniteForSeconds(8);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0), p);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), p);
                }
                for (int r = 2; r <= 14; r += 3) ring(p, r, ParticleTypes.END_ROD, r * 10);
                Powers.sound(p, SoundEvents.BEACON_ACTIVATE, 1.5f, 1.6f);
            }
            case GOLDEN_LYRE -> {
                for (LivingEntity e : Powers.near(p, p.position(), 8)) {
                    Powers.hurt(p, e, 5 * power);
                    Powers.knock(e, p.position(), tough(e) ? 0.4 : 1.3, 0.35);
                }
                for (ServerPlayer f : friends(p, 10)) f.heal(4 * power);
                for (int r = 2; r <= 8; r += 2) ring(p, r, ParticleTypes.NOTE, r * 5);
                for (float pitch : new float[]{0.8f, 1f, 1.2f, 1.6f}) Powers.sound(p, SoundEvents.NOTE_BLOCK_HARP.value(), 1.5f, pitch);
            }
            case SILVER_STAG -> {
                for (ServerPlayer f : friends(p, 14)) {
                    f.addEffect(new MobEffectInstance(MobEffects.SPEED, 300, 2), p);
                    f.addEffect(new MobEffectInstance(MobEffects.JUMP_BOOST, 300, 1), p);
                    Powers.particles(f, ParticleTypes.END_ROD, 20, 0.5, 0.05);
                }
                Powers.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.4f);
            }
            case MOONFANG -> {
                LivingEntity prey = Magic.pick(p, 18, e -> Powers.canHit(p, e));
                if (prey == null) return nobody(p);
                Vec3 behind = prey.position().subtract(Vec3.directionFromRotation(0, prey.getYRot()).scale(prey.getBbWidth() / 2 + 1.2));
                if (!level.noCollision(p, p.getBoundingBox().move(behind.subtract(p.position())))) behind = prey.position().add(p.position().subtract(prey.position()).multiply(1, 0, 1).normalize().scale(1.5));
                Powers.particles(p, ParticleTypes.END_ROD, 20, 0.4, 0.05);
                p.teleportTo(level, behind.x, behind.y, behind.z, java.util.Set.of(), prey.getYRot(), 10, true);
                p.fallDistance = 0;
                Powers.particles(p, ParticleTypes.END_ROD, 20, 0.4, 0.05);
                Powers.sound(p, SoundEvents.ENDERMAN_TELEPORT, 0.6f, 1.6f);
            }
            case ROSE_WHIP -> {
                for (LivingEntity e : Powers.cone(p, 12, 0.6)) {
                    Powers.hurt(p, e, 6 * power);
                    Magic.pull(e, p.position(), tough(e) ? 0.5 : 1.3);
                    trail(level, p.getEyePosition().subtract(0, 0.5, 0), e.getBoundingBox().getCenter(), ParticleTypes.CHERRY_LEAVES, 0.05);
                }
                Powers.sound(p, SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, 1.5f);
            }
            case MIRROR_OF_APHRODITE -> {
                combat(p).mirror = now + 100;
                ring(p, 1.2, ParticleTypes.END_ROD, 30);
                Powers.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 1.8f);
            }
            case HEARTPIERCER -> {
                if (!(Magic.pick(p, 20, e -> e instanceof Mob && Powers.canHit(p, e)) instanceof Mob m)) return nobody(p);
                trail(level, p.getEyePosition().subtract(0, 0.3, 0), m.getBoundingBox().getCenter(), ParticleTypes.HEART, 0.02);
                Magic.charm(p, m, 300);
            }
            case CADUCEUS -> {
                for (LivingEntity e : Powers.cone(p, 11, 0.5)) {
                    hold(p, e, tough(e) ? 40 : 100);
                    e.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 100, 0), p);
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 3), p);
                    if (e instanceof Mob m && !tough(e)) m.setTarget(null);
                    level.sendParticles(ParticleTypes.NOTE, e.getX(), e.getY() + e.getBbHeight() + 0.4, e.getZ(), 4, 0.3, 0.1, 0.3, 0);
                }
                Powers.fan(p, 10, ParticleTypes.ENCHANT, 8);
                Powers.sound(p, SoundEvents.AMETHYST_BLOCK_CHIME, 1.5f, 0.6f);
            }
            case TALARIA -> {
                var fly = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
                if (fly == null) return false;
                fly.removeModifier(Godborn.id("talaria"));
                fly.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(Godborn.id("talaria"), 1, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
                combat(p).flying = now + 200;
                Powers.push(p, new Vec3(look.x * 0.4, 0.8, look.z * 0.4));
                p.getAbilities().flying = true;
                p.onUpdateAbilities();
                Powers.particles(p, ParticleTypes.CLOUD, 30, 0.4, 0.1);
                Powers.sound(p, SoundEvents.PARROT_FLY, 1.5f, 0.8f);
            }
            case HARPE_OF_HERMES, PANTHER_CLAWS -> {
                Vec3 flat = look.multiply(1, 0, 1);
                boolean claws = gift == Gift.PANTHER_CLAWS;
                Powers.push(p, (flat.lengthSqr() < 0.001 ? flat : flat.normalize().scale(claws ? 1.2 : 1.6)).add(0, claws ? 0.45 : 0.1, 0));
                Combat c = combat(p);
                c.lunge = claws ? 12 : 7;
                c.stabbed.clear();
                Powers.softLand(p, 60);
                Powers.particles(p, ParticleTypes.CLOUD, 12, 0.3, 0.05);
                Powers.sound(p, claws ? SoundEvents.RAVAGER_ROAR : SoundEvents.BREEZE_JUMP, claws ? 0.5f : 1f, claws ? 1.9f : 1.5f);
            }
            case THYRSUS -> {
                Vec3 at = Powers.aim(p, 26);
                for (LivingEntity e : Powers.near(p, at, 5)) {
                    Powers.hurt(p, e, 7 * power);
                    e.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), p);
                    Powers.knock(e, at, 0.5, 0.35);
                }
                level.sendParticles(ParticleTypes.WITCH, at.x, at.y + 0.6, at.z, 90, 2, 0.6, 2, 0.1);
                level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.6, at.z, 4, 1, 0.3, 1, 0);
                level.playSound(null, BlockPos.containing(at), SoundEvents.SLIME_SQUISH, p.getSoundSource(), 1.5f, 0.6f);
            }
            case ENDLESS_KYLIX -> {
                var gifts = List.of(MobEffects.STRENGTH, MobEffects.SPEED, MobEffects.REGENERATION, MobEffects.RESISTANCE, MobEffects.ABSORPTION);
                var blessing = gifts.get(p.getRandom().nextInt(gifts.size()));
                for (ServerPlayer f : friends(p, 12)) {
                    f.addEffect(new MobEffectInstance(blessing, 600, blessing == MobEffects.RESISTANCE ? 0 : 1), p);
                    Powers.particles(f, ParticleTypes.WITCH, 20, 0.5, 0.1);
                }
                Powers.sound(p, SoundEvents.GENERIC_DRINK.value(), 1f, 0.8f);
            }
            case HEARTHKEEPER -> {
                blast(p, p.position(), 6, 7 * power, true);
                for (ServerPlayer f : friends(p, 8)) { f.heal(4 * power); Powers.particles(f, ParticleTypes.HEART, 5, 0.5, 0); }
                for (int r = 2; r <= 6; r += 2) ring(p, r, ParticleTypes.FLAME, r * 12);
                Powers.sound(p, SoundEvents.FIRECHARGE_USE, 1.2f, 0.7f);
            }
            case ETERNAL_FLAME -> Magic.hearth(p, 240, true);
            case SKILLET -> {
                LivingEntity e = Magic.pick(p, 6, x -> Powers.canHit(p, x));
                if (e == null) return nobody(p);
                Powers.hurt(p, e, 14 * power);
                hold(p, e, tough(e) ? 30 : 60);
                Powers.push(e, new Vec3(look.x * 0.6, tough(e) ? 0.3 : 0.8, look.z * 0.6));
                Powers.particles(e, ParticleTypes.CRIT, 50, 0.4, 0.6);
                Powers.sound(e, SoundEvents.ANVIL_LAND, 1.2f, 1.5f);
                p.sendOverlayMessage(Component.literal("BONK!").withStyle(ChatFormatting.GOLD, ChatFormatting.BOLD));
            }
        }
        return true;
    }

    private static boolean nobody(ServerPlayer p) {
        p.sendOverlayMessage(Component.literal("Look at an enemy first.").withStyle(ChatFormatting.GRAY));
        return false;
    }

    /** A divine arrow. It can't be picked up, and it vanishes soon after landing. */
    private static void shoot(ServerPlayer p, float turn, float speed, double damage, boolean sun) {
        var arrow = new net.minecraft.world.entity.projectile.arrow.Arrow(p.level(), p, new ItemStack(net.minecraft.world.item.Items.ARROW), null);
        arrow.shootFromRotation(p, p.getXRot(), p.getYRot() + turn, 0, speed, 0.4f);
        arrow.setBaseDamage(damage);
        arrow.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
        if (sun) arrow.igniteForSeconds(30);
        else arrow.setGlowingTag(true);
        arrow.addTag(Magic.ARROW);
        p.level().addFreshEntity(arrow);
        Powers.sound(p, SoundEvents.ARROW_SHOOT, 1f, sun ? 0.9f : 1.3f);
    }

    /** The end of a flight with the Talaria. */
    private static void land(ServerPlayer p) {
        var fly = p.getAttribute(net.neoforged.neoforge.common.NeoForgeMod.CREATIVE_FLIGHT);
        if (fly == null || !fly.hasModifier(Godborn.id("talaria"))) return;
        fly.removeModifier(Godborn.id("talaria"));
        if (!p.mayFly()) p.getAbilities().flying = false;
        p.onUpdateAbilities();
        Powers.softLand(p, 200);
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
            else if (g == Gift.MOONFANG && Vec3.directionFromRotation(0, victim.getYRot()).dot(p.position().subtract(victim.position()).multiply(1, 0, 1).normalize()) < -0.2) amount *= 1.4f;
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
            case PEACOCK_SCEPTER -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100, 0), p);
            case HARVEST_FLAIL, SKILLET -> Powers.knock(target, p.position(), tough(target) ? 0.3 : 1.4, tough(target) ? 0.1 : 0.45);
            case BRIAR_STAFF -> target.addEffect(new MobEffectInstance(MobEffects.POISON, 80, 1), p);
            case GOLDEN_LYRE -> {
                Powers.near(p, target.position(), 7).stream().filter(e -> e != target).min(Comparator.comparingDouble(target::distanceToSqr)).ifPresent(e -> {
                    trail(level, target.getBoundingBox().getCenter(), e.getBoundingBox().getCenter(), ParticleTypes.NOTE, 0.05);
                    Powers.hurt(p, e, 4 * power);
                });
                Powers.sound(p, SoundEvents.NOTE_BLOCK_HARP.value(), 1f, 0.8f + 0.2f * (c.streak % 5));
            }
            case HEARTPIERCER -> { for (ServerPlayer f : friends(p, 10)) if (f != p) f.heal(1); }
            case CADUCEUS -> { if (c.streak % 4 == 0) hold(p, target, 30); }
            case HARPE_OF_HERMES -> p.addEffect(new MobEffectInstance(MobEffects.SPEED, 70, Math.min(3, c.streak - 1), false, false, true), p);
            case THYRSUS -> {
                target.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 60, 1), p);
                target.addEffect(new MobEffectInstance(MobEffects.NAUSEA, 100, 0), p);
                Powers.particles(target, ParticleTypes.WITCH, 8, 0.3, 0.05);
            }
            case PANTHER_CLAWS -> target.addEffect(new MobEffectInstance(MobEffects.WITHER, 60, 1), p);
            case HEARTHKEEPER -> {
                if (target.isOnFire()) p.heal(1);
                target.igniteForSeconds(5);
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
            if (c.flying > 0 && now >= c.flying) {
                c.flying = 0;
                land(p);
            } else if (c.flying > 0 && p.tickCount % 3 == 0) Powers.particles(p, ParticleTypes.CLOUD, 2, 0.3, 0.01);
            if (now < c.mirror && p.tickCount % 6 == 0) ring(p, 1, ParticleTypes.END_ROD, 6);
            if (now < c.overheat && p.tickCount % 3 == 0) Powers.particles(p, ParticleTypes.FLAME, 2, 0.5, 0.02);
        }
        if (d.is(God.HERMES) && p.tickCount % 5 == 0 && !p.onGround() && p.isShiftKeyDown() && !p.getAbilities().flying && carries(p, Gift.TALARIA))
            p.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0, true, false, false));
        if (p.tickCount % 40 != 0) return;
        boolean apple = relic(p, Gift.HESPERIDES_APPLE);
        var health = p.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH);
        if (health != null && health.hasModifier(Godborn.id("apple")) != apple) {
            health.removeModifier(Godborn.id("apple"));
            if (apple) health.addTransientModifier(new net.minecraft.world.entity.ai.attributes.AttributeModifier(Godborn.id("apple"), 4, net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE));
            else if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
        }
        if (MARKED.size() > 64) MARKED.values().removeIf(until -> until < now);
        switch (d.parent()) {
            case POSEIDON -> {
                if (p.isInWater() && carries(p, Gift.TRITONS_CONCH)) p.addEffect(new MobEffectInstance(MobEffects.CONDUIT_POWER, 260, 0, true, false, false));
            }
            case HERA -> {
                if (held(p) == Gift.ARGUS_BLADE) for (LivingEntity e : Powers.near(p, p.position(), 14)) if (Powers.hostile(e)) e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 60, 0, true, false));
            }
            case DEMETER -> {
                if (p.tickCount % 120 == 0 && p.getFoodData().getFoodLevel() < 20 && carries(p, Gift.CORNUCOPIA)) p.getFoodData().eat(1, 0.5f);
            }
            case APOLLO -> {
                if (p.tickCount % 80 == 0 && p.getHealth() < p.getMaxHealth() && level.isBrightOutside() && level.canSeeSky(p.blockPosition()) && carries(p, Gift.SUN_DISC)) p.heal(1);
            }
            case ARTEMIS -> {
                if (level.canSeeSky(p.blockPosition()) && carries(p, Gift.SILVER_STAG)) p.addEffect(new MobEffectInstance(MobEffects.SPEED, 60, 0, true, false, false));
            }
            case HESTIA -> {
                if (carries(p, Gift.ETERNAL_FLAME)) p.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, false));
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
    static boolean tough(LivingEntity e) { return e.getMaxHealth() >= 80; }

    private static void mark(LivingEntity e, long now) {
        MARKED.put(e.getUUID(), now + 100);
        e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0));
    }

    static void hold(ServerPlayer p, LivingEntity e, int ticks) {
        e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6), p);
        e.setDeltaMovement(0, Math.min(0, e.getDeltaMovement().y), 0);
    }

    static void zap(ServerPlayer p, LivingEntity from, LivingEntity to, float damage) {
        trail(p.level(), from.getBoundingBox().getCenter(), to.getBoundingBox().getCenter(), ParticleTypes.ELECTRIC_SPARK, 0.05);
        Powers.hurt(p, to, damage);
    }

    /** Hurts and throws back everyone around a spot. Blocks are safe. */
    static void blast(ServerPlayer p, Vec3 at, double radius, float damage, boolean fire) {
        for (LivingEntity e : Powers.near(p, at, radius)) {
            Powers.hurt(p, e, damage);
            Powers.knock(e, at, tough(e) ? 0.3 : 0.9, tough(e) ? 0.1 : 0.45);
            if (fire) e.igniteForSeconds(5);
        }
    }

    static void lightning(ServerLevel level, Vec3 at) {
        LightningBolt bolt = new LightningBolt(EntityTypes.LIGHTNING_BOLT, level);
        bolt.setPos(at);
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    static void trail(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions type, double spread) {
        Vec3 way = to.subtract(from);
        int n = Math.max(1, (int) (way.length() * 3));
        for (int i = 0; i <= n; i++) { Vec3 at = from.add(way.scale((double) i / n)); level.sendParticles(type, at.x, at.y, at.z, 1, spread, spread, spread, 0); }
    }

    static void ring(Entity at, double radius, ParticleOptions type, int count) {
        if (!(at.level() instanceof ServerLevel level)) return;
        for (int i = 0; i < count; i++) {
            double a = i * Math.PI * 2 / count;
            level.sendParticles(type, at.getX() + Math.cos(a) * radius, at.getY() + 0.4, at.getZ() + Math.sin(a) * radius, 1, 0.1, 0.1, 0.1, 0.01);
        }
    }

    /** You, and every player nearby you can't or don't want to hurt. */
    static List<ServerPlayer> friends(ServerPlayer p, double range) {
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
