package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;

/** Reglas de economía al estilo They Are Billions. Java puro, sin Minecraft, para poder probarlo. */
public final class Economy {
    private Economy() {}

    public static final int CYCLE_SECONDS = 30;
    /** Multiplicador de lo que rinden todos los productores. */
    public static final int PRODUCCION = 18;
    public static final int BASE_CAP = 1000, DEPOSIT_CAP = 1000, MAX_VISIBLE_CIVILS = 24;

    public enum Resource {
        WOOD("Madera"), STONE("Piedra"), FOOD("Comida"), GOLD("Oro"),
        IRON("Hierro"), COAL("Carbón"), COPPER("Cobre"), DIAMOND("Diamante");

        public final String label;

        Resource(String label) {
            this.label = label;
        }
    }

    /** Lo que se cuenta en cada módulo del mapa (columnas de bloques). */
    public enum Terrain { TREE, ROCK, IRON, COAL, COPPER, GOLD, DIAMOND, WATER, FERTILE }

    public static boolean isProducer(BuildingType t) {
        return switch (t) {
            case SAWMILL, QUARRY, MINE, FARM, HUNTER, FISHERY -> true;
            default -> false;
        };
    }

    /** Módulos a la redonda que explota un productor. */
    public static int radius(BuildingType t, int level) {
        return !isProducer(t) ? 0 : level >= 3 ? 2 : 1;
    }

    public static int jobs(BuildingType t) {
        return switch (t) {
            case HUNTER -> 2;
            case FISHERY -> 3;
            case SCHOOL -> Services.SCHOOL_JOBS;
            case HOSPITAL -> Services.HOSPITAL_JOBS;
            case SAWMILL, QUARRY, BANK, MARKET, BALLISTA, RADAR -> 4;
            case MINE, WOOD_WORKSHOP, STONE_WORKSHOP -> 6;
            case FARM, COAL_PLANT -> 8;
            case FOUNDRY -> 10;
            case AIR_DEFENSE, ARSENAL -> 4;
            case MG_NEST -> 3;
            case SHOP -> 3;
            case NETHER_PORTAL -> 6;
            case TESLA_SPIRE -> 8;
            case MISSILE_SILO, AIRSHIP_DOCK -> 10;
            case GARAGE, HELIPAD, NAVAL_YARD -> 6;
            case WAR_LAB, ARTILLERY_PARK -> 8;
            case TANK_FACTORY -> 10;
            case AIRPORT -> 12;
            default -> 0;
        };
    }

    /** Oro que paga cada habitante al día a nivel 1; 0 si no es una residencia. */
    private static int taxRate(BuildingType t) {
        return switch (t) {
            case TOWN_HALL, TENT -> 15;
            case HOUSE -> 30;
            case APARTMENTS -> 40;
            default -> 0;
        };
    }

    /**
     * Impuestos diarios de una residencia. El nivel suma plazas (más residentes), pero no multiplica
     * la tasa por habitante: así mejorar no domina a construir otra vivienda (informe T7, H3).
     */
    public static int tax(BuildingType t, int level, int residents) {
        return residents * taxRate(t);
    }

    /** Oro que gasta un edificio al día, por nivel. Las residencias y el Ayuntamiento no gastan. */
    public static int upkeep(BuildingType t) {
        return switch (t) {
            case TOWN_HALL, TENT, HOUSE, APARTMENTS -> 0;
            case WALL -> 2;
            case GATE -> 5;
            case PARK, DESIGN_SMALL, DESIGN_BIG -> 10;
            case HUNTER, MILL -> 15;
            case SAWMILL, QUARRY, FISHERY, DEPOSIT, GREENHOUSE, TOWER, BANK -> 20;
            case WATER, GAS -> 25;
            case MARKET, PLANT -> 30;
            case SHOP -> 25;
            case NETHER_PORTAL -> 90;
            case FARM -> 35;
            case ARMORY, SNIPER_POST, BALLISTA -> 40;
            case MINE -> 60;
            case SCHOOL, POLICE, FIRE, WOOD_WORKSHOP, STONE_WORKSHOP -> 50;
            case BARRACKS, RIFLE_RANGE, COAL_PLANT -> 60;
            case RADAR -> 60;
            case LABORATORY -> 70;
            case HOSPITAL, FOUNDRY -> 80;
            case RUNWAY -> 2;
            case ARSENAL, NAVAL_YARD -> 40;
            case GARAGE, AIR_DEFENSE -> 60;
            case ARTILLERY_PARK, HELIPAD -> 90;
            case TANK_FACTORY -> 110;
            case WAR_LAB -> 120;
            case AIRPORT -> 180;
            case MG_NEST -> 40;
            case BUNKER -> 45;
            case AIRSHIP_DOCK -> 130;
            case MISSILE_SILO -> 150;
            case TESLA_SPIRE -> 200;
            default -> 0;
        };
    }

    /** Costo adicional a madera y piedra. */
    public static int[] extraCost(BuildingType t) {
        int[] c = new int[Resource.values().length];
        switch (t) {
            // La comida solo se gasta en viviendas y unidades.
            case TENT -> c[Resource.FOOD.ordinal()] = 5;
            case HOUSE -> c[Resource.FOOD.ordinal()] = 20;
            case APARTMENTS -> c[Resource.FOOD.ordinal()] = 50;
            case STONE_WORKSHOP -> c[Resource.IRON.ordinal()] = 20;
            case FOUNDRY -> {
                c[Resource.IRON.ordinal()] = 60;
                c[Resource.COAL.ordinal()] = 30;
            }
            case BANK -> c[Resource.GOLD.ordinal()] = 100;
            case RADAR -> {
                c[Resource.IRON.ordinal()] = 20;
                c[Resource.COPPER.ordinal()] = 20;
            }
            case BALLISTA -> c[Resource.IRON.ordinal()] = 30;
            case COAL_PLANT -> {
                c[Resource.IRON.ordinal()] = 40;
                c[Resource.COPPER.ordinal()] = 30;
            }
            case WAR_LAB -> set(c, 100, 60, 100, 0);
            case ARSENAL -> set(c, 60, 0, 0, 0);
            case GARAGE -> set(c, 60, 20, 0, 0);
            case TANK_FACTORY -> set(c, 200, 60, 100, 0);
            case ARTILLERY_PARK -> set(c, 120, 0, 0, 0);
            case AIR_DEFENSE -> set(c, 100, 60, 0, 0);
            case HELIPAD -> set(c, 100, 60, 100, 0);
            case AIRPORT -> set(c, 300, 150, 500, 10);
            case NAVAL_YARD -> set(c, 80, 30, 0, 0);
            case LOCOMOTIVE -> {
                set(c, 40, 30, 0, 0);
                c[Resource.COAL.ordinal()] = 20;
            }
            case TENDER -> {
                set(c, 20, 10, 0, 0);
                c[Resource.COAL.ordinal()] = 40;
            }
            case CAR_PASSENGER -> set(c, 15, 20, 10, 0);
            case CAR_CARGO -> set(c, 30, 15, 0, 0);
            case CAR_TANK -> set(c, 15, 30, 0, 0);
            case CAR_ARMORED -> set(c, 50, 15, 0, 0);
            case CAR_TURRET -> set(c, 60, 15, 0, 0);
            case CAR_MISSILE -> set(c, 100, 40, 20, 0);
            case MG_NEST -> set(c, 30, 0, 0, 0);
            case BUNKER -> set(c, 60, 30, 0, 0);
            case MISSILE_SILO -> set(c, 250, 150, 100, 5);
            case AIRSHIP_DOCK -> set(c, 150, 100, 80, 0);
            case TESLA_SPIRE -> set(c, 200, 300, 250, 20);
            default -> {}
        }
        return c;
    }

    private static void set(int[] c, int iron, int copper, int gold, int diamond) {
        c[Resource.IRON.ordinal()] = iron;
        c[Resource.COPPER.ordinal()] = copper;
        c[Resource.GOLD.ordinal()] = gold;
        c[Resource.DIAMOND.ordinal()] = diamond;
    }

    /** Edificio que debe estar activo para subir a ese nivel; null si ninguno. */
    public static BuildingType upgradeNeeds(BuildingType t, int newLevel) {
        if (!isProducer(t)) return null;
        return newLevel == 2 ? BuildingType.WOOD_WORKSHOP : BuildingType.STONE_WORKSHOP;
    }

    /** Producción base por ciclo (sin nivel ni mejoras) según el terreno explotado. */
    public static int[] baseOutput(BuildingType t, int[] terrain) {
        int[] out = new int[Resource.values().length];
        // Rendimientos por ciclo de 30 s: los del informe T7 multiplicados por PRODUCCION. Se multiplica
        // antes de dividir para que unos pocos árboles o rocas ya rindan algo.
        switch (t) {
            case SAWMILL -> put(out, Resource.WOOD, scaled(of(terrain, Terrain.TREE), 30, 10));
            case QUARRY -> put(out, Resource.STONE, scaled(of(terrain, Terrain.ROCK), 40, 10));
            case MINE -> {
                put(out, Resource.IRON, ore(terrain, Terrain.IRON, 12));
                put(out, Resource.COAL, ore(terrain, Terrain.COAL, 12));
                put(out, Resource.COPPER, ore(terrain, Terrain.COPPER, 12));
                put(out, Resource.GOLD, ore(terrain, Terrain.GOLD, 16));
                put(out, Resource.DIAMOND, ore(terrain, Terrain.DIAMOND, 10));
            }
            // La granja conserva su mínimo de 1 (por PRODUCCION) aunque no haya tierra fértil.
            case FARM -> put(out, Resource.FOOD,
                    Math.min(10 * PRODUCCION, PRODUCCION + scaled(of(terrain, Terrain.FERTILE), 150, 10)));
            case HUNTER -> put(out, Resource.FOOD, scaled(of(terrain, Terrain.TREE), 60, 10));
            case FISHERY -> put(out, Resource.FOOD, scaled(of(terrain, Terrain.WATER), 60, 10));
            default -> {}
        }
        return out;
    }

    private static void put(int[] out, Resource r, int v) {
        out[r.ordinal()] = v;
    }

    private static int of(int[] terrain, Terrain t) {
        return terrain[t.ordinal()];
    }

    /** Rendimiento de una mena según su abundancia. */
    private static int ore(int[] terrain, Terrain t, int divisor) {
        return scaled(of(terrain, t), divisor, 30);
    }

    /** amount / divisor, con tope cap, todo multiplicado por {@link #PRODUCCION}. */
    private static int scaled(int amount, int divisor, int cap) {
        return Math.min(cap * PRODUCCION, amount * PRODUCCION / divisor);
    }

    /** Edificio terminado y sano; terrain solo importa en los productores. */
    public record Unit(BuildingType type, int level, int[] terrain, boolean paused) {
        public Unit(BuildingType type, int level, int[] terrain) {
            this(type, level, terrain, false);
        }
    }

    /** Listas en el orden de las unidades; net es el cambio cada 30 s; taxes y costs son diarios. */
    public record Report(List<int[]> output, boolean[] staffed, int[] net, int jobs, int cap,
                         int[] taxes, int[] costs) {
        public int income() {
            return java.util.Arrays.stream(taxes).sum();
        }

        public int expenses() {
            return java.util.Arrays.stream(costs).sum();
        }
    }

    /** Cobro del día: devuelve el oro que queda y si faltó para pagar. */
    public static Settlement settle(int gold, Report report) {
        int left = gold + report.income() - report.expenses();
        return new Settlement(Math.max(0, left), left < 0);
    }

    public record Settlement(int gold, boolean unpaid) {}

    /** Calcula sin modificar las reservas. broke: el último día no alcanzó para los gastos. */
    public static Report cycle(List<Unit> units, int population, int[] stock, boolean broke) {
        return cycle(units, population, stock, broke, false);
    }

    /** Igual que {@link #cycle(List, int, int[], boolean)} con el descuento de Logística de campaña. */
    public static Report cycle(List<Unit> units, int population, int[] stock, boolean broke,
                               boolean campaignLogistics) {
        return cycle(units, population, stock, broke, campaignLogistics, Doctrina.NINGUNA);
    }

    /** Igual que la anterior, aplicando además la doctrina activa de la colonia (T29). */
    public static Report cycle(List<Unit> units, int population, int[] stock, boolean broke,
                               boolean campaignLogistics, Doctrina doctrina) {
        return cycle(units, population, stock, broke, campaignLogistics, doctrina, Dificultad.NORMAL);
    }

    /** Igual que la anterior, aplicando además la dificultad del mundo (T31). */
    public static Report cycle(List<Unit> units, int population, int[] stock, boolean broke,
                               boolean campaignLogistics, Doctrina doctrina, Dificultad dificultad) {
        return cycle(units, population, stock, broke, campaignLogistics, doctrina, dificultad, Moral.NEUTRAL);
    }

    /** Igual que la anterior, aplicando la eficiencia de los trabajadores por la moral (T36). */
    public static Report cycle(List<Unit> units, int population, int[] stock, boolean broke,
                               boolean campaignLogistics, Doctrina doctrina, Dificultad dificultad,
                               int moral) {
        return cycle(units, population, stock, broke, campaignLogistics, doctrina, dificultad, moral,
                Decreto.NINGUNO);
    }

    /** Igual que la anterior, aplicando además el decreto cívico del Ayuntamiento (T37). */
    public static Report cycle(List<Unit> units, int population, int[] stock, boolean broke,
                               boolean campaignLogistics, Doctrina doctrina, Dificultad dificultad,
                               int moral, Decreto decreto) {
        Doctrina doctrine = doctrina == null ? Doctrina.NINGUNA : doctrina;
        Dificultad difficulty = dificultad == null ? Dificultad.NORMAL : dificultad;
        Decreto civic = decreto == null ? Decreto.NINGUNO : decreto;
        int n = Resource.values().length;
        boolean[] staffed = new boolean[units.size()];
        int[] costs = new int[units.size()];
        int free = population, jobs = 0, markets = 0, cap = BASE_CAP;
        boolean wood = false, stone = false, foundry = false;
        for (int i = 0; i < units.size(); i++) { // los más antiguos reciben obreros primero
            Unit u = units.get(i);
            int need = u.paused() ? 0 : jobs(u.type()); // detenido: libera sus obreros
            jobs += need;
            if (!u.paused() && need <= free) {
                staffed[i] = true;
                free -= need;
            }
            if (u.type() == BuildingType.DEPOSIT) cap += DEPOSIT_CAP * u.level();
            if (!staffed[i]) continue;
            costs[i] = upkeep(u.type()) * u.level();
            if (campaignLogistics) costs[i] = ResearchEffects.campaignUpkeep(costs[i]);
            costs[i] = difficulty.upkeep(costs[i]);
            switch (u.type()) {
                case WOOD_WORKSHOP -> wood = true;
                case STONE_WORKSHOP -> stone = true;
                case FOUNDRY -> foundry = true;
                case MARKET -> markets += u.level();
                                default -> {}
            }
        }
        // Los habitantes llenan las residencias por orden de antigüedad y cada una paga lo suyo.
        int[] taxes = new int[units.size()];
        int homeless = population;
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            int residents = Math.min(homeless, u.type().housing * u.level());
            homeless -= residents;
            taxes[i] = tax(u.type(), u.level(), residents) * (100 + Math.min(100, 25 * markets)) / 100;
            if (staffed[i] && u.type() == BuildingType.BANK) {
                taxes[i] = Civicos.bankDailyIncome(u.level(), stock[Resource.GOLD.ordinal()]);
            }
        }

        int[] net = new int[n];
        List<int[]> output = new ArrayList<>();
        int coal = stock[Resource.COAL.ordinal()];
        for (int i = 0; i < units.size(); i++) {
            Unit u = units.get(i);
            int[] out = new int[n];
            if (staffed[i] && isProducer(u.type())) {
                out = baseOutput(u.type(), u.terrain());
                for (Resource r : Resource.values()) {
                    int percent = 100 * u.level(); // 100, 200, 300: los niveles rinden el doble/triple
                    if (wood && (r == Resource.WOOD || r == Resource.FOOD)) percent = percent * 120 / 100;
                    if (stone && r == Resource.STONE) percent = percent * 120 / 100;
                    if (foundry && u.type() == BuildingType.MINE) percent = percent * 130 / 100;
                    if (broke) percent /= 2;
                    out[r.ordinal()] = Moral.rendimiento(
                            civic.production(Doctrina.production(out[r.ordinal()] * percent / 100, doctrine)),
                            moral);
                }
            } else if (staffed[i] && u.type() == BuildingType.COAL_PLANT) {
                int burn = 5 * u.level();
                if (coal >= burn) {
                    coal -= burn;
                    out[Resource.COAL.ordinal()] = -burn;
                } else {
                    staffed[i] = false; // sin combustible no genera
                }
            }
            for (int r = 0; r < n; r++) net[r] += out[r];
            output.add(out);
        }
        return new Report(output, staffed, net, jobs, cap, taxes, costs);
    }

    /** Suma el ciclo a las reservas: no baja de cero ni sube del tope (lo que ya sobraba se conserva). */
    public static void apply(int[] stock, int[] net, int cap) {
        for (int i = 0; i < stock.length; i++) {
            int next = stock[i] + net[i];
            if (net[i] > 0 && i != Resource.GOLD.ordinal()) next = Math.min(next, Math.max(cap, stock[i]));
            stock[i] = Math.max(0, next);
        }
    }
}
