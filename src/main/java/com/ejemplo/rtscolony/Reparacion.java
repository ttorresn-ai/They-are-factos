package com.ejemplo.rtscolony;

/** Precio de reparar un edificio. Java puro: lo usan el servidor (cobro) y la pantalla RTS (aviso). */
public final class Reparacion {
    private Reparacion() {}

    /** Madera y piedra (la misma cantidad de cada una). Con biomasa viva cuesta el triple. */
    public static int precio(int missing, boolean infected, boolean biomass) {
        return (missing / 4 + (infected ? 50 : 0)) * (infected && biomass ? 3 : 1);
    }
}
