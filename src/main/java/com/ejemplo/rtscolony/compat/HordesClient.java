package com.ejemplo.rtscolony.compat;

import com.ejemplo.rtscolony.client.RtsScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.neoforged.neoforge.common.NeoForge;

/** Una sola vista RTS: la tecla de Hordes Overhaul también abre la de la ciudad. */
public final class HordesClient {
    private HordesClient() {}

    public static void register() {
        NeoForge.EVENT_BUS.addListener((ScreenEvent.Opening e) -> {
            if (e.getNewScreen().getClass().getName().equals("com.hordesoverhaul.client.rts.RtsScreen")) {
                e.setNewScreen(new RtsScreen());
            }
        });
    }
}
