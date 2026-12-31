package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Network;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** Vecinos, niños, guardias, perros y carretas. No son entidades: solo se dibujan y suenan. */
final class StreetLife {
    private static final int MAX_CARTS = 18, MAX_WALKERS = 60, MAX_GUARDS = 10;

    enum Kind { CART, ADULT, CHILD, GUARD }

    /** Cada frase corresponde al audio calle/fraseN. */
    private static final String[] CHAT = {"¡Buenos días, vecino!", "¿Vas al mercado?",
            "Qué bonita está quedando la ciudad.", "Hoy hay pan recién hecho.", "¿Viste el globo?",
            "La cosecha viene muy bien.", "Nos vemos en la plaza.", "Mi hijo ya va a la escuela.",
            "Dicen que anoche hubo ruidos.", "Cuidado con la carreta.", "¡Qué calor hace hoy!",
            "Saluda a tu familia."};
    private static final String[] DANGER = {"¡Nos atacan!", "¡Corran, son zombis!", "¡Defiendan la casa!",
            "¡Ayuda, rápido!"};

    static final class Agent {
        final Kind kind;
        final int color;
        final boolean dog;
        int cx, cz, nx, nz; // módulo actual y siguiente
        double t, speed, offset, walked;
        Vec3 pos = Vec3.ZERO, last = Vec3.ZERO;
        float yaw;
        int age, pause, saying;
        String words;

        Agent(Kind kind, int color, boolean dog, int cx, int cz, double speed, double offset) {
            this.kind = kind;
            this.color = color;
            this.dog = dog;
            this.cx = nx = cx;
            this.cz = nz = cz;
            this.speed = speed;
            this.offset = offset;
        }
    }

    static final List<Agent> agents = new ArrayList<>();
    private static final Set<Long> roads = new HashSet<>();
    private static int voiceWait;

    private StreetLife() {}

    static void reset() {
        agents.clear();
        roads.clear();
    }

    private static long key(int x, int z) {
        return ((long) x << 32) ^ (z & 0xffffffffL);
    }

    static void tick(ClientLevel level, RandomSource r) {
        if (CityLife.ticks % 20 == 0) {
            roads.clear();
            for (int[] c : Network.roads) roads.add(key(c[0], c[1]));
            agents.removeIf(a -> !roads.contains(key(a.cx, a.cz)) || !roads.contains(key(a.nx, a.nz)));
        }
        if (roads.isEmpty()) return;
        boolean night = CityLife.night(level);
        Vec3 danger = CityAlert.target();
        int population = Network.latest.civils();
        int carts = Math.min(MAX_CARTS, Math.min(roads.size() / 2, 2 + population / 5));
        int walkers = Math.min(MAX_WALKERS, Math.min(roads.size() * 3, 6 + population * 3 / 2));
        if (night) walkers /= 3; // de noche hay poca gente
        int military = (int) Network.buildings.stream().filter(b -> b.complete() && !b.infected())
                .filter(b -> b.buildingType() == BuildingType.BARRACKS || b.buildingType() == BuildingType.POLICE
                        || b.buildingType() == BuildingType.TOWER).count();
        if (CityLife.ticks % 3 == 0) {
            spawn(Kind.CART, carts, r);
            spawn(Kind.ADULT, walkers - walkers / 4, r);
            spawn(Kind.CHILD, walkers / 4, r);
            spawn(Kind.GUARD, Math.min(MAX_GUARDS, military * 2), r);
        }
        if (night && CityLife.ticks % 60 == 0) {
            trim(Kind.ADULT, walkers - walkers / 4);
            trim(Kind.CHILD, walkers / 4);
        }
        for (Agent a : agents) move(a, r, danger);
        if (danger == null && CityLife.ticks % 20 == 0) meet(r);
        voices(r, danger != null, night);
    }

    private static void move(Agent a, RandomSource r, Vec3 danger) {
        a.age++;
        if (a.saying > 0) a.saying--;
        a.last = a.pos;
        if (a.pause > 0 && danger == null) {
            a.pause--;
            return;
        }
        // Con alarma todos corren: los guardias hacia el ataque y los vecinos lejos de él.
        double speed = danger == null || a.kind == Kind.CART ? a.speed : a.speed * 2.4;
        a.walked += speed;
        a.t += speed / BuildingType.CELL;
        if (a.t >= 1) advance(a, r, danger);
        a.pos = position(a);
        Vec3 d = a.pos.subtract(a.last);
        if (d.horizontalDistanceSqr() > 1.0E-6) {
            float target = (float) Math.atan2(d.x, d.z);
            float turn = (float) Math.atan2(Math.sin(target - a.yaw), Math.cos(target - a.yaw));
            a.yaw = a.age < 3 ? target : a.yaw + turn * 0.35F;
        }
        if (a.kind == Kind.CART) {
            if (r.nextInt(500) == 0) CityLife.play("block.note_block.bell", a.pos, 0.35F, 1.6F, 40);
            else if (a.age % 14 == 0) CityLife.play("entity.horse.step_wood", a.pos, 0.25F, 0.9F, 32);
        } else if (a.dog && r.nextInt(700) == 0) {
            CityLife.play("entity.wolf.ambient", a.pos, 0.3F, 1.3F, 32);
        }
    }

    /** Dos vecinos que se cruzan se paran a charlar. */
    private static void meet(RandomSource r) {
        for (int i = 0; i < agents.size(); i++) {
            Agent a = agents.get(i);
            if (a.kind == Kind.CART || a.pause > 0 || r.nextInt(3) != 0) continue;
            for (int j = i + 1; j < agents.size(); j++) {
                Agent b = agents.get(j);
                if (b.kind == Kind.CART || b.pause > 0 || a.pos.distanceToSqr(b.pos) > 9) continue;
                a.pause = b.pause = 60 + r.nextInt(60);
                a.yaw = (float) Math.atan2(b.pos.x - a.pos.x, b.pos.z - a.pos.z);
                b.yaw = a.yaw + (float) Math.PI;
                break;
            }
        }
    }

    /** Frases sueltas de quien pasa cerca y, de fondo, el murmullo de la calle. */
    private static void voices(RandomSource r, boolean danger, boolean night) {
        Vec3 cam = CityLife.camera();
        if (voiceWait > 0) voiceWait--;
        List<Agent> near = agents.stream()
                .filter(a -> a.kind != Kind.CART && a.pos.distanceToSqr(cam) < 56 * 56).toList();
        if (near.isEmpty()) return;
        if (voiceWait == 0) {
            // Entre tres candidatos habla el más cercano.
            Agent a = near.get(r.nextInt(near.size()));
            for (int i = 0; i < 2; i++) {
                Agent b = near.get(r.nextInt(near.size()));
                if (b.pos.distanceToSqr(cam) < a.pos.distanceToSqr(cam)) a = b;
            }
            int n = r.nextInt(danger ? DANGER.length : CHAT.length);
            a.words = danger ? DANGER[n] : CHAT[n];
            a.saying = 60;
            float pitch = a.kind == Kind.CHILD ? 1.35F : 0.9F + r.nextFloat() * 0.2F;
            CityLife.play("rtscolony:calle." + (danger ? "peligro" : "frase") + n, a.pos, 1.0F, pitch, 60);
            voiceWait = danger ? 25 : night ? 140 : 45 + r.nextInt(40);
        }
        if (!danger && CityLife.ticks % 150 == 0 && near.size() >= 2) {
            Vec3 sum = Vec3.ZERO;
            for (Agent a : near) sum = sum.add(a.pos);
            float volume = Math.min(1.0F, 0.3F + near.size() * 0.07F) * (night ? 0.4F : 1.0F);
            CityLife.play("rtscolony:calle.murmullo", sum.scale(1.0 / near.size()), volume, 1.0F, 72);
        }
    }

    private static void spawn(Kind kind, int wanted, RandomSource r) {
        if (Network.roads.isEmpty() || agents.stream().filter(a -> a.kind == kind).count() >= wanted) return;
        int[] c = Network.roads.get(r.nextInt(Network.roads.size()));
        if (!roads.contains(key(c[0], c[1]))) return;
        int[] paint = {0xb5523b, 0x3b6fb5, 0x4e8c4a, 0xd1a23a, 0x8a55a8, 0x3f9d9a, 0xc9c2b0};
        double speed = switch (kind) {
            case CART -> 0.13 + r.nextDouble() * 0.06;
            case CHILD -> 0.08 + r.nextDouble() * 0.05;
            default -> 0.045 + r.nextDouble() * 0.04;
        };
        double offset = kind == Kind.CART ? 1.6 : (r.nextBoolean() ? 1 : -1) * (3.8 + r.nextDouble() * 1.0);
        Agent a = new Agent(kind, kind == Kind.GUARD ? 0x3d4a6b : paint[r.nextInt(paint.length)],
                kind == Kind.ADULT && r.nextInt(6) == 0, c[0], c[1], speed, offset);
        advance(a, r, null);
        a.pos = a.last = position(a);
        agents.add(a);
    }

    private static void trim(Kind kind, int wanted) {
        long over = agents.stream().filter(a -> a.kind == kind).count() - wanted;
        for (var it = agents.iterator(); it.hasNext() && over > 0;) {
            if (it.next().kind == kind) {
                it.remove();
                over--;
            }
        }
    }

    /** Siguiente módulo de calle: al azar o, con alarma, acercándose o alejándose del peligro. */
    private static void advance(Agent a, RandomSource r, Vec3 danger) {
        int px = a.cx, pz = a.cz;
        a.cx = a.nx;
        a.cz = a.nz;
        a.t = 0;
        List<int[]> options = new ArrayList<>();
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            int x = a.cx + d[0], z = a.cz + d[1];
            if (roads.contains(key(x, z)) && (x != px || z != pz)) options.add(new int[] {x, z});
        }
        if (options.isEmpty() && roads.contains(key(px, pz)) && (px != a.cx || pz != a.cz)) options.add(new int[] {px, pz});
        if (options.isEmpty()) return;
        int[] pick = options.get(r.nextInt(options.size()));
        if (danger != null && a.kind != Kind.CART) {
            var o = Network.latest.origin();
            double tx = (danger.x - o.getX()) / BuildingType.CELL - 0.5, tz = (danger.z - o.getZ()) / BuildingType.CELL - 0.5;
            double sign = a.kind == Kind.GUARD ? 1 : -1;
            for (int[] c : options) {
                if (sign * Math.hypot(c[0] - tx, c[1] - tz) < sign * Math.hypot(pick[0] - tx, pick[1] - tz)) pick = c;
            }
        }
        a.nx = pick[0];
        a.nz = pick[1];
    }

    private static Vec3 position(Agent a) {
        int cell = BuildingType.CELL;
        var o = Network.latest.origin();
        double dx = a.nx - a.cx, dz = a.nz - a.cz;
        double x = o.getX() + (a.cx + dx * a.t) * cell + cell / 2.0;
        double z = o.getZ() + (a.cz + dz * a.t) * cell + cell / 2.0;
        // Cada uno va por su derecha.
        return new Vec3(x - dz * a.offset, o.getY() + 1.0, z + dx * a.offset);
    }
}
