package com.ejemplo.rtscolony;

/** Unidades de Hundred Years Warfare: en qué edificio se reclutan y qué investigación piden. */
public enum UnitKind {
    MILITIA("Milicia", "militia", BuildingType.BARRACKS, null, 10, 0, 10),
    SPEARMAN("Lancero", "spear_man", BuildingType.BARRACKS, Research.SPEARS, 20, 5, 10),
    ARCHER("Arquero", "archer", BuildingType.BARRACKS, Research.ARCHERY, 25, 0, 10),
    CROSSBOW("Ballestero", "crossbowman", BuildingType.BARRACKS, Research.CROSSBOWS, 25, 15, 10),
    SHIELD("Escudero", "shieldman", BuildingType.BARRACKS, Research.SHIELDS, 20, 30, 10),
    RIFLE("Fusilero", "tacz_mercenary", BuildingType.RIFLE_RANGE, Research.RIFLES, "tacz:ak47", 30, 20, 30, 10),
    SHOTGUN("Escopetero", "tacz_mercenary", BuildingType.ARMORY, Research.SHOTGUNS, "tacz:m870", 5, 20, 20, 10),
    SNIPER("Francotirador", "tacz_mercenary", BuildingType.SNIPER_POST, Research.PRECISION, "tacz:ai_awp", 5, 30, 60, 15);

    public final String label, entity, gun; // gun null: usa el equipo propio de HYW
    public final BuildingType building;
    public final Research research;
    public final int ammo, wood, stone, food;

    UnitKind(String label, String entity, BuildingType building, Research research,
             int wood, int stone, int food) {
        this(label, entity, building, research, null, 0, wood, stone, food);
    }

    UnitKind(String label, String entity, BuildingType building, Research research, String gun, int ammo,
             int wood, int stone, int food) {
        this.label = label;
        this.entity = entity;
        this.building = building;
        this.research = research;
        this.gun = gun;
        this.ammo = ammo;
        this.wood = wood;
        this.stone = stone;
        this.food = food;
    }
}
