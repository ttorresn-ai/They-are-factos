package com.ejemplo.rtscolony.client;

import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.client.Minecraft;
import net.neoforged.fml.loading.FMLPaths;

/**
 * Escala propia de las pantallas del mod: busca un lienzo de al menos 640x360 para que
 * las barras y fichas no tapen el mundo. Nunca agranda la que el jugador tiene en Minecraft.
 * Al cerrar la pantalla se devuelve la escala normal.
 */
final class UiScale {
    private static final Path FILE = FMLPaths.CONFIGDIR.get().resolve("rtscolony-escala.txt");
    private static int offset = load(); // pasos de 0,5 elegidos con + y -

    private UiScale() {}

    private static double normal(Minecraft mc) {
        return mc.getWindow().calculateScale(mc.options.guiScale().get(), mc.isEnforceUnicode());
    }

    private static double automatic(Minecraft mc) {
        double fit = Math.min(mc.getWindow().getWidth() / 640.0, mc.getWindow().getHeight() / 360.0);
        return Math.floor(fit * 2) / 2;
    }

    private static double clamp(double scale, Minecraft mc) {
        return Math.max(1, Math.min(normal(mc), scale));
    }

    /** Se llama al principio de init(); después hay que releer el ancho y alto de la ventana. */
    static void apply(Minecraft mc) {
        double scale = clamp(clamp(automatic(mc), mc) + offset * 0.5, mc);
        if (mc.getWindow().getGuiScale() != scale) mc.getWindow().setGuiScale(scale);
    }

    static void restore(Minecraft mc) {
        mc.getWindow().setGuiScale(normal(mc));
    }

    /** +1 agranda, -1 achica; no acumula pasos que ya no cambian nada. */
    static void change(Minecraft mc, int step) {
        double base = clamp(automatic(mc), mc);
        double now = clamp(base + offset * 0.5, mc);
        double next = clamp(now + step * 0.5, mc);
        offset = (int) Math.round((next - base) * 2);
        try {
            Files.writeString(FILE, Integer.toString(offset));
        } catch (java.io.IOException ignored) {
            // sin permiso de escritura: el ajuste dura hasta cerrar el juego
        }
    }

    private static int load() {
        try {
            return Integer.parseInt(Files.readString(FILE).trim());
        } catch (java.io.IOException | NumberFormatException e) {
            return 0;
        }
    }
}
