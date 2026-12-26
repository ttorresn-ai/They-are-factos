package com.ejemplo.rtscolony;

/** Elementos del menú. size = módulos de 15x15 por lado. Costos en madera y piedra. */
public enum BuildingType {
    ROAD("Calle", null, 1, 0, 5, 0),
    CROSSWALK("Paso", null, 1, 0, 0, 0),
    UPGRADE("Mejorar", null, 1, 0, 0, 0),
    REPAIR("Reparar", null, 1, 0, 0, 0),
    TOWN_HALL("Ayuntam.", "ayuntamiento", 2, 0, 0, 4),
    HOUSE("Casa", "casa", 1, 40, 20, 4),
    SCHOOL("Escuela", "escuela", 2, 80, 80, 0),
    HOSPITAL("Hospital", "hospital", 2, 100, 120, 0),
    DEPOSIT("Depósito", "deposito", 2, 60, 40, 0),
    PARK("Parque", "parque", 1, 20, 10, 0),
    APARTMENTS("Aparta.", "apartamentos", 1, 90, 70, 10),
    MARKET("Mercado", "mercado", 1, 50, 30, 0),
    GREENHOUSE("Invernad.", "invernadero", 1, 40, 10, 0),
    WATER("Agua", "agua", 1, 30, 60, 0),
    GAS("Gasolin.", "gasolinera", 1, 40, 40, 0),
    TOWER("Torre", "torre", 1, 30, 60, 0),
    POLICE("Policía", "comisaria", 2, 80, 100, 0),
    BARRACKS("Cuartel", "cuartel", 2, 100, 140, 0),
    FIRE("Bomberos", "bomberos", 2, 80, 100, 0),
    LABORATORY("Laborat.", "laboratorio", 2, 80, 100, 0),
    RIFLE_RANGE("Fusilería", "fusileria", 2, 120, 160, 0),
    ARMORY("Armería", "armeria", 1, 90, 120, 0),
    SNIPER_POST("Tiradores", "francotiradores", 1, 80, 180, 0),
    WALL("Muralla", "muralla", 1, 0, 30, 0),
    GATE("Puerta", "puerta", 1, 20, 60, 0),
    TOGGLE("Abrir", null, 1, 0, 0, 0),
    PLANT("Planta", "planta", 2, 80, 120, 0),
    POLE_WOOD("P.madera", "poste_madera", 1, 10, 0, 0),
    POLE_CONCRETE("P.concreto", "poste_concreto", 1, 0, 25, 0),
    PYLON("Alta tens.", "torre_alta", 1, 0, 60, 0),
    // Diseños de la IA, uno por tamaño. Van al final para no mover los índices anteriores.
    CUSTOM_1("Diseño IA", "ia", 1, 0, 0, 0),
    CUSTOM_2("Diseño IA", "ia", 2, 0, 0, 0),
    CUSTOM_3("Diseño IA", "ia", 3, 0, 0, 0);

    public static final int CELL = 15;
    public static final int MAX_LEVEL = 3;
    public static final int HOUSE_STYLES = 4;

    public final String label, template;
    public final int size, wood, stone, housing;

    BuildingType(String label, String template, int size, int wood, int stone, int housing) {
        this.label = label;
        this.template = template;
        this.size = size;
        this.wood = wood;
        this.stone = stone;
        this.housing = housing;
    }

    /** Investigación que permite construirlo; null si está disponible desde el inicio. */
    public Research requires() {
        return switch (this) {
            case RIFLE_RANGE -> Research.RIFLES;
            case ARMORY -> Research.SHOTGUNS;
            case SNIPER_POST -> Research.PRECISION;
            default -> null;
        };
    }

    /** Vida por nivel. */
    public int baseHealth() {
        return isDefensive() ? 250 : size * 100;
    }

    /** Defensa por nivel: se agota antes que la vida; en cero, el edificio se infecta. */
    public int baseDefense() {
        return switch (this) {
            case WALL -> 250;
            case GATE -> 300;
            case TOWER -> 200;
            case BARRACKS, POLICE, RIFLE_RANGE, ARMORY, SNIPER_POST -> 180;
            case TOWN_HALL -> 150;
            default -> size * 40;
        };
    }

    public boolean isCustom() {
        return this == CUSTOM_1 || this == CUSTOM_2 || this == CUSTOM_3;
    }

    public static BuildingType custom(int modules) {
        return modules <= 1 ? CUSTOM_1 : modules == 2 ? CUSTOM_2 : CUSTOM_3;
    }

    public boolean isPole() {
        return this == POLE_WOOD || this == POLE_CONCRETE || this == PYLON;
    }

    /** Módulos a la redonda que reciben energía. */
    public int powerRadius() {
        return switch (this) {
            case TOWN_HALL, PLANT, POLE_CONCRETE -> 2;
            case POLE_WOOD, PYLON -> 1;
            default -> 0;
        };
    }

    /** Distancia máxima del cable, en módulos. */
    public int cableReach() {
        return switch (this) {
            case PYLON -> 8;
            case POLE_CONCRETE -> 4;
            case POLE_WOOD -> 3;
            default -> 2;
        };
    }

    /** Consumo en FE por tick y por nivel. */
    public int energyUse() {
        return switch (this) {
            case TOWN_HALL, PLANT, WALL, ROAD -> 0;
            case PARK, GATE -> 2;
            case HOUSE -> 4;
            case HOSPITAL -> 30;
            default -> size * 8;
        };
    }

    public boolean isDefensive() {
        return this == WALL || this == GATE;
    }

    /** Se construyen arrastrando. */
    public boolean isDragged() {
        return this == ROAD || this == WALL;
    }

    /** Nombre del .nbt: casa_estilo_nivel o edificio_nivel. */
    public String templateName(int style, int level) {
        if (isDefensive()) return template + "_ew_" + level;
        return this == HOUSE ? template + "_" + style + "_" + level : template + "_" + level;
    }
}
