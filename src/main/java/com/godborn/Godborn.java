package com.godborn;

import com.mojang.logging.LogUtils;
import net.minecraft.resources.Identifier;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import org.slf4j.Logger;

@Mod(Godborn.MODID)
public class Godborn {
    public static final String MODID = "godborn";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static Identifier id(String path) { return Identifier.fromNamespaceAndPath(MODID, path); }

    public Godborn(IEventBus modBus) {
        Hunt.init();
        Gifts.init();
        Ships.init();
        GodData.ATTACHMENTS.register(modBus);
        Content.register(modBus);
        Labyrinth.register(modBus);
        Town.register(modBus);
        modBus.addListener(Net::register);
        Events.register(NeoForge.EVENT_BUS);
    }
}
