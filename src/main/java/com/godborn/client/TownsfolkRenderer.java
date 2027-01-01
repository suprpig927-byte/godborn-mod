package com.godborn.client;

import com.godborn.Godborn;
import com.godborn.Townsfolk;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

/** Townsfolk are shaped like players and wear tunics and leaf crowns. */
public class TownsfolkRenderer extends HumanoidMobRenderer<Townsfolk, TownsfolkRenderer.State, HumanoidModel<TownsfolkRenderer.State>> {
    public static class State extends HumanoidRenderState {
        public int look;
    }

    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Godborn.id("townsfolk"), "main");

    public static LayerDefinition createLayer() { return LayerDefinition.create(HumanoidModel.createMesh(CubeDeformation.NONE, 0f), 64, 64); }

    public TownsfolkRenderer(EntityRendererProvider.Context context) { super(context, new HumanoidModel<>(context.bakeLayer(LAYER)), 0.5f); }

    @Override public State createRenderState() { return new State(); }
    @Override public Identifier getTextureLocation(State state) { return Godborn.id("textures/entity/townsfolk_" + state.look + ".png"); }

    @Override
    public void extractRenderState(Townsfolk folk, State state, float partial) {
        super.extractRenderState(folk, state, partial);
        state.look = Math.floorMod(folk.look(), Townsfolk.LOOKS);
    }
}
