package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Network;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;

/** Piezas móviles dibujadas sobre la ciudad: aspas, grúas, banderas, gente, carretas, globo y aves. */
final class CityRender {
    private static VertexConsumer out;
    private static PoseStack.Pose pose;
    private static Vec3 cam;
    private static float light; // 0.2 de noche, 1 de día

    private CityRender() {}

    static void render(RenderLevelStageEvent event) {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS || !CityLife.enabled
                || level == null || level.dimension() != Level.OVERWORLD || !Network.latest.founded()
                || !CityView.watching()) return;
        CityView.frustum = event.getFrustum();
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        double time = CityLife.ticks + partial;
        cam = event.getCamera().getPosition();
        pose = event.getPoseStack().last();
        light = level.getSkyDarken(partial);
        boolean night = CityLife.night(level);
        MultiBufferSource.BufferSource buffers = mc.renderBuffers().bufferSource();

        out = buffers.getBuffer(RenderType.debugQuads());
        for (CityLife.Site site : CityLife.sites.values()) {
            if (!site.scanned && site.info.complete()) continue;
            if (site.center(4).distanceToSqr(cam) > CityLife.VIEW * CityLife.VIEW) continue;
            if (!CityView.sees(site)) continue;
            if (!site.info.complete()) crane(site, time);
            else if (site.working()) fixtures(level, site, time, night);
        }
        for (StreetLife.Agent a : StreetLife.agents) {
            Vec3 p = a.last.lerp(a.pos, partial);
            if (p.distanceToSqr(cam) > CityLife.VIEW * CityLife.VIEW
                    || !CityView.sees(new AABB(p.x - 3, p.y - 1, p.z - 3, p.x + 3, p.y + 4, p.z + 3))) continue;
            if (a.kind == StreetLife.Kind.CART) cart(a, p, time, night);
            else walker(a, p, time);
        }
        pigeons(time);
        sky(time);
        buffers.endBatch(RenderType.debugQuads());

        if (night) {
            out = buffers.getBuffer(RenderType.lightning());
            beams(time);
            buffers.endBatch(RenderType.lightning());
        }
        bubbles(event, buffers, partial);
    }

    /** Globos de texto sobre quien está hablando. */
    private static void bubbles(RenderLevelStageEvent event, MultiBufferSource.BufferSource buffers, float partial) {
        Minecraft mc = Minecraft.getInstance();
        PoseStack stack = event.getPoseStack();
        for (StreetLife.Agent a : StreetLife.agents) {
            if (a.saying <= 0 || a.words == null) continue;
            Vec3 p = a.last.lerp(a.pos, partial).add(0, a.kind == StreetLife.Kind.CHILD ? 2.0 : 2.6, 0);
            if (p.distanceToSqr(cam) > 56 * 56 || !CityView.sees(new AABB(p, p).inflate(3))) continue;
            stack.pushPose();
            stack.translate(p.x - cam.x, p.y - cam.y, p.z - cam.z);
            stack.mulPose(event.getCamera().rotation());
            float size = (float) Math.max(0.025, Math.sqrt(p.distanceToSqr(cam)) * 0.0018); // legible desde arriba
            stack.scale(size, -size, size);
            mc.font.drawInBatch(a.words, -mc.font.width(a.words) / 2.0F, 0, 0xFFFFFFFF, false, stack.last().pose(),
                    buffers, Font.DisplayMode.NORMAL, 0x90000000, LightTexture.FULL_BRIGHT);
            stack.popPose();
        }
        buffers.endBatch();
    }

    // ---------- Edificios ----------

    private static void fixtures(ClientLevel level, CityLife.Site s, double time, boolean night) {
        BuildingType type = s.type();
        double x = s.from.getX(), y = s.from.getY(), z = s.from.getZ();
        double mx = x + (s.minX + s.maxX) / 2.0, mz = z + (s.minZ + s.maxZ) / 2.0;
        Vec3 roof = new Vec3(mx, y + s.top, mz);
        switch (type) {
            case TOWN_HALL -> {
                flag(roof.add(-3, 0, 0), 4, 0x2f6fd1, time);
                flag(roof.add(3, 0, 0), 4, 0xd1a23a, time + 7);
                // En el frontón sobre la puerta. No sirve s.maxZ: el alero sobresale dos bloques de la fachada.
                // El Ayuntamiento nunca se gira, así que la fachada siempre es la fila 26 de la plantilla.
                clock(new Vec3(mx, y + 4 * s.info.level() + 3.5, z + 27.08), level);
            }
            case BARRACKS, RIFLE_RANGE -> flag(new Vec3(x + s.minX + 1, y + s.top, z + s.minZ + 1), 4, 0xb5352b, time);
            case SCHOOL -> flag(roof, 3, 0x4e8c4a, time);
            case HOSPITAL -> flag(roof, 3, 0xf2f2f2, time);
            case FIRE -> flag(roof, 3, 0xe0561f, time);
            case MILL -> windmill(new Vec3(mx, y + Math.max(7, s.top - 4), z + s.maxZ + 0.6), time * 0.05);
            case WATER -> { // veleta de bombeo
                box(roof.add(0, 1.5, 0), 0.1, 1.5, 0.1, 0, 0x777777);
                windmill(roof.add(0, 3.2, 0.3), time * 0.12, 1.6, 8, 0xb8c0c4);
            }
            case AIR_DEFENSE, AIRPORT, WAR_LAB -> radar(roof, time * 0.07);
            case HELIPAD -> windsock(new Vec3(x + 2, y + 1, z + 2), time);
            case MARKET, SHOP -> {
                bunting(x, y + 5, z, s.side, time);
                stall(new Vec3(x + 2, y + 1, z + 2), 0xd9503f, time);
                stall(new Vec3(x + s.side - 2, y + 1, z + s.side - 2), 0x3b6fb5, time + 9);
            }
            case PARK -> {
                bunting(x, y + 4.5, z, s.side, time);
                for (int i = 0; i < 5; i++) butterfly(s.center(2.5), i, time);
                ducks(s, time);
                if (!night) dancers(s.center(1), time);
            }
            case FISHERY -> ducks(s, time);
            case FARM -> {
                for (int i = 0; i < 6; i++) hen(s, i, time);
            }
            case HOUSE, APARTMENTS -> {
                if (night) skyLantern(roof, s.from.getX() * 31 + s.from.getZ(), time);
            }
            case PLANT, COAL_PLANT, PYLON -> {
                if ((int) (time / 14) % 2 == 0) glow(roof.add(0, 0.5, 0), 0.25, 0xff3020);
            }
            default -> { }
        }
    }

    private static void crane(CityLife.Site s, double time) {
        double h = Math.max(10, s.info.height() + 4);
        Vec3 base = new Vec3(s.from.getX() + 1.5, s.from.getY() + 1, s.from.getZ() + 1.5);
        box(base.add(0, h / 2, 0), 0.25, h / 2, 0.25, 0, 0xe0a82e);
        float yaw = (float) (0.8 + 0.7 * Math.sin(time * 0.012)); // barre hacia dentro del lote
        Vec3 dir = new Vec3(Math.sin(yaw), 0, Math.cos(yaw));
        Vec3 top = base.add(0, h, 0);
        double reach = s.side * 0.75;
        box(top.add(dir.scale(reach / 2 - 1)), 0.18, 0.18, reach / 2 + 1, yaw, 0xe0a82e);
        box(top.add(dir.scale(-2.2)), 0.6, 0.5, 0.6, yaw, 0x555555); // contrapeso
        double carry = reach * (0.55 + 0.35 * Math.sin(time * 0.021));
        double drop = h * (0.35 + 0.3 * (1 + Math.sin(time * 0.034)) / 2);
        Vec3 trolley = top.add(dir.scale(carry));
        box(trolley.add(0, -drop / 2, 0), 0.03, drop / 2, 0.03, 0, 0x222222);
        box(trolley.add(0, -drop - 0.4, 0), 0.6, 0.4, 0.6, yaw, 0x9a6b3f);
    }

    private static void flag(Vec3 base, double pole, int color, double time) {
        box(base.add(0, pole / 2, 0), 0.07, pole / 2, 0.07, 0, 0x8a8a8a);
        int pieces = 8;
        Vec3 prev = base.add(0, pole, 0);
        for (int i = 1; i <= pieces; i++) {
            double k = (double) i / pieces;
            Vec3 next = base.add(k * 2.6, pole - 0.15 * k * k, Math.sin(time * 0.25 - i * 0.8) * 0.28 * k);
            quad(prev, next, next.add(0, -1.3, 0), prev.add(0, -1.3, 0), shade(color, i % 2 == 0 ? 1 : 0.86F), 255);
            prev = next;
        }
    }

    private static void windmill(Vec3 hub, double angle) {
        windmill(hub, angle, 5.5, 4, 0xe8dfc8);
    }

    /** Aspas en el plano vertical x-y. */
    private static void windmill(Vec3 hub, double angle, double radius, int blades, int color) {
        for (int i = 0; i < blades; i++) {
            double a = angle + i * Math.PI * 2 / blades;
            Vec3 along = new Vec3(Math.cos(a), Math.sin(a), 0), across = new Vec3(-Math.sin(a), Math.cos(a), 0);
            double width = radius * (blades > 4 ? 0.16 : 0.22);
            Vec3 in = hub.add(along.scale(radius * 0.2)), far = hub.add(along.scale(radius));
            quad(in, far, far.add(across.scale(width)), in.add(across.scale(width)), shade(color, 1), 255);
            Vec3 stick = across.scale(0.08);
            quad(hub.add(stick), far.add(stick), far.subtract(stick), hub.subtract(stick), shade(0x6b4a2b, 1), 255);
        }
        box(hub, 0.35, 0.35, 0.25, 0, 0x5a3d22);
    }

    private static void radar(Vec3 roof, double angle) {
        float yaw = (float) angle;
        box(roof.add(0, 0.8, 0), 0.15, 0.8, 0.15, 0, 0x666666);
        box(roof.add(0, 1.9, 0), 1.5, 0.6, 0.08, yaw, 0xb9c4c9);
        box(roof.add(Math.sin(yaw) * 0.5, 1.9, Math.cos(yaw) * 0.5), 0.1, 0.1, 0.5, yaw, 0xd14a3a);
    }

    private static void windsock(Vec3 base, double time) {
        box(base.add(0, 2, 0), 0.08, 2, 0.08, 0, 0x999999);
        float yaw = (float) (1.2 + Math.sin(time * 0.03) * 0.5);
        for (int i = 0; i < 4; i++) {
            double d = 0.4 + i * 0.5, size = 0.35 - i * 0.06;
            box(base.add(Math.sin(yaw) * d, 3.8 - i * 0.08, Math.cos(yaw) * d), size, size, 0.25, yaw,
                    i % 2 == 0 ? 0xf07020 : 0xf5f5f5);
        }
    }

    /** Reloj del Ayuntamiento: marca la hora del juego. */
    private static void clock(Vec3 c, ClientLevel level) {
        for (int i = 0; i < 16; i++) {
            double a = i * Math.PI / 8, b = (i + 1) * Math.PI / 8;
            Vec3 p = c.add(Math.sin(a) * 1.4, Math.cos(a) * 1.4, 0), q = c.add(Math.sin(b) * 1.4, Math.cos(b) * 1.4, 0);
            quad(c, p, q, c, 0xf4ecd4, 255);
        }
        double hours = ((level.getDayTime() + 6000) % 24000) / 1000.0;
        hand(c.add(0, 0, 0.03), hours / 12 * Math.PI * 2, 0.75, 0.09);
        hand(c.add(0, 0, 0.05), hours % 1 * Math.PI * 2, 1.15, 0.05);
    }

    private static void hand(Vec3 c, double a, double length, double width) {
        Vec3 end = c.add(Math.sin(a) * length, Math.cos(a) * length, 0);
        Vec3 side = new Vec3(Math.cos(a) * width, -Math.sin(a) * width, 0);
        quad(c.add(side), end.add(side), end.subtract(side), c.subtract(side), 0x222222, 255);
    }

    /** Guirnaldas de banderines en cruz sobre la plaza. */
    private static void bunting(double x, double y, double z, int side, double time) {
        int[] colors = {0xe04848, 0xf2c14e, 0x4a90d9, 0x6bbf59};
        for (int line = 0; line < 2; line++) {
            for (int i = 1; i < 18; i++) {
                double k = i / 18.0, sag = 4 * k * (1 - k) * 0.9;
                Vec3 p = new Vec3(x + 1 + k * (side - 2), y - sag, z + (line == 0 ? 1 + k * (side - 2) : side - 1 - k * (side - 2)));
                Vec3 step = new Vec3(0.3, 0, line == 0 ? 0.3 : -0.3);
                double sway = Math.sin(time * 0.15 + i) * 0.15;
                Vec3 tip = p.add(sway, -0.6, sway);
                quad(p.subtract(step), p.add(step), tip, tip, shade(colors[(i + line) % 4], 1), 255);
            }
        }
    }

    private static void butterfly(Vec3 center, int i, double time) {
        double a = time * (0.02 + i * 0.004) + i * 1.7;
        Vec3 p = center.add(Math.cos(a) * (2 + i * 0.8), Math.sin(time * 0.09 + i) * 0.6, Math.sin(a * 1.3) * (2 + i * 0.7));
        double flap = Math.abs(Math.sin(time * 0.8 + i)) * 0.18;
        int color = shade(i % 2 == 0 ? 0xffb52e : 0x7ad0ff, 1);
        quad(p, p.add(0.2, flap, 0.12), p.add(0.2, flap, -0.12), p, color, 255);
        quad(p, p.add(-0.2, flap, 0.12), p.add(-0.2, flap, -0.12), p, color, 255);
    }

    private static void stall(Vec3 p, int color, double time) {
        for (int i = -1; i <= 1; i += 2) {
            box(p.add(i * 1.1, 1.1, -0.6), 0.07, 1.1, 0.07, 0, 0x6b4a2b);
        }
        box(p.add(0, 0.55, 0), 1.2, 0.12, 0.6, 0, 0x8a6238);
        int[] goods = {0xd9413a, 0xf2a23a, 0x6bbf59, 0xe8d36b};
        for (int i = 0; i < 4; i++) box(p.add(-0.8 + i * 0.53, 0.82, 0), 0.18, 0.15, 0.18, 0, goods[i]);
        for (int i = 0; i < 6; i++) {
            box(p.add(-1.05 + i * 0.42, 2.25 + Math.sin(time * 0.1 + i) * 0.04, 0), 0.21, 0.08, 0.85, 0,
                    i % 2 == 0 ? color : 0xf4ecd4);
        }
    }

    private static void ducks(CityLife.Site s, double time) {
        var water = s.spots.get(CityLife.Spot.WATER);
        if (water == null) return;
        for (int i = 0; i < Math.min(3, water.size()); i++) {
            double a = time * 0.03 + i * 2.1;
            float yaw = (float) -a;
            Vec3 p = Vec3.atCenterOf(water.get(i)).add(Math.cos(a) * 0.35, 0.45 + Math.sin(time * 0.12 + i) * 0.04,
                    Math.sin(a) * 0.35);
            box(p, 0.16, 0.11, 0.25, yaw, 0xf4f0e0);
            Vec3 head = p.add(Math.sin(yaw) * 0.22, 0.2, Math.cos(yaw) * 0.22);
            box(head, 0.1, 0.1, 0.1, yaw, 0x2f7d4a);
            box(head.add(Math.sin(yaw) * 0.13, -0.02, Math.cos(yaw) * 0.13), 0.05, 0.03, 0.07, yaw, 0xf2a23a);
        }
    }

    private static void dancers(Vec3 center, double time) {
        int[] colors = {0xe04848, 0xf2c14e, 0x4a90d9, 0x6bbf59, 0x8a55a8, 0xe87aa8};
        for (int i = 0; i < 6; i++) {
            double a = time * 0.035 + i * Math.PI / 3;
            Vec3 p = center.add(Math.cos(a) * 4, Math.abs(Math.sin(time * 0.3 + i)) * 0.3, Math.sin(a) * 4);
            float yaw = (float) -a;
            box(p.add(0, 0.35, 0), 0.18, 0.35, 0.12, yaw, 0x3a3f5c);
            box(p.add(0, 1.0, 0), 0.25, 0.32, 0.14, yaw, colors[i]);
            box(p.add(0, 1.52, 0), 0.2, 0.2, 0.2, yaw, 0xc99573);
        }
    }

    private static void hen(CityLife.Site s, int i, double time) {
        double x = i % 2 == 0 ? 1.5 : s.side - 1.5, z = 4 + i * 4;
        Vec3 p = new Vec3(s.from.getX() + x, s.from.getY() + 1, s.from.getZ() + z + Math.sin(time * 0.02 + i * 2) * 1.5);
        double peck = Math.sin(time * 0.35 + i * 1.7) > 0.5 ? -0.18 : 0;
        box(p.add(0, 0.3, 0), 0.16, 0.16, 0.22, 0, 0xf2efe6);
        box(p.add(0, 0.55 + peck, 0.22), 0.09, 0.1, 0.09, 0, 0xf2efe6);
        box(p.add(0, 0.53 + peck, 0.35), 0.04, 0.03, 0.05, 0, 0xf2a23a);
        box(p.add(0, 0.68 + peck, 0.22), 0.03, 0.05, 0.06, 0, 0xd9413a);
    }

    /** Farolillos que suben desde las casas por la noche. */
    private static void skyLantern(Vec3 roof, int seed, double time) {
        double k = ((time + Math.floorMod(seed, 900)) % 900) / 900.0;
        if (k > 0.6) return;
        Vec3 p = roof.add(Math.sin(k * 12 + seed) * 1.5 + k * 6, k * 40, Math.cos(k * 9 + seed) * 1.5);
        glow(p, 0.28, 0xffb347);
        glow(p.add(0, -0.35, 0), 0.1, 0xfff1a8);
    }

    /** Palomas frente al Ayuntamiento: salen volando si te acercas o si hay un ataque. */
    private static void pigeons(double time) {
        for (CityLife.Site s : CityLife.sites.values()) {
            if (s.type() != BuildingType.TOWN_HALL || !s.working() || !CityView.sees(s)) continue;
            Vec3 plaza = new Vec3(s.from.getX() + s.side / 2.0, s.from.getY() + 1, s.from.getZ() + s.side - 2);
            boolean scared = cam.distanceToSqr(plaza) < 8 * 8 || CityAlert.target() != null;
            for (int i = 0; i < 10; i++) {
                double a = i * 2.4, radius = 1 + i * 0.35;
                Vec3 p = plaza.add(Math.cos(a) * radius, 0, Math.sin(a) * radius * 0.4);
                double flap = 0;
                if (scared) {
                    double turn = time * 0.06 + i;
                    p = p.add(Math.cos(turn) * 5, 6 + Math.sin(time * 0.1 + i) * 1.5, Math.sin(turn) * 5);
                    flap = Math.sin(time * 1.1 + i) * 0.22;
                }
                double peck = !scared && Math.sin(time * 0.3 + i * 2) > 0.6 ? -0.1 : 0;
                box(p.add(0, 0.15, 0), 0.1, 0.09, 0.15, 0, 0x8d93a3);
                box(p.add(0, 0.3 + peck, 0.14), 0.06, 0.07, 0.06, 0, 0x5d6478);
                if (scared) {
                    for (int w = -1; w <= 1; w += 2) {
                        quad(p.add(0, 0.2, 0.1), p.add(w * 0.45, 0.2 + flap, 0), p.add(0, 0.2, -0.1),
                                p.add(0, 0.2, 0), shade(0xb8bdca, 1), 255);
                    }
                }
            }
        }
    }

    // ---------- Calles ----------

    private static void walker(StreetLife.Agent a, Vec3 p, double time) {
        float yaw = a.yaw;
        double k = a.kind == StreetLife.Kind.CHILD ? 0.65 : 1;
        double swing = a.pause > 0 ? 0 : Math.sin((a.walked + time % 1 * a.speed) * 9) * 0.25;
        double hop = a.kind == StreetLife.Kind.CHILD && a.pause == 0 ? Math.abs(Math.sin(time * 0.45 + a.color)) * 0.2 : 0;
        Vec3 f = new Vec3(Math.sin(yaw), 0, Math.cos(yaw)), r = new Vec3(Math.cos(yaw), 0, -Math.sin(yaw));
        Vec3 q = p.add(0, hop, 0);
        for (int side = -1; side <= 1; side += 2) {
            box(q.add(r.scale(side * 0.13 * k)).add(f.scale(side * swing * k)).add(0, 0.35 * k, 0),
                    0.1 * k, 0.35 * k, 0.1 * k, yaw, 0x3a3f5c);
            double wave = a.saying > 0 && side == 1 ? 0.35 + Math.sin(time * 0.6) * 0.12 : 0; // saluda al hablar
            box(q.add(r.scale(side * 0.33 * k)).add(f.scale(-side * swing * 0.6 * k)).add(0, (1.02 + wave) * k, 0),
                    0.07 * k, 0.3 * k, 0.09 * k, yaw, a.color);
        }
        box(q.add(0, 1.02 * k, 0), 0.25 * k, 0.33 * k, 0.14 * k, yaw, a.color);
        box(q.add(0, 1.58 * k, 0), 0.22 * k, 0.22 * k, 0.22 * k, yaw, 0xc99573);
        boolean guard = a.kind == StreetLife.Kind.GUARD;
        box(q.add(0, (guard ? 1.86 : 1.83) * k, 0), 0.24 * k, (guard ? 0.1 : 0.05) * k, 0.24 * k, yaw,
                guard ? 0x9aa3ad : 0x4a2f1b);
        if (guard) {
            Vec3 spear = q.add(r.scale(0.45)).add(f.scale(0.1));
            box(spear.add(0, 1.15, 0), 0.03, 1.15, 0.03, yaw, 0x6b4a2b);
            box(spear.add(0, 2.4, 0), 0.07, 0.14, 0.03, yaw, 0xd8dde0);
        }
        if (a.dog) dog(p.add(f.scale(-0.9)).add(r.scale(0.5)), yaw, swing, time);
    }

    private static void dog(Vec3 p, float yaw, double swing, double time) {
        Vec3 f = new Vec3(Math.sin(yaw), 0, Math.cos(yaw)), r = new Vec3(Math.cos(yaw), 0, -Math.sin(yaw));
        for (int side = -1; side <= 1; side += 2) {
            for (int end = -1; end <= 1; end += 2) {
                box(p.add(r.scale(side * 0.13)).add(f.scale(end * 0.25 + side * end * swing * 0.4)).add(0, 0.15, 0),
                        0.05, 0.15, 0.05, yaw, 0x8a6238);
            }
        }
        box(p.add(0, 0.45, 0), 0.18, 0.17, 0.35, yaw, 0xa87845);
        box(p.add(f.scale(0.45)).add(0, 0.65, 0), 0.15, 0.15, 0.15, yaw, 0xa87845);
        box(p.add(f.scale(-0.42)).add(r.scale(Math.sin(time * 0.9) * 0.1)).add(0, 0.62, 0), 0.04, 0.15, 0.04, yaw, 0x8a6238);
    }

    private static void cart(StreetLife.Agent a, Vec3 p, double time, boolean night) {
        float yaw = a.yaw;
        Vec3 f = new Vec3(Math.sin(yaw), 0, Math.cos(yaw)), r = new Vec3(Math.cos(yaw), 0, -Math.sin(yaw));
        double bob = Math.sin(time * 0.7 + a.color) * 0.03;
        box(p.add(0, 0.75 + bob, 0), 0.75, 0.3, 1.25, yaw, a.color);
        box(p.add(f.scale(-0.35)).add(0, 1.4 + bob, 0), 0.6, 0.35, 0.7, yaw, 0xc8b48a); // carga
        box(p.add(f.scale(0.75)).add(0, 1.3 + bob, 0), 0.6, 0.25, 0.3, yaw, 0x333844);  // cabina
        double roll = (a.age + time % 1) * a.speed / 0.4;
        for (int side = -1; side <= 1; side += 2) {
            for (int end = -1; end <= 1; end += 2) {
                Vec3 hub = p.add(r.scale(side * 0.85)).add(f.scale(end * 0.8)).add(0, 0.4, 0);
                box(hub, 0.1, 0.38, 0.38, yaw, 0x26211d);
                box(hub.add(r.scale(side * 0.11)).add(f.scale(Math.sin(roll) * 0.22)).add(0, Math.cos(roll) * 0.22, 0),
                        0.02, 0.07, 0.07, yaw, 0xd8d0c0);
            }
            if (night) {
                glow(p.add(r.scale(side * 0.5)).add(f.scale(1.3)).add(0, 0.8, 0), 0.12, 0xfff1a8);
                glow(p.add(r.scale(side * 0.5)).add(f.scale(-1.3)).add(0, 0.8, 0), 0.08, 0xff3b30);
            }
        }
    }

    // ---------- Cielo ----------

    /** Un globo que sobrevuela el Ayuntamiento y una bandada de aves. */
    private static void sky(double time) {
        CityLife.Site hall = CityLife.sites.values().stream()
                .filter(s -> s.type() == BuildingType.TOWN_HALL && s.info.complete()).findFirst().orElse(null);
        if (hall == null) return;
        Vec3 c = hall.center(0);
        double a = time * 0.0025;
        Vec3 balloon = c.add(Math.cos(a) * 55, 38 + Math.sin(time * 0.02) * 1.5, Math.sin(a) * 55);
        float yaw = (float) -a;
        double[] radius = {1.4, 2.6, 3.2, 3.2, 2.6, 1.5};
        for (int i = 0; i < radius.length; i++) {
            box(balloon.add(0, i * 1.05, 0), radius[i], 0.53, radius[i], yaw, i % 2 == 0 ? 0xd9503f : 0xf1d9a0);
        }
        box(balloon.add(0, -2.6, 0), 0.8, 0.55, 0.8, yaw, 0x7a5230);
        for (int i = -1; i <= 1; i += 2) box(balloon.add(i * 0.7, -1.3, 0), 0.04, 0.9, 0.04, yaw, 0x2a2a2a);

        double b = -time * 0.008;
        Vec3 lead = c.add(Math.cos(b) * 34, 26 + Math.sin(time * 0.015) * 4, Math.sin(b) * 34);
        Vec3 f = new Vec3(Math.sin(b), 0, -Math.cos(b)), r = new Vec3(Math.cos(b), 0, Math.sin(b));
        for (int i = 0; i < 9; i++) {
            int rank = (i + 1) / 2, sign = i % 2 == 0 ? 1 : -1;
            Vec3 p = lead.subtract(f.scale(rank * 1.6)).add(r.scale(sign * rank * 1.3));
            double flap = Math.sin(time * 0.45 + i) * 0.35;
            for (int w = -1; w <= 1; w += 2) {
                Vec3 tip = p.add(r.scale(w * 0.8)).add(0, flap, 0).subtract(f.scale(0.2));
                quad(p.add(f.scale(0.25)), tip, p.subtract(f.scale(0.2)), p, shade(0x2b2b30, 1), 255);
            }
        }
    }

    private static void beams(double time) {
        for (CityLife.Site s : CityLife.sites.values()) {
            BuildingType t = s.type();
            if (!s.working() || !s.scanned || (t != BuildingType.TOWER && t != BuildingType.POLICE
                    && t != BuildingType.SNIPER_POST && t != BuildingType.AIRPORT)) continue;
            Vec3 from = s.center(s.top + 0.5);
            if (from.distanceToSqr(cam) > CityLife.VIEW * CityLife.VIEW
                    || !CityView.sees(new AABB(from, from).inflate(28, s.top + 2, 28))) continue;
            double a = time * 0.02 + s.from.getX();
            Vec3 end = from.add(Math.cos(a) * 24, -s.top, Math.sin(a) * 24);
            Vec3 side = new Vec3(-Math.sin(a) * 3, 0, Math.cos(a) * 3);
            quad(from, end.add(side), end.subtract(side), from, 0xfff6c0, 38);
            quad(from, end.subtract(side), end.add(side), from, 0xfff6c0, 38);
        }
    }

    // ---------- Geometría ----------

    private static int shade(int color, float factor) {
        float k = factor * light;
        int r = (int) Math.min(255, (color >> 16 & 255) * k);
        int g = (int) Math.min(255, (color >> 8 & 255) * k);
        int b = (int) Math.min(255, (color & 255) * k);
        return r << 16 | g << 8 | b;
    }

    /** Caja girada en el eje vertical, con sombreado por cara. */
    private static void box(Vec3 c, double hx, double hy, double hz, float yaw, int color) {
        Vec3 r = new Vec3(Math.cos(yaw) * hx, 0, -Math.sin(yaw) * hx);
        Vec3 f = new Vec3(Math.sin(yaw) * hz, 0, Math.cos(yaw) * hz);
        Vec3 u = new Vec3(0, hy, 0);
        face(c.add(u), r, f, shade(color, 1.0F));
        face(c.subtract(u), r, f, shade(color, 0.55F));
        face(c.add(f), r, u, shade(color, 0.82F));
        face(c.subtract(f), r, u, shade(color, 0.82F));
        face(c.add(r), f, u, shade(color, 0.68F));
        face(c.subtract(r), f, u, shade(color, 0.68F));
    }

    /** Punto de luz: no se oscurece de noche. */
    private static void glow(Vec3 c, double size, int color) {
        Vec3 x = new Vec3(size, 0, 0), y = new Vec3(0, size, 0), z = new Vec3(0, 0, size);
        face(c.add(y), x, z, color);
        face(c.add(z), x, y, color);
        face(c.subtract(z), x, y, color);
        face(c.add(x), z, y, color);
        face(c.subtract(x), z, y, color);
    }

    private static void face(Vec3 c, Vec3 a, Vec3 b, int color) {
        quad(c.add(a).add(b), c.add(a).subtract(b), c.subtract(a).subtract(b), c.subtract(a).add(b), color, 255);
    }

    private static void quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color, int alpha) {
        vertex(a, color, alpha);
        vertex(b, color, alpha);
        vertex(c, color, alpha);
        vertex(d, color, alpha);
    }

    private static void vertex(Vec3 v, int color, int alpha) {
        out.addVertex(pose, (float) (v.x - cam.x), (float) (v.y - cam.y), (float) (v.z - cam.z))
                .setColor(color >> 16 & 255, color >> 8 & 255, color & 255, alpha);
    }
}
