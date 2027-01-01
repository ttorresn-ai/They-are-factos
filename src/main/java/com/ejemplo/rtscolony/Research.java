package com.ejemplo.rtscolony;

/**
 * Investigaciones. Las primeras se hacen en el Laboratorio y desbloquean unidades; las de Superb
 * Warfare se hacen en el Laboratorio de guerra, a veces mejorado. El orden se guarda en bits:
 * las nuevas van siempre al final (máximo 64; las partidas nuevas usan un long).
 */
public enum Research {
    GUNPOWDER("Pólvora", null, 60, 40, 90),
    ARCHERY("Reservada", null, 0, 0, 0), // casillas libres: ver reserved()
    SHIELDS("Reservada", null, 0, 0, 0),
    CROSSBOWS("Reservada", null, 0, 0, 0),
    RIFLES("Fusilería", GUNPOWDER, 100, 150, 180),
    SHOTGUNS("Reservada", null, 0, 0, 0),
    PRECISION("Armas de apoyo", RIFLES, 100, 200, 240),

    // Superb Warfare: nombre, requisito, nivel de laboratorio, madera, piedra, hierro, cobre, oro, diamante, s.
    MOTORS("Motorización", null, 1, 120, 80, 20, 10, 0, 0, 120),
    MOUNTS("Armas montadas", MOTORS, 1, 80, 120, 40, 10, 0, 0, 120),
    ARMOR("Blindaje", MOTORS, 1, 100, 200, 80, 20, 0, 0, 180),
    ARTILLERY("Artillería", null, 1, 80, 160, 60, 0, 0, 0, 150),
    NAVAL("Náutica", MOTORS, 1, 200, 80, 30, 20, 0, 0, 120),
    ROTORS("Rotores", MOTORS, 2, 150, 150, 80, 60, 100, 0, 240),
    ANTI_AIR("Antiaérea", ARMOR, 2, 100, 200, 100, 60, 100, 0, 240),
    BATTLE_TANKS("Carros pesados", ARMOR, 2, 150, 300, 200, 60, 200, 0, 300),
    SELF_PROPELLED("Autopropulsada", ARTILLERY, 2, 150, 300, 160, 60, 150, 0, 300),
    HEAVY_GUNS("Cañones pesados", ARTILLERY, 2, 120, 350, 200, 40, 150, 0, 300),
    ATTACK_HELI("Heli. de ataque", ROTORS, 2, 150, 250, 180, 100, 250, 0, 300),
    AVIATION("Aeronáutica", ROTORS, 2, 250, 250, 150, 100, 200, 0, 300),
    JETS("Reactores", AVIATION, 3, 250, 400, 300, 200, 500, 20, 420),
    HEAVY_AIR("Aviación pesada", JETS, 3, 300, 500, 400, 200, 700, 40, 480),
    DIRECTED_ENERGY("Energía dirigida", BATTLE_TANKS, 3, 200, 400, 300, 300, 800, 60, 480),

    // Tropas especiales (Laboratorio). Máximo 32 en total.
    GRENADES("Granadas", PRECISION, 100, 160, 150),
    FLAME("Combustibles", RIFLES, 120, 180, 180),
    MEDICINE("Medicina de campo", null, 80, 60, 90),
    TESLA("Electricidad Tesla", PRECISION, 200, 300, 300),
    TITANS("Exoesqueletos", TESLA, 300, 450, 420),
    KENNELS("Adiestramiento", null, 60, 20, 60),
    ROBOTICS("Robótica", PRECISION, 160, 240, 240),
    ORDNANCE("Explosivos pesados", GRENADES, 180, 260, 240),
    CHEMISTRY("Química", FLAME, 140, 200, 200),
    MAGNETICS("Magnetismo", TESLA, 260, 400, 360),

    // Ingeniería militar avanzada: requisito, false, nivel de lab, madera, piedra, hierro, cobre, oro, diamante, s.
    FORTIFICATIONS("Fortificaciones", RIFLES, false, 1, 100, 200, 40, 0, 0, 0, 150),
    ROCKETRY("Cohetería", ORDNANCE, false, 2, 150, 300, 150, 80, 100, 0, 300),
    WAR_TRAINS("Trenes de guerra", ROCKETRY, false, 2, 200, 250, 200, 80, 100, 0, 300),
    AIRSHIPS("Dirigibles", ROCKETRY, false, 3, 300, 250, 200, 150, 200, 5, 420),
    AETHER("Reactor de éter", AIRSHIPS, false, 3, 300, 500, 300, 300, 400, 20, 600),

    // Mejoras de campaña (Laboratorio). Al final para no romper los bits guardados.
    CAMPAIGN_LOGISTICS("Logística de campaña", RIFLES, false, 1, 100, 80, 30, 0, 80, 0, 240),
    IMPROVED_POWDER("Pólvora mejorada", GUNPOWDER, false, 2, 120, 60, 80, 20, 100, 0, 300);

    public final String label;
    public final Research requires;
    public final int labLevel, wood, stone, iron, copper, gold, diamond, seconds;
    private final boolean warfare;

    Research(String label, Research requires, int wood, int stone, int seconds) {
        this(label, requires, false, 1, wood, stone, 0, 0, 0, 0, seconds);
    }

    Research(String label, Research requires, int labLevel, int wood, int stone, int iron, int copper,
             int gold, int diamond, int seconds) {
        this(label, requires, true, labLevel, wood, stone, iron, copper, gold, diamond, seconds);
    }

    Research(String label, Research requires, boolean warfare, int labLevel, int wood, int stone, int iron,
             int copper, int gold, int diamond, int seconds) {
        this.label = label;
        this.requires = requires;
        this.warfare = warfare;
        this.labLevel = labLevel;
        this.wood = wood;
        this.stone = stone;
        this.iron = iron;
        this.copper = copper;
        this.gold = gold;
        this.diamond = diamond;
        this.seconds = seconds;
    }

    /** Casillas sin contenido: no se muestran ni se investigan. Se conservan porque el orden va en bits. */
    public boolean reserved() {
        return this == ARCHERY || this == SHIELDS || this == CROSSBOWS || this == SHOTGUNS;
    }

    /** Adapta las investigaciones de una partida anterior. */
    static long migrate(long bits) {
        if ((bits & (1L << RIFLES.ordinal() | 1L << SHOTGUNS.ordinal())) != 0) bits |= 1L << GUNPOWDER.ordinal();
        for (Research r : values()) {
            if (r.reserved()) bits &= ~(1L << r.ordinal());
        }
        return bits;
    }

    /** La investigación en curso guardada; null si ya no existe. */
    static Research saved(String name) {
        if (name.equals("SPEARS") || name.equals("SHOTGUNS")) return GUNPOWDER;
        Research r = valueOf(name);
        return r.reserved() ? null : r;
    }

    /** Edificio donde se investiga. */
    public BuildingType lab() {
        return warfare ? BuildingType.WAR_LAB : BuildingType.LABORATORY;
    }

    /** Costo en el orden de Economy.Resource. */
    public int[] cost() {
        return new int[] {wood, stone, 0, gold, iron, 0, copper, diamond};
    }
}
