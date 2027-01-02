package com.ejemplo.rtscolony;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Random;

/** Botín de las expediciones del Portal. Java puro, para poder probarlo. */
final class Nether {
    private Nether() {}

    static final int CYCLE_TICKS = 20 * 30, CAP = 256, FOOD = 3, REACH = 24;

    /** Todo lo que puede salir, en el orden de los huecos de la salida. Los de Create solo existen con el mod. */
    static final String[] ITEMS = {
        "minecraft:netherrack", "minecraft:quartz", "minecraft:glowstone_dust", "minecraft:soul_sand",
        "minecraft:nether_wart", "minecraft:blaze_rod", "minecraft:magma_cream", "minecraft:netherite_scrap",
        "create:cinder_flour", "create:scoria", "create:scorchia", "create:rose_quartz", "create:blaze_cake",
        "create:blaze_burner",
    };

    /** Lo que trae una expedición de un Portal de ese nivel. */
    static Map<String, Integer> expedition(Random random, int level) {
        Map<String, Integer> loot = new LinkedHashMap<>();
        loot.put("minecraft:netherrack", 4 * level);
        loot.put("minecraft:quartz", 3 * level);
        loot.put("minecraft:glowstone_dust", 2 * level);
        loot.put("minecraft:soul_sand", level);
        loot.put("minecraft:nether_wart", level);
        if (random.nextInt(2) == 0) loot.put("minecraft:blaze_rod", level);
        if (random.nextInt(4) == 0) loot.put("minecraft:magma_cream", level);
        if (random.nextInt(100) < 2 * level) loot.put("minecraft:netherite_scrap", 1);
        loot.put("create:cinder_flour", 3 * level);
        loot.put("create:scoria", 2 * level);
        loot.put("create:scorchia", 2 * level);
        if (random.nextInt(2) == 0) loot.put("create:rose_quartz", level);
        if (random.nextInt(4) == 0) loot.put("create:blaze_cake", level);
        // El quemador con su blaze dentro: 1 de cada 10 expediciones, sin importar el nivel.
        if (random.nextInt(10) == 0) loot.put("create:blaze_burner", 1);
        return loot;
    }
}
