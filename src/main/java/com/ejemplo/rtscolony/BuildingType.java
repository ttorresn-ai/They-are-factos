package com.ejemplo.rtscolony;

/** Elementos del menú. size = módulos de 15x15 por lado. Costos en madera y piedra. */
public enum BuildingType {
    CLEAR("Limpiar", null, 1, 0, 0, 0),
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
    DESIGN_SMALL("Plano", "diseno", 1, 0, 0, 0), // planos de la IA: el costo es de cada plano
    DESIGN_BIG("Plano", "diseno", 2, 0, 0, 0),
    WALL("Muralla", "muralla", 1, 0, 30, 0),
    GATE("Puerta", "puerta", 1, 20, 60, 0),
    TOGGLE("Abrir", null, 1, 0, 0, 0),
    PLANT("Planta", "planta", 2, 80, 120, 0),
    POLE_WOOD("P.madera", "poste_madera", 1, 10, 0, 0),
    POLE_CONCRETE("P.concreto", "poste_concreto", 1, 0, 25, 0),
    PYLON("Alta tens.", "torre_alta", 1, 0, 60, 0),
    // Siempre al final: el orden se usa en la red.
    TENT("Tienda", "tienda", 1, 20, 0, 2),
    SAWMILL("Leñador", "lenador", 1, 0, 70, 0),
    QUARRY("Cantera", "cantera", 1, 60, 0, 0),
    MINE("Mina", "mina", 1, 80, 40, 0),
    FARM("Granja", "granja", 2, 60, 20, 0),
    HUNTER("Cazador", "cazador", 1, 30, 0, 0),
    FISHERY("Pescador", "pescador", 1, 70, 10, 0),
    WOOD_WORKSHOP("Carpinter.", "carpinteria", 1, 120, 60, 0),
    STONE_WORKSHOP("Cantería", "canteria", 1, 100, 160, 0),
    FOUNDRY("Fundición", "fundicion", 1, 150, 200, 0),
    BANK("Banco", "banco", 1, 80, 120, 0),
    MILL("Molino", "molino", 1, 60, 20, 0),
    COAL_PLANT("Carbonera", "carbonera", 1, 80, 140, 0),
    BALLISTA("Ballesta", "ballesta", 1, 80, 60, 0),
    RAIL("Vía", null, 1, 5, 5, 0),
    STATION("Estación", null, 1, 60, 40, 0),
    TUNNEL("Túnel", null, 1, 10, 30, 0),
    MOUTH("Boca", null, 1, 20, 60, 0),
    MOUNTAIN("T.monte", null, 1, 15, 40, 0),
    DEMOLISH("Demoler", null, 1, 0, 0, 0),
    // Superb Warfare (opcional). El aeropuerto usa además tramos de pista.
    WAR_LAB("Lab. guerra", "lab_guerra", 2, 160, 220, 0),
    ARSENAL("Arsenal", "arsenal", 1, 100, 140, 0),
    GARAGE("Garaje", "garaje", 2, 120, 100, 0),
    TANK_FACTORY("Blindados", "blindados", 2, 180, 260, 0),
    ARTILLERY_PARK("Artillería", "artilleria", 2, 100, 220, 0),
    AIR_DEFENSE("Antiaérea", "antiaerea", 1, 90, 180, 0),
    HELIPAD("Helipuerto", "helipuerto", 2, 140, 180, 0),
    AIRPORT("Aeropuerto", "aeropuerto", 3, 300, 450, 0),
    RUNWAY("Pista", "pista", 1, 0, 40, 0),
    NAVAL_YARD("Astillero", "astillero", 1, 160, 80, 0),
    // Trenes Steampunk modulares (siempre al final por compatibilidad de red).
    LOCOMOTIVE("Locomot.", null, 1, 40, 20, 0),
    TENDER("Ténder", null, 1, 30, 10, 0),
    CAR_PASSENGER("V.Pasaj.", null, 1, 50, 10, 0),
    CAR_CARGO("V.Carga", null, 1, 40, 20, 0),
    CAR_TANK("V.Cist.", null, 1, 30, 20, 0),
    CAR_ARMORED("V.Blind.", null, 1, 30, 40, 0),
    PLANNING("Mando", "planificacion", 2, 100, 120, 0), // Sala de mando: sede del comandante
    TESLA_LAB("Lab. Tesla", "lab_tesla", 2, 160, 240, 0),
    TITAN_FORGE("Forja titán", "forja", 2, 240, 360, 0),
    KENNEL("Perrera", "perrera", 1, 60, 30, 0),
    WORKSHOP("Taller mec.", "taller", 2, 180, 220, 0),
    SHELTER("Refugio", "refugio", 1, 60, 60, 0),
    RADAR("Radar", "radar", 1, 80, 120, 0),
    MG_NEST("Nido ametr.", "nido", 1, 80, 160, 0),
    MISSILE_SILO("Silo misiles", "silo", 2, 250, 500, 0),
    AIRSHIP_DOCK("Dirigibles", "dirigible", 2, 350, 350, 0),
    TESLA_SPIRE("Aguja Tesla", "aguja", 2, 300, 600, 0),
    CAR_TURRET("V.Ametr.", null, 1, 60, 60, 0),
    CAR_MISSILE("V.Misiles", null, 1, 80, 80, 0),
    // T39: Búnker pesado de lategame (usa la plantilla del refugio acorazado).
    BUNKER("Búnker", "refugio", 1, 150, 320, 0),
    // T40: Bazar físico de la colonia (reutiliza la plantilla del mercado; siempre al final).
    SHOP("Bazar", "mercado", 1, 80, 60, 0),
    // Manda expediciones al Nether (plantillas de tools/portal.py; siempre al final).
    NETHER_PORTAL("Portal", "portal", 1, 150, 250, 0);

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
            case ARMORY -> Research.GUNPOWDER;
            case SNIPER_POST -> Research.PRECISION;
            case GARAGE -> Research.MOTORS;
            case TANK_FACTORY -> Research.ARMOR;
            case ARTILLERY_PARK -> Research.ARTILLERY;
            case AIR_DEFENSE -> Research.ANTI_AIR;
            case HELIPAD -> Research.ROTORS;
            case AIRPORT, RUNWAY -> Research.AVIATION;
            case NAVAL_YARD -> Research.NAVAL;
            case TESLA_LAB -> Research.TESLA;
            case TITAN_FORGE -> Research.TITANS;
            case KENNEL -> Research.KENNELS;
            case WORKSHOP -> Research.ROBOTICS;
            case MG_NEST, BUNKER -> Research.FORTIFICATIONS;
            case MISSILE_SILO -> Research.ROCKETRY;
            case CAR_TURRET, CAR_MISSILE -> Research.WAR_TRAINS;
            case AIRSHIP_DOCK -> Research.AIRSHIPS;
            case TESLA_SPIRE -> Research.AETHER;
            default -> null;
        };
    }

    /** Murallas, puertas y torres solo tienen vida: no se infectan, se destruyen al llegar a 0. */
    public boolean hasDefense() {
        return this != WALL && this != GATE && this != TOWER;
    }

    /** Vida por nivel. */
    public int baseHealth() {
        // Las que no tienen defensa suman a la vida lo que antes aguantaba su defensa.
        if (this == WALL) return 500;
        if (this == GATE) return 550;
        if (this == TOWER) return 800;
        if (this == BUNKER) return 300;
        return isDefensive() ? 250 : size * 100;
    }

    /** Defensa por nivel: se agota antes que la vida; en cero, el edificio se infecta. */
    public int baseDefense() {
        if (!hasDefense()) return 0;
        return switch (this) {
            case BUNKER -> 260;
            case BALLISTA, AIR_DEFENSE, MG_NEST, MISSILE_SILO, TESLA_SPIRE -> 200;
            case ARSENAL, TANK_FACTORY -> 220;
            case BARRACKS, POLICE, RIFLE_RANGE, ARMORY, SNIPER_POST, PLANNING -> 180;
            case TOWN_HALL -> 150;
            default -> size * 40;
        };
    }

    public boolean isPole() {
        return this == POLE_WOOD || this == POLE_CONCRETE || this == PYLON;
    }

    /** Módulos a la redonda que reciben energía. */
    public int powerRadius() {
        return switch (this) {
            case PYLON -> 4; // 9x9: dos torres al máximo de cable (8) no dejan huecos
            case TOWN_HALL, PLANT, POLE_CONCRETE -> 2;
            case POLE_WOOD -> 1;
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
            case MILL, COAL_PLANT -> 0;
            case TENT -> 2;
            case SAWMILL, QUARRY, FARM, HUNTER, FISHERY -> 4;
            case HOSPITAL -> 30;
            case RUNWAY, RAIL, STATION, TUNNEL, MOUTH, MOUNTAIN,
                    LOCOMOTIVE, TENDER, CAR_PASSENGER, CAR_CARGO, CAR_TANK, CAR_ARMORED -> 0;
            case WAR_LAB -> 30;
            case RADAR -> 20;
            default -> size * 8;
        };
    }

    /** Plazas de guarnición en nivel 1; 0 = no se puede atrincherar. Cada nivel suma 2. */
    public int garrisonSlots() {
        return switch (this) {
            case BARRACKS -> 10;
            case POLICE, RIFLE_RANGE, PLANNING -> 8;
            case ARMORY, ARSENAL -> 6;
            case TOWER, SNIPER_POST -> 4;
            case BUNKER -> Lategame.BUNKER_BASE_SLOTS;
            case WALL, BALLISTA, AIR_DEFENSE, MG_NEST -> 3; // la puerta no: es un paso
            default -> 0;
        };
    }

    /** Alcance extra en bloques para las unidades de rango atrincheradas. Cada nivel suma 2. */
    public int rangeBonus() {
        return switch (this) {
            case TOWER -> 16;
            case SNIPER_POST -> 14;
            case BALLISTA, AIR_DEFENSE, MG_NEST -> 10;
            case PLANNING, WALL, BUNKER -> 8;
            case BARRACKS, POLICE, RIFLE_RANGE, ARMORY, ARSENAL -> 6;
            default -> 0;
        };
    }

    public boolean isDefensive() {
        return this == WALL || this == GATE;
    }

    /** Se construyen arrastrando. */
    public boolean isDragged() {
        return this == ROAD || this == WALL || this == CLEAR || this == RAIL || this == RUNWAY || this == TUNNEL || this == MOUNTAIN;
    }

    /** Edificios que solo existen con Superb Warfare instalado. */
    public boolean isWarfare() {
        return ordinal() >= WAR_LAB.ordinal() && ordinal() <= NAVAL_YARD.ordinal();
    }

    /** Vagones y locomotoras Steampunk modulares que se acoplan sobre tramos rectos de vía. */
    public boolean isTrain() {
        return ordinal() >= LOCOMOTIVE.ordinal() && ordinal() <= CAR_ARMORED.ordinal()
                || this == CAR_TURRET || this == CAR_MISSILE;
    }

    /** Elementos gestionados por Transit (vías, estaciones, túneles y trenes). */
    public boolean isTransit() {
        return this == RAIL || this == STATION || this == TUNNEL || this == MOUTH || this == MOUNTAIN || isTrain();
    }

    public boolean isDesign() {
        return this == DESIGN_SMALL || this == DESIGN_BIG;
    }

    /** Nombre del .nbt: casa_estilo_nivel o edificio_nivel. */
    public String templateName(int style, int level) {
        if (isDesign()) return template + "_" + style; // style = id del plano
        if (isDefensive()) return template + "_ew_" + level;
        if (this == RUNWAY) return template + "_1";
        if (this == SHELTER || this == BUNKER) return template; // una sola plantilla
        return this == HOUSE ? template + "_" + style + "_" + level : template + "_" + level;
    }
}
