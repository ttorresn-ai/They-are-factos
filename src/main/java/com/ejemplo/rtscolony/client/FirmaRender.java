package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.CombatFx;
import com.ejemplo.rtscolony.UnitKind;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.phys.Vec3;

/** El ataque propio de cada unidad: forma, partículas y sonido. from = atacante, to = blanco. */
final class FirmaRender {
    private FirmaRender() {}

    private static UnitKind kind(CombatFx.Fx fx) {
        return UnitKind.values()[Math.floorMod(fx.data(), UnitKind.values().length)];
    }

    /** Arranca el efecto y devuelve cuántos ticks dura. */
    static int start(ClientLevel level, CombatFx.Fx fx) {
        Vec3 a = fx.from(), b = fx.to();
        switch (kind(fx)) {
            case MILITIA, DRIVER -> {
                CombatRender.burst(level, ParticleTypes.SWEEP_ATTACK, b, 1, 0);
                return 6;
            }
            case SPEARMAN -> {
                CombatRender.burst(level, ParticleTypes.CRIT, b, 6, 0.3);
                CityLife.play("item.trident.throw", a, 0.5F, 1.4F, 48);
                return 6;
            }
            case SHIELD -> {
                CityLife.play("item.shield.block", b, 0.8F, 0.7F, 48);
                return 8;
            }
            case DOG -> {
                CombatRender.burst(level, ParticleTypes.DAMAGE_INDICATOR, b, 4, 0.2);
                CityLife.play("entity.wolf.growl", a, 0.7F, 1.2F, 48);
                return 6;
            }
            case COLOSSUS -> {
                CombatRender.burst(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, a, 12, 0.08);
                CityLife.play("entity.iron_golem.attack", a, 1.0F, 0.5F, 96);
                return 14;
            }
            case SCOUT, ARCHER -> {
                CityLife.play("entity.arrow.shoot", a, 0.5F, 1.2F, 48);
                return 5;
            }
            case DRONE -> {
                CityLife.play("block.beacon.deactivate", a, 0.4F, 2.0F, 48);
                return 4;
            }
            case SENTRY -> {
                CityLife.play("entity.firework_rocket.blast", a, 0.4F, 1.8F, 64);
                return 3;
            }
            case ROCKET -> {
                CombatRender.burst(level, ParticleTypes.LARGE_SMOKE, a, 10, 0.1);
                CityLife.play("entity.firework_rocket.launch", a, 1.0F, 0.6F, 96);
                return flight(UnitKind.ROCKET, a, b);
            }
            case MORTAR, WALKER -> {
                CombatRender.burst(level, ParticleTypes.CLOUD, a, 10, 0.1);
                CityLife.play("entity.generic.explode", a, 0.4F, 1.8F, 96);
                return flight(kind(fx), a, b);
            }
            case ACID -> {
                CityLife.play("entity.slime.squish", a, 0.8F, 0.7F, 48);
                return 10;
            }
            case GAUSS -> {
                CombatRender.burst(level, ParticleTypes.END_ROD, b, 12, 0.2);
                return 12;
            }
            default -> {
                return 6;
            }
        }
    }

    private static int flight(UnitKind kind, Vec3 a, Vec3 b) {
        double d = a.distanceTo(b);
        return kind == UnitKind.ROCKET ? Math.max(4, (int) (d / 2))
                : kind == UnitKind.MORTAR ? Math.max(20, (int) (d / 1.5)) : Math.max(8, (int) (d / 2));
    }

    /** Estelas de partículas de lo que va en vuelo. */
    static void tick(ClientLevel level, CombatFx.Fx fx, double k) {
        Vec3 a = fx.from(), b = fx.to();
        switch (kind(fx)) {
            case ROCKET -> {
                CombatRender.add(level, ParticleTypes.FLAME, a.lerp(b, k), Vec3.ZERO);
                CombatRender.add(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, a.lerp(b, k), Vec3.ZERO);
            }
            case MORTAR -> CombatRender.add(level, ParticleTypes.SMOKE, CombatRender.arc(a, b, k), Vec3.ZERO);
            case ACID -> CombatRender.add(level, ParticleTypes.ITEM_SLIME, CombatRender.arc(a, b, k), Vec3.ZERO);
            default -> {}
        }
    }

    static void render(CombatFx.Fx fx, double k, int fade) {
        Vec3 a = fx.from(), b = fx.to();
        Vec3 dir = b.subtract(a).normalize(), side = dir.cross(new Vec3(0, 1, 0)).normalize();
        switch (kind(fx)) {
            case MILITIA, DRIVER -> { // tajo diagonal
                Vec3 d = side.scale(0.8).add(0, 0.6, 0);
                CombatRender.beam(b.add(d), b.add(d.scale(1 - 2 * k)), 0.08, 235, 235, 245, fade);
            }
            case SPEARMAN -> // estocada larga que pasa de largo
                    CombatRender.beam(a, a.lerp(b.add(dir.scale(1.5)), Math.min(1, k * 2)), 0.07, 220, 220, 200, fade);
            case SHIELD -> CombatRender.ring(b.add(0, -0.5, 0), 0.5 + 1.5 * k, 0.25, 130, 180, 255, fade);
            case DOG -> { // dos dentelladas
                for (int i = -1; i <= 1; i += 2) {
                    Vec3 t = b.add(0, 0.5 * i * (1 - k), 0);
                    CombatRender.beam(t.add(side.scale(0.4)), t.subtract(side.scale(0.4)), 0.06, 255, 80, 60, fade);
                }
            }
            case COLOSSUS -> {
                CombatRender.ring(a.add(0, -1, 0), 1 + 4 * k, 0.6, 210, 160, 90, fade);
                CombatRender.ring(a.add(0, -1, 0), 0.5 + 2.5 * k, 0.4, 255, 220, 140, fade);
            }
            case SCOUT, ARCHER -> CombatRender.beam(a.lerp(b, Math.max(0, k - 0.3)), a.lerp(b, k), 0.03,
                    230, 215, 170, 200);
            case DRONE -> CombatRender.beam(a, b, 0.05 * (1 - k) + 0.01, 90, 255, 230, fade);
            case SENTRY -> { // dos cañones alternos
                for (int i = -1; i <= 1; i += 2) {
                    CombatRender.beam(a.add(side.scale(0.35 * i)), b, 0.035, 255, 210, 90, fade);
                }
            }
            case ROCKET -> CombatRender.beam(a.lerp(b, Math.max(0, k - 0.15)), a.lerp(b, k), 0.22,
                    255, 140, 60, 230);
            case MORTAR -> {
                CombatRender.beam(CombatRender.arc(a, b, Math.max(0, k - 0.06)), CombatRender.arc(a, b, k), 0.2,
                        255, 200, 120, 230);
                CombatRender.ring(b.add(0, -0.6, 0), 5 * (1 - k) + 0.5, 0.15, 255, 90, 40, 140);
            }
            case WALKER -> {
                for (int i = -1; i <= 1; i += 2) {
                    Vec3 from = a.add(side.scale(0.9 * i));
                    CombatRender.beam(from.lerp(b, Math.max(0, k - 0.2)), from.lerp(b, k), 0.16, 255, 180, 80, 230);
                }
            }
            case ACID -> CombatRender.beam(CombatRender.arc(a, b, Math.max(0, k - 0.08)),
                    CombatRender.arc(a, b, k), 0.14, 140, 255, 60, 220);
            case FLAMER, CRYO -> {
                boolean fire = kind(fx) == UnitKind.FLAMER;
                for (int i = -2; i <= 2; i++) {
                    Vec3 end = a.lerp(b.add(side.scale(i * 0.6)), Math.min(1, k + 0.3));
                    CombatRender.beam(a, end, 0.12, fire ? 255 : 150, fire ? 120 : 220, fire ? 30 : 255, fade / 2);
                }
            }
            case GAUSS -> {
                CombatRender.beam(a, b, 0.3 * (1 - k) + 0.02, 160, 130, 255, fade);
                for (int i = 1; i <= 4; i++) {
                    CombatRender.ring(a.lerp(b, i / 5.0), 0.3 + k, 0.12, 190, 170, 255, fade);
                }
            }
            default -> {}
        }
    }
}
