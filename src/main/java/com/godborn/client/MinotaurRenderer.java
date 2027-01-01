package com.godborn.client;

import com.godborn.Godborn;
import com.godborn.Minotaur;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.layers.EyesLayer;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;

public class MinotaurRenderer extends MobRenderer<Minotaur, MinotaurModel.State, MinotaurModel> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(Godborn.id("minotaur"), "main");
    private static final Identifier TEXTURE = Godborn.id("textures/entity/minotaur.png");
    private static final RenderType EYES = RenderTypes.eyes(Godborn.id("textures/entity/minotaur_eyes.png"));

    public MinotaurRenderer(EntityRendererProvider.Context context) {
        super(context, new MinotaurModel(context.bakeLayer(LAYER)), 0.8f);
        addLayer(new EyesLayer<>(this) {
            @Override public RenderType renderType() { return EYES; }

            /** His eyes only glow once he's furious. */
            @Override
            public void submit(PoseStack pose, SubmitNodeCollector collector, int light, MinotaurModel.State state, float yRot, float xRot) {
                if (state.enraged && !state.isInvisible) super.submit(pose, collector, light, state, yRot, xRot);
            }
        });
    }

    @Override public MinotaurModel.State createRenderState() { return new MinotaurModel.State(); }
    @Override public Identifier getTextureLocation(MinotaurModel.State state) { return TEXTURE; }

    @Override
    public void extractRenderState(Minotaur boss, MinotaurModel.State state, float partial) {
        super.extractRenderState(boss, state, partial);
        ArmedEntityRenderState.extractArmedEntityRenderState(boss, state, itemModelResolver, partial);
        for (int i = 0; i < state.poses.length; i++) state.poses[i] = boss.pose(i, partial);
        state.move = boss.move();
        state.moveTime = boss.moveTime(partial);
        state.enraged = boss.enraged();
    }
}
