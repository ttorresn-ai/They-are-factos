package com.ejemplo.rtscolony.sbw;

import static com.ejemplo.rtscolony.BuildingType.AIRPORT;
import static com.ejemplo.rtscolony.BuildingType.AIR_DEFENSE;
import static com.ejemplo.rtscolony.BuildingType.ARSENAL;
import static com.ejemplo.rtscolony.BuildingType.ARTILLERY_PARK;
import static com.ejemplo.rtscolony.BuildingType.GARAGE;
import static com.ejemplo.rtscolony.BuildingType.HELIPAD;
import static com.ejemplo.rtscolony.BuildingType.NAVAL_YARD;
import static com.ejemplo.rtscolony.BuildingType.TANK_FACTORY;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Research;

/**
 * Lo que fabrica cada edificio de Superb Warfare. Los costos están en el orden
 * madera, piedra, hierro, carbón, cobre, oro, diamante. Se ajustan aquí.
 * El orden del enum viaja por la red y se guarda por nombre.
 */
public enum SwProduct {
    // ---------- Garaje ----------
    WHEELCHAIR(GARAGE, "Silla de ruedas", "wheel_chair", Research.MOTORS, 1, 15, 20, 0, 10, 5, 5, 0, 0),
    PICKUP(GARAGE, "Camioneta", "sodayo_pick_up", Research.MOTORS, 1, 40, 40, 20, 60, 30, 20, 0, 0),
    TRUCK(GARAGE, "Camión", "truck", Research.MOTORS, 1, 60, 80, 20, 90, 40, 20, 0, 0),
    PICKUP_HMG(GARAGE, "Camioneta HMG", "sodayo_pick_up_hmg", Research.MOUNTS, 1, 60, 40, 20, 90, 40, 30, 0, 0),
    PICKUP_ROCKET(GARAGE, "Camioneta cohetes", "sodayo_pick_up_rocket", Research.MOUNTS, 2, 75, 40, 20, 110, 40, 30, 50, 0),
    PICKUP_TOW(GARAGE, "Camioneta TOW", "sodayo_pick_up_tow", Research.MOUNTS, 2, 75, 40, 20, 110, 40, 30, 60, 0),

    // ---------- Fábrica de blindados ----------
    LAV_150(TANK_FACTORY, "LAV-150", "lav_150", Research.ARMOR, 1, 120, 0, 60, 200, 80, 40, 50, 0),
    LAV_25(TANK_FACTORY, "LAV-25", "lav_25", Research.ARMOR, 1, 140, 0, 60, 230, 90, 60, 80, 0),
    BMP_2(TANK_FACTORY, "BMP-2", "bmp_2", Research.ARMOR, 2, 160, 0, 80, 260, 100, 60, 100, 0),
    BRADLEY(TANK_FACTORY, "M2 Bradley", "bradley", Research.ARMOR, 2, 160, 0, 80, 270, 100, 70, 120, 0),
    ZTZ_99A(TANK_FACTORY, "ZTZ-99A", "ztz_99a", Research.BATTLE_TANKS, 2, 240, 0, 100, 450, 180, 100, 250, 5),
    T_90A(TANK_FACTORY, "T-90A", "t_90a", Research.BATTLE_TANKS, 2, 240, 0, 100, 430, 180, 90, 230, 5),
    M1A2(TANK_FACTORY, "M1A2 Abrams", "m_1a_2", Research.BATTLE_TANKS, 3, 270, 0, 100, 500, 200, 110, 300, 8),
    YX_100(TANK_FACTORY, "YX-100", "yx_100", Research.BATTLE_TANKS, 3, 270, 0, 100, 520, 200, 120, 320, 8),
    PRISM_TANK(TANK_FACTORY, "Tanque prisma", "prism_tank", Research.DIRECTED_ENERGY, 3, 300, 0, 100, 500, 200, 300, 500, 40),

    // ---------- Artillería ----------
    MORTAR(ARTILLERY_PARK, "Mortero", "mortar", Research.ARTILLERY, 1, 30, 20, 0, 40, 10, 0, 0, 0),
    TOW(ARTILLERY_PARK, "Lanzador TOW", "tow", Research.ARTILLERY, 1, 45, 20, 0, 70, 20, 20, 0, 0),
    TYPE_63(ARTILLERY_PARK, "Type-63 MLRS", "type_63", Research.ARTILLERY, 1, 60, 40, 20, 100, 30, 20, 0, 0),
    PLZ_05(ARTILLERY_PARK, "PLZ-05", "plz_05", Research.SELF_PROPELLED, 2, 240, 0, 100, 420, 160, 100, 250, 5),
    ARCHER(ARTILLERY_PARK, "FH-77BW Archer", "fh_77bw", Research.SELF_PROPELLED, 2, 240, 0, 100, 420, 160, 110, 250, 5),
    MLE_1934(ARTILLERY_PARK, "Cañón Mle1934", "mle_1934", Research.HEAVY_GUNS, 2, 180, 0, 200, 350, 60, 40, 150, 0),
    MK_42(ARTILLERY_PARK, "Cañón Mk42", "mk_42", Research.HEAVY_GUNS, 2, 200, 0, 200, 380, 80, 80, 200, 0),
    BL_132(ARTILLERY_PARK, "Cañón BL-132", "bl_132", Research.HEAVY_GUNS, 3, 240, 0, 250, 500, 100, 80, 250, 5),
    ANNIHILATOR(ARTILLERY_PARK, "Aniquilador", "annihilator", Research.DIRECTED_ENERGY, 3, 420, 0, 400, 800, 300, 500, 900, 80),

    // ---------- Defensa antiaérea ----------
    LAV_AD(AIR_DEFENSE, "LAV-AD", "lav_ad", Research.ANTI_AIR, 1, 160, 0, 60, 260, 90, 100, 150, 0),
    HPJ_11(AIR_DEFENSE, "CIWS H/PJ-11", "hpj_11", Research.ANTI_AIR, 1, 150, 0, 100, 300, 60, 120, 180, 0),
    LASER_TOWER(AIR_DEFENSE, "Torre láser", "laser_tower", Research.DIRECTED_ENERGY, 2, 180, 0, 80, 120, 30, 150, 200, 15),
    WAVEFORCE(AIR_DEFENSE, "Torre Wave-Force", "waveforce_tower", Research.DIRECTED_ENERGY, 3, 300, 0, 150, 250, 80, 300, 400, 30),

    // ---------- Helipuerto ----------
    DRONE(HELIPAD, "Dron", "drone", Research.ROTORS, 1, 30, 10, 0, 20, 10, 30, 0, 0),
    AH_6(HELIPAD, "AH-6 Little Bird", "ah_6", Research.ROTORS, 1, 180, 0, 0, 220, 100, 100, 200, 0),
    MI_28(HELIPAD, "Mi-28", "mi_28", Research.ATTACK_HELI, 2, 300, 0, 0, 450, 180, 160, 450, 10),

    // ---------- Aeropuerto (pista: tramos rectos seguidos) ----------
    TOM_6(AIRPORT, "Tom F6F", "tom_6", Research.AVIATION, 1, 10, 150, 150, 0, 120, 80, 40, 100, 0),
    JU_87(AIRPORT, "Ju-87 Stuka", "ju_87", Research.AVIATION, 1, 10, 180, 120, 0, 180, 100, 60, 150, 0),
    A_10(AIRPORT, "A-10", "a_10a", Research.JETS, 2, 14, 300, 0, 0, 500, 220, 200, 500, 15),
    J_16(AIRPORT, "J-16", "j_16", Research.JETS, 2, 14, 330, 0, 0, 550, 250, 250, 650, 20),
    KV_16(AIRPORT, "KV-16 Ghost", "kv_16", Research.JETS, 3, 14, 360, 0, 0, 500, 250, 300, 800, 40),
    AC_130(AIRPORT, "AC-130H", "ac_130h", Research.HEAVY_AIR, 3, 18, 420, 0, 0, 800, 350, 250, 900, 30),
    KIROV(AIRPORT, "Dirigible Kirov", "kirov", Research.HEAVY_AIR, 3, 4, 480, 200, 0, 900, 500, 300, 1000, 50),

    // ---------- Astillero ----------
    TINY_BOAT(NAVAL_YARD, "Bote ligero", "tiny_speedboat", Research.NAVAL, 1, 30, 80, 0, 20, 10, 5, 0, 0),
    SPEEDBOAT(NAVAL_YARD, "Lancha rápida", "speedboat", Research.NAVAL, 1, 75, 150, 0, 90, 40, 30, 50, 0),

    // ---------- Suministros (objetos): se entregan al momento ----------
    REPAIR_TOOL(ARSENAL, "Herramienta rep.", "repair_tool", null, 1, 20, 0, 15, 0, 5, 0),
    HANDGUN_AMMO(ARSENAL, "Caja 9mm", "handgun_ammo_box", null, 4, 0, 0, 8, 4, 2, 0),
    RIFLE_AMMO(ARSENAL, "Caja de fusil", "rifle_ammo_box", null, 4, 0, 0, 10, 6, 3, 0),
    SHOTGUN_AMMO(ARSENAL, "Caja escopeta", "shotgun_ammo_box", null, 4, 0, 0, 10, 6, 3, 0),
    SNIPER_AMMO(ARSENAL, "Caja francotir.", "sniper_ammo_box", null, 2, 0, 0, 14, 8, 4, 0),
    BATTERY(ARSENAL, "Batería media", "medium_battery_pack", Research.MOTORS, 1, 0, 0, 20, 20, 30, 0),
    VEHICLE_KEY(GARAGE, "Llave vehículo", "vehicle_key", Research.MOTORS, 1, 0, 0, 5, 0, 0, 0),
    HEAVY_AMMO(GARAGE, "Munición pesada", "heavy_ammo", Research.MOUNTS, 64, 0, 0, 30, 20, 10, 0),
    AP_SHELL(TANK_FACTORY, "Proyectil AP", "large_shell_ap", Research.BATTLE_TANKS, 8, 0, 20, 40, 20, 0, 0),
    HE_SHELL(TANK_FACTORY, "Proyectil HE", "large_shell_he", Research.BATTLE_TANKS, 8, 0, 20, 30, 30, 0, 0),
    SMALL_AP(TANK_FACTORY, "Cañón peq. AP", "small_shell_ap", Research.ARMOR, 64, 0, 0, 30, 20, 0, 0),
    TOW_AMMO(TANK_FACTORY, "Misil TOW", "tow_missile", Research.ARMOR, 4, 0, 0, 30, 20, 20, 0),
    MORTAR_AMMO(ARTILLERY_PARK, "Mortero x16", "mortar_shell", Research.ARTILLERY, 16, 0, 10, 20, 20, 0, 0),
    ROCKET_AMMO(ARTILLERY_PARK, "Cohete medio HE", "medium_rocket_he", Research.ARTILLERY, 12, 0, 0, 30, 30, 10, 0),
    ARTY_SHELL(ARTILLERY_PARK, "Obús HE", "large_shell_he", Research.SELF_PROPELLED, 8, 0, 20, 30, 30, 0, 0),
    SPOTTER(ARTILLERY_PARK, "Indicador tiro", "artillery_indicator", Research.ARTILLERY, 1, 10, 0, 10, 0, 20, 0),
    AA_SHELL(AIR_DEFENSE, "Proyectil AA", "small_shell_aa", Research.ANTI_AIR, 64, 0, 0, 30, 30, 10, 0),
    AA_MISSILE(AIR_DEFENSE, "Misil AA medio", "medium_anti_air_missile", Research.ANTI_AIR, 4, 0, 0, 50, 30, 30, 0),
    MONITOR(HELIPAD, "Control de dron", "monitor", Research.ROTORS, 1, 0, 0, 10, 0, 20, 0),
    HELI_ROCKET(HELIPAD, "Cohetes peq.", "small_rocket", Research.ROTORS, 24, 0, 0, 30, 30, 10, 0),
    HELI_AGM(HELIPAD, "Misil aire-tierra", "medium_anti_ground_missile", Research.ATTACK_HELI, 4, 0, 0, 50, 40, 30, 0),
    BOMB_SMALL(AIRPORT, "Bomba ligera", "small_aerial_bomb", Research.AVIATION, 8, 0, 0, 40, 40, 0, 0),
    BOMB_MEDIUM(AIRPORT, "Bomba media", "medium_aerial_bomb", Research.JETS, 4, 0, 0, 60, 60, 0, 0),
    BOMB_LARGE(AIRPORT, "Bomba pesada", "large_aerial_bomb", Research.HEAVY_AIR, 2, 0, 0, 80, 80, 20, 0),
    AIR_AAM(AIRPORT, "Misil aire-aire", "medium_anti_air_missile", Research.JETS, 4, 0, 0, 50, 30, 30, 0),
    AIR_AGM(AIRPORT, "Misil pesado", "large_anti_ground_missile", Research.JETS, 2, 0, 0, 80, 60, 50, 0);

    public final BuildingType building;
    public final String label, id;
    public final Research research; // null: basta con el edificio
    public final int level;         // nivel mínimo del edificio
    public final int runway;        // tramos de pista seguidos
    public final int seconds;       // 0: objeto, entrega inmediata
    public final int count;
    public final int wood, stone, iron, coal, copper, gold, diamond;

    /** Vehículo sin pista. */
    SwProduct(BuildingType building, String label, String id, Research research, int level, int seconds,
              int wood, int stone, int iron, int coal, int copper, int gold, int diamond) {
        this(building, label, id, research, level, 0, seconds, 1, wood, stone, iron, coal, copper, gold, diamond);
    }

    /** Avión. */
    SwProduct(BuildingType building, String label, String id, Research research, int level, int runway,
              int seconds, int wood, int stone, int iron, int coal, int copper, int gold, int diamond) {
        this(building, label, id, research, level, runway, seconds, 1, wood, stone, iron, coal, copper, gold, diamond);
    }

    /** Objetos. */
    SwProduct(BuildingType building, String label, String id, Research research, int count,
              int wood, int stone, int iron, int coal, int copper, int diamond) {
        this(building, label, id, research, 1, 0, 0, count, wood, stone, iron, coal, copper, 0, diamond);
    }

    SwProduct(BuildingType building, String label, String id, Research research, int level, int runway,
              int seconds, int count, int wood, int stone, int iron, int coal, int copper, int gold, int diamond) {
        this.building = building;
        this.label = label;
        this.id = id;
        this.research = research;
        this.level = level;
        this.runway = runway;
        this.seconds = seconds;
        this.count = count;
        this.wood = wood;
        this.stone = stone;
        this.iron = iron;
        this.coal = coal;
        this.copper = copper;
        this.gold = gold;
        this.diamond = diamond;
    }

    public boolean isVehicle() {
        return seconds > 0;
    }

    /** Costo en el orden de Economy.Resource (no gastan comida). */
    public int[] cost() {
        return new int[] {wood, stone, 0, gold, iron, coal, copper, diamond};
    }
}
