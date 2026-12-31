package com.ejemplo.rtscolony;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Simulador determinista de la economía de RTS Colony. Usa solo {@link Economy} (Java puro, sin Minecraft)
 * para medir recuperación de inversión, mantenimiento diario y estrategias dominantes.
 *
 * <p>Supuestos (hipótesis a validar en partida, no reglas del juego):
 * <ul>
 *   <li>Un día son 20 ciclos de 30 s (10 minutos reales).</li>
 *   <li>Se empieza con 400 madera, 600 piedra, 100 comida, 0 oro, un Ayuntamiento nivel 1 y la guardia
 *       inicial (3 arqueros + 1 alguacil): 4 plazas ocupadas y 8 oro/día de mantenimiento.</li>
 *   <li>La población crece hasta (vivienda - plazas de la guardia) a razón de 6 civiles por ciclo
 *       (1 cada 5 s reales, como en {@code Colony.tick}).</li>
 *   <li>Construcción instantánea, sin obra, calles, electricidad, ataques ni almacén lleno.</li>
 *   <li>Los precios de referencia en oro ({@link #REFERENCE_PRICES}) son una hipótesis para comparar
 *       recursos que el juego no convierte entre sí; las tablas también muestran los datos en bruto.</li>
 *   <li>Los productores rinden con un terreno estándar ({@link #standardTerrain()}) y todos sus puestos
 *       cubiertos. El terreno real cambia el resultado.</li>
 * </ul>
 */
public final class EconomySim {
    private EconomySim() {}

    public static final int CYCLES_PER_DAY = 600 / Economy.CYCLE_SECONDS; // 20
    public static final int POP_GROWTH_PER_CYCLE = 6; // 1 civil cada 100 ticks = 5 s
    public static final int GUARD_SUPPLY = 4; // 3 arqueros + 1 alguacil (o milicia)
    public static final int GUARD_UPKEEP = 3 * UnitKind.ARCHER.upkeep() + UnitKind.MARSHAL.upkeep();
    public static final int[] START_STOCK = {400, 600, 100, 0, 0, 0, 0, 0};
    public static final int MARKET_TAX_BONUS_PERCENT = 25;

    /** Valores de referencia en oro por recurso (mismo orden que {@link Economy.Resource}). */
    public static final int[] REFERENCE_PRICES = {1, 1, 1, 1, 2, 1, 2, 10}; // madera, piedra, comida, oro, hierro, carbón, cobre, diamante

    /** Terreno moderado para una parcela de productor (totales de los módulos que explota). */
    public static int[] standardTerrain() {
        int[] t = new int[Economy.Terrain.values().length];
        t[Economy.Terrain.TREE.ordinal()] = 60;
        t[Economy.Terrain.ROCK.ordinal()] = 80;
        t[Economy.Terrain.FERTILE.ordinal()] = 300;
        t[Economy.Terrain.WATER.ordinal()] = 120;
        t[Economy.Terrain.IRON.ordinal()] = 12;
        t[Economy.Terrain.COAL.ordinal()] = 12;
        t[Economy.Terrain.COPPER.ordinal()] = 12;
        t[Economy.Terrain.GOLD.ordinal()] = 8;
        t[Economy.Terrain.DIAMOND.ordinal()] = 5;
        return t;
    }

    /** Coste total de un edificio a ese nivel, incluida obra y mejoras sucesivas (como Colony.spent). */
    public static int[] investmentCost(BuildingType type, int level) {
        int n = Economy.Resource.values().length;
        int[] cost = new int[n];
        int upgrades = level * (level - 1) / 2; // 0, 1, 3 para niveles 1, 2 y 3
        int woodBase = type == BuildingType.TOWN_HALL ? 0 : type.wood;
        int stoneBase = type == BuildingType.TOWN_HALL ? 0 : type.stone;
        int woodUpgrade = type == BuildingType.TOWN_HALL ? 100 : type.wood;
        int stoneUpgrade = type == BuildingType.TOWN_HALL ? 100 : type.stone;
        int[] extra = Economy.extraCost(type);
        for (Economy.Resource r : Economy.Resource.values()) cost[r.ordinal()] = extra[r.ordinal()];
        cost[Economy.Resource.WOOD.ordinal()] += woodBase + woodUpgrade * upgrades;
        cost[Economy.Resource.STONE.ordinal()] += stoneBase + stoneUpgrade * upgrades;
        // Las mejoras de vivienda pagan comida por nivel; el resto de extras solo se pagan al construir.
        int food = extra[Economy.Resource.FOOD.ordinal()];
        if (food > 0) cost[Economy.Resource.FOOD.ordinal()] = food * (1 + upgrades);
        return cost;
    }

    public static int[] dailyUpkeep(BuildingType type, int level) {
        int[] c = new int[Economy.Resource.values().length];
        c[Economy.Resource.GOLD.ordinal()] = Economy.upkeep(type) * level;
        return c;
    }

    public static double value(int[] resources) {
        double sum = 0;
        for (int i = 0; i < resources.length && i < REFERENCE_PRICES.length; i++) {
            sum += (double) resources[i] * REFERENCE_PRICES[i];
        }
        return sum;
    }

    /** Producción diaria de un productor nivel 1 con terreno estándar y todos sus obreros. */
    public static int[] producerDailyOutput(BuildingType type, int level) {
        int[] out = Economy.baseOutput(type, standardTerrain());
        int percent = 100 * level; // 100, 200, 300 %
        int[] daily = new int[out.length];
        for (int i = 0; i < out.length; i++) daily[i] = out[i] * percent / 100 * CYCLES_PER_DAY;
        return daily;
    }

    /**
     * Retorno de la inversión de un productor: valor de lo producido al día menos su mantenimiento,
     * frente al valor de construcción. No cuenta almacén lleno ni desgaste del terreno.
     */
    public static Payback producerPayback(BuildingType type, int level) {
        if (!Economy.isProducer(type)) throw new IllegalArgumentException(type + " no es productor");
        int[] cost = investmentCost(type, level);
        int[] daily = producerDailyOutput(type, level);
        int upkeep = Economy.upkeep(type) * level;
        double costValue = value(cost);
        double dailyValue = value(daily) - upkeep;
        return new Payback(type, level, cost, daily, upkeep, costValue, dailyValue,
                dailyValue > 0 ? costValue / dailyValue : Double.POSITIVE_INFINITY);
    }

    /** Retorno de una vivienda con todos sus residentes (los impuestos dependen del nivel). */
    public static Payback housingPayback(BuildingType type, int level) {
        if (type.housing <= 0) throw new IllegalArgumentException(type + " no es vivienda");
        int[] cost = investmentCost(type, level);
        int[] daily = new int[Economy.Resource.values().length];
        daily[Economy.Resource.GOLD.ordinal()] = Economy.tax(type, level, type.housing * level);
        int upkeep = Economy.upkeep(type) * level;
        double costValue = value(cost);
        double dailyValue = daily[Economy.Resource.GOLD.ordinal()] - upkeep;
        return new Payback(type, level, cost, daily, upkeep, costValue, dailyValue,
                dailyValue > 0 ? costValue / dailyValue : Double.POSITIVE_INFINITY);
    }

    /**
     * Retorno de un Banco aislado: produce 150 oro/día por nivel si tiene 4 obreros.
     * El coste incluye 100 oro por nivel 1 (las mejoras posteriores no vuelven a pedirlo).
     */
    public static Payback bankPayback(int level) {
        if (level < 1 || level > BuildingType.MAX_LEVEL) throw new IllegalArgumentException("nivel " + level);
        int[] cost = investmentCost(BuildingType.BANK, level);
        int[] daily = new int[Economy.Resource.values().length];
        daily[Economy.Resource.GOLD.ordinal()] = 150 * level;
        int upkeep = Economy.upkeep(BuildingType.BANK) * level;
        double costValue = value(cost);
        double dailyValue = daily[Economy.Resource.GOLD.ordinal()] - upkeep;
        return new Payback(BuildingType.BANK, level, cost, daily, upkeep, costValue, dailyValue,
                dailyValue > 0 ? costValue / dailyValue : Double.POSITIVE_INFINITY);
    }

    /**
     * Retorno de un Mercado dado un ingreso base diario por impuestos (antes del bono).
     * El mercado consume 4 obreros y su mantenimiento sube con el nivel; el bono de
     * {@link Economy#cycle} suma niveles de mercado (+25 % por nivel, máximo +100 %).
     */
    public static Payback marketPayback(int level, int baseDailyTaxes) {
        if (level < 1 || level > BuildingType.MAX_LEVEL) throw new IllegalArgumentException("nivel " + level);
        int[] cost = investmentCost(BuildingType.MARKET, level);
        int[] daily = new int[Economy.Resource.values().length];
        int bonus = Math.min(100, MARKET_TAX_BONUS_PERCENT * level);
        daily[Economy.Resource.GOLD.ordinal()] = baseDailyTaxes * bonus / 100;
        int upkeep = Economy.upkeep(BuildingType.MARKET) * level;
        double costValue = value(cost);
        double dailyValue = daily[Economy.Resource.GOLD.ordinal()] - upkeep;
        return new Payback(BuildingType.MARKET, level, cost, daily, upkeep, costValue, dailyValue,
                dailyValue > 0 ? costValue / dailyValue : Double.POSITIVE_INFINITY);
    }

    public record Payback(BuildingType type, int level, int[] cost, int[] dailyOutput, int dailyUpkeep,
                          double costValue, double dailyNetValue, double days) {}

    public record DaySnapshot(int day, int population, int income, int expenses, int armyUpkeep,
                             boolean unpaid, int[] stock, int[] dayOutput) {
        public int totalExpenses() {
            return expenses + armyUpkeep;
        }
    }

    public record Simulation(List<DaySnapshot> days, int unpaidDays, int[] totalOutput, int[] finalStock) {}

    /**
     * Simula la colonia sin construir nada más. populationRoom negativo mantiene la población fija;
     * si no, los civiles crecen hasta ese tope (vivienda - plazas de la guardia).
     */
    public static Simulation simulate(List<Economy.Unit> units, int population, int[] startStock,
                                     int armyUpkeep, int days, int populationRoom) {
        int n = Economy.Resource.values().length;
        int[] stock = startStock.clone();
        int pop = Math.max(0, population);
        boolean unpaid = false;
        List<DaySnapshot> snaps = new ArrayList<>();
        int unpaidDays = 0;
        int[] totalOutput = new int[n];
        for (int day = 1; day <= days; day++) {
            Economy.Report report = null;
            int[] dayOutput = new int[n];
            for (int c = 0; c < CYCLES_PER_DAY; c++) {
                report = Economy.cycle(units, pop, stock, unpaid);
                for (int r = 0; r < n; r++) {
                    dayOutput[r] += report.net()[r];
                    totalOutput[r] += report.net()[r];
                }
                Economy.apply(stock, report.net(), report.cap());
                if (populationRoom >= 0) {
                    if (pop > populationRoom) pop = populationRoom;
                    else if (pop < populationRoom) pop = Math.min(populationRoom, pop + POP_GROWTH_PER_CYCLE);
                }
            }
            Economy.Settlement settlement = Economy.settle(stock[Economy.Resource.GOLD.ordinal()] - armyUpkeep,
                    report);
            stock[Economy.Resource.GOLD.ordinal()] = settlement.gold();
            unpaid = settlement.unpaid();
            if (unpaid) unpaidDays++;
            snaps.add(new DaySnapshot(day, pop, report.income(), report.expenses(), armyUpkeep, unpaid,
                    stock.clone(), dayOutput));
        }
        return new Simulation(snaps, unpaidDays, totalOutput, stock);
    }

    public record Policy(String name, List<BuildingType> queue) {}

    public record BuildLog(int day, BuildingType type) {}

    public record PolicyResult(String name, int days, List<BuildLog> built, int finalPopulation, int finalHousing,
                               int unpaidDays, int totalIncome, int totalExpenses, int[] finalStock,
                               List<Integer> goldByDay) {}

    public static List<Policy> policies() {
        List<BuildingType> apartmentsAndBank = new ArrayList<>(List.of(
                BuildingType.APARTMENTS, BuildingType.APARTMENTS, BuildingType.BANK));
        List<BuildingType> apartmentsBankMarket = new ArrayList<>(apartmentsAndBank);
        apartmentsBankMarket.add(BuildingType.MARKET);
        return List.of(
                new Policy("Solo ayuntamiento", List.of()),
                new Policy("10 tiendas", Collections.nCopies(10, BuildingType.TENT)),
                new Policy("5 casas", Collections.nCopies(5, BuildingType.HOUSE)),
                new Policy("2 apartamentos", Collections.nCopies(2, BuildingType.APARTMENTS)),
                new Policy("2 apartamentos + banco", apartmentsAndBank),
                new Policy("2 apartamentos + banco + mercado", apartmentsBankMarket),
                new Policy("2 casas + productores", List.of(BuildingType.HOUSE, BuildingType.HOUSE,
                        BuildingType.SAWMILL, BuildingType.QUARRY, BuildingType.FARM, BuildingType.MINE)));
    }

    private static boolean canAfford(int[] stock, int[] cost) {
        for (int i = 0; i < stock.length; i++) if (stock[i] < cost[i]) return false;
        return true;
    }

    private static void spend(int[] stock, int[] cost) {
        for (int i = 0; i < stock.length; i++) stock[i] -= cost[i];
    }

    private static int housing(List<Economy.Unit> units) {
        int total = 0;
        for (Economy.Unit u : units) total += u.type().housing * u.level();
        return total;
    }

    /**
     * Simula una política de construcción: gasta lo que pueda de su cola (un edificio por ciclo como
     * mucho), hace crecer la población y cierra cada día con {@link Economy#settle}. Sin coste de obra
     * ni requisitos de energía/calles, así que sirve para comparar decisiones económicas, no para jugar.
     */
    public static PolicyResult runPolicy(Policy policy, int days, int[] startStock) {
        int n = Economy.Resource.values().length;
        int[] stock = startStock.clone();
        List<Economy.Unit> units = new ArrayList<>();
        units.add(new Economy.Unit(BuildingType.TOWN_HALL, 1, new int[n]));
        int pop = 0;
        boolean unpaid = false;
        int next = 0;
        int unpaidDays = 0, totalIncome = 0, totalExpenses = 0;
        List<Integer> goldByDay = new ArrayList<>();
        List<BuildLog> built = new ArrayList<>();
        for (int day = 1; day <= days; day++) {
            for (int c = 0; c < CYCLES_PER_DAY; c++) {
                if (next < policy.queue().size()) {
                    BuildingType type = policy.queue().get(next);
                    int[] cost = investmentCost(type, 1);
                    if (canAfford(stock, cost)) {
                        spend(stock, cost);
                        int[] terrain = Economy.isProducer(type) ? standardTerrain() : new int[n];
                        units.add(new Economy.Unit(type, 1, terrain));
                        built.add(new BuildLog(day, type));
                        next++;
                    }
                }
                int room = Math.max(0, housing(units) - GUARD_SUPPLY);
                if (pop > room) pop = room;
                Economy.Report report = Economy.cycle(units, pop, stock, unpaid);
                Economy.apply(stock, report.net(), report.cap());
                pop = Math.min(room, pop + POP_GROWTH_PER_CYCLE);
            }
            Economy.Report settleReport = Economy.cycle(units, pop, stock, unpaid);
            Economy.Settlement settlement = Economy.settle(
                    stock[Economy.Resource.GOLD.ordinal()] - GUARD_UPKEEP, settleReport);
            stock[Economy.Resource.GOLD.ordinal()] = settlement.gold();
            unpaid = settlement.unpaid();
            if (unpaid) unpaidDays++;
            totalIncome += settleReport.income();
            totalExpenses += settleReport.expenses() + GUARD_UPKEEP;
            goldByDay.add(stock[Economy.Resource.GOLD.ordinal()]);
        }
        return new PolicyResult(policy.name(), days, built, pop, housing(units), unpaidDays,
                totalIncome, totalExpenses, stock, goldByDay);
    }

    private static String costText(int[] cost) {
        StringBuilder sb = new StringBuilder();
        Economy.Resource[] res = Economy.Resource.values();
        for (int i = 0; i < res.length; i++) {
            if (cost[i] == 0) continue;
            if (!sb.isEmpty()) sb.append(" + ");
            sb.append(cost[i]).append(' ').append(res[i].label);
        }
        return sb.isEmpty() ? "0" : sb.toString();
    }

    private static String outputText(int[] out) {
        StringBuilder sb = new StringBuilder();
        Economy.Resource[] res = Economy.Resource.values();
        for (int i = 0; i < res.length; i++) {
            if (out[i] == 0) continue;
            if (!sb.isEmpty()) sb.append(", ");
            sb.append(out[i] > 0 ? "+" : "").append(out[i]).append(' ').append(res[i].label);
        }
        return sb.toString();
    }

    private static String num(double v) {
        return Double.isInfinite(v) ? "nunca" : String.format(Locale.ROOT, "%.2f", v);
    }

    private static void policyTable(PrintWriter out, int days, int[] startStock) {
        out.println("### Políticas de construcción (" + days + " días, oro al final de cada día)");
        out.println();
        out.println("| Política | Edificios construidos | Población | Impuestos totales | Gastos totales | Días sin pagar | Oro final | Oro por día |");
        out.println("|---|---|---:|---:|---:|---:|---:|---|");
        for (Policy p : policies()) {
            PolicyResult r = runPolicy(p, days, startStock);
            StringBuilder order = new StringBuilder();
            for (BuildLog b : r.built()) {
                if (!order.isEmpty()) order.append(", ");
                order.append(b.type().label);
            }
            StringBuilder gold = new StringBuilder();
            for (Integer g : r.goldByDay()) {
                if (!gold.isEmpty()) gold.append(" / ");
                gold.append(g);
            }
            out.printf(Locale.ROOT, "| %s | %s | %d | %d | %d | %d | %d | %s |%n",
                    r.name(), order.isEmpty() ? "ninguno" : order, r.finalPopulation(),
                    r.totalIncome(), r.totalExpenses(), r.unpaidDays(),
                    r.finalStock()[Economy.Resource.GOLD.ordinal()], gold);
        }
        out.println();
    }

    public static void main(String[] args) {
        PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        out.println("# Informe del simulador de economía (RTS Colony)");
        out.println();
        out.println("Generado por `EconomySim` usando `Economy.cycle/apply/settle` sin modificar.");
        out.println("Precios de referencia (hipótesis): " + Arrays.toString(REFERENCE_PRICES)
                + " para " + Arrays.toString(Economy.Resource.values()));
        out.println("Guardia inicial: " + GUARD_SUPPLY + " plazas, " + GUARD_UPKEEP + " oro/día.");
        out.println();
        out.println("## Retorno de productores (nivel 1, terreno estándar, plantilla completa)");
        out.println();
        out.println("| Productor | Puestos | Coste | Mantenimiento oro/día | Producción diaria | Valor neto/día | Días de retorno |");
        out.println("|---|---:|---|---:|---|---:|---:|");
        for (BuildingType t : BuildingType.values()) {
            if (!Economy.isProducer(t)) continue;
            Payback p = producerPayback(t, 1);
            out.printf(Locale.ROOT, "| %s | %d | %s | %d | %s | %.1f | %s |%n",
                    t.label, Economy.jobs(t), costText(p.cost()), p.dailyUpkeep(),
                    outputText(p.dailyOutput()), p.dailyNetValue(), num(p.days()));
        }
        out.println();
        out.println("### Viviendas, banco y mercado");
        out.println();
        out.println("| Edificio | Nivel | Coste | Impuesto o ingreso oro/día | Mantenimiento | Valor neto/día | Días de retorno |");
        out.println("|---|---:|---|---:|---:|---:|---:|");
        for (BuildingType t : new BuildingType[] {BuildingType.TENT, BuildingType.HOUSE, BuildingType.APARTMENTS}) {
            for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
                Payback p = housingPayback(t, level);
                out.printf(Locale.ROOT, "| %s | %d | %s | %d | %d | %.1f | %s |%n",
                        t.label, level, costText(p.cost()), p.dailyOutput()[Economy.Resource.GOLD.ordinal()],
                        p.dailyUpkeep(), p.dailyNetValue(), num(p.days()));
            }
        }
        for (int level = 1; level <= BuildingType.MAX_LEVEL; level++) {
            Payback p = bankPayback(level);
            out.printf(Locale.ROOT, "| Banco | %d | %s | %d | %d | %.1f | %s |%n",
                    level, costText(p.cost()), p.dailyOutput()[Economy.Resource.GOLD.ordinal()],
                    p.dailyUpkeep(), p.dailyNetValue(), num(p.days()));
        }
        Payback market1 = marketPayback(1, 700);
        Payback market2 = marketPayback(2, 700);
        out.printf(Locale.ROOT, "| Mercado | 1 | %s | %d | %d | %.1f | %s |%n",
                costText(market1.cost()), market1.dailyOutput()[Economy.Resource.GOLD.ordinal()],
                market1.dailyUpkeep(), market1.dailyNetValue(), num(market1.days()));
        out.printf(Locale.ROOT, "| Mercado | 2 | %s | %d | %d | %.1f | %s |%n",
                costText(market2.cost()), market2.dailyOutput()[Economy.Resource.GOLD.ordinal()],
                market2.dailyUpkeep(), market2.dailyNetValue(), num(market2.days()));
        out.println();
        out.println("Nota: el mercado se evalúa con 700 oro/día de impuestos base (2 apartamentos llenos).");
        out.println();
        out.println("## Mantenimiento inicial");
        out.println();
        List<Economy.Unit> hall = List.of(new Economy.Unit(BuildingType.TOWN_HALL, 1,
                new int[Economy.Resource.values().length]));
        Simulation bare = simulate(hall, 0, START_STOCK, GUARD_UPKEEP, 3, 0);
        out.println("- Solo Ayuntamiento: ingreso " + bare.days().get(0).income() + ", gasto "
                + bare.days().get(0).totalExpenses() + ", días sin pagar " + bare.unpaidDays() + "/3; oro final "
                + bare.finalStock()[Economy.Resource.GOLD.ordinal()] + ".");
        List<Economy.Unit> hallTent = List.of(new Economy.Unit(BuildingType.TOWN_HALL, 1,
                new int[Economy.Resource.values().length]),
                new Economy.Unit(BuildingType.TENT, 1, new int[Economy.Resource.values().length]));
        Simulation withTent = simulate(hallTent, 0, START_STOCK, GUARD_UPKEEP, 3, 2);
        out.println("- Ayuntamiento + 1 tienda: ingreso " + withTent.days().get(0).income() + ", gasto "
                + withTent.days().get(0).totalExpenses() + ", días sin pagar " + withTent.unpaidDays()
                + "/3; oro final " + withTent.finalStock()[Economy.Resource.GOLD.ordinal()] + ".");
        out.println();
        policyTable(out, 5, START_STOCK);
        out.println("## Mejora de mercado");
        out.println();
        int[] n = new int[Economy.Resource.values().length];
        List<Economy.Unit> withMarket1 = List.of(new Economy.Unit(BuildingType.HOUSE, 1, n),
                new Economy.Unit(BuildingType.HOUSE, 1, n), new Economy.Unit(BuildingType.HOUSE, 1, n),
                new Economy.Unit(BuildingType.HOUSE, 1, n), new Economy.Unit(BuildingType.HOUSE, 1, n),
                new Economy.Unit(BuildingType.MARKET, 1, n));
        List<Economy.Unit> withMarket2 = List.of(new Economy.Unit(BuildingType.HOUSE, 1, n),
                new Economy.Unit(BuildingType.HOUSE, 1, n), new Economy.Unit(BuildingType.HOUSE, 1, n),
                new Economy.Unit(BuildingType.HOUSE, 1, n), new Economy.Unit(BuildingType.HOUSE, 1, n),
                new Economy.Unit(BuildingType.MARKET, 2, n));
        Economy.Report m1 = Economy.cycle(withMarket1, 24, START_STOCK, false);
        Economy.Report m2 = Economy.cycle(withMarket2, 24, START_STOCK, false);
        out.printf(Locale.ROOT, "- Mercado nivel 1: impuestos %d, gastos %d.%n", m1.income(), m1.expenses());
        out.printf(Locale.ROOT, "- Mercado nivel 2: impuestos %d, gastos %d (bono +50 %%, más mantenimiento).%n",
                m2.income(), m2.expenses());
        out.flush();
    }
}
