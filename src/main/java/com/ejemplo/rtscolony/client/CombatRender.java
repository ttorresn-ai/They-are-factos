package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.CombatFx;
import com.ejemplo.rtscolony.RadioCombate;
import com.ejemplo.rtscolony.UnitKind;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Vector3f;

/** Efectos de combate: partículas, destellos, proyectiles con estela, ondas y temblor de cámara. */
final class CombatRender {
    private static final int MAX_EFFECTS = 120;

    static boolean enabled = true;

    private static final class Effect {
        final CombatFx.Fx fx;
        final int life;
        int age;

        Effect(CombatFx.Fx fx, int life) {
            this.fx = fx;
            this.life = life;
        }
    }

    private static final List<Effect> effects = new ArrayList<>();
    private static float shake; // 0..1, se apaga solo

    private CombatRender() {}

    static void reset() {
        effects.clear();
        shake = 0;
        RADIO.reiniciar();
    }

    // ---------- Llegada de un evento ----------

    static void accept(CombatFx.Fx fx) {
        ClientLevel level = Minecraft.getInstance().level;
        if (!enabled || level == null || Math.min(fx.from().distanceToSqr(CityLife.camera()),
                fx.to().distanceToSqr(CityLife.camera())) > CityLife.VIEW * CityLife.VIEW) return;
        RandomSource r = level.random;
        Vec3 p = fx.from();
        int life = 0;
        switch (fx.kind()) {
            case HIT_INFECTED -> {
                life = 6;
                burst(level, dust(0.45F, 0.75F, 0.15F, 1.1F), p, 10, 0.5);
                burst(level, ParticleTypes.CRIT, p, 5, 0.6);
            }
            case HIT_ALLY -> {
                life = 6;
                burst(level, ParticleTypes.CRIT, p, 8, 0.6);
                burst(level, dust(1.0F, 0.55F, 0.1F, 0.9F), p, 6, 0.4);
                CityLife.play("item.shield.block", p, 0.4F, 1.2F, 40);
            }
            case DEATH_INFECTED -> {
                life = 14;
                for (int i = 0; i < 18; i++) {
                    add(level, dust(0.3F, 0.55F, 0.1F, 1.8F), p.add(jitter(r, 1), jitter(r, 1.4), jitter(r, 1)), Vec3.ZERO);
                }
                burst(level, ParticleTypes.LARGE_SMOKE, p, 6, 0.08);
                burst(level, ParticleTypes.SPORE_BLOSSOM_AIR, p, 8, 0.1);
                CityLife.play("block.sculk.break", p, 0.7F, 0.8F, 48);
            }
            case SHOT -> {
                life = 4;
                add(level, ParticleTypes.FLASH, p, Vec3.ZERO);
                burst(level, ParticleTypes.SMOKE, p, 4, 0.05);
                UnitKind gun = shooter(fx);
                if (gun == UnitKind.SNIPER || gun == UnitKind.CAZADOR) {
                    life = 10; // la estela se queda un momento
                    burst(level, ParticleTypes.CLOUD, p, 8, 0.08);
                    quake(p, 0.2F);
                } else if (gun != UnitKind.SHOTGUN) { // casquillo que salta a un lado
                    Vec3 dir = fx.to().subtract(p).normalize();
                    Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize();
                    add(level, dust(0.95F, 0.75F, 0.2F, 0.5F), p.subtract(dir.scale(0.5)).add(side.scale(0.3)), Vec3.ZERO);
                }
                if (fx.data() >= 0) radio(r, gun); // -1: nido o vagón
            }
            case MISSILE -> {
                life = Math.max(1, fx.data());
                burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p, 20, 0.08);
                CityLife.play("entity.firework_rocket.launch", p, 1.0F, 0.5F, 128);
                UnitVoice.radio(RadioCombate.misil());
            }
            case BOMB -> life = Math.max(1, fx.data());
            case ARC -> life = 6;
            case FIRMA -> life = FirmaRender.start(level, fx);
            case EXPLOSION -> {
                life = 16;
                add(level, ParticleTypes.EXPLOSION_EMITTER, p, Vec3.ZERO);
                burst(level, ParticleTypes.FLAME, p, 30, 0.35);
                burst(level, ParticleTypes.LAVA, p, 8, 0.2);
                burst(level, ParticleTypes.LARGE_SMOKE, p, 16, 0.15);
                for (int i = 0; i < 8; i++) {
                    add(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p.add(jitter(r, 2), r.nextDouble(), jitter(r, 2)),
                            new Vec3(jitter(r, 0.03), 0.07, jitter(r, 0.03)));
                }
                quake(p, 0.7F);
                if (r.nextInt(3) == 0 && RADIO.reservar(System.currentTimeMillis())) {
                    UnitVoice.radio(RadioCombate.explosion(r.nextInt()));
                }
            }
            case BAJA_ALIADA -> {
                UnitKind fallen = UnitKind.values()[Math.floorMod(fx.data(), UnitKind.values().length)];
                UnitVoice.say(fallen, UnitVoice.DEATH, null);
                radioSituacion(RadioCombate.Situacion.BAJA_PROPIA, r);
                return;
            }
            case HORDA -> {
                radioSituacion(RadioCombate.Situacion.HORDA, r);
                return;
            }
            case VICTORIA -> {
                radioSituacion(RadioCombate.Situacion.VICTORIA, r);
                return;
            }
            case RECARGA -> {
                radioSituacion(RadioCombate.Situacion.RECARGA, r);
                return;
            }
            case BOLT -> {
                life = Math.max(3, (int) (p.distanceTo(fx.to()) / 4)); // 4 bloques por tick
                burst(level, ParticleTypes.CLOUD, p, 6, 0.1);
            }
            case STRUCTURE_HIT -> {
                life = 8;
                debris(level, fx, 24, 0.25);
                burst(level, ParticleTypes.LARGE_SMOKE, p, 5, 0.05);
                burst(level, ParticleTypes.CRIT, p, 10, 0.7);
                CityLife.play("entity.zombie.attack_wooden_door", p, 0.7F, 0.8F + r.nextFloat() * 0.3F, 64);
                quake(p, 0.25F);
            }
            case INFECTED -> {
                life = 30;
                for (int i = 0; i < 60; i++) {
                    add(level, dust(0.35F, 0.65F, 0.1F, 2.5F), p.add(jitter(r, 12), jitter(r, 6) + 2, jitter(r, 12)), Vec3.ZERO);
                }
                CityLife.play("entity.warden.sonic_charge", p, 0.8F, 0.6F, 128);
                quake(p, 0.5F);
            }
            case COLLAPSE -> {
                life = 24;
                add(level, ParticleTypes.EXPLOSION_EMITTER, p, Vec3.ZERO);
                debris(level, fx, 90, 0.6);
                for (int i = 0; i < 40; i++) {
                    add(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p.add(jitter(r, 10), r.nextDouble() * 3, jitter(r, 10)),
                            new Vec3(jitter(r, 0.1), 0.05, jitter(r, 0.1)));
                }
                CityLife.play("entity.generic.explode", p, 1.0F, 0.6F, 160);
                quake(p, 1.0F);
            }
            case ORDER_MOVE, ORDER_ATTACK -> {
                life = 40;
                CityLife.play("block.note_block.bell", p, 0.6F, fx.kind() == CombatFx.Kind.ORDER_ATTACK ? 0.6F : 1.4F, 128);
            }
        }
        if (effects.size() >= MAX_EFFECTS) effects.remove(0);
        effects.add(new Effect(fx, life));
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) {
            reset();
            return;
        }
        if (mc.isPaused()) return;
        String pendiente = RADIO.latido(System.currentTimeMillis());
        if (pendiente != null) UnitVoice.radio(pendiente);
        shake *= 0.82F;
        if (shake < 0.01F) shake = 0;
        for (Effect e : effects) {
            e.age++;
            if (e.fx.kind() == CombatFx.Kind.BOLT) {
                Vec3 head = e.fx.from().lerp(e.fx.to(), Math.min(1.0, (double) e.age / e.life));
                add(mc.level, ParticleTypes.CRIT, head, Vec3.ZERO);
                if (e.age == e.life) {
                    burst(mc.level, ParticleTypes.CRIT, head, 14, 0.8);
                    burst(mc.level, ParticleTypes.FLAME, head, 6, 0.12);
                    CityLife.play("item.trident.hit", head, 0.7F, 0.8F, 64);
                }
            }
        }
        for (Effect e : effects) {
            double k = Math.min(1.0, (double) e.age / Math.max(1, e.life));
            if (e.fx.kind() == CombatFx.Kind.MISSILE) {
                Vec3 head = arc(e.fx.from(), e.fx.to(), k);
                add(mc.level, ParticleTypes.FLAME, head, Vec3.ZERO);
                add(mc.level, ParticleTypes.CAMPFIRE_COSY_SMOKE, head, Vec3.ZERO);
            } else if (e.fx.kind() == CombatFx.Kind.FIRMA) {
                FirmaRender.tick(mc.level, e.fx, k);
            } else if (e.fx.kind() == CombatFx.Kind.BOMB) {
                add(mc.level, ParticleTypes.SMOKE, e.fx.from().lerp(e.fx.to(), k * k), Vec3.ZERO);
            }
        }
        effects.removeIf(e -> e.age > e.life);
    }

    static void camera(ViewportEvent.ComputeCameraAngles event) {
        if (!enabled || shake == 0) return;
        double t = (CityLife.ticks + event.getPartialTick()) * 2.3;
        event.setYaw(event.getYaw() + (float) Math.sin(t * 1.7) * shake * 1.2F);
        event.setPitch(event.getPitch() + (float) Math.sin(t * 2.3 + 1) * shake * 1.0F);
        event.setRoll(event.getRoll() + (float) Math.sin(t * 1.1 + 2) * shake * 0.8F);
    }

    /** Trayectoria balística entre dos puntos, k de 0 a 1. */
    static Vec3 arc(Vec3 a, Vec3 b, double k) {
        return a.lerp(b, k).add(0, Math.sin(k * Math.PI) * Math.min(60, a.distanceTo(b) * 0.35), 0);
    }

    private static final RadioCombate.Emisora RADIO = new RadioCombate.Emisora(12000);

    /** Qué tropa disparó: viaja en data. */
    private static UnitKind shooter(CombatFx.Fx fx) {
        if (fx.data() < 0) return UnitKind.GUNNER;
        return UnitKind.values()[fx.data() % UnitKind.values().length];
    }

    /** Partes por radio durante el tiroteo, como mucho uno cada 12 s; alterna tropa y contacto genérico. */
    private static void radio(RandomSource r, UnitKind kind) {
        long ahora = System.currentTimeMillis();
        int seed = r.nextInt();
        if ((seed & 1) == 0) {
            if (!RADIO.reservar(ahora)) return;
            UnitVoice.radio(RadioCombate.parte(kind, seed));
        } else {
            String line = RADIO.solicitar(RadioCombate.Situacion.CONTACTO, seed, ahora);
            if (line != null) UnitVoice.radio(line);
        }
    }

    private static void radioSituacion(RadioCombate.Situacion situacion, RandomSource r) {
        String line = RADIO.solicitar(situacion, r.nextInt(), System.currentTimeMillis());
        if (line != null) UnitVoice.radio(line);
    }

    private static void quake(Vec3 at, float force) {
        double near = 1 - Math.sqrt(at.distanceToSqr(CityLife.camera())) / 64;
        if (near > 0) shake = Math.min(1, Math.max(shake, force * (float) near));
    }

    // ---------- Formas luminosas ----------

    private static VertexConsumer out;
    private static PoseStack.Pose pose;
    private static Vec3 cam;

    static void render(RenderLevelStageEvent event) {
        if (!enabled || effects.isEmpty()
                || event.getStage() != RenderLevelStageEvent.Stage.AFTER_TRANSLUCENT_BLOCKS) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        pose = event.getPoseStack().last();
        cam = event.getCamera().getPosition();
        MultiBufferSource.BufferSource buffers = Minecraft.getInstance().renderBuffers().bufferSource();
        out = buffers.getBuffer(RenderType.lightning());
        for (Effect e : effects) {
            double k = Math.min(1, (e.age + partial) / Math.max(1, e.life)); // avance 0..1
            int fade = (int) (200 * (1 - k));
            Vec3 a = e.fx.from(), b = e.fx.to();
            switch (e.fx.kind()) {
                case HIT_INFECTED -> slash(a, b, k, 190, 255, 90, fade);
                case HIT_ALLY -> slash(a, b, k, 255, 160, 60, fade);
                case DEATH_INFECTED -> ring(a.add(0, -0.8, 0), 0.3 + 1.8 * k, 0.25, 120, 220, 60, fade);
                case MISSILE -> beam(arc(a, b, Math.max(0, k - 0.04)), arc(a, b, k), 0.35, 255, 190, 110, 230);
                case BOMB -> {
                    beam(a.lerp(b, k * k), a.lerp(b, k * k).add(0, 1.2, 0), 0.3, 255, 150, 70, 220);
                    ring(b.add(0, 0.2, 0), 4 * (1 - k) + 1, 0.15, 255, 60, 40, 150); // marca del blanco
                }
                case FIRMA -> FirmaRender.render(e.fx, k, fade);
                case ARC -> {
                    Vec3 last = a;
                    for (int i = 1; i <= 6; i++) { // rayo quebrado que cambia cada tick
                        double wobble = i == 6 ? 0 : 0.9;
                        Vec3 next = a.lerp(b, i / 6.0).add(Math.sin(e.age * 7 + i * 13) * wobble,
                                Math.sin(e.age * 11 + i * 5) * wobble, Math.cos(e.age * 5 + i * 17) * wobble);
                        beam(last, next, 0.14, 130, 210, 255, 230);
                        last = next;
                    }
                }
                case EXPLOSION -> {
                    ring(a, 0.5 + 6 * k, 0.7, 255, 190, 90, fade);
                    if (k < 0.35) beam(a, a.add(0, 5, 0), 1.2 * (1 - k / 0.35), 255, 160, 60, 150);
                }
                case SHOT -> {
                    UnitKind gun = shooter(e.fx);
                    if (gun == UnitKind.SHOTGUN) { // abanico de perdigones
                        Vec3 side = b.subtract(a).cross(new Vec3(0, 1, 0)).normalize();
                        for (int i = -2; i <= 2; i++) {
                            beam(a, a.lerp(b.add(side.scale(i * 0.5)), Math.min(1, k + 0.4)), 0.025, 255, 200, 110, fade);
                        }
                    } else if (gun == UnitKind.SNIPER || gun == UnitKind.CAZADOR) {
                        beam(a, b, 0.03, 220, 230, 255, fade);
                    }
                    beam(a.lerp(b, Math.max(0, k - 0.35)), a.lerp(b, Math.min(1, k + 0.35)), 0.05, 255, 225, 140, 220);
                    beam(a, a.add(b.subtract(a).normalize().scale(0.7)), 0.16, 255, 170, 60, fade);
                }
                case BOLT -> {
                    Vec3 head = a.lerp(b, k), tail = a.lerp(b, Math.max(0, k - 0.3));
                    beam(tail, head, 0.07, 255, 235, 180, 230);
                    beam(a.lerp(b, Math.max(0, k - 0.7)), tail, 0.03, 200, 200, 210, 90);
                }
                case STRUCTURE_HIT -> ring(a.add(0, 0.2, 0), 1 + 5 * k, 0.3, 255, 150, 60, fade);
                case INFECTED -> {
                    ring(a.add(0, 0.3, 0), 2 + 18 * k, 0.9, 110, 230, 60, fade);
                    ring(a.add(0, 0.3, 0), 1 + 12 * k, 0.5, 190, 255, 90, fade);
                }
                case COLLAPSE -> {
                    ring(a.add(0, 0.3, 0), 2 + 16 * k, 1.2, 255, 140, 50, fade);
                    if (k < 0.3) beam(a, a.add(0, 14, 0), 1.6 * (1 - k / 0.3), 255, 190, 90, 110);
                }
                case ORDER_MOVE, ORDER_ATTACK -> {
                    boolean attack = e.fx.kind() == CombatFx.Kind.ORDER_ATTACK;
                    int red = attack ? 255 : 80, green = attack ? 60 : 255;
                    double pulse = (e.age + partial) % 10 / 10.0;
                    ring(a.add(0, 0.15, 0), 2.2 - 1.6 * pulse, 0.18, red, green, 70, fade);
                    beam(a, a.add(0, 6, 0), 0.08, red, green, 70, fade);
                }
            }
        }
        buffers.endBatch(RenderType.lightning());
    }

    /** Destello en cruz donde cayó el golpe, orientado según de dónde vino. */
    private static void slash(Vec3 at, Vec3 from, double k, int r, int g, int b, int alpha) {
        Vec3 dir = at.subtract(from);
        if (dir.lengthSqr() < 0.01) dir = at.subtract(cam);
        Vec3 side = dir.cross(new Vec3(0, 1, 0)).normalize(), up = side.cross(dir).normalize();
        double size = 0.35 + 0.5 * k;
        for (int i = -1; i <= 1; i += 2) {
            Vec3 d = side.scale(size).add(up.scale(i * size));
            beam(at.subtract(d), at.add(d), 0.05 * (1 - k) + 0.01, r, g, b, alpha);
        }
    }

    /** Barra plana que mira a la cámara, más fina en los extremos. */
    static void beam(Vec3 a, Vec3 b, double width, int r, int g, int bl, int alpha) {
        Vec3 side = b.subtract(a).cross(a.subtract(cam));
        if (side.lengthSqr() < 1.0E-8) return;
        side = side.normalize().scale(width);
        Vec3 mid = a.lerp(b, 0.5);
        quad(a, mid.add(side), b, mid.subtract(side), r, g, bl, alpha);
    }

    static void ring(Vec3 c, double radius, double width, int r, int g, int b, int alpha) {
        int steps = 28;
        for (int i = 0; i < steps; i++) {
            double a0 = Math.PI * 2 * i / steps, a1 = Math.PI * 2 * (i + 1) / steps;
            double inner = Math.max(0, radius - width);
            quad(c.add(Math.cos(a0) * radius, 0, Math.sin(a0) * radius), c.add(Math.cos(a1) * radius, 0, Math.sin(a1) * radius),
                    c.add(Math.cos(a1) * inner, 0, Math.sin(a1) * inner), c.add(Math.cos(a0) * inner, 0, Math.sin(a0) * inner),
                    r, g, b, alpha);
        }
    }

    /** Se dibuja por las dos caras. */
    private static void quad(Vec3 p0, Vec3 p1, Vec3 p2, Vec3 p3, int r, int g, int b, int alpha) {
        if (alpha <= 0) return;
        Vec3[] v = {p0, p1, p2, p3};
        for (int i = 0; i < 8; i++) {
            Vec3 p = v[i < 4 ? i : 7 - i];
            out.addVertex(pose, (float) (p.x - cam.x), (float) (p.y - cam.y), (float) (p.z - cam.z))
                    .setColor(r, g, b, alpha);
        }
    }

    // ---------- Partículas ----------

    private static ParticleOptions dust(float r, float g, float b, float size) {
        return new DustParticleOptions(new Vector3f(r, g, b), size);
    }

    private static void debris(ClientLevel level, CombatFx.Fx fx, int count, double speed) {
        BlockState state = Block.stateById(fx.data());
        if (!state.isAir()) burst(level, new BlockParticleOption(ParticleTypes.BLOCK, state), fx.from(), count, speed);
    }

    static void burst(ClientLevel level, ParticleOptions type, Vec3 p, int count, double speed) {
        RandomSource r = level.random;
        for (int i = 0; i < count; i++) {
            add(level, type, p.add(jitter(r, 0.5), jitter(r, 0.5), jitter(r, 0.5)),
                    new Vec3(jitter(r, speed), jitter(r, speed) + speed * 0.3, jitter(r, speed)));
        }
    }

    static void add(ClientLevel level, ParticleOptions type, Vec3 p, Vec3 v) {
        level.addParticle(type, true, p.x, p.y, p.z, v.x, v.y, v.z);
    }

    private static double jitter(RandomSource r, double size) {
        return (r.nextDouble() - 0.5) * size;
    }
}
