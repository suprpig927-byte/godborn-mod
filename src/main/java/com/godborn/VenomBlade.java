package com.godborn;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/** A quick sword made from the giant scorpion's stinger. It poisons whatever it hits. */
public class VenomBlade extends Item {
    public VenomBlade(Properties props) { super(props); }

    @Override
    public void hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
        target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), attacker);
        super.hurtEnemy(stack, target, attacker);
    }
}
