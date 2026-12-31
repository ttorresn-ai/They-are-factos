package com.ejemplo.rtscolony.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.renderer.culling.Frustum;
import net.minecraft.world.phys.AABB;

/** ¿Se está mirando la ciudad? Las animaciones solo gastan recursos en lo que sale en pantalla. */
final class CityView {
    /** La del último fotograma dibujado; la usa también el tick para las partículas. */
    static Frustum frustum;

    private CityView() {}

    /** Vista RTS (sin el mapa encima) o primera persona (con o sin el chat abierto). */
    static boolean watching() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen instanceof RtsScreen rts) return !rts.mapOpen();
        return (mc.screen == null || mc.screen instanceof ChatScreen) && mc.options.getCameraType().isFirstPerson();
    }

    static boolean sees(AABB box) {
        return frustum == null || frustum.isVisible(box);
    }

    /** El lote con margen para banderas, grúas y farolillos. */
    static boolean sees(CityLife.Site s) {
        double x = s.from.getX(), y = s.from.getY(), z = s.from.getZ();
        double top = Math.max(s.info.height(), s.top) + 24;
        return sees(new AABB(x - 6, y - 1, z - 6, x + s.side + 6, y + top, z + s.side + 6));
    }
}
