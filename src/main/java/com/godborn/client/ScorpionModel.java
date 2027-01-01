package com.godborn.client;

import com.godborn.Scorpion;
import com.godborn.Scorpion.Move;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.renderer.entity.state.ArmedEntityRenderState;
import net.minecraft.util.Mth;

/** Eight legs, two claws and a long tail in segments. Each move has a pose, and they blend into one another. */
public class ScorpionModel extends EntityModel<ScorpionModel.State> {
    public static class State extends ArmedEntityRenderState {
        public final float[] poses = new float[Move.values().length];
    }

    /** How a pose bends one part, in degrees. */
    private record Bend(String part, float x, float y) {}

    private static Bend b(String part, float x, float y) { return new Bend(part, x, y); }

    private static final Map<Move, Bend[]> POSES = new EnumMap<>(Map.of(
            Move.RAISE, new Bend[]{b("body", -10, 0), b("tail0", -9, 0), b("tail1", -9, 0), b("tail2", -9, 0), b("tail3", -9, 0), b("tail4", -9, 0), b("tail5", -9, 0), b("stinger", -14, 0),
                    b("left_arm", 0, 14), b("right_arm", 0, -14), b("left_finger", 0, -28), b("right_finger", 0, 28)},
            Move.STING, new Bend[]{b("body", 12, 0), b("tail0", 68, 0), b("tail1", -4, 0), b("tail2", -4, 0), b("tail3", -4, 0),
                    b("left_arm", 0, -12), b("right_arm", 0, 12)},
            Move.BURST, new Bend[]{b("body", -28, 0), b("tail0", -14, 0), b("tail1", -12, 0), b("tail2", -10, 0), b("left_arm", -12, 18), b("right_arm", -12, -18), b("left_finger", 0, -34), b("right_finger", 0, 34)},
            Move.SCREECH, new Bend[]{b("body", -16, 0), b("head", -14, 0), b("left_arm", -20, 24), b("right_arm", -20, -24), b("left_finger", 0, -36), b("right_finger", 0, 36), b("left_fang", 0, -24), b("right_fang", 0, 24)}
    ));

    private final Map<String, ModelPart> parts = new HashMap<>();
    private final ModelPart body;
    private final ModelPart[][] legs = new ModelPart[2][4], shins = new ModelPart[2][4];
    private final ModelPart[] tail = new ModelPart[7];

    public ScorpionModel(ModelPart root) {
        super(root);
        body = find(root, "body");
        ModelPart head = find(body, "head");
        ModelPart at = body;
        for (int i = 0; i < 6; i++) at = tail[i] = find(at, "tail" + i);
        tail[6] = find(at, "stinger");
        for (int s = 0; s < 2; s++) {
            String side = s == 0 ? "right" : "left";
            find(head, side + "_fang");
            find(find(find(body, side + "_arm"), side + "_claw"), side + "_finger");
            for (int i = 0; i < 4; i++) {
                legs[s][i] = body.getChild(side + "_leg" + i);
                shins[s][i] = legs[s][i].getChild(side + "_shin" + i);
            }
        }
    }

    private ModelPart find(ModelPart parent, String name) {
        ModelPart p = parent.getChild(name);
        parts.put(name, p);
        return p;
    }

    public static LayerDefinition createLayer() { return ScorpionShape.create(); }

    private static void turn(ModelPart p, float x, float y) {
        p.xRot += x;
        p.yRot += y;
    }

    @Override
    public void setupAnim(State s) {
        super.setupAnim(s);
        float age = s.ageInTicks, speed = Math.min(1, s.walkAnimationSpeed * 1.4f), step = s.walkAnimationPos * 1.1f;
        float under = s.poses[Move.UNDER.ordinal()], sting = s.poses[Move.STING.ordinal()], screech = s.poses[Move.SCREECH.ordinal()];

        // the tail sways and the claws open and close a little
        for (int i = 0; i < tail.length; i++) {
            tail[i].yRot += Mth.sin(age * 0.07f - i * 0.5f) * 0.05f * (1 - sting);
            tail[i].xRot += Mth.sin(age * 0.09f - i * 0.4f) * 0.025f * (1 - sting);
        }
        float snap = Math.max(0, Mth.sin(age * 0.13f) - 0.6f);
        turn(parts.get("left_finger"), 0, -snap * 0.5f);
        turn(parts.get("right_finger"), 0, Math.max(0, Mth.sin(age * 0.11f + 2) - 0.6f) * 0.5f);
        turn(parts.get("left_fang"), Mth.sin(age * 0.3f) * 0.08f, 0);
        turn(parts.get("right_fang"), -Mth.sin(age * 0.3f) * 0.08f, 0);
        turn(parts.get("head"), 0, Math.clamp(s.yRot, -25, 25) * Mth.DEG_TO_RAD * 0.6f);

        // legs step in two groups of four
        for (int side = 0; side < 2; side++) for (int i = 0; i < 4; i++) {
            float phase = step + ((i + side) % 2 == 0 ? 0 : Mth.PI) + i * 0.35f, out = side == 0 ? 1 : -1;
            legs[side][i].yRot += Mth.cos(phase) * 0.38f * speed;
            legs[side][i].zRot += Math.max(0, Mth.sin(phase)) * 0.35f * speed * out;
            legs[side][i].zRot += under * 0.5f * out;
            shins[side][i].zRot += Mth.sin(age * 0.06f + i) * 0.02f;
        }
        body.y += Mth.sin(age * 0.08f) * 0.25f + Math.abs(Mth.sin(step)) * 0.4f * speed;

        // pinching with both claws
        float hit = s.swingAnimation;
        if (hit > 0) {
            float k = Mth.sin(hit * Mth.PI);
            turn(parts.get("left_arm"), 0, 0.5f * k);
            turn(parts.get("right_arm"), 0, -0.5f * k);
            turn(parts.get("left_finger"), 0, -0.7f * k);
            turn(parts.get("right_finger"), 0, 0.7f * k);
            body.z -= 3 * k;
        }

        for (Map.Entry<Move, Bend[]> e : POSES.entrySet()) {
            float w = s.poses[e.getKey().ordinal()];
            if (w <= 0) continue;
            w = w * w * (3 - 2 * w);
            for (Bend b : e.getValue()) turn(parts.get(b.part), b.x * Mth.DEG_TO_RAD * w, b.y * Mth.DEG_TO_RAD * w);
        }
        body.z -= 4 * sting;
        tail[0].z -= 8 * sting;                 // reaches right over its own head
        body.y -= 3 * s.poses[Move.BURST.ordinal()];
        turn(parts.get("head"), 0, Mth.sin(age * 1.6f) * 0.1f * screech);
        // going under the sand, shaking on the way
        body.y += 46 * under * under;
        body.yRot += Mth.sin(age * 1.5f) * 0.06f * under;
        body.xRot += 0.5f * under * (1 - under) * 2;
    }
}
