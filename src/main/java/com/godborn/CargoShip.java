package com.godborn;

import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HasCustomInventoryScreen;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.ContainerEntity;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.phys.Vec3;

/** A ship with a hold. Riders open it with their inventory key, and anyone else by sneaking and clicking. */
public class CargoShip extends Ship implements HasCustomInventoryScreen, ContainerEntity {
    private NonNullList<ItemStack> hold;
    private ResourceKey<LootTable> loot;
    private long lootSeed;

    public CargoShip(EntityType<? extends Ship> type, Level level, ShipKind kind) {
        super(type, level, kind);
        hold = NonNullList.withSize(kind.slots, ItemStack.EMPTY);
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand hand, Vec3 at) {
        InteractionResult r = super.interact(p, hand, at);
        return r == InteractionResult.PASS && p.getVehicle() != this ? interactWithContainerVehicle(p) : r;
    }

    @Override public void openCustomInventoryScreen(Player p) { p.openMenu(this); }

    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player p) {
        unpackChestVehicleLootTable(inventory.player);
        return kind.slots == 54 ? ChestMenu.sixRows(id, inventory, this) : ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide() && reason.shouldDestroy()) Containers.dropContents(level(), this, this);
        super.remove(reason);
    }

    @Override protected void addAdditionalSaveData(ValueOutput out) { addChestVehicleSaveData(out); }
    @Override protected void readAdditionalSaveData(ValueInput in) { readChestVehicleSaveData(in); }
    @Override public void clearContent() { clearChestVehicleContent(); }
    @Override public int getContainerSize() { return kind.slots; }
    @Override public ItemStack getItem(int slot) { return getChestVehicleItem(slot); }
    @Override public ItemStack removeItem(int slot, int count) { return removeChestVehicleItem(slot, count); }
    @Override public ItemStack removeItemNoUpdate(int slot) { return removeChestVehicleItemNoUpdate(slot); }
    @Override public void setItem(int slot, ItemStack stack) { setChestVehicleItem(slot, stack); }
    @Override public SlotAccess getSlot(int slot) { return getChestVehicleSlot(slot); }
    @Override public void setChanged() {}
    @Override public boolean stillValid(Player p) { return !isRemoved() && (p.getVehicle() == this || p.distanceToSqr(this) < 200); }
    @Override public ResourceKey<LootTable> getContainerLootTable() { return loot; }
    @Override public void setContainerLootTable(ResourceKey<LootTable> table) { loot = table; }
    @Override public long getContainerLootTableSeed() { return lootSeed; }
    @Override public void setContainerLootTableSeed(long seed) { lootSeed = seed; }
    @Override public NonNullList<ItemStack> getItemStacks() { return hold; }
    @Override public void clearItemStacks() { hold = NonNullList.withSize(kind.slots, ItemStack.EMPTY); }
}
