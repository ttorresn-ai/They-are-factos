package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.army.SoldierEntity;
import com.ejemplo.rtscolony.worldgen.FronteraDensity;
import com.ejemplo.rtscolony.worldgen.FronteraField;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.ModConfigSpec;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Solo en mundos Frontera: sin monstruos naturales; en su lugar cada chunk nuevo nace ya poblado con zombis
 * persistentes, como en They Are Billions. Los chunks ya visitados no se vuelven a llenar.
 */
public final class FronteraHorde {
    private FronteraHorde() {}

    public static final ModConfigSpec SPEC;
    private static final ModConfigSpec.IntValue NOISE_LIMIT, MAX_MARCHERS, NOISE_RADIUS;
    private static final ModConfigSpec.DoubleValue DENSITY;
    private static final ModConfigSpec.IntValue MAX_LOADED, FULL_AI;
    private static final ModConfigSpec.DoubleValue MORE;

    private static final ModConfigSpec.BooleanValue INDUSTRY, STARTER_PACK;

    static {
        ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        DENSITY = builder.comment("Multiplicador de zombis por chunk. 0 = ninguno.")
                .defineInRange("densidadZombis", 1.0, 0.0, 5.0);
        MAX_LOADED = builder.comment("Con tantos zombis del mapa cargados, los chunks nuevos esperan su turno.")
                .defineInRange("maxCargados", 600, 50, 5000);
        FULL_AI = builder.comment("Cuántos zombis cargados buscan objetivos (los más cercanos a ti o a lo tuyo).")
                .defineInRange("iaCompleta", 200, 20, 5000);
        MORE = builder.comment("Cuántas veces más zombis hay como puntos en el mapa.")
                .defineInRange("multiplicadorPuntos", 3.0, 0.0, 10.0);
        NOISE_LIMIT = builder.comment("Ruido acumulado en una zona que llama a una horda. Menos = más sensible; 0 = nunca.")
                .defineInRange("ruidoUmbral", 1500, 0, 100000);
        MAX_MARCHERS = builder.comment("Máximo de zombis marchando por ruido a la vez.")
                .defineInRange("hordaRuidoMax", 200, 0, 2000);
        NOISE_RADIUS = builder.comment("A cuántos bloques del ruido lo oyen los zombis.")
                .defineInRange("ruidoRadio", 160, 32, 400);
        INDUSTRY = builder.comment("Con Create instalado, la ciudad pide productos de fábrica para lo avanzado.")
                .define("industria", true);
        STARTER_PACK = builder.comment("Entregar una vez a cada jugador armas, comida, armadura y piezas de Create.")
                .define("packInicial", true);
        SPEC = builder.build();
    }

    private static final String TAG = "rtscolony_frontera";
    private static final ResourceKey<NoiseGeneratorSettings> SETTINGS = ResourceKey.create(
            Registries.NOISE_SETTINGS, ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "frontera"));
    private static final ResourceKey<NormalNoise.NoiseParameters> SEED_NOISE = ResourceKey.create(
            Registries.NOISE, ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "frontera_semilla"));

    private static int alive;
    /** Con la IA apagada salvo que haya un jugador, unidad o edificio a estos chunks o menos. */
    private static final int WAKE_CHUNKS = 2;
    /** Un zombi herido o atraído por el ruido sigue despierto este tiempo aunque no tenga a nadie cerca. */
    private static final int ALERT_TICKS = 600;
    private static final String AWAKE_UNTIL = "rtscolony_despierto";
    /** Chunks con actividad, recalculados cada segundo. */
    private static Set<Long> active = Set.of();

    /** Despierta a un zombi dormido (le dispararon u oyó un disparo). Otros mobs no se tocan. */
    public static void wake(Mob mob) {
        if (!mob.getPersistentData().getBoolean(TAG)) return;
        mob.getPersistentData().putLong(AWAKE_UNTIL, mob.level().getGameTime() + ALERT_TICKS);
        mob.setNoAi(false);
    }

    private static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Mob mob && !mob.level().isClientSide) wake(mob);
    }

    private static void sleepAndWake(ServerLevel level) {
        Set<Long> near = new HashSet<>();
        List<Mob> horde = new ArrayList<>();
        List<Vec3> anchors = new ArrayList<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof SoldierEntity || e instanceof CivilEntity || e instanceof StructureAnchorEntity
                    || e instanceof Player player && !player.isSpectator()) {
                anchors.add(e.position());
                ChunkPos c = e.chunkPosition();
                for (int dx = -WAKE_CHUNKS; dx <= WAKE_CHUNKS; dx++) {
                    for (int dz = -WAKE_CHUNKS; dz <= WAKE_CHUNKS; dz++) {
                        near.add(ChunkPos.asLong(c.x + dx, c.z + dz));
                    }
                }
            } else if (e instanceof Mob mob && mob.getPersistentData().getBoolean(TAG)) {
                horde.add(mob);
            }
        }
        active = near;
        alive = horde.size();
        long now = level.getGameTime();
        for (Mob mob : horde) {
            // Los que no son de oleada y quedaron marcados como atacantes dejan de ir al Ayuntamiento.
            if (!mob.getPersistentData().getBoolean(Oleadas.TAG)) mob.getPersistentData().remove(Nests.ATTACK);
            boolean awake = near.contains(mob.chunkPosition().toLong())
                    || mob.getPersistentData().getLong(AWAKE_UNTIL) > now
                    || FronteraNoise.isMarching(mob, now);
            if (awake && mob.getTarget() == null && !FronteraNoise.isMarching(mob, now)
                    && FronteraPaths.forest(level, mob.getBlockX(), mob.getBlockZ())) {
                leaveForest(level, mob);
            }
            if (mob.isNoAi() == awake) {
                mob.setNoAi(!awake);
                if (!awake) mob.setDeltaMovement(Vec3.ZERO);
            }
        }
        horde.removeIf(mob -> trapped(mob, now));
        alive = horde.size();
        FronteraNoise.second(level, horde);
        HordeLod.apply(horde, anchors, FULL_AI.get());
    }

    /** Quita al atacante que lleva un minuto sin avanzar 2 bloques ni golpear nada. */
    private static boolean trapped(Mob mob, long now) {
        var data = mob.getPersistentData();
        boolean counts = !mob.isNoAi() && !Nests.isNestMob(mob)
                && Nests.isAttacking(mob); // los del ruido no se borran
        boolean fighting = mob.getTarget() != null && mob.distanceToSqr(mob.getTarget()) < 16;
        double dx = mob.getX() - data.getDouble("rtsX"), dz = mob.getZ() - data.getDouble("rtsZ");
        if (!counts || fighting || now - data.getLong("rtsGolpe") < 100 || !data.contains("rtsDesde")
                || dx * dx + dz * dz > 4) {
            data.putDouble("rtsX", mob.getX());
            data.putDouble("rtsZ", mob.getZ());
            data.putLong("rtsDesde", now);
            return false;
        }
        if (now - data.getLong("rtsDesde") < 1200) return false;
        mob.discard();
        return true;
    }

    /** Un zombi que se metió al vagar vuelve al claro más cercano. */
    private static void leaveForest(ServerLevel level, Mob mob) {
        for (int r = 4; r <= 32; r += 4) {
            for (int i = 0; i < 8; i++) {
                int x = mob.getBlockX() + (int) Math.round(Math.cos(i * Math.PI / 4) * r);
                int z = mob.getBlockZ() + (int) Math.round(Math.sin(i * Math.PI / 4) * r);
                if (FronteraPaths.open(level, x, z)
                        && mob.getNavigation().moveTo(x + 0.5, FronteraField.GROUND, z + 0.5, 1.0)) return;
            }
        }
    }

    static boolean starterPack() {
        return STARTER_PACK.get();
    }

    static boolean industry() {
        return INDUSTRY.get();
    }

    static int noiseLimit() {
        return NOISE_LIMIT.get();
    }

    static int noiseRadius() {
        return NOISE_RADIUS.get();
    }

    static int maxMarchers(ServerLevel level) {
        return Colony.get(level).difficulty().hordeSize(MAX_MARCHERS.get());
    }

    static void register() {
        FronteraNoise.register();
        NeoForge.EVENT_BUS.addListener(FronteraHorde::noNaturalMonsters);
        NeoForge.EVENT_BUS.addListener(FronteraHorde::tick);
        NeoForge.EVENT_BUS.addListener(FronteraHorde::hurt);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) -> {
            alive = 0;
            active = Set.of();
            FronteraNoise.clear();
            FronteraDots.clearSession();
        });
    }

    static boolean isFrontera(ServerLevel level) {
        return level.dimension() == Level.OVERWORLD
                && level.getChunkSource().getGenerator() instanceof NoiseBasedChunkGenerator g
                && g.stable(SETTINGS);
    }

    /** Las hordas, ruinas, comandos y huevos usan otros tipos de aparición y no se tocan. */
    private static void noNaturalMonsters(FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (inSafeZone(event, type) || inForest(event, type)) {
            event.setSpawnCancelled(true);
            return;
        }
        if (type != MobSpawnType.NATURAL && type != MobSpawnType.CHUNK_GENERATION && type != MobSpawnType.PATROL
                && type != MobSpawnType.REINFORCEMENT) {
            return;
        }
        if (event.getEntity().getType().getCategory() == MobCategory.MONSTER
                && isFrontera(event.getLevel().getLevel())) {
            event.setSpawnCancelled(true);
        }
    }

    /** Tampoco los de otros mods (hordas incluidas) nacen dentro de un bosque. */
    private static boolean inForest(FinalizeSpawnEvent event, MobSpawnType type) {
        if (type == MobSpawnType.COMMAND || type == MobSpawnType.SPAWN_EGG || type == MobSpawnType.CONVERSION
                || type == MobSpawnType.CHUNK_GENERATION) return false;
        var mob = event.getEntity();
        if (!(mob instanceof net.minecraft.world.entity.monster.Zombie)
                && !mob.getType().is(StructureAnchorEntity.HORDE)) return false;
        return event.getLevel() instanceof ServerLevel level
                && FronteraPaths.forest(level, mob.getBlockX(), mob.getBlockZ());
    }

    /** Aparición permitida en la zona segura: un punto que ya existía, o alguien de un edificio que se transforma. */
    static boolean allowSpawn;

    /** Cerca del Ayuntamiento no aparecen zombis de fuera. Comandos y huevos sí funcionan. */
    private static boolean inSafeZone(FinalizeSpawnEvent event, MobSpawnType type) {
        if (allowSpawn || type == MobSpawnType.COMMAND || type == MobSpawnType.SPAWN_EGG
                || type == MobSpawnType.CONVERSION
                || type == MobSpawnType.CHUNK_GENERATION) {
            return false;
        }
        var mob = event.getEntity();
        if (!(mob instanceof net.minecraft.world.entity.monster.Zombie)
                && !mob.getType().is(StructureAnchorEntity.HORDE)) return false;
        return event.getLevel() instanceof ServerLevel level && level.dimension() == Level.OVERWORLD
                && Colony.get(level).safe(mob.getX(), mob.getZ());
    }

    private static void tick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().overworld();
        if (!isFrontera(level)) return;
        if (level.getGameTime() % 20 != 0) {
            // Los puntos se vuelven entidad 4 veces por segundo, sin esperar a la pasada completa.
            if (level.getGameTime() % 5 == 0) FronteraDots.get(level).aparecer(level);
            return;
        }
        sleepAndWake(level);
        if (level.getDifficulty() == Difficulty.PEACEFUL) return;
        long seed = FronteraDensity.seedOf(level.getChunkSource().randomState().getOrCreateNoise(SEED_NOISE));
        FronteraDots.get(level).tick(level, new FronteraField(seed), seed, DENSITY.get() * MORE.get());
    }

    public static boolean isHorde(Mob mob) {
        return mob.getPersistentData().getBoolean(TAG);
    }

    /** Cuántas entidades de la horda caben todavía. */
    static int room() {
        return Math.max(0, MAX_LOADED.get() - alive);
    }

    static Mob spawn(ServerLevel level, int x, int z, float danger) {
        return spawn(level, x, z, danger, "");
    }

    /** type vacío = se sortea según el peligro. */
    static Mob spawn(ServerLevel level, int x, int z, float danger, String type) {
        int y = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
        if (y != FronteraField.GROUND) return null; // tronco o algo construido
        if (FronteraPaths.forest(level, x, z)) return null;
        BlockPos at = new BlockPos(x, y, z);
        Mob mob = type.isEmpty() ? RuinZombies.spawn(level, at, danger)
                : BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.parse(type))
                        .map(t -> t.spawn(level, at, MobSpawnType.EVENT))
                        .filter(e -> e instanceof Mob).map(e -> (Mob) e).orElse(null);
        if (mob == null) return null;
        // No cuentan para el límite de las oleadas de las ruinas.
        mob.getPersistentData().remove(RuinZombies.TAG);
        mob.getPersistentData().putBoolean(TAG, true);
        mob.setPersistenceRequired();
        // Objeto invisible en la cabeza: sin él arderían al sol.
        mob.setItemSlot(EquipmentSlot.HEAD, new ItemStack(RtsColony.SUN_GUARD.get()));
        mob.setDropChance(EquipmentSlot.HEAD, 0);
        mob.setNoAi(!active.contains(mob.chunkPosition().toLong())); // nace dormido
        alive++;
        return mob;
    }
}
