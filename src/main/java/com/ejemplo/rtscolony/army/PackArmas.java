package com.ejemplo.rtscolony.army;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.world.item.ItemStack;

/** Armas y munición de TACZ del pack inicial. Llamar solo con TACZ instalado. */
public final class PackArmas {
    private PackArmas() {}

    public static List<ItemStack> items() {
        List<ItemStack> out = new ArrayList<>();
        out.add(TaczGun.forPlayer("tacz:ak47"));
        out.add(TaczGun.forPlayer("tacz:glock_17"));
        for (int i = 0; i < 4; i++) out.add(TaczGun.ammo("tacz:762x39", 60));
        for (int i = 0; i < 2; i++) out.add(TaczGun.ammo("tacz:9mm", 60));
        return out;
    }
}
