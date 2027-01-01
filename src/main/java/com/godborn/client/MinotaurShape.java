package com.godborn.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Written by tools/make_minotaur.py. Change the shape there, not here. */
final class MinotaurShape {
    private MinotaurShape() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition hips = root.addOrReplaceChild("hips", CubeListBuilder.create()
                .texOffs(179, 36).addBox(-6f, -1.4f, -3.8f, 12f, 2.1f, 7.5f)
                .texOffs(134, 70).addBox(-1.5f, -1.8f, -4.4f, 3f, 2.8f, 0.7f)
                .texOffs(155, 61).addBox(-5.6f, 0.4f, 3.2f, 2.6f, 5.2f, 0.9f)
                .texOffs(75, 77).addBox(-5.65f, 5.4f, 3.15f, 2.7f, 0.8f, 1f)
                .texOffs(163, 61).addBox(-2.7f, 0.4f, 3.2f, 2.6f, 5.2f, 0.9f)
                .texOffs(84, 77).addBox(-2.75f, 5.4f, 3.15f, 2.7f, 0.8f, 1f)
                .texOffs(171, 61).addBox(0.2f, 0.4f, 3.2f, 2.6f, 5.2f, 0.9f)
                .texOffs(93, 77).addBox(0.15f, 5.4f, 3.15f, 2.7f, 0.8f, 1f)
                .texOffs(179, 61).addBox(3.1f, 0.4f, 3.2f, 2.6f, 5.2f, 0.9f)
                .texOffs(102, 77).addBox(3.05f, 5.4f, 3.15f, 2.7f, 0.8f, 1f)
                .texOffs(52, 36).addBox(-6.5f, 0.5f, -3.1f, 0.9f, 4.9f, 6.3f)
                .texOffs(213, 50).addBox(-6.55f, 5.2f, -3.15f, 1f, 0.8f, 6.4f)
                .texOffs(68, 36).addBox(5.6f, 0.5f, -3.1f, 0.9f, 4.9f, 6.3f)
                .texOffs(229, 50).addBox(5.55f, 5.2f, -3.15f, 1f, 0.8f, 6.4f),
                PartPose.offsetAndRotation(0f, 11f, 0f, 0f, -0f, -0f));
        PartDefinition torso = hips.addOrReplaceChild("torso", CubeListBuilder.create()
                .texOffs(218, 0).addBox(-5.5f, -6f, -3.2f, 11f, 6f, 6.2f)
                .texOffs(6, 0).addBox(-7.5f, -13.5f, -4.2f, 15f, 8f, 8f)
                .texOffs(184, 0).addBox(-6.5f, -14.4f, 2.6f, 13f, 9.4f, 3.2f)
                .texOffs(113, 36).addBox(-5.2f, -16f, -2.6f, 10.4f, 3.4f, 7f)
                .texOffs(44, 61).addBox(-3.4f, -5.6f, 2.3f, 6.8f, 5f, 2f)
                .texOffs(237, 70).addBox(-6.6f, -13.6f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(244, 70).addBox(-4.85f, -12.55f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(0, 77).addBox(-3.1f, -11.5f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(7, 77).addBox(-1.35f, -10.45f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(14, 77).addBox(0.4f, -9.4f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(21, 77).addBox(2.15f, -8.35f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(28, 77).addBox(3.9f, -7.3f, -4.65f, 2.1f, 1.6f, 0.5f)
                .texOffs(143, 70).addBox(-1.4f, -11f, -5f, 2.8f, 2.8f, 0.6f),
                PartPose.offsetAndRotation(0f, 0f, 0f, 0.157f, -0f, -0f));
        PartDefinition head = torso.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(53, 0).addBox(-4.2f, -7f, -3f, 8.4f, 8f, 7.5f)
                .texOffs(81, 50).addBox(-3.4f, -2.4f, -6.7f, 6.8f, 4.4f, 4.2f)
                .texOffs(97, 70).addBox(-3.1f, -2.2f, -7.4f, 6.2f, 3.4f, 0.8f)
                .texOffs(180, 70).addBox(-4.5f, -5.6f, -3.7f, 9f, 1.4f, 1.5f)
                .texOffs(113, 61).addBox(-2.6f, -7.9f, -3.5f, 5.2f, 3.4f, 3.1f)
                .texOffs(161, 36).addBox(-3f, -7.4f, 4.2f, 6f, 7.4f, 2.4f)
                .texOffs(111, 77).addBox(-1.3f, 2.9f, -7.85f, 2.6f, 0.6f, 0.5f)
                .texOffs(229, 70).addBox(-1.5f, 1.1f, -7.85f, 0.6f, 1.9f, 0.5f)
                .texOffs(233, 70).addBox(0.9f, 1.1f, -7.85f, 0.6f, 1.9f, 0.5f)
                .texOffs(187, 61).addBox(-7.1f, -7.5f, -0.5f, 3.2f, 2.9f, 2.9f)
                .texOffs(61, 70).addBox(-9.8f, -7.7f, -0.3f, 3f, 2.5f, 2.4f)
                .texOffs(0, 70).addBox(-11.4f, -9.6f, -0.3f, 2.2f, 3.6f, 2f)
                .texOffs(112, 70).addBox(-11.1f, -11.9f, -0.4f, 1.5f, 2.6f, 1.5f)
                .texOffs(215, 61).addBox(-7.5f, -7.9f, -0.5f, 0.8f, 2.9f, 2.8f)
                .texOffs(201, 61).addBox(3.9f, -7.5f, -0.5f, 3.2f, 2.9f, 2.9f)
                .texOffs(73, 70).addBox(6.8f, -7.7f, -0.3f, 3f, 2.5f, 2.4f)
                .texOffs(10, 70).addBox(9.2f, -9.6f, -0.3f, 2.2f, 3.6f, 2f)
                .texOffs(119, 70).addBox(9.6f, -11.9f, -0.4f, 1.5f, 2.6f, 1.5f)
                .texOffs(224, 61).addBox(6.7f, -7.9f, -0.5f, 0.8f, 2.9f, 2.8f),
                PartPose.offsetAndRotation(0f, -14f, -3f, -0.07f, -0f, -0f));
        PartDefinition jaw = head.addOrReplaceChild("jaw", CubeListBuilder.create()
                .texOffs(20, 70).addBox(-2.6f, 0f, -4f, 5.2f, 1.5f, 4f)
                .texOffs(85, 70).addBox(-1.6f, 1.4f, -3f, 3.2f, 2.4f, 2f),
                PartPose.offsetAndRotation(0f, 1.6f, -2f, 0f, -0f, -0f));
        PartDefinition rightEar = head.addOrReplaceChild("right_ear", CubeListBuilder.create()
                .texOffs(158, 70).addBox(-3.6f, -1.3f, -0.8f, 3.6f, 1.9f, 1.2f),
                PartPose.offsetAndRotation(-4f, -3f, 2f, 0f, -0f, -0f));
        PartDefinition leftEar = head.addOrReplaceChild("left_ear", CubeListBuilder.create()
                .texOffs(169, 70).addBox(0f, -1.3f, -0.8f, 3.6f, 1.9f, 1.2f),
                PartPose.offsetAndRotation(4f, -3f, 2f, 0f, -0f, -0f));
        PartDefinition kilt = hips.addOrReplaceChild("kilt", CubeListBuilder.create()
                .texOffs(233, 61).addBox(-5.9f, 0.4f, -1f, 2.2f, 4.7f, 0.9f)
                .texOffs(35, 77).addBox(-5.95f, 4.9f, -1.05f, 2.3f, 0.8f, 1f)
                .texOffs(131, 61).addBox(-3.5f, 0.4f, -1f, 2.2f, 5.4f, 0.9f)
                .texOffs(43, 77).addBox(-3.55f, 5.6f, -1.05f, 2.3f, 0.8f, 1f)
                .texOffs(139, 61).addBox(-1.1f, 0.4f, -1f, 2.2f, 5.4f, 0.9f)
                .texOffs(51, 77).addBox(-1.15f, 5.6f, -1.05f, 2.3f, 0.8f, 1f)
                .texOffs(147, 61).addBox(1.3f, 0.4f, -1f, 2.2f, 5.4f, 0.9f)
                .texOffs(59, 77).addBox(1.25f, 5.6f, -1.05f, 2.3f, 0.8f, 1f)
                .texOffs(241, 61).addBox(3.7f, 0.4f, -1f, 2.2f, 4.7f, 0.9f)
                .texOffs(67, 77).addBox(3.65f, 4.9f, -1.05f, 2.3f, 0.8f, 1f),
                PartPose.offsetAndRotation(0f, 0f, -3f, 0f, -0f, -0f));
        PartDefinition tail = hips.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(114, 50).addBox(-0.5f, 0f, -0.5f, 1f, 7f, 1f),
                PartPose.offsetAndRotation(0f, -1f, 3.4f, 0.244f, -0f, -0f));
        PartDefinition tuft = tail.addOrReplaceChild("tuft", CubeListBuilder.create()
                .texOffs(40, 70).addBox(-1f, -0.4f, -1f, 2f, 3.4f, 2f),
                PartPose.offsetAndRotation(0f, 7f, 0f, 0f, -0f, -0f));
        PartDefinition rightArm = torso.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(86, 0).addBox(-4.7f, -1.5f, -2.9f, 5.4f, 8f, 5.8f)
                .texOffs(84, 36).addBox(-5.4f, -2f, -3.6f, 6.6f, 3.4f, 7.2f)
                .texOffs(62, 50).addBox(-5.9f, 0.4f, -3.4f, 2f, 2.4f, 6.8f)
                .texOffs(126, 70).addBox(-3.5f, -3.8f, -0.8f, 1.6f, 2f, 1.6f)
                .texOffs(151, 70).addBox(-5.6f, -3.1f, -0.7f, 1.4f, 1.7f, 1.4f),
                PartPose.offsetAndRotation(-8f, -12f, 0f, -0.349f, -0f, 0.122f));
        PartDefinition leftArm = torso.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(110, 0).addBox(-0.7f, -1.5f, -2.9f, 5.4f, 8f, 5.8f),
                PartPose.offsetAndRotation(8f, -12f, 0f, 0.07f, -0f, -0.157f));
        PartDefinition rightForearm = rightArm.addOrReplaceChild("right_forearm", CubeListBuilder.create()
                .texOffs(10, 36).addBox(-2.3f, -0.3f, -2.5f, 4.6f, 6.6f, 5f)
                .texOffs(219, 36).addBox(-2.7f, 1.9f, -2.9f, 5.4f, 3.6f, 5.8f)
                .texOffs(63, 61).addBox(-2.8f, 3.3f, -3f, 5.6f, 0.8f, 6f)
                .texOffs(175, 50).addBox(-2.1f, 5.9f, -2.2f, 4.2f, 2.8f, 4.4f),
                PartPose.offsetAndRotation(-2f, 6.5f, 0f, -0.349f, -0f, -0f));
        PartDefinition leftForearm = leftArm.addOrReplaceChild("left_forearm", CubeListBuilder.create()
                .texOffs(31, 36).addBox(-2.3f, -0.3f, -2.5f, 4.6f, 6.6f, 5f)
                .texOffs(0, 50).addBox(-2.7f, 1.9f, -2.9f, 5.4f, 3.6f, 5.8f)
                .texOffs(88, 61).addBox(-2.8f, 3.3f, -3f, 5.6f, 0.8f, 6f)
                .texOffs(194, 50).addBox(-2.1f, 5.9f, -2.2f, 4.2f, 2.8f, 4.4f),
                PartPose.offsetAndRotation(2f, 6.5f, 0f, -0.279f, -0f, -0f));
        PartDefinition axe = rightForearm.addOrReplaceChild("axe", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-0.6f, -19f, -0.6f, 1.2f, 33f, 1.2f)
                .texOffs(104, 50).addBox(-1.2f, -17.4f, -1f, 2.4f, 6.4f, 2f)
                .texOffs(202, 70).addBox(-0.9f, 0.8f, -0.9f, 1.8f, 0.9f, 1.8f)
                .texOffs(211, 70).addBox(-0.9f, -2.9f, -0.9f, 1.8f, 0.9f, 1.8f)
                .texOffs(220, 70).addBox(-0.9f, 13.5f, -0.9f, 1.8f, 0.9f, 1.8f)
                .texOffs(49, 70).addBox(-2.7f, -16.4f, -0.45f, 1.6f, 4.4f, 0.9f)
                .texOffs(163, 50).addBox(-4.2f, -17.4f, -0.45f, 1.6f, 6.4f, 0.9f)
                .texOffs(149, 36).addBox(-5.6f, -18.8f, -0.45f, 1.5f, 9.2f, 0.9f)
                .texOffs(0, 36).addBox(-6.3f, -19.8f, -0.45f, 0.8f, 11.2f, 0.9f)
                .texOffs(55, 70).addBox(1.1f, -16.4f, -0.45f, 1.6f, 4.4f, 0.9f)
                .texOffs(169, 50).addBox(2.6f, -17.4f, -0.45f, 1.6f, 6.4f, 0.9f)
                .texOffs(155, 36).addBox(4.1f, -18.8f, -0.45f, 1.5f, 9.2f, 0.9f)
                .texOffs(5, 36).addBox(5.5f, -19.8f, -0.45f, 0.8f, 11.2f, 0.9f),
                PartPose.offsetAndRotation(0f, 7.5f, 0f, 0.908f, -0f, -0.209f));
        PartDefinition rightLeg = root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(134, 0).addBox(-2.9f, -0.5f, -3.1f, 5.8f, 7f, 6f),
                PartPose.offsetAndRotation(-3.6f, 11f, 0f, -0.07f, -0.07f, -0f));
        PartDefinition leftLeg = root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(159, 0).addBox(-2.9f, -0.5f, -3.1f, 5.8f, 7f, 6f),
                PartPose.offsetAndRotation(3.6f, 11f, 0f, -0.07f, 0.07f, -0f));
        PartDefinition rightShin = rightLeg.addOrReplaceChild("right_shin", CubeListBuilder.create()
                .texOffs(24, 50).addBox(-2.2f, -0.2f, -1.2f, 4.4f, 4.6f, 4.6f)
                .texOffs(0, 61).addBox(-2.6f, 3.5f, -1.8f, 5.2f, 1.9f, 5.3f)
                .texOffs(119, 50).addBox(-2.4f, 5.1f, -2.9f, 4.8f, 1.9f, 5.7f),
                PartPose.offsetAndRotation(0f, 6f, 0f, 0.07f, -0f, -0f));
        PartDefinition leftShin = leftLeg.addOrReplaceChild("left_shin", CubeListBuilder.create()
                .texOffs(43, 50).addBox(-2.2f, -0.2f, -1.2f, 4.4f, 4.6f, 4.6f)
                .texOffs(22, 61).addBox(-2.6f, 3.5f, -1.8f, 5.2f, 1.9f, 5.3f)
                .texOffs(141, 50).addBox(-2.4f, 5.1f, -2.9f, 4.8f, 1.9f, 5.7f),
                PartPose.offsetAndRotation(0f, 6f, 0f, 0.07f, -0f, -0f));
        return LayerDefinition.create(mesh, 256, 128);
    }
}
