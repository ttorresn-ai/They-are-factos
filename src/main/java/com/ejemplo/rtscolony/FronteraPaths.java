package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraDensity;
import com.ejemplo.rtscolony.worldgen.FronteraField;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/**
 * Por dónde puede andar la horda en un mundo Frontera: ni acantilados, ni agua, ni bosques (salvo lo que ya
 * se haya talado), y rodeando los edificios. Solo si no hay ningún camino se les deja golpear para pasar.
 */
final class FronteraPaths {
    private static final ResourceKey<NormalNoise.NoiseParameters> SEED_NOISE = ResourceKey.create(
            Registries.NOISE, ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "frontera_semilla"));
    private static final int BUDGET = 8000; // celdas calculadas por segundo entre todos
    private static final double REACH = 240;

    private static ServerLevel owner;
    private static FronteraField field;
    private static long refreshed;
    private static final int[] budget = {BUDGET};
    private static long budgetAt;
    private static List<Colony.Site> sites = List.of();
    /** La zona del mapa es fija; si está talada se vuelve a mirar cada medio minuto. */
    private static final Map<Long, FronteraField.Zone> zones = new HashMap<>();
    private static final Map<Long, Boolean> columns = new HashMap<>();
    private static final Map<List<Object>, FronteraRoute> routes = new LinkedHashMap<>(16, 0.75F, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<List<Object>, FronteraRoute> eldest) {
            return size() > 24;
        }
    };

    private FronteraPaths() {}

    static void clear() {
        owner = null;
        field = null;
        zones.clear();
        columns.clear();
        routes.clear();
    }

    private static void prepare(ServerLevel level) {
        if (owner != level) {
            clear();
            owner = level;
            field = new FronteraField(FronteraDensity.seedOf(
                    level.getChunkSource().randomState().getOrCreateNoise(SEED_NOISE)));
            refreshed = Long.MIN_VALUE / 2;
        }
        long now = level.getGameTime();
        if (now - budgetAt >= 20 || now < budgetAt) {
            budgetAt = now;
            budget[0] = BUDGET;
        }
        if (now - refreshed >= 600 || now < refreshed) {
            refreshed = now;
            columns.clear();
            routes.clear();
            sites = Colony.get(level).sites();
        } else if (now % 20 == 0) {
            List<Colony.Site> fresh = Colony.get(level).sites();
            if (!fresh.equals(sites)) { // se construyó o cayó algo
                sites = fresh;
                routes.clear();
            }
        }
    }

    private static FronteraField.Zone zone(int x, int z) {
        if (zones.size() > 1_000_000) zones.clear();
        return zones.computeIfAbsent(BlockPos.asLong(x, 0, z), k -> field.column(x, z).zone());
    }

    private static boolean woods(FronteraField.Zone zone) {
        return zone == FronteraField.Zone.WOODS || zone == FronteraField.Zone.THICKET;
    }

    /** Bosque en pie. El bosque claro que ya se taló (y está cargado) deja de contar. */
    static boolean forest(ServerLevel level, int x, int z) {
        if (!FronteraHorde.isFrontera(level)) return false;
        prepare(level);
        var zone = zone(x, z);
        return woods(zone) && !(zone == FronteraField.Zone.WOODS && felled(level, x, z));
    }

    private static boolean felled(ServerLevel level, int x, int z) {
        for (int dx = -3; dx <= 3; dx += 3) {
            for (int dz = -3; dz <= 3; dz += 3) {
                if (!level.isLoaded(new BlockPos(x + dx, FronteraField.GROUND, z + dz))
                        || level.getHeight(Heightmap.Types.MOTION_BLOCKING, x + dx, z + dz) != FronteraField.GROUND) {
                    return false;
                }
            }
        }
        return true;
    }

    /** ¿Puede pisar un zombi esta columna? Los edificios se miran aparte. */
    static boolean open(ServerLevel level, int x, int z) {
        prepare(level);
        return columns.computeIfAbsent(BlockPos.asLong(x, 0, z), k -> {
            var zone = zone(x, z);
            if (zone == FronteraField.Zone.CLIFF || zone == FronteraField.Zone.WATER) return false;
            return !woods(zone) || zone == FronteraField.Zone.WOODS && felled(level, x, z);
        });
    }

    private static boolean built(int x0, int z0, int size) {
        for (Colony.Site s : sites) {
            if (s.standing() && x0 < s.from().getX() + s.side() && x0 + size > s.from().getX()
                    && z0 < s.from().getZ() + s.side() && z0 + size > s.from().getZ()) return true;
        }
        return false;
    }

    private static boolean cell(ServerLevel level, int cx, int cz, boolean buildings) {
        int x = cx * FronteraRoute.CELL, z = cz * FronteraRoute.CELL;
        if (buildings && built(x, z, FronteraRoute.CELL)) return false;
        return open(level, x + 1, z + 1) && open(level, x + 2, z + 2) && open(level, x + 3, z + 1)
                && open(level, x + 1, z + 3) && open(level, x + 3, z + 3);
    }

    /**
     * Hacia dónde dar el siguiente paso para llegar a (tx, tz). sealed significa que los edificios cierran
     * todo camino (el punto lleva entonces contra ellos); waiting, que aún se está calculando.
     */
    static FronteraRoute.Step step(ServerLevel level, double x, double z, double tx, double tz) {
        prepare(level);
        double far = Math.hypot(tx - x, tz - z), look = Math.min(20, far);
        boolean straight = true;
        for (double d = 2; d <= look && straight; d += 2) {
            int px = (int) Math.floor(x + (tx - x) * d / far), pz = (int) Math.floor(z + (tz - z) * d / far);
            // Los últimos bloques son el propio destino, que puede ser un edificio.
            straight = open(level, px, pz) && (far - d < 6 || !built(px, pz, 1));
        }
        if (straight) return new FronteraRoute.Step(tx, tz, false, false);
        if (far > REACH) { // destino muy lejano: primero un punto intermedio en terreno abierto
            double px = x + (tx - x) * REACH / far, pz = z + (tz - z) * REACH / far;
            double[] point = clearing(level, px, pz);
            tx = point[0];
            tz = point[1];
        }
        FronteraRoute.Step step = route(level, tx, tz, true).next(x, z, budget);
        if (!step.sealed()) return step;
        FronteraRoute.Step through = route(level, tx, tz, false).next(x, z, budget);
        if (through.waiting()) return through;
        // Ni ignorando edificios hay camino (bosque o agua de por medio): va recto y el terreno lo frena.
        return new FronteraRoute.Step(through.sealed() ? tx : through.x(), through.sealed() ? tz : through.z(),
                true, false);
    }

    private static double[] clearing(ServerLevel level, double x, double z) {
        for (int r = 0; r <= 64; r += 8) {
            for (int i = 0; i < 8; i++) {
                double px = x + Math.cos(i * Math.PI / 4) * r, pz = z + Math.sin(i * Math.PI / 4) * r;
                if (open(level, (int) Math.floor(px), (int) Math.floor(pz))) return new double[] {px, pz};
            }
        }
        return new double[] {x, z};
    }

    private static FronteraRoute route(ServerLevel level, double tx, double tz, boolean buildings) {
        int x = (int) Math.floor(tx), z = (int) Math.floor(tz);
        return routes.computeIfAbsent(List.of(Math.floorDiv(x, 8), Math.floorDiv(z, 8), buildings),
                k -> new FronteraRoute(x, z, (cx, cz) -> cell(level, cx, cz, buildings)));
    }
}
