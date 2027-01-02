package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Armas automáticas avanzadas: nido, silo, dirigibles, aguja Tesla y vagones de guerra. */
final class Defenses {
    /** Un arma activa; top es la boca de fuego. */
    record Post(BuildingType type, BlockPos top, int level) {}

    /** Un proyectil en vuelo. No se guarda: al cerrar la partida se pierde. */
    private record Strike(long when, Vec3 at, double radius, float damage) {}

    private final Map<BlockPos, Long> ready = new HashMap<>();
    private final List<Strike> strikes = new ArrayList<>();

    /** Se llama cada 10 ticks. pay cobra la munición (orden de Economy.Resource). */
    void tick(ServerLevel level, List<Post> posts, Predicate<int[]> pay) {
        long now = level.getGameTime();
        for (var it = strikes.iterator(); it.hasNext(); ) {
            Strike s = it.next();
            if (now < s.when()) continue;
            it.remove();
            damage(level, s.at(), s.radius(), s.damage());
            CombatFx.send(level, CombatFx.Kind.EXPLOSION, s.at().add(0, 0.5, 0));
            sound(level, BlockPos.containing(s.at()), SoundEvents.GENERIC_EXPLODE.value(), 4, 0.7F);
        }
        for (Post p : posts) {
            if (now < ready.getOrDefault(p.top(), 0L) || !level.isLoaded(p.top())) continue;
            int wait = fire(level, p, pay, now);
            if (wait > 0) ready.put(p.top(), now + wait);
        }
    }

    private int bursts;

    /** Devuelve la recarga en ticks, o 0 si no disparó. */
    private int fire(ServerLevel level, Post p, Predicate<int[]> pay, long now) {
        Vec3 from = Vec3.atCenterOf(p.top());
        int lv = p.level();
        switch (p.type()) {
            case MG_NEST, CAR_TURRET -> {
                Vec3 at = nearest(level, from, 32 + 8 * lv);
                if (at == null) return 0;
                CombatFx.send(level, CombatFx.Kind.SHOT, from, at.add(0, 1, 0), -1);
                damage(level, at, 1.8, powder(level, 6 * lv));
                sound(level, p.top(), SoundEvents.FIREWORK_ROCKET_BLAST, 2, 0.8F);
                // Una caja por cada 30 ráfagas; sin munición dispara a un tercio del ritmo.
                Colony city = Colony.get(level.getServer().overworld());
                if (city.lacks(level, Industria.Producto.MUNICION, 1) != null) return 30;
                if (++bursts % 30 == 0) city.spend(level, Industria.Producto.MUNICION, 1);
                return 10;
            }
            case MISSILE_SILO, CAR_MISSILE -> {
                boolean silo = p.type() == BuildingType.MISSILE_SILO;
                Vec3 at = null;
                boolean guided = false;
                if (silo) { // T39: el radar puede marcar un objetivo para el silo
                    Radar.Target marked = Radar.get(level).target();
                    Colony.RadarSite site = Colony.get(level.getServer().overworld()).radar();
                    if (marked != null && site != null) {
                        double fromRadar = Math.hypot(marked.x() - site.center().getX(),
                                marked.z() - site.center().getZ());
                        double fromSilo = Math.hypot(marked.x() - from.x, marked.z() - from.z);
                        if (Lategame.radarCanGuideStrike(site.level(), fromRadar, fromSilo, lv)) {
                            at = ground(level, marked.x() + 0.5, marked.z() + 0.5, from.y - 10);
                            guided = true;
                        }
                    }
                }
                if (!guided) at = cluster(level, from, silo ? 48 : 20, silo ? 250 + 75 * lv : 150, silo ? 6 : 4);
                Colony city = Colony.get(level.getServer().overworld());
                int boxes = silo ? 3 : 2;
                if (at == null || city.lacks(level, Industria.Producto.MUNICION, boxes) != null
                        || !pay.test(ammo(silo ? 10 : 4, silo ? 10 : 4))) return 0;
                city.spend(level, Industria.Producto.MUNICION, boxes);
                int flight = 60;
                CombatFx.send(level, CombatFx.Kind.MISSILE, from, at, flight);
                strikes.add(new Strike(now + flight, at, silo ? 8 + lv : 5, powder(level, silo ? 45 : 30)));
                sound(level, p.top(), SoundEvents.FIREWORK_ROCKET_LAUNCH, 4, 0.5F);
                return silo ? 900 - 200 * (lv - 1) : 600;
            }
            case AIRSHIP_DOCK -> {
                Vec3 at = cluster(level, from, 32, 200 + 40 * lv, 4);
                Colony city = Colony.get(level.getServer().overworld());
                if (at == null || city.lacks(level, Industria.Producto.MUNICION, 2) != null
                        || !pay.test(ammo(4, 8))) return 0;
                city.spend(level, Industria.Producto.MUNICION, 2);
                for (int i = 0; i < 2 + lv; i++) {
                    Vec3 hit = at.add((i - lv) * 4.0, 0, (i % 2) * 3.0);
                    int fall = 40 + i * 10;
                    CombatFx.send(level, CombatFx.Kind.BOMB, hit.add(0, 30, 0), hit, fall);
                    strikes.add(new Strike(now + fall, hit, 5, powder(level, 25)));
                }
                sound(level, p.top(), SoundEvents.NOTE_BLOCK_DIDGERIDOO.value(), 3, 0.5F);
                return 600;
            }
            case TESLA_SPIRE -> {
                double range = 40 + 8 * lv;
                Vec3 first = nearest(level, from, range);
                if (first == null) return 0;
                Vec3 last = from;
                for (int jump = 0; jump < 4 + lv && first != null; jump++) {
                    Vec3 to = first.add(0, 1, 0);
                    CombatFx.send(level, CombatFx.Kind.ARC, last, to, 0);
                    damage(level, first, 3, 12 + 4 * lv);
                    last = to;
                    Vec3 next = nearest(level, to, 14);
                    first = next != null && next.distanceToSqr(to) > 4 ? next : null;
                }
                sound(level, p.top(), SoundEvents.LIGHTNING_BOLT_IMPACT, 3, 1.4F);
                return 40;
            }
            default -> {
                return 0;
            }
        }
    }

    private static int[] ammo(int iron, int coal) {
        int[] cost = new int[Economy.Resource.values().length];
        cost[Economy.Resource.IRON.ordinal()] = iron;
        cost[Economy.Resource.COAL.ordinal()] = coal;
        return cost;
    }

    private static List<Mob> enemies(ServerLevel level, Vec3 center, double radius) {
        return level.getEntitiesOfClass(Mob.class, new AABB(center, center).inflate(radius, 64, radius),
                m -> m instanceof Enemy && m.isAlive() && !(m instanceof RuinTargetEntity)
                        && Math.hypot(m.getX() - center.x, m.getZ() - center.z) <= radius);
    }

    /** Altura del suelo sin cargar terreno nuevo. */
    private static Vec3 ground(ServerLevel level, double x, double z, double fallback) {
        BlockPos p = BlockPos.containing(x, fallback, z);
        if (!level.isLoaded(p)) return new Vec3(x, fallback, z);
        return new Vec3(x, level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, p.getX(), p.getZ()), z);
    }

    /** El enemigo (entidad o zombi-punto) más cercano, o null. */
    private static Vec3 nearest(ServerLevel level, Vec3 from, double range) {
        Vec3 best = null;
        double near = range * range;
        for (Mob m : enemies(level, from, range)) {
            double d = flat(m.position(), from);
            if (d < near) {
                near = d;
                best = m.position();
            }
        }
        double[] dot = FronteraDots.get(level).nearest(from.x, from.z, Math.sqrt(near));
        return dot == null ? best : ground(level, dot[0], dot[1], from.y - 6);
    }

    /** El grupo más grande entre min y max bloques con al menos least enemigos. */
    private static Vec3 cluster(ServerLevel level, Vec3 from, double min, double max, int least) {
        Vec3 best = null;
        int most = least - 1;
        List<Mob> mobs = enemies(level, from, max);
        for (Mob m : mobs) {
            if (flat(m.position(), from) < min * min) continue;
            int n = 0;
            for (Mob o : mobs) {
                if (flat(o.position(), m.position()) < 64) n++;
            }
            if (n > most) {
                most = n;
                best = m.position();
            }
        }
        double[] dots = FronteraDots.get(level).cluster(from.x, from.z, min, max, 8);
        if (dots != null && dots[2] > most) return ground(level, dots[0], dots[1], from.y - 10);
        return best;
    }

    private static double flat(Vec3 a, Vec3 b) {
        return (a.x - b.x) * (a.x - b.x) + (a.z - b.z) * (a.z - b.z);
    }

    /** Daño de las armas de pólvora con el bono de Pólvora mejorada (la Aguja Tesla no lo recibe). */
    private static float powder(ServerLevel level, float amount) {
        return ResearchEffects.powderDefenseDamage(amount,
                Colony.get(level.getServer().overworld()).hasResearch(Research.IMPROVED_POWDER));
    }

    /** Daña solo a enemigos: no hay fuego amigo ni se rompen bloques. La moral alta refuerza la defensa. */
    private static void damage(ServerLevel level, Vec3 at, double radius, float amount) {
        float boost = Moral.defensa(amount, Colony.get(level.getServer().overworld()).morale());
        for (Mob m : enemies(level, at, radius)) m.hurt(level.damageSources().generic(), boost);
        FronteraDots.get(level).blast(level, at.x, at.z, radius, boost);
    }

    private static void sound(ServerLevel level, BlockPos at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at, sound, SoundSource.BLOCKS, volume, pitch);
    }
}
