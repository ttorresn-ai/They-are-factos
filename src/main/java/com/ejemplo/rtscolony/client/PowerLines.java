package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.Network;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Cables colgantes entre los postes energizados. */
final class PowerLines {
    private static final int SEGMENTS = 12;

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS
                || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        PoseStack pose = event.getPoseStack();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer lines = buffers.getBuffer(RenderType.lines());
        for (Network.Wire wire : Network.power.wires()) {
            Vec3 a = Vec3.atCenterOf(wire.from()).subtract(cam);
            Vec3 b = Vec3.atCenterOf(wire.to()).subtract(cam);
            double sag = Math.min(3.0, a.distanceTo(b) * 0.05);
            Vec3 last = a;
            for (int i = 1; i <= SEGMENTS; i++) {
                double t = (double) i / SEGMENTS;
                Vec3 next = a.lerp(b, t).add(0, -4 * sag * t * (1 - t), 0);
                Vec3 n = next.subtract(last).normalize();
                for (Vec3 v : new Vec3[] {last, next}) {
                    lines.addVertex(pose.last(), (float) v.x, (float) v.y, (float) v.z)
                            .setColor(20, 20, 20, 255)
                            .setNormal(pose.last(), (float) n.x, (float) n.y, (float) n.z);
                }
                last = next;
            }
        }
        buffers.endBatch(RenderType.lines());
    }
}
