package com.ejemplo.rtscolony.sbw;

import com.ejemplo.rtscolony.RtsColony;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Acceso por reflexión a los vehículos de Superb Warfare 0.8.9.2: asientos, mandos, torreta y armas.
 * Si la versión instalada no tiene algún método, se avisa una vez en el registro y se sigue.
 */
public final class SwVehicle {
    private static final String BASE = "com.atsuishio.superbwarfare.entity.vehicle.base.";
    private static final Class<?> VEHICLE = find(BASE + "VehicleEntity");
    private static final Class<?> ARTILLERY = find(BASE + "ArtilleryEntity");
    private static final Class<?> AUTO_AIM = find(BASE + "AutoAimableEntity");
    private static final Class<?> TRAJECTORY = find("com.atsuishio.superbwarfare.tools.TrajectoryCalculator");

    private static final Map<String, Method> methods = new HashMap<>();

    /** Forma de moverse, según el motor del vehículo. */
    public enum Drive { STATIC, WHEELED, TRACKED, SHIP, HELICOPTER, PLANE, TOM, AIRSHIP }

    private SwVehicle() {}

    private static Class<?> find(String name) {
        try {
            return Class.forName(name, false, SwVehicle.class.getClassLoader());
        } catch (ClassNotFoundException e) {
            return null;
        }
    }

    public static boolean isVehicle(Entity e) {
        return VEHICLE != null && VEHICLE.isInstance(e);
    }

    public static boolean isArtillery(Entity e) {
        return ARTILLERY != null && ARTILLERY.isInstance(e);
    }

    /** Torres que ya disparan solas: no se tripulan, se activan. */
    public static boolean isAutoTurret(Entity e) {
        return AUTO_AIM != null && AUTO_AIM.isInstance(e);
    }

    private static Object call(Object target, String name, Class<?>[] types, Object... args) {
        Class<?> owner = target instanceof Class<?> c ? c : target.getClass();
        String key = owner.getName() + '#' + name + '/' + java.util.Arrays.toString(types);
        try {
            Method method = methods.get(key);
            if (method == null) {
                if (methods.containsKey(key)) return null;
                try {
                    method = owner.getMethod(name, types);
                } catch (NoSuchMethodException e) {
                    methods.put(key, null);
                    RtsColony.LOGGER.warn("Superb Warfare: falta el método {} en {}", name, owner.getName());
                    return null;
                }
                methods.put(key, method);
            }
            return method.invoke(target instanceof Class<?> ? null : target, args);
        } catch (ReflectiveOperationException | IllegalArgumentException | LinkageError e) {
            RtsColony.LOGGER.debug("Superb Warfare: error al llamar a {}", name, e);
            return null;
        }
    }

    private static final Class<?>[] NONE = {};
    private static final Class<?>[] INT = {int.class};
    private static final Class<?>[] INT_INT = {int.class, int.class};
    private static final Class<?>[] BOOL = {boolean.class};
    private static final Class<?>[] FLOAT = {float.class};
    private static final Class<?>[] STRING = {String.class};
    private static final Class<?>[] ENTITY = {Entity.class};
    private static final Class<?>[] ENTITY_FLOAT = {Entity.class, float.class};

    private static boolean bool(Object target, String name, Class<?>[] types, Object... args) {
        return call(target, name, types, args) instanceof Boolean b && b;
    }

    private static int integer(Object target, int fallback, String name, Class<?>[] types, Object... args) {
        return call(target, name, types, args) instanceof Number n ? n.intValue() : fallback;
    }

    private static float decimal(Object target, String name, Class<?>[] types, Object... args) {
        return call(target, name, types, args) instanceof Number n ? n.floatValue() : 0;
    }

    public static boolean isWreck(Entity v) {
        return bool(v, "isWreck", NONE);
    }

    // ---- Asientos ----

    public static int seats(Entity v) {
        return integer(v, 0, "getMaxPassengers", NONE);
    }

    public static int seatOf(Entity v, Entity passenger) {
        return integer(v, -1, "getSeatIndex", ENTITY, passenger);
    }

    public static Entity passenger(Entity v, int seat) {
        return call(v, "getNthEntity", INT, seat) instanceof Entity e ? e : null;
    }

    public static boolean changeSeat(Entity v, Entity passenger, int seat) {
        return bool(v, "changeSeat", new Class<?>[] {Entity.class, int.class}, passenger, seat);
    }

    public static int turretSeat(Entity v) {
        return bool(v, "hasTurret", NONE) ? integer(v, 0, "getTurretControllerIndex", NONE) : -1;
    }

    public static int stationSeat(Entity v) {
        return bool(v, "hasPassengerWeaponStation", NONE)
                ? integer(v, -1, "getPassengerWeaponStationControllerIndex", NONE) : -1;
    }

    // ---- Armas ----

    public static List<String> weapons(Entity v, int seat) {
        List<String> names = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            if (!(call(v, "getGunName", INT_INT, seat, i) instanceof String name)) break;
            names.add(name);
        }
        return names;
    }

    private static Object gunData(Entity v, int seat, int weapon) {
        return call(v, "getGunData", INT_INT, seat, weapon);
    }

    public static boolean loaded(Entity v, int seat, int weapon) {
        Object data = gunData(v, seat, weapon);
        return data != null && bool(data, "canShoot", ENTITY, v);
    }

    public static int selected(Entity v, int seat) {
        return integer(v, 0, "getWeaponIndex", INT, seat);
    }

    public static void select(Entity v, int seat, int weapon) {
        call(v, "changeWeapon", new Class<?>[] {int.class, int.class, boolean.class}, seat, weapon, false);
    }

    public static boolean canShoot(Entity v, LivingEntity gunner) {
        return bool(v, "canShoot", new Class<?>[] {LivingEntity.class}, gunner);
    }

    public static int rpm(Entity v, LivingEntity gunner) {
        return Math.max(1, integer(v, 60, "vehicleWeaponRpm", new Class<?>[] {LivingEntity.class}, gunner));
    }

    public static void shoot(Entity v, LivingEntity gunner, UUID target) {
        call(v, "vehicleShoot", new Class<?>[] {LivingEntity.class, UUID.class, Vec3.class}, gunner, target, null);
    }

    public static Vec3 muzzle(Entity v, Entity gunner) {
        return call(v, "getShootPos", ENTITY_FLOAT, gunner, 1.0F) instanceof Vec3 p ? p : v.getEyePosition();
    }

    public static Vec3 barrel(Entity v, Entity gunner) {
        return call(v, "getShootDirectionForHud", ENTITY_FLOAT, gunner, 1.0F) instanceof Vec3 d ? d : v.getLookAngle();
    }

    public static float velocity(Entity v, Entity gunner) {
        return decimal(v, "getProjectileVelocity", ENTITY, gunner);
    }

    public static float gravity(Entity v, Entity gunner) {
        return decimal(v, "getProjectileGravity", ENTITY, gunner);
    }

    /** Dirección de tiro que compensa la caída; null si no hay alcance. */
    public static Vec3 ballistic(Vec3 from, Vec3 to, double velocity, double gravity, boolean flat) {
        if (TRAJECTORY == null) return null;
        return call(TRAJECTORY, "calculateLaunchVector",
                new Class<?>[] {Vec3.class, Vec3.class, double.class, double.class, boolean.class},
                from, to, velocity, gravity, flat) instanceof Vec3 d ? d : null;
    }

    public static void aimTurret(Entity v, Vec3 direction) {
        call(v, "turretAutoAimFromVector", new Class<?>[] {Vec3.class}, direction);
    }

    public static void turretTarget(Entity v, String uuid) {
        call(v, "setAiTurretTargetUUID", STRING, uuid);
    }

    public static void stationTarget(Entity v, String uuid) {
        call(v, "setAiPassengerWeaponTargetUUID", STRING, uuid);
    }

    // ---- Mandos ----

    public static void controls(Entity v, boolean forward, boolean back, boolean left, boolean right,
                                boolean up, boolean down) {
        call(v, "setForwardInputDown", BOOL, forward);
        call(v, "setBackInputDown", BOOL, back);
        call(v, "setLeftInputDown", BOOL, left);
        call(v, "setRightInputDown", BOOL, right);
        call(v, "setUpInputDown", BOOL, up);
        call(v, "setDownInputDown", BOOL, down);
        call(v, "setSprintInputDown", BOOL, false);
        call(v, "setMouseMoveSpeedX", FLOAT, 0.0F);
        call(v, "setMouseMoveSpeedY", FLOAT, 0.0F);
    }

    public static void sprint(Entity v, boolean on) {
        call(v, "setSprintInputDown", BOOL, on);
    }

    /** Caja que envuelve todo el casco, o null si la versión no la da. */
    public static AABB hull(Entity v) {
        return call(v, "getCombinedAABB", NONE) instanceof AABB box ? box : null;
    }

    /** Coches, carros y lanchas: lo que maneja un Conductor. */
    public static boolean isSurface(Entity v) {
        Drive drive = drive(v);
        return drive == Drive.WHEELED || drive == Drive.TRACKED || drive == Drive.SHIP;
    }

    public static void release(Entity v) {
        controls(v, false, false, false, false, false, false);
        turretTarget(v, "");
        stationTarget(v, "");
    }

    public static Drive drive(Entity v) {
        Object engine = call(v, "getEngineInfo", NONE);
        if (engine == null) return Drive.STATIC;
        return switch (engine.getClass().getSimpleName()) {
            case "Wheel", "WheelChair" -> Drive.WHEELED;
            case "Track" -> Drive.TRACKED;
            case "Ship" -> Drive.SHIP;
            case "Helicopter" -> Drive.HELICOPTER;
            case "Aircraft" -> Drive.PLANE;
            case "Tom6" -> Drive.TOM;
            case "AirShip" -> Drive.AIRSHIP;
            default -> Drive.STATIC;
        };
    }

    public static float roll(Entity v) {
        return decimal(v, "getRoll", NONE);
    }

    public static void setRoll(Entity v, float roll) {
        call(v, "setZRot", FLOAT, roll);
    }

    public static float power(Entity v) {
        return decimal(v, "getPower", NONE);
    }

    public static void setPower(Entity v, float power) {
        call(v, "setPower", FLOAT, power);
    }

    public static void gearUp(Entity v, boolean up) {
        call(v, "setGearUp", BOOL, up);
    }

    /** Activa una torre automática a nombre del jugador. */
    public static void activate(Entity v, UUID owner) {
        call(v, "setOwnerUUID", new Class<?>[] {UUID.class}, owner);
        call(v, "setActive", BOOL, true);
    }

    // ---- Munición ----

    /** Pasa al vehículo las pilas que sirvan para alguna de sus armas. Devuelve cuántos objetos entraron. */
    public static int load(Entity v, List<ItemStack> from) {
        if (!(call(v, "getInventory", NONE) instanceof IItemHandler inventory)) return 0;
        List<Object> consumers = new ArrayList<>();
        for (int seat = 0; seat < seats(v); seat++) {
            for (int weapon = 0; weapon < weapons(v, seat).size(); weapon++) {
                Object data = gunData(v, seat, weapon);
                Object consumer = data == null ? null : call(data, "selectedAmmoConsumer", NONE);
                if (consumer != null) consumers.add(consumer);
            }
        }
        int moved = 0;
        for (ItemStack stack : from) {
            if (stack.isEmpty()
                    || consumers.stream().noneMatch(c -> bool(c, "isAmmoItem", new Class<?>[] {ItemStack.class}, stack))) {
                continue;
            }
            int left = ItemHandlerHelper.insertItem(inventory, stack.copy(), false).getCount();
            moved += stack.getCount() - left;
            stack.setCount(left);
        }
        return moved;
    }
}
