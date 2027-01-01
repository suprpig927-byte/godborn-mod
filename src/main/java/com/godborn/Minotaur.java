package com.godborn;

import java.util.HashSet;
import java.util.Set;
import net.minecraft.util.Mth;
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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * The first boss. From far away he paws the ground, then charges: make him hit a wall and he's stunned, taking double damage.
 * Up close he lifts his axe and slams it down, sending a shockwave along the ground that you have to jump over. At half health he
 * roars and his eyes light up: from then on he charges twice in a row and whirls his axe around him, which leaves him dizzy.
 */
public class Minotaur extends Monster {
    /** What he's doing. Each one has its own pose in the model. */
    public enum Move { NONE, PAW, CHARGE, STUN, LIFT, SLAM, WHIRL, ROAR }

    public static final int WHIRL_TIME = 40;
    private static final int PAW_TIME = 22, CHARGE_TIME = 30, STUN_TIME = 70, DIZZY_TIME = 45, LIFT_TIME = 20, SLAM_TIME = 14, ROAR_TIME = 36;
    private static final double SCALE = 1.7, HEALTH = 200, WAVE_REACH = 9, WHIRL_REACH = 4.4;

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Minotaur.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> ENRAGED = SynchedEntityData.defineId(Minotaur.class, EntityDataSerializers.BOOLEAN);

    private final ServerBossEvent bossBar;
    /** Ticks left in this move, and until each of the others is ready again. */
    private int left, rest = 20, chargeCooldown = 60, slamCooldown = 60, whirlCooldown = 60;
    private boolean chargeAgain, toughened;
    private Vec3 direction = Vec3.ZERO;
    private Vec3 waveFrom = Vec3.ZERO;
    private double wave = -1;
    private final Set<LivingEntity> waveHit = new HashSet<>();

    public Minotaur(EntityType<? extends Monster> type, Level level) {
        super(type, level);
        this.bossBar = new ServerBossEvent(getUUID(), getDisplayName(), BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10);
        this.xpReward = 100;
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes().add(Attributes.MAX_HEALTH, HEALTH).add(Attributes.ATTACK_DAMAGE, 11).add(Attributes.ARMOR, 6)
                .add(Attributes.MOVEMENT_SPEED, 0.27).add(Attributes.KNOCKBACK_RESISTANCE, 0.9).add(Attributes.FOLLOW_RANGE, 32)
                .add(Attributes.ATTACK_KNOCKBACK, 1).add(Attributes.STEP_HEIGHT, 1.1).add(Attributes.SCALE, SCALE);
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
        setHealth(getMaxHealth());
        return data;
    }

    /** Runs once, when a fight starts: tougher against a group. It lives in its maze long before anyone arrives. */
    private void toughen(ServerLevel level) {
        toughened = true;
        setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);        // ones from the first version held a separate axe and were smaller
        setBase(Attributes.SCALE, SCALE);
        setBase(Attributes.ATTACK_DAMAGE, 11);
        int players = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(40)).size();
        float part = getHealth() / getMaxHealth();
        setBase(Attributes.MAX_HEALTH, HEALTH + 80 * Math.clamp(players - 1, 0, 7));
        setHealth(getMaxHealth() * part);
    }

    private void setBase(net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> what, double value) {
        var a = getAttribute(what);
        if (a != null) a.setBaseValue(value);
    }

    // ------------------------------------------------------------------ what the model needs to know

    private final float[] pose = new float[Move.values().length], lastPose = new float[pose.length];
    private Move shown = Move.NONE;
    private int shownFor;

    public Move move() { return Move.values()[Math.clamp(entityData.get(MOVE), 0, pose.length - 1)]; }
    public boolean enraged() { return entityData.get(ENRAGED); }
    public float pose(int move, float partial) { return Mth.lerp(partial, lastPose[move], pose[move]); }
    public float moveTime(float partial) { return shownFor + partial; }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        Move now = move();
        shownFor = now == shown ? shownFor + 1 : 0;
        shown = now;
        float speed = now == Move.SLAM ? 0.5f : now == Move.LIFT ? 0.12f : 0.2f;
        for (int i = 1; i < pose.length; i++) {
            lastPose[i] = pose[i];
            pose[i] = Mth.approach(pose[i], i == now.ordinal() ? 1 : 0, speed);
        }
        if (now == Move.NONE && enraged() && tickCount % 8 == 0) {       // steaming from the nose
            Vec3 nose = getEyePosition().add(Vec3.directionFromRotation(getXRot(), getYHeadRot()).scale(1.5)).add(0, -0.3, 0);
            level().addParticle(ParticleTypes.WHITE_SMOKE, nose.x, nose.y, nose.z, 0, -0.03, 0);
        }
    }

    // ------------------------------------------------------------------ the fight

    /** He only walks around between moves. */
    @Override protected boolean isImmobile() { return super.isImmobile() || move() != Move.NONE; }

    private void begin(Move m, int ticks) {
        entityData.set(MOVE, m.ordinal());
        left = ticks;
        if (m != Move.NONE) getNavigation().stop();
    }

    @Override
    public void aiStep() {
        super.aiStep();
        if (!(level() instanceof ServerLevel level) || !isAlive()) return;
        bossBar.setProgress(getHealth() / getMaxHealth());
        if (wave >= 0) spreadWave(level);

        if (!enraged() && getHealth() < getMaxHealth() / 2 && move() != Move.CHARGE) {
            entityData.set(ENRAGED, true);
            setBase(Attributes.MOVEMENT_SPEED, 0.32);
            begin(Move.ROAR, ROAR_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_ROAR, 3f, 0.6f);
            Powers.particles(this, ParticleTypes.ANGRY_VILLAGER, 15, 0.8, 0);
            for (LivingEntity e : foes(level, position(), 7)) Powers.push(e, flat(e.position().subtract(position())).scale(1.1).add(0, 0.4, 0));
        }

        LivingEntity target = getTarget();
        left--;
        switch (move()) {
            case NONE -> choose(level, target);
            case PAW -> {
                if (target != null && left > 6) aim(target);          // stops tracking just before he goes: that's your moment to dodge
                level.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, getX(), getY() + 0.2, getZ(), 2, 0.5, 0.1, 0.5, 0.02);
                if (left <= 0) {
                    begin(Move.CHARGE, CHARGE_TIME);
                    Powers.sound(this, SoundEvents.RAVAGER_ATTACK, 2f, 0.7f);
                }
            }
            case CHARGE -> charge(level, target);
            case STUN -> {
                if (tickCount % 5 == 0) level.sendParticles(ParticleTypes.CRIT, getX(), getY() + getBbHeight() * 0.9, getZ(), 6, 0.5, 0.1, 0.5, 0.1);
                if (left <= 0) relax(15);
            }
            case LIFT -> {
                if (target != null && left > 7) aim(target);
                if (left <= 0) slam(level);
            }
            case SLAM -> { if (left <= 0) relax(enraged() ? 12 : 22); }
            case WHIRL -> whirl(level, target);
            case ROAR -> {
                if (left == ROAR_TIME - 10) level.sendParticles(ParticleTypes.EXPLOSION, getX(), getY() + 1, getZ(), 6, 1.5, 0.3, 1.5, 0);
                if (left <= 0) relax(5);
            }
        }
    }

    private void relax(int ticks) {
        begin(Move.NONE, 0);
        rest = ticks;
    }

    private void choose(ServerLevel level, LivingEntity target) {
        chargeCooldown--;
        slamCooldown--;
        whirlCooldown--;
        if (target == null) return;
        if (!toughened) toughen(level);
        if (--rest > 0 || !onGround()) return;
        double d = distanceTo(target);
        if (enraged() && whirlCooldown <= 0 && d < WHIRL_REACH) {
            whirlCooldown = 200;
            begin(Move.WHIRL, WHIRL_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_ATTACK, 2f, 0.9f);
        } else if (slamCooldown <= 0 && d < 5) {
            slamCooldown = enraged() ? 70 : 110;
            aim(target);
            begin(Move.LIFT, LIFT_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_ROAR, 1.5f, 1.2f);
        } else if (chargeCooldown <= 0 && d > 5 && d < 20 && hasLineOfSight(target)) {
            chargeCooldown = enraged() ? 90 : 150;
            chargeAgain = enraged();
            begin(Move.PAW, PAW_TIME);
            Powers.sound(this, SoundEvents.RAVAGER_ROAR, 1.5f, 1f);
        }
    }

    private void charge(ServerLevel level, LivingEntity target) {
        face(direction);
        setDeltaMovement(direction.x * 0.85, getDeltaMovement().y, direction.z * 0.85);
        dust(level, position(), 3, 0.3);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(0.5), this::isFoe)) {
            if (e.hurtServer(level, damageSources().mobAttack(this), 14f)) Powers.push(e, direction.scale(1.3).add(0, 0.6, 0));
        }
        if (horizontalCollision && left < CHARGE_TIME - 3) {
            begin(Move.STUN, STUN_TIME);
            Powers.sound(this, SoundEvents.ANVIL_LAND, 1.2f, 0.5f);
            Powers.particles(this, ParticleTypes.EXPLOSION, 3, 0.6, 0);
            BlockPos wall = BlockPos.containing(position().add(direction.scale(getBbWidth())).add(0, 1, 0));
            BlockState hit = level.getBlockState(wall);
            if (!hit.isAir()) level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, hit), wall.getX() + 0.5, wall.getY() + 1, wall.getZ() + 0.5, 50, 0.6, 1, 0.6, 0.1);
        } else if (left <= 0) {
            if (chargeAgain && target != null) {                       // furious: he turns around and comes straight back
                chargeAgain = false;
                aim(target);
                begin(Move.PAW, PAW_TIME - 8);
                Powers.sound(this, SoundEvents.RAVAGER_ROAR, 1.5f, 1.3f);
            } else relax(15);
        }
    }

    /** Brings the axe down in front of him and starts the shockwave. */
    private void slam(ServerLevel level) {
        begin(Move.SLAM, SLAM_TIME);
        Vec3 at = position().add(direction.scale(3));
        for (LivingEntity e : foes(level, at, 2.6)) {
            waveHit.add(e);
            if (e.hurtServer(level, damageSources().mobAttack(this), 16f)) Powers.push(e, direction.scale(0.8).add(0, 0.5, 0));
        }
        waveFrom = at;
        wave = 1;
        dust(level, at, 60, 1.2);
        level.sendParticles(ParticleTypes.EXPLOSION, at.x, at.y + 0.4, at.z, 2, 0.6, 0.1, 0.6, 0);
        Powers.sound(this, SoundEvents.GENERIC_EXPLODE.value(), 1.2f, 0.8f);
        Powers.sound(this, SoundEvents.ANVIL_LAND, 0.8f, 0.6f);
    }

    /** A ring of broken ground that runs outwards. Jump over it. */
    private void spreadWave(ServerLevel level) {
        wave += 0.5;
        if (wave > WAVE_REACH) {
            wave = -1;
            waveHit.clear();
            return;
        }
        int puffs = (int) (wave * 5);
        for (int i = 0; i < puffs; i++) {
            double a = Mth.TWO_PI * i / puffs;
            dust(level, waveFrom.add(Math.cos(a) * wave, 0, Math.sin(a) * wave), 3, 0.15);
        }
        for (LivingEntity e : foes(level, waveFrom, wave + 0.6)) {
            double d = Math.sqrt(flatDistanceSqr(e.position(), waveFrom));
            if (d < wave - 0.8 || e.getY() > waveFrom.y + 0.45 || !waveHit.add(e)) continue;
            if (e.hurtServer(level, damageSources().mobAttack(this), 7f)) Powers.push(e, flat(e.position().subtract(waveFrom)).scale(0.5).add(0, 0.45, 0));
        }
    }

    /** Spins towards you with the axe held out. Afterwards he's dizzy. */
    private void whirl(ServerLevel level, LivingEntity target) {
        if (target != null && left > 4) {
            Vec3 way = flat(target.position().subtract(position())).scale(0.17);
            setDeltaMovement(way.x, getDeltaMovement().y, way.z);
        }
        if (left % 5 == 0) {
            Powers.sound(this, SoundEvents.PLAYER_ATTACK_SWEEP, 1.5f, 0.6f);
            for (int i = 0; i < 6; i++) level.sendParticles(ParticleTypes.SWEEP_ATTACK, getX() + Math.cos(i * 1.05) * 3, getY() + 1.6, getZ() + Math.sin(i * 1.05) * 3, 1, 0, 0, 0, 0);
            for (LivingEntity e : foes(level, position(), WHIRL_REACH)) {
                if (e.hurtServer(level, damageSources().mobAttack(this), 6f)) Powers.push(e, flat(e.position().subtract(position())).scale(0.6).add(0, 0.3, 0));
            }
        }
        if (left <= 0) begin(Move.STUN, DIZZY_TIME);
    }

    // ------------------------------------------------------------------ helpers

    private boolean isFoe(LivingEntity e) { return e != this && e.isAlive() && !(e instanceof Monster && !Allies.isAlly(e)); }

    private java.util.List<LivingEntity> foes(ServerLevel level, Vec3 at, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius + 5), e -> isFoe(e) && flatDistanceSqr(e.position(), at) < radius * radius && Math.abs(e.getY() - at.y) < 3);
    }

    private static double flatDistanceSqr(Vec3 a, Vec3 b) { return (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z); }

    private static Vec3 flat(Vec3 v) {
        Vec3 f = v.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-4 ? Vec3.ZERO : f.normalize();
    }

    /** Bits of whatever the ground is made of. */
    private void dust(ServerLevel level, Vec3 at, int count, double spread) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.COARSE_DIRT.defaultBlockState() : ground), at.x, at.y + 0.15, at.z, count, spread, 0.1, spread, 0.15);
    }

    private void aim(LivingEntity target) {
        Vec3 way = flat(target.position().subtract(position()));
        if (way != Vec3.ZERO) direction = way;
        face(direction);
    }

    private void face(Vec3 dir) {
        float yaw = (float) Math.toDegrees(Math.atan2(-dir.x, dir.z));
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        return super.hurtServer(level, source, move() == Move.STUN ? amount * 2 : amount);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(MOVE, 0);
        data.define(ENRAGED, false);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putBoolean("Enraged", enraged());
        out.putBoolean("Toughened", toughened);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        entityData.set(ENRAGED, in.getBooleanOr("Enraged", false));
        toughened = in.getBooleanOr("Toughened", false);
    }

    @Override public void startSeenByPlayer(ServerPlayer p) { super.startSeenByPlayer(p); bossBar.addPlayer(p); }
    @Override public void stopSeenByPlayer(ServerPlayer p) { super.stopSeenByPlayer(p); bossBar.removePlayer(p); }
    @Override public void setCustomName(Component name) { super.setCustomName(name); bossBar.setName(getDisplayName()); }
    @Override public boolean removeWhenFarAway(double distance) { return false; }
    @Override protected SoundEvent getAmbientSound() { return SoundEvents.RAVAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.RAVAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.RAVAGER_DEATH; }
}
