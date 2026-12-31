package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;

/** Qué sale de un edificio infestado. Los mutantes son del mod mutantszombies y son opcionales. */
final class RuinZombies {
    private RuinZombies() {}

    static final String TAG = "rtscolony_ruin_mob";

    /** Peligro (0 a 1) desde el que puede salir cada uno. El Mutant Brute queda fuera a propósito. */
    private record Special(String id, float from) {}

    private static final Special[] SPECIALS = {
        new Special("crawler", 0.0F),
        new Special("mutant_zombie", 0.0F),
        new Special("spitter", 0.25F),
        new Special("blister_zombie", 0.25F),
        new Special("split_head_zombie", 0.25F),
        new Special("rotten_mutant", 0.45F),
        new Special("zombie_brute", 0.65F),
    };

    /** Sortea el tipo de zombi. danger de 0 a 1: la probabilidad de un mutante va del 20% al 60%. */
    static EntityType<?> pick(RandomSource random, float danger) {
        EntityType<?> type = EntityType.ZOMBIE;
        if (random.nextFloat() < 0.20F + 0.40F * danger) {
            List<EntityType<?>> options = new ArrayList<>();
            for (Special s : SPECIALS) {
                if (s.from() <= danger) {
                    BuiltInRegistries.ENTITY_TYPE
                            .getOptional(ResourceLocation.fromNamespaceAndPath("mutantszombies", s.id()))
                            .ifPresent(options::add);
                }
            }
            if (!options.isEmpty()) type = options.get(random.nextInt(options.size()));
        }
        return type;
    }

    static Mob spawn(ServerLevel level, BlockPos pos, float danger) {
        if (FronteraPaths.forest(level, pos.getX(), pos.getZ())) return null; // en el bosque no aparecen
        RandomSource random = level.getRandom();
        EntityType<?> type = pick(random, danger);
        Entity entity = type.spawn(level, pos, MobSpawnType.EVENT);
        if (!(entity instanceof Mob mob)) return null;
        mob.getPersistentData().putBoolean(TAG, true);
        return mob;
    }
}
