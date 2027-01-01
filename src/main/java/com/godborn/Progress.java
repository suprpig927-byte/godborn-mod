package com.godborn;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Choosing a god, earning favor, levelling up, and turning skills into stats. */
public final class Progress {
    private Progress() {}

    public static final int RESPEC_COST = 20;

    public static int favorNeeded(int level) { return 40 + 20 * level; }

    /** Permanent, like being born. {@code id} may be "random". */
    public static void choose(ServerPlayer p, String id) {
        GodData d = GodData.of(p);
        if (!d.god().isEmpty()) return;
        God god = id.equals("random") ? God.values()[p.getRandom().nextInt(God.values().length)] : God.byId(id).orElse(null);
        if (god != null) claim(p, god);
    }

    public static void claim(ServerPlayer p, God god) {
        GodData.of(p).withGod(god).save(p);
        p.setData(Gifts.GIVEN, 0);
        applyStats(p);
        p.level().getServer().getPlayerList().broadcastSystemMessage(Component.empty().append(p.getDisplayName())
                .append(Component.literal(" has been claimed by ").withStyle(ChatFormatting.GRAY))
                .append(Component.literal(god.title).withStyle(s -> s.withColor(god.color & 0xFFFFFF).withBold(true)))
                .append(Component.literal(", " + god.epithet + "!").withStyle(ChatFormatting.GRAY)), false);
        Powers.particles(p, ParticleTypes.TOTEM_OF_UNDYING, 60, 0.6, 0.4);
        Powers.particles(p, ParticleTypes.END_ROD, 40, 0.5, 0.15);
        Powers.sound(p, SoundEvents.PLAYER_LEVELUP, 1f, 0.6f);
    }

    public static void addFavor(ServerPlayer p, int amount) {
        GodData d = GodData.of(p);
        if (d.god().isEmpty() || amount <= 0) return;
        int favor = d.favor() + Math.round(amount * (1f + 0.15f * d.rank(Skill.FAVORED)));
        int level = d.level(), points = d.points();
        while (favor >= favorNeeded(level)) {
            favor -= favorNeeded(level);
            level++;
            points++;
        }
        d.withProgress(level, favor, points).save(p);
        if (level > d.level()) {
            p.sendSystemMessage(Component.literal("You reached level " + level + "! Spend your skill points in the skill tree.").withStyle(ChatFormatting.GOLD));
            if (d.level() < Ability.SECOND_LEVEL && level >= Ability.SECOND_LEVEL) {
                p.sendSystemMessage(Component.literal("New power unlocked: " + d.parent().abilities.get(1).title).withStyle(ChatFormatting.YELLOW, ChatFormatting.BOLD));
            }
            Powers.sound(p, SoundEvents.PLAYER_LEVELUP, 0.8f, 1.2f);
            Powers.particles(p, ParticleTypes.END_ROD, 25, 0.5, 0.1);
        }
    }

    public static void buy(ServerPlayer p, Skill s) {
        GodData d = GodData.of(p);
        if (!d.canBuy(s)) return;
        Map<String, Integer> skills = new HashMap<>(d.skills());
        skills.merge(s.id(), 1, Integer::sum);
        d.withSkills(skills, d.points() - 1).save(p);
        applyStats(p);
    }

    public static void respec(ServerPlayer p) {
        GodData d = GodData.of(p);
        if (d.spent() == 0) return;
        if (!p.isCreative()) {
            if (p.experienceLevel < RESPEC_COST) {
                p.sendOverlayMessage(Component.literal("You need " + RESPEC_COST + " experience levels to reset your skills.").withStyle(ChatFormatting.RED));
                return;
            }
            p.giveExperienceLevels(-RESPEC_COST);
        }
        d.withSkills(Map.of(), d.points() + d.spent()).save(p);
        applyStats(p);
    }

    public static void reset(ServerPlayer p) {
        GodData.EMPTY.save(p);
        applyStats(p);
    }

    // ------------------------------------------------------------------ stats

    public static void applyStats(ServerPlayer p) {
        GodData d = GodData.of(p);
        var add = AttributeModifier.Operation.ADD_VALUE;
        var mult = AttributeModifier.Operation.ADD_MULTIPLIED_BASE;
        stat(p, Attributes.ATTACK_DAMAGE, d.rank(Skill.MIGHT), add);
        stat(p, Attributes.ATTACK_SPEED, 0.06 * d.rank(Skill.FURY), mult);
        stat(p, Attributes.MAX_HEALTH, 2 * d.rank(Skill.VITALITY) - (d.is(God.HERMES) ? 4 : 0), add);
        stat(p, Attributes.ARMOR, d.rank(Skill.BRONZE_SKIN), add);
        stat(p, Attributes.MOVEMENT_SPEED, 0.04 * d.rank(Skill.SWIFTNESS) - (d.is(God.HEPHAESTUS) ? 0.08 : d.is(God.HERMES) ? -0.12 : 0), mult);
        stat(p, Attributes.JUMP_STRENGTH, 0.1 * d.rank(Skill.WINGED_SANDALS), mult);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    private static void stat(ServerPlayer p, Holder<Attribute> attribute, double amount, AttributeModifier.Operation op) {
        AttributeInstance inst = p.getAttribute(attribute);
        if (inst == null) return;
        inst.removeModifier(Godborn.id("skills"));
        if (amount != 0) inst.addPermanentModifier(new AttributeModifier(Godborn.id("skills"), amount, op));
    }
}
