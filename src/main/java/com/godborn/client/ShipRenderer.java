package com.godborn.client;

import com.godborn.Godborn;
import com.godborn.Ship;
import com.godborn.ShipKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import java.io.DataInputStream;
import java.io.BufferedInputStream;
import java.io.IOException;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.world.phys.AABB;
import org.joml.Quaternionf;

/** Draws a ship from its model file. The oars swing while it moves, and the glowing parts ignore the dark. */
public class ShipRenderer extends EntityRenderer<Ship, ShipRenderer.State> {
    private static final Identifier TEXTURE = Godborn.id("textures/entity/ships.png");
    private static final int FULL_BRIGHT = 15728880;

    public static class State extends EntityRenderState {
        ShipKind kind;
        float yaw, row, pace, hurt;
        int hurtDir;
    }

    /** One group of faces. Group 0 is the ship itself, and each of the others is an oar that turns around its own point. */
    private record Part(float x, float y, float z, int side, int count, float[] data, int[] color, boolean[] glow) {}
    private static final Map<ShipKind, Part[]> MODELS = new EnumMap<>(ShipKind.class);

    public ShipRenderer(EntityRendererProvider.Context context, ShipKind kind) {
        super(context);
        shadowRadius = 0;
        MODELS.remove(kind);      // read it again, in case a resource pack changed it
    }

    private static Part[] model(ShipKind kind) { return MODELS.computeIfAbsent(kind, ShipRenderer::load); }

    private static Part[] load(ShipKind kind) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(Minecraft.getInstance().getResourceManager().open(Godborn.id("ships/" + kind.id() + ".bin"))))) {
            Part[] parts = new Part[in.readInt()];
            in.readInt();
            for (int i = 0; i < parts.length; i++) {
                float x = in.readFloat(), y = in.readFloat(), z = in.readFloat();
                int side = (int) in.readFloat(), n = in.readInt();
                parts[i] = new Part(x, y, z, side, n, new float[n * 23], new int[n], new boolean[n]);
            }
            for (Part p : parts) for (int q = 0; q < p.count; q++) {
                p.glow[q] = in.readUnsignedByte() != 0;
                p.color[q] = 0xFF000000 | in.readUnsignedByte() << 16 | in.readUnsignedByte() << 8 | in.readUnsignedByte();
                int at = q * 23;
                for (int k = 0; k < 3; k++) p.data[at++] = in.readByte() / 127f;
                for (int v = 0; v < 4; v++) {
                    for (int k = 0; k < 3; k++) p.data[at++] = in.readShort() / 512f;
                    p.data[at++] = in.readShort() / 25600f;
                    p.data[at++] = in.readShort() / 6400f;
                }
            }
            return parts;
        } catch (IOException e) {
            throw new java.io.UncheckedIOException("Couldn't read the model of " + kind, e);
        }
    }

    private static void turn(PoseStack pose, Quaternionf by) { pose.mulPose(new org.joml.Matrix4f().rotation(by)); }

    @Override public State createRenderState() { return new State(); }

    @Override
    protected AABB getBoundingBoxForCulling(Ship ship, float partial) { return ship.getBoundingBox().inflate(ship.kind.length + 2, 12, ship.kind.length + 2); }

    @Override
    public void extractRenderState(Ship ship, State state, float partial) {
        super.extractRenderState(ship, state, partial);
        state.kind = ship.kind;
        state.yaw = ship.getYRot(partial);
        state.row = ship.rowBefore + (ship.row - ship.rowBefore) * partial;
        state.pace = Math.min(1, ship.speed * 8);
        state.hurt = Math.max(0, ship.getHurtTime() - partial);
        state.hurtDir = ship.getHurtDir();
    }

    @Override
    public void submit(State state, PoseStack pose, SubmitNodeCollector out, CameraRenderState camera) {
        pose.pushPose();
        pose.translate(0, ShipKind.DRAFT + Math.sin(state.ageInTicks * 0.06) * 0.03, 0);
        turn(pose, Axis.YP.rotationDegrees(-90 - state.yaw));
        if (state.hurt > 0) turn(pose, Axis.XP.rotationDegrees((float) Math.sin(state.hurt) * state.hurt * 0.25f * state.hurtDir));
        Part[] parts = model(state.kind);
        int light = state.lightCoords;
        for (Part p : parts) {
            if (p.count == 0) continue;
            pose.pushPose();
            if (p.side != 0) {
                float swing = (float) Math.sin(state.row * 2.2f) * state.pace, raise = (float) Math.cos(state.row * 2.2f) * state.pace;
                pose.translate(p.x, p.y, p.z);
                turn(pose, new Quaternionf().rotateY(p.side * swing * 0.42f).rotateX(p.side * -(raise * 0.16f)));
                pose.translate(-p.x, -p.y, -p.z);
            }
            out.submitCustomGeometry(pose, RenderTypes.entityCutoutCull(TEXTURE), (at, to) -> {
                float[] d = p.data;
                for (int q = 0; q < p.count; q++) {
                    int i = q * 23;
                    float nx = d[i++], ny = d[i++], nz = d[i++];
                    if (p.glow[q]) { nx = 0; ny = 1; nz = 0; }
                    int l = p.glow[q] ? FULL_BRIGHT : light;
                    for (int v = 0; v < 4; v++, i += 5)
                        to.addVertex(at, d[i], d[i + 1], d[i + 2]).setColor(p.color[q]).setUv(d[i + 3], d[i + 4]).setOverlay(OverlayTexture.NO_OVERLAY).setLight(l).setNormal(at, nx, ny, nz);
                }
            });
            pose.popPose();
        }
        pose.popPose();
        super.submit(state, pose, out, camera);
    }
}
