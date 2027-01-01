package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.core.Holder;

/** Los habitantes que caen se levantan: variantes de zombi hechas con atributos, sin mods extra. */
final class Infected {
    private Infected() {}

    /** 65% carne fresca; el resto, variantes. Con mutantszombies, además 1 de cada 10 es de ese mod. */
    static void rise(ServerLevel level, BlockPos pos) {
        FronteraHorde.allowSpawn = true; // los de dentro se levantan aunque sea en la zona segura
        try {
            turn(level, pos);
        } finally {
            FronteraHorde.allowSpawn = false;
        }
    }

    private static void turn(ServerLevel level, BlockPos pos) {
        RandomSource random = level.getRandom();
        if (net.neoforged.fml.ModList.get().isLoaded("mutantszombies") && random.nextInt(10) == 0) {
            RuinZombies.spawn(level, pos, 0.6F);
            return;
        }
        InfectedKind kind = InfectedKind.roll(random.nextInt(InfectedKind.totalWeight()));
        spawn(level, pos, kind);
    }

    private static void spawn(ServerLevel level, BlockPos pos, InfectedKind kind) {
        Zombie zombie = EntityType.ZOMBIE.spawn(level, pos, MobSpawnType.EVENT);
        if (zombie == null) return;
        zombie.setBaby(false);
        set(zombie, Attributes.MAX_HEALTH, kind.health);
        set(zombie, Attributes.MOVEMENT_SPEED, kind.speed);
        set(zombie, Attributes.ATTACK_DAMAGE, kind.damage);
        set(zombie, Attributes.ARMOR, kind.armor);
        set(zombie, Attributes.SCALE, kind.scale);
        if (kind == InfectedKind.HARPY) {
            set(zombie, Attributes.JUMP_STRENGTH, 0.95);
            set(zombie, Attributes.SAFE_FALL_DISTANCE, 12);
        }
        zombie.setHealth((float) kind.health);
        // Algo en la cabeza evita que el sol los queme.
        zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(Items.STONE_BUTTON));
        zombie.setDropChance(EquipmentSlot.HEAD, 0);
        zombie.setCustomName(Component.literal(kind.label));
        zombie.getPersistentData().putBoolean(RuinZombies.TAG, true);
    }

    private static void set(Mob mob, Holder<Attribute> attribute, double value) {
        var instance = mob.getAttribute(attribute);
        if (instance != null) instance.setBaseValue(value);
    }
}
