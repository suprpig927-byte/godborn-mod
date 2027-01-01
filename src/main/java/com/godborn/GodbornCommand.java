package com.godborn;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandPermissionLevels;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** For testing (operators only): /godborn reset, /godborn favor, /godborn cooldowns, /godborn god (name). They affect whoever types them. */
public final class GodbornCommand {
    private GodbornCommand() {}

    private interface Action { void run(ServerPlayer p); }

    private static LiteralArgumentBuilder<CommandSourceStack> option(String name, String done, Action action) {
        return Commands.literal(name).executes(ctx -> run(ctx.getSource(), done, action));
    }

    private static int run(CommandSourceStack source, String done, Action action) throws CommandSyntaxException {
        action.run(source.getPlayerOrException());
        source.sendSuccess(() -> Component.literal(done), false);
        return 1;
    }

    static void register(RegisterCommandsEvent event) {
        LiteralArgumentBuilder<CommandSourceStack> god = Commands.literal("god");
        for (God g : God.values()) god.then(option(g.id(), "Your parent is now " + g.title + ".", p -> Progress.claim(p, g)));
        event.getDispatcher().register(Commands.literal("godborn")
                .requires(Commands.hasPermission(CommandPermissionLevels.LEVEL_GAMEMASTERS))
                .then(god)
                .then(option("reset", "You're a mortal again.", Progress::reset))
                .then(option("favor", "+500 favor.", p -> Progress.addFavor(p, 500)))
                .then(option("cooldowns", "Your powers are ready.", p -> GodData.of(p).withReady(0, 0).withReady(1, 0).save(p))));
    }
}
