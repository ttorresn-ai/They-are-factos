package com.ejemplo.rtscolony;

/** Tipo de edificio abandonado y botín base, en el orden de Economy.Resource. */
public enum RuinKind {
    // madera, piedra, comida, oro, hierro, carbón, cobre, diamante
    HOSPITAL("Hospital", 40, 60, 150, 250, 60, 0, 30, 4, "Hospital", "Pokecenter"),
    STORE("Tienda", 60, 40, 220, 200, 20, 20, 20, 0, "Store", "Mall", "Shop"),
    FACTORY("Fábrica", 80, 150, 0, 80, 180, 120, 100, 0, "Factory", "Industrial", "Gasometer", "Construct"),
    WAREHOUSE("Almacén", 250, 180, 80, 60, 60, 40, 40, 0, "Warehouse", "Storage", "Silo"),
    OFFICE("Oficinas", 60, 160, 20, 220, 60, 0, 60, 2, "Office", "DataBuilding", "Unfinished"),
    HOUSE("Vivienda", 120, 60, 90, 50, 10, 10, 0, 0, "House"),
    FARM("Granja", 100, 20, 300, 20, 0, 0, 0, 0, "Farm", "Barn"),
    CIVIC("Edificio público", 80, 180, 20, 300, 30, 0, 30, 6, "Government", "Library", "Museum"),
    MILITARY("Búnker o castillo", 40, 200, 80, 120, 200, 100, 40, 8, "Bunker", "Castle"),
    OTHER("Edificio", 80, 120, 40, 80, 40, 20, 20, 0),
    EMERGENCY("Parque de bomberos", 70, 180, 40, 180, 120, 60, 80, 2, "FireStation", "Fire"),
    POLICE("Comisaría", 50, 200, 20, 260, 150, 20, 30, 4, "Police", "Comisaria"),
    GAS("Gasolinera", 20, 40, 20, 150, 120, 200, 40, 0, "GasStation");

    public final String label;
    private final int[] loot;
    private final String[] matches;

    RuinKind(String label, int wood, int stone, int food, int gold, int iron, int coal, int copper, int diamond,
             String... matches) {
        this.label = label;
        this.loot = new int[] {wood, stone, food, gold, iron, coal, copper, diamond};
        this.matches = matches;
    }

    /** Botín de un edificio infestado: más si es alto; hasta el triple si está lejos (danger 0 a 1). */
    public int[] loot(int height, float danger) {
        return loot(height, danger, Dificultad.NORMAL);
    }

    /** Igual que {@link #loot(int, float)} aplicando el multiplicador de botín de la dificultad (T31). */
    public int[] loot(int height, float danger, Dificultad dificultad) {
        int[] total = new int[loot.length];
        for (int i = 0; i < total.length; i++) total[i] = Math.round(loot[i] * (12 + height) / 12F * (1 + 2 * danger));
        Dificultad difficulty = dificultad == null ? Dificultad.NORMAL : dificultad;
        return difficulty.ruinLoot(total);
    }

    /** null si ese lote no es un edificio (parques, plazas, calles). */
    static RuinKind of(String lotClass) {
        for (String skip : new String[] {"Park", "Square", "Plaza", "Road", "Nature", "Rail", "Concrete"}) {
            // "MultiStoreyCarParkLot" es un edificio aunque contenga "Park".
            if (lotClass.contains(skip) && !lotClass.contains("CarPark")) return null;
        }
        for (RuinKind kind : values()) {
            for (String match : kind.matches) {
                if (lotClass.contains(match)) return kind;
            }
        }
        return OTHER;
    }
}
