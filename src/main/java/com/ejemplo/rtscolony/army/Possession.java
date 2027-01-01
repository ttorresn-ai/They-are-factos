package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.RtsColony;
import com.ejemplo.rtscolony.TroopNet;
import com.ejemplo.rtscolony.UnitKind;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.TriState;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.ItemEntityPickupEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * El jugador toma el cuerpo de una unidad. La unidad desaparece del mundo y el jugador ocupa su sitio
 * con su equipo; al salir, todo vuelve a como estaba. Lo necesario para deshacerlo se guarda en los
 * datos del jugador antes de tocar nada.
 */
public final class Possession {
    private Possession() {}

    private static final String KEY = "rtscolony_possession";
    private static final String MARK = "rtscolony_loadout", ABILITY = "rtscolony_ability";
    private static final ResourceLocation MODIFIER =
            ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "control");

    public static void register() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGHEST, Possession::died);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) release(p, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> { // tras un cierre inesperado
            if (e.getEntity() instanceof ServerPlayer p) release(p, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerChangedDimensionEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) release(p, false);
        });
        // Nada del equipo de la unidad puede salir, ni nada de fuera entrar.
        NeoForge.EVENT_BUS.addListener((ItemTossEvent e) -> {
            if (!(e.getPlayer() instanceof ServerPlayer p) || !active(p)) return;
            e.setCanceled(true);
            p.getInventory().add(e.getEntity().getItem().copy());
        });
        NeoForge.EVENT_BUS.addListener((ItemEntityPickupEvent.Pre e) -> {
            if (active(e.getPlayer())) e.setCanPickup(TriState.FALSE);
        });
        NeoForge.EVENT_BUS.addListener((PlayerContainerEvent.Open e) -> {
            if (e.getEntity() instanceof ServerPlayer p && active(p)) p.closeContainer();
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.EntityInteract e) -> {
            if (e.getEntity() instanceof ServerPlayer p && active(p)) e.setCanceled(true);
        });
        NeoForge.EVENT_BUS.addListener((PlayerInteractEvent.RightClickItem e) -> {
            if (e.getEntity() instanceof ServerPlayer p && active(p) && has(e.getItemStack(), ABILITY)) {
                ability(p, e.getItemStack().getItem());
            }
        });
    }

    public static boolean active(Player player) {
        return player.getPersistentData().contains(KEY);
    }

    public static void possess(ServerPlayer player, UUID id) {
        if (player.level().dimension() != Level.OVERWORLD || !player.isAlive() || player.isSpectator()) return;
        release(player, false);
        ServerLevel level = player.serverLevel();
        boolean present = level.getEntity(id) instanceof SoldierEntity;
        SoldierEntity s = present ? (SoldierEntity) level.getEntity(id) : VirtualArmy.get(level).take(player, id);
        if (s == null || !s.isAlive() || !player.getUUID().equals(s.getOwnerUUID())) {
            say(player, "Esa unidad está fuera de alcance");
            return;
        }
        if (s.isPassenger() && !s.getVehicle().onGround() && !s.getVehicle().isInWater()) {
            say(player, "No puedes controlar a un tripulante en vuelo");
            return;
        }
        if (s.isPassenger()) com.ejemplo.rtscolony.sbw.SwPilot.disembark(s); // primero baja del vehículo
        if (present) s.orderStop(false); // sale de la guarnición y olvida sus órdenes
        player.stopRiding();
        player.closeContainer();
        player.inventoryMenu.removed(player); // devuelve lo que hubiera en la rejilla de crafteo

        UnitKind kind = s.kind();
        CompoundTag data = new CompoundTag();
        CompoundTag unit = new CompoundTag();
        s.saveWithoutId(unit);
        data.put("Unit", unit);
        data.put("Inventory", player.getInventory().save(new ListTag()));
        data.putInt("Slot", player.getInventory().selected);
        data.putDouble("X", player.getX());
        data.putDouble("Y", player.getY());
        data.putDouble("Z", player.getZ());
        data.putFloat("Yaw", player.getYRot());
        data.putFloat("Pitch", player.getXRot());
        data.putInt("Mode", player.gameMode.getGameModeForPlayer().getId());
        data.putDouble("MaxHealth", player.getAttribute(Attributes.MAX_HEALTH).getBaseValue());
        data.putFloat("Health", player.getHealth());
        data.putInt("Food", player.getFoodData().getFoodLevel());
        player.getPersistentData().put(KEY, data);

        float ratio = s.getHealth() / s.getMaxHealth();
        Vec3 at = s.position();
        float yaw = s.getYRot();
        ItemStack weapon = s.getMainHandItem().copy();
        if (present) {
            s.transferring = true; // no deja libre su plaza en el ejército
            s.discard();
        }

        player.getInventory().clearContent();
        player.setGameMode(GameType.SURVIVAL);
        player.teleportTo(level, at.x, at.y, at.z, yaw, 0);
        equip(player, kind, weapon);
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health);
        player.setHealth(Math.max(1, kind.health * ratio));
        player.getFoodData().setFoodLevel(20);
        double speed = switch (kind) {
            case COLOSSUS, MORTAR -> 0.22;
            case SENTRY -> 0.15;
            case SCOUT, DOG, BOMB_DOG, DRONE -> 0.4;
            default -> 0.3;
        };
        modify(player, Attributes.MOVEMENT_SPEED, speed / 0.3 - 1, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        if (kind.damage > 0 && (kind.attack == UnitKind.Attack.MELEE || kind.attack == UnitKind.Attack.SLAM)) {
            double base = kind == UnitKind.DOG ? 1 : 6; // puño o espada de hierro
            modify(player, Attributes.ATTACK_DAMAGE, kind.damage - base, AttributeModifier.Operation.ADD_VALUE);
        }
        if (kind == UnitKind.COLOSSUS) {
            modify(player, Attributes.KNOCKBACK_RESISTANCE, 1, AttributeModifier.Operation.ADD_VALUE);
        }
        player.inventoryMenu.broadcastChanges();
        PacketDistributor.sendToPlayer(player, new TroopNet.Possessed(kind.ordinal()));
    }

    /** Vuelve a su cuerpo. Si murió, la unidad se pierde. */
    public static void release(ServerPlayer player, boolean died) {
        if (!active(player)) return;
        CompoundTag data = player.getPersistentData().getCompound(KEY);
        ServerLevel level = player.server.overworld();
        SoldierEntity s = RtsColony.SOLDIER.get().create(level);
        if (s != null) {
            s.load(data.getCompound("Unit"));
            if (died) {
                Colony colony = Colony.get(level);
                colony.release(s.getUUID());
                colony.log("Cayó en combate: " + s.kind().label);
                colony.parteBaja();
                say(player, s.kind().label + " ha caído");
            } else {
                if (player.level() == level) s.moveTo(player.getX(), player.getY(), player.getZ(), player.getYRot(), 0);
                s.setHealth(Math.max(1, s.getMaxHealth() * player.getHealth() / player.getMaxHealth()));
                if (s.kind().gun != null) { // conserva la munición gastada
                    for (ItemStack stack : player.getInventory().items) {
                        if (!has(stack, MARK) || stack.getItem() != s.getMainHandItem().getItem()) continue;
                        ItemStack copy = stack.copy();
                        CustomData.update(DataComponents.CUSTOM_DATA, copy, t -> t.remove(MARK));
                        s.setItemSlot(EquipmentSlot.MAINHAND, copy);
                        break;
                    }
                }
                s.orderStop(false);
                level.addFreshEntity(s);
            }
        }

        unmodify(player, Attributes.MOVEMENT_SPEED);
        unmodify(player, Attributes.ATTACK_DAMAGE);
        unmodify(player, Attributes.KNOCKBACK_RESISTANCE);
        player.removeAllEffects();
        player.clearFire();
        player.fallDistance = 0;
        player.closeContainer();
        player.getInventory().clearContent();
        player.getInventory().load(data.getList("Inventory", Tag.TAG_COMPOUND));
        player.getInventory().selected = data.getInt("Slot");
        player.setGameMode(GameType.byId(data.getInt("Mode")));
        player.getAttribute(Attributes.MAX_HEALTH).setBaseValue(data.getDouble("MaxHealth"));
        player.setHealth(Math.max(1, data.getFloat("Health")));
        player.getFoodData().setFoodLevel(data.getInt("Food"));
        player.getPersistentData().remove(KEY);
        player.teleportTo(level, data.getDouble("X"), data.getDouble("Y"), data.getDouble("Z"),
                data.getFloat("Yaw"), data.getFloat("Pitch"));
        player.inventoryMenu.broadcastChanges();
        PacketDistributor.sendToPlayer(player, new TroopNet.Possessed(-1));
    }

    private static void died(LivingDeathEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !active(p)) return;
        e.setCanceled(true);
        p.setHealth(1);
        release(p, true);
    }

    private static void modify(ServerPlayer p, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a,
            double amount, AttributeModifier.Operation op) {
        var instance = p.getAttribute(a);
        instance.removeModifier(MODIFIER);
        instance.addTransientModifier(new AttributeModifier(MODIFIER, amount, op));
    }

    private static void unmodify(ServerPlayer p,
            net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> a) {
        p.getAttribute(a).removeModifier(MODIFIER);
    }

    // ---------- Equipo ----------

    private static void equip(ServerPlayer p, UnitKind kind, ItemStack weapon) {
        var inv = p.getInventory();
        inv.selected = 0;
        switch (kind.attack) {
            case GUN -> inv.setItem(0, mark(weapon));
            case ARROW -> {
                inv.setItem(0, mark(new ItemStack(kind == UnitKind.CROSSBOW ? Items.CROSSBOW : Items.BOW)));
                inv.setItem(9, mark(new ItemStack(Items.ARROW, 64)));
            }
            case MELEE -> {
                if (kind != UnitKind.DOG) inv.setItem(0, mark(new ItemStack(Items.IRON_SWORD)));
            }
            default -> {
                ItemStack ability = mark(new ItemStack(abilityItem(kind)));
                CustomData.update(DataComponents.CUSTOM_DATA, ability, t -> t.putBoolean(ABILITY, true));
                ability.set(DataComponents.CUSTOM_NAME, Component.literal("Habilidad de " + kind.label + " (clic der.)"));
                inv.setItem(0, ability);
                inv.setItem(1, mark(new ItemStack(Items.IRON_SWORD)));
            }
        }
        inv.setItem(8, mark(new ItemStack(Items.COOKED_BEEF, 8)));
        if (kind == UnitKind.SHIELD) p.setItemSlot(EquipmentSlot.OFFHAND, mark(new ItemStack(Items.SHIELD)));
        if (kind == UnitKind.SHIELD || kind == UnitKind.COLOSSUS || kind == UnitKind.WALKER) {
            p.setItemSlot(EquipmentSlot.HEAD, mark(new ItemStack(Items.IRON_HELMET)));
            p.setItemSlot(EquipmentSlot.CHEST, mark(new ItemStack(Items.IRON_CHESTPLATE)));
        }
    }

    private static Item abilityItem(UnitKind kind) {
        return switch (kind.attack) {
            case FLAME -> Items.BLAZE_ROD;
            case FROST -> Items.PRISMARINE_SHARD;
            case ACID -> Items.SLIME_BALL;
            case TESLA -> Items.LIGHTNING_ROD;
            case RAIL -> Items.END_ROD;
            case HEAL -> Items.GLISTERING_MELON_SLICE;
            case REPAIR -> Items.IRON_NUGGET;
            case BUFF -> Items.NOTE_BLOCK;
            case BOMB -> Items.TNT_MINECART;
            case SLAM -> Items.HEAVY_CORE;
            default -> Items.FIRE_CHARGE;
        };
    }

    private static ItemStack mark(ItemStack stack) {
        if (!stack.isEmpty()) CustomData.update(DataComponents.CUSTOM_DATA, stack, t -> t.putBoolean(MARK, true));
        return stack;
    }

    private static boolean has(ItemStack stack, String key) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getBoolean(key);
    }

    // ---------- Habilidades ----------

    private static void ability(ServerPlayer p, Item item) {
        if (p.getCooldowns().isOnCooldown(item)) return;
        CompoundTag unit = p.getPersistentData().getCompound(KEY).getCompound("Unit");
        UnitKind kind = UnitKind.valueOf(unit.getString("Unit"));
        p.getCooldowns().addCooldown(item, Math.max(10, kind.cooldown));
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND, true);
        ServerLevel level = p.serverLevel();
        Vec3 eye = p.getEyePosition(), look = p.getLookAngle();
        double range = Math.max(4, kind.range);
        Vec3 aim = p.pick(range, 1, false).getLocation();
        switch (kind.attack) {
            case GRENADE, ACID -> {
                double radius = kind == UnitKind.MORTAR ? 5 : 3.5;
                for (LivingEntity e : enemies(level, aim, radius)) {
                    if (hit(p, e, kind.damage) && kind.attack == UnitKind.Attack.ACID) {
                        e.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                    }
                }
                particles(level, kind.attack == UnitKind.Attack.ACID ? ParticleTypes.ITEM_SLIME
                        : ParticleTypes.EXPLOSION, aim, 12, 1.2);
                sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1.2F);
            }
            case FLAME, FROST -> {
                boolean fire = kind.attack == UnitKind.Attack.FLAME;
                for (LivingEntity e : enemies(level, p.position(), range)) {
                    if (e.position().subtract(p.position()).normalize().dot(look) < 0.7) continue;
                    if (!hit(p, e, kind.damage)) continue;
                    if (fire) e.igniteForSeconds(4);
                    else e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                }
                for (int i = 1; i <= range; i++) {
                    particles(level, fire ? ParticleTypes.FLAME : ParticleTypes.SNOWFLAKE,
                            eye.add(look.scale(i)), 4, i * 0.08);
                }
                sound(p, SoundEvents.FIRECHARGE_USE, fire ? 1.5F : 0.6F);
            }
            case TESLA -> {
                Vec3 from = eye, at = aim;
                var near = new java.util.ArrayList<>(enemies(level, aim, 8));
                for (int jump = 0; jump < 5 && !near.isEmpty(); jump++) {
                    Vec3 c = at;
                    LivingEntity next = near.stream()
                            .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(c))).get();
                    near.remove(next);
                    hit(p, next, kind.damage);
                    at = next.getEyePosition();
                    for (double t = 0; t <= 1; t += 0.1) particles(level, ParticleTypes.ELECTRIC_SPARK, from.lerp(at, t), 1, 0.05);
                    from = at;
                }
                sound(p, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.8F);
            }
            case RAIL -> {
                Vec3 end = eye.add(look.scale(range));
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(eye, end).inflate(1),
                        e -> e instanceof Enemy && e.isAlive()
                                && e.getBoundingBox().inflate(0.3).clip(eye, end).isPresent())) {
                    hit(p, e, kind.damage);
                }
                for (int i = 1; i <= range; i++) particles(level, ParticleTypes.END_ROD, eye.add(look.scale(i)), 1, 0);
                sound(p, SoundEvents.WARDEN_SONIC_BOOM, 1.8F);
            }
            case SLAM -> {
                for (LivingEntity e : enemies(level, p.position(), range)) {
                    if (hit(p, e, kind.damage)) e.knockback(1.5, p.getX() - e.getX(), p.getZ() - e.getZ());
                }
                particles(level, ParticleTypes.EXPLOSION, p.position(), 6, 2);
                sound(p, SoundEvents.ANVIL_LAND, 0.5F);
            }
            case HEAL, REPAIR -> {
                boolean repair = kind.attack == UnitKind.Attack.REPAIR;
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(8),
                        e -> e.isAlive() && SoldierEntity.isFriendly(e)
                                && repair == (e instanceof SoldierEntity s && s.kind().isMachine()))) {
                    e.heal(kind.damage);
                    particles(level, repair ? ParticleTypes.CRIT : ParticleTypes.HEART, e.getEyePosition(), 4, 0.3);
                }
                sound(p, SoundEvents.BREWING_STAND_BREW, 1.2F);
            }
            case BUFF -> {
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                        p.getBoundingBox().inflate(range), SoldierEntity::isFriendly)) {
                    e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 0));
                    e.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0));
                }
                sound(p, SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.8F);
            }
            case BOMB -> {
                for (LivingEntity e : enemies(level, p.position(), 4.5)) hit(p, e, kind.damage);
                particles(level, ParticleTypes.EXPLOSION, p.position(), 8, 1.5);
                sound(p, SoundEvents.GENERIC_EXPLODE.value(), 1);
                release(p, true);
            }
            default -> {}
        }
    }

    private static List<LivingEntity> enemies(ServerLevel level, Vec3 center, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(center, center).inflate(radius),
                e -> e instanceof Enemy && e.isAlive()
                        && e.position().distanceTo(center) <= radius + e.getBbWidth() / 2);
    }

    private static boolean hit(ServerPlayer p, LivingEntity e, float amount) {
        return e.hurt(p.damageSources().playerAttack(p), amount);
    }

    private static void particles(ServerLevel level, ParticleOptions type, Vec3 at, int count, double spread) {
        level.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, 0);
    }

    private static void sound(ServerPlayer p, SoundEvent sound, float pitch) {
        p.level().playSound(null, p.blockPosition(), sound, p.getSoundSource(), 1, pitch);
    }

    private static void say(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), true);
    }
}
