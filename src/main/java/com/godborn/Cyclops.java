package com.godborn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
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
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.item.FallingBlockEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The boss of burned Olive Hills. Up close it raises its club and slams the ground; from far away it throws boulders, and smoke
 * shows where they'll land. An arrow in the eye blinds it for a few seconds and hurts far more than anything else.
 */
public class Cyclops extends Monster implements Guardian {
    private static final EntityDataAccessor<Boolean> RAISED = SynchedEntityData.defineId(Cyclops.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> BLINDED = SynchedEntityData.defineId(Cyclops.class, EntityDataSerializers.BOOLEAN);
    private static final int WINDUP = 24, FLIGHT = 28, BLIND = 80;
    private static final double REACH = 6.5;

    private final ServerBossEvent bossBar;
    private int windup, blind, slamCooldown = 40, throwCooldown = 80, landing;
    private Vec3 landingSpot = Vec3.ZERO;
    private FallingBlockEntity boulder;
    /** Middle of the town it has taken over, if any. */
    private BlockPos town;

    public Cyclops(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.bossBar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.YELLOW, BossEvent.BossBarOverlay.NOTCHED_10);
        this.xpReward = 120;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, 260).add(Attributes.ATTACK_DAMAGE, 8).add(Attributes.ARMOR, 4)
                .add(Attributes.MOVEMENT_SPEED, 0.25).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 40)
                .add(Attributes.ATTACK_KNOCKBACK, 1.5).add(Attributes.STEP_HEIGHT, 1.6).add(Attributes.SCALE, 3.2);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(7, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    /** Ties it to a ruined town. Killing it saves the town. */
    @Override
    public void guard(BlockPos center) {
        town = center;
        setHomeTo(blockPosition(), 30);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        setHealth(getMaxHealth());
        return data;
    }

    private boolean toughened;

    /** Tougher against a group. It spawns long before anyone arrives, so this waits for the fight to start. */
    private void toughen(ServerLevel level) {
        toughened = true;
        int players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(40)).size();
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health == null || players < 2) return;
        float part = getHealth() / getMaxHealth();
        health.setBaseValue(260 + 100 * Math.min(7, players - 1));
        setHealth(getMaxHealth() * part);
    }

    public boolean raised() { return entityData.get(RAISED); }
    public boolean blinded() { return entityData.get(BLINDED); }

    @Override protected boolean isImmobile() { return super.isImmobile() || windup > 0 || blind > 0; }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (landing > 0 && --landing == 0) land(level);
        else if (landing > 0) level.sendParticles(ParticleTypes.LARGE_SMOKE, landingSpot.x, landingSpot.y + 0.2, landingSpot.z, 4, 1.4, 0.05, 1.4, 0);

        if (blind > 0) {
            if (--blind == 0) entityData.set(BLINDED, false);
            if (tickCount % 4 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getEyeY(), getZ(), 8, 0.6, 0.3, 0.6, 0.1);
            return;
        }
        LivingEntity target = getTarget();
        if (windup > 0) {
            if (--windup == 0) slam(level);
            return;
        }
        slamCooldown--;
        throwCooldown--;
        if (target == null) return;
        if (!toughened) toughen(level);
        double d = distanceTo(target);
        if (slamCooldown <= 0 && d < REACH) {
            windup = WINDUP;
            slamCooldown = getHealth() < getMaxHealth() / 2 ? 50 : 80;
            entityData.set(RAISED, true);
            getNavigation().stop();
            getLookControl().setLookAt(target);
            Powers.sound(this, SoundEvents.RAVAGER_ROAR, 1.5f, 0.6f);
        } else if (throwCooldown <= 0 && landing == 0 && d > 9 && d < 32 && hasLineOfSight(target)) {
            throwCooldown = getHealth() < getMaxHealth() / 2 ? 70 : 120;
            hurl(level, target);
        }
    }

    private void slam(ServerLevel level) {
        entityData.set(RAISED, false);
        Vec3 at = position().add(getViewVector(1f).multiply(1, 0, 1).normalize().scale(3.2));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.COARSE_DIRT.defaultBlockState()), at.x, at.y + 0.3, at.z, 90, 2, 0.3, 2, 0.2);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.5, at.z, 3, 1, 0.2, 1, 0);
        Powers.sound(this, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.7f);
        crush(level, at, 4.5, 15);
    }

    private void crush(ServerLevel level, Vec3 at, double radius, float damage) {
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(40), e -> e != this && e.isAlive() && e.distanceToSqr(at) < radius * radius
                && Math.abs(e.getY() - at.y) < 3 && (e instanceof Player || Allies.isAlly(e)))) {
            Vec3 away = e.position().subtract(at).multiply(1, 0, 1);
            if (e.hurtServer(level, damageSources().mobAttack(this), damage)) Powers.push(e, (away.lengthSqr() < 0.01 ? Vec3.ZERO : away.normalize().scale(0.9)).add(0, 0.55, 0));
        }
    }

    /** Throws a boulder at where the target is standing now. Keep moving and it misses. */
    private void hurl(ServerLevel level, LivingEntity target) {
        landingSpot = target.position();
        landing = FLIGHT;
        swing(net.minecraft.world.InteractionHand.MAIN_HAND, net.minecraft.world.item.component.SwingAnimation.DEFAULT);
        Powers.sound(this, SoundEvents.RAVAGER_ATTACK, 2f, 0.5f);
        BlockPos from = BlockPos.containing(getX(), getY() + getBbHeight() + 1, getZ());
        if (!level.getBlockState(from).isAir()) return;          // no room to show it, but it still lands
        boulder = FallingBlockEntity.fall(level, from, Blocks.MOSSY_COBBLESTONE.defaultBlockState());
        boulder.disableDrop();
        boulder.dropItem = false;
        // Work out the throw: falling blocks lose 0.04 height and 2% speed every tick.
        double drop = 0, v = 0, reach = 0, u = 1;
        for (int i = 0; i < FLIGHT; i++) {
            v = v - 0.04;
            drop += v;
            v *= 0.98;
            reach += u;
            u *= 0.98;
        }
        Vec3 way = landingSpot.subtract(boulder.position());
        boulder.setDeltaMovement(way.x / reach, (way.y - drop) / reach, way.z / reach);
        boulder.syncVelocity = true;
    }

    private void land(ServerLevel level) {
        if (boulder != null) boulder.discard();
        boulder = null;
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MOSSY_COBBLESTONE.defaultBlockState()), landingSpot.x, landingSpot.y + 0.4, landingSpot.z, 80, 1.2, 0.4, 1.2, 0.2);
        level.playSound(null, BlockPos.containing(landingSpot), SoundEvents.GENERIC_EXPLODE.value(), net.minecraft.sounds.SoundSource.HOSTILE, 1f, 1.1f);
        crush(level, landingSpot, 3, 11);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getDirectEntity() instanceof Projectile shot) {
            Vec3 to = shot.position().subtract(position()).multiply(1, 0, 1).normalize();
            boolean front = to.dot(getViewVector(1f).multiply(1, 0, 1).normalize()) > 0.3;
            if (front && shot.getY() > getY() + getBbHeight() * 0.76) {
                amount *= 2.5f;
                if (blind == 0) {
                    blind = BLIND;
                    entityData.set(BLINDED, true);
                    windup = 0;
                    entityData.set(RAISED, false);
                    Powers.sound(this, SoundEvents.RAVAGER_HURT, 2f, 0.5f);
                }
            } else amount *= 0.6f;
        } else if (blind > 0) amount *= 1.5f;
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (boulder != null) boulder.discard();
        if (town != null && level() instanceof ServerLevel level) TownData.save(level, town);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(RAISED, false);
        data.define(BLINDED, false);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("Town", BlockPos.CODEC, town);
        out.putBoolean("Toughened", toughened);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        town = in.read("Town", BlockPos.CODEC).orElse(null);
        toughened = in.getBooleanOr("Toughened", false);
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }
    @Override public void setCustomName(Component name) { super.setCustomName(name); bossBar.setName(getDisplayName()); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public float getVoicePitch() { return 0.6f; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
}
