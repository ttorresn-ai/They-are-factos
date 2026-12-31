package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.UnitKind;
import com.ejemplo.rtscolony.sbw.SwBridge;
import com.ejemplo.rtscolony.sbw.SwPilot;
import com.ejemplo.rtscolony.sbw.SwVehicle;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/** Crear tropas y darles órdenes. */
public final class Army {
    private Army() {}

    public static boolean hasGuns() {
        return ModList.get().isLoaded("tacz");
    }

    /** Crea la unidad; si hay punto de reunión, camina hasta él. Devuelve null si no se pudo. */
    public static UUID spawn(ServerLevel level, UUID owner, BlockPos pos, UnitKind kind, BlockPos rally) {
        if (kind.gun != null && !hasGuns()) return null;
        SoldierEntity soldier = RtsColony.SOLDIER.get().create(level);
        if (soldier == null) return null;
        soldier.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0, 0);
        if (!soldier.setup(owner, kind, pos) || !level.addFreshEntity(soldier)) return null;
        if (rally != null) { // un poco repartidos para no amontonarse
            var random = soldier.getRandom();
            soldier.orderMove(Vec3.atBottomCenterOf(rally.above()).add(random.nextInt(5) - 2, 0, random.nextInt(5) - 2),
                    true, false, false);
        }
        return soldier.getUUID();
    }

    private static List<SoldierEntity> mine(ServerPlayer player, List<UUID> ids) {
        return ids.stream().map(player.serverLevel()::getEntity)
                .filter(e -> e instanceof SoldierEntity s && s.isAlive() && player.getUUID().equals(s.getOwnerUUID()))
                .map(e -> (SoldierEntity) e).toList();
    }

    /** El asiento del soldado que hace de conductor: el primero ocupado por uno. */
    private static int firstCrewSeat(Entity vehicle) {
        for (int i = 0; i < SwVehicle.seats(vehicle); i++) {
            if (SwVehicle.passenger(vehicle, i) instanceof SoldierEntity) return i;
        }
        return -1;
    }

    /** Añade a los conductores de los vehículos donde vaya alguno de los elegidos. */
    private static List<SoldierEntity> withDrivers(List<SoldierEntity> troops) {
        var all = new LinkedHashSet<>(troops);
        for (SoldierEntity s : troops) {
            if (s.isPassenger() && SwVehicle.isVehicle(s.getVehicle())
                    && SwVehicle.passenger(s.getVehicle(), 0) instanceof SoldierEntity driver
                    && s.getOwnerUUID().equals(driver.getOwnerUUID())) {
                all.add(driver);
            }
        }
        return new ArrayList<>(all);
    }

    private static boolean canCrew(SoldierEntity s) {
        return !s.isPassenger() && !s.kind().isMachine() && s.kind() != UnitKind.DOG && s.kind() != UnitKind.BOMB_DOG;
    }

    /** Con todos montados, desembarca; si no, los de a pie suben. Devuelve el mensaje para el jugador. */
    public static String toggleBoard(ServerPlayer player, List<UUID> ids) {
        if (!SwBridge.available()) return "Hace falta Superb Warfare";
        List<SoldierEntity> troops = mine(player, ids);
        if (troops.isEmpty()) return "No hay tropas elegidas";
        List<SoldierEntity> walking = troops.stream().filter(Army::canCrew).toList();
        if (walking.isEmpty()) {
            List<SoldierEntity> riding = troops.stream().filter(SoldierEntity::isPassenger).toList();
            riding.forEach(SwPilot::disembark);
            return riding.isEmpty() ? "Esas unidades no pueden tripular" : "Desembarcando";
        }
        return board(player, walking, null);
    }

    /** Sube a los elegidos al vehículo indicado (clic sobre él). */
    public static boolean boardInto(ServerPlayer player, List<UUID> ids, Entity vehicle) {
        List<SoldierEntity> walking = mine(player, ids).stream().filter(Army::canCrew).toList();
        if (walking.isEmpty()) return false;
        player.displayClientMessage(net.minecraft.network.chat.Component.literal(board(player, walking, vehicle)), true);
        return true;
    }

    /** Sin ocupantes ajenos. */
    private static boolean usable(ServerPlayer player, Entity vehicle) {
        return vehicle.getPassengers().stream().allMatch(p -> p == player
                || p instanceof SoldierEntity s && player.getUUID().equals(s.getOwnerUUID()));
    }

    private static String board(ServerPlayer player, List<SoldierEntity> troops, Entity chosen) {
        ServerLevel level = player.serverLevel();
        Vec3 center = Vec3.ZERO;
        for (SoldierEntity s : troops) center = center.add(s.position());
        center = center.scale(1.0 / troops.size());
        Vec3 from = center;
        var box = new net.minecraft.world.phys.AABB(center, center).inflate(64);
        List<Entity> found = chosen != null ? List.of(chosen) : SwBridge.vehicles(level, box).stream()
                .sorted(java.util.Comparator.comparingDouble(v -> v.distanceToSqr(from))).toList();

        // Plazas libres útiles de cada vehículo, descontando a los que ya van de camino.
        Map<UUID, Integer> coming = new HashMap<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof SoldierEntity s && s.boarding() != null && !troops.contains(s)) {
                coming.merge(s.boarding(), 1, Integer::sum);
            }
        }
        List<SoldierEntity> waiting = new ArrayList<>(troops);
        int towers = 0, boarded = 0;
        // Primero los Conductores: uno por cada coche, carro o lancha que no tenga ya el suyo.
        for (Entity vehicle : found) {
            if (SwVehicle.isWreck(vehicle) || !SwVehicle.isSurface(vehicle) || !usable(player, vehicle)
                    || vehicle.getPassengers().size() >= SwVehicle.seats(vehicle)
                    || vehicle.getPassengers().stream()
                            .anyMatch(p -> p instanceof SoldierEntity s && s.kind() == UnitKind.DRIVER)) continue;
            boolean taken = false;
            for (var e : level.getAllEntities()) {
                if (e instanceof SoldierEntity s && s.kind() == UnitKind.DRIVER && !troops.contains(s)
                        && vehicle.getUUID().equals(s.boarding())) taken = true;
            }
            SoldierEntity driver = waiting.stream().filter(s -> s.kind() == UnitKind.DRIVER)
                    .min(java.util.Comparator.comparingDouble(s -> s.distanceToSqr(vehicle))).orElse(null);
            if (taken || driver == null) continue;
            waiting.remove(driver);
            driver.orderBoard(vehicle);
            coming.merge(vehicle.getUUID(), 1, Integer::sum);
            boarded++;
        }
        for (Entity vehicle : found) {
            if (SwVehicle.isWreck(vehicle)) continue;
            if (SwVehicle.isAutoTurret(vehicle)) {
                SwVehicle.activate(vehicle, player.getUUID());
                towers++;
                continue;
            }
            if (!usable(player, vehicle)) continue;
            int seats = SwVehicle.seats(vehicle);
            int useful = 1;
            for (int i = 1; i < seats; i++) if (!SwVehicle.weapons(vehicle, i).isEmpty()) useful++;
            // Los transportes sin armas, o el vehículo elegido a dedo, se llenan enteros.
            if (chosen != null || useful == 1 && SwVehicle.weapons(vehicle, 0).isEmpty()) useful = seats;
            int free = Math.min(useful, seats) - vehicle.getPassengers().size() - coming.getOrDefault(vehicle.getUUID(), 0);
            while (free-- > 0 && !waiting.isEmpty()) {
                SoldierEntity next = waiting.stream()
                        .min(java.util.Comparator.comparingDouble(s -> s.distanceToSqr(vehicle))).orElseThrow();
                waiting.remove(next);
                next.orderBoard(vehicle);
                boarded++;
            }
            if (waiting.isEmpty()) break;
        }
        if (boarded > 0) return "A los vehículos: " + boarded + (waiting.isEmpty() ? "" : " (sin sitio: " + waiting.size() + ")");
        return towers > 0 ? "Torres activadas: " + towers : "No hay vehículos libres a menos de 64 bloques";
    }

    /** Pasa munición del inventario del jugador a los vehículos de las tropas elegidas. */
    public static String resupply(ServerPlayer player, List<UUID> ids) {
        List<Entity> vehicles = mine(player, ids).stream().map(Entity::getVehicle)
                .filter(v -> v != null && SwVehicle.isVehicle(v)).distinct().toList();
        if (vehicles.isEmpty()) return "Elige tropas montadas";
        int moved = 0;
        for (Entity v : vehicles) moved += SwVehicle.load(v, player.getInventory().items);
        return moved > 0 ? "Munición cargada: " + moved : "No llevas munición para esos vehículos";
    }

    public static boolean attack(ServerPlayer player, List<UUID> ids, LivingEntity target, boolean queue) {
        List<SoldierEntity> troops = withDrivers(mine(player, ids));
        troops.forEach(s -> s.orderAttack(target, queue));
        return !troops.isEmpty();
    }

    public static boolean hunt(ServerPlayer player, List<UUID> ids, int dot, Vec3 at, boolean queue) {
        List<SoldierEntity> troops = withDrivers(mine(player, ids));
        troops.forEach(s -> s.orderHunt(dot, at, queue));
        return !troops.isEmpty();
    }

    public static void stop(ServerPlayer player, List<UUID> ids, boolean hold) {
        withDrivers(mine(player, ids)).forEach(s -> s.orderStop(hold));
    }

    /** El soldado vuelve a la vida civil. */
    public static void dismiss(ServerPlayer player, List<UUID> ids) {
        var colony = com.ejemplo.rtscolony.Colony.get(player.server.overworld());
        for (SoldierEntity s : mine(player, ids)) {
            colony.discharge(s.getUUID());
            if (s.isPassenger()) SwPilot.disembark(s);
            s.discard();
        }
    }

    /**
     * Manda a las tropas elegidas a atrincherarse en el edificio de esa columna. Las que no caben o
     * no pueden entrar marchan normal. Devuelve false si ahí no se puede atrincherar nadie.
     */
    public static boolean garrison(ServerPlayer player, List<UUID> ids, BlockPos column, BlockPos ground, boolean queue) {
        var shelter = com.ejemplo.rtscolony.Colony.get(player.server.overworld()).shelter(column);
        if (shelter == null) return false;
        List<SoldierEntity> troops = mine(player, ids);
        int used = 0; // plazas ocupadas o reservadas por tropas que no están en esta orden
        for (var e : player.serverLevel().getAllEntities()) {
            if (e instanceof SoldierEntity s && s.isAlive() && shelter.from().equals(s.shelterPos())
                    && !troops.contains(s)) {
                used += s.kind().supply();
            }
        }
        List<UUID> rest = new java.util.ArrayList<>();
        boolean any = false;
        for (SoldierEntity s : troops) {
            if (s.canGarrison() && used + s.kind().supply() <= shelter.slots()) {
                used += s.kind().supply();
                any = true;
                if (!shelter.from().equals(s.shelterPos())) s.orderGarrison(shelter);
            } else {
                rest.add(s.getUUID());
            }
        }
        if (!any) {
            if (!troops.isEmpty()) {
                player.displayClientMessage(net.minecraft.network.chat.Component.literal(
                        "No caben o no pueden atrincherarse"), true);
            }
            return false;
        }
        if (!rest.isEmpty()) order(player, rest, ground, false, false, queue);
        return true;
    }

    public static void posture(ServerPlayer player, List<UUID> ids, int value) {
        mine(player, ids).forEach(s -> s.setPosture(value));
    }

    /** Altura de referencia para un destino sin cargar: la media de las tropas elegidas. */
    public static BlockPos groundFor(ServerPlayer player, List<UUID> ids, BlockPos column) {
        double y = mine(player, ids).stream().mapToDouble(SoldierEntity::getY).average().orElse(player.getY());
        return column.atY((int) Math.floor(y) - 1);
    }

    public static final int BLOCK = 0, LINE = 1, COLUMN = 2, SPREAD = 3, WEDGE = 4, CIRCLE = 5, TACTICAL = 6;

    /** Cambiar de formación sin ir a otro sitio: se reordenan alrededor de su centro. */
    public static void reform(ServerPlayer player, List<UUID> ids, int formation) {
        // Los que van en vehículos no se recolocan.
        List<SoldierEntity> troops = mine(player, ids).stream()
                .filter(s -> !s.isPassenger() || !SwVehicle.isVehicle(s.getVehicle())).toList();
        if (troops.size() < 2) return;
        Vec3 center = Vec3.ZERO;
        for (SoldierEntity s : troops) center = center.add(s.position());
        center = center.scale(1.0 / troops.size());
        // Sin destino, el frente mira al enemigo más cercano; si no hay, hacia donde mira el jugador.
        Vec3 from = center;
        Vec3 facing = player.serverLevel().getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                        new net.minecraft.world.phys.AABB(from, from).inflate(48, 16, 48),
                        m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive()).stream()
                .map(m -> m.position().subtract(from))
                .min(java.util.Comparator.comparingDouble(Vec3::lengthSqr))
                .orElse(Vec3.directionFromRotation(0, player.getYRot()));
        place(troops, center, center, facing, false, false, false, formation);
    }

    public static boolean order(ServerPlayer player, List<UUID> ids, BlockPos ground, boolean attack, boolean patrol, boolean queue) {
        return order(player, ids, ground, attack, patrol, queue, BLOCK);
    }

    /** Marcha en formación, mirando hacia el destino. */
    public static boolean order(ServerPlayer player, List<UUID> ids, BlockPos ground, boolean attack, boolean patrol,
            boolean queue, int formation) {
        List<SoldierEntity> selected = withDrivers(mine(player, ids));
        if (selected.isEmpty()) return false;
        Vec3 target = Vec3.atBottomCenterOf(ground.above());
        // Los vehículos forman aparte, con hueco para maniobrar; los pasajeros van con su conductor.
        List<SoldierEntity> drivers = selected.stream()
                .filter(s -> s.isPassenger() && s.getVehicle().getPassengers().size() > 0
                        && SwVehicle.isVehicle(s.getVehicle()) && SwVehicle.seatOf(s.getVehicle(), s) == firstCrewSeat(s.getVehicle()))
                .toList();
        for (int i = 0; i < drivers.size(); i++) {
            double right = (i % 4 - (Math.min(4, drivers.size()) - 1) / 2.0) * 9.0;
            drivers.get(i).orderMove(target.add(right, 0, (i / 4) * 9.0), attack, patrol, queue);
            drivers.get(i).pace(1);
        }
        List<SoldierEntity> troops = selected.stream()
                .filter(s -> !s.isPassenger() || !SwVehicle.isVehicle(s.getVehicle())).toList();
        if (troops.isEmpty()) return true;
        Vec3 center = Vec3.ZERO;
        for (SoldierEntity s : troops) center = center.add(s.position());
        center = center.scale(1.0 / troops.size());
        place(troops, center, target, target.subtract(center), attack, patrol, queue, formation);
        return true;
    }

    private static void place(List<SoldierEntity> troops, Vec3 center, Vec3 target, Vec3 facing, boolean attack,
            boolean patrol, boolean queue, int formation) {
        Vec3 forward = facing.multiply(1, 0, 1);
        forward = forward.lengthSqr() < 0.01 ? new Vec3(0, 0, 1) : forward.normalize();
        Vec3 side = new Vec3(-forward.z, 0, forward.x);
        int width = switch (formation) {
            case LINE -> Math.min(16, troops.size());
            case COLUMN -> 2;
            default -> (int) Math.ceil(Math.sqrt(troops.size() * 2.0));
        };
        double gap = formation == SPREAD ? 4 : 2;
        double slowest = troops.stream().mapToDouble(s -> s.getAttributeValue(
                net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED)).min().orElse(0.3);
        // Escudos y cuerpo a cuerpo delante, tiradores detrás y apoyo al fondo.
        List<SoldierEntity> sorted = troops.stream()
                .sorted(java.util.Comparator.<SoldierEntity>comparingInt(s -> s.kind().role())
                        .thenComparingDouble(SoldierEntity::range)).toList();
        // Táctica: cada puesto ocupa sus propias filas, centradas.
        int frontage = Math.max(4, Math.min(12, (int) Math.ceil(Math.sqrt(sorted.size() * 3.0))));
        double[][] spots = new double[sorted.size()][];
        double depth = 0;
        for (int start = 0; start < sorted.size();) {
            int end = start;
            while (end < sorted.size() && sorted.get(end).kind().role() == sorted.get(start).kind().role()) end++;
            for (int i = start; i < end; i += frontage) {
                int inRow = Math.min(frontage, end - i);
                for (int k = 0; k < inRow; k++) spots[i + k] = new double[] {(k - (inRow - 1) / 2.0) * 2, depth};
                depth += 2;
            }
            depth += 1; // un hueco entre líneas
            start = end;
        }
        for (int i = 0; i < sorted.size(); i++) {
            double right = (i % width - (Math.min(width, sorted.size()) - 1) / 2.0) * gap;
            double back = (i / width) * gap;
            SoldierEntity s = sorted.get(i);
            if (formation == TACTICAL) {
                right = spots[i][0];
                back = spots[i][1] - (depth - 3) / 2; // el grupo queda centrado en el destino
            } else if (formation == WEDGE) { // punta delante, cada fila una más ancha
                int row = (int) ((Math.sqrt(8 * i + 1) - 1) / 2);
                right = (i - row * (row + 1) / 2 - row / 2.0) * gap;
                back = row * gap;
            } else if (formation == CIRCLE) {
                double angle = 2 * Math.PI * i / sorted.size();
                double radius = Math.max(2, sorted.size() * gap / (2 * Math.PI));
                right = Math.cos(angle) * radius;
                back = Math.sin(angle) * radius;
            }
            s.orderMove(target.add(side.scale(right)).subtract(forward.scale(back)), attack, patrol, queue);
            s.pace(slowest / s.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.MOVEMENT_SPEED));
        }
    }
}
