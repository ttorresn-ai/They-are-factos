package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.army.SoldierEntity;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Parte de mundo del evento de suministros (T30): cada X días de juego cae una caja cerca del
 * Ayuntamiento (40-80 bloques), custodiada por infectados. Se recoge acercando una tropa, un civil
 * o el jugador, o eliminando a todos sus guardianes; si pasan 2 días sin recogerla, se pierde.
 * La programación, recompensa y caducidad puras están en {@link Suministros}. Se comprueba una vez
 * por segundo y solo hace trabajo de entidades mientras hay una caja activa.
 */
public final class SuministrosMundo extends SavedData {
    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue DIAS;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DIAS = builder.comment("Días de juego entre eventos de suministros (1-30). Por defecto, cada 3 días.")
                .defineInRange("diasEntreSuministros", Suministros.DIAS_POR_DEFECTO,
                        Suministros.MIN_DIAS, Suministros.MAX_DIAS);
        SPEC = builder.build();
    }

    private static final String TAG_KEY = "rtscolony_suministro";
    private static final String TAG = "rtscolony_suministros";

    private final Suministros.Control control = new Suministros.Control();
    private boolean prepared;   // ya se intentó colocar caja y guardianes en zona cargada
    private int spawned;        // guardianes que llegaron a aparecer
    private int markerY = Integer.MIN_VALUE; // altura de la caja colocada, o MIN_VALUE si no hay

    public static SuministrosMundo get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(SuministrosMundo::new, SuministrosMundo::load), TAG);
    }

    public static int intervalDays() {
        return DIAS.get();
    }

    private static SuministrosMundo load(CompoundTag tag, HolderLookup.Provider registries) {
        SuministrosMundo s = new SuministrosMundo();
        List<String> lines = new ArrayList<>();
        tag.getList("state", Tag.TAG_STRING).forEach(t -> lines.add(t.getAsString()));
        s.control.load(lines);
        s.prepared = tag.getBoolean("prepared");
        s.spawned = tag.getInt("spawned");
        s.markerY = tag.contains("markerY") ? tag.getInt("markerY") : Integer.MIN_VALUE;
        return s;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        ListTag state = new ListTag();
        control.save().forEach(line -> state.add(net.minecraft.nbt.StringTag.valueOf(line)));
        tag.put("state", state);
        tag.putBoolean("prepared", prepared);
        tag.putInt("spawned", spawned);
        if (markerY != Integer.MIN_VALUE) tag.putInt("markerY", markerY);
        return tag;
    }

    /** Evento activo para el radar y los comandos; null si no hay caja caída. */
    public Suministros.Activo active() {
        return control.activo();
    }

    public long nextDay() {
        return control.nextDay();
    }

    public int droppedCount() {
        return control.caidos();
    }

    public int collectedCount() {
        return control.recogidos();
    }

    public int lostCount() {
        return control.perdidos();
    }

    public void tick(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) return; // una comprobación por segundo
        long today = level.getDayTime() / 24000L;
        Colony colony = Colony.get(level);
        BlockPos hall = colony.townHallDoor();
        if (hall == null) return;

        int interval = Suministros.intervalo(intervalDays());
        control.ensureScheduled(today, interval);

        if (control.activo() == null && control.due(today)) {
            long seed = level.getRandom().nextLong();
            Suministros.Activo a = control.start(today, interval, hall.getX(), hall.getZ(), seed);
            prepared = false;
            spawned = 0;
            markerY = Integer.MIN_VALUE;
            announce(level, colony, hall, a);
            setDirty();
            return;
        }

        Suministros.Activo a = control.activo();
        if (a == null) return;

        if (control.expire(today, interval)) {
            say(level, Suministros.textoPerdida(), ChatFormatting.GRAY);
            colony.log(level, "Se perdió un envío de suministros en X " + a.x() + ", Z " + a.z());
            cleanup(level, a);
            setDirty();
            return;
        }

        BlockPos chunkPos = new BlockPos(a.x(), 0, a.z());
        if (!level.isLoaded(chunkPos)) return; // sin chunk cargado no hay nada que colocar ni comprobar
        if (!prepared) prepare(level, a);
        if (!level.areEntitiesLoaded(ChunkPos.asLong(a.x() >> 4, a.z() >> 4))) return;

        if (prepared && spawned > 0 && liveGuardians(level, a) == 0) {
            collect(level, colony, a, today, interval, true);
            return;
        }
        if (friendlyNear(level, a)) {
            collect(level, colony, a, today, interval, false);
        }
    }

    private void prepare(ServerLevel level, Suministros.Activo a) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, a.x(), a.z());
        BlockPos pos = new BlockPos(a.x(), y, a.z());
        if (level.getBlockState(pos).canBeReplaced()) {
            level.setBlock(pos, Blocks.BARREL.defaultBlockState(), Block.UPDATE_ALL);
            markerY = y;
        }
        spawned = spawnGuardians(level, a);
        prepared = true;
        setDirty();
    }

    private int spawnGuardians(ServerLevel level, Suministros.Activo a) {
        int target = Math.max(1, a.guardianes());
        int made = 0;
        boolean previous = FronteraHorde.allowSpawn;
        FronteraHorde.allowSpawn = true; // la caja cae dentro de la zona segura del Ayuntamiento
        try {
            for (int i = 0; i < target; i++) {
                double angle = Math.PI * 2 * i / target;
                int radius = 2 + (i % 2);
                int gx = a.x() + (int) Math.round(Math.cos(angle) * radius);
                int gz = a.z() + (int) Math.round(Math.sin(angle) * radius);
                int gy = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, gx, gz);
                Zombie zombie = EntityType.ZOMBIE.spawn(level, new BlockPos(gx, gy, gz), MobSpawnType.EVENT);
                if (zombie == null) continue;
                zombie.setBaby(false);
                zombie.setPersistenceRequired();
                zombie.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RtsColony.SUN_GUARD.get()));
                zombie.setDropChance(EquipmentSlot.HEAD, 0);
                zombie.setCustomName(Component.literal("Guardián de suministros"));
                zombie.getPersistentData().putInt(TAG_KEY, a.id());
                made++;
            }
        } finally {
            FronteraHorde.allowSpawn = previous;
        }
        return made;
    }

    private static int liveGuardians(ServerLevel level, Suministros.Activo a) {
        AABB area = new AABB(a.x() - 48, level.getMinBuildHeight(), a.z() - 48,
                a.x() + 49, level.getMaxBuildHeight(), a.z() + 49);
        return (int) level.getEntitiesOfClass(Zombie.class, area,
                z -> z.isAlive() && z.getPersistentData().getInt(TAG_KEY) == a.id()).size();
    }

    private static boolean friendlyNear(ServerLevel level, Suministros.Activo a) {
        double y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, a.x(), a.z());
        double r = Suministros.RECOJO_RADIO;
        AABB area = new AABB(a.x() - r, y - 12, a.z() - r, a.x() + r + 1, y + 16, a.z() + r + 1);
        if (!level.getEntitiesOfClass(SoldierEntity.class, area,
                s -> s.isAlive() && near(s.getX(), s.getZ(), a)).isEmpty()) return true;
        if (!level.getEntitiesOfClass(CivilEntity.class, area,
                c -> c.isAlive() && near(c.getX(), c.getZ(), a)).isEmpty()) return true;
        for (ServerPlayer p : level.players()) {
            if (!p.isSpectator() && near(p.getX(), p.getZ(), a)) return true;
        }
        return false;
    }

    private static boolean near(double x, double z, Suministros.Activo a) {
        double dx = x - a.x(), dz = z - a.z();
        return dx * dx + dz * dz <= (double) Suministros.RECOJO_RADIO * Suministros.RECOJO_RADIO;
    }

    private void collect(ServerLevel level, Colony colony, Suministros.Activo a, long today,
                         int interval, boolean byGuardians) {
        int[] reward = control.collect(today, interval);
        if (reward == null) return;
        String extra = colony.addLoot(reward);
        String base = byGuardians
                ? "Guardianes de la caja eliminados. Suministros asegurados: " + Suministros.recompensaTexto(reward)
                : "Suministros recogidos: " + Suministros.recompensaTexto(reward);
        String text = base + extra;
        say(level, text, ChatFormatting.GREEN);
        colony.log(level, byGuardians ? "Suministros asegurados tras eliminar a sus guardianes"
                : "Suministros recogidos en X " + a.x() + ", Z " + a.z());
        cleanup(level, a);
        setDirty();
    }

    private void cleanup(ServerLevel level, Suministros.Activo a) {
        if (markerY != Integer.MIN_VALUE) {
            BlockPos marker = new BlockPos(a.x(), markerY, a.z());
            if (level.getBlockState(marker).is(Blocks.BARREL)) {
                level.setBlock(marker, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        markerY = Integer.MIN_VALUE;
        prepared = false;
        spawned = 0;
        if (!level.areEntitiesLoaded(ChunkPos.asLong(a.x() >> 4, a.z() >> 4))) return;
        AABB area = new AABB(a.x() - 48, level.getMinBuildHeight(), a.z() - 48,
                a.x() + 49, level.getMaxBuildHeight(), a.z() + 49);
        for (Zombie z : level.getEntitiesOfClass(Zombie.class, area,
                z -> z.getPersistentData().getInt(TAG_KEY) == a.id())) {
            z.discard();
        }
    }

    private static void announce(ServerLevel level, Colony colony, BlockPos hall, Suministros.Activo a) {
        String text = Suministros.aviso(hall.getX(), hall.getZ(), a);
        say(level, text, ChatFormatting.GOLD);
        colony.log(level, "Suministros caídos en X " + a.x() + ", Z " + a.z() + " (custodiados)");
        for (ServerPlayer p : level.players()) {
            p.playNotifySound(SoundEvents.NOTE_BLOCK_BELL.value(), SoundSource.MASTER, 1.0F, 1.0F);
        }
    }

    private static void say(ServerLevel level, String text, ChatFormatting color) {
        Component message = Component.literal(text).withStyle(color);
        for (ServerPlayer p : level.players()) p.displayClientMessage(message, false);
    }
}
