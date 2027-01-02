package com.godborn.client;

import com.godborn.Content;
import com.godborn.GodData;
import com.godborn.Godborn;
import com.godborn.Net;
import com.godborn.Ship;
import com.godborn.ShipKind;
import com.mojang.blaze3d.platform.InputConstants;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterHudLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.network.ClientPacketDistributor;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;
import net.neoforged.neoforge.common.NeoForge;

/** Keys, menus, the on-screen display and every creature's looks. Only runs on a player's own game, never on a server. */
@Mod(value = Godborn.MODID, dist = Dist.CLIENT)
public class GodbornClient {
    public static final KeyMapping.Category CATEGORY = new KeyMapping.Category(Godborn.id("godborn"));
    public static final KeyMapping MENU = key("menu", InputConstants.KEY_G);
    public static final KeyMapping[] POWERS = {key("power_1", InputConstants.KEY_R), key("power_2", InputConstants.KEY_V)};

    private static KeyMapping key(String name, int code) { return new KeyMapping("key.godborn." + name, code, CATEGORY); }

    /** Ticks since joining a world without a god, so the menu opens by itself once. */
    private static int waited;

    public GodbornClient(IEventBus modBus) {
        modBus.addListener((RegisterKeyMappingsEvent e) -> {
            e.registerCategory(CATEGORY);
            e.register(MENU);
            for (KeyMapping k : POWERS) e.register(k);
        });
        modBus.addListener((RegisterHudLayersEvent e) -> e.registerAboveAll(Godborn.id("powers"), PowerHud::draw));
        modBus.addListener((EntityRenderersEvent.RegisterLayerDefinitions e) -> {
            e.registerLayerDefinition(MinotaurRenderer.LAYER, MinotaurModel::createLayer);
            e.registerLayerDefinition(CyclopsRenderer.LAYER, CyclopsModel::createLayer);
            e.registerLayerDefinition(ScorpionRenderer.LAYER, ScorpionModel::createLayer);
            e.registerLayerDefinition(TownsfolkRenderer.LAYER, TownsfolkRenderer::createLayer);
        });
        var renderers = DependentDeferredRegister.createEntityRenderers(Godborn.MODID);
        renderers.registerRenderer(Content.MINOTAUR, MinotaurRenderer::new);
        renderers.registerRenderer(Content.CYCLOPS, CyclopsRenderer::new);
        renderers.registerRenderer(Content.GIANT_SCORPION, c -> new ScorpionRenderer<>(c, "giant_scorpion"));
        renderers.registerRenderer(Content.SCORPLING, c -> new ScorpionRenderer<>(c, "scorpling"));
        renderers.registerRenderer(Content.TOWNSFOLK, TownsfolkRenderer::new);
        for (ShipKind k : ShipKind.values()) renderers.registerRenderer(Content.SHIP_TYPES.get(k), c -> new ShipRenderer(c, k));
        renderers.register(modBus);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent e) -> {
            if (Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() instanceof Ship s) e.setDistance(Math.max(e.getDistance(), 4 + (float) s.kind.length * 1.3f));
        });
        NeoForge.EVENT_BUS.addListener(GodbornClient::tick);
    }

    private static boolean jumping;
    /** How the captain was looking at the world before taking the helm. */
    private static net.minecraft.client.CameraType ashore;

    /** Passes the captain's keys on to the ship. */
    private static void sail(net.minecraft.client.player.LocalPlayer p) {
        var keys = p.input.keyPresses;
        boolean jump = keys.jump() && p.getVehicle() instanceof Ship;
        if (jump && !jumping) ClientPacketDistributor.sendToServer(new Net.ShipAction());
        jumping = jump;
        var options = Minecraft.getInstance().options;
        if (!(p.getVehicle() instanceof Ship s) || s.getControllingPassenger() != p) {
            if (ashore != null) options.setCameraType(ashore);
            ashore = null;
            return;
        }
        if (ashore == null) {        // show the captain the whole ship. F5 still works as usual
            ashore = options.getCameraType();
            options.setCameraType(net.minecraft.client.CameraType.THIRD_PERSON_BACK);
        }
        float go = (keys.forward() ? 1 : 0) - (keys.backward() ? 1 : 0), lift = 0;
        if (s.kind == ShipKind.POSEIDONS_CHARIOT) lift = jump ? 1 : go > 0 && p.getXRot() > 25 ? -Math.min(1, (p.getXRot() - 10) / 50) : go > 0 && p.getXRot() < -15 ? Math.min(1, -p.getXRot() / 50) : 0;
        s.steer((keys.right() ? 1 : 0) - (keys.left() ? 1 : 0), go, lift);
    }

    private static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) {
            waited = 0;
            return;
        }
        sail(mc.player);
        boolean mortal = GodData.of(mc.player).god().isEmpty();
        if (mortal && waited < 60 && ++waited == 60) {
            if (mc.gui.screen() == null) mc.gui.setScreen(new GodScreen());
            else waited = 40;      // something else is open: try again in a moment
        }
        while (MENU.consumeClick()) mc.gui.setScreen(mortal ? new GodScreen() : new SkillScreen());
        for (int i = 0; i < POWERS.length; i++) {
            while (POWERS[i].consumeClick()) ClientPacketDistributor.sendToServer(new Net.UsePower(i));
        }
    }
}
