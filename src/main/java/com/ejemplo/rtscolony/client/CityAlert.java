package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.AvisosCombate;
import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.InfestedTargetEntity;
import com.ejemplo.rtscolony.Network;
import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.RuinTargetEntity;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Avisa cuando hay enemigos junto a un edificio o lo están golpeando, antes de que se infecte. */
final class CityAlert {
    private static final int HOLD = 160; // ticks que dura el aviso tras el último golpe

    static final class Alert {
        Network.Info info;
        boolean hit, infected;
        long until;

        int rank() { // primero lo atacado, con menos defensa
            return infected ? 1 : hit ? 0 : 2;
        }

        int percent() {
            return info.maxDefense() == 0 ? 100 * info.health() / Math.max(1, info.maxHealth())
                    : 100 * info.defense() / info.maxDefense();
        }

        Vec3 center() {
            int size = info.buildingType().size * BuildingType.CELL;
            var o = Network.latest.origin();
            return new Vec3(o.getX() + info.cx() * BuildingType.CELL + size / 2.0, o.getY() + 1,
                    o.getZ() + info.cz() * BuildingType.CELL + size / 2.0);
        }
    }

    private static final Map<Long, Network.Info> known = new HashMap<>();
    private static final Map<Long, Alert> alerts = new HashMap<>();
    private static long ticks, lastSiren = -1000;

    private CityAlert() {}

    static void reset() {
        known.clear();
        alerts.clear();
        lastSiren = -1000;
    }

    static List<Alert> list() {
        List<Alert> out = new ArrayList<>(alerts.values());
        out.sort(Comparator.<Alert>comparingInt(Alert::rank).thenComparingInt(Alert::percent));
        return out;
    }

    /** El edificio que más urge; null si todo está tranquilo. */
    static Vec3 target() {
        return alerts.isEmpty() ? null : list().get(0).center();
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (level == null || mc.isPaused() || level.dimension() != Level.OVERWORLD || !Network.latest.founded()) return;
        ticks++;
        if (ticks % 10 == 0) watch(level);
        alerts.values().removeIf(a -> a.until < ticks);
        if (ticks - lastSiren >= 100 && alerts.values().stream().anyMatch(a -> a.hit)) {
            lastSiren = ticks;
            ui("alerta.sirena", 0.7F);
        }
    }

    private static void watch(ClientLevel level) {
        Map<Long, Network.Info> now = new HashMap<>();
        for (Network.Info info : Network.buildings) {
            if (info.buildingType() == BuildingType.RUNWAY) continue;
            long key = ((long) info.cx() << 32) ^ (info.cz() & 0xffffffffL);
            now.put(key, info);
            Network.Info old = known.get(key);
            if (old != null && old.type() == info.type()) {
                boolean fell = info.infected() && !old.infected();
                if (fell || info.defense() < old.defense() || info.health() < old.health()) {
                    Alert a = alerts.computeIfAbsent(key, k -> new Alert());
                    a.info = info;
                    a.hit = true;
                    a.infected = info.infected();
                    a.until = ticks + HOLD;
                }
            }
            Alert a = alerts.get(key);
            if (a != null) a.info = info;
            if (ticks % 20 == 0 && !info.infected() && info.health() > 0 && enemiesNear(level, info)) {
                if (a == null) {
                    a = new Alert();
                    a.info = info;
                    alerts.put(key, a);
                    ui("alerta.sirena", 0.25F); // aviso temprano, más suave
                }
                a.until = Math.max(a.until, ticks + 60);
            }
        }
        known.clear();
        known.putAll(now);
        alerts.keySet().retainAll(now.keySet());
    }

    private static boolean enemiesNear(ClientLevel level, Network.Info info) {
        var o = Network.latest.origin();
        int size = info.buildingType().size * BuildingType.CELL;
        double x = o.getX() + info.cx() * BuildingType.CELL, z = o.getZ() + info.cz() * BuildingType.CELL;
        AABB box = new AABB(x, o.getY() - 4, z, x + size, o.getY() + 20, z + size).inflate(10, 0, 10);
        return !level.getEntitiesOfClass(Mob.class, box, m -> m instanceof Enemy && m.isAlive()
                && !(m instanceof RuinTargetEntity) && !(m instanceof InfestedTargetEntity)).isEmpty();
    }

    private static void ui(String name, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, name)), 1.0F, volume));
    }

    /** Alto que ocupan los avisos en la vista RTS. */
    static int height() {
        return AvisosCombate.alturaAvisos(alerts.size());
    }

    static void draw(GuiGraphics g, boolean rts, boolean showHint) {
        if (alerts.isEmpty()) return;
        Minecraft mc = Minecraft.getInstance();
        Vec3 cam = mc.gameRenderer.getMainCamera().getPosition();
        float yaw = mc.gameRenderer.getMainCamera().getYRot();
        String[] arrows = {"↑", "↗", "→", "↘", "↓", "↙", "←", "↖"};
        List<Alert> shown = list();
        float scale = rts ? 1.0F : 0.75F; // fuera del RTS va más pequeño
        int y = rts ? RtsScreen.hudBottom + 2 : 8;
        g.pose().pushPose();
        g.pose().scale(scale, scale, 1.0F);
        for (int i = 0; i < Math.min(3, shown.size()); i++) {
            Alert a = shown.get(i);
            Vec3 d = a.center().subtract(cam);
            double bearing = Math.toDegrees(Math.atan2(-d.x, d.z)) - yaw;
            String where = arrows[Math.floorMod((int) Math.round(bearing / 45), 8)] + " "
                    + Math.round(Math.sqrt(d.x * d.x + d.z * d.z)) + " m";
            String name = a.info.buildingType().label;
            AvisosCombate.Nivel nivel = a.infected ? AvisosCombate.Nivel.INFECTADO
                    : a.hit ? AvisosCombate.Nivel.ATACADO : AvisosCombate.Nivel.CERCA;
            String text = AvisosCombate.textoAlerta(nivel, name, a.percent(), where);
            int color = AvisosCombate.colorAlerta(nivel, ticks / 6 % 2 == 0);
            int w = mc.font.width(text) + 10;
            Steam.frame(g, 3, y, 7 + w, y + 13, Steam.BRASS_LIGHT, Steam.BRASS_DARK, color);
            g.drawString(mc.font, text, 9, y + 2, 0xFFFFFFFF);
            y += 13;
        }
        if (rts && showHint) g.drawString(mc.font, "[Espacio] ir al ataque", 6, y + 1, 0xFFFFDD77);
        g.pose().popPose();
    }

    /** Columna de luz sobre cada edificio en peligro, visible desde lejos. */
    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || alerts.isEmpty()
                || mc.level == null || mc.level.dimension() != Level.OVERWORLD) return;
        PoseStack.Pose pose = event.getPoseStack().last();
        Vec3 cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();
        VertexConsumer out = buffers.getBuffer(RenderType.lightning());
        for (Alert a : alerts.values()) {
            Vec3 c = a.center().subtract(cam);
            int red = 255, green = a.hit ? 40 : 170;
            int alpha = 50 + (int) (40 * Math.sin(ticks * 0.4));
            double half = 0.6;
            double[][] ring = {{-half, -half}, {half, -half}, {half, half}, {-half, half}};
            for (int i = 0; i < 4; i++) {
                double[] p = ring[i], q = ring[(i + 1) % 4];
                double[][] quad = {{p[0], 0, p[1]}, {q[0], 0, q[1]}, {q[0], 40, q[1]}, {p[0], 40, p[1]}};
                for (int k = 0; k < 8; k++) { // las dos caras
                    double[] v = quad[k < 4 ? k : 7 - k];
                    out.addVertex(pose, (float) (c.x + v[0]), (float) (c.y + v[1]), (float) (c.z + v[2]))
                            .setColor(red, green, 30, alpha);
                }
            }
        }
        buffers.endBatch(RenderType.lightning());
    }
}
