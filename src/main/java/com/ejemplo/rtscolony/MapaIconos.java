package com.ejemplo.rtscolony;

/**
 * Reglas puras de los iconos de la vista RTS y del mapa: categoría por color, marcos de estado,
 * tamaño mínimo legible y colores de las ruinas. Sin clases de Minecraft para poder probarlo con JUnit.
 */
public final class MapaIconos {
    /** Fondo oscuro de las placas de icono (casi opaco para tapar el relieve del mapa). */
    public static final int FONDO = 0xF0101218;
    public static final int FONDO_INFECTADO = 0xF0182010;
    public static final int FONDO_ETIQUETA = 0xF0101218;
    public static final int MARCO_INFECTADO = 0xFF6FE07A;
    public static final int TEXTO_ETIQUETA = 0xFFF2F2F2;

    /** Familia visual de un edificio; el marco del icono usa el color de su categoría. */
    public enum Categoria { CIVICO, VIVIENDA, PRODUCCION, DEFENSA, ENERGIA, LOGISTICA, OTRO }

    private MapaIconos() {}

    public static Categoria categoria(BuildingType type) {
        return switch (type) {
            case TOWN_HALL, SCHOOL, HOSPITAL, PARK, MARKET, SHOP, WATER, POLICE, FIRE, LABORATORY, BANK,
                    PLANNING, SHELTER -> Categoria.CIVICO;
            case HOUSE, APARTMENTS, TENT -> Categoria.VIVIENDA;
            case GREENHOUSE, SAWMILL, QUARRY, MINE, FARM, HUNTER, FISHERY, WOOD_WORKSHOP,
                    STONE_WORKSHOP, FOUNDRY, TITAN_FORGE, WORKSHOP, NETHER_PORTAL -> Categoria.PRODUCCION;
            case WALL, GATE, TOWER, BALLISTA, BARRACKS, RIFLE_RANGE, ARMORY, SNIPER_POST, WAR_LAB,
                    ARSENAL, TANK_FACTORY, ARTILLERY_PARK, AIR_DEFENSE, HELIPAD, AIRPORT, RADAR,
                    MG_NEST, MISSILE_SILO, AIRSHIP_DOCK, TESLA_SPIRE, KENNEL, BUNKER -> Categoria.DEFENSA;
            case PLANT, COAL_PLANT, MILL, POLE_WOOD, POLE_CONCRETE, PYLON, TESLA_LAB -> Categoria.ENERGIA;
            case ROAD, DEPOSIT, GAS, GARAGE, RUNWAY, NAVAL_YARD, RAIL, STATION, TUNNEL, MOUTH, MOUNTAIN,
                    LOCOMOTIVE, TENDER, CAR_PASSENGER, CAR_CARGO, CAR_TANK, CAR_ARMORED, CAR_TURRET,
                    CAR_MISSILE -> Categoria.LOGISTICA;
            case CLEAR, CROSSWALK, UPGRADE, REPAIR, DESIGN_SMALL, DESIGN_BIG, TOGGLE, DEMOLISH -> Categoria.OTRO;
        };
    }

    /** Color del marco por categoría, legible sobre mapas claros y oscuros. */
    public static int colorCategoria(Categoria categoria) {
        return switch (categoria) {
            case CIVICO -> 0xFFFFB454;      // ámbar de luz
            case VIVIENDA -> 0xFFE8D9A8;    // hueso
            case PRODUCCION -> 0xFFB8CC7A;  // verde oliva claro
            case DEFENSA -> 0xFFD8C060;     // latón de peligro
            case ENERGIA -> 0xFF6FE0F0;     // cian solo para tecnología propia
            case LOGISTICA -> 0xFFC0C8D0;   // hormigón claro
            case OTRO -> 0xFFE0E0E0;
        };
    }

    public static int marco(BuildingType type, boolean infectado) {
        return infectado ? MARCO_INFECTADO : colorCategoria(categoria(type));
    }

    public static int fondoIcono(boolean infectado) {
        return infectado ? FONDO_INFECTADO : FONDO;
    }

    /** Escala del icono: nunca baja de ~10 px para que siga leyéndose en el mapa lejano. */
    public static float escalaIcono(double mapScale) {
        return mapScale < 0.5 ? 0.62F : 0.85F;
    }

    public static int tamanoIcono(double mapScale) {
        return Math.round(16 * escalaIcono(mapScale));
    }

    /** Gris: sin explorar o vacío; celeste: sobrevivientes; rojo: infestado; verde: recuperado. */
    public static float[] colorEstadoRuin(int state) {
        return state == Ruins.INFECTED ? new float[] {1.0F, 0.32F, 0.26F}
                : state == Ruins.SURVIVORS ? new float[] {0.45F, 0.90F, 1.0F}
                : state == Ruins.EMPTY ? new float[] {0.68F, 0.68F, 0.68F}
                : state == Ruins.OWNED ? new float[] {0.45F, 0.90F, 0.45F}
                : new float[] {0.95F, 0.95F, 0.95F};
    }

    public static int marcoRuin(int state) {
        float[] c = colorEstadoRuin(state);
        return 0xFF000000 | (int) (c[0] * 255) << 16 | (int) (c[1] * 255) << 8 | (int) (c[2] * 255);
    }

    public static int textoRuin(int state) {
        return state == Ruins.INFECTED ? 0xFFFF9A8E
                : state == Ruins.SURVIVORS ? 0xFF9FE8F2
                : state == Ruins.EMPTY ? 0xFFD0D0D0
                : state == Ruins.OWNED ? 0xFFA8E6A0
                : TEXTO_ETIQUETA;
    }
}
