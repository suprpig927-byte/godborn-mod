package com.godborn.client;

import com.godborn.Cyclops;
import com.godborn.Godborn;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.resources.Identifier;

public class CyclopsRenderer extends HumanoidMobRenderer<Cyclops, CyclopsModel.State, CyclopsModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Godborn.id("cyclops"), "main");
    private static final Identifier TEXTURE = Godborn.id("textures/entity/cyclops.png");

    public CyclopsRenderer(EntityRendererProvider.Context context) { super(context, new CyclopsModel(context.bakeLayer(LAYER)), 0.7f); }

    @Override public CyclopsModel.State createRenderState() { return new CyclopsModel.State(); }
    @Override public Identifier getTextureLocation(CyclopsModel.State state) { return TEXTURE; }

    @Override
    public void extractRenderState(Cyclops cyclops, CyclopsModel.State state, float partial) {
        super.extractRenderState(cyclops, state, partial);
        state.raised = cyclops.raised();
        state.blinded = cyclops.blinded();
    }
}
