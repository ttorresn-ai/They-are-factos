package com.ejemplo.rtscolony;

import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Simulador determinista de combate de RTS Colony (Java puro, sin Minecraft).
 *
 * <p>Usa los datos reales de {@link UnitKind} (vida, daño, alcance, cadencia, coste, mantenimiento y
 * munición), la tabla de infectados de {@code Infected.java} y los perfiles de las armas TACZ 1.2.0 de
 * {@code UnitKind.gun} (daño de bala, cadencia rpm, perforación de armadura, cargador y recarga). Las
 * defensas automáticas de {@code Defenses.java} no se pueden invocar sin {@code ServerLevel}; sus
 * constantes están copiadas y marcadas como tales en {@link #emplacements()} para compararlas aparte.
 *
 * <p>Es un modelo 1D de columna: los defensores están en x = 0 y la oleada avanza hacia ellos. Sirve para
 * comparar unidades/composiciones y detectar valores desequilibrados, no para predecir una partida real.
 *
 * <p>Supuestos (hipótesis, pendientes de prueba humana):
 * <ul>
 *   <li>Un tick = 1/20 s. Las oleadas empiezan a 40 bloques (el duelo, a 30) y los enemigos se reparten
 *       en columna con 0,4 bloques de separación.</li>
 *   <li>Los zombis golpean cada 20 ticks (1 s) a 2,5 bloques; eligen primero la formación de delante
 *       ({@link UnitKind#role()}) y después el orden de la lista. Los defensores no retroceden.</li>
 *   <li>La armadura de los infectados aplica la fórmula de Minecraft 1.21 con la perforación de TACZ.</li>
 *   <li>Las armas TACZ usan el daño base de la bala (sin caída por distancia), su rpm, cargador y recarga
 *       completa; los disparos automáticos (fusilero, asalto, ametrallador) no esperan el cooldown de la
 *       unidad, como en {@code SoldierEntity.fire()}. El M320 hace 10 de impacto + 50 de explosión (radio 6).</li>
 *   <li>Fuego, ácido, hielo, Tesla, Gauss y ataques de área golpean a los enemigos más cercanos en su
 *       radio/línea hasta un tope por ataque ({@link #CAP_GRENADE} &hellip; {@link #CAP_M320}) para no
 *       contar una horda entera apilada en un solo punto; no se modelan quemadura, ralentización, empuje ni
 *       estados. Médico/Ingeniero curan/reparan de verdad
 *       y el Tambor da +3 de daño a los ataques no-GUN durante 120 ticks (su velocidad no se simula).</li>
 *   <li>Se ignoran línea de visión, obstáculos, retirada, munición de reserva, edificios, guarnición y el
 *       modificador de dificultad. Las unidades retiradas se muestran en las tablas pero no se detectan.</li>
 *   <li>Precio de referencia de recursos: madera 1, piedra 1, comida 1 (mismo criterio que
 *       {@link EconomySim#REFERENCE_PRICES}). El daño por recurso divide el daño efectivo entre el coste
 *       inicial; no cuenta mantenimiento ni tiempo de entrenamiento.</li>
 * </ul>
 */
public final class CombatSim {
    private CombatSim() {}

    public static final int TPS = 20;
    public static final double TICK_SECONDS = 1.0 / TPS;
    public static final int MAX_TICKS = TPS * 180;
    public static final double DEFAULT_DISTANCE = 40.0;
    public static final double DUEL_DISTANCE = 30.0;
    public static final double MELEE_REACH = 2.0;
    public static final int ENEMY_ATTACK_TICKS = 20;
    // Topes de objetivos por ataque de área/cono/línea (el modelo es 1D y si no, toda la horda se apila).
    public static final int CAP_GRENADE = 6, CAP_MORTAR = 10, CAP_FLAME = 5, CAP_SLAM = 6,
            CAP_ACID = 5, CAP_RAIL = 8, CAP_BOMB = 8, CAP_M320 = 12;
    public static final int DRUM_BUFF_TICKS = 120;
    public static final float DRUM_BONUS_DAMAGE = 3.0F;
    public static final int EQUAL_BUDGET = 300;

    /** Precios de referencia para madera, piedra y comida (mismo orden que EconomySim). */
    public static final int[] REFERENCE_PRICES = {1, 1, 1};

    // ------------------------------------------------------------------ Perfiles de arma TACZ

    /** Perfil de un arma TACZ (valores de tacz-neoforge-1.21.1-1.2.0-hotfix2). */
    public record GunProfile(String id, double damage, double rpm, double armorIgnore, int magazine,
                             int reloadTicks, double intervalTicks, boolean explosive,
                             double explosionRadius, double explosionDamage) {}

    private static GunProfile gun(String id, double damage, double rpm, double armorIgnore, int magazine,
                                  double reloadSeconds, boolean auto, boolean explosive,
                                  double explosionRadius, double explosionDamage) {
        double rpmTicks = 1200.0 / rpm;
        double interval = auto ? rpmTicks : Math.max(1, rpmTicks);
        // Las semi se ven frenadas además por UnitKind.cooldown (wait = kind.cooldown en SoldierEntity).
        return new GunProfile(id, damage, rpm, armorIgnore, magazine,
                (int) Math.ceil(reloadSeconds * TPS), interval, explosive, explosionRadius, explosionDamage);
    }

    /** Perfil de las 7 armas TACZ usadas por las tropas; null si la unidad no lleva arma. */
    public static GunProfile gunProfile(UnitKind kind) {
        if (kind.gun == null) return null;
        return switch (kind) {
            // Glock 17: semi (cooldown de unidad 8 ticks = 0,4 s > 0,15 s de rpm).
            case MARSHAL -> new GunProfile("tacz:glock_17", 6, 400, 0.0, 17,
                    (int) Math.ceil(1.88 * TPS), Math.max(kind.cooldown, 1200.0 / 400), false, 0, 0);
            // AK-47: automático, 600 rpm (2 ticks), daño 9, 25 % perforación.
            case RIFLE -> gun("tacz:ak47", 9, 600, 0.25, 30, 2.6, true, false, 0, 0);
            // M4A1: automático, 800 rpm (1,5 ticks), daño 7, 20 % perforación.
            case ASSAULT -> gun("tacz:m4a1", 7, 800, 0.20, 30, 2.2, true, false, 0, 0);
            // Carabinero: mismo M4A1, pero la unidad dispara a pulso cada 20 ticks (menor DPS, más aguante).
            case CARABINERO -> new GunProfile("tacz:m4a1", 7, 800, 0.20, 30,
                    (int) Math.ceil(2.2 * TPS), Math.max(kind.cooldown, 1200.0 / 800), false, 0, 0);
            // M249: automático, 750 rpm (1,6 ticks), daño 7,5, 30 % perforación, recarga 7,57 s.
            case GUNNER -> gun("tacz:m249", 7.5, 750, 0.30, 75, 7.57, true, false, 0, 0);
            // M870: 9 perdigones, 36 de daño total; recarga cartucho a cartucho (2,13 + 5 x 0,67 s).
            case SHOTGUN -> new GunProfile("tacz:m870", 36, 180, 0.25, 5,
                    (int) Math.ceil((2.13 + 5 * 0.67) * TPS), Math.max(kind.cooldown, 1200.0 / 180),
                    false, 0, 0);
            // AWP: 50 de daño, 60 % perforación, cargador de 5, cerrojo + cooldown de unidad 30 ticks.
            case SNIPER -> new GunProfile("tacz:ai_awp", 50, 171, 0.60, 5,
                    (int) Math.ceil(3.25 * TPS), Math.max(kind.cooldown, 1200.0 / 171), false, 0, 0);
            // Cazador: mismo AWP con cooldown de unidad 26 ticks (dispara algo más seguido).
            case CAZADOR -> new GunProfile("tacz:ai_awp", 50, 171, 0.60, 5,
                    (int) Math.ceil(3.25 * TPS), Math.max(kind.cooldown, 1200.0 / 171), false, 0, 0);
            // M320: 10 directo + 50 de explosión (radio 6), un cartucho y 3 s de recarga.
            case GRENADIER -> new GunProfile("tacz:m320", 10, 150, 0.0, 1,
                    (int) Math.ceil(3.0 * TPS), Math.max(kind.cooldown, 1200.0 / 150), true, 6, 50);
            default -> null;
        };
    }

    // ------------------------------------------------------------------ Infectados y oleadas

    /** Arquetipo de infectado (vida, daño por golpe, velocidad en bloques/s y armadura). */
    public record Enemy(String id, String label, double health, double damage, double speed, double armor) {}

    /** Velocidad como la usa FronteraDots: 1,5 x atributo / 0,23 (el zombi base). */
    private static double speed(double attribute) {
        return 1.5 * attribute / 0.23;
    }

    // Tabla de Infected.Kind (v53) más el zombi base.
    public static final Enemy CARNE_FRESCA = new Enemy("fresca", "Carne fresca", 14, 3, speed(0.34), 0);
    public static final Enemy INFECTADO = new Enemy("infectado", "Infectado", 20, 3, speed(0.23), 2);
    public static final Enemy GORDO = new Enemy("gordo", "Gordo", 70, 6, speed(0.18), 4);
    public static final Enemy EJECUTIVO = new Enemy("ejecutivo", "Ejecutivo", 40, 4, speed(0.26), 10);
    public static final Enemy ARPIA = new Enemy("arpia", "Arpía", 24, 4, speed(0.32), 0);

    public record Stack(Enemy enemy, int count) {}

    public record Wave(String name, List<Stack> stacks, double startDistance) {
        public int total() {
            int n = 0;
            for (Stack s : stacks) n += s.count();
            return n;
        }
    }

    public static List<Wave> waves() {
        return List.of(
                new Wave("Temprana (12)", List.of(new Stack(CARNE_FRESCA, 8), new Stack(INFECTADO, 4)), DEFAULT_DISTANCE),
                new Wave("Ruido (32)", List.of(new Stack(CARNE_FRESCA, 20), new Stack(INFECTADO, 8),
                        new Stack(GORDO, 3), new Stack(EJECUTIVO, 1)), DEFAULT_DISTANCE),
                new Wave("Nido (60)", List.of(new Stack(CARNE_FRESCA, 30), new Stack(INFECTADO, 15),
                        new Stack(GORDO, 8), new Stack(EJECUTIVO, 5), new Stack(ARPIA, 2)), DEFAULT_DISTANCE),
                new Wave("Blindados (18)", List.of(new Stack(EJECUTIVO, 12), new Stack(GORDO, 6)), DEFAULT_DISTANCE),
                new Wave("Enjambre (60)", List.of(new Stack(CARNE_FRESCA, 50), new Stack(ARPIA, 10)), DEFAULT_DISTANCE));
    }

    public static Wave wave(String name) {
        for (Wave w : waves()) if (w.name().equals(name)) return w;
        throw new IllegalArgumentException("Oleada desconocida: " + name);
    }

    // ------------------------------------------------------------------ Composiciones

    public record Composition(String name, List<UnitKind> units) {
        public int costValue() {
            int sum = 0;
            for (UnitKind k : units) sum += unitCost(k);
            return sum;
        }

        public int upkeep() {
            int sum = 0;
            for (UnitKind k : units) sum += k.upkeep();
            return sum;
        }

        public int supply() {
            int sum = 0;
            for (UnitKind k : units) sum += k.supply();
            return sum;
        }
    }

    private static List<UnitKind> repeat(UnitKind kind, int n) {
        List<UnitKind> list = new ArrayList<>(n);
        for (int i = 0; i < n; i++) list.add(kind);
        return list;
    }

    private static List<UnitKind> mix(Object... pairs) {
        List<UnitKind> list = new ArrayList<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            UnitKind kind = (UnitKind) pairs[i];
            int n = (Integer) pairs[i + 1];
            for (int j = 0; j < n; j++) list.add(kind);
        }
        return list;
    }

    public static List<Composition> compositions() {
        return List.of(
                new Composition("Guardia inicial TACZ", mix(UnitKind.ARCHER, 3, UnitKind.MARSHAL, 1)),
                new Composition("Guardia sin TACZ", mix(UnitKind.ARCHER, 3, UnitKind.MILITIA, 1)),
                new Composition("Milicia + arqueros", mix(UnitKind.MILITIA, 10, UnitKind.ARCHER, 5)),
                new Composition("Fusiles + apoyo", mix(UnitKind.RIFLE, 6, UnitKind.MEDIC, 1, UnitKind.DRUMMER, 1)),
                new Composition("Asalto + ametrallador", mix(UnitKind.ASSAULT, 3, UnitKind.GUNNER, 1,
                        UnitKind.MEDIC, 1)),
                new Composition("Escopetas + fusiles", mix(UnitKind.SHOTGUN, 4, UnitKind.RIFLE, 2,
                        UnitKind.SHIELD, 2, UnitKind.MEDIC, 1)),
                new Composition("Tesla + Gauss + mortero", mix(UnitKind.TESLA, 2, UnitKind.GAUSS, 2,
                        UnitKind.MORTAR, 2, UnitKind.MEDIC, 1)),
                new Composition("Coloso + cohetes + mortero", mix(UnitKind.COLOSSUS, 1, UnitKind.ROCKET, 2,
                        UnitKind.MORTAR, 1, UnitKind.ENGINEER, 1)),
                new Composition("Línea cuerpo a cuerpo", mix(UnitKind.MILITIA, 8, UnitKind.SPEARMAN, 4,
                        UnitKind.SHIELD, 2, UnitKind.DOG, 4, UnitKind.MEDIC, 1)),
                new Composition("Químicos + lanzallamas", mix(UnitKind.FLAMER, 4, UnitKind.ACID, 2,
                        UnitKind.CRYO, 2, UnitKind.MEDIC, 1)),
                new Composition("Sniper + granaderos", mix(UnitKind.SNIPER, 3, UnitKind.GRENADIER, 2,
                        UnitKind.SHIELD, 2, UnitKind.MEDIC, 1)),
                new Composition("Drones + torretas", mix(UnitKind.DRONE, 4, UnitKind.SENTRY, 2,
                        UnitKind.WALKER, 1, UnitKind.ENGINEER, 1)));
    }

    /** Una composición concreta del catálogo (o error si no existe). */
    public static Composition composition(String name) {
        for (Composition c : compositions()) if (c.name().equals(name)) return c;
        throw new IllegalArgumentException("Composición desconocida: " + name);
    }

    // ------------------------------------------------------------------ Costes y daño

    /** Valor de recursos de reclutar una unidad (madera + piedra + comida a precio de referencia 1). */
    public static int unitCost(UnitKind kind) {
        return kind.wood * REFERENCE_PRICES[0] + kind.stone * REFERENCE_PRICES[1]
                + kind.food * REFERENCE_PRICES[2];
    }

    /**
     * Daño tras armadura con la fórmula de Minecraft 1.21: la armadura efectiva (menos la perforación)
     * reduce entre armor/5 y armor - daño/(2 + armor/4), con tope de 20 puntos (80 %).
     */
    public static double afterArmor(double damage, double armor, double armorIgnore) {
        if (damage <= 0) return 0;
        double effective = Math.max(0, armor * (1.0 - armorIgnore));
        if (effective <= 0) return damage;
        double reduction = Math.min(20.0, Math.max(effective / 5.0, effective - damage / (2.0 + effective / 4.0)));
        return damage * (1.0 - reduction / 25.0);
    }

    // ------------------------------------------------------------------ Simulación

    private static final class Fighter {
        final UnitKind kind;
        double health;
        double attackTimer;
        int magazine;
        int reloadTimer;
        double buffedUntil = -1;
        boolean alive = true;
        double aliveTicks;
        int kills;
        double damageDealt;
        double damageTaken;
        double healingDone;
        int buffsApplied;

        Fighter(UnitKind kind) {
            this.kind = kind;
            this.health = kind.health;
            GunProfile gun = gunProfile(kind);
            this.magazine = gun == null ? 0 : gun.magazine();
        }
    }

    private static final class Foe {
        final Enemy type;
        double health;
        double pos;
        int attackTimer;
        boolean alive = true;

        Foe(Enemy type, double pos) {
            this.type = type;
            this.health = type.health();
            this.pos = pos;
        }
    }

    public record UnitStat(UnitKind kind, int initial, int survivors, int kills, double damageDealt,
                           double damageTaken, double healingDone, int buffsApplied, double lifetimeSeconds,
                           double damagePerCost) {}

    public record BattleResult(String composition, String wave, boolean victory, int ticks, double seconds,
                               int initialDefenders, int survivors, int enemiesTotal, int enemiesKilled,
                               double costValue, int upkeep, double damageDealt, double healingDone,
                               double damageTaken, double damagePerCost, double avgLifetimeSeconds,
                               List<UnitStat> units) {}

    public static BattleResult battle(Composition comp, Wave wave) {
        List<Fighter> defenders = new ArrayList<>();
        for (UnitKind kind : comp.units()) defenders.add(new Fighter(kind));
        List<Foe> enemies = new ArrayList<>();
        int index = 0;
        for (Stack stack : wave.stacks()) {
            for (int i = 0; i < stack.count(); i++) {
                enemies.add(new Foe(stack.enemy(), wave.startDistance() + index * 0.4));
                index++;
            }
        }
        double cost = 0;
        for (UnitKind kind : comp.units()) cost += unitCost(kind);

        int ticks = 0;
        for (; ticks < MAX_TICKS; ticks++) {
            // 1) Defensores: soporte primero para que cure/repare antes de los ataques del tick.
            for (Fighter f : defenders) {
                if (!f.alive) continue;
                f.aliveTicks++;
                if (f.attackTimer > 0) f.attackTimer -= 1;
                if (f.reloadTimer > 0) {
                    f.reloadTimer--;
                    if (f.reloadTimer == 0) {
                        GunProfile gun = gunProfile(f.kind);
                        f.magazine = gun == null ? 0 : gun.magazine();
                    }
                }
            }
            for (Fighter f : defenders) {
                if (!f.alive) continue;
                UnitKind kind = f.kind;
                if (kind.attack == UnitKind.Attack.HEAL || kind.attack == UnitKind.Attack.REPAIR) {
                    supportHeal(f, defenders, ticks);
                } else if (kind.attack == UnitKind.Attack.BUFF) {
                    cheer(f, defenders, enemies, ticks);
                } else {
                    attack(f, enemies, defenders, ticks);
                }
            }
            // Si no disparó/actuó este tick, el contador no guarda deuda negativa (evita ráfagas).
            for (Fighter f : defenders) {
                if (f.alive && f.attackTimer < 0) f.attackTimer = 0;
            }
            int aliveEnemies = aliveFoes(enemies);
            if (aliveEnemies == 0) {
                ticks++;
                break;
            }
            // 2) Enemigos: avanzan o muerden al defensor más adelantado que siga vivo.
            for (Foe e : enemies) {
                if (!e.alive) continue;
                if (aliveDefenders(defenders) == 0) break;
                if (e.pos > MELEE_REACH) {
                    e.pos = Math.max(MELEE_REACH, e.pos - e.type.speed() * TICK_SECONDS);
                } else {
                    if (e.attackTimer > 0) e.attackTimer--;
                    if (e.attackTimer <= 0) {
                        Fighter target = frontDefender(defenders);
                        if (target != null) {
                            double hit = Math.min(target.health, e.type.damage());
                            target.health -= hit;
                            target.damageTaken += hit;
                            if (target.health <= 0) target.alive = false;
                        }
                        e.attackTimer = ENEMY_ATTACK_TICKS;
                    }
                }
            }
            if (aliveDefenders(defenders) == 0) {
                ticks++;
                break;
            }
        }
        int survivors = aliveDefenders(defenders);
        int enemiesAlive = aliveFoes(enemies);
        boolean victory = enemiesAlive == 0; // un perro bomba que se inmola y limpia la oleada cuenta como victoria

        Map<UnitKind, UnitStat> byKind = new LinkedHashMap<>();
        Map<UnitKind, int[]> counts = new EnumMap<>(UnitKind.class);
        for (UnitKind kind : comp.units()) counts.computeIfAbsent(kind, k -> new int[3])[0]++;
        for (Fighter f : defenders) {
            int[] c = counts.get(f.kind);
            if (f.alive) c[1]++;
            c[2]++;
        }
        double totalDamage = 0, totalHealing = 0, totalTaken = 0, totalLife = 0;
        for (Map.Entry<UnitKind, int[]> entry : counts.entrySet()) {
            UnitKind kind = entry.getKey();
            int initial = entry.getValue()[0];
            int alive = entry.getValue()[1];
            int kills = 0;
            double dmg = 0, taken = 0, heal = 0, life = 0;
            int buffs = 0;
            for (Fighter f : defenders) {
                if (f.kind != kind) continue;
                kills += f.kills;
                dmg += f.damageDealt;
                taken += f.damageTaken;
                heal += f.healingDone;
                buffs += f.buffsApplied;
                life += f.aliveTicks;
            }
            double lifeSeconds = life / initial * TICK_SECONDS;
            double dmgPerCost = dmg / (unitCost(kind) * initial);
            byKind.put(kind, new UnitStat(kind, initial, alive, kills, dmg, taken, heal, buffs,
                    lifeSeconds, dmgPerCost));
            totalDamage += dmg;
            totalHealing += heal;
            totalTaken += taken;
            totalLife += life;
        }
        int enemiesKilled = 0;
        for (Foe e : enemies) if (!e.alive) enemiesKilled++;
        double avgLife = comp.units().isEmpty() ? 0 : totalLife / comp.units().size() * TICK_SECONDS;
        double damagePerCost = cost > 0 ? totalDamage / cost : 0;
        return new BattleResult(comp.name(), wave.name(), victory, ticks, ticks * TICK_SECONDS,
                comp.units().size(), survivors, wave.total(), enemiesKilled, cost, comp.upkeep(),
                totalDamage, totalHealing, totalTaken, damagePerCost, avgLife,
                new ArrayList<>(byKind.values()));
    }

    private static int aliveFoes(List<Foe> enemies) {
        int n = 0;
        for (Foe e : enemies) if (e.alive) n++;
        return n;
    }

    private static int aliveDefenders(List<Fighter> defenders) {
        int n = 0;
        for (Fighter f : defenders) if (f.alive) n++;
        return n;
    }

    private static Fighter frontDefender(List<Fighter> defenders) {
        Fighter best = null;
        for (Fighter f : defenders) {
            if (!f.alive) continue;
            if (best == null || f.kind.role() < best.kind.role()) best = f;
        }
        return best;
    }

    private static void supportHeal(Fighter f, List<Fighter> defenders, int tick) {
        if (f.attackTimer > 0) return;
        boolean repair = f.kind.attack == UnitKind.Attack.REPAIR;
        Fighter patient = null;
        double lowest = 1.0;
        for (Fighter ally : defenders) {
            if (ally == f || !ally.alive) continue;
            if (repair != ally.kind.isMachine()) continue;
            if (ally.health >= ally.kind.health) continue;
            double frac = ally.health / ally.kind.health;
            if (frac < lowest) {
                lowest = frac;
                patient = ally;
            }
        }
        if (patient == null) return;
        double heal = Math.min(f.kind.damage, patient.kind.health - patient.health);
        patient.health += heal;
        f.healingDone += heal;
        f.attackTimer += f.kind.cooldown;
    }

    private static void cheer(Fighter f, List<Fighter> defenders, List<Foe> enemies, int tick) {
        if (f.attackTimer > 0) return;
        boolean enemyNear = false;
        for (Foe e : enemies) {
            if (e.alive && e.pos <= f.kind.range) {
                enemyNear = true;
                break;
            }
        }
        if (!enemyNear) return;
        int affected = 0;
        for (Fighter ally : defenders) {
            if (!ally.alive) continue; // todos los aliados están en x = 0, dentro del alcance
            ally.buffedUntil = tick + DRUM_BUFF_TICKS;
            affected++;
        }
        f.buffsApplied += affected;
        f.attackTimer += f.kind.cooldown;
    }

    private static Foe nearest(List<Foe> enemies, double maxDistance) {
        Foe best = null;
        for (Foe e : enemies) {
            if (!e.alive || e.pos > maxDistance) continue;
            if (best == null || e.pos < best.pos) best = e;
        }
        return best;
    }

    /** Enemigos vivos dentro de un radio del punto center, los más cercanos primero, como mucho max. */
    private static List<Foe> areaTargets(List<Foe> enemies, double center, double radius, int max) {
        List<Foe> out = new ArrayList<>();
        for (Foe e : enemies) {
            if (e.alive && Math.abs(e.pos - center) <= radius) out.add(e);
        }
        out.sort((a, b) -> {
            int c = Double.compare(Math.abs(a.pos - center), Math.abs(b.pos - center));
            return c != 0 ? c : Double.compare(a.pos, b.pos);
        });
        return out.size() > max ? out.subList(0, max) : out;
    }

    /** Enemigos vivos en la línea de fuego (x = 0 hacia delante) hasta reach, los primeros max. */
    private static List<Foe> lineTargets(List<Foe> enemies, double reach, int max) {
        List<Foe> out = new ArrayList<>();
        for (Foe e : enemies) {
            if (e.alive && e.pos <= reach) out.add(e);
        }
        out.sort((a, b) -> Double.compare(a.pos, b.pos));
        return out.size() > max ? out.subList(0, max) : out;
    }

    private static void attack(Fighter f, List<Foe> enemies, List<Fighter> defenders, int tick) {
        if (f.attackTimer > 0) return;
        UnitKind kind = f.kind;
        GunProfile gun = gunProfile(kind);
        if (gun != null) {
            if (f.reloadTimer > 0 || f.magazine <= 0) return;
        }
        double reach = kind.range + (kind.attack == UnitKind.Attack.MELEE ? 0.3 : 0);
        Foe target = nearest(enemies, reach);
        if (target == null) return;

        boolean buffed = tick < f.buffedUntil;
        float bonus = buffed && kind.attack != UnitKind.Attack.GUN ? DRUM_BONUS_DAMAGE : 0;
        if (gun != null) {
            f.magazine--;
            f.attackTimer += gun.intervalTicks();
            if (gun.explosive()) {
                double primary = gun.damage() + gun.explosionDamage();
                for (Foe e : areaTargets(enemies, target.pos, gun.explosionRadius(), CAP_M320)) {
                    double raw = e == target ? primary : gun.explosionDamage();
                    hit(f, e, raw, gun.armorIgnore());
                }
            } else {
                hit(f, target, gun.damage(), gun.armorIgnore());
            }
            if (f.magazine <= 0) f.reloadTimer = gun.reloadTicks();
            return;
        }

        f.attackTimer += kind.cooldown;
        switch (kind.attack) {
            case MELEE, ARROW -> hit(f, target, kind.damage + bonus, 0);
            case GRENADE -> {
                double radius = kind == UnitKind.MORTAR ? 5 : 3.5;
                int cap = kind == UnitKind.MORTAR ? CAP_MORTAR : CAP_GRENADE;
                for (Foe e : areaTargets(enemies, target.pos, radius, cap)) {
                    hit(f, e, kind.damage + bonus, 0);
                }
            }
            case ACID -> {
                for (Foe e : areaTargets(enemies, target.pos, 3, CAP_ACID)) {
                    hit(f, e, kind.damage + bonus, 0);
                }
            }
            case FLAME, FROST -> {
                for (Foe e : lineTargets(enemies, reach, CAP_FLAME)) {
                    hit(f, e, kind.damage + bonus, 0);
                }
            }
            case SLAM -> {
                for (Foe e : lineTargets(enemies, kind.range, CAP_SLAM)) {
                    hit(f, e, kind.damage + bonus, 0);
                }
            }
            case TESLA -> {
                Foe current = target;
                List<Foe> remaining = new ArrayList<>(enemies);
                for (int jump = 0; jump < 5 && current != null; jump++) {
                    hit(f, current, kind.damage + bonus, 0);
                    final double from = current.pos;
                    remaining.remove(current);
                    Foe next = null;
                    double best = 6.0;
                    for (Foe e : remaining) {
                        if (!e.alive) continue;
                        double d = Math.abs(e.pos - from);
                        if (d <= best) {
                            best = d;
                            next = e;
                        }
                    }
                    current = next;
                }
            }
            case RAIL -> {
                for (Foe e : lineTargets(enemies, reach, CAP_RAIL)) {
                    hit(f, e, kind.damage + bonus, 0);
                }
            }
            case BOMB -> {
                for (Foe e : lineTargets(enemies, 4.5, CAP_BOMB)) {
                    hit(f, e, kind.damage + bonus, 0);
                }
                f.alive = false; // se inmola como en SoldierEntity.attack(BOMB)
            }
            default -> {}
        }
    }

    private static void hit(Fighter f, Foe e, double raw, double armorIgnore) {
        if (!e.alive || raw <= 0) return;
        double dealt = Math.min(e.health, afterArmor(raw, e.type.armor(), armorIgnore));
        e.health -= dealt;
        f.damageDealt += dealt;
        if (e.health <= 1e-9) {
            e.health = 0;
            e.alive = false;
            f.kills++;
        }
    }

    // ------------------------------------------------------------------ Fichas y duelos

    public record UnitCard(UnitKind kind, int cost, int upkeep, int supply, int trainSeconds, String roleName,
                           double health, double dpsSingle, double alphaDamage, double dpsPerCost,
                           double armorIgnore, String weapon, boolean retired) {}

    public static String roleName(UnitKind kind) {
        return switch (kind.role()) {
            case UnitKind.TANK -> "tanque";
            case UnitKind.MELEE_LINE -> "cuerpo a cuerpo";
            case UnitKind.FIRE_LINE -> "línea de fuego";
            case UnitKind.RANGED -> "distancia";
            case UnitKind.SUPPORT -> "apoyo";
            default -> "?";
        };
    }

    private static double sustainedDps(UnitKind kind) {
        switch (kind.attack) {
            case HEAL, REPAIR, BUFF -> {
                return 0;
            }
            case BOMB -> {
                return 0; // un solo uso; su daño queda en la ficha y en el duelo
            }
            case GUN -> {
                GunProfile g = gunProfile(kind);
                if (g == null) return 0;
                double perTarget = g.damage() + g.explosionDamage();
                double cycleSeconds = ((g.magazine() - 1) * g.intervalTicks()
                        + Math.max(g.intervalTicks(), g.reloadTicks())) * TICK_SECONDS;
                return g.magazine() * perTarget / cycleSeconds;
            }
            default -> {
                return (double) kind.damage * TPS / kind.cooldown;
            }
        }
    }

    private static double alphaDamage(UnitKind kind) {
        GunProfile g = gunProfile(kind);
        if (g != null) return g.damage() + g.explosionDamage();
        return kind.damage;
    }

    public static UnitCard card(UnitKind kind) {
        GunProfile g = gunProfile(kind);
        double dps = sustainedDps(kind);
        int cost = unitCost(kind);
        return new UnitCard(kind, cost, kind.upkeep(), kind.supply(), kind.trainSeconds(), roleName(kind),
                kind.health, dps, alphaDamage(kind), cost > 0 ? dps / cost : 0,
                g == null ? 0 : g.armorIgnore(), gunDescription(kind), kind.retired());
    }

    private static String gunDescription(UnitKind kind) {
        GunProfile g = gunProfile(kind);
        if (g == null) return switch (kind.attack) {
            case MELEE -> "cuerpo a cuerpo";
            case ARROW -> "arco/ballesta";
            case GRENADE -> kind == UnitKind.MORTAR ? "área radio 5" : "área radio 3,5";
            case FLAME -> "cono";
            case FROST -> "cono + ralentiza";
            case ACID -> "área radio 3 + podredumbre";
            case TESLA -> "cadena hasta 5";
            case SLAM -> "área radio " + kind.range;
            case RAIL -> "línea perforante";
            case BOMB -> "área radio 4,5, un uso";
            case HEAL -> "cura " + (int) kind.damage;
            case REPAIR -> "repara " + (int) kind.damage;
            case BUFF -> "+3 daño / velocidad";
            default -> kind.attack.name();
        };
        return g.id() + (g.explosive() ? " (explosivo r" + (int) g.explosionRadius() + ")" : "")
                + ", " + (int) g.magazine() + " balas, " + fmt(g.rpm(), 0) + " rpm";
    }

    public static List<UnitCard> cards() {
        List<UnitCard> out = new ArrayList<>();
        for (UnitKind kind : UnitKind.values()) out.add(card(kind));
        return out;
    }

    /** Duelo de referencia: una unidad sola contra 6 infectados (20 de vida, armadura 2) a 30 bloques. */
    public static BattleResult duel(UnitKind kind) {
        Wave duelWave = new Wave("Duelo (6 infectados)", List.of(new Stack(INFECTADO, 6)), DUEL_DISTANCE);
        return battle(new Composition("1×" + kind.label, List.of(kind)), duelWave);
    }

    public static boolean combatUnit(UnitKind kind) {
        return kind.attack != UnitKind.Attack.HEAL && kind.attack != UnitKind.Attack.REPAIR
                && kind.attack != UnitKind.Attack.BUFF && kind != UnitKind.DRIVER;
    }

    /** Pila de una sola clase con presupuesto común (redondea hacia abajo). */
    public static Composition pureStack(UnitKind kind, int budget) {
        int n = Math.max(1, budget / Math.max(1, unitCost(kind)));
        return new Composition(n + "×" + kind.label, repeat(kind, n));
    }

    // ------------------------------------------------------------------ Detección de dominancia

    public record Finding(UnitKind kind, String verdict, double duelDamagePerCost, double dpsPerCost,
                          double metricVsMedian, int equalBudgetWins, String detail) {}

    /**
     * Heurística determinista para revisar unidades, no sentencia de equilibrio:
     * <ul>
     *   <li>Calcula el daño por recurso del duelo (1 unidad contra 6 infectados) y su mediana.</li>
     *   <li>Prueba una pila pura de cada unidad con {@link #EQUAL_BUDGET} de valor contra las oleadas
     *       temprana, de ruido y nido.</li>
     *   <li>Marca "dominante" si gana las tres a igual presupuesto y su DPS/coste te&oacute;rico es
     *       &ge; 0,4 o su daño/coste en el nido es &ge; 4.</li>
     *   <li>Marca "inútil/dudosa" si no gana ninguna a igual presupuesto y adem&aacute;s su duelo queda por
     *       debajo de 0,5 veces la mediana o su DPS/coste es &lt; 0,03.</li>
     *   <li>Las de apoyo (curaci&oacute;n, reparaci&oacute;n, tambor) se listan aparte.</li>
     * </ul>
     */
    public static List<Finding> dominanceReport() {
        List<Double> values = new ArrayList<>();
        Map<UnitKind, Double> duelCost = new EnumMap<>(UnitKind.class);
        Map<UnitKind, Double> dpsCost = new EnumMap<>(UnitKind.class);
        Map<UnitKind, UnitCard> cards = new EnumMap<>(UnitKind.class);
        for (UnitKind kind : UnitKind.values()) {
            if (kind.retired()) continue;
            UnitCard c = card(kind);
            cards.put(kind, c);
            dpsCost.put(kind, c.dpsPerCost());
            if (!combatUnit(kind)) continue;
            double value = duel(kind).damagePerCost();
            duelCost.put(kind, value);
            values.add(value);
        }
        values.sort(Double::compareTo);
        double median = values.isEmpty() ? 0 : values.get(values.size() / 2);
        List<Wave> testWaves = waves();
        List<Finding> out = new ArrayList<>();
        for (UnitKind kind : UnitKind.values()) {
            if (kind.retired()) continue;
            if (!combatUnit(kind)) {
                out.add(new Finding(kind, "apoyo", 0, dpsCost.getOrDefault(kind, 0.0), 0, 0,
                        "sin daño directo; se valora en composición (" + gunDescription(kind) + ")"));
                continue;
            }
            double value = duelCost.getOrDefault(kind, 0.0);
            double ratio = median > 0 ? value / median : 0;
            Composition stack = pureStack(kind, EQUAL_BUDGET);
            int wins = 0;
            for (int i = 0; i < 3; i++) if (battle(stack, testWaves.get(i)).victory()) wins++;
            BattleResult nest = battle(stack, testWaves.get(2));
            UnitCard c = cards.get(kind);
            String verdict;
            if (wins == 3 && (c.dpsPerCost() >= 0.4 || nest.damagePerCost() >= 4.0)) {
                verdict = "dominante";
            } else if (wins == 0 && (ratio < 0.5 || c.dpsPerCost() < 0.03)) {
                verdict = "inútil/dudosa";
            } else {
                verdict = "normal";
            }
            String detail = String.format(Locale.ROOT,
                    "duelo: %.2f daño/recurso (mediana %.2f, x%.2f); gana %d/3 a igual presupuesto; "
                            + "daño/coste en nido %.2f",
                    value, median, ratio, wins, nest.damagePerCost());
            out.add(new Finding(kind, verdict, value, dpsCost.getOrDefault(kind, 0.0), ratio, wins, detail));
        }
        return out;
    }

    // ------------------------------------------------------------------ Emplazamientos de Defenses.java

    public record Emplacement(String name, int cost, int garrison, double range, double dps, String note) {}

    /**
     * Armas automáticas de {@code Defenses.java}: copia de sus constantes (no se pueden llamar sin un
     * ServerLevel). El dps es el daño sostenido por segundo contra un solo objetivo; entre paréntesis va
     * el potencial si el ataque es de área o en cadena. El silo y el dirigible gastan munición y tienen
     * mucho daño por golpe pero poco DPS medio.
     */
    public static List<Emplacement> emplacements() {
        return List.of(
                new Emplacement("Ballesta (nivel 1)", 140, 3, 32, 10.0,
                        "FronteraDots.fight: 10 daño/s por nivel; no gasta munición"),
                new Emplacement("Nido de ametralladoras (nivel 1)", 240, 3, 40, 12.0,
                        "10 ticks por ráfaga de 6 (radio 1,8), sin munición"),
                new Emplacement("Vagón ametrallador (nivel 1)", 120, 0, 40, 12.0,
                        "Igual que el nido; requiere tren"),
                new Emplacement("Silo de misiles (nivel 1)", 750, 0, 48, 1.0,
                        "45 de daño en radio 9 cada 45 s (nivel 3: cada 25 s), 10 hierro + 10 carbón por misil"),
                new Emplacement("Dirigibles (nivel 1)", 700, 0, 32, 2.5,
                        "3 bombas de 25 en radio 5 cada 30 s (potencial 75 por salida), 4 hierro + 8 carbón"),
                new Emplacement("Aguja Tesla (nivel 1)", 900, 0, 48, 8.0,
                        "16 de daño por objetivo cada 2 s; hasta 5 saltos (potencial 40/s), radio 40+8·nivel"));
    }

    // ------------------------------------------------------------------ Informe

    private static String fmt(double v, int decimals) {
        return String.format(Locale.ROOT, "%." + decimals + "f", v);
    }

    private static String yes(boolean victory) {
        return victory ? "V" : "D";
    }

    public static void main(String[] args) {
        PrintWriter out = new PrintWriter(System.out, true, StandardCharsets.UTF_8);
        out.println("# Informe del simulador de combate (RTS Colony)");
        out.println();
        out.println("Generado por `CombatSim` (Java puro). Usa `UnitKind`, la tabla de `Infected` y los datos");
        out.println("de armas TACZ 1.2.0; es un modelo 1D determinista, no una partida real.");
        out.println();

        out.println("## Fichas de unidad (sostenido con recarga; daño por coste = DPS / coste)");
        out.println();
        out.println("| Unidad | Rol | Coste | Mant. | Plazas | Vida | DPS 1 objetivo | Golpe/área | DPS/coste | Arma |");
        out.println("|---|---|---:|---:|---:|---:|---:|---:|---:|---|");
        for (UnitCard c : cards()) {
            out.printf(Locale.ROOT, "| %s%s | %s | %d | %d | %d | %.0f | %.2f | %.0f | %.3f | %s |%n",
                    c.kind().label, c.retired() ? " (retirada)" : "", c.roleName(), c.cost(), c.upkeep(),
                    c.supply(), c.health(), c.dpsSingle(), c.alphaDamage(), c.dpsPerCost(), c.weapon());
        }
        out.println();

        out.println("## Duelo de referencia (1 unidad contra 6 infectados a 30 bloques)");
        out.println();
        out.println("| Unidad | Resultado | Tiempo (s) | Vida media (s) | Bajas | Daño | Daño/coste |");
        out.println("|---|---|---:|---:|---:|---:|---:|");
        for (UnitKind kind : UnitKind.values()) {
            BattleResult r = duel(kind);
            out.printf(Locale.ROOT, "| %s | %s | %.1f | %.1f | %d/%d | %.0f | %.2f |%n",
                    kind.label, r.victory() ? "gana" : "pierde", r.seconds(), r.avgLifetimeSeconds(),
                    r.enemiesKilled(), r.enemiesTotal(), r.damageDealt(), r.damagePerCost());
        }
        out.println();

        out.println("## Oleadas representativas");
        out.println();
        out.println("| Oleada | Composición | Total | Vida total |");
        out.println("|---|---|---:|---:|");
        for (Wave w : waves()) {
            StringBuilder comp = new StringBuilder();
            double hp = 0;
            int total = 0;
            for (Stack s : w.stacks()) {
                if (!comp.isEmpty()) comp.append(", ");
                comp.append(s.count()).append("× ").append(s.enemy().label());
                hp += s.count() * s.enemy().health();
                total += s.count();
            }
            out.printf(Locale.ROOT, "| %s | %s | %d | %.0f |%n", w.name(), comp, total, hp);
        }
        out.println();

        out.println("## Composiciones contra oleadas (V = victoria, D = derrota; sobrevivientes y segundos)");
        out.println();
        out.print("| Composición | Coste | Mant. |");
        for (Wave w : waves()) out.print(" " + w.name() + " |");
        out.println();
        out.print("|---|---:|---:|");
        for (int i = 0; i < waves().size(); i++) out.print("---|");
        out.println();
        List<Composition> comps = compositions();
        for (Composition c : comps) {
            out.printf(Locale.ROOT, "| %s | %d | %d |", c.name(), c.costValue(), c.upkeep());
            for (Wave w : waves()) {
                BattleResult r = battle(c, w);
                out.printf(Locale.ROOT, " %s %d/%d %.0fs |", yes(r.victory()), r.survivors(),
                        r.initialDefenders(), r.seconds());
            }
            out.println();
        }
        out.println();

        out.println("## Detalle por composición (daño por recurso y vida media)");
        out.println();
        out.println("| Composición | Oleada | Resultado | Tiempo (s) | Bajas enemigas | Daño | Curación | Daño/coste | Vida media (s) |");
        out.println("|---|---|---|---:|---:|---:|---:|---:|---:|");
        for (Composition c : comps) {
            Wave best = waves().get(2); // Nido (60) como escenario común de estrés
            BattleResult r = battle(c, best);
            out.printf(Locale.ROOT, "| %s | %s | %s | %.1f | %d/%d | %.0f | %.0f | %.2f | %.1f |%n",
                    c.name(), best.name(), r.victory() ? "victoria" : "derrota", r.seconds(),
                    r.enemiesKilled(), r.enemiesTotal(), r.damageDealt(), r.healingDone(),
                    r.damagePerCost(), r.avgLifetimeSeconds());
        }
        out.println();

        out.println("## Comparación a igual presupuesto (" + EQUAL_BUDGET + " de valor)");
        out.println();
        out.println("| Unidad | Nº | Oleada temprana | Oleada de ruido | Nido | Daño/coste (nido) |");
        out.println("|---|---:|---|---|---|---:|");
        for (UnitKind kind : UnitKind.values()) {
            if (kind.retired()) continue;
            Composition stack = pureStack(kind, EQUAL_BUDGET);
            BattleResult early = battle(stack, waves().get(0));
            BattleResult noise = battle(stack, waves().get(1));
            BattleResult nest = battle(stack, waves().get(2));
            out.printf(Locale.ROOT, "| %s | %d | %s %d/%d | %s %d/%d | %s %d/%d | %.2f |%n",
                    kind.label, stack.units().size(),
                    yes(early.victory()), early.survivors(), early.initialDefenders(),
                    yes(noise.victory()), noise.survivors(), noise.initialDefenders(),
                    yes(nest.victory()), nest.survivors(), nest.initialDefenders(), nest.damagePerCost());
        }
        out.println();

        out.println("## Detección de unidades dominantes o dudosas (duelo + igual presupuesto)");
        out.println();
        out.println("| Unidad | Veredicto | Gana 3 oleadas | Daño/coste en duelo | DPS/coste teórico | vs mediana | Detalle |");
        out.println("|---|---|---:|---:|---:|---:|---|");
        for (Finding f : dominanceReport()) {
            out.printf(Locale.ROOT, "| %s | %s | %d/3 | %.2f | %.3f | %.2f | %s |%n",
                    f.kind().label, f.verdict(), f.equalBudgetWins(), f.duelDamagePerCost(),
                    f.dpsPerCost(), f.metricVsMedian(), f.detail());
        }
        out.println();

        out.println("## Armas automáticas de Defenses.java (referencia)");
        out.println();
        out.println("| Emplazamiento | Coste | Plazas | Alcance | DPS 1 objetivo | Nota |");
        out.println("|---|---:|---:|---:|---:|---|");
        for (Emplacement e : emplacements()) {
            out.printf(Locale.ROOT, "| %s | %d | %d | %.0f | %.2f | %s |%n",
                    e.name(), e.cost(), e.garrison(), e.range(), e.dps(), e.note());
        }
        out.flush();
    }
}
