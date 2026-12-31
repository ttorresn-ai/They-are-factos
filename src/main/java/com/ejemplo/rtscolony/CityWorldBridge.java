package com.ejemplo.rtscolony;

import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.fml.ModList;

/** Puente con CityWorld 8.1.0 por reflexión: así se compila sin su .jar. Sin probar en juego. */
public final class CityWorldBridge {
    private static final String API = "me.daddychurchill.CityWorld.api.CityWorldAPI";
    private static boolean broken;

    private CityWorldBridge() {}

    /** Lo que CityWorld planeó en un chunk. */
    public record Lot(String lotClass, String style, int streetLevel) {}

    public static boolean available() {
        return !broken && ModList.get().isLoaded("cityworld");
    }

    /** Vacío si no es CityWorld o su plano aún no está calculado; en ese caso lo pide en segundo plano. */
    public static Optional<Lot> lot(ServerLevel level, BlockPos pos) {
        try {
            Class<?> api = Class.forName(API);
            Optional<?> info = (Optional<?>) api.getMethod("lotAtIfPlanned", ServerLevel.class, BlockPos.class)
                    .invoke(null, level, pos);
            if (info.isEmpty()) {
                // El resultado queda guardado en CityWorld y se lee en la siguiente pasada.
                CompletableFuture<?> ignored = (CompletableFuture<?>) api
                        .getMethod("lotAtAsync", ServerLevel.class, BlockPos.class).invoke(null, level, pos);
                return Optional.empty();
            }
            Object lot = info.get();
            return Optional.of(new Lot((String) lot.getClass().getMethod("lotClass").invoke(lot),
                    String.valueOf(lot.getClass().getMethod("lotStyle").invoke(lot)),
                    (Integer) lot.getClass().getMethod("streetLevel").invoke(lot)));
        } catch (ReflectiveOperationException e) {
            broken = true; // otra versión de CityWorld: se avisa una vez y se deja de intentar
            RtsColony.LOGGER.error("No se pudo consultar a CityWorld", e);
            return Optional.empty();
        }
    }
}
