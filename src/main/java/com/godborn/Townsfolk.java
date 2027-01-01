package com.godborn;

import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** The people of the towns. Each shopkeeper trades things only their own shop has, and gives their god's children a better price. */
public class Townsfolk extends AbstractVillager {
    private static final EntityDataAccessor<Integer> LOOK = SynchedEntityData.defineId(Townsfolk.class, EntityDataSerializers.INT);
    public static final int LOOKS = 4;

    public enum Job {
        RESIDENT("Townsperson"), FARMER("Farmer"), BAKER("Baker"), OLIVE_PRESSER("Olive Presser"), VINTNER("Winemaker"), MILLER("Miller"),
        BEEKEEPER("Beekeeper"), HORSE_TRADER("Horse Trader"),
        CARAVAN_MASTER("Caravan Master"), SPICE_MERCHANT("Spice Merchant"), GLASSBLOWER("Glassblower"), DYER("Dyer");

        public final String title;
        Job(String title) { this.title = title; }

        static Job of(String id) {
            for (Job j : values()) if (j.name().equalsIgnoreCase(id)) return j;
            return RESIDENT;
        }
    }

    private Job job = Job.RESIDENT;
    private God god = God.ATHENA;
    private long restocked;

    public Townsfolk(EntityType<? extends Townsfolk> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        getNavigation().setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20).add(Attributes.MOVEMENT_SPEED, 0.5);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 10f, 0.6, 0.7));
        goalSelector.addGoal(1, new PanicGoal(this, 0.7));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.45));
        goalSelector.addGoal(8, new WaterAvoidingRandomStrollGoal(this, 0.4));
        goalSelector.addGoal(9, new LookAtPlayerGoal(this, Player.class, 8f));
        goalSelector.addGoal(10, new RandomLookAroundGoal(this));
    }

    // ------------------------------------------------------------------ moving in

    /** Where a line like "baker@8,8" puts someone. */
    static BlockPos spot(BlockPos building, String person) {
        String[] at = person.substring(person.indexOf('@') + 1).split(",");
        return building.offset(Integer.parseInt(at[0]), 1, Integer.parseInt(at[1]));
    }

    /** Puts one person, animal or monster where the plan says. */
    static void settle(ServerLevelAccessor level, BlockPos building, String person, God god, BlockPos center) {
        BlockPos at = spot(building, person);
        for (int i = 0; i < 4 && !level.getBlockState(at).getCollisionShape(level, at).isEmpty(); i++) at = at.above();
        String id = person.substring(person.startsWith("!") ? 1 : 0, person.indexOf('@')).toLowerCase(Locale.ROOT);
        ServerLevel world = level.getLevel();
        Mob mob = switch (id) {
            case "horse" -> EntityTypes.HORSE.create(world, EntitySpawnReason.STRUCTURE);
            case "sheep" -> EntityTypes.SHEEP.create(world, EntitySpawnReason.STRUCTURE);
            case "bee" -> EntityTypes.BEE.create(world, EntitySpawnReason.STRUCTURE);
            case "camel" -> EntityTypes.CAMEL.create(world, EntitySpawnReason.STRUCTURE);
            case "giant_scorpion" -> Content.GIANT_SCORPION.get().create(world, EntitySpawnReason.STRUCTURE);
            case "scorpling" -> Content.SCORPLING.get().create(world, EntitySpawnReason.STRUCTURE);
            case "cyclops" -> Content.CYCLOPS.get().create(world, EntitySpawnReason.STRUCTURE);
            default -> Content.TOWNSFOLK.get().create(world, EntitySpawnReason.STRUCTURE);
        };
        if (mob == null) return;
        mob.snapTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360, 0);
        if (mob instanceof Townsfolk folk) {
            folk.job = Job.of(id);
            folk.god = god;
            folk.setHomeTo(at, folk.job == Job.RESIDENT || folk.job == Job.FARMER ? 24 : 5);      // shopkeepers stay by their shop
            if (folk.job != Job.RESIDENT) folk.setCustomName(Component.literal(folk.job.title));
        }
        if (mob instanceof Guardian boss) boss.guard(center);
        mob.setPersistenceRequired();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), EntitySpawnReason.STRUCTURE, null);
        level.addFreshEntityWithPassengers(mob);
    }

    // ------------------------------------------------------------------ trading

    private static MerchantOffer sell(ItemLike what, int count, int emeralds) { return new MerchantOffer(new ItemCost(Items.EMERALD, emeralds), new ItemStack(what, count), 12, 2, 0f); }

    private static MerchantOffer buy(ItemLike what, int count, int emeralds) { return new MerchantOffer(new ItemCost(what, count), new ItemStack(Items.EMERALD, emeralds), 16, 2, 0f); }

    private List<MerchantOffer> wares() {
        return switch (job) {
            case BAKER -> List.of(buy(Items.WHEAT, 20, 1), sell(Items.BREAD, 6, 1), sell(Items.CAKE, 1, 2), sell(Content.HEROS_LOAF.get(), 1, 5));
            case OLIVE_PRESSER -> List.of(buy(Items.GLASS_BOTTLE, 8, 1), sell(Content.OLIVES.get(), 6, 1), sell(Content.OLIVE_OIL.get(), 1, 4));
            case VINTNER -> List.of(buy(Items.SWEET_BERRIES, 16, 1), sell(Items.BARREL, 1, 1), sell(Content.WINE.get(), 1, 4));
            case MILLER -> List.of(buy(Items.WHEAT, 18, 1), buy(Items.HAY_BLOCK, 2, 1), sell(Items.BONE_MEAL, 8, 1), sell(Items.WHEAT_SEEDS, 16, 1));
            case BEEKEEPER -> List.of(buy(Items.POPPY, 12, 1), sell(Items.HONEY_BOTTLE, 2, 1), sell(Items.HONEYCOMB, 4, 1), sell(Content.BAKLAVA.get(), 2, 3), sell(Items.BEE_NEST, 1, 12));
            case HORSE_TRADER -> List.of(buy(Items.LEATHER, 6, 1), sell(Items.GOLDEN_CARROT, 3, 1), sell(Items.SADDLE, 1, 6), sell(Items.IRON_HORSE_ARMOR, 1, 8), sell(Items.HORSE_SPAWN_EGG, 1, 16));
            case CARAVAN_MASTER -> List.of(buy(Items.LEATHER, 6, 1), sell(Content.DATES.get(), 6, 1), sell(Items.LEAD, 2, 1), sell(Items.SADDLE, 1, 6), sell(Items.NAME_TAG, 1, 8), sell(Items.CAMEL_SPAWN_EGG, 1, 16));
            case SPICE_MERCHANT -> List.of(buy(Items.SUGAR, 16, 1), buy(Items.CACTUS, 12, 1), sell(Content.HONEYED_DATES.get(), 2, 3), sell(Content.SUN_SPICE.get(), 1, 4));
            case GLASSBLOWER -> List.of(buy(Items.SAND, 24, 1), sell(Items.GLASS, 12, 1), sell(Items.GLASS_BOTTLE, 6, 1), sell(Items.STAINED_GLASS.pick(DyeColor.CYAN), 8, 1), sell(Items.STAINED_GLASS.pick(DyeColor.ORANGE), 8, 1), sell(Items.SPYGLASS, 1, 4));
            case DYER -> List.of(buy(Items.STRING, 14, 1), sell(Items.DYE.pick(DyeColor.RED), 6, 1), sell(Items.DYE.pick(DyeColor.BLUE), 6, 1), sell(Items.DYE.pick(DyeColor.PURPLE), 6, 1), sell(Items.DYE.pick(DyeColor.CYAN), 6, 1), sell(Items.WOOL.pick(DyeColor.YELLOW), 8, 2));
            case FARMER -> List.of(buy(Items.BONE_MEAL, 16, 1), sell(Items.WHEAT, 12, 1), sell(Items.CARROT, 10, 1));
            case RESIDENT -> List.of();
        };
    }

    @Override protected void updateTrades(ServerLevel level) { getOffers().addAll(wares()); }

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading() || isBaby()) return super.mobInteract(player, hand);
        if (player instanceof ServerPlayer p && level() instanceof ServerLevel level) {
            MerchantOffers offers = getOffers();
            if (offers.isEmpty()) {
                p.sendOverlayMessage(Component.literal(chat(p)).withStyle(ChatFormatting.YELLOW));
                return InteractionResult.SUCCESS_SERVER;
            }
            long day = level.getGameTime() / 12000;           // fresh stock twice a day
            if (day != restocked) {
                restocked = day;
                for (MerchantOffer o : offers) o.resetUses();
            }
            boolean family = GodData.of(p).is(god);
            for (MerchantOffer o : offers) {
                o.resetSpecialPriceDiff();
                if (family || GodData.of(p).is(God.APHRODITE)) o.addToSpecialPriceDiff(-Math.max(o.getBaseCostA().getCount() > 1 ? 1 : 0, o.getBaseCostA().getCount() / 4));
            }
            if (family) p.sendOverlayMessage(Component.literal("\"A child of " + god.title + "! For you, a better price.\"").withStyle(ChatFormatting.GOLD));
            setTradingPlayer(p);
            openTradingScreen(p, getDisplayName(), 1);
        }
        return InteractionResult.SUCCESS_SERVER;
    }

    private String chat(ServerPlayer p) {
        God parent = GodData.of(p).parent();
        return switch (getRandom().nextInt(4)) {
            case 0 -> "\"" + god.title + " watches over our town.\"";
            case 1 -> "\"Check the notice board in the square. Something's been out there at night.\"";
            case 2 -> parent == null ? "\"You have the look of someone important.\"" : "\"They say you're a child of " + parent.title + ". Is it true?\"";
            default -> "\"A monster took over a town just like ours. Nobody's been brave enough to take it back.\"";
        };
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        if (level() instanceof ServerLevel level && offer.shouldRewardExp()) ExperienceOrb.award(level, position().add(0, 0.5, 0), 2 + getRandom().nextInt(3));
    }

    @Override public boolean showProgressBar() { return false; }
    @Override public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob partner) { return null; }
    @Override public boolean removeWhenFarAway(double distance) { return false; }

    // ------------------------------------------------------------------ looks, sounds and saving

    public int look() { return entityData.get(LOOK); }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder data) {
        super.defineSynchedData(data);
        data.define(LOOK, RandomSource.create().nextInt(LOOKS));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput out) {
        super.addAdditionalSaveData(out);
        out.putString("Job", job.name());
        out.putString("God", god.id());
        out.putInt("Look", look());
        out.putLong("Restocked", restocked);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput in) {
        super.readAdditionalSaveData(in);
        job = Job.of(in.getStringOr("Job", ""));
        god = God.byId(in.getStringOr("God", "")).orElse(God.ATHENA);
        entityData.set(LOOK, in.getIntOr("Look", 0));
        restocked = in.getLongOr("Restocked", 0L);
    }

    @Override protected SoundEvent getAmbientSound() { return isTrading() ? SoundEvents.VILLAGER_TRADE : SoundEvents.VILLAGER_AMBIENT; }
    @Override protected SoundEvent getHurtSound(DamageSource source) { return SoundEvents.VILLAGER_HURT; }
    @Override protected SoundEvent getDeathSound() { return SoundEvents.VILLAGER_DEATH; }
}
