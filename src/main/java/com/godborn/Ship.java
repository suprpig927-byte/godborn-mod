package com.godborn;

import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.VehicleEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.entity.PartEntity;

/** A ship you can sail. The captain's own game steers it, like a vanilla boat, and everyone else rides along. */
public class Ship extends VehicleEntity {
    public final ShipKind kind;
    private final Deck[] decks;

    /** The captain's keys: turning (-1 to 1), going (-1 to 1), and rising or diving (-1 to 1). */
    private float steer, go, lift;
    private float pace, spin;
    private double wasX, wasY, wasZ;
    /** How fast it's really moving, in blocks a tick, and how far the oars have swung. */
    public float speed, row, rowBefore;
    private int reload, still = 20;
    private double sailed;

    public Ship(EntityType<? extends Ship> type, Level level, ShipKind kind) {
        super(type, level);
        this.kind = kind;
        blocksBuilding = true;
        int n = Math.max(2, (int) Math.ceil(kind.length / kind.width * 1.15));
        decks = new Deck[n];
        for (int i = 0; i < n; i++) decks[i] = new Deck(this, (2.0 * i / (n - 1) - 1) * (kind.length - kind.width * 0.8));
    }

    // ------------------------------------------------------------------ the deck

    /** A piece of the hull, so a long ship can be clicked and hit anywhere. While the ship is still, you can stand on it too. */
    public static final class Deck extends PartEntity<Ship> {
        final double along;

        Deck(Ship ship, double along) {
            super(ship);
            this.along = along;
            refreshDimensions();
        }

        @Override public net.minecraft.world.entity.EntityDimensions getDimensions(net.minecraft.world.entity.Pose pose) {
            ShipKind k = getParent().kind;
            return net.minecraft.world.entity.EntityDimensions.scalable((float) (k.width * 1.8), (float) (k.deck + ShipKind.DRAFT));
        }
        @Override protected void defineSynchedData(net.minecraft.network.syncher.SynchedEntityData.Builder data) {}
        @Override protected void readAdditionalSaveData(ValueInput in) {}
        @Override protected void addAdditionalSaveData(ValueOutput out) {}
        @Override public boolean isPickable() { return !getParent().isRemoved(); }
        @Override public boolean shouldBeSaved() { return false; }
        @Override public boolean canBeCollidedWith(Entity by) { return getParent().moored() && !(by instanceof Ship) && !(by instanceof Deck); }
        @Override public InteractionResult interact(Player p, InteractionHand hand, Vec3 at) { return getParent().interact(p, hand, at); }
        @Override public boolean hurtServer(ServerLevel level, DamageSource source, float amount) { return getParent().hurtServer(level, source, amount); }
        @Override public ItemStack getPickResult() { return getParent().getPickResult(); }
    }

    @Override public boolean isMultipartEntity() { return true; }
    @Override public PartEntity<?>[] getParts() { return decks; }

    @Override
    public void recreateFromPacket(ClientboundAddEntityPacket packet) {
        super.recreateFromPacket(packet);
        for (int i = 0; i < decks.length; i++) decks[i].setId(packet.getId() + i + 1);
    }

    boolean moored() { return still >= 10; }

    private void placeDecks() {
        for (Deck d : decks) {
            d.setOldPosAndRot();
            d.setPos(getX() + forwardX() * d.along, getY(), getZ() + forwardZ() * d.along);
        }
    }

    private double forwardX() { return -Math.sin(Math.toRadians(getYRot())); }
    private double forwardZ() { return Math.cos(Math.toRadians(getYRot())); }

    /** A spot on the ship, in the world. */
    public Vec3 spot(double forward, double up, double right) {
        double fx = forwardX(), fz = forwardZ();
        return new Vec3(getX() + fx * forward - fz * right, getY() + ShipKind.DRAFT + up, getZ() + fz * forward + fx * right);
    }

    // ------------------------------------------------------------------ passengers

    public void steer(float steer, float go, float lift) {
        this.steer = steer;
        this.go = go;
        this.lift = lift;
    }

    @Override public LivingEntity getControllingPassenger() { return getFirstPassenger() instanceof Player p ? p : null; }
    @Override protected boolean canAddPassenger(Entity e) { return getPassengers().size() < kind.seats.size(); }
    @Override public boolean shouldRiderSit() { return false; }
    @Override public boolean dismountsUnderwater() { return kind != ShipKind.POSEIDONS_CHARIOT; }

    @Override
    protected void positionRider(Entity rider, Entity.MoveFunction move) {
        int i = Math.max(0, Math.min(kind.seats.size() - 1, getPassengers().indexOf(rider)));
        Vec3 seat = kind.seats.get(i), at = spot(seat.x, seat.y, seat.z);
        move.accept(rider, at.x, at.y, at.z);
        if (rider.isLocalInstanceAuthoritative() && isLocalInstanceAuthoritative()) {
            rider.setYRot(rider.getYRot() + spin);
            rider.setYHeadRot(rider.getYHeadRot() + spin);
        }
    }

    @Override
    public Vec3 getDismountLocationForPassenger(LivingEntity rider) {
        double out = kind.width + 1.2;      // dry land beside the ship first, then the deck
        for (double f : new double[]{0, 2, -2, 4, -4, 6, -6, 9, -9}) {
            if (Math.abs(f) > kind.length) continue;
            for (int side = -1; side <= 1; side += 2) for (double more = 0; more < 2.5; more++) {
                Vec3 at = spot(f, 0, side * (out + more));
                for (int up = 2; up >= -1; up--) {
                    BlockPos b = BlockPos.containing(at.x, getY() + up, at.z);
                    if (level().getBlockState(b.below()).isFaceSturdy(level(), b.below(), net.minecraft.core.Direction.UP) && level().getFluidState(b).isEmpty()
                            && level().noCollision(rider, rider.getBoundingBox().move(Vec3.atBottomCenterOf(b).subtract(rider.position())))) return Vec3.atBottomCenterOf(b);
                }
            }
        }
        still = 20;
        Vec3 free = kind.seats.get(Math.max(1, Math.min(kind.seats.size() - 1, getPassengers().size())));       // an empty seat is always an open bit of deck
        return spot(free.x, kind.deck + 0.05, free.z);
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand, Vec3 at) {
        if (p.isSecondaryUseActive() || p.getVehicle() == this) return InteractionResult.PASS;
        if (level().isClientSide()) return InteractionResult.SUCCESS;
        if (!p.startRiding(this)) return InteractionResult.PASS;
        if (p instanceof ServerPlayer sp) sp.sendOverlayMessage(Component.literal(getControllingPassenger() == p ? "You're the captain! " + kind.controls : "Welcome aboard.").withStyle(ChatFormatting.GOLD));
        return InteractionResult.SUCCESS;
    }

    // ------------------------------------------------------------------ sailing

    @Override protected InterpolationHandler createInterpolationHandler() { return LinearInterpolationHandler.create(this, 3); }
    @Override protected MovementEmission getMovementEmission() { return MovementEmission.EVENTS; }
    @Override protected double getDefaultGravity() { return 0.04; }
    @Override public boolean isPickable() { return !isRemoved(); }
    @Override public boolean isPushable() { return false; }
    @Override public boolean canCollideWith(Entity e) { return e instanceof Ship other && other != this && !isPassengerOfSameVehicle(e); }
    @Override public boolean canBeCollidedWith(Entity by) { return by instanceof Ship; }
    @Override public boolean fireImmune() { return kind == ShipKind.CHARONS_FERRY || super.fireImmune(); }
    @Override public boolean isOnFire() { return kind != ShipKind.CHARONS_FERRY && super.isOnFire(); }

    private boolean floatsIn(FluidState f) { return f.is(FluidTags.WATER) || kind == ShipKind.CHARONS_FERRY && f.is(FluidTags.LAVA); }

    /** The height of the water here, or NaN if there's none. Infinity means it's deep below the surface. */
    private double waterline() {
        double best = Double.NaN;
        for (double f : new double[]{0, 0.6, -0.6}) {
            double x = getX() + forwardX() * f * kind.length, z = getZ() + forwardZ() * f * kind.length;
            for (int y = (int) Math.floor(getY()) + 2; y >= Math.floor(getY() - 1); y--) {
                BlockPos b = BlockPos.containing(x, y, z);
                FluidState here = level().getFluidState(b);
                if (!floatsIn(here)) continue;
                if (floatsIn(level().getFluidState(b.above()))) return Double.POSITIVE_INFINITY;
                double top = y + here.getHeight(level(), b);
                if (Double.isNaN(best) || top > best) best = top;
                break;
            }
        }
        return best;
    }

    /** How many parts of the hull would be inside solid blocks. */
    private int stuck(double x, double y, double z, float yaw) {
        double fx = -Math.sin(Math.toRadians(yaw)), fz = Math.cos(Math.toRadians(yaw));
        int n = 0;
        int steps = (int) Math.ceil(kind.length);
        for (int i = -steps; i <= steps; i++) {
            double f = i * kind.length / steps, w = kind.width * (Math.abs(f) > kind.length * 0.8 ? 0.3 : 0.9);
            for (int side = -1; side <= 1; side++) for (int up = 0; up < 2; up++) {
                BlockPos b = BlockPos.containing(x + fx * f - fz * side * w, y + ShipKind.DRAFT + 0.1 + up, z + fz * f + fx * side * w);
                BlockState s = level().getBlockState(b);
                if (!s.isAir() && !s.getCollisionShape(level(), b).isEmpty() && !s.is(net.minecraft.world.level.block.Blocks.LILY_PAD)) n++;
            }
        }
        return n;
    }

    public boolean fits() { return stuck(getX(), getY(), getZ(), getYRot()) == 0; }

    @Override
    public void tick() {
        if (getHurtTime() > 0) setHurtTime(getHurtTime() - 1);
        if (getDamage() > 0) setDamage(Math.max(0, getDamage() - 0.5f));
        super.tick();
        if (isLocalInstanceAuthoritative()) sail();
        else {
            setDeltaMovement(Vec3.ZERO);
            pace = spin = 0;
        }
        double dx = getX() - wasX, dy = getY() - wasY, dz = getZ() - wasZ;
        speed = tickCount < 2 ? 0 : (float) Math.min(2, Math.sqrt(dx * dx + dz * dz));
        double moved = Math.sqrt(dx * dx + dy * dy + dz * dz);
        wasX = getX();
        wasY = getY();
        wasZ = getZ();
        still = moved < 0.01 && Math.abs(getYRot() - yRotO) < 0.05 ? Math.min(20, still + 1) : 0;
        placeDecks();
        resetFallDistance();
        rowBefore = row;
        row += Math.min(0.28f, speed * 0.6f);
        if (level() instanceof ServerLevel level) serverTick(level);
        else if (speed > 0.12f) splash();
    }

    private void sail() {
        double water = waterline();
        boolean deep = water == Double.POSITIVE_INFINITY, afloat = !Double.isNaN(water);
        boolean crewed = getControllingPassenger() != null;
        if (!crewed) steer = go = lift = 0;
        float top = kind.speed;
        pace += afloat ? top * (go > 0 ? 0.045f : go < 0 ? -0.03f : 0) : 0;
        pace *= afloat ? go == 0 ? 0.965f : 0.985f : 0.6f;
        pace = Math.max(-top * 0.35f, Math.min(top, pace));
        spin += steer * kind.turn * (0.16f + 0.16f * Math.min(1, Math.abs(pace) / top)) * (afloat ? 1 : 0);
        spin *= 0.72f;
        if (Math.abs(spin) < 0.01f) spin = 0;

        double up = getDeltaMovement().y;
        if (kind == ShipKind.POSEIDONS_CHARIOT && afloat && crewed && (lift != 0 || deep)) up = lift * 0.34;                // the chariot goes where you look
        else if (deep) up = Math.min(0.22, up + 0.03);
        else if (afloat) up = Math.max(-0.4, Math.min(0.3, (water - ShipKind.DRAFT - getY()) * 0.25));
        else up = Math.max(-1.5, up - getGravity());

        int now = stuck(getX(), getY(), getZ(), getYRot());
        if (spin != 0) {
            if (stuck(getX(), getY(), getZ(), getYRot() + spin) > now) {
                double back = pace > 0 || go > 0 ? -0.15 : 0.15, bx = getX() + forwardX() * back, bz = getZ() + forwardZ() * back;      // ease away from the wall to make room to turn
                if (stuck(bx, getY(), bz, getYRot()) <= now) setPos(bx, getY(), bz);
                spin = 0;
                pace = 0;
            }
            setYRot(getYRot() + spin);
        }
        double x = forwardX() * pace, z = forwardZ() * pace;
        if (pace != 0 && stuck(getX() + x, getY(), getZ() + z, getYRot()) > now) {
            pace *= -0.25f;
            x = z = 0;
        }
        setDeltaMovement(x, up, z);
        move(MoverType.SELF, getDeltaMovement());
        if (horizontalCollision) pace *= 0.5f;
    }

    private void splash() {
        for (int side = -1; side <= 1; side += 2) {
            Vec3 bow = spot(kind.length * 0.85, 0.05, side * kind.width * 0.5), stern = spot(-kind.length * 0.9, 0.05, side * kind.width * 0.3);
            boolean lava = kind == ShipKind.CHARONS_FERRY && level().getFluidState(BlockPos.containing(getX(), getY() + 0.2, getZ())).is(FluidTags.LAVA);
            if (random.nextFloat() < speed * 2) level().addParticle(lava ? ParticleTypes.LAVA : ParticleTypes.SPLASH, bow.x, bow.y, bow.z, 0, 0.1, 0);
            if (random.nextFloat() < speed) level().addParticle(lava ? ParticleTypes.SMOKE : isUnderWater() ? ParticleTypes.BUBBLE : ParticleTypes.FISHING, stern.x, stern.y, stern.z, 0, 0.02, 0);
        }
        if (kind == ShipKind.CHARONS_FERRY && random.nextInt(4) == 0) {
            Vec3 at = spot((random.nextDouble() - 0.5) * 2 * kind.length, 0.3, (random.nextDouble() - 0.5) * 4);
            level().addParticle(ParticleTypes.SOUL, at.x, at.y, at.z, 0, 0.03, 0);
        }
    }

    // ------------------------------------------------------------------ what each ship does

    private void serverTick(ServerLevel level) {
        if (reload > 0) reload--;
        LivingEntity captain = getControllingPassenger();
        if (tickCount % 20 == 0) for (Entity e : getPassengers()) {
            if (!(e instanceof LivingEntity rider)) continue;
            if (kind == ShipKind.CHARONS_FERRY) {
                rider.addEffect(new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 100, 0, true, false, false));
                rider.clearFire();
            }
            if (kind == ShipKind.POSEIDONS_CHARIOT && rider.isUnderWater()) {
                rider.addEffect(new MobEffectInstance(MobEffects.WATER_BREATHING, 60, 0, true, false, false));
                rider.addEffect(new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, true, false, false));
            }
        }
        if (kind == ShipKind.ARGO && tickCount % 20 == 0) Ships.remember(this, level);
        if (captain == null || speed < 0.05f) return;
        if (tickCount % 24 == 0) playSound(kind == ShipKind.POSEIDONS_CHARIOT ? SoundEvents.DOLPHIN_SWIM : SoundEvents.BOAT_PADDLE_WATER, 0.8f, 0.7f + 0.2f * random.nextFloat());
        if (kind == ShipKind.FISHING_SKIFF && captain instanceof ServerPlayer p) fish(level, p);
        if (speed > kind.speed * 0.45f) ram(level, captain);
    }

    private void fish(ServerLevel level, ServerPlayer p) {
        if (!level.getFluidState(blockPosition()).is(FluidTags.WATER)) return;
        sailed += speed;
        if (sailed < 80) return;
        sailed = -random.nextInt(50);
        int roll = random.nextInt(20);
        ItemStack fish = new ItemStack(roll < 11 ? Items.COD : roll < 16 ? Items.SALMON : roll < 18 ? Items.TROPICAL_FISH : roll < 19 ? Items.PUFFERFISH : Items.NAUTILUS_SHELL);
        Component name = fish.getHoverName();
        if (!p.getInventory().add(fish)) p.spawnAtLocation(level, fish);
        p.sendOverlayMessage(Component.literal("Your net caught: ").append(name).withStyle(ChatFormatting.AQUA));
        playSound(SoundEvents.FISHING_BOBBER_SPLASH, 0.5f, 1f);
    }

    /** Anything in front of the bow gets hit. The trireme's bronze ram hits hardest, and it's the only one that breaks ships. */
    private void ram(ServerLevel level, LivingEntity captain) {
        boolean bronze = kind == ShipKind.WAR_TRIREME;
        Vec3 bow = spot(kind.length + (bronze ? 1.5 : 0.3), 0.4, 0);
        float force = speed / kind.speed;
        for (Entity e : level.getEntities(this, new AABB(bow, bow).inflate(1.8, 1.4, 1.8), e -> e.isAlive() && e.getVehicle() == null && !(e instanceof Deck d && d.getParent() == this))) {
            Entity hit = e instanceof Deck d ? d.getParent() : e;
            if (hit instanceof Ship other) {
                if (bronze && other.getHurtTime() == 0) {
                    other.hurtServer(level, damageSources().mobAttack(captain), 14 * force);
                    playSound(SoundEvents.ZOMBIE_BREAK_WOODEN_DOOR, 1.2f, 0.7f);
                }
            } else if (hit instanceof LivingEntity victim && victim.getInvulnerableTime() <= 0 && (!(captain instanceof ServerPlayer p) || Powers.canHit(p, victim))) {
                victim.hurtServer(level, damageSources().mobAttack(captain), (bronze ? 18 : 4) * force);
                Powers.knock(victim, position(), bronze ? 1.6 : 0.8, 0.4);
                playSound(SoundEvents.PLAYER_ATTACK_KNOCKBACK, 1.2f, 0.7f);
            }
        }
    }

    /** The captain pressed jump. */
    void action(ServerPlayer p) {
        if (!(level() instanceof ServerLevel level) || reload > 0) return;
        if (kind == ShipKind.ARGO) {
            reload = 20;
            Ships.makeHome(p, this);
            return;
        }
        if (getControllingPassenger() != p) return;
        switch (kind) {
            case WAR_TRIREME -> {
                reload = 60;
                Vec3 from = spot(5, 2.3, 0), look = p.getLookAngle();
                var bolt = new net.minecraft.world.entity.projectile.arrow.Arrow(level, p, new ItemStack(Items.ARROW), null);
                bolt.setPos(from);
                bolt.shoot(look.x, look.y + 0.04, look.z, 3.6f, 0.3f);
                bolt.setBaseDamage(5);
                bolt.setCritArrow(true);
                bolt.pickup = net.minecraft.world.entity.projectile.arrow.AbstractArrow.Pickup.DISALLOWED;
                level.addFreshEntity(bolt);
                level.sendParticles(ParticleTypes.CLOUD, from.x, from.y, from.z, 12, 0.2, 0.2, 0.2, 0.05);
                playSound(SoundEvents.CROSSBOW_SHOOT, 1.6f, 0.5f);
            }
            case POSEIDONS_CHARIOT -> {}
            default -> {
                reload = 60;
                SoundEvent horn = kind == ShipKind.CHARONS_FERRY ? SoundEvents.BELL_RESONATE : SoundEvents.BELL_BLOCK;
                playSound(horn, 2f, kind == ShipKind.FISHING_SKIFF ? 1.4f : 0.8f);
            }
        }
    }

    // ------------------------------------------------------------------ damage and saving

    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (source.getEntity() != null && hasPassenger(source.getEntity())) return false;
        if (source.is(net.minecraft.tags.DamageTypeTags.IS_FIRE) && kind == ShipKind.CHARONS_FERRY) return false;
        boolean creative = source.getEntity() instanceof Player p && p.getAbilities().instabuild;
        return super.hurtServer(level, source, creative ? amount : amount / kind.tough);
    }

    @Override protected Item getDropItem() { return Content.SHIPS.get(kind).get(); }
    @Override public ItemStack getPickResult() { return new ItemStack(getDropItem()); }
    @Override protected void addAdditionalSaveData(ValueOutput out) {}
    @Override protected void readAdditionalSaveData(ValueInput in) {}
}
