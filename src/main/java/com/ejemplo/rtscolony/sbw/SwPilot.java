package com.ejemplo.rtscolony.sbw;

import com.ejemplo.rtscolony.UnitKind;
import com.ejemplo.rtscolony.army.SoldierEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Lo que hace un soldado sentado en un vehículo. El del asiento 0 conduce o pilota con las órdenes que
 * tenga; todos manejan el arma de su asiento.
 */
public final class SwPilot {
    /** Memoria del tripulante; no se guarda con la partida. */
    public static final class State {
        private float lastYaw, lastShipYaw;
        private int reversing, side = 1, egress, seatWait, aimWait;
        private int age, failed, clock, jams, waiting;
        private float markYaw;
        private double half;
        private Vec3 goal, mark;
        private RoutePlanner.Ground terrain;
        private int terrainTick;
        private final List<double[]> path = new ArrayList<>();
        private final Set<Long> avoid = new HashSet<>();
        private boolean landing, highArc;
        private int bombWait;
        private LivingEntity aimed;

        /** Olvida la ruta: ya no va a ningún sitio. */
        private void forget() {
            path.clear();
            avoid.clear();
            goal = mark = null;
            failed = jams = waiting = age = 0;
        }
    }

    private SwPilot() {}

    public static void tick(SoldierEntity soldier, Entity vehicle) {
        ServerLevel level = (ServerLevel) soldier.level();
        if (SwVehicle.isWreck(vehicle)) {
            leave(soldier);
            return;
        }
        State state = soldier.vehicleState();
        int seat = SwVehicle.seatOf(vehicle, soldier);
        if (seat < 0) return;
        seat = swapSeat(soldier, vehicle, state, seat);
        SwVehicle.Drive drive = SwVehicle.drive(vehicle);
        LivingEntity target = gunner(level, soldier, vehicle, state, seat, drive);
        if (seat != 0) {
            // La orden de desembarcar en el aire la cumple el piloto; si no hay, saltan.
            if (state.landing && !(SwVehicle.passenger(vehicle, 0) instanceof SoldierEntity)) leave(soldier);
            return;
        }
        LivingEntity threat = target != null ? target : crewTarget(vehicle);
        switch (drive) {
            case WHEELED, TRACKED, SHIP -> ground(level, soldier, vehicle, state, threat, drive);
            case HELICOPTER -> helicopter(level, soldier, vehicle, state, threat);
            case PLANE, TOM -> plane(level, soldier, vehicle, state, threat, drive == SwVehicle.Drive.TOM);
            case AIRSHIP -> airship(level, soldier, vehicle, state, threat);
            case STATIC -> {
                if (state.landing) leave(soldier);
            }
        }
    }

    /** Pide bajar. Las aeronaves en vuelo aterrizan primero. */
    public static void disembark(SoldierEntity soldier) {
        Entity vehicle = soldier.getVehicle();
        if (vehicle == null) return;
        SwVehicle.Drive drive = SwVehicle.drive(vehicle);
        boolean flying = !vehicle.onGround() && (drive == SwVehicle.Drive.HELICOPTER
                || drive == SwVehicle.Drive.PLANE || drive == SwVehicle.Drive.TOM || drive == SwVehicle.Drive.AIRSHIP);
        if (flying && SwVehicle.passenger(vehicle, 0) instanceof SoldierEntity) {
            soldier.vehicleState().landing = true;
        } else {
            leave(soldier);
        }
    }

    private static void leave(SoldierEntity soldier) {
        Entity vehicle = soldier.getVehicle();
        if (vehicle == null) return;
        if (SwVehicle.seatOf(vehicle, soldier) == 0) SwVehicle.release(vehicle);
        boolean high = !vehicle.onGround() && height(soldier.level(), vehicle) > 4;
        soldier.stopRiding();
        if (high) soldier.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 600, 0));
        soldier.orderStop(false);
    }

    // ---- Asientos ----

    /** Un Conductor que acaba de subir se queda con el volante, aunque otro soldado esté en él. */
    public static void takeWheel(SoldierEntity soldier, Entity vehicle) {
        if (soldier.kind() != UnitKind.DRIVER || !SwVehicle.isSurface(vehicle)
                || SwVehicle.seatOf(vehicle, soldier) <= 0) return;
        Entity current = SwVehicle.passenger(vehicle, 0);
        if (current == null) {
            SwVehicle.changeSeat(vehicle, soldier, 0);
        } else if (current instanceof SoldierEntity other && other.kind() != UnitKind.DRIVER
                && soldier.getOwnerUUID().equals(other.getOwnerUUID())) {
            SwVehicle.release(vehicle);
            other.stopRiding();
            SwVehicle.changeSeat(vehicle, soldier, 0);
            other.startRiding(vehicle);
        }
    }

    /** Un tripulante solo se cambia al puesto del arma para disparar y vuelve al volante para moverse. */
    private static int swapSeat(SoldierEntity soldier, Entity vehicle, State state, int seat) {
        if (state.seatWait > 0) {
            state.seatWait--;
            return seat;
        }
        // Si el conductor cae, el primer soldado que quede toma el volante.
        if (seat != 0 && vehicle.getPassengers().size() > 1 && SwVehicle.passenger(vehicle, 0) == null
                && vehicle.getPassengers().stream().filter(e -> e instanceof SoldierEntity)
                        .min(java.util.Comparator.comparingInt(e -> SwVehicle.seatOf(vehicle, e)))
                        .orElse(null) == soldier
                && SwVehicle.changeSeat(vehicle, soldier, 0)) {
            state.seatWait = 30;
            return 0;
        }
        // El Conductor nunca suelta el volante de un coche, carro o lancha.
        if (soldier.kind() == UnitKind.DRIVER && SwVehicle.isSurface(vehicle)) return seat;
        if (vehicle.getPassengers().size() != 1 || !SwVehicle.weapons(vehicle, 0).isEmpty()) return seat;
        int gun = -1;
        for (int i = 1; i < SwVehicle.seats(vehicle); i++) {
            if (!SwVehicle.weapons(vehicle, i).isEmpty()) {
                gun = i;
                break;
            }
        }
        if (gun < 0) return seat;
        Vec3 goal = soldier.destination();
        if (goal != null && seat != 0 && horizontal(vehicle.position(), goal) < Math.max(3, vehicle.getBbWidth())) {
            soldier.reached();
            goal = soldier.destination();
        }
        boolean move = state.landing || goal != null && (soldier.pureMove() || state.aimed == null);
        int wanted = move ? 0 : gun;
        if (wanted == seat) return seat;
        if (seat == 0) SwVehicle.release(vehicle);
        if (!SwVehicle.changeSeat(vehicle, soldier, wanted)) return seat;
        state.seatWait = 30;
        return wanted;
    }

    private static LivingEntity crewTarget(Entity vehicle) {
        for (Entity e : vehicle.getPassengers()) {
            if (!(e instanceof SoldierEntity s)) continue;
            LivingEntity target = s.vehicleState().aimed != null ? s.vehicleState().aimed : s.getTarget();
            if (target != null && target.isAlive()) return target;
        }
        return null;
    }

    // ---- Armas ----

    private static double range(Entity vehicle, SwVehicle.Drive drive) {
        if (SwVehicle.isArtillery(vehicle)) return 160;
        return switch (drive) {
            case PLANE, TOM -> 150;
            case HELICOPTER, AIRSHIP -> 100;
            default -> 72;
        };
    }

    private static boolean hostile(LivingEntity e) {
        return e.isAlive() && !SoldierEntity.isFriendly(e)
                && (e instanceof Enemy || e instanceof Mob m && m.getTarget() != null && SoldierEntity.isFriendly(m.getTarget()));
    }

    private static Vec3 center(Entity e) {
        return e.getBoundingBox().getCenter();
    }

    private static boolean sees(Entity vehicle, Vec3 from, LivingEntity target) {
        return vehicle.level().clip(new ClipContext(from, center(target), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.NONE, vehicle)).getType() == HitResult.Type.MISS;
    }

    private static LivingEntity acquire(ServerLevel level, SoldierEntity soldier, Entity vehicle, double range) {
        LivingEntity forced = soldier.forced();
        if (forced != null && forced.distanceTo(vehicle) <= range * 1.5) return forced;
        LivingEntity current = soldier.vehicleState().aimed;
        boolean indirect = SwVehicle.isArtillery(vehicle);
        Vec3 from = SwVehicle.muzzle(vehicle, soldier);
        if (soldier.tickCount % 10 != 0) {
            return current != null && current.isAlive() && !SoldierEntity.isFriendly(current) ? current : null;
        }
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                vehicle.getBoundingBox().inflate(range), SwPilot::hostile)) {
            double distance = e.distanceTo(vehicle);
            if (distance > range || indirect && distance < 16) continue;
            double score = distance - (e instanceof Mob m && m.getTarget() != null ? 8 : 0)
                    - Math.min(20, e.getMaxHealth() / 5);
            if (e == current) score -= 6; // evita cambiar de blanco a cada momento
            if (score < bestScore && (indirect || sees(vehicle, from, e))) {
                best = e;
                bestScore = score;
            }
        }
        return best;
    }

    private static boolean heavy(String weapon) {
        return !weapon.contains("MachineGun") && !weapon.startsWith("MG") && !weapon.equals("M61")
                && !weapon.equals("PassengerGun");
    }

    private static boolean antiAir(String weapon) {
        return weapon.contains("AAMissile") || weapon.equals("FimMissile") || weapon.equals("SeekMissile");
    }

    private static boolean flying(LivingEntity e) {
        return !e.onGround() && !e.isInWater() && height(e.level(), e) > 6;
    }

    private static void chooseWeapon(Entity vehicle, int seat, LivingEntity target, List<String> weapons) {
        if (weapons.size() < 2) return;
        boolean air = flying(target);
        boolean big = target.getMaxHealth() >= 40;
        int current = SwVehicle.selected(vehicle, seat), best = current;
        int bestScore = Integer.MIN_VALUE;
        for (int i = 0; i < weapons.size(); i++) {
            String name = weapons.get(i);
            int score = antiAir(name) ? (air ? 30 : -50) : heavy(name) == big ? 20 : 10;
            if (SwVehicle.loaded(vehicle, seat, i)) score += 100;
            if (i == current) score += 5;
            if (score > bestScore) {
                best = i;
                bestScore = score;
            }
        }
        if (best != current) SwVehicle.select(vehicle, seat, best);
    }

    /** ¿Hay un aliado en la línea de tiro o dentro de la explosión? */
    private static boolean safe(Entity vehicle, Vec3 from, LivingEntity target, boolean explosive, boolean direct) {
        Vec3 to = center(target);
        AABB area = direct ? new AABB(from, to).inflate(2) : target.getBoundingBox().inflate(9);
        for (LivingEntity e : vehicle.level().getEntitiesOfClass(LivingEntity.class,
                area.minmax(target.getBoundingBox().inflate(9)),
                e -> e.isAlive() && SoldierEntity.isFriendly(e) && e.getRootVehicle() != vehicle)) {
            if (explosive && e.distanceTo(target) < 7) return false;
            if (direct && e.getBoundingBox().inflate(0.8).clip(from, to).isPresent()) return false;
        }
        return true;
    }

    /** Apunta y dispara el arma del asiento. Devuelve el blanco. */
    private static LivingEntity gunner(ServerLevel level, SoldierEntity soldier, Entity vehicle, State state,
                                       int seat, SwVehicle.Drive drive) {
        List<String> weapons = SwVehicle.weapons(vehicle, seat);
        if (weapons.isEmpty()) {
            soldier.fireFromSeat(); // pasajero sin arma montada: usa la suya
            return soldier.getTarget();
        }
        double range = range(vehicle, drive);
        LivingEntity target = acquire(level, soldier, vehicle, range);
        state.aimed = target;
        if (state.bombWait > 0) state.bombWait--;
        boolean artillery = SwVehicle.isArtillery(vehicle) && drive != SwVehicle.Drive.AIRSHIP;
        String uuid = target == null || artillery ? "" : target.getStringUUID();
        if (seat == SwVehicle.turretSeat(vehicle)) SwVehicle.turretTarget(vehicle, uuid);
        if (seat == SwVehicle.stationSeat(vehicle)) SwVehicle.stationTarget(vehicle, uuid);
        if (target == null) {
            soldier.setTarget(null);
            return null;
        }
        if (soldier.tickCount % 40 == 0) chooseWeapon(vehicle, seat, target, weapons);
        String weapon = weapons.get(Math.max(0, Math.min(weapons.size() - 1, SwVehicle.selected(vehicle, seat))));
        Vec3 from = SwVehicle.muzzle(vehicle, soldier);
        boolean safe = safe(vehicle, from, target, heavy(weapon), !artillery);
        // Superb Warfare dispara solo cuando el tripulante tiene blanco: quitarlo es alto el fuego.
        soldier.setTarget(safe && !artillery ? target : null);
        if (artillery) {
            shell(soldier, vehicle, state, seat, target, safe);
            return target;
        }
        if (!safe || !SwVehicle.canShoot(vehicle, soldier)) return target;
        float velocity = SwVehicle.velocity(vehicle, soldier), gravity = SwVehicle.gravity(vehicle, soldier);
        if (weapon.contains("Bomb")) { // la ventana de lanzamiento es corta: se mira en cada tick
            if (state.bombWait == 0 && overTarget(vehicle, target, gravity)) {
                SwVehicle.shoot(vehicle, soldier, target.getUUID());
                state.bombWait = interval(vehicle, soldier);
            }
            return target;
        }
        if (soldier.tickCount % interval(vehicle, soldier) != 0) return target;
        Vec3 barrel = SwVehicle.barrel(vehicle, soldier);
        double straight = angle(barrel, center(target).subtract(from));
        // Por debajo de 4° ya dispara Superb Warfare; aquí van los tiros con caída.
        if (gravity > 0 && velocity > 0 && straight >= 4) {
            Vec3 arc = SwVehicle.ballistic(from, center(target), velocity, gravity, true);
            if (arc != null && angle(barrel, arc) < 3 && from.distanceTo(center(target)) <= range) {
                SwVehicle.shoot(vehicle, soldier, target.getUUID());
            }
        }
        return target;
    }

    private static int interval(Entity vehicle, SoldierEntity soldier) {
        return (int) Math.ceil(20.0 / (SwVehicle.rpm(vehicle, soldier) / 60.0));
    }

    /** Tiro indirecto: la torreta toma el ángulo de la parábola y dispara cuando coincide. */
    private static void shell(SoldierEntity soldier, Entity vehicle, State state, int seat, LivingEntity target,
                              boolean safe) {
        Vec3 from = SwVehicle.muzzle(vehicle, soldier);
        double velocity = SwVehicle.velocity(vehicle, soldier), gravity = SwVehicle.gravity(vehicle, soldier);
        if (velocity <= 0) return;
        Vec3 aim = center(target);
        double flight = from.distanceTo(aim) / velocity;
        aim = aim.add(target.getDeltaMovement().multiply(flight, 0, flight)); // adelanta a los que caminan
        boolean flat = !state.highArc;
        Vec3 arc = SwVehicle.ballistic(from, aim, velocity, gravity, flat);
        if (arc == null) return;
        SwVehicle.aimTurret(vehicle, arc);
        Vec3 barrel = SwVehicle.barrel(vehicle, soldier);
        boolean aligned = angle(barrel, arc) < 1.5;
        // Si no llega a ponerse en ese ángulo (límite del cañón o terreno), prueba la otra parábola.
        state.aimWait = aligned ? 0 : state.aimWait + 1;
        if (state.aimWait > 200 || flat && !sees(vehicle, from, target) && state.aimWait > 20) {
            state.highArc = !state.highArc;
            state.aimWait = 0;
        }
        if (aligned && safe && SwVehicle.canShoot(vehicle, soldier)
                && soldier.tickCount % interval(vehicle, soldier) == 0) {
            SwVehicle.shoot(vehicle, soldier, target.getUUID());
        }
    }

    /** Momento de soltar la bomba: el punto donde caería está junto al blanco. */
    private static boolean overTarget(Entity vehicle, LivingEntity target, float gravity) {
        double drop = vehicle.getY() - target.getY();
        if (drop < 6 || gravity <= 0) return false;
        double time = Math.sqrt(2 * drop / gravity);
        Vec3 impact = vehicle.position().add(vehicle.getDeltaMovement().multiply(time, 0, time));
        return horizontal(impact, target.position()) < 7;
    }

    private static double angle(Vec3 a, Vec3 b) {
        double dot = a.normalize().dot(b.normalize());
        return Math.toDegrees(Math.acos(Math.max(-1, Math.min(1, dot))));
    }

    // ---- Tierra y agua ----

    private static void ground(ServerLevel level, SoldierEntity soldier, Entity vehicle, State state,
                               LivingEntity threat, SwVehicle.Drive drive) {
        if (state.landing) {
            leave(soldier);
            return;
        }
        Vec3 position = vehicle.position();
        float turnRate = Steering.wrap(vehicle.getYRot() - state.lastYaw);
        state.lastYaw = vehicle.getYRot();
        double speed = vehicle.getDeltaMovement().horizontalDistance();
        double reach = Math.max(3, vehicle.getBbWidth());

        Vec3 goal = null;
        boolean ordered = false;
        LivingEntity forced = soldier.forced();
        boolean fighting = threat != null && horizontal(position, threat.position()) < 56;
        if (forced != null) {
            if (horizontal(position, forced.position()) > 48 || !sees(vehicle, vehicle.getEyePosition(), forced)) {
                goal = forced.position();
            }
        } else if (soldier.destination() != null) {
            if (soldier.pureMove() || !fighting) goal = soldier.destination();
            ordered = goal != null;
            if (goal != null && horizontal(position, goal) < reach) {
                soldier.reached();
                goal = null;
            }
        } else if (!soldier.holds()) {
            if (threat != null && horizontal(position, threat.position()) < 10) {
                // demasiado cerca: recula sin dejar de disparar
                float error = Steering.wrap(Steering.yawTo(threat.getX() - position.x, threat.getZ() - position.z)
                        - vehicle.getYRot());
                if (Math.abs(error) < 90 && straight(level, vehicle, state, vehicle.getYRot() + 180, 5, drive)) {
                    SwVehicle.controls(vehicle, false, true, false, false, false, false);
                    return;
                }
            }
            if (!fighting && soldier.post() != null && horizontal(position, soldier.post()) > 8) goal = soldier.post();
        }

        if (goal == null) {
            state.forget();
            // Sin torreta, el vehículo entero se encara al blanco para poder dispararle.
            if (threat != null && SwVehicle.turretSeat(vehicle) < 0 && !SwVehicle.weapons(vehicle, 0).isEmpty()) {
                float error = Steering.wrap(Steering.yawTo(threat.getX() - position.x, threat.getZ() - position.z)
                        - vehicle.getYRot());
                Steering.Keys keys = Steering.drive(error, turnRate, 100, speed, 0.08, drive == SwVehicle.Drive.TRACKED);
                apply(vehicle, keys, drive, speed, Math.abs(error) < 4);
            } else {
                brake(vehicle, drive, speed);
            }
            return;
        }

        if (state.reversing > 0) {
            state.reversing--;
            // Marcha atrás el volante va al revés: así el morro queda mirando a la ruta.
            double[] aim = state.path.isEmpty() ? new double[] {goal.x, goal.z} : state.path.get(0);
            float turn = Steering.wrap(Steering.yawTo(aim[0] - position.x, aim[1] - position.z) - vehicle.getYRot());
            boolean right = Math.abs(turn) < 10 ? state.side > 0 : turn < 0;
            if (straight(level, vehicle, state, vehicle.getYRot() + 180, 1.5, drive)) {
                SwVehicle.controls(vehicle, false, true, !right, right, false, false);
                return;
            }
            state.reversing = 0;
        }
        if (!follow(level, vehicle, state, goal, drive)) {
            brake(vehicle, drive, speed);
            // No se puede acercar más: con el destino al lado, la orden se da por cumplida.
            if (ordered && state.failed > 2 && horizontal(position, goal) < reach + 10) soldier.reached();
            return;
        }

        double[] next = state.path.get(0);
        double near = Math.hypot(next[0] - position.x, next[1] - position.z);
        boolean last = state.path.size() == 1;
        boolean expert = soldier.kind() == UnitKind.DRIVER;
        double cruise = drive == SwVehicle.Drive.SHIP ? (expert ? 0.9 : 0.7) : (expert ? 0.8 : 0.55);
        double wanted = cruise;
        float corner = 0;
        if (!last) {
            double[] after = state.path.get(1);
            corner = Math.abs(Steering.wrap(Steering.yawTo(after[0] - next[0], after[1] - next[1])
                    - Steering.yawTo(next[0] - position.x, next[1] - position.z)));
            // Frena antes de la curva, más cuanto más cerrada.
            if (corner > 25) wanted = Math.min(wanted, Math.max(0.14, 0.04 * near - corner * 0.001));
        }
        double left = horizontal(position, goal);
        wanted = Math.min(wanted, 0.08 + left * (expert ? 0.03 : 0.025));

        float error = Steering.wrap(Steering.yawTo(next[0] - position.x, next[1] - position.z) - vehicle.getYRot());
        Steering.Keys keys = Steering.drive(error, turnRate, near, speed, wanted, drive == SwVehicle.Drive.TRACKED);
        // Si detrás no hay sitio para maniobrar, gira avanzando.
        if (keys.back() && !straight(level, vehicle, state, vehicle.getYRot() + 180, 4, drive)) {
            keys = new Steering.Keys(speed < 0.15, false, keys.right(), keys.left(), false);
        }
        if (keys.forward() && blockedAhead(vehicle, speed)) {
            brake(vehicle, drive, speed); // no atropella a los suyos ni choca con otro vehículo
            if (++state.waiting > 60) {
                state.waiting = 0;
                state.avoid.add(RoutePlanner.key(position.x - Math.sin(Math.toRadians(vehicle.getYRot())) * 6,
                        position.z + Math.cos(Math.toRadians(vehicle.getYRot())) * 6));
                state.path.clear();
            }
            return;
        }
        state.waiting = 0;
        // Un muro justo delante y la ruta pide girar: maniobra completa, sin dudar en cada tick.
        if (keys.forward() && Math.abs(error) > 20
                && !straight(level, vehicle, state, vehicle.getYRot(), 1 + speed * 6, drive)) {
            if (drive == SwVehicle.Drive.TRACKED) {
                keys = new Steering.Keys(false, false, error < 0, error > 0, speed > 0.08);
            } else if (straight(level, vehicle, state, vehicle.getYRot() + 180, 3, drive)) {
                state.reversing = 16;
                brake(vehicle, drive, speed);
                return;
            }
        }
        apply(vehicle, keys, drive, speed, keys.brake());
        if (expert && keys.forward() && !keys.brake() && Math.abs(error) < 6 && corner < 25 && left > 30) {
            SwVehicle.sprint(vehicle, true);
        }
        unstick(vehicle, state, keys);
    }

    /** Si en dos segundos no avanza ni gira, sale marcha atrás y busca otra ruta. */
    private static void unstick(Entity vehicle, State state, Steering.Keys keys) {
        if (state.mark == null) {
            state.mark = vehicle.position();
            state.markYaw = vehicle.getYRot();
            state.clock = 0;
            return;
        }
        if (++state.clock < 40) return;
        boolean still = horizontal(state.mark, vehicle.position()) < 1
                && Math.abs(Steering.wrap(vehicle.getYRot() - state.markYaw)) < 10;
        state.mark = null;
        if (!still) {
            state.jams = 0;
            return;
        }
        double radians = Math.toRadians(vehicle.getYRot());
        double ahead = (keys.back() ? -1 : 1) * (vehicle.getBbWidth() / 2 + 2);
        if (state.avoid.size() > 12) state.avoid.clear();
        state.avoid.add(RoutePlanner.key(vehicle.getX() - Math.sin(radians) * ahead,
                vehicle.getZ() + Math.cos(radians) * ahead));
        state.path.clear();
        state.side = -state.side;
        state.reversing = 20 + 10 * Math.min(3, ++state.jams);
    }

    /** Mantiene la ruta al destino al día. Devuelve false si no hay por dónde acercarse. */
    private static boolean follow(ServerLevel level, Entity vehicle, State state, Vec3 goal, SwVehicle.Drive drive) {
        Vec3 position = vehicle.position();
        if (state.goal == null || horizontal(state.goal, goal) > 4) {
            state.forget();
            state.goal = goal;
        }
        double passed = Math.max(2.5, vehicle.getBbWidth() / 2 + 1);
        // Pasa al punto siguiente al llegar, o antes si ya lo ve en línea recta (no recorta esquinas a ciegas).
        while (state.path.size() > 1) {
            double[] a = state.path.get(0), b = state.path.get(1);
            double off = Math.hypot(position.x - a[0], position.z - a[1]);
            if (off > 1.5 && !(off < passed * 2 && RoutePlanner.clear(terrain(level, vehicle, state, drive), position.x,
                    position.z, position.y, b[0], b[1], half(vehicle, state), vehicle.maxUpStep()))) break;
            state.path.remove(0);
        }
        state.age++;
        boolean done = state.path.size() == 1
                && Math.hypot(position.x - state.path.get(0)[0], position.z - state.path.get(0)[1]) < passed;
        boolean check = !state.path.isEmpty() && state.age % 15 == 0;
        if (check) {
            double[] next = state.path.get(0);
            double length = Math.hypot(next[0] - position.x, next[1] - position.z);
            double part = Math.min(1, 10 / Math.max(1, length));
            check = !RoutePlanner.clear(terrain(level, vehicle, state, drive), position.x, position.z, position.y,
                    position.x + (next[0] - position.x) * part, position.z + (next[1] - position.z) * part,
                    half(vehicle, state), vehicle.maxUpStep());
        }
        boolean empty = state.path.isEmpty();
        // Sin ruta reintenta cada 2 s; con ruta la renueva cada 8 s o si algo la corta.
        if (empty && (state.failed == 0 || state.age >= 40) || done || check && state.age >= 15 || state.age >= 160) {
            List<double[]> path = RoutePlanner.plan(terrain(level, vehicle, state, drive), position.x, position.y, position.z,
                    goal.x, goal.z, half(vehicle, state), vehicle.maxUpStep(),
                    Math.toRadians(vehicle.getYRot() + 90), state.avoid);
            state.age = 0;
            state.path.clear();
            state.path.addAll(path);
            state.failed = path.isEmpty() ? state.failed + 1 : 0;
            if (path.isEmpty() && state.failed % 4 == 0) state.avoid.clear();
        }
        return !state.path.isEmpty();
    }

    /** Medio ancho real: la caja de la entidad se queda corta en los carros. */
    private static final double MARGIN = 0.5;

    private static double half(Entity vehicle, State state) {
        double base = vehicle.getBbWidth() / 2;
        AABB hull = SwVehicle.hull(vehicle);
        if (hull != null) {
            double seen = Math.min(hull.getXsize(), hull.getZsize()) / 2;
            double value = Math.max(base, Math.min(base + 1, seen));
            state.half = state.half == 0 ? value : Math.min(state.half, value);
        }
        return Math.max(base, state.half) + MARGIN;
    }

    private static boolean straight(ServerLevel level, Entity vehicle, State state, float yaw, double length,
                                    SwVehicle.Drive drive) {
        double radians = Math.toRadians(yaw);
        double half = half(vehicle, state), far = half + length;
        return RoutePlanner.clear(terrain(level, vehicle, state, drive), vehicle.getX(), vehicle.getZ(), vehicle.getY(),
                vehicle.getX() - Math.sin(radians) * far, vehicle.getZ() + Math.cos(radians) * far,
                half, vehicle.maxUpStep());
    }

    /** Se reutiliza durante el tick: varias comprobaciones miran las mismas columnas. */
    private static RoutePlanner.Ground terrain(ServerLevel level, Entity vehicle, State state, SwVehicle.Drive drive) {
        if (state.terrain == null || state.terrainTick != vehicle.tickCount) {
            state.terrain = ground(level, vehicle, drive);
            state.terrainTick = vehicle.tickCount;
        }
        return state.terrain;
    }

    /** El terreno visto por el planificador: tierra firme o agua, y los demás vehículos como muros. */
    private static RoutePlanner.Ground ground(ServerLevel level, Entity vehicle, SwVehicle.Drive drive) {
        List<AABB> others = level.getEntitiesOfClass(Entity.class, vehicle.getBoundingBox().inflate(48, 8, 48),
                        e -> e != vehicle && SwVehicle.isVehicle(e)).stream()
                .map(e -> e.getBoundingBox().inflate(0.5)).toList();
        Map<Long, Double> cache = new HashMap<>();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        return (x, z, from) -> {
            for (AABB box : others) {
                if (x > box.minX && x < box.maxX && z > box.minZ && z < box.maxZ) return Double.NaN;
            }
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z), by = (int) Math.floor(from + 3);
            long key = BlockPos.asLong(bx, by, bz);
            Double known = cache.get(key);
            if (known != null) return known;
            double top = Double.NaN;
            at.set(bx, by, bz);
            if (level.isLoaded(at)) {
                for (int depth = 0; depth < 9; depth++, at.move(0, -1, 0)) {
                    var block = level.getBlockState(at);
                    var shape = block.getCollisionShape(level, at);
                    if (!level.getFluidState(at).isEmpty()) {
                        if (drive == SwVehicle.Drive.SHIP) top = at.getY() + 1;
                        break;
                    }
                    if (!shape.isEmpty()) {
                        if (drive != SwVehicle.Drive.SHIP) top = at.getY() + shape.max(Direction.Axis.Y);
                        break;
                    }
                }
            }
            cache.put(key, top);
            return top;
        };
    }

    private static void brake(Entity vehicle, SwVehicle.Drive drive, double speed) {
        // La lancha no tiene freno: invierte el motor.
        boolean ship = drive == SwVehicle.Drive.SHIP;
        SwVehicle.controls(vehicle, false, ship && speed > 0.12, false, false, !ship && speed > 0.03, false);
    }

    private static void apply(Entity vehicle, Steering.Keys keys, SwVehicle.Drive drive, double speed, boolean brake) {
        boolean back = keys.back() || brake && drive == SwVehicle.Drive.SHIP && speed > 0.12;
        SwVehicle.controls(vehicle, keys.forward() && !brake, back, keys.left(), keys.right(), brake, false);
    }

    private static boolean blockedAhead(Entity vehicle, double speed) {
        double radians = Math.toRadians(vehicle.getYRot());
        Vec3 forward = new Vec3(-Math.sin(radians), 0, Math.cos(radians));
        double half = vehicle.getBbWidth() / 2;
        Vec3 from = vehicle.position().add(0, 0.8, 0);
        Vec3 to = from.add(forward.scale(half + 2 + speed * 12));
        return !vehicle.level().getEntities(vehicle, new AABB(from, to).inflate(half + 1),
                e -> (e instanceof LivingEntity living && living.isAlive() && SoldierEntity.isFriendly(living)
                        && !e.isPassenger() || SwVehicle.isVehicle(e))
                        && e.getBoundingBox().inflate(half * 0.7).clip(from, to).isPresent()).isEmpty();
    }

    // ---- Aire ----

    private static double floorAt(net.minecraft.world.level.Level level, double x, double z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING, (int) Math.floor(x), (int) Math.floor(z));
    }

    private static double height(net.minecraft.world.level.Level level, Entity e) {
        return e.getY() - floorAt(level, e.getX(), e.getZ());
    }

    /** La cota más alta bajo el vehículo y por delante, hasta reach bloques. */
    private static double terrain(ServerLevel level, Entity vehicle, double reach) {
        double radians = Math.toRadians(vehicle.getYRot());
        double top = floorAt(level, vehicle.getX(), vehicle.getZ());
        for (double d = 8; d <= reach; d += 8) {
            double x = vehicle.getX() - Math.sin(radians) * d, z = vehicle.getZ() + Math.cos(radians) * d;
            if (level.isLoaded(BlockPos.containing(x, vehicle.getY(), z))) top = Math.max(top, floorAt(level, x, z));
        }
        return top;
    }

    /** A dónde ir en el aire: blanco fijado, orden o puesto. Cumple las órdenes al pasar cerca. */
    private static Vec3 airGoal(SoldierEntity soldier, Entity vehicle, double arrive) {
        LivingEntity forced = soldier.forced();
        if (forced != null) return forced.position();
        Vec3 goal = soldier.destination();
        if (goal != null) {
            if (horizontal(vehicle.position(), goal) < arrive) soldier.reached();
            return goal;
        }
        return soldier.post() != null ? soldier.post() : vehicle.position();
    }

    private static void helicopter(ServerLevel level, SoldierEntity soldier, Entity vehicle, State state,
                                   LivingEntity threat) {
        Vec3 goal = airGoal(soldier, vehicle, 6);
        boolean attack = threat != null && !soldier.pureMove() && !state.landing;
        // En reposo y sin enemigos se queda posado.
        if (vehicle.onGround() && !attack && !state.landing && soldier.destination() == null
                && soldier.forced() == null) {
            SwVehicle.controls(vehicle, false, false, false, false, false, SwVehicle.power(vehicle) > 0.001F);
            return;
        }
        if (state.landing && vehicle.onGround()) {
            SwVehicle.controls(vehicle, false, false, false, false, false, true);
            if (SwVehicle.power(vehicle) < 0.03F) land(soldier, vehicle);
            return;
        }
        Vec3 position = vehicle.position();
        Vec3 velocity = vehicle.getDeltaMovement();
        double ground = terrain(level, vehicle, 32);
        double altitude = ground + 18;
        Vec3 look = attack ? threat.position() : goal;
        double distance = horizontal(position, look);
        float yaw = distance > 2 ? Steering.yawTo(look.x - position.x, look.z - position.z) : vehicle.getYRot();
        float error = Steering.wrap(yaw - vehicle.getYRot());
        double wanted = attack ? Steering.clamp((distance - 40) * 0.02, -0.4, 0.6)
                : Math.abs(error) < 45 ? Math.min(0.9, distance * 0.025) : 0;
        double radians = Math.toRadians(vehicle.getYRot());
        double speed = -Math.sin(radians) * velocity.x + Math.cos(radians) * velocity.z;
        float pitch = Steering.clamp((wanted - speed) * 45, -18, 20);
        // Con armas fijas al morro, inclina el aparato hacia el blanco para hacer la pasada.
        if (attack && SwVehicle.turretSeat(vehicle) != 0 && Math.abs(error) < 12 && distance > 22 && distance < 70) {
            pitch = Steering.clamp(Steering.pitchTo(threat.getY() - vehicle.getY(), distance), 0, 30);
        }
        if (state.landing) {
            altitude = floorAt(level, position.x, position.z) - 2;
            pitch = Steering.clamp(-speed * 45, -12, 12);
        }
        if (vehicle.onGround()) pitch = 0;
        else {
            vehicle.setYRot(Steering.approach(vehicle.getYRot(), yaw, 3.5F));
            vehicle.setXRot(Steering.approach(vehicle.getXRot(), pitch, 2.0F));
            SwVehicle.setRoll(vehicle, SwVehicle.roll(vehicle) * 0.7F);
        }
        double climb = Steering.clamp((altitude - position.y) * 0.04, state.landing ? -0.18 : -0.35, 0.35);
        boolean starting = SwVehicle.power(vehicle) < 0.045F && !state.landing;
        boolean up = starting || velocity.y < climb - 0.03;
        boolean less = !up && velocity.y > climb + 0.05;
        boolean down = !up && velocity.y > climb + 0.25;
        SwVehicle.controls(vehicle, up, less, false, false, false, down);
    }

    private static void plane(ServerLevel level, SoldierEntity soldier, Entity vehicle, State state,
                              LivingEntity threat, boolean tom) {
        Vec3 position = vehicle.position();
        Vec3 velocity = vehicle.getDeltaMovement();
        double speed = velocity.length();
        boolean ordered = soldier.destination() != null || soldier.forced() != null || threat != null;
        if (vehicle.onGround()) {
            state.egress = 0;
            if (state.landing) {
                SwVehicle.controls(vehicle, false, false, false, false, false, true);
                if (tom) SwVehicle.setPower(vehicle, 0);
                if (velocity.horizontalDistance() < 0.1) land(soldier, vehicle);
                return;
            }
            if (!ordered) {
                SwVehicle.controls(vehicle, false, false, false, false, false, true);
                if (tom) SwVehicle.setPower(vehicle, 0);
                return;
            }
            // Despegue: recto por donde esté apuntando hasta coger velocidad.
            SwVehicle.controls(vehicle, true, false, false, false, false, false);
            if (tom) SwVehicle.setPower(vehicle, Math.min(1.6F, SwVehicle.power(vehicle) + 0.02F));
            if (speed > 0.8) vehicle.setXRot(Steering.approach(vehicle.getXRot(), -14, 2));
            return;
        }

        double above = position.y - floorAt(level, position.x, position.z);
        double safeAltitude = terrain(level, vehicle, 64) + 40;
        boolean gunship = BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getPath().equals("ac_130h");
        Vec3 goal = airGoal(soldier, vehicle, 40);
        float yaw;
        float pitch = Steering.clamp((position.y - safeAltitude) * 1.2, -20, 14); // positivo baja
        float power = 1.1F;

        if (state.landing) {
            yaw = vehicle.getYRot();
            pitch = above > 12 ? 8 : above > 4 ? 3 : 1;
            power = speed > 0.7 ? 0.05F : 0.45F;
        } else if (threat != null && !soldier.pureMove() && !gunship) {
            double distance = horizontal(position, threat.position());
            float toTarget = Steering.yawTo(threat.getX() - position.x, threat.getZ() - position.z);
            boolean bomber = SwVehicle.weapons(vehicle, 0).stream()
                    .skip(Math.max(0, SwVehicle.selected(vehicle, 0))).findFirst()
                    .map(w -> w.contains("Bomb")).orElse(false);
            if (state.egress > 0) {
                state.egress--;
                yaw = vehicle.getYRot();
                pitch = Steering.clamp((position.y - safeAltitude - 10) * 1.2, -25, 5);
            } else {
                yaw = toTarget;
                boolean lined = Math.abs(Steering.wrap(toTarget - vehicle.getYRot())) < 20;
                if (!bomber && lined && distance < 110) {
                    pitch = Steering.clamp(Steering.pitchTo(threat.getY() + 1 - vehicle.getEyeY(), distance), -5, 32);
                }
                // Rompe la pasada antes de estrellarse o de quedarse encima sin ángulo.
                if (distance < (bomber ? 8 : 35) || above < 16 && pitch > 0) state.egress = 90;
            }
        } else {
            // Vuela al destino y, al llegar, da vueltas alrededor.
            Vec3 center = threat != null && gunship ? threat.position() : goal;
            double radius = gunship ? 55 : 60;
            double distance = horizontal(position, center);
            float toCenter = Steering.yawTo(center.x - position.x, center.z - position.z);
            yaw = distance > radius * 1.6 ? toCenter
                    : toCenter - 90 + Steering.clamp((distance - radius) * 1.5, -60, 60);
        }
        if (!state.landing && above < 14) pitch = Math.min(pitch, -15);

        float before = vehicle.getYRot();
        vehicle.setYRot(Steering.approach(before, yaw, 3));
        vehicle.setXRot(Steering.approach(vehicle.getXRot(), pitch, 2));
        float bank = Steering.clamp(Steering.wrap(vehicle.getYRot() - before) * 12, -35, 35);
        SwVehicle.setRoll(vehicle, SwVehicle.roll(vehicle) * 0.85F + bank * 0.15F);
        float current = SwVehicle.power(vehicle);
        if (tom) {
            SwVehicle.controls(vehicle, false, false, false, false, false, false);
            SwVehicle.setPower(vehicle, current + Steering.clamp(power - current, -0.02, 0.02));
        } else {
            SwVehicle.controls(vehicle, current < power, current > power + 0.2F, false, false, false, false);
            SwVehicle.gearUp(vehicle, !state.landing && above > 14);
        }
    }

    private static void airship(ServerLevel level, SoldierEntity soldier, Entity vehicle, State state,
                                LivingEntity threat) {
        Vec3 position = vehicle.position();
        boolean ordered = soldier.destination() != null || soldier.forced() != null || threat != null;
        if (state.landing && vehicle.onGround()) {
            land(soldier, vehicle);
            return;
        }
        if (vehicle.onGround() && !ordered) {
            SwVehicle.controls(vehicle, false, false, false, false, false, false);
            return;
        }
        Vec3 goal = airGoal(soldier, vehicle, 8);
        Vec3 look = threat != null && !soldier.pureMove() ? threat.position() : goal;
        double distance = horizontal(position, look);
        float error = distance > 4
                ? Steering.wrap(Steering.yawTo(look.x - position.x, look.z - position.z) - vehicle.getYRot()) : 0;
        float turnRate = Steering.wrap(vehicle.getYRot() - state.lastShipYaw);
        state.lastShipYaw = vehicle.getYRot();
        float e = error - turnRate * 8;
        double altitude = state.landing ? floorAt(level, position.x, position.z) - 3 : terrain(level, vehicle, 32) + 28;
        double climb = altitude - position.y - vehicle.getDeltaMovement().y * 30;
        double speed = vehicle.getDeltaMovement().horizontalDistance();
        boolean forward = !state.landing && distance > 5 && Math.abs(error) < 50 && speed < distance * 0.02;
        boolean back = state.landing && speed > 0.05 || distance <= 5 && speed > 0.1;
        SwVehicle.controls(vehicle, forward, back, e < -4, e > 4, climb > 2, climb < -2);
    }

    private static void land(SoldierEntity soldier, Entity vehicle) {
        for (Entity e : List.copyOf(vehicle.getPassengers())) {
            if (e instanceof SoldierEntity s) {
                s.vehicleState().landing = false;
                if (s != soldier) leave(s);
            }
        }
        leave(soldier);
    }

    private static double horizontal(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }
}
