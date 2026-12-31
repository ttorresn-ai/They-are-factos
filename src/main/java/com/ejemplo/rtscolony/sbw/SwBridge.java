package com.ejemplo.rtscolony.sbw;

import com.ejemplo.rtscolony.RtsColony;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;

/**
 * Puente con Superb Warfare: usa sus identificadores y, para energía y dueño, reflexión.
 * Así RTS Colony compila y funciona sin su .jar.
 */
public final class SwBridge {
    public static final String MODID = "superbwarfare";

    private SwBridge() {}

    public static boolean available() {
        return ModList.get().isLoaded(MODID);
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(MODID, path);
    }

    public static boolean isSwEntity(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace().equals(MODID);
    }

    /** ¿Hay un vehículo de Superb Warfare en esa zona? */
    public static boolean occupied(ServerLevel level, AABB area) {
        return !level.getEntitiesOfClass(Entity.class, area, SwBridge::isSwEntity).isEmpty();
    }

    /** Devuelve false si no existe en la versión instalada o el sitio está bloqueado. */
    public static boolean spawnVehicle(ServerLevel level, String path, double x, double y, double z,
                                       float yaw, UUID owner) {
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(id(path)).orElse(null);
        if (type == null) return false;
        Entity vehicle = type.create(level);
        if (vehicle == null) return false;
        vehicle.moveTo(x, y, z, yaw, 0.0F);
        if (occupied(level, vehicle.getBoundingBox().inflate(1.5)) || !level.noCollision(vehicle)) return false;
        if (!level.addFreshEntity(vehicle)) return false;
        charge(vehicle, Integer.MAX_VALUE);
        if (owner != null) { // las torretas automáticas necesitan dueño para no atacarte
            try {
                vehicle.getClass().getMethod("setOwnerUUID", UUID.class).invoke(vehicle, owner);
            } catch (NoSuchMethodException ignored) {
                // la mayoría de vehículos no tiene dueño
            } catch (ReflectiveOperationException e) {
                RtsColony.LOGGER.warn("No se pudo asignar dueño a {}", path, e);
            }
        }
        return true;
    }

    /** Recarga hasta amount de energía y devuelve cuánto se cargó (0 si no usa energía). */
    public static int charge(Entity vehicle, int amount) {
        try {
            Class<?> c = vehicle.getClass();
            if (!(boolean) c.getMethod("hasEnergyStorage").invoke(vehicle)) return 0;
            int now = (int) c.getMethod("getEnergy").invoke(vehicle);
            int max = (int) c.getMethod("getMaxEnergy").invoke(vehicle);
            int add = Math.max(0, Math.min(amount, max - now));
            if (add > 0) c.getMethod("setEnergy", int.class).invoke(vehicle, now + add);
            return add;
        } catch (NoSuchMethodException e) {
            return 0; // no es un vehículo
        } catch (ReflectiveOperationException e) {
            RtsColony.LOGGER.warn("No se pudo recargar un vehículo", e);
            return 0;
        }
    }

    public static List<Entity> vehicles(ServerLevel level, AABB area) {
        // Solo vehículos: ni proyectiles ni otras entidades del mod.
        return level.getEntitiesOfClass(Entity.class, area, SwVehicle::isVehicle);
    }

    public static boolean isChargingStation(BlockState state) {
        return BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(id("charging_station"));
    }

    /** Mete energía en un bloque y devuelve cuánta aceptó. */
    public static int feed(ServerLevel level, BlockPos pos, int amount) {
        var storage = level.getCapability(Capabilities.EnergyStorage.BLOCK, pos, null);
        if (storage == null) return 0;
        int added = storage.receiveEnergy(amount, false);
        if (added > 0 && level.getBlockEntity(pos) != null) level.getBlockEntity(pos).setChanged();
        return added;
    }

    public static boolean give(ServerPlayer player, String path, int count) {
        Item item = BuiltInRegistries.ITEM.getOptional(id(path)).orElse(null);
        if (item == null) return false;
        int left = count;
        while (left > 0) {
            ItemStack stack = new ItemStack(item);
            int n = Math.min(left, stack.getMaxStackSize());
            stack.setCount(n);
            left -= n;
            if (!player.getInventory().add(stack)) player.drop(stack, false);
        }
        return true;
    }
}
