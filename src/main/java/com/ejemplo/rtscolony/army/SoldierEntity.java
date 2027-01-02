package com.ejemplo.rtscolony.army;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.Moral;
import com.ejemplo.rtscolony.Ordenes;
import com.ejemplo.rtscolony.Research;
import com.ejemplo.rtscolony.ResearchEffects;
import com.ejemplo.rtscolony.RutaPatrulla;
import com.ejemplo.rtscolony.UnitKind;
import com.ejemplo.rtscolony.sbw.SwPilot;
import com.ejemplo.rtscolony.sbw.SwVehicle;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;
import java.util.UUID;
import com.ejemplo.rtscolony.Rutas;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.Pose;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

public class SoldierEntity extends PathfinderMob implements OwnableEntity {
    private static final EntityDataAccessor<Integer> KIND =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.INT);

    /** IDLE defiende su puesto y vuelve a él; HOLD no se mueve. El orden coincide con el panel. */
    private enum Order { IDLE, MOVE, ATTACK_MOVE, PATROL, HOLD }

    private record Waypoint(Vec3 pos, boolean attack, UUID target, int dot) {}

    private static final double LEASH = 12;   // cuánto se aleja de su puesto persiguiendo
    private static final double ACQUIRE = 14; // a qué distancia persigue mientras avanza
    private static final double SUPPORT = 24; // a qué distancia va a curar o reparar
    private static final int GIVE_UP = 200;   // ticks persiguiendo sin alcanzar

    private static final byte ATTACK_EVENT = 70;
    private static final EntityDataAccessor<Boolean> AIMING =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int AIM_TICKS = 8; // lo que tarda en encarar antes del primer tiro

    private static final EntityDataAccessor<Boolean> RELOADING =
            SynchedEntityData.defineId(SoldierEntity.class, EntityDataSerializers.BOOLEAN);
    private static final int JAMMED = 240; // más que la recarga más larga (ametralladora, 7,5 s)

    private int lastAimed = -1000;   // servidor
    private int silent;              // ticks en combate sin poder disparar
    private static long lastReloadRadio = -1000; // una parte de recarga como mucho cada 10 s en todo el mundo
    private boolean reportedDry;
    private float aim, previousAim;  // cliente: 0 = en reposo, 1 = apuntando
    private float load, previousLoad; // cliente: postura de recarga

    private UUID owner, forcedTarget;
    private int attackStart = -1000;
    private UnitKind kind = UnitKind.MILITIA;
    private BlockPos home = BlockPos.ZERO;
    private Order order = Order.IDLE;
    private Vec3 destination, post;
    private RutaPatrulla patrolRoute; // puntos de control en ida y vuelta (T35)
    private boolean rearguard;        // retaguardia: mantiene el puesto atrincherado (T35)
    private UUID ignored;
    private int chasing, ignoreTicks;
    private int huntDot;    // zombi-punto elegido como blanco; 0 = ninguno
    private Vec3 huntPos;
    private final Deque<Waypoint> queued = new ArrayDeque<>();
    private int wait, lastNoise;
    private UUID boarding;
    private int boardingTicks;
    private final SwPilot.State vehicleState = new SwPilot.State();

    /** El orden coincide con el panel: agresiva, defensiva, alto el fuego. */
    private static final int AGGRESSIVE = 0, DEFENSIVE = 1, PASSIVE = 2;
    private int posture = DEFENSIVE;
    private double pace = 1;        // en grupo, todas marchan al paso de la más lenta
    private float formYaw = Float.NaN; // hacia dónde mira su formación; NaN = no tiene puesto
    private boolean formed;         // ya llegó a su puesto y lo guarda
    private boolean loose;          // destino en zona sin cargar: la altura se ajusta al llegar

    private BlockPos shelter;       // esquina del edificio asignado; null = ninguno
    private boolean inside;         // ya está atrincherada
    boolean transferring;           // el jugador toma su cuerpo: se retira sin darla de baja
    private float aimYaw;
    private int aimedShot = -1000, stuck;
    private double bestLeft = Double.MAX_VALUE;
    private Vec3 lastDestination;
    private Vec3 entry;             // por dónde entró: por ahí sale
    private Colony.Shelter cover;   // datos del edificio mientras está dentro
    private int approach;           // ticks cerca del edificio sin llegar a la puerta

    public SoldierEntity(EntityType<? extends SoldierEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
        if (getNavigation() instanceof GroundPathNavigation ground) ground.setCanOpenDoors(true);
    }

    public static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0)
                .add(Attributes.FOLLOW_RANGE, 48);
    }

    boolean setup(UUID owner, UnitKind kind, BlockPos home) {
        this.owner = owner;
        this.kind = kind;
        this.home = home;
        entityData.set(KIND, kind.ordinal());
        refreshDimensions();
        // Solo las armas de fuego son objetos (TACZ); las demás forman parte del modelo.
        ItemStack weapon = kind.gun != null ? TaczGun.create(kind.gun, kind.ammo) : ItemStack.EMPTY;
        if (kind.attack == UnitKind.Attack.GUN && weapon.isEmpty()) return false; // el arma no está instalada
        equip(EquipmentSlot.MAINHAND, weapon);
        if (kind == UnitKind.SHIELD) equip(EquipmentSlot.OFFHAND, new ItemStack(Items.SHIELD));
        getAttribute(Attributes.MAX_HEALTH).setBaseValue(kind.health);
        getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(switch (kind) {
            case COLOSSUS, MORTAR -> 0.22;
            case SENTRY -> 0.15;
            case SCOUT, DOG, BOMB_DOG, DRONE -> 0.4;
            default -> 0.3;
        });
        getAttribute(Attributes.KNOCKBACK_RESISTANCE).setBaseValue(kind == UnitKind.COLOSSUS ? 1 : 0);
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(Math.max(32, kind.range));
        setHealth(getMaxHealth());
        setCustomName(Component.literal(kind.label));
        return true;
    }

    private void equip(EquipmentSlot slot, ItemStack stack) {
        setItemSlot(slot, stack);
        setDropChance(slot, 0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(KIND, 0);
        builder.define(AIMING, false);
        builder.define(RELOADING, false);
    }

    /** El tipo llega al cliente para elegir modelo y textura. */
    public UnitKind kind() {
        return UnitKind.values()[entityData.get(KIND)];
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (KIND.equals(key)) refreshDimensions();
    }

    @Override
    protected EntityDimensions getDefaultDimensions(Pose pose) {
        return switch (kind()) {
            case DOG, BOMB_DOG -> EntityDimensions.scalable(0.7F, 0.9F);
            case COLOSSUS -> EntityDimensions.scalable(1.1F, 3.3F);
            case WALKER -> EntityDimensions.scalable(1.4F, 2.4F);
            default -> super.getDefaultDimensions(pose);
        };
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == ATTACK_EVENT) attackStart = tickCount;
        else super.handleEntityEvent(id);
    }

    /** El Coloso cuenta como máquina para repararlo, pero lleva una persona dentro. */
    boolean isArmoredPerson() {
        return kind == UnitKind.COLOSSUS;
    }

    /** Ticks desde el último ataque (para animar en el cliente). */
    float sinceAttack(float age) {
        return age - attackStart;
    }

    @Override
    public void aiStep() {
        super.aiStep();
        // Al marchar disparando, el cuerpo sigue mirando al blanco aunque las piernas vayan a otro lado.
        if (!level().isClientSide && aims() && tickCount - aimedShot <= 10) {
            setYRot(aimYaw);
            yBodyRot = aimYaw;
            yHeadRot = aimYaw;
        }
        if (level().isClientSide) {
            previousAim = aim;
            aim = net.minecraft.util.Mth.clamp(aim + (entityData.get(AIMING) ? 0.2F : -0.15F), 0, 1);
            previousLoad = load;
            load = net.minecraft.util.Mth.clamp(load + (entityData.get(RELOADING) ? 0.2F : -0.2F), 0, 1);
        }
    }

    /** Cuánto está apuntando, suavizado entre ticks (para animar en el cliente). */
    float aimAmount(float age) {
        return net.minecraft.util.Mth.lerp(net.minecraft.util.Mth.clamp(age - tickCount, 0, 1), previousAim, aim);
    }

    /** Cuánto está en la postura de recarga (solo armas de fuego). */
    float reloadAmount(float age) {
        return net.minecraft.util.Mth.lerp(net.minecraft.util.Mth.clamp(age - tickCount, 0, 1), previousLoad, load);
    }

    private boolean aims() {
        return switch (kind.attack) {
            case ARROW, GUN, GRENADE, RAIL -> true;
            default -> false;
        };
    }

    @Override
    public UUID getOwnerUUID() {
        return owner;
    }

    double range() {
        return kind.range;
    }

    /** No hay fuego amigo entre jugadores, civiles y tropas. */
    public static boolean isFriendly(LivingEntity e) {
        return e instanceof SoldierEntity || e instanceof CivilEntity || e instanceof Player;
    }

    private boolean isHostile(LivingEntity e) {
        return e != this && e.isAlive() && !isFriendly(e) && (e instanceof Enemy || e == getTarget());
    }

    private boolean busy() {
        return destination != null || forcedTarget != null || huntDot != 0;
    }

    // ---- Vehículos de Superb Warfare ----

    public SwPilot.State vehicleState() {
        return vehicleState;
    }

    /** A dónde va por orden, o null. */
    public Vec3 destination() {
        // Un zombi-punto elegido como blanco: el vehículo se acerca a él.
        return destination != null ? destination : huntDot != 0 ? huntPos : null;
    }

    public Vec3 post() {
        return post;
    }

    /** Marcha sin detenerse a combatir. */
    public boolean pureMove() {
        return order == Order.MOVE;
    }

    public boolean holds() {
        return order == Order.HOLD;
    }

    public LivingEntity forced() {
        return forcedTarget != null && level() instanceof ServerLevel server
                && server.getEntity(forcedTarget) instanceof LivingEntity t && t.isAlive() ? t : null;
    }

    /** Llegó al destino: la patrulla pasa al siguiente punto de control o vuelve, y lo demás encadena. */
    public void reached() {
        if (destination == null) return;
        if (order == Order.PATROL && patrolRoute != null && patrolRoute.puntos().size() > 1) {
            patrolRoute = patrolRoute.avanzar();
            destination = toVec(patrolRoute.actual());
            getNavigation().stop();
        } else {
            next();
        }
    }

    /** Pasajero en un asiento sin arma: dispara la suya si el vehículo es abierto. */
    public void fireFromSeat() {
        if (kind.attack == UnitKind.Attack.HEAL || kind.attack == UnitKind.Attack.REPAIR
                || kind.attack == UnitKind.Attack.BUFF || kind.range < 7) return;
        LivingEntity target = getTarget();
        if (target == null || !target.isAlive() || !inReach(target)) return;
        for (LivingEntity e : level().getEntitiesOfClass(LivingEntity.class,
                new net.minecraft.world.phys.AABB(getEyePosition(), target.getEyePosition()).inflate(1),
                e -> e != this && isFriendly(e) && e.getRootVehicle() != getRootVehicle())) {
            if (e.getBoundingBox().inflate(0.5).clip(getEyePosition(), target.getEyePosition()).isPresent()) return;
        }
        if (wait == 0) attack((ServerLevel) level(), target);
    }

    void orderBoard(Entity vehicle) {
        clearOrders();
        order = Order.IDLE;
        boarding = vehicle.getUUID();
        boardingTicks = 0;
    }

    UUID boarding() {
        return boarding;
    }

    private void board(ServerLevel level) {
        Entity vehicle = level.getEntity(boarding);
        if (vehicle == null || !vehicle.isAlive() || SwVehicle.isWreck(vehicle)
                || vehicle.getPassengers().size() >= SwVehicle.seats(vehicle) || ++boardingTicks > 600) {
            boarding = null;
            getNavigation().stop();
            post = position();
            return;
        }
        double gap = Math.sqrt(vehicle.getBoundingBox().distanceToSqr(position()));
        if (gap < 2.5 || boardingTicks > 200 && gap < 6) {
            getNavigation().stop();
            if (startRiding(vehicle)) {
                SwPilot.takeWheel(this, vehicle);
                boarding = null;
                post = position();
            }
        } else if (boardingTicks % 10 == 1) {
            getNavigation().moveTo(vehicle, 1.1);
        }
    }

    private void clearOrders() {
        leave();
        boarding = null;
        queued.clear();
        destination = null;
        formYaw = Float.NaN;
        formed = false;
        patrolRoute = null;
        forcedTarget = null;
        huntDot = 0;
        ignored = null;
        chasing = 0;
        setTarget(null);
        getNavigation().stop();
    }

    public int posture() {
        return posture;
    }

    void setPosture(int value) {
        posture = net.minecraft.util.Mth.clamp(value, AGGRESSIVE, PASSIVE);
        if (posture == PASSIVE && forcedTarget == null) setTarget(null);
    }

    void pace(double value) {
        pace = value;
    }

    void keepFormation(float yaw) {
        formYaw = yaw;
    }

    public boolean rearguard() {
        return rearguard;
    }

    void setRearguard(boolean value) {
        rearguard = value;
    }

    void orderMove(Vec3 to, boolean attack, boolean patrol, boolean queue) {
        // Patrulla encadenada (Mayús): añade otro punto de control sin reiniciar la ruta.
        if (patrol && queue && order == Order.PATROL && patrolRoute != null) {
            patrolRoute = patrolRoute.conPunto(puntoDe(to));
            return;
        }
        if (queue && !patrol && busy() && order != Order.PATROL) {
            queued.add(new Waypoint(to, attack, null, 0));
            return;
        }
        clearOrders();
        pace = 1;
        loose = !level().isLoaded(BlockPos.containing(to));
        order = patrol ? Order.PATROL : attack ? Order.ATTACK_MOVE : Order.MOVE;
        if (patrol) {
            patrolRoute = RutaPatrulla.crear(puntoDe(position()), java.util.List.of(puntoDe(to)));
            destination = toVec(patrolRoute.actual());
        } else {
            destination = to;
        }
    }

    private static RutaPatrulla.Punto puntoDe(Vec3 v) {
        return new RutaPatrulla.Punto(v.x, v.y, v.z);
    }

    private static Vec3 toVec(RutaPatrulla.Punto p) {
        return new Vec3(p.x(), p.y(), p.z());
    }

    void orderAttack(LivingEntity target, boolean queue) {
        if (isFriendly(target)) return;
        if (inside) { // dispara desde dentro, sin salir
            huntDot = 0;
            forcedTarget = target.getUUID();
            setTarget(target);
            return;
        }
        if (queue && busy() && order != Order.PATROL) {
            queued.add(new Waypoint(null, true, target.getUUID(), 0));
            return;
        }
        clearOrders();
        order = Order.IDLE;
        forcedTarget = target.getUUID();
        setTarget(target);
    }

    /** Atacar un zombi que ahora es un punto. */
    void orderHunt(int dot, Vec3 at, boolean queue) {
        if (!inside && queue && busy() && order != Order.PATROL) {
            queued.add(new Waypoint(at, true, null, dot));
            return;
        }
        if (inside) {
            forcedTarget = null;
            setTarget(null);
        } else {
            clearOrders();
            pace = 1;
            order = Order.IDLE;
        }
        huntDot = dot;
        huntPos = at;
    }

    public int huntDot() {
        return huntDot;
    }

    /** Encara y golpea hacia ese lugar (el daño a los puntos lo aplica quien los lleva). */
    public void strike(double x, double z) {
        float yaw = (float) (Math.toDegrees(Math.atan2(z - getZ(), x - getX())) - 90);
        setYRot(yaw);
        yBodyRot = yaw;
        yHeadRot = yaw;
        level().broadcastEntityEvent(this, ATTACK_EVENT);
    }

    /** Muestra el ataque propio de la unidad contra ese lugar. */
    public void firma(Vec3 at) {
        if (!(level() instanceof ServerLevel level)) return;
        com.ejemplo.rtscolony.CombatFx.send(level, com.ejemplo.rtscolony.CombatFx.Kind.FIRMA,
                getEyePosition(), at, kind.ordinal());
    }

    /** Sigue al punto elegido; si ya es entidad, lo ataca como a cualquier enemigo. */
    private void trackDot(ServerLevel level) {
        var dots = com.ejemplo.rtscolony.FronteraDots.get(level.getServer().overworld());
        Vec3 at = dots.position(huntDot);
        if (at != null) {
            huntPos = new Vec3(at.x, getY(), at.z);
            return;
        }
        var mob = dots.entity(level, huntDot);
        huntDot = 0;
        if (mob != null) {
            forcedTarget = mob.getUUID();
            setTarget(mob);
        } else {
            next();
        }
    }

    public void orderStop(boolean hold) {
        if (hold && inside) { // "mantener" no saca de la guarnición; "detener" sí
            huntDot = 0;
            forcedTarget = null;
            setTarget(null);
            return;
        }
        clearOrders();
        order = hold ? Order.HOLD : Order.IDLE;
        post = position();
    }

    // ---------- Paso a virtual ----------
    /** Puntos pendientes, en orden; un blanco fijado cuenta como su posición. */
    List<Vec3> route() {
        List<Vec3> route = new java.util.ArrayList<>();
        ServerLevel level = (ServerLevel) level();
        if (forcedTarget != null && level.getEntity(forcedTarget) != null) {
            route.add(level.getEntity(forcedTarget).position());
        } else if (destination != null) {
            route.add(destination);
        } else if (huntDot != 0) {
            route.add(huntPos);
        }
        for (Waypoint w : queued) {
            if (w.pos() != null) route.add(w.pos());
        }
        return route;
    }

    /** Lo que se dibuja con la unidad elegida: camino inmediato y órdenes pendientes. */
    public List<Rutas.Paso> mapRoute() {
        List<Rutas.Paso> out = new java.util.ArrayList<>();
        ServerLevel level = (ServerLevel) level();
        var enemy = forcedTarget == null ? null : level.getEntity(forcedTarget);
        if (enemy != null) {
            path(out, enemy.position(), Rutas.ATACAR);
        } else if (huntDot != 0 && huntPos != null) {
            path(out, huntPos, Rutas.ATACAR);
        } else if (order == Order.PATROL && patrolRoute != null) {
            var points = patrolRoute.puntos();
            path(out, toVec(patrolRoute.actual()), Rutas.PATRULLAR);
            int way = patrolRoute.sentido();
            for (int i = patrolRoute.indice() + way; i >= 0 && i < points.size(); i += way) {
                add(out, toVec(points.get(i)), Rutas.PATRULLAR, false);
            }
        } else if (destination != null) {
            path(out, destination, order == Order.ATTACK_MOVE ? Rutas.ATACAR : Rutas.MOVER);
        } else if (shelter != null && !inside && cover != null) { // de camino a la guarnición
            double half = cover.side() / 2.0;
            path(out, new Vec3(cover.from().getX() + half, getY(), cover.from().getZ() + half), Rutas.MOVER);
        }
        for (Waypoint w : queued) {
            var queuedEnemy = w.target() == null ? null : level.getEntity(w.target());
            Vec3 at = queuedEnemy != null ? queuedEnemy.position() : w.pos();
            if (at != null) add(out, at, w.attack() ? Rutas.ATACAR : Rutas.MOVER, false);
        }
        return out;
    }

    /** Los primeros nodos del camino que sigue de verdad (para que la línea rodee obstáculos) y el destino. */
    private void path(List<Rutas.Paso> out, Vec3 goal, int type) {
        var path = getNavigation().getPath();
        if (path != null && !path.isDone() && !isPassenger()) {
            int end = Math.min(path.getNodeCount(), path.getNextNodeIndex() + 36);
            for (int i = path.getNextNodeIndex(); i < end; i += 3) {
                var node = path.getNodePos(i);
                // Si el camino aún va a otro sitio (orden recién cambiada), no se mezcla.
                if (path.getTarget().distToCenterSqr(goal.x, goal.y, goal.z) > 36) break;
                add(out, Vec3.atBottomCenterOf(node), type, true);
            }
        }
        add(out, goal, type, false);
    }

    private static void add(List<Rutas.Paso> out, Vec3 p, int type, boolean node) {
        if (out.size() < Rutas.MAX_PASOS) out.add(new Rutas.Paso(p.x, p.y, p.z, type, node));
    }

    boolean attacking() {
        return forcedTarget != null || huntDot != 0 || order == Order.ATTACK_MOVE;
    }

    boolean holding() {
        return order == Order.HOLD;
    }

    RutaPatrulla patrolRoute() {
        return order == Order.PATROL ? patrolRoute : null;
    }

    /** Restaura una ruta de patrulla completa (al materializar una unidad virtual). */
    void restorePatrol(RutaPatrulla route) {
        if (route == null || route.puntos().isEmpty()) return;
        clearOrders();
        pace = 1;
        order = Order.PATROL;
        patrolRoute = route;
        destination = toVec(route.actual());
        loose = !level().isLoaded(BlockPos.containing(destination));
    }

    // ---------- Guarnición ----------
    public BlockPos shelterPos() {
        return shelter;
    }

    /** Las máquinas y los perros no entran en edificios. */
    boolean canGarrison() {
        return !isPassenger(); // todas las tropas pueden fortificar, también las que se agreguen
    }

    void orderGarrison(Colony.Shelter to) {
        clearOrders();
        pace = 1;
        loose = false;
        shelter = to.from();
        order = Order.MOVE;
        destination = Vec3.atBottomCenterOf(to.from().offset(to.side() / 2, 1, to.side() / 2));
        approach = 0;
    }

    /** Distancia horizontal desde un punto hasta el borde del lote. */
    private double fromLot(Vec3 p) {
        double dx = Math.max(0, Math.max(cover.from().getX() - p.x, p.x - (cover.from().getX() + cover.side())));
        double dz = Math.max(0, Math.max(cover.from().getZ() - p.z, p.z - (cover.from().getZ() + cover.side())));
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** Entra al llegar, y sale si el edificio cae, se infecta o se demuele. */
    private void garrisonTick(ServerLevel level) {
        if (shelter == null) return;
        // Sin el terreno cargado no se comprueba nada.
        if (!level.isLoaded(shelter)) return;
        boolean refresh = cover == null || tickCount % 10 == 0;
        if (refresh) cover = Colony.get(level.getServer().overworld()).shelter(shelter);
        if (cover == null) {
            boolean was = inside;
            leave();
            if (was) {
                order = Order.IDLE;
                post = position();
            }
            return;
        }
        if (inside) {
            // Una mejora o reparación puede haber cambiado el techo.
            if (tickCount % 40 == 0 && (!level.noCollision(this)
                    || level.noCollision(this, getBoundingBox().move(0, -0.6, 0)))) {
                climb(level);
            }
            return;
        }
        double gap = fromLot(position());
        if (gap <= 6) approach++;
        if (gap <= 2.5 || approach > 200) enter(level);
    }

    private void enter(ServerLevel level) {
        entry = position();
        inside = true;
        queued.clear();
        destination = null;
        order = Order.HOLD;
        getNavigation().stop();
        setNoGravity(true);
        setDeltaMovement(Vec3.ZERO);
        climb(level);
        post = position();
        getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(Math.max(32, reach()));
        // Los que venían a por ella pierden el blanco y pasan a atacar el edificio.
        for (Mob m : level.getEntitiesOfClass(Mob.class, getBoundingBox().inflate(48), m -> m.getTarget() == this)) {
            m.setTarget(null);
        }
    }

    /** Se coloca en una plataforma alta del edificio, repartida con las compañeras. */
    private void climb(ServerLevel level) {
        BlockPos from = cover.from();
        int side = cover.side();
        List<BlockPos> spots = new java.util.ArrayList<>();
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                BlockPos at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, from.offset(x, 0, z));
                if (at.getY() < from.getY() + 3) continue; // a ras de suelo no
                int flat = 0; // descarta antenas, chimeneas y remates sueltos
                for (var dir : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                    BlockPos next = at.relative(dir);
                    if (level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, next).getY() == at.getY()) flat++;
                }
                if (flat >= 2) spots.add(at);
            }
        }
        spots.sort(java.util.Comparator.<BlockPos>comparingInt(p -> -p.getY())
                .thenComparingDouble(p -> -p.distSqr(from.offset(side / 2, p.getY() - from.getY(), side / 2))));
        List<SoldierEntity> mates = level.getEntitiesOfClass(SoldierEntity.class,
                new net.minecraft.world.phys.AABB(from).expandTowards(side, 64, side),
                s -> s != this && s.inside && from.equals(s.shelter));
        for (BlockPos p : spots) {
            Vec3 spot = Vec3.atBottomCenterOf(p);
            if (mates.stream().noneMatch(s -> s.position().distanceToSqr(spot) < 2)) {
                setPos(spot.x, spot.y, spot.z);
                return;
            }
        }
        Vec3 roof = Vec3.atBottomCenterOf(level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                from.offset(side / 2, 0, side / 2)));
        setPos(roof.x, roof.y, roof.z);
    }

    private void leave() {
        if (inside) {
            inside = false;
            setNoGravity(false);
            if (entry != null) teleportTo(entry.x, entry.y, entry.z);
            getAttribute(Attributes.FOLLOW_RANGE).setBaseValue(Math.max(32, kind.range));
            post = position();
        }
        shelter = null;
        cover = null;
        approach = 0;
    }

    /** Atrincherada no recibe daño: los golpes los aguanta el edificio. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (inside && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return false;
        return super.hurt(source, amount);
    }

    @Override
    public boolean canBeSeenAsEnemy() {
        return !inside && super.canBeSeenAsEnemy();
    }

    @Override
    public boolean isPushable() {
        return !inside && super.isPushable();
    }

    // ---------- Alcance y visión ----------
    private boolean ranged() {
        return kind.ranged();
    }

    /** Alcance actual, con la ventaja del edificio. */
    public double alcance() {
        return reach();
    }

    private double reach() {
        return !inside || cover == null ? kind.range : kind.coverRange(cover.rangeBonus());
    }

    /** Las de rango ven y disparan a través de las construcciones del mod. */
    private boolean canSee(LivingEntity target) {
        if (getSensing().hasLineOfSight(target)) return true;
        if (!ranged() && !(inside && kind.throwsFromCover())) return false;
        ServerLevel level = (ServerLevel) level();
        Colony colony = Colony.get(level.getServer().overworld());
        Vec3 from = getEyePosition(), to = target.getEyePosition();
        return BlockGetter.traverseBlocks(from, to, colony, (c, pos) -> {
            var shape = level.getBlockState(pos).getCollisionShape(level, pos);
            if (shape.isEmpty() || c.isStructureBlock(pos)) return null;
            return shape.clip(from, to, pos) != null ? Boolean.FALSE : null;
        }, c -> Boolean.TRUE);
    }

    /** Daño por tiro cuando la bala de TACZ no puede llegar porque hay un edificio en medio. */
    private float piercingDamage() {
        return switch (kind) {
            case SNIPER, CAZADOR -> 45;
            case GRENADIER -> 20;
            case SHOTGUN -> 18;
            case RIFLE -> 9;
            case ASSAULT -> 8;
            case GUNNER -> 7;
            case CARABINERO -> 6;
            default -> 5;
        };
    }

    private void tracer(ServerLevel level, LivingEntity target) {
        Vec3 from = getEyePosition(), to = target.getEyePosition();
        int steps = (int) Math.ceil(from.distanceTo(to) / 2);
        for (int i = 1; i < steps; i++) {
            particles(level, ParticleTypes.CRIT, from.lerp(to, (double) i / steps), 1, 0);
        }
    }

    /** Pasa a la siguiente orden encadenada o se queda donde está. */
    private void next() {
        Waypoint w = queued.poll();
        chasing = 0;
        patrolRoute = null;
        getNavigation().stop();
        if (w != null && w.dot() != 0) {
            order = Order.IDLE;
            destination = null;
            huntDot = w.dot();
            huntPos = w.pos();
        } else if (w == null) {
            order = Order.IDLE;
            formed = !Float.isNaN(formYaw) && destination != null;
            post = formed ? destination : position();
            destination = null;
        } else if (w.target() != null) {
            order = Order.IDLE;
            destination = null;
            forcedTarget = w.target();
        } else {
            order = w.attack() ? Order.ATTACK_MOVE : Order.MOVE;
            destination = w.pos();
        }
    }

    /** Lo que muestra el panel: el ordinal de la orden, o 5 si ataca un blanco fijado. */
    public int stance() {
        return forcedTarget != null || huntDot != 0 ? 5 : order.ordinal();
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide && !transferring && reason.shouldDestroy() && level().getServer() != null) {
            com.ejemplo.rtscolony.Colony.get(level().getServer().overworld()).release(getUUID());
        }
        super.remove(reason);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new OpenDoorGoal(this, true));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        // mustSee = false: no suelta un blanco que quedó detrás de un edificio.
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 10, false, false,
                e -> e instanceof Enemy));
    }

    @Override
    protected void customServerAiStep() {
        ServerLevel level = (ServerLevel) level();
        if (post == null) post = position();
        if (tickCount % 100 == 1) {
            com.ejemplo.rtscolony.Colony.get(level.getServer().overworld()).enlist(getUUID(), kind);
        }
        garrisonTick(level);
        if (forcedTarget != null) {
            if (level.getEntity(forcedTarget) instanceof LivingEntity t && t.isAlive()) {
                setTarget(t);
            } else {
                // Si no murió sino que pasó a ser un punto, se le sigue persiguiendo.
                var dots = com.ejemplo.rtscolony.FronteraDots.get(level.getServer().overworld());
                int dot = dots.idOf(forcedTarget);
                forcedTarget = null;
                setTarget(null);
                if (dot != 0) {
                    huntDot = dot;
                    huntPos = dots.position(dot);
                } else {
                    next();
                }
            }
        }
        if (huntDot != 0 && tickCount % 5 == 0) trackDot(level);
        LivingEntity target = getTarget();
        boolean gun = kind.gun != null && Army.hasGuns();
        boolean dry = gun && TaczGun.dry(getMainHandItem());
        if (ignoreTicks > 0) ignoreTicks--;
        if (target != null && (!target.isAlive() || isFriendly(target)
                || ignoreTicks > 0 && target.getUUID().equals(ignored)
                || posture == PASSIVE && forcedTarget == null)) {
            setTarget(null);
            target = null;
        }
        if (target == null && (ranged() || inside) && !dry && posture != PASSIVE && tickCount % 5 == 0) {
            // Ordena por distancia y solo traza la visión hasta el primero que se puede alcanzar.
            target = around(level, position(), reach()).stream()
                    .sorted(java.util.Comparator.comparingDouble(this::distanceToSqr))
                    .filter(this::inReach).findFirst().orElse(null);
            if (target != null) setTarget(target);
        }
        if (wait > 0) wait--;
        if (tickCount % 10 == 0 && !kind.isMachine() && getHealth() < getMaxHealth() * 0.35F) {
            Blood.drip(level, this);
        }

        // En un vehículo manda el piloto; la IA de a pie no hace nada.
        if (isPassenger() && SwVehicle.isVehicle(getVehicle())) {
            boarding = null;
            getNavigation().stop();
            if (kind.gun != null && Army.hasGuns()) TaczGun.ready(this, target != null, false);
            SwPilot.tick(this, getVehicle());
            return;
        }
        if (boarding != null) {
            board(level);
            return;
        }

        boolean support = kind.attack == UnitKind.Attack.HEAL || kind.attack == UnitKind.Attack.REPAIR;
        boolean engaged = false;
        if (support) {
            heal(level);
        } else if (kind.attack == UnitKind.Attack.BUFF) {
            cheer(level);
        } else if (target != null && !dry) {
            engaged = inReach(target);
            // Si el blanco queda lejos pero hay otro a mano, cambia a ese.
            if (!engaged && forcedTarget == null && tickCount % (inside || order != Order.IDLE ? 5 : 20) == 0) {
                LivingEntity near = around(level, position(), reach()).stream()
                        .filter(this::inReach)
                        .min(java.util.Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
                if (near != null) {
                    setTarget(near);
                    target = near;
                    engaged = true;
                }
            }
            if (engaged) {
                chasing = 0;
                if (aims()) {
                    if (tickCount - lastAimed > 20) wait = Math.max(wait, AIM_TICKS);
                    lastAimed = tickCount;
                }
                attack(level, target);
                if (isRemoved()) return;
            }
        }
        entityData.set(AIMING, tickCount - lastAimed <= 10);
        if (!engaged) silent = 0;
        if (gun) {
            boolean wasReloading = entityData.get(RELOADING);
            boolean reloading = TaczGun.ready(this, engaged, kind == UnitKind.SHOTGUN);
            entityData.set(RELOADING, reloading);
            if (reloading && !wasReloading && level.getGameTime() - lastReloadRadio >= 200) {
                lastReloadRadio = level.getGameTime();
                com.ejemplo.rtscolony.CombatFx.send(level, com.ejemplo.rtscolony.CombatFx.Kind.RECARGA,
                        position().add(0, 1.2, 0));
            }
            if (engaged && ++silent > JAMMED) { // trabada: se reinicia el arma
                TaczGun.redraw(this);
                silent = 0;
            }
            reportDry(level, dry);
            // Reabastece al volver al edificio donde se reclutó.
            boolean armed = inside && cover != null
                    && (cover.type() == kind.building || cover.type() == com.ejemplo.rtscolony.BuildingType.ARSENAL);
            if (tickCount % 100 == 0 && (armed || blockPosition().closerThan(home, 20))) {
                TaczGun.refill(getMainHandItem(), kind.ammo);
            }
        }

        if (inside) { // no se mueve del edificio
            getNavigation().stop();
            return;
        }

        // Sin órdenes (ni marcha, ni patrulla, ni posición fija) la unidad se maniobra sola.
        // La retaguardia en reposo se atrinchera en su puesto y no maniobra (T35).
        if (!support && posture != PASSIVE && order == Order.IDLE && forcedTarget == null && huntDot == 0 && queued.isEmpty()
                && !formed && !Ordenes.mantienePuesto(rearguard, true, false) && maneuver(level, engaged)) {
            return;
        }

        // Sin munición y sin órdenes: vuelve a donde se reclutó a por más.
        if (dry && order == Order.IDLE && forcedTarget == null && queued.isEmpty()) {
            resupply();
            return;
        }

        if (huntDot != 0) {
            double reach = Math.max(3, Math.min(32, kind.range));
            Vec3 left = huntPos.subtract(position());
            if (engaged || left.horizontalDistance() <= reach - 0.5) {
                getNavigation().stop();
            } else if (getNavigation().isDone() || tickCount % 10 == 0) {
                march(left.length() > 24 ? position().add(left.normalize().scale(24)) : huntPos, 1.0);
            }
            return;
        }

        // Una orden de mover manda sobre la postura y el combate: atacan de paso, sin detenerse.
        // Para avanzar peleando está la orden de atacar (Ctrl + clic derecho).
        if (order == Order.MOVE) {
            advance();
        } else if (support) {
            tend();
        } else if (engaged) {
            getNavigation().stop();
        } else if (forcedTarget != null && target != null && !dry) {
            chase(target);
        } else if (order == Order.HOLD) {
            getNavigation().stop();
        } else if (target != null && kind.range < 5 && kind.attack != UnitKind.Attack.BUFF
                && Ordenes.puedePerseguir(rearguard, forcedTarget != null) && worthChasing(target)) {
            chase(target);
        } else if (order != Order.IDLE) {
            chasing = 0;
            advance();
        } else {
            chasing = 0;
            returnToPost();
        }
    }

    private void reportDry(ServerLevel level, boolean dry) {
        if (dry && !reportedDry && owner != null) {
            var player = level.getServer().getPlayerList().getPlayer(owner);
            if (player != null) player.displayClientMessage(Component.literal(kind.label + " sin munición"), true);
        }
        reportedDry = dry;
    }

    private void resupply() {
        if (blockPosition().closerThan(home, 6)) {
            getNavigation().stop();
        } else if (tickCount % 20 == 0) {
            Vec3 left = Vec3.atBottomCenterOf(home).subtract(position());
            Vec3 step = left.length() > 24 ? position().add(left.normalize().scale(24)) : Vec3.atBottomCenterOf(home);
            getNavigation().moveTo(step.x, step.y, step.z, 1.0);
        }
    }

    private static final double ROAM = 20; // cuánto se aleja de su puesto maniobrando

    private boolean areaDamage() {
        return switch (kind.attack) {
            case GRENADE, FLAME, TESLA, SLAM, FROST, ACID, RAIL, BOMB -> true;
            default -> false;
        };
    }

    /**
     * Las de rango retroceden sin dejar de disparar; las de área buscan el grupo más apretado.
     * Devuelve true si ya decidió hacia dónde moverse.
     */
    private boolean maneuver(ServerLevel level, boolean engaged) {
        boolean ranged = kind.range >= 7 && kind != UnitKind.SENTRY;
        if (ranged) {
            // El Mortero y el Granadero no disparan a menos de 8 bloques.
            double keep = kind == UnitKind.MORTAR || kind == UnitKind.GRENADIER ? 10
                    : Math.min(8, kind.range * 0.6);
            List<LivingEntity> close = around(level, position(), keep);
            if (!close.isEmpty()) {
                if (tickCount % 5 == 0) retreat(close);
                return true;
            }
        }
        if (!areaDamage()) {
            if (ranged && engaged) getNavigation().stop();
            return ranged && engaged;
        }
        if (tickCount % 20 == 0) {
            LivingEntity best = densest(level);
            if (best != null) {
                setTarget(best);
                chasing = 0;
            }
        }
        LivingEntity target = getTarget();
        if (target == null) return false;
        if (inReach(target)) getNavigation().stop();
        else if (target.position().distanceToSqr(post) <= (ROAM + kind.range) * (ROAM + kind.range)
                && position().distanceToSqr(post) < ROAM * ROAM) chase(target);
        else return false; // demasiado lejos del puesto
        return true;
    }

    /** El enemigo con más compañeros a su alrededor; a igualdad, el más cercano. */
    private LivingEntity densest(ServerLevel level) {
        double radius = kind == UnitKind.MORTAR ? 5 : 3.5;
        List<LivingEntity> enemies = around(level, post, ROAM).stream()
                .filter(this::canSee)
                .filter(e -> kind != UnitKind.MORTAR && kind != UnitKind.GRENADIER || distanceTo(e) >= 8)
                .toList();
        LivingEntity best = null;
        double bestScore = 0;
        for (LivingEntity e : enemies) {
            long group = enemies.stream().filter(o -> o.distanceToSqr(e) <= radius * radius).count();
            double score = group * 100 - distanceTo(e);
            if (best == null || score > bestScore) {
                best = e;
                bestScore = score;
            }
        }
        return best;
    }

    /** Se aleja del centro de la amenaza; si por ahí se sale de su zona, prueba a los lados. */
    private void retreat(List<LivingEntity> threats) {
        Vec3 center = Vec3.ZERO;
        for (LivingEntity e : threats) center = center.add(e.position());
        Vec3 away = position().subtract(center.scale(1.0 / threats.size())).multiply(1, 0, 1);
        away = away.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : away.normalize();
        for (float turn : new float[] {0, 0.9F, -0.9F, 1.8F, -1.8F}) {
            Vec3 step = position().add(away.yRot(turn).scale(6));
            if (step.distanceToSqr(post) > ROAM * ROAM) continue;
            if (getNavigation().moveTo(step.x, step.y, step.z, 1.1)) return;
        }
    }

    private boolean inReach(LivingEntity target) {
        // El perro bomba estalla al usarse: solo contra lo que toca el edificio.
        if (inside && kind.attack == UnitKind.Attack.BOMB) {
            return cover != null && fromLot(target.position()) <= kind.range;
        }
        double reach = reach() + target.getBbWidth() / 2;
        return distanceTo(target) <= reach && canSee(target)
                && (kind != UnitKind.MORTAR && kind != UnitKind.GRENADIER || distanceTo(target) >= 8); // no dispara a quemarropa
    }

    /** En reposo solo persigue cerca de su puesto; avanzando, lo que tenga cerca. */
    private boolean worthChasing(LivingEntity target) {
        boolean marching = order != Order.IDLE;
        double limit = (marching ? ACQUIRE : formed ? 5 : LEASH) * (posture == AGGRESSIVE ? 2 : 1);
        Vec3 anchor = marching ? position() : post;
        return target.position().distanceToSqr(anchor) <= limit * limit
                && (chasing > 0 || getSensing().hasLineOfSight(target));
    }

    private void chase(LivingEntity target) {
        if (chasing++ % 10 == 0) {
            Vec3 left = target.position().subtract(position());
            if (left.length() > 24) march(position().add(left.normalize().scale(24)), 1.0);
            else getNavigation().moveTo(target, 1.0);
        }
        if (chasing > GIVE_UP && forcedTarget == null) { // inalcanzable: se olvida un rato
            ignored = target.getUUID();
            ignoreTicks = GIVE_UP;
            chasing = 0;
            setTarget(null);
        }
    }

    private void returnToPost() {
        Vec3 left = post.subtract(position());
        if (left.horizontalDistanceSqr() < (formed ? 0.16 : 4)) {
            getNavigation().stop();
            if (formed && getTarget() == null) {
                setYRot(formYaw);
                yBodyRot = formYaw;
                yHeadRot = formYaw;
            }
        } else if (formed && left.horizontalDistanceSqr() < 4 && Math.abs(left.y) < 1.5) {
            // El buscador de rutas para a un bloque: el último paso va directo al puesto.
            getNavigation().stop();
            getMoveControl().setWantedPosition(post.x, post.y, post.z, 0.8);
        } else if (tickCount % 20 == 0) {
            Vec3 step = left.length() > 24 ? position().add(left.normalize().scale(24)) : post;
            getNavigation().moveTo(step.x, step.y, step.z, 1.0);
        }
    }

    /** Médico e Ingeniero van hacia el herido; si no hay, siguen con su orden. */
    private void tend() {
        Vec3 anchor = order == Order.IDLE ? post : position();
        LivingEntity patient = order == Order.HOLD ? null : wounded(SUPPORT).stream()
                .filter(e -> e.position().distanceToSqr(anchor) <= SUPPORT * SUPPORT)
                .findFirst().orElse(null);
        if (patient != null) {
            if (distanceTo(patient) <= kind.range * 0.6) getNavigation().stop();
            else if (tickCount % 10 == 0) getNavigation().moveTo(patient, 1.0);
        } else if (order == Order.HOLD) {
            getNavigation().stop();
        } else if (order == Order.IDLE) {
            returnToPost();
        } else {
            advance();
        }
    }

    /** Aliados heridos que esta unidad puede atender, el más grave primero. */
    private List<LivingEntity> wounded(double radius) {
        boolean repair = kind.attack == UnitKind.Attack.REPAIR;
        return level().getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(radius),
                        e -> e != this && isFriendly(e) && e.isAlive() && e.getHealth() < e.getMaxHealth()
                                && repair == (e instanceof SoldierEntity s && s.kind.isMachine()))
                .stream().sorted(java.util.Comparator.comparingDouble(e -> e.getHealth() / e.getMaxHealth())).toList();
    }

    /** Avanza por tramos cortos: el buscador de rutas de Minecraft no llega lejos de una vez. */
    private void advance() {
        if (destination == null) {
            order = Order.IDLE;
            return;
        }
        Vec3 left = destination.subtract(position());
        if (loose && left.horizontalDistanceSqr() < 64 && level().isLoaded(BlockPos.containing(destination))) {
            destination = grounded(destination);
            loose = false;
            left = destination.subtract(position());
        }
        if (left.horizontalDistanceSqr() < 2.25 && Math.abs(left.y) < 4) {
            reached();
            return;
        }
        if (getNavigation().isDone() || tickCount % 40 == 0) {
            Vec3 step = left.length() > 24 ? position().add(left.normalize().scale(24)) : destination;
            if (loose && level().isLoaded(BlockPos.containing(step))) step = grounded(step);
            march(step, pace);
        }
        unstick(left.horizontalDistance());
    }

    /** Si no hay ruta directa, prueba tramos cortos a los lados. */
    private void march(Vec3 step, double speed) {
        ServerLevel level = (ServerLevel) level();
        if (getNavigation().moveTo(step.x, step.y, step.z, speed)) return;
        Vec3 way = step.subtract(position()).multiply(1, 0, 1);
        if (way.lengthSqr() < 0.01) return;
        way = way.normalize().scale(10);
        for (float turn : new float[] {0, 0.8F, -0.8F, 1.6F, -1.6F}) {
            Vec3 side = position().add(way.yRot(turn));
            if (level.isLoaded(BlockPos.containing(side))) side = grounded(side);
            if (getNavigation().moveTo(side.x, side.y, side.z, speed)) return;
        }
    }

    /** Lejos de todo jugador, una unidad que lleva 15 s sin avanzar salta unos bloques hacia su destino. */
    private void unstick(double left) {
        if (destination == null) return;
        if (destination != lastDestination || left < bestLeft - 2) {
            lastDestination = destination;
            bestLeft = left;
            stuck = 0;
            return;
        }
        if (++stuck < 300 || level().getNearestPlayer(this, 64) != null) return;
        stuck = 0;
        Vec3 way = destination.subtract(position()).multiply(1, 0, 1);
        Vec3 to = way.length() <= 8 ? destination : position().add(way.normalize().scale(8));
        if (!level().isLoaded(BlockPos.containing(to))) return;
        to = grounded(to);
        if (level().noCollision(this, getBoundingBox().move(to.subtract(position())))) teleportTo(to.x, to.y, to.z);
    }

    Vec3 grounded(Vec3 p) {
        int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p.x), (int) Math.floor(p.z));
        return new Vec3(p.x, y, p.z);
    }

    private void attack(ServerLevel level, LivingEntity target) {
        Vec3 d = target.getEyePosition().add(0, -0.3, 0).subtract(getEyePosition());
        float yaw = (float) (Math.toDegrees(Math.atan2(d.z, d.x)) - 90);
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, d.horizontalDistance()));
        setYRot(yaw);
        setXRot(pitch);
        yBodyRot = yaw;
        yHeadRot = yaw;
        aimYaw = yaw;
        aimedShot = tickCount;
        if (wait > 0) return;
        if (kind.attack == UnitKind.Attack.GUN) {
            if (Army.hasGuns()) fire(level, target, pitch, yaw);
            return;
        }
        // El Berserker golpea el doble de rápido cuando está herido.
        wait = kind == UnitKind.BERSERKER && getHealth() < getMaxHealth() / 2 ? kind.cooldown / 2 : kind.cooldown;
        level.broadcastEntityEvent(this, ATTACK_EVENT); // lanza la animación en los clientes
        firma(target.position().add(0, target.getBbHeight() * 0.6, 0));
        switch (kind.attack) {
            case MELEE -> {
                hit(target, kind.damage);
                melee(level, target);
                if (inside) tracer(level, target); // lo arrojado desde arriba
                sound(SoundEvents.PLAYER_ATTACK_SWEEP, 1);
            }
            case ARROW -> {
                if (kind == UnitKind.DRONE || kind == UnitKind.SENTRY) { // no disparan flechas
                    hit(target, kind.damage);
                    noise(level);
                    return;
                }
                // Desde un edificio o a través de él, la flecha física chocaría: impacto directo.
                if (inside || !getSensing().hasLineOfSight(target)) {
                    hit(target, kind.damage);
                    tracer(level, target);
                    sound(SoundEvents.ARROW_SHOOT, 1);
                } else {
                    arrow(level, target);
                }
            }
            case GRENADE -> {
                double radius = kind == UnitKind.MORTAR ? 5 : 3.5;
                Vec3 at = target.position();
                double d2 = getEyePosition().distanceTo(at);
                // Mismos tiempos de vuelo que dibuja client/FirmaRender.
                int flight = kind == UnitKind.ROCKET ? Math.max(4, (int) (d2 / 2))
                        : kind == UnitKind.MORTAR ? Math.max(20, (int) (d2 / 1.5)) : Math.max(8, (int) (d2 / 2));
                com.ejemplo.rtscolony.Proyectiles.lanzar(flight, () -> {
                    for (LivingEntity e : around(level, at, radius)) hit(e, kind.damage);
                    blast(level, at);
                });
            }
            case FLAME -> {
                Vec3 look = d.normalize();
                for (LivingEntity e : around(level, position(), reach())) {
                    if (e.position().subtract(position()).normalize().dot(look) < 0.8) continue; // cono
                    if (hit(e, kind.damage)) e.igniteForSeconds(4);
                }
                for (int i = 1; i <= reach(); i++) {
                    particles(level, ParticleTypes.FLAME, getEyePosition().add(look.scale(i)), 4, i * 0.08);
                }
                sound(SoundEvents.FIRECHARGE_USE, 1.5F);
            }
            case TESLA -> {
                Vec3 from = getEyePosition();
                LivingEntity current = target;
                List<LivingEntity> near = new java.util.ArrayList<>(around(level, target.position(), 6));
                for (int jump = 0; jump < 5 && current != null; jump++) {
                    hit(current, kind.damage);
                    Vec3 to = current.getEyePosition();
                    com.ejemplo.rtscolony.CombatFx.send(level, com.ejemplo.rtscolony.CombatFx.Kind.ARC, from, to, 0);
                    particles(level, ParticleTypes.ELECTRIC_SPARK, to, 6, 0.3);
                    near.remove(current);
                    from = to;
                    Vec3 at = from;
                    current = near.stream()
                            .min(java.util.Comparator.comparingDouble(e -> e.distanceToSqr(at))).orElse(null);
                }
                sound(SoundEvents.LIGHTNING_BOLT_IMPACT, 1.8F);
            }
            case SLAM -> {
                for (LivingEntity e : around(level, inside ? target.position() : position(), kind.range)) {
                    if (hit(e, kind.damage)) e.knockback(1.5, getX() - e.getX(), getZ() - e.getZ());
                }
                particles(level, ParticleTypes.EXPLOSION, position(), 6, 2);
                sound(SoundEvents.ANVIL_LAND, 0.5F);
            }
            case FROST -> {
                Vec3 look = d.normalize();
                for (LivingEntity e : around(level, position(), reach())) {
                    if (e.position().subtract(position()).normalize().dot(look) < 0.8) continue;
                    if (hit(e, kind.damage)) e.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 3));
                }
                for (int i = 1; i <= reach(); i++) {
                    particles(level, ParticleTypes.SNOWFLAKE, getEyePosition().add(look.scale(i)), 4, i * 0.08);
                }
                sound(SoundEvents.PLAYER_HURT_FREEZE, 1.4F);
            }
            case ACID -> {
                for (LivingEntity e : around(level, target.position(), 3)) {
                    if (hit(e, kind.damage)) e.addEffect(new MobEffectInstance(MobEffects.WITHER, 100, 1));
                }
                particles(level, ParticleTypes.ITEM_SLIME, target.position().add(0, 0.5, 0), 40, 1.2);
                sound(SoundEvents.BREWING_STAND_BREW, 1.3F);
            }
            case RAIL -> { // atraviesa todo lo que haya en línea recta
                Vec3 from = getEyePosition();
                Vec3 end = from.add(d.normalize().scale(reach()));
                var line = new net.minecraft.world.phys.AABB(from, end).inflate(1);
                for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, line,
                        e -> isHostile(e) && e.getBoundingBox().inflate(0.3).clip(from, end).isPresent())) {
                    hit(e, kind.damage);
                }
                for (int i = 1; i <= reach(); i++) {
                    particles(level, ParticleTypes.END_ROD, from.add(d.normalize().scale(i)), 1, 0);
                }
                sound(SoundEvents.WARDEN_SONIC_BOOM, 1.8F);
            }
            case BOMB -> {
                Vec3 burst = inside ? target.position() : position();
                for (LivingEntity e : around(level, burst, 4.5)) hit(e, kind.damage);
                particles(level, ParticleTypes.EXPLOSION, burst.add(0, 0.5, 0), 8, 1.5);
                level.playSound(null, blockPosition(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 2, 1);
                lastNoise = -100;
                noise(level);
                discard();
                return;
            }
            default -> {}
        }
        noise(level);
    }

    /** Lo que distingue a cada unidad cuerpo a cuerpo. */
    private void melee(ServerLevel level, LivingEntity target) {
        if (kind == UnitKind.SPEARMAN) { // la estocada alcanza a uno detrás
            Vec3 behind = target.position().add(target.position().subtract(position()).normalize().scale(1.5));
            around(level, behind, 1).stream().filter(e -> e != target).findFirst()
                    .ifPresent(e -> hit(e, kind.damage / 2));
        } else if (kind == UnitKind.SHIELD) { // empuja y frena
            target.knockback(1.0, getX() - target.getX(), getZ() - target.getZ());
        } else if (kind == UnitKind.DOG) { // derriba: la presa queda lenta
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 30, 2));
        }
    }

    /** Las automáticas disparan sin pausa, a la cadencia del arma; las demás, según la unidad. */
    private void fire(ServerLevel level, LivingEntity target, float pitch, float yaw) {
        boolean blocked = !getSensing().hasLineOfSight(target);
        // El granadero no lanza la granada real contra la pared: explotaría junto a los suyos.
        if (blocked && kind == UnitKind.GRENADIER && TaczGun.spend(getMainHandItem())) {
            for (LivingEntity e : around(level, target.position(), 3.5)) hit(e, piercingDamage());
            blast(level, target.position());
            silent = 0;
            wait = kind.cooldown;
            level.broadcastEntityEvent(this, ATTACK_EVENT);
            noise(level);
            return;
        }
        switch (TaczGun.shoot(this, pitch, yaw)) {
            case FIRED -> {
                silent = 0;
                if (blocked && kind != UnitKind.GRENADIER) {
                    target.invulnerableTime = 0; // como las balas de TACZ, cada tiro cuenta
                    hit(target, piercingDamage());
                    tracer(level, target);
                }
                boolean auto = kind == UnitKind.RIFLE || kind == UnitKind.ASSAULT || kind == UnitKind.GUNNER;
                wait = auto ? 0 : kind.cooldown;
                level.broadcastEntityEvent(this, ATTACK_EVENT); // retroceso
                noise(level);
            }
            case OVERHEATED -> wait = 20;
            case NOT_YET -> {} // cadencia, cerrojo o recarga: se reintenta el siguiente tick
        }
    }

    /** Explosión visible (bola de fuego, onda, humo); el daño se aplica aparte. */
    private void blast(ServerLevel level, Vec3 at) {
        com.ejemplo.rtscolony.CombatFx.send(level, com.ejemplo.rtscolony.CombatFx.Kind.EXPLOSION, at.add(0, 0.5, 0));
        level.playSound(null, net.minecraft.core.BlockPos.containing(at), SoundEvents.GENERIC_EXPLODE.value(),
                getSoundSource(), 1.5F, 1.2F);
    }

    private boolean hit(LivingEntity e, float amount) {
        Colony colony = Colony.get(level().getServer().overworld());
        float damage = ResearchEffects.powderDamage(amount, kind, colony.hasResearch(Research.IMPROVED_POWDER));
        return e.hurt(damageSources().mobAttack(this), Moral.defensa(damage, colony.morale()));
    }

    private List<LivingEntity> around(ServerLevel level, Vec3 center, double radius) {
        var box = new net.minecraft.world.phys.AABB(center, center).inflate(radius);
        return level.getEntitiesOfClass(LivingEntity.class, box,
                e -> isHostile(e) && e.position().distanceTo(center) <= radius + e.getBbWidth() / 2);
    }

    private void arrow(ServerLevel level, LivingEntity target) {
        Arrow arrow = new Arrow(level, this, new ItemStack(Items.ARROW), null);
        double speed = 2.5;
        arrow.setBaseDamage(Moral.defensa(kind.damage, Colony.get(level.getServer().overworld()).morale()) / speed);
        arrow.pickup = AbstractArrow.Pickup.DISALLOWED;
        Vec3 d = target.getEyePosition().add(0, -0.3, 0).subtract(arrow.position());
        arrow.shoot(d.x, d.y + d.horizontalDistance() * 0.08, d.z, (float) speed, 1);
        level.addFreshEntity(arrow);
        sound(SoundEvents.ARROW_SHOOT, 1);
    }

    private void heal(ServerLevel level) {
        if (wait > 0) return;
        boolean repair = kind.attack == UnitKind.Attack.REPAIR;
        var hurt = wounded(kind.range);
        if (hurt.isEmpty()) {
            wait = 5; // sin heridos no hace falta buscar en cada tick
            return;
        }
        hurt.stream().findFirst().ifPresent(e -> {
            e.heal(kind.damage);
            particles(level, repair ? ParticleTypes.CRIT : ParticleTypes.HEART,
                    e.getEyePosition().add(0, 0.5, 0), repair ? 10 : 2, 0.2);
            wait = kind.cooldown;
            level.broadcastEntityEvent(this, ATTACK_EVENT);
        });
    }

    /** El Tambor anima a las tropas cercanas cuando hay combate. */
    private void cheer(ServerLevel level) {
        if (wait > 0 || getTarget() == null) return;
        for (SoldierEntity ally : level.getEntitiesOfClass(SoldierEntity.class,
                getBoundingBox().inflate(kind.range))) {
            ally.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 120, 0));
            ally.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, 120, 0));
        }
        sound(SoundEvents.NOTE_BLOCK_BASEDRUM.value(), 0.8F);
        wait = kind.cooldown;
        level.broadcastEntityEvent(this, ATTACK_EVENT);
        noise(level);
    }

    /** Como en They Are Billions: el ruido atrae a los enemigos que no tienen objetivo. */
    private void noise(ServerLevel level) {
        // Atrincherada no se vuelve blanco: así la horda sigue atacando el edificio.
        if (tickCount - lastNoise < 40) return;
        lastNoise = tickCount;
        com.ejemplo.rtscolony.FronteraNoise.make(level, blockPosition(), kind.noise); // también desde dentro
        if (inside) return;
        for (Monster m : level.getEntitiesOfClass(Monster.class, getBoundingBox().inflate(kind.noise),
                m -> m.getTarget() == null)) {
            com.ejemplo.rtscolony.FronteraHorde.wake(m); // si dormía, el ruido lo despierta
            m.setTarget(this);
        }
    }

    private void sound(SoundEvent sound, float pitch) {
        level().playSound(null, blockPosition(), sound, getSoundSource(), 1, pitch);
    }

    private static void particles(ServerLevel level, ParticleOptions type, Vec3 at, int count, double spread) {
        level.sendParticles(type, at.x, at.y, at.z, count, spread, spread, spread, 0);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) tag.putUUID("Owner", owner);
        tag.putString("Unit", kind.name());
        tag.putLong("Home", home.asLong());
        tag.putString("Order", order.name());
        if (destination != null) {
            tag.putDouble("DestX", destination.x);
            tag.putDouble("DestY", destination.y);
            tag.putDouble("DestZ", destination.z);
        }
        putVec(tag, "Post", post);
        if (patrolRoute != null) {
            putVec(tag, "Patrol", toVec(patrolRoute.origen())); // compatibilidad con versiones anteriores
            ListTag list = new ListTag();
            for (RutaPatrulla.Punto p : patrolRoute.puntos()) {
                CompoundTag pt = new CompoundTag();
                pt.putDouble("x", p.x());
                pt.putDouble("y", p.y());
                pt.putDouble("z", p.z());
                list.add(pt);
            }
            tag.put("PatrolRoute", list);
            tag.putInt("PatrolIndex", patrolRoute.indice());
            tag.putInt("PatrolDir", patrolRoute.sentido());
        }
        if (forcedTarget != null) tag.putUUID("Forced", forcedTarget);
        if (shelter != null) tag.putLong("Shelter", shelter.asLong());
        tag.putBoolean("Inside", inside);
        tag.putInt("Posture", posture);
        tag.putBoolean("Rearguard", rearguard);
        tag.putFloat("FormYaw", formYaw);
        tag.putBoolean("Formed", formed);
        tag.putBoolean("Loose", loose);
        putVec(tag, "Entry", entry);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("Owner")) owner = tag.getUUID("Owner");
        if (tag.contains("Unit")) {
            kind = UnitKind.valueOf(tag.getString("Unit"));
            entityData.set(KIND, kind.ordinal());
        }
        home = BlockPos.of(tag.getLong("Home"));
        if (tag.contains("Order")) order = Order.valueOf(tag.getString("Order"));
        if (tag.contains("DestX")) {
            destination = new Vec3(tag.getDouble("DestX"), tag.getDouble("DestY"), tag.getDouble("DestZ"));
        }
        post = getVec(tag, "Post");
        Vec3 oldPatrol = getVec(tag, "Patrol");
        ListTag routeTag = tag.getList("PatrolRoute", Tag.TAG_COMPOUND);
        if (!routeTag.isEmpty()) {
            java.util.List<RutaPatrulla.Punto> pts = new java.util.ArrayList<>();
            for (int i = 0; i < routeTag.size(); i++) {
                CompoundTag pt = routeTag.getCompound(i);
                pts.add(new RutaPatrulla.Punto(pt.getDouble("x"), pt.getDouble("y"), pt.getDouble("z")));
            }
            patrolRoute = RutaPatrulla.desdeGuardado(pts, tag.getInt("PatrolIndex"), tag.getInt("PatrolDir"));
            if (patrolRoute != null && order == Order.PATROL) destination = toVec(patrolRoute.actual());
        } else if (oldPatrol != null && destination != null && order == Order.PATROL) {
            patrolRoute = RutaPatrulla.crear(puntoDe(oldPatrol), java.util.List.of(puntoDe(destination)));
        }
        if (tag.hasUUID("Forced")) forcedTarget = tag.getUUID("Forced");
        if (tag.contains("Shelter")) shelter = BlockPos.of(tag.getLong("Shelter"));
        inside = tag.getBoolean("Inside");
        if (tag.contains("Posture")) posture = tag.getInt("Posture");
        rearguard = tag.getBoolean("Rearguard");
        formYaw = tag.contains("FormYaw") ? tag.getFloat("FormYaw") : Float.NaN;
        formed = tag.getBoolean("Formed");
        loose = tag.getBoolean("Loose");
        entry = getVec(tag, "Entry");
        // En partidas anteriores HOLD significaba "en reposo".
        if (post == null && order == Order.HOLD) order = Order.IDLE;
    }

    private static void putVec(CompoundTag tag, String key, Vec3 v) {
        if (v == null) return;
        tag.putDouble(key + "X", v.x);
        tag.putDouble(key + "Y", v.y);
        tag.putDouble(key + "Z", v.z);
    }

    private static Vec3 getVec(CompoundTag tag, String key) {
        return tag.contains(key + "X")
                ? new Vec3(tag.getDouble(key + "X"), tag.getDouble(key + "Y"), tag.getDouble(key + "Z")) : null;
    }
}
