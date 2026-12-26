package com.ejemplo.rtscolony;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.level.Level;

/**
 * Núcleo atacable de un edificio: aquí se conecta la horda. Es una entidad viva,
 * así que cualquier mob puede tomarla como objetivo. El daño va a la colonia.
 */
public class StructureAnchorEntity extends Mob {
    /** Mobs (además de los zombis) que atacan edificios. */
    public static final TagKey<EntityType<?>> HORDE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "horda"));

    boolean ruined;

    public StructureAnchorEntity(EntityType<? extends StructureAnchorEntity> type, Level level) {
        super(type, level);
        setNoAi(true);
        setNoGravity(true);
        setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 20.0);
    }

    @Override
    public void tick() {
        super.tick();
        if (tickCount % 40 != 0 || ruined || !(level() instanceof ServerLevel server)) return;
        for (Mob mob : server.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(24),
                m -> m.getTarget() == null && (m instanceof Zombie || m.getType().is(HORDE)))) {
            mob.setTarget(this);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        // Solo los enemigos dañan edificios; jugadores y tropas no.
        boolean hostile = source.getEntity() instanceof Enemy
                || (source.getEntity() != null && source.getEntity().getType().is(HORDE));
        if (!hostile || !(level() instanceof ServerLevel server)) return false;
        return Colony.get(server.getServer().overworld()).damage(server, blockPosition(), Math.round(amount));
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !ruined;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            Colony.get(server.getServer().overworld()).forgetAnchor(getUUID());
        }
        super.remove(reason);
    }
}
