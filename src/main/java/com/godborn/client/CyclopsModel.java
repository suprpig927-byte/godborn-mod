package com.godborn.client;

import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.HumanoidRenderState;

/** One big eye, one small horn, and a spiked club. Lifts the club over its head before a slam. */
public class CyclopsModel extends HumanoidModel<CyclopsModel.State> {
    public static class State extends HumanoidRenderState {
        public boolean raised, blinded;
    }

    public CyclopsModel(ModelPart root) { super(root); }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -4, 8, 8, 8)
                .texOffs(32, 0).addBox(-1, -3, -5, 2, 2, 1)                    // nose
                .texOffs(40, 0).addBox(-3, -1, -4.5f, 6, 3, 3)                 // beard
                .texOffs(60, 0).addBox(-0.5f, -11, -2, 1, 3, 1), PartPose.ZERO);   // horn
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-6, 0, -3, 12, 12, 6)
                .texOffs(0, 34).addBox(-6, 8, -3, 12, 7, 6, new CubeDeformation(0.35f)), PartPose.ZERO);
        root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(36, 16).addBox(-6, -2, -2.5f, 5, 13, 5)
                .texOffs(80, 0).addBox(-4.5f, 8.5f, -9, 2, 2, 12)              // club handle
                .texOffs(80, 16).addBox(-6, 7, -19, 5, 5, 10), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(1, -2, -2.5f, 5, 13, 5), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(56, 16).addBox(-2.6f, 0, -2.5f, 5, 12, 5), PartPose.offset(-2.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(56, 16).mirror().addBox(-2.4f, 0, -2.5f, 5, 12, 5), PartPose.offset(2.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        if (state.raised) {
            rightArm.xRot = -2.9f;
            leftArm.xRot = -2.5f;
            rightArm.zRot = -0.2f;
            leftArm.zRot = 0.35f;
        } else if (state.blinded) {             // holding its eye
            leftArm.xRot = -2.1f;
            leftArm.yRot = 0.6f;
            head.xRot = 0.35f;
            head.zRot = (float) Math.sin(state.ageInTicks * 0.5) * 0.12f;
        }
    }
}
