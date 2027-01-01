package com.godborn;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A divine weapon or relic. What it does is in {@link Gifts}. */
public class GiftItem extends Item {
    public final Gift gift;

    public GiftItem(Gift gift, Properties props) {
        super(props);
        this.gift = gift;
    }

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer p)) return InteractionResult.SUCCESS;
        return Gifts.use(p, gift, player.getItemInHand(hand)) ? InteractionResult.SUCCESS_SERVER : InteractionResult.FAIL;
    }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        if (attacker instanceof ServerPlayer p && !gift.relic) Gifts.hit(p, gift, target);
        super.hurtEnemy(stack, target, attacker);
    }
}
