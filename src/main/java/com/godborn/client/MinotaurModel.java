package com.godborn.client;

import com.godborn.Minotaur;
import com.godborn.Minotaur.Move;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.util.Mth;

/** A bull-headed giant with a double axe. Each of his moves has its own pose, and he blends smoothly from one to the next. */
public class MinotaurModel extends EntityModel<MinotaurModel.State> {
    public static class State extends ArmedEntityRenderState {
        /** How far he is into each pose, from 0 to 1. */
        public final float[] poses = new float[Move.values().length];
        public Move move = Move.NONE;
        public float moveTime;
        public boolean enraged;
    }

    /** How a pose bends one part, in degrees. */
    private record Bend(String part, float x, float y, float z) {}

    private record Pose(float crouch, Bend... bends) {}

    private static Bend b(String part, float x, float y, float z) { return new Bend(part, x, y, z); }

    private static final Map<Move, Pose> POSES = new EnumMap<>(Map.of(
            Move.PAW, new Pose(1, b("torso", 30, 0, 0), b("head", -4, 0, 0), b("right_arm", 20, 0, 25), b("left_arm", 25, 0, -20)),
            Move.CHARGE, new Pose(2, b("torso", 52, 0, 0), b("head", -22, 0, 0), b("right_arm", 50, 0, 20), b("left_arm", 55, 0, -15), b("right_shin", 25, 0, 0), b("left_shin", 25, 0, 0)),
            Move.STUN, new Pose(5.5f, b("torso", 28, 0, 6), b("head", 25, 0, 14), b("jaw", 20, 0, 0), b("right_arm", 5, 0, 20), b("left_arm", -20, 0, -8),
                    b("right_leg", -80, 0, 0), b("right_shin", 80, 0, 0), b("left_leg", 8, 0, 0), b("left_shin", 75, 0, 0)),
            Move.LIFT, new Pose(0, b("torso", -18, 0, 0), b("right_arm", -135, -15, 0), b("right_forearm", -10, 0, 0), b("axe", 95, 0, -12), b("left_arm", -150, 25, 0), b("left_forearm", -20, 0, 0)),
            Move.SLAM, new Pose(2, b("torso", 42, 0, 0), b("head", -20, 0, 0), b("right_arm", -55, -10, 0), b("right_forearm", 10, 0, 0), b("axe", 120, 0, -12), b("left_arm", -60, 25, 0),
                    b("left_forearm", -10, 0, 0), b("right_leg", -30, 0, 0), b("right_shin", 40, 0, 0), b("left_leg", 20, 0, 0), b("left_shin", 25, 0, 0)),
            Move.WHIRL, new Pose(1, b("torso", 10, 0, 0), b("right_arm", -10, 0, 78), b("right_forearm", 20, 0, 0), b("axe", 128, 0, -12), b("left_arm", -20, 0, -65)),
            Move.ROAR, new Pose(0, b("torso", -20, 0, 0), b("head", -30, 0, 0), b("jaw", 32, 0, 0), b("right_arm", -10, 0, 55), b("axe", 60, 0, 40), b("left_arm", -20, 0, -50), b("left_forearm", -30, 0, 0))
    ));

    private final Map<String, ModelPart> parts = new HashMap<>();
    private final ModelPart hips, torso, head, kilt, tail, rightArm, leftArm, rightLeg, leftLeg, rightShin, leftShin;

    public MinotaurModel(ModelPart root) {
        super(root);
        hips = find(root, "hips");
        torso = find(hips, "torso");
        head = find(torso, "head");
        kilt = find(hips, "kilt");
        tail = find(hips, "tail");
        rightArm = find(torso, "right_arm");
        leftArm = find(torso, "left_arm");
        rightLeg = find(root, "right_leg");
        leftLeg = find(root, "left_leg");
        rightShin = find(rightLeg, "right_shin");
        leftShin = find(leftLeg, "left_shin");
        find(head, "jaw");
        find(head, "right_ear");
        find(head, "left_ear");
        find(tail, "tuft");
        find(find(rightArm, "right_forearm"), "axe");
        find(leftArm, "left_forearm");
    }

    private ModelPart find(ModelPart parent, String name) {
        ModelPart p = parent.getChild(name);
        parts.put(name, p);
        return p;
    }

    public static LayerDefinition createLayer() { return MinotaurShape.create(); }

    @Override
    public void setupAnim(State s) {
        super.setupAnim(s);
        float calm = 1;
        for (Move m : Move.values()) if (m != Move.NONE) calm -= s.poses[m.ordinal()];
        calm = Math.clamp(calm, 0, 1);
        float age = s.ageInTicks, speed = Math.min(1, s.walkAnimationSpeed), step = s.walkAnimationPos * 0.55f, charge = s.poses[Move.CHARGE.ordinal()], paw = s.poses[Move.PAW.ordinal()];

        // breathing, looking around, a swishing tail and twitchy ears
        float breath = Mth.sin(age * 0.08f);
        torso.xRot += breath * 0.02f;
        rightArm.zRot += 0.03f + breath * 0.02f;
        leftArm.zRot -= 0.03f + breath * 0.02f;
        float look = calm * 0.7f + 0.15f;
        head.yRot += s.yRot * Mth.DEG_TO_RAD * look;
        head.xRot += s.xRot * Mth.DEG_TO_RAD * look;
        tail.zRot += Mth.sin(age * 0.11f) * 0.35f;
        tail.xRot += Mth.sin(age * 0.07f) * 0.1f + speed * 0.4f + charge * 0.8f;
        parts.get("tuft").zRot += Mth.sin(age * 0.11f - 0.9f) * 0.4f;
        float twitch = Math.max(0, Mth.sin(age * 0.09f) - 0.85f) * 3;
        parts.get("right_ear").zRot += twitch;
        parts.get("left_ear").zRot -= Math.max(0, Mth.sin(age * 0.07f + 2) - 0.85f) * 3;

        // heavy steps
        float walk = speed * (1 - charge);
        float swing = Mth.cos(step) * 0.75f * walk;
        rightLeg.xRot += swing;
        leftLeg.xRot -= swing;
        rightShin.xRot += Math.max(0, Mth.sin(step)) * 0.9f * walk;
        leftShin.xRot += Math.max(0, -Mth.sin(step)) * 0.9f * walk;
        rightArm.xRot -= swing * 0.35f * calm;
        leftArm.xRot += swing * 0.6f * calm;
        torso.yRot += swing * 0.15f;
        torso.zRot += Mth.sin(step) * 0.05f * walk;
        float drop = Math.abs(Mth.sin(step)) * -0.8f * walk;

        // galloping into a charge
        float gallop = age * 1.15f;
        rightLeg.xRot += Mth.cos(gallop) * 0.95f * charge;
        leftLeg.xRot -= Mth.cos(gallop) * 0.95f * charge;
        torso.zRot += Mth.sin(gallop) * 0.06f * charge;
        drop -= Math.abs(Mth.sin(gallop)) * 1.2f * charge;

        // scraping the ground with one hoof before it
        float scrape = Mth.sin(s.moveTime * 0.55f);
        leftLeg.xRot += (-0.25f + scrape * 0.45f) * paw;
        leftShin.xRot += (0.6f + scrape * 0.3f) * paw;

        // an ordinary chop with the axe
        float hit = s.swingAnimation * calm;
        if (hit > 0) {
            float up = hit < 0.35f ? hit / 0.35f : Math.max(0, 1 - (hit - 0.35f) / 0.2f), down = hit < 0.35f ? 0 : Mth.sin((hit - 0.35f) / 0.65f * Mth.PI);
            rightArm.xRot += -2.2f * up - 0.7f * down;
            parts.get("axe").xRot += 1.5f * Math.max(up, down);
            torso.xRot += -0.2f * up + 0.4f * down;
            torso.yRot += 0.35f * up - 0.35f * down;
        }

        for (Map.Entry<Move, Pose> e : POSES.entrySet()) {
            float w = s.poses[e.getKey().ordinal()];
            if (w <= 0) continue;
            w = w * w * (3 - 2 * w);
            drop += e.getValue().crouch * w;
            for (Bend b : e.getValue().bends) {
                ModelPart p = parts.get(b.part);
                p.xRot += b.x * Mth.DEG_TO_RAD * w;
                p.yRot += b.y * Mth.DEG_TO_RAD * w;
                p.zRot += b.z * Mth.DEG_TO_RAD * w;
            }
        }
        float dizzy = s.poses[Move.STUN.ordinal()];
        torso.zRot += Mth.sin(age * 0.16f) * 0.12f * dizzy;
        head.zRot += Mth.sin(age * 0.16f + 0.8f) * 0.2f * dizzy;
        float shake = s.poses[Move.ROAR.ordinal()];
        head.yRot += Mth.sin(age * 1.7f) * 0.12f * shake;
        // Ends exactly where it began, after four full turns.
        if (s.move == Move.WHIRL) root.yRot -= Math.clamp(s.moveTime / Minotaur.WHIRL_TIME, 0, 1) * 4 * Mth.TWO_PI;

        hips.y += drop;
        rightLeg.y += drop;
        leftLeg.y += drop;
        kilt.xRot += Math.min(0, Math.min(rightLeg.xRot, leftLeg.xRot)) * 0.85f;
    }
}
