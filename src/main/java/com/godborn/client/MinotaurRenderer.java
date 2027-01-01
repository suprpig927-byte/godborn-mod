package com.godborn.client;

import com.godborn.Godborn;
import com.godborn.Minotaur;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.HumanoidMobRenderer;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;
import net.minecraft.resources.Identifier;

public class MinotaurRenderer extends HumanoidMobRenderer<Minotaur, HumanoidRenderState, MinotaurModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Godborn.id("minotaur"), "main");
    private static final Identifier TEXTURE = Godborn.id("textures/entity/minotaur.png");

    public MinotaurRenderer(EntityRendererProvider.Context context) { super(context, new MinotaurModel(context.bakeLayer(LAYER)), 0.8f); }

    @Override public HumanoidRenderState createRenderState() { return new HumanoidRenderState(); }
    @Override public Identifier getTextureLocation(HumanoidRenderState state) { return TEXTURE; }
}
