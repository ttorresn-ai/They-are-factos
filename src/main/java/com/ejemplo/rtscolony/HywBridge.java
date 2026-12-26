package com.ejemplo.rtscolony;

import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Puente con Hundred Years Warfare por reflexión: así se compila sin su .jar.
 * Sin probar en juego; los nombres salen de la versión 0.8.1r-fix2.
 */
public final class HywBridge {
    private static final String PKG = "ydmsama.hundred_years_war.main.";
    public static final String TAG = "rtscolony_unit";

    private HywBridge() {}

    public static boolean available() {
        return ModList.get().isLoaded("hundred_years_war");
    }

    public static boolean spawn(ServerLevel level, ServerPlayer owner, BlockPos pos, UnitKind kind) {
        try {
            var type = BuiltInRegistries.ENTITY_TYPE.getOptional(
                    ResourceLocation.fromNamespaceAndPath("hundred_years_war", kind.entity)).orElse(null);
            if (type == null) return false;
            ItemStack gun = ItemStack.EMPTY;
            if (kind.gun != null) {
                if (!ModList.get().isLoaded("tacz")) return false;
                gun = (ItemStack) Class.forName(PKG + "utils.TaczIntegration")
                        .getMethod("createGunItemStack", String.class, int.class, boolean.class)
                        .invoke(null, kind.gun, kind.ammo, true);
                if (gun.isEmpty()) return false; // el arma no existe en los packs instalados
            }
            Entity unit = type.spawn(level, pos, MobSpawnType.EVENT);
            if (!(unit instanceof net.minecraft.world.entity.Mob mob)) return false;
            mob.getClass().getMethod("setOwnerUUID", UUID.class).invoke(mob, owner.getUUID());
            // Igual que los pergaminos de HYW: sin esto la unidad aparece sin equipo.
            mob.getClass().getMethod("setEquipment", int.class).invoke(mob, 0);
            mob.setPersistenceRequired();
            mob.getClass().getMethod("setHomePosition", BlockPos.class).invoke(mob, pos);
            if (!gun.isEmpty()) mob.setItemSlot(EquipmentSlot.MAINHAND, gun);
            mob.getPersistentData().putBoolean(TAG, true);
            mob.setCustomName(net.minecraft.network.chat.Component.literal(kind.label));
            return true;
        } catch (ReflectiveOperationException e) {
            RtsColony.LOGGER.error("No se pudo crear la unidad de HYW", e);
            return false;
        }
    }

    /** Selecciona en HYW (que comprueba el control y un radio de 200) y da la orden. */
    public static boolean order(ServerPlayer player, List<UUID> units, BlockPos target,
                                boolean attack, boolean queue) {
        try {
            Class.forName(PKG + "selection.SelectionSystem")
                    .getMethod("addEntitiesToSelection", ServerPlayer.class, List.class)
                    .invoke(null, player, units);
            BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(target), Direction.UP, target, false);
            Class<?> packet = Class.forName(PKG + "network.packets."
                    + (attack ? "MoveAttackCommandPacket" : "MoveCommandPacket"));
            Class<?> hitType = attack ? BlockHitResult.class : HitResult.class;
            Object command = packet.getConstructor(hitType, boolean.class, boolean.class, String.class)
                    .newInstance(hit, queue, false, "");
            packet.getMethod("handlePacket", ServerPlayer.class, packet).invoke(null, player, command);
            return true;
        } catch (ReflectiveOperationException e) {
            RtsColony.LOGGER.error("No se pudo enviar la orden a HYW", e);
            return false;
        }
    }
}
