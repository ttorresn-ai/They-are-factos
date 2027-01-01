package com.ejemplo.rtscolony;

import java.util.EnumSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** Población de la colonia. Si está libre y cerca de una obra acude a trabajar; si no, se queda quieto. */
public class CivilEntity extends PathfinderMob {
    public CivilEntity(EntityType<? extends CivilEntity> type, Level level) {
        super(type, level);
        setPersistenceRequired();
    }

    /** Semilla de su {@link CivilProfile}; 0 = todavía sin asignar. */
    private static final EntityDataAccessor<Integer> SEED =
            SynchedEntityData.defineId(CivilEntity.class, EntityDataSerializers.INT);

    /** Gesto en curso: número de orden (bits altos), duración en ticks y gesto + 1; 0 = ninguno. */
    private static final EntityDataAccessor<Integer> GESTURE =
            SynchedEntityData.defineId(CivilEntity.class, EntityDataSerializers.INT);

    /** 0: civil; 1: alcalde; 2: comandante. */
    private static final EntityDataAccessor<Integer> RANK =
            SynchedEntityData.defineId(CivilEntity.class, EntityDataSerializers.INT);
    public static final int MAYOR = 1, COMMANDER = 2;

    public static AttributeSupplier.Builder createAttributes() {
        return PathfinderMob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 64.0);
    }

    private BlockPos workFrom; // null: sin obra
    private int workSide;

    private BlockPos refuge; // no null: sobreviviente camino al Ayuntamiento

    private CivilProfile profile; // calculado a partir de la semilla
    private int profileSeed, profileRank;
    private BlockPos post; // puesto de un cargo
    private int gestureTicks, gestureCount; // servidor
    private int gestureStart;               // cliente
    private Player listener; // con quién está conversando
    private int listenTicks;
    private String ultimaFrase; // evita repetir la frase anterior al saludar
    private int charlaEspera;   // enfriamiento del saludo por clic derecho

    private static final int INCUBATION = 2400; // 2 minutos
    private int incubation; // ticks que faltan para transformarse; 0 = sano

    boolean sick() {
        return incubation > 0;
    }

    @Override
    public boolean hurt(net.minecraft.world.damagesource.DamageSource source, float amount) {
        boolean hit = super.hurt(source, amount);
        var by = source.getEntity();
        if (hit && !level().isClientSide && isAlive() && incubation == 0 && rank() == 0 && by != null
                && (by instanceof net.minecraft.world.entity.monster.Zombie
                || by.getType().is(StructureAnchorEntity.HORDE)) && random.nextFloat() < 0.6F) {
            incubation = INCUBATION;
            stopWork();
            setCustomName(Component.literal("§2Herido"));
            setCustomNameVisible(true);
        }
        return hit;
    }

    @Override
    public void die(net.minecraft.world.damagesource.DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server && rank() == 0) {
            Colony colony = Colony.get(server.getServer().overworld());
            if (colony.removeCivil(getUUID())) colony.lost();
        }
    }

    /** Hospital: cura. Refugio: aísla y detiene el reloj. Comisaría cerca: contiene el brote. */
    private void incubate(ServerLevel server) {
        Colony colony = Colony.get(server.getServer().overworld());
        BlockPos here = blockPosition();
        if (colony.hospitalRecoveryLevel(here, 18) > 0) {
            incubation = 0;
            applyName(null);
            return;
        }
        BlockPos goal = colony.nearest(BuildingType.HOSPITAL, here, 96);
        boolean isolated = colony.nearest(BuildingType.SHELTER, here, 9) != null;
        if (goal == null) goal = colony.nearest(BuildingType.SHELTER, here, 96);
        if (goal != null) getNavigation().moveTo(goal.getX() + 0.5, goal.getY(), goal.getZ() + 0.5, 0.8);
        if (isolated && goal != null && colony.nearest(BuildingType.HOSPITAL, here, 96) == null) return;
        // Un Hospital con obreros y luz acelera la recuperación de los heridos dentro de su radio (T37).
        int hospital = colony.hospitalRecoveryLevel(here, Civicos.HOSPITAL_CIVIL_RADIUS);
        incubation -= Civicos.civilCureTicksPerSecond(20, hospital, hospital > 0, true);
        if (incubation > 0) return;
        incubation = 0;
        if (colony.removeCivil(getUUID())) colony.lost();
        if (isolated || colony.nearest(BuildingType.POLICE, here, 32) != null) {
            colony.log("Caso de infección contenido");
        } else {
            colony.outbreak(server, here);
        }
        discard();
    }

    void flee(BlockPos door) {
        refuge = door;
    }

    boolean fleeing() {
        return refuge != null;
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SEED, 0);
        builder.define(GESTURE, 0);
        builder.define(RANK, 0);
    }

    public CivilProfile profile() {
        int seed = entityData.get(SEED);
        int rank = rank();
        if (profile == null || seed != profileSeed || rank != profileRank) {
            profileSeed = seed;
            profileRank = rank;
            profile = CivilProfile.of(seed, rank == MAYOR ? CivilProfile.Trade.MAYOR
                    : rank == COMMANDER ? CivilProfile.Trade.COMMANDER : null);
        }
        return profile;
    }

    public int rank() {
        return entityData.get(RANK);
    }

    /** Convierte a este civil en alcalde o comandante, fijo en su puesto. */
    void appoint(int rank, BlockPos at) {
        entityData.set(RANK, rank);
        entityData.set(SEED, random.nextInt() | 1);
        post = at;
        setInvulnerable(true);
        applyName(null);
    }

    /** Pone su nombre propio; con un cargo (rol manual) lo añade entre paréntesis. */
    public void applyName(String role) {
        CivilProfile p = profile();
        setCustomName(Component.literal(role == null ? p.title() : p.name() + " (" + role + ")"));
        setCustomNameVisible(role != null || rank() > 0);
    }

    /** Hace un gesto durante los ticks dados (solo servidor). */
    public void gesture(Gesture gesture, int ticks) {
        gestureTicks = Math.max(1, Math.min(4095, ticks));
        // El número de orden hace que repetir el mismo gesto vuelva a sincronizarse.
        gestureCount = gestureCount % 30000 + 1;
        entityData.set(GESTURE, gestureCount << 16 | gestureTicks << 4 | gesture.ordinal() + 1);
    }

    @Override
    public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (GESTURE.equals(key)) gestureStart = tickCount;
    }

    /** Pose del gesto en este instante, o null si no hay (para el dibujado). */
    public Gesture.Pose gesturePose(float age) {
        int data = entityData.get(GESTURE);
        int id = (data & 15) - 1, duration = data >> 4 & 4095;
        float t = age - gestureStart;
        if (id < 0 || id >= Gesture.values().length || t < 0 || t >= duration) return null;
        return Gesture.values()[id].pose(t, duration);
    }

    /** Deja lo que hace y mira a quien le habla. */
    public void listen(Player player, int ticks) {
        listener = player;
        listenTicks = ticks;
    }

    /** Frase de sabor en español, distinta de la que dijo la última vez. */
    public String frase() {
        CivilCharla.Frase elegida = CivilCharla.elegir(random.nextInt(), ultimaFrase);
        ultimaFrase = elegida.texto();
        return ultimaFrase;
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!level().isClientSide && hand == InteractionHand.MAIN_HAND && charlaEspera <= 0) {
            player.displayClientMessage(Component.literal("§e" + profile().name() + ": §f" + frase()), false);
            charlaEspera = 80;
            return InteractionResult.SUCCESS;
        }
        return super.mobInteract(player, hand);
    }

    private boolean listening() {
        return listenTicks > 0 && listener != null && listener.isAlive();
    }

    @Override
    public void addAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (refuge != null) tag.putLong("refuge", refuge.asLong());
        tag.putInt("incubation", incubation);
        tag.putInt("profile", entityData.get(SEED));
        tag.putInt("rank", rank());
        if (post != null) tag.putLong("post", post.asLong());
    }

    @Override
    public void readAdditionalSaveData(net.minecraft.nbt.CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("refuge")) refuge = BlockPos.of(tag.getLong("refuge"));
        incubation = tag.getInt("incubation");
        entityData.set(SEED, tag.getInt("profile"));
        entityData.set(RANK, tag.getInt("rank"));
        if (tag.contains("post")) post = BlockPos.of(tag.getLong("post"));
    }

    void work(BlockPos from, int side) {
        workFrom = from;
        workSide = side;
        var range = getAttribute(Attributes.FOLLOW_RANGE); // civiles creados antes tenían 16
        if (range != null) range.setBaseValue(64.0);
    }

    void stopWork() {
        workFrom = null;
        // También quita la herramienta si el mundo se guardó a mitad de una obra.
        if (!getMainHandItem().isEmpty()) setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
    }

    BlockPos workCenter() {
        return workFrom == null ? null : workFrom.offset(workSide / 2, 0, workSide / 2);
    }

    @Override
    public void aiStep() {
        updateSwingTime(); // sin esto el brazo no se anima
        super.aiStep();
        if (listenTicks > 0) listenTicks--;
        if (charlaEspera > 0) charlaEspera--;
        if (!level().isClientSide && gestureTicks > 0 && --gestureTicks == 0) entityData.set(GESTURE, 0);
        // Los recién llegados y los de mundos antiguos reciben nombre y personalidad.
        if (!level().isClientSide && entityData.get(SEED) == 0) {
            int seed = random.nextInt();
            entityData.set(SEED, seed == 0 ? 1 : seed);
            if (!hasCustomName()) applyName(null); // conserva el nombre de un rol ya puesto
        }
        if (rank() > 0 && tickCount % 40 == 0 && level() instanceof ServerLevel world) {
            // Si ya no ocupa el cargo (edificio demolido o relevo), se va; si lo empujaron, vuelve.
            if (!Colony.get(world.getServer().overworld()).holdsOffice(rank(), getUUID())) {
                discard();
                return;
            }
            if (post != null && distanceToSqr(post.getX() + 0.5, post.getY(), post.getZ() + 0.5) > 6) {
                teleportTo(post.getX() + 0.5, post.getY(), post.getZ() + 0.5);
            }
        }
        // Los zombis que pasan al lado van a por los civiles.
        if (tickCount % 40 == 0 && rank() == 0 && !level().isClientSide) {
            for (var zombie : level().getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class,
                    getBoundingBox().inflate(8), z -> z.getTarget() == null
                            || z.getTarget() instanceof StructureAnchorEntity)) {
                zombie.setTarget(this);
            }
        }
        if (incubation > 0 && tickCount % 20 == 0 && level() instanceof ServerLevel world) {
            incubate(world);
            return;
        }
        if (refuge == null || tickCount % 20 != 0 || !(level() instanceof ServerLevel server)) return;
        // Los zombis cercanos sin objetivo van a por el sobreviviente.
        for (var zombie : server.getEntitiesOfClass(net.minecraft.world.entity.monster.Zombie.class,
                getBoundingBox().inflate(16), z -> z.getTarget() == null)) {
            zombie.setTarget(this);
        }
        double dx = refuge.getX() + 0.5 - getX(), dz = refuge.getZ() + 0.5 - getZ();
        double far = Math.sqrt(dx * dx + dz * dz);
        if (far < 12) { // llegó: se suma a la población
            Ruins.get(server.getServer().overworld()).arrived();
            Colony.get(server.getServer().overworld()).welcome();
            discard();
        } else if (far < 32) {
            getNavigation().moveTo(refuge.getX() + 0.5, refuge.getY(), refuge.getZ() + 0.5, 1.0);
        } else { // por tramos: la ruta completa es demasiado larga para calcularla
            int x = (int) Math.floor(getX() + dx / far * 24), z = (int) Math.floor(getZ() + dz / far * 24);
            if (!server.isLoaded(new BlockPos(x, getBlockY(), z))) return;
            getNavigation().moveTo(x + 0.5, getY(), z + 0.5, 1.0);
        }
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TalkGoal());
        goalSelector.addGoal(2, new WorkGoal());
        // Sin paseo al azar: un civil sin obra se queda donde está.
        goalSelector.addGoal(3, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    private class TalkGoal extends Goal {
        TalkGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return refuge == null && listening();
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            getNavigation().stop();
        }

        @Override
        public void tick() {
            if (listener != null) getLookControl().setLookAt(listener, 30.0F, 30.0F);
        }
    }

    /** Camina al borde de la obra, mira hacia dentro y golpea con la herramienta. */
    private class WorkGoal extends Goal {
        private BlockPos spot, site;
        private int ticks;

        WorkGoal() {
            setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK));
        }

        @Override
        public boolean canUse() {
            return workFrom != null;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return true;
        }

        @Override
        public void start() {
            ticks = 0;
            spot = null;
            ItemStack tool = new ItemStack(switch (random.nextInt(3)) {
                case 0 -> Items.IRON_SHOVEL;
                case 1 -> Items.IRON_PICKAXE;
                default -> Items.IRON_AXE;
            });
            setItemSlot(EquipmentSlot.MAINHAND, tool);
            setDropChance(EquipmentSlot.MAINHAND, 0.0F);
        }

        @Override
        public void stop() {
            setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY);
            getNavigation().stop();
        }

        /** Un punto en el perímetro, justo fuera del lote. */
        private BlockPos edge() {
            int along = random.nextInt(workSide);
            BlockPos p = switch (random.nextInt(4)) {
                case 0 -> workFrom.offset(along, 1, -1);
                case 1 -> workFrom.offset(along, 1, workSide);
                case 2 -> workFrom.offset(-1, 1, along);
                default -> workFrom.offset(workSide, 1, along);
            };
            return p;
        }

        @Override
        public void tick() {
            if (workFrom == null) return;
            if (ticks++ % 200 == 0 || !workFrom.equals(site)) { // cambia de sitio o de obra
                site = workFrom;
                spot = edge();
            }
            BlockPos center = workCenter();
            if (distanceToSqr(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5) > 5) {
                if (ticks % 30 == 1) getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.0);
                return;
            }
            getNavigation().stop();
            getLookControl().setLookAt(center.getX(), spot.getY(), center.getZ());
            if (ticks % 12 == 0) {
                swing(InteractionHand.MAIN_HAND);
                if (level() instanceof ServerLevel server) {
                    // El bloque de delante, hacia la obra: solo polvo y sonido.
                    BlockPos ground = new BlockPos(
                            Math.max(workFrom.getX(), Math.min(workFrom.getX() + workSide - 1, spot.getX())),
                            workFrom.getY(),
                            Math.max(workFrom.getZ(), Math.min(workFrom.getZ() + workSide - 1, spot.getZ())));
                    BlockState state = server.getBlockState(ground);
                    if (state.isAir()) return;
                    server.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            ground.getX() + 0.5, ground.getY() + 1.1, ground.getZ() + 0.5, 6, 0.2, 0.1, 0.2, 0.05);
                    server.playSound(null, ground, state.getSoundType().getHitSound(), SoundSource.NEUTRAL, 0.4F, 1.0F);
                }
            }
        }
    }

    /** Cubre muerte, /kill y descarte; descargar el chunk no cuenta. */
    @Override
    public void remove(RemovalReason reason) {
        if (reason.shouldDestroy() && level() instanceof ServerLevel server) {
            Colony.get(server.getServer().overworld()).removeCivil(getUUID());
        }
        super.remove(reason);
    }
}
