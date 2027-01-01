package com.godborn;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/** What big and small scorpions share: the poses that the model blends between. */
public abstract class Scorpion extends Monster {
    /** What it's doing. STUCK looks like STING, and DIG, UNDER and RUMBLE all look like being underground. */
    public enum Move { NONE, RAISE, STING, STUCK, DIG, UNDER, RUMBLE, BURST, SCREECH }

    private static final EntityDataAccessor<Integer> MOVE = SynchedEntityData.defineId(Scorpion.class, EntityDataSerializers.INT);
    private final float[] pose = new float[Move.values().length], lastPose = new float[pose.length];

    protected Scorpion(EntityType<? extends Monster> type, Level level) { super(type, level); }

    public Move move() { return Move.values()[Math.clamp(entityData.get(MOVE), 0, pose.length - 1)]; }
    protected void setMove(Move m) { entityData.set(MOVE, m.ordinal()); }
    public float pose(int move, float partial) { return Mth.lerp(partial, lastPose[move], pose[move]); }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide()) return;
        Move look = switch (move()) {
            case STUCK -> Move.STING;
            case DIG, RUMBLE -> Move.UNDER;
            default -> move();
        };
        float speed = look == Move.STING ? 0.5f : look == Move.BURST ? 0.34f : look == Move.UNDER ? 0.07f : 0.12f;
        for (int i = 1; i < pose.length; i++) {
            lastPose[i] = pose[i];
            pose[i] = Mth.approach(pose[i], i == look.ordinal() ? 1 : 0, look == Move.BURST ? 0.34f : speed);
        }
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(MOVE, 0);
    }

    @Override protected SoundEvent getAmbientSound() { return SoundEvents.SPIDER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.SPIDER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.SPIDER_DEATH; }
}
