package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.Rutas;
import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.Ruins;
import com.ejemplo.rtscolony.RutaPatrulla;
import com.ejemplo.rtscolony.TroopNet;
import com.ejemplo.rtscolony.UnitKind;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.Vec3;

/**
 * Unidades lejos de todo jugador: se retiran del mundo y siguen como datos (marchan, patrullan, exploran
 * y asaltan edificios infestados) sin cargar ni generar chunks. Solo pisan terreno ya generado. Al
 * acercarse un jugador vuelven a ser entidades.
 */
public final class VirtualArmy extends SavedData {
    private static final int STANCE = 6; // lo que ve el cliente en una unidad virtual

    private static final class Unit {
        UUID owner;
        UnitKind kind;
        CompoundTag entity;
        Vec3 pos;
        RutaPatrulla patrol;
        final List<Vec3> route = new ArrayList<>();
        boolean attack, hold, moved, rearguard;
        float health, maxHealth;
        int posture;
    }

    private final Map<UUID, Unit> units = new LinkedHashMap<>();
    // Consultas al disco; no se guardan.
    private final Map<Long, CompletableFuture<Boolean>> pending = new HashMap<>();
    private final Map<Long, Long> missing = new HashMap<>(); // chunk -> cuándo volver a mirar

    public static VirtualArmy get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(VirtualArmy::new, VirtualArmy::load), "rtscolony_virtual");
    }

    // ---------- Ciclo ----------

    public void tick(ServerLevel level) {
        long time = level.getGameTime();
        if (time % 10 != 0) return;
        double far = Math.max(48, (level.getServer().getPlayerList().getSimulationDistance() - 1) * 16);
        materialize(level, far - 16);
        virtualize(level, far);
        if (time % 20 == 0 && !units.isEmpty()) {
            for (var entry : List.copyOf(units.entrySet())) simulate(level, entry.getKey(), entry.getValue());
            setDirty();
        }
    }

    private static boolean playerNear(ServerLevel level, Vec3 at, double range) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - at.x, dz = p.getZ() - at.z;
            if (dx * dx + dz * dz <= range * range) return true;
        }
        return false;
    }

    private void virtualize(ServerLevel level, double far) {
        List<SoldierEntity> leaving = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            // Las guarnecidas se quedan en su edificio.
            if (e instanceof SoldierEntity s && s.isAlive() && s.getOwnerUUID() != null && s.shelterPos() == null
                    // Las tripulaciones (y las que van a subir) siguen siendo entidades.
                    && !s.isPassenger() && s.boarding() == null
                    && !playerNear(level, s.position(), far)) {
                leaving.add(s);
            }
        }
        for (SoldierEntity s : leaving) {
            Unit u = new Unit();
            u.owner = s.getOwnerUUID();
            u.kind = s.kind();
            u.pos = s.position();
            u.health = s.getHealth();
            u.maxHealth = s.getMaxHealth();
            u.posture = s.posture();
            u.rearguard = s.rearguard();
            u.patrol = s.patrolRoute();
            if (u.patrol == null) u.route.addAll(s.route());
            u.attack = s.attacking();
            u.hold = s.holding();
            u.entity = new CompoundTag();
            s.saveWithoutId(u.entity);
            units.put(s.getUUID(), u);
            s.transferring = true; // sigue ocupando su plaza
            s.discard();
            setDirty();
        }
    }

    private void materialize(ServerLevel level, double near) {
        for (var entry : List.copyOf(units.entrySet())) {
            Unit u = entry.getValue();
            BlockPos at = BlockPos.containing(u.pos);
            if (!playerNear(level, u.pos, near) || !level.isPositionEntityTicking(at)
                    || !level.areEntitiesLoaded(ChunkPos.asLong(at))) continue;
            if (level.getEntity(entry.getKey()) == null) {
                SoldierEntity s = build(level, u);
                if (s == null) continue;
                level.addFreshEntity(s);
                s.setRearguard(u.rearguard);
                if (u.patrol != null) {
                    s.restorePatrol(u.patrol);
                } else {
                    s.orderStop(u.hold);
                    for (int i = 0; i < u.route.size(); i++) {
                        s.orderMove(u.route.get(i), u.attack, false, i > 0);
                    }
                }
            }
            units.remove(entry.getKey());
            setDirty();
        }
    }

    /** La entidad que corresponde a esos datos, aún sin añadir al mundo. El chunk debe estar cargado. */
    private static SoldierEntity build(ServerLevel level, Unit u) {
        SoldierEntity s = RtsColony.SOLDIER.get().create(level);
        if (s == null) return null;
        s.load(u.entity);
        double y = u.moved ? level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (int) Math.floor(u.pos.x), (int) Math.floor(u.pos.z)) : u.pos.y;
        s.moveTo(u.pos.x, y, u.pos.z, s.getYRot(), 0);
        s.setHealth(Math.max(1, u.health));
        s.setPosture(u.posture);
        return s;
    }

    /** Saca una unidad para que el jugador la controle; carga su chunk, que ya estaba generado. */
    SoldierEntity take(ServerPlayer player, UUID id) {
        Unit u = units.get(id);
        if (u == null || !u.owner.equals(player.getUUID())) return null;
        ServerLevel level = player.serverLevel();
        ChunkPos chunk = new ChunkPos(BlockPos.containing(u.pos));
        level.getChunk(chunk.x, chunk.z);
        SoldierEntity s = build(level, u);
        if (s != null) {
            units.remove(id);
            setDirty();
        }
        return s;
    }

    // ---------- Simulación ----------

    private void simulate(ServerLevel level, UUID id, Unit u) {
        // Un segundo de marcha.
        if (!u.hold) {
            if (u.patrol != null && u.patrol.puntos().size() > 1 && u.route.isEmpty()) {
                u.route.add(toVec(u.patrol.actual()));
            }
            if (!u.route.isEmpty()) {
                double speed = switch (u.kind) {
                    case SENTRY -> 2;
                    case COLOSSUS, MORTAR -> 3;
                    case SCOUT, DOG, BOMB_DOG, DRONE -> 5.5;
                    default -> 4;
                };
                Vec3 goal = u.route.get(0);
                Vec3 way = goal.subtract(u.pos).multiply(1, 0, 1);
                Vec3 next = way.length() <= speed ? new Vec3(goal.x, u.pos.y, goal.z)
                        : u.pos.add(way.normalize().scale(speed));
                // Los exploradores pueden adentrarse en terreno que aún no existe (señales del radar).
                if (u.kind == UnitKind.SCOUT || generated(level, next)) {
                    u.pos = next;
                    u.moved = true;
                    if (way.length() <= speed) {
                        u.route.remove(0);
                        if (u.patrol != null) u.patrol = u.patrol.avanzar();
                    }
                }
            }
        }
        Ruins ruins = Ruins.get(level);
        ruins.scout(level, u.pos.x, u.pos.z);
        // Asalto: en defensiva se retira del combate con menos del 30 % de vida.
        if (u.posture == 2 || u.posture == 1 && u.health < u.maxHealth * 0.3F) return;
        boolean support = u.kind.attack == UnitKind.Attack.HEAL || u.kind.attack == UnitKind.Attack.REPAIR
                || u.kind.attack == UnitKind.Attack.BUFF || u.kind.attack == UnitKind.Attack.BOMB;
        if (support) return;
        int dps = u.kind.attack == UnitKind.Attack.GUN ? 8
                : Math.max(1, Math.min(15, Math.round(u.kind.damage * 20 / u.kind.cooldown)));
        float danger = ruins.assault(level, u.pos.x, u.pos.z, dps);
        danger = Math.max(danger, com.ejemplo.rtscolony.Nests.get(level).assault(level, u.pos.x, u.pos.z, dps));
        danger = Math.max(danger, com.ejemplo.rtscolony.FronteraDots.get(level).assault(level, u.pos.x, u.pos.z, dps));
        if (danger < 0) return;
        if (level.random.nextInt(4) == 0) u.health -= 1 + 2 * danger; // los infestados se defienden
        if (u.health <= 0) {
            Colony colony = Colony.get(level);
            int triaje = colony.hospitalCasualtySavePercent();
            if (triaje > 0 && level.random.nextInt(100) < triaje) {
                u.health = Math.max(1F, u.maxHealth / 4F);
                colony.log("Hospital: triaje salvó a " + u.kind.label);
                return;
            }
            units.remove(id);
            colony.release(id);
            colony.log("Cayó en combate: " + u.kind.label);
            colony.parteBaja();
            ServerPlayer owner = level.getServer().getPlayerList().getPlayer(u.owner);
            if (owner != null) owner.sendSystemMessage(Component.literal(u.kind.label + " cayó lejos de la colonia"));
        }
    }

    /** ¿Ese terreno ya existe? Se mira en el disco sin cargar el chunk; mientras no se sabe, es que no. */
    private boolean generated(ServerLevel level, Vec3 at) {
        ChunkPos chunk = new ChunkPos(BlockPos.containing(at));
        long key = chunk.toLong();
        if (level.hasChunk(chunk.x, chunk.z)) return true;
        Long retry = missing.get(key);
        if (retry != null && level.getGameTime() < retry) return false;
        var query = pending.computeIfAbsent(key, k -> level.getChunkSource().chunkMap.read(chunk)
                .thenApply(tag -> tag.map(t -> t.getString("Status").endsWith("full")).orElse(false)));
        if (!query.isDone()) return false;
        boolean full = !query.isCompletedExceptionally() && query.join();
        if (!full) { // puede que alguien lo genere más tarde
            pending.remove(key);
            missing.put(key, level.getGameTime() + 600);
        }
        return full;
    }

    /** Añade las posiciones de las unidades virtuales; kind null = todas. */
    public void positions(UnitKind kind, List<Vec3> out) {
        for (Unit u : units.values()) {
            if (kind == null || u.kind == kind) out.add(u.pos);
        }
    }

    // ---------- Órdenes ----------

    private List<Unit> mine(ServerPlayer player, List<UUID> ids) {
        return ids.stream().map(units::get).filter(u -> u != null && u.owner.equals(player.getUUID())).toList();
    }

    /** Devuelve cuántas unidades virtuales recibieron la orden. */
    public int order(ServerPlayer player, List<UUID> ids, int x, int z, int mode, boolean queue) {
        List<Unit> list = mine(player, ids);
        int width = (int) Math.ceil(Math.sqrt(list.size()));
        for (int i = 0; i < list.size(); i++) {
            Unit u = list.get(i);
            Vec3 to = new Vec3(x + 0.5 + (i % width - width / 2) * 2, u.pos.y, z + 0.5 + (i / width) * 2);
            if (mode == TroopNet.PATROL) {
                if (queue && u.patrol != null) {
                    u.patrol = u.patrol.conPunto(puntoDe(to));
                } else {
                    u.route.clear();
                    u.patrol = RutaPatrulla.crear(puntoDe(u.pos), List.of(puntoDe(to)));
                }
                u.attack = false;
                u.hold = false;
            } else {
                boolean wasPatrol = u.patrol != null;
                u.patrol = null;
                if (!queue || wasPatrol || u.route.isEmpty()) u.route.clear();
                u.route.add(to);
                u.attack = mode == TroopNet.ATTACK;
                u.hold = false;
            }
        }
        setDirty();
        return list.size();
    }

    public void stop(ServerPlayer player, List<UUID> ids, boolean hold) {
        for (Unit u : mine(player, ids)) {
            u.route.clear();
            u.patrol = null;
            u.hold = hold;
        }
        setDirty();
    }

    public void posture(ServerPlayer player, List<UUID> ids, int value) {
        mine(player, ids).forEach(u -> u.posture = Math.max(0, Math.min(2, value)));
        setDirty();
    }

    public void rearguard(ServerPlayer player, List<UUID> ids, boolean value) {
        mine(player, ids).forEach(u -> u.rearguard = value);
        setDirty();
    }

    private static RutaPatrulla.Punto puntoDe(Vec3 v) {
        return new RutaPatrulla.Punto(v.x, v.y, v.z);
    }

    private static Vec3 toVec(RutaPatrulla.Punto p) {
        return new Vec3(p.x(), p.y(), p.z());
    }

    public void dismiss(ServerPlayer player, List<UUID> ids) {
        Colony colony = Colony.get(player.server.overworld());
        for (UUID id : ids) {
            Unit u = units.get(id);
            if (u == null || !u.owner.equals(player.getUUID())) continue;
            colony.discharge(id);
            units.remove(id);
        }
        setDirty();
    }

    public void addTo(ServerPlayer player, List<TroopNet.Unit> list) {
        units.forEach((id, u) -> {
            if (u.owner.equals(player.getUUID())) {
                list.add(new TroopNet.Unit(id, u.pos.x, u.pos.y, u.pos.z, u.kind.ordinal(), u.health, u.maxHealth,
                        STANCE, u.posture, u.rearguard, mapRoute(u)));
            }
        });
    }

    private static List<Rutas.Paso> mapRoute(Unit u) {
        List<Rutas.Paso> out = new ArrayList<>();
        if (u.hold) return out;
        if (u.patrol != null) {
            var points = u.patrol.puntos();
            int way = u.patrol.sentido();
            for (int i = u.patrol.indice(); i >= 0 && i < points.size(); i += way) {
                var p = points.get(i);
                out.add(new Rutas.Paso(p.x(), p.y(), p.z(), Rutas.PATRULLAR, false));
            }
        } else {
            int type = u.attack ? Rutas.ATACAR : Rutas.MOVER;
            for (Vec3 p : u.route) {
                if (out.size() >= Rutas.MAX_PASOS) break;
                out.add(new Rutas.Paso(p.x, p.y, p.z, type, false));
            }
        }
        return out;
    }

    // ---------- Guardado ----------

    private static void put(ListTag list, Vec3 v) {
        CompoundTag t = new CompoundTag();
        t.putDouble("x", v.x);
        t.putDouble("y", v.y);
        t.putDouble("z", v.z);
        list.add(t);
    }

    private static Vec3 vec(CompoundTag t) {
        return new Vec3(t.getDouble("x"), t.getDouble("y"), t.getDouble("z"));
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag list = new ListTag();
        units.forEach((id, u) -> {
            CompoundTag e = new CompoundTag();
            e.putUUID("id", id);
            e.putUUID("owner", u.owner);
            e.putString("kind", u.kind.name());
            e.put("entity", u.entity);
            // pos, patrulla (si la hay) y ruta, en listas
            ListTag pos = new ListTag(), patrol = new ListTag(), route = new ListTag(), patrolRoute = new ListTag();
            put(pos, u.pos);
            if (u.patrol != null) {
                put(patrol, toVec(u.patrol.origen())); // compatibilidad con versiones anteriores
                u.patrol.puntos().forEach(p -> put(patrolRoute, toVec(p)));
            }
            u.route.forEach(v -> put(route, v));
            e.put("pos", pos);
            e.put("patrol", patrol);
            e.put("patrolRoute", patrolRoute);
            if (u.patrol != null) {
                e.putInt("patrolIndex", u.patrol.indice());
                e.putInt("patrolDir", u.patrol.sentido());
            }
            e.put("route", route);
            e.putBoolean("attack", u.attack);
            e.putBoolean("hold", u.hold);
            e.putBoolean("moved", u.moved);
            e.putBoolean("rearguard", u.rearguard);
            e.putFloat("health", u.health);
            e.putFloat("maxHealth", u.maxHealth);
            e.putInt("posture", u.posture);
            list.add(e);
        });
        tag.put("units", list);
        return tag;
    }

    private static VirtualArmy load(CompoundTag tag, HolderLookup.Provider registries) {
        VirtualArmy army = new VirtualArmy();
        for (Tag t : tag.getList("units", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Unit u = new Unit();
            u.owner = e.getUUID("owner");
            u.kind = UnitKind.valueOf(e.getString("kind"));
            u.entity = e.getCompound("entity");
            u.pos = vec(e.getList("pos", Tag.TAG_COMPOUND).getCompound(0));
            ListTag patrol = e.getList("patrol", Tag.TAG_COMPOUND);
            for (Tag v : e.getList("route", Tag.TAG_COMPOUND)) u.route.add(vec((CompoundTag) v));
            ListTag patrolRoute = e.getList("patrolRoute", Tag.TAG_COMPOUND);
            if (!patrolRoute.isEmpty()) {
                List<RutaPatrulla.Punto> pts = new ArrayList<>();
                for (Tag v : patrolRoute) pts.add(puntoDe(vec((CompoundTag) v)));
                u.patrol = RutaPatrulla.desdeGuardado(pts, e.getInt("patrolIndex"), e.getInt("patrolDir"));
            } else if (!patrol.isEmpty() && !u.route.isEmpty()) {
                // Partida anterior: ida y vuelta entre el origen y el primer destino.
                List<RutaPatrulla.Punto> pts = new ArrayList<>();
                for (Vec3 v : u.route) pts.add(puntoDe(v));
                u.patrol = RutaPatrulla.crear(puntoDe(vec(patrol.getCompound(0))), pts);
                u.route.clear();
            }
            u.attack = e.getBoolean("attack");
            u.hold = e.getBoolean("hold");
            u.moved = e.getBoolean("moved");
            u.rearguard = e.getBoolean("rearguard");
            u.health = e.getFloat("health");
            u.maxHealth = e.getFloat("maxHealth");
            u.posture = e.getInt("posture");
            army.units.put(e.getUUID("id"), u);
        }
        return army;
    }
}
