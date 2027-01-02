package com.godborn;

import com.mojang.serialization.MapCodec;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Unit;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlotGroup;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.Consumable;
import net.minecraft.world.item.component.Consumables;
import net.minecraft.world.item.component.ItemAttributeModifiers;
import net.minecraft.world.item.consume_effects.ApplyStatusEffectsConsumeEffect;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureProcessor;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Every block, item and creature the mod adds. */
public final class Content {
    private Content() {}

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Godborn.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Godborn.MODID);
    public static final DeferredRegister.Entities ENTITIES = DeferredRegister.createEntities(Godborn.MODID);
    public static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, Godborn.MODID);
    public static final DeferredRegister<MapCodec<? extends StructureProcessor>> PROCESSORS =
            DeferredRegister.create(Registries.STRUCTURE_PROCESSOR, Godborn.MODID);

    // ------------------------------------------------------------------ blocks

    private static DeferredBlock<Block> stone(String name, MapColor color) {
        DeferredBlock<Block> b = BLOCKS.registerSimpleBlock(name, p -> p.mapColor(color).strength(1.5f, 6f).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }

    private static DeferredBlock<StairBlock> stairs(String name, DeferredBlock<Block> of, MapColor color) {
        DeferredBlock<StairBlock> b = BLOCKS.registerBlock(name, p -> new StairBlock(of.get().defaultBlockState(), p),
                p -> p.mapColor(color).strength(1.5f, 6f).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }

    private static DeferredBlock<SlabBlock> slab(String name, MapColor color) {
        DeferredBlock<SlabBlock> b = BLOCKS.registerBlock(name, SlabBlock::new, p -> p.mapColor(color).strength(1.5f, 6f).requiresCorrectToolForDrops());
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }

    public static final DeferredBlock<Block> MARBLE = stone("marble", MapColor.QUARTZ);
    public static final DeferredBlock<Block> MARBLE_BRICKS = stone("marble_bricks", MapColor.QUARTZ);
    public static final DeferredBlock<StairBlock> MARBLE_STAIRS = stairs("marble_stairs", MARBLE, MapColor.QUARTZ);
    public static final DeferredBlock<SlabBlock> MARBLE_SLAB = slab("marble_slab", MapColor.QUARTZ);
    public static final DeferredBlock<RotatedPillarBlock> MARBLE_PILLAR = BLOCKS.registerBlock("marble_pillar", RotatedPillarBlock::new,
            p -> p.mapColor(MapColor.QUARTZ).strength(1.5f, 6f).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> ROOF_TILES = stone("roof_tiles", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<StairBlock> ROOF_TILE_STAIRS = stairs("roof_tile_stairs", ROOF_TILES, MapColor.COLOR_ORANGE);
    public static final DeferredBlock<SlabBlock> ROOF_TILE_SLAB = slab("roof_tile_slab", MapColor.COLOR_ORANGE);
    public static final DeferredBlock<Block> TEAL_TILES = stone("teal_tiles", MapColor.COLOR_CYAN);
    public static final DeferredBlock<SlabBlock> TEAL_TILE_SLAB = slab("teal_tile_slab", MapColor.COLOR_CYAN);
    public static final DeferredBlock<Block> DESERT_PLASTER = stone("desert_plaster", MapColor.SAND);
    public static final DeferredBlock<Block> DESERT_BRICK = stone("desert_brick", MapColor.SAND);
    public static final DeferredBlock<Block> PLASTER = stone("plaster", MapColor.TERRACOTTA_WHITE);
    public static final DeferredBlock<Block> SCORCHED_PLASTER = stone("scorched_plaster", MapColor.TERRACOTTA_GRAY);
    public static final DeferredBlock<Block> FIELDSTONE = stone("fieldstone", MapColor.SAND);
    public static final DeferredBlock<Block> PAVING = stone("paving", MapColor.SAND);
    public static final DeferredBlock<SlabBlock> PAVING_SLAB = slab("paving_slab", MapColor.SAND);
    public static final DeferredBlock<Block> FRIEZE = stone("frieze", MapColor.QUARTZ);

    public static final List<String> SHOPS = List.of("bakery", "olive_press", "winery", "mill", "beekeeper", "stable", "caravan", "spice", "glass", "dye");
    public static final List<DeferredBlock<TownBlocks.Facing>> SIGNS = SHOPS.stream().map(s -> town(s + "_sign", p -> new TownBlocks.Facing(p, true), MapColor.WOOD)).toList();
    public static final DeferredBlock<TownBlocks.OfGod> PATRON_BANNER = town("patron_banner", p -> new TownBlocks.OfGod(p, false), MapColor.COLOR_BLUE);
    public static final DeferredBlock<TownBlocks.OfGod> PATRON_STATUE = town("patron_statue", p -> new TownBlocks.OfGod(p, true), MapColor.GOLD);
    public static final DeferredBlock<TownBlocks.NoticeBoard> NOTICE_BOARD = town("notice_board", TownBlocks.NoticeBoard::new, MapColor.WOOD);

    private static <B extends Block> DeferredBlock<B> town(String name, java.util.function.Function<net.minecraft.world.level.block.state.BlockBehaviour.Properties, B> make, MapColor color) {
        DeferredBlock<B> b = BLOCKS.registerBlock(name, make, p -> p.mapColor(color).strength(1f, 3f).noOcclusion());
        ITEMS.registerSimpleBlockItem(name, b);
        return b;
    }

    public static final DeferredBlock<AltarBlock> ALTAR = BLOCKS.registerBlock("altar", AltarBlock::new,
            p -> p.mapColor(MapColor.GOLD).strength(2.5f, 9f).requiresCorrectToolForDrops().lightLevel(s -> 10).noOcclusion());

    static {
        ITEMS.registerSimpleBlockItem("marble_pillar", MARBLE_PILLAR);
        ITEMS.registerSimpleBlockItem("altar", ALTAR);
    }

    // ------------------------------------------------------------------ creatures

    public static final DeferredHolder<EntityType<?>, EntityType<Minotaur>> MINOTAUR = ENTITIES.registerEntityType("minotaur", Minotaur::new,
            MobCategory.MONSTER, b -> b.sized(0.85f, 2.1f).eyeHeight(1.85f).clientTrackingRange(10));

    public static final DeferredHolder<EntityType<?>, EntityType<Cyclops>> CYCLOPS = ENTITIES.registerEntityType("cyclops", Cyclops::new,
            MobCategory.MONSTER, b -> b.sized(0.8f, 2.05f).eyeHeight(1.78f).clientTrackingRange(12));
    public static final DeferredHolder<EntityType<?>, EntityType<GiantScorpion>> GIANT_SCORPION = ENTITIES.registerEntityType("giant_scorpion", GiantScorpion::new,
            MobCategory.MONSTER, b -> b.sized(0.95f, 0.8f).eyeHeight(0.55f).clientTrackingRange(12));
    public static final DeferredHolder<EntityType<?>, EntityType<Scorpling>> SCORPLING = ENTITIES.registerEntityType("scorpling", Scorpling::new,
            MobCategory.MONSTER, b -> b.sized(1f, 0.8f).eyeHeight(0.5f).clientTrackingRange(8));
    public static final DeferredHolder<EntityType<?>, EntityType<Townsfolk>> TOWNSFOLK = ENTITIES.registerEntityType("townsfolk", Townsfolk::new,
            MobCategory.MISC, b -> b.sized(0.6f, 1.95f).eyeHeight(1.62f).clientTrackingRange(10));

    /** The ships, big enough in the middle to click. {@link Ship.Deck} covers the rest of the hull. */
    public static final java.util.Map<ShipKind, DeferredHolder<EntityType<?>, EntityType<Ship>>> SHIP_TYPES = new java.util.EnumMap<>(ShipKind.class);
    public static final java.util.Map<ShipKind, DeferredItem<Ships.ShipItem>> SHIPS = new java.util.EnumMap<>(ShipKind.class);
    static {
        for (ShipKind k : ShipKind.values()) {
            SHIP_TYPES.put(k, ENTITIES.registerEntityType(k.id(), (EntityType<Ship> type, net.minecraft.world.level.Level level) -> k.slots > 0 ? new CargoShip(type, level, k) : new Ship(type, level, k),
                    MobCategory.MISC, b -> {
                        b.sized((float) k.width * 1.6f, (float) (k.deck + ShipKind.DRAFT)).clientTrackingRange(12).noLootTable();
                        return k == ShipKind.CHARONS_FERRY ? b.fireImmune() : b;
                    }));
            SHIPS.put(k, ITEMS.registerItem(k.id(), p -> new Ships.ShipItem(k, p)));
        }
    }

    // ------------------------------------------------------------------ food from the towns

    private static DeferredItem<Item> food(String name, int hunger, float saturation, boolean drink, MobEffectInstance... effects) {
        return ITEMS.registerSimpleItem(name, p -> {
            Consumable.Builder how = drink ? Consumables.defaultDrink() : Consumables.defaultFood();
            if (effects.length > 0) how.onConsume(new ApplyStatusEffectsConsumeEffect(List.of(effects)));
            FoodProperties.Builder food = new FoodProperties.Builder().nutrition(hunger).saturationModifier(saturation);
            if (effects.length > 0) food.alwaysEdible();
            p = p.food(food.build(), how.build());
            return drink ? p.stacksTo(16).usingConvertsTo(Items.GLASS_BOTTLE) : p;
        });
    }

    private static MobEffectInstance effect(net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect> what, int seconds, int level) { return new MobEffectInstance(what, seconds * 20, level - 1); }

    public static final DeferredItem<Item> OLIVES = food("olives", 3, 0.6f, false);
    public static final DeferredItem<Item> OLIVE_OIL = food("olive_oil", 1, 0.4f, true, effect(MobEffects.SPEED, 90, 2));
    public static final DeferredItem<Item> WINE = food("wine", 2, 0.4f, true, effect(MobEffects.STRENGTH, 60, 1), effect(MobEffects.NAUSEA, 5, 1));
    public static final DeferredItem<Item> BAKLAVA = food("baklava", 6, 0.8f, false, effect(MobEffects.REGENERATION, 8, 2));
    public static final DeferredItem<Item> HEROS_LOAF = food("heros_loaf", 10, 1f, false, effect(MobEffects.ABSORPTION, 120, 2), effect(MobEffects.RESISTANCE, 60, 1));
    public static final DeferredItem<Item> DATES = food("dates", 4, 0.5f, false);
    public static final DeferredItem<Item> HONEYED_DATES = food("honeyed_dates", 6, 0.8f, false, effect(MobEffects.HASTE, 120, 2));
    public static final DeferredItem<Item> SUN_SPICE = food("sun_spice", 1, 0.2f, false, effect(MobEffects.FIRE_RESISTANCE, 150, 1), effect(MobEffects.SPEED, 30, 1));

    // ------------------------------------------------------------------ items

    public static final DeferredItem<Item> BULL_IDOL = ITEMS.registerSimpleItem("bull_idol", p -> p.stacksTo(16).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> MINOTAUR_HORN = ITEMS.registerSimpleItem("minotaur_horn", p -> p.rarity(Rarity.RARE));
    public static final DeferredItem<Item> LABRYS = ITEMS.registerItem("labrys", Item::new,
            p -> p.axe(ToolMaterial.DIAMOND, 7f, -3.1f).rarity(Rarity.EPIC));
    public static final DeferredItem<SpawnEggItem> MINOTAUR_EGG = ITEMS.registerItem("minotaur_spawn_egg", SpawnEggItem::new, p -> p.spawns(MINOTAUR.get()));

    public static final DeferredItem<Item> SCORPION_STINGER = ITEMS.registerSimpleItem("scorpion_stinger", p -> p.rarity(Rarity.RARE));
    public static final DeferredItem<VenomBlade> VENOM_BLADE = ITEMS.registerItem("venom_blade", VenomBlade::new, p -> p.sword(ToolMaterial.DIAMOND, 3f, -2f).rarity(Rarity.EPIC));
    public static final DeferredItem<SpawnEggItem> GIANT_SCORPION_EGG = ITEMS.registerItem("giant_scorpion_spawn_egg", SpawnEggItem::new, p -> p.spawns(GIANT_SCORPION.get()));
    public static final DeferredItem<SpawnEggItem> SCORPLING_EGG = ITEMS.registerItem("scorpling_spawn_egg", SpawnEggItem::new, p -> p.spawns(SCORPLING.get()));
    public static final DeferredItem<Item> CYCLOPS_EYE = ITEMS.registerSimpleItem("cyclops_eye", p -> p.rarity(Rarity.RARE));
    public static final DeferredItem<SpawnEggItem> CYCLOPS_EGG = ITEMS.registerItem("cyclops_spawn_egg", SpawnEggItem::new, p -> p.spawns(CYCLOPS.get()));
    public static final DeferredItem<SpawnEggItem> TOWNSFOLK_EGG = ITEMS.registerItem("townsfolk_spawn_egg", SpawnEggItem::new, p -> p.spawns(TOWNSFOLK.get()));

    /** The gods' gifts to their children. They never wear out, and lava can't destroy them. */
    public static final java.util.Map<Gift, DeferredItem<GiftItem>> GIFTS = new java.util.EnumMap<>(Gift.class);
    static {
        for (Gift g : Gift.values()) GIFTS.put(g, ITEMS.registerItem(g.id(), p -> new GiftItem(g, p), p -> {
            if (g.relic) p.stacksTo(1);
            else p.sword(ToolMaterial.DIAMOND, g.damage, g.speed).component(DataComponents.UNBREAKABLE, Unit.INSTANCE);
            if (g.longReach()) p.attributes(reach(g));
            return p.rarity(Rarity.EPIC).fireResistant().component(DataComponents.LORE, g.lore());
        }));
    }

    /** A sword's damage and speed, and a longer arm. */
    private static ItemAttributeModifiers reach(Gift g) {
        return ItemAttributeModifiers.builder()
                .add(Attributes.ATTACK_DAMAGE, new AttributeModifier(Item.BASE_ATTACK_DAMAGE_ID, g.damage + 3, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ATTACK_SPEED, new AttributeModifier(Item.BASE_ATTACK_SPEED_ID, g.speed, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .add(Attributes.ENTITY_INTERACTION_RANGE, new AttributeModifier(Godborn.id("reach"), 1.5, AttributeModifier.Operation.ADD_VALUE), EquipmentSlotGroup.MAINHAND)
                .build();
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = TABS.register("godborn", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.godborn"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> ALTAR.get().asItem().getDefaultInstance())
            .displayItems((params, out) -> {
                for (DeferredBlock<? extends Block> b : List.of(ALTAR, MARBLE, MARBLE_BRICKS, MARBLE_PILLAR, MARBLE_STAIRS, MARBLE_SLAB,
                        ROOF_TILES, ROOF_TILE_STAIRS, ROOF_TILE_SLAB, PLASTER, SCORCHED_PLASTER, FIELDSTONE, TEAL_TILES, TEAL_TILE_SLAB, DESERT_PLASTER, DESERT_BRICK, PAVING, PAVING_SLAB, FRIEZE, PATRON_STATUE, PATRON_BANNER, NOTICE_BOARD)) out.accept(b.get());
                for (DeferredBlock<? extends Block> b : SIGNS) out.accept(b.get());
                for (DeferredItem<Item> f : List.of(OLIVES, OLIVE_OIL, WINE, BAKLAVA, HEROS_LOAF, DATES, HONEYED_DATES, SUN_SPICE)) out.accept(f.get());
                out.accept(BULL_IDOL.get());
                out.accept(MINOTAUR_HORN.get());
                out.accept(LABRYS.get());
                out.accept(CYCLOPS_EYE.get());
                out.accept(SCORPION_STINGER.get());
                out.accept(VENOM_BLADE.get());
                for (DeferredItem<GiftItem> g : GIFTS.values()) out.accept(g.get());
                for (DeferredItem<Ships.ShipItem> s : SHIPS.values()) out.accept(s.get());
                out.accept(GIANT_SCORPION_EGG.get());
                out.accept(SCORPLING_EGG.get());
                out.accept(MINOTAUR_EGG.get());
                out.accept(CYCLOPS_EGG.get());
                out.accept(TOWNSFOLK_EGG.get());
            }).build());

    static void register(IEventBus bus) {
        PROCESSORS.register("greek_village", () -> GreekVillages.Hellenize.CODEC);
        PROCESSORS.register("town_look", () -> TownLook.CODEC);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        TABS.register(bus);
        PROCESSORS.register(bus);
        bus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(MINOTAUR.get(), Minotaur.createAttributes().build());
            e.put(CYCLOPS.get(), Cyclops.createAttributes().build());
            e.put(GIANT_SCORPION.get(), GiantScorpion.createAttributes().build());
            e.put(SCORPLING.get(), Scorpling.createAttributes().build());
            e.put(TOWNSFOLK.get(), Townsfolk.createAttributes().build());
        });
    }
}
