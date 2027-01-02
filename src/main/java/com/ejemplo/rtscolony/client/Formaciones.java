package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.Ordenes;
import com.ejemplo.rtscolony.TroopNet;
import com.ejemplo.rtscolony.UnitKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;

/** Recuadros de posición en el suelo: vista previa al arrastrar y puestos de la última orden. */
final class Formaciones {
    private record Slot(UUID id, double x, double y, double z, double fx, double fz, int color, long time) {}

    private static final Map<UUID, Slot> ORDERED = new HashMap<>();
    private static List<Slot> preview = List.of();

    private Formaciones() {}

    private static List<TroopNet.Unit> chosen(Set<UUID> ids) {
        return TroopNet.units.stream().filter(u -> ids.contains(u.id())).toList();
    }

    /** {x, z} medio de las tropas elegidas, o null. */
    static double[] center(Set<UUID> ids) {
        var units = chosen(ids);
        if (units.isEmpty()) return null;
        double x = 0, z = 0;
        for (var u : units) {
            x += u.x();
            z += u.z();
        }
        return new double[] {x / units.size(), z / units.size()};
    }

    private static List<Slot> slots(Set<UUID> ids, double tx, double tz, double fx, double fz, int formation,
            int frente, int[] colors) {
        var units = chosen(ids);
        var level = Minecraft.getInstance().level;
        int n = units.size();
        if (n == 0 || level == null) return List.of();
        int[] roles = new int[n];
        double[] ranges = new double[n], xs = new double[n], zs = new double[n];
        boolean[] rear = new boolean[n];
        for (int i = 0; i < n; i++) {
            var u = units.get(i);
            var kind = UnitKind.values()[u.kind()];
            roles[i] = kind.role();
            ranges[i] = kind.range;
            rear[i] = u.rearguard();
            xs[i] = u.x();
            zs[i] = u.z();
        }
        double[][] spots = Ordenes.destinos(formation, roles, ranges, rear, xs, zs, tx, tz, fx, fz, frente);
        double len = Math.max(0.01, Math.hypot(fx, fz));
        List<Slot> out = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            double x = spots[i][0], z = spots[i][1];
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            double y = level.hasChunk(bx >> 4, bz >> 4)
                    ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz) : units.get(i).y();
            out.add(new Slot(units.get(i).id(), x, y, z, fx / len, fz / len, colors[roles[i]],
                    System.currentTimeMillis()));
        }
        return out;
    }

    static void preview(Set<UUID> ids, double tx, double tz, double fx, double fz, int formation, int frente,
            int[] colors) {
        preview = slots(ids, tx, tz, fx, fz, formation, frente, colors);
    }

    static void clearPreview() {
        preview = List.of();
    }

    static void ordered(Set<UUID> ids, double tx, double tz, double fx, double fz, int formation, int frente,
            int[] colors) {
        for (Slot s : slots(ids, tx, tz, fx, fz, formation, frente, colors)) ORDERED.put(s.id(), s);
    }

    static void forget(Set<UUID> ids) {
        ids.forEach(ORDERED::remove);
    }

    /** El PoseStack ya viene trasladado a coordenadas del mundo. */
    static void render(PoseStack pose, VertexConsumer lines, Set<UUID> selected) {
        for (Slot s : preview) draw(pose, lines, s, 1.0F);
        long now = System.currentTimeMillis();
        for (var u : TroopNet.units) {
            Slot s = ORDERED.get(u.id());
            if (s == null) continue;
            boolean arrived = Math.hypot(u.x() - s.x(), u.z() - s.z()) < 1.0;
            // Recién ordenado se ve siempre; después, solo el de las unidades elegidas.
            if (now - s.time() < 3000 || selected.contains(u.id())) draw(pose, lines, s, arrived ? 0.35F : 0.9F);
        }
        // Sin noticias en 2 minutos, se descarta.
        ORDERED.values().removeIf(s -> now - s.time() > 120_000);
    }

    private static void draw(PoseStack pose, VertexConsumer lines, Slot s, float alpha) {
        float r = (s.color() >> 16 & 255) / 255F, g = (s.color() >> 8 & 255) / 255F, b = (s.color() & 255) / 255F;
        double y = s.y() + 0.06;
        for (double half : new double[] {0.7, 0.62}) {
            LevelRenderer.renderLineBox(pose, lines,
                    new AABB(s.x() - half, y, s.z() - half, s.x() + half, y, s.z() + half), r, g, b, alpha);
        }
        // Marca del frente: hacia dónde mirará la unidad.
        double x = s.x() + s.fx() * 0.9, z = s.z() + s.fz() * 0.9;
        LevelRenderer.renderLineBox(pose, lines, new AABB(x - 0.12, y, z - 0.12, x + 0.12, y, z + 0.12),
                r, g, b, alpha);
    }
}
