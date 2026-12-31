package com.ejemplo.rtscolony.compat;

import com.ejemplo.rtscolony.Radar;
import com.ejemplo.rtscolony.RadarNet;
import com.ejemplo.rtscolony.RtsColony;
import com.hordesoverhaul.approach.VirtualHordes;
import com.hordesoverhaul.hordes.hordeevent.HordeSpawnEntry;
import com.hordesoverhaul.hordes.hordeevent.capability.HordeEvent;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;

/**
 * Las hordas virtuales de Hordes Overhaul (las que aún marchan sin entidades). Solo se carga si ese mod está
 * instalado.
 */
public final class HordeRadar {
    private HordeRadar() {}

    private static final int NEAR_CITY = 160;
    private static boolean failed;

    public static List<Radar.Sighting> waves(ServerLevel level, BlockPos hall) {
        if (failed || level.dimension() != Level.OVERWORLD) return List.of();
        try {
            List<Radar.Sighting> out = new ArrayList<>();
            int day = (int) (level.getDayTime() / 24000L);
            for (var wave : VirtualHordes.get(level.getServer()).waves()) {
                out.add(new Radar.Sighting("w" + wave.id(), wave.x, wave.z, wave.count,
                        composition(VirtualHordes.events().get(wave.owner), day, wave.count),
                        Math.hypot(wave.targetX - hall.getX(), wave.targetZ - hall.getZ()) < NEAR_CITY, true));
            }
            return out;
        } catch (LinkageError | RuntimeException e) { // otra versión del mod
            failed = true;
            RtsColony.LOGGER.warn("El radar no puede leer las hordas de Hordes Overhaul", e);
            return List.of();
        }
    }

    /**
     * El tipo de cada infectado se sortea al llegar, así que se reparte el total según los pesos de la tabla
     * de aparición de ese día. La tabla no expone su lista: se lee por reflexión.
     */
    private static List<RadarNet.Part> composition(HordeEvent event, int day, int count) {
        if (event == null || event.getSpawnTable() == null) return List.of();
        try {
            var table = event.getSpawnTable();
            var field = table.getClass().getDeclaredField("spawns");
            field.setAccessible(true);
            Map<String, Integer> weights = new LinkedHashMap<>();
            int total = 0;
            for (Object o : (List<?>) field.get(table)) {
                HordeSpawnEntry entry = (HordeSpawnEntry) o;
                if (entry.getMinDay() > day || entry.getMaxDay() > 0 && entry.getMaxDay() < day) continue;
                weights.merge(entry.getEntity().getDescriptionId(), entry.getWeight(), Integer::sum);
                total += entry.getWeight();
            }
            if (total <= 0) return List.of();
            int sum = total;
            return weights.entrySet().stream()
                    .sorted(Map.Entry.<String, Integer>comparingByValue().reversed()).limit(5)
                    .map(e -> new RadarNet.Part(e.getKey(), false, Math.round((float) count * e.getValue() / sum)))
                    .filter(p -> p.amount() > 0).toList();
        } catch (ReflectiveOperationException e) {
            return List.of();
        }
    }
}
