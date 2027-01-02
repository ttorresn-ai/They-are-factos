package com.ejemplo.rtscolony.army;

import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.entity.ShootResult;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.item.builder.GunItemBuilder;
import com.tacz.guns.api.item.gun.FireMode;
import com.tacz.guns.resource.pojo.data.gun.Bolt;
import com.tacz.guns.resource.pojo.data.gun.GunData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Todo lo que toca TACZ. Solo se carga si TACZ está instalado. */
final class TaczGun {
    enum Shot { FIRED, NOT_YET, OVERHEATED }

    static ItemStack create(String id, int ammo) {
        boolean auto = id.equals("tacz:ak47") || id.equals("tacz:m4a1") || id.equals("tacz:m249");
        ItemStack gun = GunItemBuilder.create().setId(ResourceLocation.parse(id))
                .setFireMode(auto ? FireMode.AUTO : FireMode.SEMI).build();
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return ItemStack.EMPTY;
        iGun.setMaxDummyAmmoAmount(gun, ammo);
        iGun.setDummyAmmoAmount(gun, ammo);
        // Sale del cuartel con el arma cargada y una bala en la recámara.
        GunData data = data(iGun, gun);
        if (data != null) {
            iGun.setCurrentAmmoCount(gun, data.getAmmoAmount());
            if (data.getBolt() != Bolt.OPEN_BOLT) iGun.setBulletInBarrel(gun, true);
        }
        return gun;
    }

    /** Arma cargada para un jugador: usa munición real, no reserva ficticia. */
    static ItemStack forPlayer(String id) {
        return GunItemBuilder.create().setId(ResourceLocation.parse(id))
                .setFireMode(id.equals("tacz:ak47") ? FireMode.AUTO : FireMode.SEMI).build();
    }

    static ItemStack ammo(String id, int count) {
        return com.tacz.guns.api.item.builder.AmmoItemBuilder.create()
                .setId(ResourceLocation.parse(id)).setCount(count).build();
    }

    private static GunData data(IGun iGun, ItemStack gun) {
        return TimelessAPI.getCommonGunIndex(iGun.getGunId(gun)).map(index -> index.getGunData()).orElse(null);
    }

    static void refill(ItemStack gun, int ammo) {
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return;
        iGun.setMaxDummyAmmoAmount(gun, ammo);
        iGun.setDummyAmmoAmount(gun, ammo);
    }

    /** Gasta un tiro sin lanzar el proyectil. False si no queda nada cargado. */
    static boolean spend(ItemStack gun) {
        IGun iGun = IGun.getIGunOrNull(gun);
        if (iGun == null) return false;
        if (iGun.hasBulletInBarrel(gun)) iGun.setBulletInBarrel(gun, false);
        else if (iGun.getCurrentAmmoCount(gun) > 0) iGun.setCurrentAmmoCount(gun, iGun.getCurrentAmmoCount(gun) - 1);
        else return false;
        return true;
    }

    /** Sin una sola bala: ni en el arma ni de reserva. */
    static boolean dry(ItemStack gun) {
        IGun iGun = IGun.getIGunOrNull(gun);
        return iGun != null && iGun.getCurrentAmmoCount(gun) <= 0 && !iGun.hasBulletInBarrel(gun)
                && iGun.getDummyAmmoAmount(gun) <= 0;
    }

    /**
     * Cada tick: desenfunda, apunta, acciona el cerrojo y recarga fuera de combate.
     * shells: se recarga cartucho a cartucho y puede cortar la recarga para disparar.
     * Devuelve true si está recargando.
     */
    static boolean ready(LivingEntity shooter, boolean engaged, boolean shells) {
        IGunOperator op = IGunOperator.fromLivingEntity(shooter);
        if (op.getDataHolder().currentGunItem == null) op.draw(shooter::getMainHandItem);
        ItemStack gun = shooter.getMainHandItem();
        IGun iGun = IGun.getIGunOrNull(gun);
        boolean reloading = op.getDataHolder().reloadStateType.isReloading();
        boolean bolting = op.getDataHolder().isBolting;
        op.aim(engaged && !reloading && !bolting);
        if (iGun == null) return reloading;
        GunData data = data(iGun, gun);
        if (data == null) return reloading;
        int loaded = iGun.getCurrentAmmoCount(gun);
        if (reloading) {
            if (engaged && shells && loaded >= 2) op.cancelReload();
        } else if (!bolting && data.getBolt() == Bolt.MANUAL_ACTION && !iGun.hasBulletInBarrel(gun) && loaded > 0) {
            op.bolt(); // francotirador y escopeta: cerrojo nada más disparar
        } else if (!engaged && loaded <= data.getAmmoAmount() / 2 && iGun.getDummyAmmoAmount(gun) > 0) {
            op.reload(); // cambia el cargador a medias antes del siguiente combate
        }
        return reloading;
    }

    /** Intenta disparar una bala. TACZ respeta la cadencia real del arma. */
    static Shot shoot(LivingEntity shooter, float pitch, float yaw) {
        IGunOperator op = IGunOperator.fromLivingEntity(shooter);
        ShootResult result = op.shoot(() -> pitch, () -> yaw);
        if (result == ShootResult.NO_AMMO) op.reload();
        else if (result == ShootResult.NEED_BOLT) op.bolt();
        else if (result == ShootResult.NOT_DRAW) op.draw(shooter::getMainHandItem);
        return result == ShootResult.SUCCESS ? Shot.FIRED
                : result == ShootResult.OVERHEATED ? Shot.OVERHEATED : Shot.NOT_YET;
    }

    /** Si el arma se quedó trabada, volver a desenfundar reinicia todos sus estados. */
    static void redraw(LivingEntity shooter) {
        IGunOperator.fromLivingEntity(shooter).draw(shooter::getMainHandItem);
    }
}
