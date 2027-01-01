package com.godborn.client;

import com.godborn.Godborn;
import com.godborn.Scorpion;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

/** Draws the giant scorpion and the little ones, which only differ in color and size. */
public class ScorpionRenderer<T extends Scorpion> extends MobRenderer<T, ScorpionModel.State, ScorpionModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Godborn.id("scorpion"), "main");
    private static final RenderType GLOW = RenderTypes.eyes(Godborn.id("textures/entity/scorpion_glow.png"));
    private final Identifier texture;

    public ScorpionRenderer(EntityRendererProvider.Context context, String name) {
        super(context, new ScorpionModel(context.bakeLayer(LAYER)), 0.7f);
        this.texture = Godborn.id("textures/entity/" + name + ".png");
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return GLOW; }
        });
    }

    @Override public ScorpionModel.State createRenderState() { return new ScorpionModel.State(); }
    @Override public Identifier getTextureLocation(ScorpionModel.State state) { return texture; }

    @Override
    public void extractRenderState(T scorpion, ScorpionModel.State state, float partial) {
        super.extractRenderState(scorpion, state, partial);
        ArmedEntityRenderState.extractArmedEntityRenderState(scorpion, state, itemModelResolver, partial);
        for (int i = 0; i < state.poses.length; i++) state.poses[i] = scorpion.pose(i, partial);
    }
}
