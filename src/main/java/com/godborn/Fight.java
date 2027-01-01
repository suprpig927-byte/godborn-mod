package com.godborn;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Small things every boss fight needs. */
final class Fight {
    private Fight() {}

    /** Everyone a boss may hurt near a spot: players, their allies and animals, but not other monsters. */
    static List<LivingEntity> foes(ServerLevel level, Mob boss, Vec3 at, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(radius + 8), e -> e != boss && e.isAlive() && !(e instanceof Monster && !Allies.isAlly(e))
                && flat(e.position(), at) < radius * radius && Math.abs(e.getY() - at.y) < 3.5);
    }

    /** Distance squared, ignoring height. */
    static double flat(Vec3 a, Vec3 b) { return (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z); }

    /** The direction along the ground. */
    static Vec3 way(Vec3 v) {
        Vec3 f = v.multiply(1, 0, 1);
        return f.lengthSqr() < 1e-4 ? Vec3.ZERO : f.normalize();
    }

    /** Bits of whatever the ground is made of. */
    static void dust(ServerLevel level, Vec3 at, int count, double spread, double speed) {
        BlockState ground = level.getBlockState(BlockPos.containing(at.x, at.y - 0.2, at.z));
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground.isAir() ? Blocks.SAND.defaultBlockState() : ground), at.x, at.y + 0.2, at.z, count, spread, 0.15, spread, speed);
    }
}
