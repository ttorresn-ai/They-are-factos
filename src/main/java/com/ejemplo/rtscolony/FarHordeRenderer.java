package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraField;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Dibuja los puntos como imágenes planas que miran a la cámara. No son entidades ni modelos 3D. */
@EventBusSubscriber(modid = "rtscolony", value = Dist.CLIENT)
public final class FarHordeRenderer {
    private FarHordeRenderer() {}

    private static final ResourceLocation[] SKINS = {skin("zombie"), skin("husk"), skin("drowned")};
    /** Piezas de frente: x, y, ancho, alto, u, v (píxeles) y si va en espejo. */
    private static final int[][] PARTS = {
        {-4, 24, 8, 8, 8, 8, 0}, {-4, 12, 8, 12, 20, 20, 0},
        {-8, 12, 4, 12, 44, 20, 0}, {4, 12, 4, 12, 44, 20, 1},
        {-4, 0, 4, 12, 4, 20, 0}, {0, 0, 4, 12, 4, 20, 1}};
    private static Level world;
    private static int[] data = new int[0];
    private static Map<Integer, float[]> previous = new HashMap<>(), current = new HashMap<>();
    private static int age;

    @SubscribeEvent
    static void tick(ClientTickEvent.Post event) {
        Level level = Minecraft.getInstance().level;
        if (level != world) {
            world = level;
            previous.clear();
            current.clear();
            FronteraDots.far = new int[0];
        }
        if (Minecraft.getInstance().isPaused()) return;
        age++;
        if (data == FronteraDots.far) return;
        data = FronteraDots.far; // llegó una foto nueva: se desliza desde la anterior
        previous = current;
        current = new HashMap<>();
        for (int i = 0; i + 3 < data.length; i += 4) {
            float x = data[i + 1] / 16F, z = data[i + 2] / 16F;
            current.put(data[i], new float[] {x, z, data[i + 3]});
        }
        age = 0;
    }

    private static ResourceLocation skin(String name) {
        return ResourceLocation.withDefaultNamespace("textures/entity/zombie/" + name + ".png");
    }

    private static int skinOf(int typeId) {
        var type = BuiltInRegistries.ENTITY_TYPE.byId(typeId);
        return type == EntityType.HUSK ? 1 : type == EntityType.DROWNED ? 2 : 0;
    }

    @SubscribeEvent
    static void render(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || current.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        float blend = Math.min(1, (age + partial) / 20F);
        Vec3 camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        PoseStack.Pose pose = event.getPoseStack().last();
        float px = 1.95F / 32, y = (float) (FronteraField.GROUND - camera.y);
        for (int skin = 0; skin < SKINS.length; skin++) { // un lote por textura
            RenderType type = RenderType.entityCutoutNoCull(SKINS[skin]);
            VertexConsumer out = null;
            for (var entry : current.entrySet()) {
                float[] now = entry.getValue(), old = previous.getOrDefault(entry.getKey(), now);
                if (skinOf((int) now[2]) != skin) continue;
                double x = old[0] + (now[0] - old[0]) * blend, z = old[1] + (now[1] - old[1]) * blend;
                double g = FronteraField.GROUND;
                if (!event.getFrustum().isVisible(new AABB(x - 1, g, z - 1, x + 1, g + 3, z + 1))) continue;
                float cx = (float) (x - camera.x), cz = (float) (z - camera.z);
                float len = Math.max(0.001F, (float) Math.hypot(cx, cz));
                float rx = -cz / len, rz = cx / len; // derecha de la cámara
                int light = LevelRenderer.getLightColor(mc.level, BlockPos.containing(x, g + 1, z));
                if (out == null) out = buffers.getBuffer(type);
                for (int[] q : PARTS) {
                    float a = q[0] * px, b = (q[0] + q[2]) * px;
                    float low = y + q[1] * px, high = y + (q[1] + q[3]) * px;
                    float u0 = (q[4] + q[6] * q[2]) / 64F, u1 = (q[4] + (1 - q[6]) * q[2]) / 64F;
                    float v0 = q[5] / 64F, v1 = (q[5] + q[3]) / 64F;
                    vertex(out, pose, cx + rx * a, low, cz + rz * a, u0, v1, light);
                    vertex(out, pose, cx + rx * b, low, cz + rz * b, u1, v1, light);
                    vertex(out, pose, cx + rx * b, high, cz + rz * b, u1, v0, light);
                    vertex(out, pose, cx + rx * a, high, cz + rz * a, u0, v0, light);
                }
            }
            if (out != null) buffers.endBatch(type);
        }
    }

    private static void vertex(VertexConsumer out, PoseStack.Pose pose, float x, float y, float z,
            float u, float v, int light) {
        out.addVertex(pose.pose(), x, y, z).setColor(-1).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(light).setNormal(pose, 0, 1, 0);
    }
}
