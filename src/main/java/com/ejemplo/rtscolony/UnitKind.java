package com.ejemplo.rtscolony;

/**
 * Tropas de la colonia. Una unidad nueva es una línea aquí (y su icono en RtsScreen).
 * cooldown en ticks; noise = radio en bloques desde el que su ataque atrae enemigos.
 */
public enum UnitKind {
    //        nombre, ataque, edificio, investigación, madera, piedra, comida, vida, daño, alcance, pausa, ruido
    MILITIA("Milicia", Attack.MELEE, BuildingType.BARRACKS, null, 10, 0, 10, 20, 4, 2, 20, 6),
    SPEARMAN("Lancero", Attack.MELEE, BuildingType.BARRACKS, null, 20, 5, 10, 24, 6, 3.5, 24, 6),
    ARCHER("Arquero", Attack.ARROW, BuildingType.BARRACKS, null, 25, 0, 10, 16, 5, 24, 30, 8),
    CROSSBOW("Ballestero", Attack.ARROW, BuildingType.BARRACKS, null, 25, 15, 10, 20, 9, 32, 45, 10),
    SHIELD("Antidisturbios", Attack.MELEE, BuildingType.BARRACKS, Research.GUNPOWDER, 20, 30, 10, 60, 4, 2, 25, 8),
    RIFLE("Fusilero", BuildingType.RIFLE_RANGE, Research.RIFLES, 30, 20, 10, 22, 48, 3, 40, "tacz:ak47", 900),
    SHOTGUN("Escopetero", BuildingType.ARMORY, Research.GUNPOWDER, 20, 20, 10, 28, 18, 8, 40, "tacz:m870", 240),
    SNIPER("Francotirador", BuildingType.SNIPER_POST, Research.PRECISION, 30, 60, 15, 18, 80, 30, 64, "tacz:ai_awp", 200),
    GRENADIER("Granadero", BuildingType.RIFLE_RANGE, Research.GRENADES, 40, 40, 15, 22, 32, 30, 80, "tacz:m320", 120),
    FLAMER("Lanzallamas", Attack.FLAME, BuildingType.ARMORY, Research.FLAME, 50, 60, 20, 34, 3, 7, 5, 20),
    MEDIC("Médico", Attack.HEAL, BuildingType.HOSPITAL, Research.MEDICINE, 30, 20, 25, 20, 4, 10, 30, 4),
    TESLA("Electro", Attack.TESLA, BuildingType.TESLA_LAB, Research.TESLA, 80, 140, 25, 26, 7, 14, 30, 24),
    COLOSSUS("Coloso", Attack.SLAM, BuildingType.TITAN_FORGE, Research.TITANS, 200, 300, 80, 150, 14, 3.5, 40, 32),
    SCOUT("Explorador", Attack.ARROW, BuildingType.BARRACKS, null, 20, 0, 15, 14, 4, 20, 22, 4),
    RANGER("Cazadora", Attack.ARROW, BuildingType.BARRACKS, null, 40, 20, 15, 18, 5, 28, 14, 8),
    BERSERKER("Berserker", Attack.MELEE, BuildingType.BARRACKS, null, 30, 10, 25, 34, 8, 2.5, 14, 10),
    HALBERDIER("Alabardero", Attack.SLAM, BuildingType.BARRACKS, null, 40, 40, 15, 30, 7, 3.5, 30, 10),
    DRUMMER("Tambor", Attack.BUFF, BuildingType.BARRACKS, Research.MEDICINE, 30, 10, 20, 20, 0, 12, 80, 16),
    ROCKET("Cohetero", Attack.GRENADE, BuildingType.ARMORY, Research.ORDNANCE, 60, 90, 20, 22, 18, 40, 90, 96),
    MORTAR("Mortero", Attack.GRENADE, BuildingType.ARMORY, Research.ORDNANCE, 90, 120, 20, 22, 16, 56, 120, 96),
    CRYO("Criogénico", Attack.FROST, BuildingType.ARMORY, Research.CHEMISTRY, 60, 80, 20, 30, 2, 7, 8, 12),
    ACID("Químico", Attack.ACID, BuildingType.ARMORY, Research.CHEMISTRY, 60, 80, 20, 28, 12, 18, 45, 20),
    GAUSS("Cañón Gauss", Attack.RAIL, BuildingType.TESLA_LAB, Research.MAGNETICS, 120, 220, 25, 24, 30, 48, 80, 56),
    DOG("Sabueso", Attack.MELEE, BuildingType.KENNEL, Research.KENNELS, 15, 0, 20, 16, 5, 2, 14, 4),
    BOMB_DOG("Perro bomba", Attack.BOMB, BuildingType.KENNEL, Research.ORDNANCE, 30, 30, 20, 14, 40, 2, 1, 80),
    ENGINEER("Ingeniero", Attack.REPAIR, BuildingType.WORKSHOP, Research.ROBOTICS, 50, 40, 20, 24, 8, 8, 30, 8),
    DRONE("Dron", Attack.ARROW, BuildingType.WORKSHOP, Research.ROBOTICS, 60, 80, 0, 14, 4, 28, 18, 12),
    SENTRY("Torreta", Attack.ARROW, BuildingType.WORKSHOP, Research.ROBOTICS, 80, 140, 0, 60, 4, 26, 7, 24),
    WALKER("Caminante", Attack.GRENADE, BuildingType.WORKSHOP, Research.ROBOTICS, 160, 240, 10, 100, 14, 30, 70, 64),
    MARSHAL("Alguacil", BuildingType.BARRACKS, Research.GUNPOWDER, 20, 15, 45, 22, 24, 8, 32, "tacz:glock_17", 600),
    ASSAULT("Asalto", BuildingType.RIFLE_RANGE, Research.RIFLES, 45, 45, 15, 28, 40, 2, 40, "tacz:m4a1", 1350),
    GUNNER("Ametrallador", BuildingType.RIFLE_RANGE, Research.PRECISION, 60, 100, 20, 34, 48, 2, 56, "tacz:m249", 2500),
    // Nuevas al final para no romper los ordinales guardados de las tropas existentes.
    // Carabinero: línea de fuego barata y resistente, dispara el M4A1 a ritmo pausado (cooldown 20).
    CARABINERO("Carabinero", BuildingType.RIFLE_RANGE, Research.RIFLES, 30, 35, 15, 34, 40, 20, 36, "tacz:m4a1", 900),
    // Cazador: tirador de distancia con AWP, más barato y con más cadencia que el Francotirador, pero de menor alcance.
    CAZADOR("Cazador", BuildingType.SNIPER_POST, Research.PRECISION, 30, 58, 15, 20, 64, 26, 48, "tacz:ai_awp", 150),
    // Conductor: maneja coches, carros y lanchas (B).
    DRIVER("Conductor", Attack.MELEE, BuildingType.GARAGE, Research.MOTORS, 20, 10, 15, 22, 3, 2, 20, 4);

    public enum Attack { MELEE, ARROW, GUN, GRENADE, FLAME, HEAL, TESLA, SLAM, BUFF, FROST, ACID, RAIL, REPAIR, BOMB }

    /** Ya no se reclutan; siguen en la lista para que las tropas guardadas no cambien. */
    public boolean retired() {
        return this == CROSSBOW || this == RANGER || this == BERSERKER || this == HALBERDIER;
    }

    /** No atacan a distancia. Cualquier tipo de ataque nuevo cuenta como de rango. */
    public boolean ranged() {
        return attack != Attack.MELEE && attack != Attack.SLAM && attack != Attack.BOMB
                && attack != Attack.HEAL && attack != Attack.REPAIR && attack != Attack.BUFF;
    }

    /** De cuerpo a cuerpo: atrincheradas arrojan proyectiles desde arriba. */
    public boolean throwsFromCover() {
        return attack == Attack.MELEE || attack == Attack.SLAM;
    }

    /** Alcance dentro de un edificio con esa ventaja. Los chorros (fuego, hielo) ganan la mitad. */
    public double coverRange(int bonus) {
        if (throwsFromCover()) return Math.max(range, 6 + bonus);
        if (!ranged()) return range;
        return range + (attack == Attack.FLAME || attack == Attack.FROST ? bonus / 2 : bonus);
    }

    /** Plazas que ocupa en un edificio: una unidad enorme llena el tramo, pero cabe. */
    public int garrisonCost(int slots) {
        return Math.min(supply(), slots);
    }

    /** Máquinas: las repara el Ingeniero, el Médico no las cura. */
    public boolean isMachine() {
        return this == DRONE || this == SENTRY || this == WALKER || this == COLOSSUS;
    }

    public static final int TANK = 0, MELEE_LINE = 1, FIRE_LINE = 2, RANGED = 3, SUPPORT = 4;

    /** Puesto en la formación, de delante (0) hacia atrás; también da el color de su recuadro. */
    public int role() {
        return switch (this) {
            case SHIELD, COLOSSUS -> TANK;
            case MILITIA, SPEARMAN, BERSERKER, HALBERDIER, DOG, BOMB_DOG, FLAMER, CRYO, WALKER -> MELEE_LINE;
            case SHOTGUN, ASSAULT, MARSHAL, RIFLE, ACID, SENTRY, TESLA, CARABINERO -> FIRE_LINE;
            case ARCHER, CROSSBOW, SCOUT, RANGER, GRENADIER, GUNNER, GAUSS, DRONE, CAZADOR -> RANGED;
            case MEDIC, ENGINEER, DRUMMER, SNIPER, ROCKET, MORTAR, DRIVER -> SUPPORT;
        };
    }

    /** Lado del recuadro que rodea a la unidad en la vista RTS, en bloques. */
    public double marker() {
        return switch (this) {
            case DOG, BOMB_DOG, DRONE -> 1.2;
            case SENTRY -> 1.7;
            case SHIELD, BERSERKER, HALBERDIER, GUNNER, MORTAR, GAUSS -> 2.4;
            case WALKER -> 3.2;
            case COLOSSUS -> 4.2;
            default -> 2.0;
        };
    }

    /** Plazas de ejército (y habitantes) que ocupa. */
    public int supply() {
        return switch (this) {
            case COLOSSUS -> 6;
            case WALKER -> 4;
            case SENTRY, ROCKET, MORTAR, GAUSS, TESLA, GUNNER -> 2;
            default -> 1;
        };
    }

    /** Oro por día de mantenimiento. */
    public int upkeep() {
        return Math.max(2, (wood + stone) / 20);
    }

    public int trainSeconds() {
        return Math.max(5, Math.min(60, (wood + stone + food) / 8));
    }

    public final String label, gun;
    public final Attack attack;
    public final BuildingType building;
    public final Research research;
    public final int wood, stone, food, health, cooldown, noise, ammo;
    public final float damage;
    public final double range;

    UnitKind(String label, Attack attack, BuildingType building, Research research, int wood, int stone, int food,
             int health, float damage, double range, int cooldown, int noise) {
        this(label, attack, building, research, wood, stone, food, health, damage, range, cooldown, noise, null, 0);
    }

    /** Unidad con arma de TACZ: el daño y la cadencia los pone el arma. */
    UnitKind(String label, BuildingType building, Research research, int wood, int stone, int food,
             int health, double range, int cooldown, int noise, String gun, int ammo) {
        this(label, Attack.GUN, building, research, wood, stone, food, health, 0, range, cooldown, noise, gun, ammo);
    }

    UnitKind(String label, Attack attack, BuildingType building, Research research, int wood, int stone, int food,
             int health, float damage, double range, int cooldown, int noise, String gun, int ammo) {
        this.label = label;
        this.attack = attack;
        this.building = building;
        this.research = research;
        this.wood = wood;
        this.stone = stone;
        this.food = food;
        this.health = health;
        this.damage = damage;
        this.range = range;
        this.cooldown = cooldown;
        this.noise = noise;
        this.gun = gun;
        this.ammo = ammo;
    }
}
