package com.godborn;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.BossEvent;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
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
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The boss of buried Oasis Town. It rears up and strikes with its tail: step aside and the stinger gets stuck in the ground, which is
 * the time to hit it. It also digs under the sand and bursts out beneath you, so keep moving when the ground shakes. Arrows bounce
 * off its shell. At half health it screeches for its young and starts striking faster.
 */
public class GiantScorpion extends Scorpion implements Guardian {
    private static final int RAISE_TIME = 24, STUCK_TIME = 60, DIG_TIME = 18, UNDER_TIME = 70, RUMBLE_TIME = 16, BURST_TIME = 12, SCREECH_TIME = 36;
    private static final double HEALTH = 240;

    private final ServerBossEvent bossBar;
    private int left, rest = 20, stingCooldown = 50, digCooldown = 120;
    private boolean toughened, furious;
    private Vec3 aim = Vec3.ZERO;
    private BlockPos town;

    public GiantScorpion(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.bossBar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10);
        this.xpReward = 120;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 9).add(Attributes.ARMOR, 8)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 1).add(Attributes.FOLLOW_RANGE, 36)
                .add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.STEP_HEIGHT, 2.1).add(Attributes.SCALE, 3.4);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.0, true));
        goalSelector.addGoal(5, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(8, new LookAtPlayerGoal(this, Player.class, 16f));
        goalSelector.addGoal(8, new RandomLookAroundGoal(this));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, true));
    }

    @Override
    public void guard(BlockPos center) {
        town = center;
        setHomeTo(blockPosition(), 26);
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, EntitySpawnReason reason, SpawnGroupData group) {
        SpawnGroupData data = super.finalizeSpawn(level, difficulty, reason, group);
        setHealth(getMaxHealth());
        return data;
    }

    /** Runs once, when a fight starts: tougher against a group. */
    private void toughen(ServerLevel level) {
        toughened = true;
        int players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(40)).size();
        var health = getAttribute(Attributes.MAX_HEALTH);
        if (health == null || players < 2) return;
        float part = getHealth() / getMaxHealth();
        health.setBaseValue(HEALTH + 90 * Math.min(7, players - 1));
        setHealth(getMaxHealth() * part);
    }

    public boolean buried() { return move() == Move.UNDER || move() == Move.RUMBLE; }

    @Override protected boolean isImmobile() { return super.isImmobile() || move() != Move.NONE; }
    @Override public boolean isPushable() { return !buried() && super.isPushable(); }

    private void begin(Move m, int ticks) {
        setMove(m);
        left = ticks;
        if (m != Move.NONE) getNavigation().stop();
    }

    private void relax(int ticks) {
        begin(Move.NONE, 0);
        rest = ticks;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        bossBar.setProgress(getHealth() / getMaxHealth());
        LivingEntity target = getTarget();
        if (!furious && getHealth() < getMaxHealth() / 2 && (move() == Move.NONE || move() == Move.STUCK)) {
            furious = true;
            begin(Move.SCREECH, SCREECH_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_ROAR, 3f, 1.5f);
            var speed = getAttribute(Attributes.MOVEMENT_SPEED);
            if (speed != null) speed.setBaseValue(0.32);
            return;
        }
        left--;
        switch (move()) {
            case NONE -> choose(level, target);
            case RAISE -> {
                if (target != null && left > 7) aim(target);           // stops following you just before it strikes
                if (left % 6 == 0) Powers.sound(this, SoundEvents.SPIDER_AMBIENT, 2f, 0.5f);
                if (left <= 0) sting(level);
            }
            case STING, STUCK -> {
                if (tickCount % 5 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight(), getZ(), 6, 1, 0.3, 1, 0.1);
                if (left <= 0) relax(furious ? 10 : 20);
            }
            case DIG -> {
                Fight.dust(level, position(), 25, 1.6, 0.2);
                if (left <= 0) begin(Move.UNDER, UNDER_TIME);
            }
            case UNDER -> chase(level, target);
            case RUMBLE -> {
                Fight.dust(level, position(), 30, 1.8, 0.35);
                if (left <= 0) burst(level);
            }
            case BURST -> { if (left <= 0) relax(25); }
            case SCREECH -> {
                if (left == SCREECH_TIME / 2) callYoung(level);
                if (left <= 0) relax(5);
            }
        }
    }

    private void choose(ServerLevel level, LivingEntity target) {
        stingCooldown--;
        digCooldown--;
        if (target == null) return;
        if (!toughened) toughen(level);
        if (--rest > 0 || !onGround()) return;
        double d = distanceTo(target);
        if (stingCooldown <= 0 && d < 7.5) {
            stingCooldown = furious ? 65 : 110;
            aim(target);
            begin(Move.RAISE, furious ? RAISE_TIME - 6 : RAISE_TIME);
        } else if (digCooldown <= 0 && d < 30 || d > 14 && digCooldown < 60) {
            digCooldown = furious ? 190 : 260;
            begin(Move.DIG, DIG_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_STUNNED, 1.5f, 0.6f);
        }
    }

    /** The tail comes down in front of it. If it misses, the stinger stays stuck for a while. */
    private void sting(ServerLevel level) {
        boolean hit = false;
        Vec3 at = position().add(aim.scale(4.3));
        for (LivingEntity e : Fight.foes(level, this, at, 2.2)) {
            if (!e.hurtServer(level, damageSources().mobAttack(this), 13f)) continue;
            hit = true;
            e.addEffect(new MobEffectInstance(MobEffects.POISON, 120, 1), this);
            Powers.push(e, aim.scale(0.5).add(0, 0.35, 0));
        }
        Fight.dust(level, at, 50, 0.9, 0.25);
        Powers.sound(this, SoundEvents.ANVIL_LAND, 1f, 0.7f);
        begin(hit ? Move.STING : Move.STUCK, hit ? 14 : STUCK_TIME);
    }

    /** Underground: a trail of sand runs towards you, then stops and shakes. */
    private void chase(ServerLevel level, LivingEntity target) {
        Fight.dust(level, position(), 14, 0.8, 0.2);
        if (tickCount % 8 == 0) Powers.sound(this, SoundEvents.RAVAGER_STEP, 1.5f, 0.6f);
        boolean there = false;
        if (target != null) {
            Vec3 way = target.position().subtract(position()).multiply(1, 0, 1);
            there = way.lengthSqr() < 2.2;
            Vec3 v = Fight.way(way).scale(Math.min(0.42, way.length() * 0.3));
            setDeltaMovement(v.x, getDeltaMovement().y, v.z);
            aim(target);
        }
        if (left <= 0 || there && left < UNDER_TIME - 25) {
            setDeltaMovement(0, getDeltaMovement().y, 0);
            begin(Move.RUMBLE, RUMBLE_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_STUNNED, 2f, 0.5f);
        }
    }

    private void burst(ServerLevel level) {
        begin(Move.BURST, BURST_TIME);
        for (LivingEntity e : Fight.foes(level, this, position(), 3.4)) {
            if (e.hurtServer(level, damageSources().mobAttack(this), 12f)) Powers.push(e, Fight.way(e.position().subtract(position())).scale(0.6).add(0, 0.95, 0));
        }
        Fight.dust(level, position(), 140, 2, 0.5);
        level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 0.5, getZ(), 3, 1, 0.2, 1, 0);
        Powers.sound(this, SoundEvents.GENERIC_EXPLODE.value(), 1.3f, 0.7f);
    }

    private void callYoung(ServerLevel level) {
        int count = 3 + Math.min(3, bossBar.getPlayers().size() - 1);
        for (int i = 0; i < count; i++) {
            Scorpling s = Content.SCORPLING.get().create(level, EntitySpawnReason.MOB_SUMMONED);
            if (s == null) return;
            double a = Math.PI * 2 * i / count;
            s.snapTo(getX() + Math.cos(a) * 4, getY() + 0.5, getZ() + Math.sin(a) * 4, getRandom().nextFloat() * 360, 0);
            if (getTarget() != null) s.setTarget(getTarget());
            level.addFreshEntity(s);
            Fight.dust(level, s.position(), 20, 0.4, 0.2);
        }
    }

    private void aim(LivingEntity target) {
        Vec3 way = Fight.way(target.position().subtract(position()));
        if (way != Vec3.ZERO) aim = way;
        float yaw = (float) Math.toDegrees(Math.atan2(-aim.x, aim.z));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (buried() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        if (move() == Move.STUCK) amount *= 2;
        else if (source.getDirectEntity() instanceof Projectile) {
            amount *= 0.25f;
            Powers.sound(this, SoundEvents.ANVIL_LAND, 0.4f, 1.8f);
        }
        return super.hurtServer(level, source, amount);
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (town != null && level() instanceof ServerLevel level) TownData.save(level, town);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.storeNullable("Town", BlockPos.CODEC, town);
        out.putBoolean("Toughened", toughened);
        out.putBoolean("Furious", furious);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        town = in.read("Town", BlockPos.CODEC).orElse(null);
        toughened = in.getBooleanOr("Toughened", false);
        furious = in.getBooleanOr("Furious", false);
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }
    @Override public void setCustomName(Component name) { super.setCustomName(name); bossBar.setName(getDisplayName()); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override public float getVoicePitch() { return 0.45f; }
}
