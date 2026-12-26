package com.ejemplo.rtscolony;

/** Investigaciones del Laboratorio. Cada una desbloquea una unidad y, si es de fuego, su edificio. */
public enum Research {
    SPEARS("Lanzas", null, 40, 20, 0, 60),
    ARCHERY("Arquería", null, 60, 20, 0, 60),
    SHIELDS("Escudos", SPEARS, 60, 80, 0, 90),
    CROSSBOWS("Ballestas", ARCHERY, 80, 60, 0, 120),
    RIFLES("Fusiles", CROSSBOWS, 100, 150, 20, 180),
    SHOTGUNS("Escopetas", RIFLES, 80, 120, 20, 120),
    PRECISION("Precisión", RIFLES, 100, 200, 30, 240);

    public final String label;
    public final Research requires;
    public final int wood, stone, food, seconds;

    Research(String label, Research requires, int wood, int stone, int food, int seconds) {
        this.label = label;
        this.requires = requires;
        this.wood = wood;
        this.stone = stone;
        this.food = food;
        this.seconds = seconds;
    }
}
