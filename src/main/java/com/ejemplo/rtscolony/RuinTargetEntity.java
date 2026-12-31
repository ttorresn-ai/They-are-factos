package com.ejemplo.rtscolony;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.Level;

/**
 * Punto atacable de un edificio: hay uno por lado y comparten la vida del edificio. No cuenta como enemigo:
 * las tropas solo lo atacan si se les ordena (ver InfestedTargetEntity). No se guarda: Ruins lo vuelve a crear.
 */
public class RuinTargetEntity extends Mob {
    long ruin; // clave del chunk del edificio
    long outpost; // distinto de 0: ruina de alto riesgo

    public RuinTargetEntity(EntityType<? extends RuinTargetEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        noPhysics = true;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel server)) return false;
        if (outpost != 0) return Outposts.get(server).hit(server, this, source.getEntity(), amount);
        return Ruins.get(server).hit(server, this, source.getEntity(), amount);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity other) {
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }
}
