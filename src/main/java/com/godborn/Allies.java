package com.godborn;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/** Creatures summoned by powers. They fight monsters near their summoner, never hurt players, and vanish when time is up. */
public final class Allies {
    private Allies() {}

    private static final String TAG = "godborn_ally";

    private record Ally(Mob mob, UUID owner, long until) {}
    private static final Map<UUID, Ally> ALLIES = new HashMap<>();

    public static <T extends Mob> T summon(ServerPlayer owner, EntityType<T> type, Vec3 at, int ticks, String name) {
        ServerLevel level = (ServerLevel) owner.level();
        T mob = type.create(level, EntitySpawnReason.MOB_SUMMONED);
        if (mob == null) return null;
        mob.snapTo(at.x, at.y, at.z, owner.getYRot(), 0);
        mob.addTag(TAG);
        mob.setPersistenceRequired();
        mob.setCustomName(Component.literal(owner.getScoreboardName() + "'s " + name));
        ALLIES.put(mob.getUUID(), new Ally(mob, owner.getUUID(), level.getGameTime() + ticks));
        level.addFreshEntity(mob);
        return mob;
    }

    /** Stronger powers make tougher allies. They never drop anything. */
    public static void toughen(Mob m, float power) {
        for (EquipmentSlot slot : EquipmentSlot.values()) m.setDropChance(slot, 0f);
        var health = m.getAttribute(Attributes.MAX_HEALTH);
        if (health != null) health.addTransientModifier(new AttributeModifier(Godborn.id("ally"), power - 1, AttributeModifier.Operation.ADD_MULTIPLIED_BASE));
        m.setHealth(m.getMaxHealth());
    }

    public static boolean isAlly(Entity e) { return e != null && ALLIES.containsKey(e.getUUID()); }

    /** The player who summoned this, or null. */
    public static ServerPlayer ownerOf(Entity e) {
        Ally a = e == null ? null : ALLIES.get(e.getUUID());
        return a == null || e.level().getServer() == null ? null : e.level().getServer().getPlayerList().getPlayer(a.owner);
    }

    static void tick(ServerLevel level) {
        if (ALLIES.isEmpty()) return;
        long now = level.getGameTime();
        for (Ally a : List.copyOf(ALLIES.values())) {
            if (a.mob.level() != level) continue;
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(a.owner);
            if (!a.mob.isAlive() || a.mob.isRemoved() || now >= a.until || owner == null || owner.level() != level) {
                ALLIES.remove(a.mob.getUUID());
                if (a.mob.isAlive()) {
                    Powers.particles(a.mob, ParticleTypes.POOF, 15, 0.4, 0.03);
                    a.mob.discard();
                }
                continue;
            }
            if (now % 10 != 0) continue;
            if (a.mob.distanceToSqr(owner) > 28 * 28) a.mob.teleportTo(owner.getX(), owner.getY(), owner.getZ());
            LivingEntity target = a.mob.getTarget();
            if (target != null && target.isAlive() && target.distanceToSqr(owner) < 24 * 24) continue;
            LivingEntity best = null;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, owner.getBoundingBox().inflate(16),
                    e -> e.isAlive() && !(e instanceof Player) && !isAlly(e) && Powers.hostile(e))) {
                if (best == null || e.distanceToSqr(owner) < best.distanceToSqr(owner)) best = e;
            }
            a.mob.setTarget(best);
            if (best == null && a.mob.distanceToSqr(owner) > 36) a.mob.getNavigation().moveTo(owner, 1.2);
        }
    }

    static void onTarget(LivingChangeTargetEvent e) {
        LivingEntity t = e.getNewAboutToBeSetTarget();
        if (isAlly(e.getEntity()) && (t instanceof Player || isAlly(t))) e.setCanceled(true);
    }

    static void onDamage(LivingIncomingDamageEvent e) {
        Entity by = e.getSource().getEntity();
        if (isAlly(by) && (e.getEntity() instanceof Player || isAlly(e.getEntity()))) e.setCanceled(true);
        if (by instanceof Player && by == ownerOf(e.getEntity())) e.setCanceled(true);
    }

    /** Allies saved by a crash or an unloaded area are removed when they load again. */
    static void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide() && e.loadedFromDisk() && e.getEntity().entityTags().contains(TAG)) e.setCanceled(true);
    }

    static void clear() {
        for (Ally a : ALLIES.values()) a.mob.discard();
        ALLIES.clear();
    }
}
