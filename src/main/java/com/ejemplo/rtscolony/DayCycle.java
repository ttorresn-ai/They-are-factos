package com.ejemplo.rtscolony;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.GameRules;
import net.neoforged.neoforge.common.ModConfigSpec;

/** Acorta el día adelantando el reloj. El día sigue teniendo 24000 ticks, así que las hordas cuentan igual. */
public final class DayCycle {
    private DayCycle() {}

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue MINUTES;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        MINUTES = builder.comment("Minutos reales de un día completo (día y noche). Minecraft normal: 20.")
                .defineInRange("minutosPorDia", 10, 2, 20);
        SPEC = builder.build();
    }

    private static double pending; // fracción de tick acumulada

    static void tick(ServerLevel level) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DAYLIGHT)) return;
        pending += 20.0 / MINUTES.get() - 1; // el juego ya avanza 1 por su cuenta
        int extra = (int) pending;
        if (extra > 0) {
            pending -= extra;
            level.setDayTime(level.getDayTime() + extra);
        }
    }

    /** Segundos reales que faltan para el día siguiente. */
    static int secondsLeft(ServerLevel level) {
        return (int) ((24000L - level.getDayTime() % 24000L) * MINUTES.get() / 400);
    }
}
