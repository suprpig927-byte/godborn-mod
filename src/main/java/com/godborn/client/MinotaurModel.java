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

/** A broad-chested body with a bull's head, horns and mane. Moves like a player. */
public class MinotaurModel extends HumanoidModel<HumanoidRenderState> {
    public MinotaurModel(ModelPart root) { super(root); }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4, -8, -5, 8, 8, 8)                     // skull
                .texOffs(32, 0).addBox(-2.5f, -4, -9, 5, 4, 4)                // snout
                .texOffs(50, 0).addBox(-8, -7, -2, 4, 2, 2)                   // right horn
                .texOffs(62, 0).addBox(-9, -12, -2, 2, 6, 2)
                .texOffs(50, 0).addBox(4, -7, -2, 4, 2, 2)                    // left horn
                .texOffs(62, 0).addBox(7, -12, -2, 2, 6, 2), PartPose.ZERO);
        head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.ZERO);
        root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-6, 0, -3, 12, 12, 6)                   // chest
                .texOffs(72, 0).addBox(-5, -2, 1, 10, 7, 3)                   // mane
                .texOffs(0, 34).addBox(-6, 8, -3, 12, 6, 6, new CubeDeformation(0.35f))   // kilt
                .texOffs(36, 34).addBox(-0.5f, 11, 3, 1, 9, 1), PartPose.ZERO);           // tail
        root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(36, 16).addBox(-6, -2, -2.5f, 5, 13, 5), PartPose.offset(-5, 2, 0));
        root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(36, 16).mirror().addBox(1, -2, -2.5f, 5, 13, 5), PartPose.offset(5, 2, 0));
        root.addOrReplaceChild("right_leg", CubeListBuilder.create().texOffs(56, 16).addBox(-2.6f, 0, -2.5f, 5, 12, 5), PartPose.offset(-2.9f, 12, 0));
        root.addOrReplaceChild("left_leg", CubeListBuilder.create().texOffs(56, 16).mirror().addBox(-2.4f, 0, -2.5f, 5, 12, 5), PartPose.offset(2.9f, 12, 0));
        return LayerDefinition.create(mesh, 128, 64);
    }
}
