package com.godborn;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.Vec3;

/**
 * The first boss. It paws the ground, then charges in a straight line. Dodge so it hits a wall: that stuns it,
 * and it takes double damage until it recovers. Below half health it gets faster and charges more often.
 */
public class Minotaur extends Monster {
    private static final int WINDUP = 22, CHARGE = 30, STUN = 70;

    private final ServerBossEvent bossBar;
    private int chargeCooldown = 100, windup, charging, stunned;
    private Vec3 direction = Vec3.ZERO;
    private boolean enraged;

    public Minotaur(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.bossBar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        this.xpReward = 100;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 200).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.ARMOR, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 0.8).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.SCALE, 1.45);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 12f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Content.LABRYS.get()));
        setDropChance(EquipmentSlot.MAINHAND, 0f);       // the loot table drops a fresh one
        // Tougher against a group.
        int players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(40)).size();
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health != null && players > 1) health.setBaseValue(200 + 80 * Math.min(7, players - 1));
        setHealth(getMaxHealth());
        return data;
    }

    /** Standing still while winding up or stunned. */
    @Override
    protected boolean isImmobile() { return super.isImmobile() || windup > 0 || stunned > 0 || charging > 0; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        bossBar.setProgress(getHealth() / getMaxHealth());

        if (!enraged && getHealth() < getMaxHealth() / 2) {
            enraged = true;
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.33);
            Powers.sound(this, SoundEvents.RAVAGER_ROAR, 2f, 0.7f);
            Powers.particles(this, ParticleTypes.ANGRY_VILLAGER, 15, 0.8, 0);
        }

        if (stunned > 0) {
            stunned--;
            if (tickCount % 5 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() + 0.2, getZ(), 6, 0.4, 0.1, 0.4, 0.1);
            return;
        }
        if (windup > 0) {
            LivingEntity target = getTarget();
            if (target != null && windup > 6) {          // stops tracking just before it goes: that's your moment to dodge
                direction = target.position().subtract(position()).multiply(1, 0, 1).normalize();
                face(direction);
            }
            level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 2, 0.5, 0.1, 0.5, 0.02);
            if (--windup == 0) {
                charging = CHARGE;
                Powers.sound(this, SoundEvents.RAVAGER_ATTACK, 2f, 0.7f);
            }
            return;
        }
        if (charging > 0) {
            charge(level);
            return;
        }
        LivingEntity target = getTarget();
        if (--chargeCooldown <= 0 && target != null && onGround()) {
            double d = distanceToSqr(target);
            if (d > 25 && d < 400 && hasLineOfSight(target)) {
                windup = WINDUP;
                chargeCooldown = enraged ? 90 : 160;
                getNavigation().stop();
                Powers.sound(this, SoundEvents.RAVAGER_ROAR, 1.5f, 1f);
            }
        }
    }

    private void charge(ServerLevel level) {
        face(direction);
        setDeltaMovement(direction.x * 0.85, getDeltaMovement().y, direction.z * 0.85);
        level.sendParticles(ParticleTypes.POOF, getX(), getY() + 0.1, getZ(), 3, 0.3, 0.1, 0.3, 0.02);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5), e -> e != this && e.isAlive() && !(e instanceof Monster && !Allies.isAlly(e)))) {
            if (e.hurtServer(level, damageSources().mobAttack(this), 14f)) Powers.push(e, direction.scale(1.3).add(0, 0.6, 0));
        }
        charging--;
        if (horizontalCollision && charging < CHARGE - 3) {
            charging = 0;
            stunned = STUN;
            Powers.sound(this, SoundEvents.ANVIL_LAND, 1.2f, 0.5f);
            Powers.particles(this, ParticleTypes.EXPLOSION, 3, 0.6, 0);
        }
    }

    private void face(Vec3 dir) {
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return super.hurtServer(level, source, stunned > 0 ? amount * 2 : amount);
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }
    @Override public void setCustomName(Component name) { super.setCustomName(name); bossBar.setName(getDisplayName()); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
}
