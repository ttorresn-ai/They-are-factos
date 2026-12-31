package com.ejemplo.rtscolony;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.Level;

/** Punto de un edificio infestado: cuenta como enemigo, así las tropas lo atacan solas. */
public class InfestedTargetEntity extends RuinTargetEntity implements Enemy {
    public InfestedTargetEntity(EntityType<? extends InfestedTargetEntity> type, Level level) {
        super(type, level);
    }
}
