package com.godborn;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingHealEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Blessings, weaknesses, and favor for slaying monsters. */
public final class Events {
    private Events() {}

    static void register(IEventBus bus) {
        bus.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) Progress.applyStats(p);
        });
        bus.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            Progress.applyStats(p);
            if (!e.isEndConquered()) p.setHealth(p.getMaxHealth());      // wake up with your bonus hearts filled
            if (!e.isEndConquered()) Ships.onRespawn(p);
        });
        bus.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (!(e.getEntity() instanceof ServerPlayer p)) return;
            Powers.forget(p);
            Gifts.forget(p);
            TownData.forget(p);
        });
        bus.addListener(Events::onPlayerTick);
        bus.addListener((LevelTickEvent.Post e) -> {
            if (!(e.getLevel() instanceof ServerLevel level)) return;
            Allies.tick(level);
            TownData.tick(level);
            Magic.tick(level);
        });
        bus.addListener(Allies::onDamage);
        bus.addListener(Events::onDamage);
        bus.addListener(Events::onHeal);
        bus.addListener(Events::onFall);
        bus.addListener(net.neoforged.bus.api.EventPriority.HIGH, Gifts::onDeath);
        bus.addListener(Events::onDeath);
        bus.addListener(Allies::onTarget);
        bus.addListener(Gifts::onTarget);
        bus.addListener(Magic::onTarget);
        bus.addListener(Magic::onEat);
        bus.addListener(Allies::onJoin);
        bus.addListener((ServerStoppingEvent e) -> { Allies.clear(); Gifts.clear(); Magic.clear(); Ships.clear(); });
        bus.addListener(GreekVillages::onServerStart);
        bus.addListener(GodbornCommand::register);
    }

    private static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (p.tickCount % 40 == 0) {
            Hunt.tick(p);
            TownData.visit(p);
        }
        Ships.tick(p);
        GodData d = GodData.of(p);
        God god = d.parent();
        if (god == null) return;
        Powers.tick(p);
        Gifts.tick(p, d);
        Magic.tick(p, d);
        if (p.tickCount % 20 == 0) {
            Level level = p.level();
            switch (god) {
                case POSEIDON -> {
                    if (p.isInWater()) {
                        quiet(p, new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, false));
                        quiet(p, new MobEffectInstance(MobEffects.DOLPHINS_GRACE, 60, 0, true, false, false));
                    }
                }
                case HADES -> {
                    boolean dark = level.isDarkOutside() || !level.canSeeSky(p.blockPosition());
                    if (dark) quiet(p, new MobEffectInstance(MobEffects.NIGHT_VISION, 300, 0, true, false, false));
                }
                case HEPHAESTUS -> quiet(p, new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 60, 0, true, false, false));
                case ATHENA -> {
                    if (d.buffUntil() > level.getGameTime()) Powers.particles(p, ParticleTypes.END_ROD, 6, 0.6, 0.01);
                }
                default -> {}
            }
        }
        int ichor = d.rank(Skill.ICHOR);
        if (ichor > 0 && p.tickCount % (160 / ichor) == 0 && p.getHealth() < p.getMaxHealth()) p.heal(1f);
    }

    private static void quiet(ServerPlayer p, MobEffectInstance effect) { p.addEffect(effect); }

    private static void onDamage(LivingIncomingDamageEvent e) {
        LivingEntity victim = e.getEntity();
        if (victim.level().isClientSide() || e.isCanceled()) return;
        DamageSource source = e.getSource();
        float amount = e.getAmount();

        if (source.getEntity() instanceof ServerPlayer attacker && attacker != victim) {
            GodData d = GodData.of(attacker);
            if (!Powers.powerDamage) {
                if (d.is(God.ATHENA) || d.is(God.APHRODITE) || d.is(God.HERA) && Gifts.friends(attacker, 16).size() < 2) amount *= 0.9f;
                if (d.is(God.APOLLO) && source.getDirectEntity() instanceof net.minecraft.world.entity.projectile.arrow.AbstractArrow) amount *= 1.25f;
                if (d.is(God.ARTEMIS) && victim.getHealth() >= victim.getMaxHealth()) amount *= 1.4f;
                if (d.is(God.ARES)) amount *= 1f + 0.4f * (1f - attacker.getHealth() / attacker.getMaxHealth());
            }
            amount = Gifts.strike(attacker, victim, amount);
            Gifts.attacked(attacker);
            if (victim.getMaxHealth() >= 40) amount *= 1f + 0.1f * d.rank(Skill.MONSTER_SLAYER);
        }

        if (victim instanceof ServerPlayer p && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            GodData d = GodData.of(p);
            if (d.is(God.ZEUS) && source.is(DamageTypeTags.IS_LIGHTNING) || d.is(God.HEPHAESTUS) && source.is(DamageTypeTags.IS_FIRE)) {
                e.setCanceled(true);
                return;
            }
            if (source.getEntity() != null && p.getRandom().nextFloat() < 0.05f * d.rank(Skill.REFLEXES)) {
                Powers.particles(p, ParticleTypes.CLOUD, 8, 0.3, 0.05);
                Powers.sound(p, SoundEvents.PLAYER_ATTACK_NODAMAGE, 1f, 1.5f);
                e.setCanceled(true);
                return;
            }
            if (Magic.spared(p, d, source, amount)) {
                e.setCanceled(true);
                return;
            }
            if (d.is(God.ARTEMIS) && source.getDirectEntity() != null && source.getDirectEntity() == source.getEntity()) amount *= 1.1f;
            if (Magic.nearHera(p)) amount *= 0.9f;
            if (d.is(God.ATHENA)) {
                amount *= Gifts.held(p) == Gift.GORGON_AEGIS ? 0.7f : 0.88f;
                if (d.buffUntil() > p.level().getGameTime()) {
                    amount *= 0.5f;
                    if (!Powers.powerDamage && source.getEntity() instanceof LivingEntity by && by != p) Powers.hurt(p, by, amount * 0.6f);
                }
            }
        }
        e.setAmount(amount);
    }

    private static void onHeal(LivingHealEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        GodData d = GodData.of(p);
        if (d.is(God.ARES) && d.buffUntil() > p.level().getGameTime()) e.setCanceled(true);
    }

    private static void onFall(LivingFallEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (Powers.softLanding(p) || Gifts.held(p) == Gift.WARBRINGER && GodData.of(p).is(God.ARES) || Gifts.relic(p, Gift.STORM_FEATHER)) e.setDamageMultiplier(0f);
        else e.setDamageMultiplier(e.getDamageMultiplier() * (1f - 0.25f * GodData.of(p).rank(Skill.WINGED_SANDALS)) * (GodData.of(p).is(God.HERMES) ? 0.5f : 1f));
    }

    private static void onDeath(LivingDeathEvent e) {
        LivingEntity dead = e.getEntity();
        if (e.isCanceled() || !(dead.level() instanceof ServerLevel level) || Allies.isAlly(dead)) return;
        Hunt.onKill(level, dead);
        if (dead instanceof Minotaur || dead instanceof Guardian) {       // a boss is a team effort
            for (ServerPlayer p : level.players()) if (p.distanceToSqr(dead) < 48 * 48) Progress.addFavor(p, 250);
            return;
        }
        ServerPlayer killer = e.getSource().getEntity() instanceof ServerPlayer p ? p : Allies.ownerOf(e.getSource().getEntity());
        if (killer != null && Powers.hostile(dead) && Gifts.relic(killer, Gift.ENDLESS_KYLIX)) {
            killer.heal(2);
            killer.getFoodData().eat(2, 0.5f);
        }
        if (killer != null && Powers.hostile(dead)) Progress.addFavor(killer, Math.max(4, Math.round(dead.getMaxHealth() / 4)));
    }
}
