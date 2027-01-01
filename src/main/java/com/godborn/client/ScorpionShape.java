package com.godborn.client;

import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;

/** Written by tools/make_scorpion.py. Change the shape there, not here. */
final class ScorpionShape {
    private ScorpionShape() {}

    static LayerDefinition create() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5.6f, -1f, -8f, 11.2f, 5f, 17.5f)
                .texOffs(59, 0).addBox(-4.6f, 3.6f, -7f, 9.2f, 1.2f, 15f)
                .texOffs(82, 37).addBox(-4.7f, -2.2f, 6.9f, 9.4f, 3f, 3.3f)
                .texOffs(190, 58).addBox(-3.7f, -1.6f, 6.5f, 7.4f, 2f, 0.5f)
                .texOffs(150, 58).addBox(-0.8f, -3f, 7.5f, 1.6f, 0.9f, 1.9f)
                .texOffs(109, 37).addBox(-6f, -2.7f, 3.3f, 12f, 3f, 3.3f)
                .texOffs(207, 58).addBox(-5f, -1.9f, 2.9f, 10f, 2f, 0.5f)
                .texOffs(158, 58).addBox(-0.8f, -3.5f, 3.9f, 1.6f, 0.9f, 1.9f)
                .texOffs(141, 37).addBox(-6.8f, -2.7f, -0.3f, 13.6f, 3f, 3.3f)
                .texOffs(229, 58).addBox(-5.8f, -1.9f, -0.7f, 11.6f, 2f, 0.5f)
                .texOffs(166, 58).addBox(-0.8f, -3.5f, 0.3f, 1.6f, 0.9f, 1.9f)
                .texOffs(176, 37).addBox(-6.8f, -2.7f, -3.9f, 13.6f, 3f, 3.3f)
                .texOffs(0, 63).addBox(-5.8f, -1.9f, -4.3f, 11.6f, 2f, 0.5f)
                .texOffs(174, 58).addBox(-0.8f, -3.5f, -3.3f, 1.6f, 0.9f, 1.9f)
                .texOffs(211, 37).addBox(-6.2f, -2.2f, -7.5f, 12.4f, 3f, 3.3f)
                .texOffs(26, 63).addBox(-5.2f, -1.6f, -7.9f, 10.4f, 2f, 0.5f)
                .texOffs(182, 58).addBox(-0.8f, -3f, -6.9f, 1.6f, 0.9f, 1.9f),
                PartPose.offsetAndRotation(0f, 15f, 0f, 0f, -0f, -0f));
        PartDefinition head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(111, 24).addBox(-5.2f, -2.3f, -5.6f, 10.4f, 5.2f, 5.2f)
                .texOffs(84, 46).addBox(-4.2f, -2.9f, -4.8f, 8.4f, 1f, 4f)
                .texOffs(25, 46).addBox(-3.6f, 2.5f, -5.6f, 7.2f, 1.2f, 4.6f)
                .texOffs(49, 63).addBox(-3.5f, -1.2f, -6f, 2f, 1.6f, 0.5f)
                .texOffs(209, 63).addBox(-4.7f, -2f, -5.9f, 1f, 0.9f, 0.5f)
                .texOffs(55, 63).addBox(1.5f, -1.2f, -6f, 2f, 1.6f, 0.5f)
                .texOffs(213, 63).addBox(3.7f, -2f, -5.9f, 1f, 0.9f, 0.5f),
                PartPose.offsetAndRotation(0f, 0.5f, -7f, 0f, -0f, -0f));
        PartDefinition leftFang = head.addOrReplaceChild("left_fang", CubeListBuilder.create()
                .texOffs(131, 46).addBox(-0.9f, -0.4f, -2.1f, 1.8f, 2.4f, 2.4f)
                .texOffs(138, 58).addBox(-0.8f, 1.4f, -1.7f, 1f, 2f, 1f),
                PartPose.offsetAndRotation(1.6f, 1.5f, -5.5f, 0f, -0f, -0f));
        PartDefinition rightFang = head.addOrReplaceChild("right_fang", CubeListBuilder.create()
                .texOffs(121, 46).addBox(-0.9f, -0.4f, -2.1f, 1.8f, 2.4f, 2.4f)
                .texOffs(133, 58).addBox(-0.2f, 1.4f, -1.7f, 1f, 2f, 1f),
                PartPose.offsetAndRotation(-1.6f, 1.5f, -5.5f, 0f, -0f, -0f));
        PartDefinition tail0 = body.addOrReplaceChild("tail0", CubeListBuilder.create()
                .texOffs(22, 24).addBox(-2.9f, -2.9f, -0.2f, 5.8f, 5.8f, 5.6f)
                .texOffs(152, 46).addBox(-2.4f, -3.5f, 1f, 4.8f, 0.9f, 3.6f)
                .texOffs(72, 46).addBox(-2.3f, -2.3f, 5.2f, 4.6f, 4.6f, 0.5f),
                PartPose.offsetAndRotation(0f, -0.2f, 9.5f, 0.559f, -0f, -0f));
        PartDefinition tail1 = tail0.addOrReplaceChild("tail1", CubeListBuilder.create()
                .texOffs(88, 24).addBox(-2.675f, -2.675f, -0.2f, 5.35f, 5.35f, 5.48f)
                .texOffs(170, 46).addBox(-2.175f, -3.275f, 1f, 4.35f, 0.9f, 3.48f)
                .texOffs(141, 46).addBox(-2.075f, -2.075f, 5.08f, 4.15f, 4.15f, 0.5f),
                PartPose.offsetAndRotation(0f, 0f, 5.6f, 0.524f, -0f, -0f));
        PartDefinition tail2 = tail1.addOrReplaceChild("tail2", CubeListBuilder.create()
                .texOffs(144, 24).addBox(-2.45f, -2.45f, -0.2f, 4.9f, 4.9f, 5.36f)
                .texOffs(187, 46).addBox(-1.95f, -3.05f, 1f, 3.9f, 0.9f, 3.36f)
                .texOffs(203, 46).addBox(-1.85f, -1.85f, 4.96f, 3.7f, 3.7f, 0.5f),
                PartPose.offsetAndRotation(0f, 0f, 5.48f, 0.541f, -0f, -0f));
        PartDefinition tail3 = tail2.addOrReplaceChild("tail3", CubeListBuilder.create()
                .texOffs(166, 24).addBox(-2.225f, -2.225f, -0.2f, 4.45f, 4.45f, 5.24f)
                .texOffs(213, 46).addBox(-1.725f, -2.825f, 1f, 3.45f, 0.9f, 3.24f)
                .texOffs(213, 53).addBox(-1.625f, -1.625f, 4.84f, 3.25f, 3.25f, 0.5f),
                PartPose.offsetAndRotation(0f, 0f, 5.36f, 0.559f, -0f, -0f));
        PartDefinition tail4 = tail3.addOrReplaceChild("tail4", CubeListBuilder.create()
                .texOffs(187, 24).addBox(-2f, -2f, -0.2f, 4f, 4f, 5.12f)
                .texOffs(228, 46).addBox(-1.5f, -2.6f, 1f, 3f, 0.9f, 3.12f)
                .texOffs(222, 53).addBox(-1.4f, -1.4f, 4.72f, 2.8f, 2.8f, 0.5f),
                PartPose.offsetAndRotation(0f, 0f, 5.24f, 0.576f, -0f, -0f));
        PartDefinition tail5 = tail4.addOrReplaceChild("tail5", CubeListBuilder.create()
                .texOffs(226, 24).addBox(-1.775f, -1.775f, -0.2f, 3.55f, 3.55f, 5f)
                .texOffs(200, 53).addBox(-1.275f, -2.375f, 1f, 2.55f, 0.9f, 3f)
                .texOffs(143, 58).addBox(-1.175f, -1.175f, 4.6f, 2.35f, 2.35f, 0.5f),
                PartPose.offsetAndRotation(0f, 0f, 5.12f, 0.524f, -0f, -0f));
        PartDefinition stinger = tail5.addOrReplaceChild("stinger", CubeListBuilder.create()
                .texOffs(207, 24).addBox(-2.1f, -2.1f, -0.1f, 4.2f, 4.2f, 4.5f)
                .texOffs(12, 46).addBox(-1.3f, -0.7f, 4.2f, 2.6f, 2.6f, 3.2f)
                .texOffs(110, 46).addBox(-0.7f, 0.7f, 7f, 1.4f, 1.6f, 3.2f),
                PartPose.offsetAndRotation(0f, 0f, 5f, 0.593f, -0f, -0f));
        PartDefinition rightLeg0 = body.addOrReplaceChild("right_leg0", CubeListBuilder.create()
                .texOffs(0, 53).addBox(-9.4f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(-5.2f, 1f, 6.5f, 0f, 0.524f, 0.489f));
        PartDefinition rightShin0 = rightLeg0.addOrReplaceChild("right_shin0", CubeListBuilder.create()
                .texOffs(230, 53).addBox(-6.8f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(61, 63).addBox(-12.8f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(-9f, 0f, 0f, 0f, -0f, -1.606f));
        PartDefinition rightLeg1 = body.addOrReplaceChild("right_leg1", CubeListBuilder.create()
                .texOffs(25, 53).addBox(-9.4f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(-5.2f, 1f, 2.8f, 0f, 0.175f, 0.489f));
        PartDefinition rightShin1 = rightLeg1.addOrReplaceChild("right_shin1", CubeListBuilder.create()
                .texOffs(0, 58).addBox(-6.8f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(77, 63).addBox(-12.8f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(-9f, 0f, 0f, 0f, -0f, -1.606f));
        PartDefinition rightLeg2 = body.addOrReplaceChild("right_leg2", CubeListBuilder.create()
                .texOffs(50, 53).addBox(-9.4f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(-5.2f, 1f, -0.9f, 0f, -0.175f, 0.489f));
        PartDefinition rightShin2 = rightLeg2.addOrReplaceChild("right_shin2", CubeListBuilder.create()
                .texOffs(19, 58).addBox(-6.8f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(93, 63).addBox(-12.8f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(-9f, 0f, 0f, 0f, -0f, -1.606f));
        PartDefinition rightLeg3 = body.addOrReplaceChild("right_leg3", CubeListBuilder.create()
                .texOffs(75, 53).addBox(-9.4f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(-5.2f, 1f, -4.6f, 0f, -0.524f, 0.489f));
        PartDefinition rightShin3 = rightLeg3.addOrReplaceChild("right_shin3", CubeListBuilder.create()
                .texOffs(38, 58).addBox(-6.8f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(109, 63).addBox(-12.8f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(-9f, 0f, 0f, 0f, -0f, -1.606f));
        PartDefinition rightArm = body.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(167, 0).addBox(-1.5f, -1.6f, -9.2f, 3f, 3f, 9.6f)
                .texOffs(52, 37).addBox(-1.8f, -1.8f, -10f, 3.6f, 3.4f, 3.4f),
                PartPose.offsetAndRotation(-4.6f, 1.6f, -9f, 0f, 1.012f, -0f));
        PartDefinition rightClaw = rightArm.addOrReplaceChild("right_claw", CubeListBuilder.create()
                .texOffs(109, 0).addBox(-2.9f, -2.8f, -7f, 5.8f, 5.6f, 8f)
                .texOffs(0, 37).addBox(-3.2f, -3.4f, -6f, 6.4f, 1.2f, 6f)
                .texOffs(46, 24).addBox(0.8f, -1.8f, -14.2f, 2.2f, 3.8f, 7.6f)
                .texOffs(50, 46).addBox(0.7f, -0.2f, -13f, 1f, 1.6f, 4f)
                .texOffs(189, 63).addBox(-2f, -0.6f, -7.2f, 4f, 1.4f, 0.4f),
                PartPose.offsetAndRotation(0f, 0f, -9f, 0f, -1.326f, -0f));
        PartDefinition rightFinger = rightClaw.addOrReplaceChild("right_finger", CubeListBuilder.create()
                .texOffs(221, 0).addBox(-1.1f, -1.8f, -7.8f, 2.2f, 3.8f, 8f)
                .texOffs(244, 37).addBox(0.3f, -0.2f, -6.4f, 1f, 1.6f, 4.4f),
                PartPose.offsetAndRotation(-1.9f, 0f, -6.6f, 0f, -0f, -0f));
        PartDefinition leftLeg0 = body.addOrReplaceChild("left_leg0", CubeListBuilder.create()
                .texOffs(100, 53).addBox(-0.2f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(5.2f, 1f, 6.5f, 0f, -0.524f, -0.489f));
        PartDefinition leftShin0 = leftLeg0.addOrReplaceChild("left_shin0", CubeListBuilder.create()
                .texOffs(57, 58).addBox(-0.2f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(125, 63).addBox(6.4f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(9f, 0f, 0f, 0f, -0f, 1.606f));
        PartDefinition leftLeg1 = body.addOrReplaceChild("left_leg1", CubeListBuilder.create()
                .texOffs(125, 53).addBox(-0.2f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(5.2f, 1f, 2.8f, 0f, -0.175f, -0.489f));
        PartDefinition leftShin1 = leftLeg1.addOrReplaceChild("left_shin1", CubeListBuilder.create()
                .texOffs(76, 58).addBox(-0.2f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(141, 63).addBox(6.4f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(9f, 0f, 0f, 0f, -0f, 1.606f));
        PartDefinition leftLeg2 = body.addOrReplaceChild("left_leg2", CubeListBuilder.create()
                .texOffs(150, 53).addBox(-0.2f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(5.2f, 1f, -0.9f, 0f, 0.175f, -0.489f));
        PartDefinition leftShin2 = leftLeg2.addOrReplaceChild("left_shin2", CubeListBuilder.create()
                .texOffs(95, 58).addBox(-0.2f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(157, 63).addBox(6.4f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(9f, 0f, 0f, 0f, -0f, 1.606f));
        PartDefinition leftLeg3 = body.addOrReplaceChild("left_leg3", CubeListBuilder.create()
                .texOffs(175, 53).addBox(-0.2f, -1f, -1f, 9.6f, 2f, 2f),
                PartPose.offsetAndRotation(5.2f, 1f, -4.6f, 0f, 0.524f, -0.489f));
        PartDefinition leftShin3 = leftLeg3.addOrReplaceChild("left_shin3", CubeListBuilder.create()
                .texOffs(114, 58).addBox(-0.2f, -0.8f, -0.8f, 7f, 1.6f, 1.6f)
                .texOffs(173, 63).addBox(6.4f, -0.5f, -0.5f, 6.4f, 1f, 1f),
                PartPose.offsetAndRotation(9f, 0f, 0f, 0f, -0f, 1.606f));
        PartDefinition leftArm = body.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(194, 0).addBox(-1.5f, -1.6f, -9.2f, 3f, 3f, 9.6f)
                .texOffs(67, 37).addBox(-1.8f, -1.8f, -10f, 3.6f, 3.4f, 3.4f),
                PartPose.offsetAndRotation(4.6f, 1.6f, -9f, 0f, -1.012f, -0f));
        PartDefinition leftClaw = leftArm.addOrReplaceChild("left_claw", CubeListBuilder.create()
                .texOffs(138, 0).addBox(-2.9f, -2.8f, -7f, 5.8f, 5.6f, 8f)
                .texOffs(26, 37).addBox(-3.2f, -3.4f, -6f, 6.4f, 1.2f, 6f)
                .texOffs(67, 24).addBox(-3f, -1.8f, -14.2f, 2.2f, 3.8f, 7.6f)
                .texOffs(61, 46).addBox(-1.7f, -0.2f, -13f, 1f, 1.6f, 4f)
                .texOffs(199, 63).addBox(-2f, -0.6f, -7.2f, 4f, 1.4f, 0.4f),
                PartPose.offsetAndRotation(0f, 0f, -9f, 0f, 1.326f, -0f));
        PartDefinition leftFinger = leftClaw.addOrReplaceChild("left_finger", CubeListBuilder.create()
                .texOffs(0, 24).addBox(-1.1f, -1.8f, -7.8f, 2.2f, 3.8f, 8f)
                .texOffs(0, 46).addBox(-1.3f, -0.2f, -6.4f, 1f, 1.6f, 4.4f),
                PartPose.offsetAndRotation(1.9f, 0f, -6.6f, 0f, -0f, -0f));
        return LayerDefinition.create(mesh, 256, 128);
    }
}
