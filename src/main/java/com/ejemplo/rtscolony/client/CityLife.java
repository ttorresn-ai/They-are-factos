package com.ejemplo.rtscolony.client;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Network;
import it.unimi.dsi.fastutil.ints.IntList;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.component.FireworkExplosion;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/** Ambiente de la ciudad: partículas, sonidos y celebraciones. Todo es del cliente: no carga al servidor. */
final class CityLife {
    static final double VIEW = 112;      // distancia de partículas y adornos
    private static final double HEARING = 72;
    private static final int SCAN_BUDGET = 3000; // bloques revisados por tick

    enum Spot { CHIMNEY, FURNACE, ANVIL, SAW, WATER, CROP, LEAVES, LANTERN }

    /** Un edificio visto desde el cliente, con los puntos donde "pasa algo". */
    static final class Site {
        Network.Info info;
        BlockPos from;
        int side;
        Map<Spot, List<BlockPos>> spots = new EnumMap<>(Spot.class);
        // Caja de la parte construida (sin el suelo), para apoyar aspas, reloj y banderas.
        int minX, maxX, minZ, maxZ, top;
        boolean scanned;

        private Map<Spot, List<BlockPos>> next = new EnumMap<>(Spot.class);
        private int cursor, nMinX, nMaxX, nMinZ, nMaxZ, nTop;
        private long rescanAt;

        BuildingType type() {
            return info.buildingType();
        }

        Vec3 center(double y) {
            return new Vec3(from.getX() + side / 2.0, from.getY() + y, from.getZ() + side / 2.0);
        }

        boolean working() {
            return info.complete() && !info.infected() && info.health() > 0;
        }

        private void restartScan() {
            next = new EnumMap<>(Spot.class);
            cursor = 0;
            nMinX = nMinZ = side;
            nMaxX = nMaxZ = nTop = 0;
        }
    }

    static final Map<Long, Site> sites = new HashMap<>();
    static boolean enabled = true;
    private static boolean drawing = true;
    static long ticks;
    private static int soundCooldown;
    private static long lastDayTime = -1;
    private static int bells;

    private CityLife() {}

    static void reset() {
        sites.clear();
        StreetLife.reset();
        lastDayTime = -1;
        bells = 0;
    }

    static boolean night(Level level) {
        long t = level.getDayTime() % 24000L;
        return t > 12800 && t < 23200;
    }

    static Vec3 camera() {
        return Minecraft.getInstance().gameRenderer.getMainCamera().getPosition();
    }

    static void tick() {
        Minecraft mc = Minecraft.getInstance();
        ClientLevel level = mc.level;
        if (!enabled || level == null || mc.isPaused() || level.dimension() != Level.OVERWORLD
                || !Network.latest.founded()) return;
        ticks++;
        if (soundCooldown > 0) soundCooldown--;
        sync(level); // los avisos (obra terminada, infección) se siguen aunque no se mire
        if (!CityView.watching()) { // sin mirar: solo las campanadas
            calendar(level, level.random);
            return;
        }
        scan(level);
        RandomSource random = level.random;
        Vec3 cam = camera();
        boolean night = night(level);
        for (Site site : sites.values()) {
            if (site.center(4).distanceToSqr(cam) > VIEW * VIEW) continue;
            drawing = CityView.sees(site); // fuera de pantalla solo suena
            if (!site.info.complete()) construction(level, site, random);
            else if (site.info.infected() || site.info.health() <= 0) decay(level, site, random);
            else ambient(level, site, random, night);
            if (site.info.health() > 0 && site.info.health() < site.info.maxHealth() * 0.6) {
                if (random.nextInt(4) == 0) add(level, ParticleTypes.LARGE_SMOKE, inside(site, random, 2, 6), 0, 0.05, 0);
                if (random.nextInt(10) == 0) add(level, ParticleTypes.FLAME, inside(site, random, 1, 4), 0, 0.02, 0);
            }
        }
        drawing = true;
        calendar(level, random);
        StreetLife.tick(level, random);
    }

    // ---------- Detección de edificios ----------

    private static void sync(ClientLevel level) {
        if (ticks % 10 != 0) return;
        Set<Long> alive = new HashSet<>();
        for (Network.Info info : Network.buildings) {
            if (info.buildingType() == BuildingType.RUNWAY) continue;
            long key = ((long) info.cx() << 32) ^ (info.cz() & 0xffffffffL);
            alive.add(key);
            Site site = sites.get(key);
            BlockPos from = Network.latest.origin().offset(info.cx() * BuildingType.CELL, 0, info.cz() * BuildingType.CELL);
            if (site == null || site.info.type() != info.type() || !site.from.equals(from)) {
                site = new Site();
                site.info = info;
                site.from = from;
                site.side = info.buildingType().size * BuildingType.CELL;
                site.restartScan();
                sites.put(key, site);
                continue;
            }
            Network.Info old = site.info;
            site.info = info;
            if (!old.complete() && info.complete() && !info.infected()) {
                celebrate(level, site);
                site.rescanAt = ticks;
            }
            if (!old.infected() && info.infected()) {
                play("block.bell.use", site.center(8), 1.0F, 0.6F, 160);
                play("entity.zombie.ambient", site.center(3), 1.0F, 0.7F, HEARING);
            }
        }
        sites.keySet().retainAll(alive);
    }

    private static void scan(ClientLevel level) {
        int budget = SCAN_BUDGET;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (Site site : sites.values()) {
            if (budget <= 0) return;
            if (ticks < site.rescanAt || !level.hasChunkAt(site.from)) continue;
            int layer = site.side * site.side;
            int total = layer * Math.max(1, site.info.height());
            while (budget-- > 0 && site.cursor < total) {
                int x = site.cursor % site.side, z = site.cursor / site.side % site.side, y = site.cursor / layer;
                site.cursor++;
                BlockState state = level.getBlockState(p.setWithOffset(site.from, x, y, z));
                if (state.isAir()) continue;
                if (y >= 2) {
                    site.nMinX = Math.min(site.nMinX, x);
                    site.nMaxX = Math.max(site.nMaxX, x + 1);
                    site.nMinZ = Math.min(site.nMinZ, z);
                    site.nMaxZ = Math.max(site.nMaxZ, z + 1);
                    site.nTop = Math.max(site.nTop, y + 1);
                }
                Spot spot = classify(state);
                if (spot == null) continue;
                List<BlockPos> list = site.next.computeIfAbsent(spot, s -> new ArrayList<>());
                // Muestreo: los cultivos y hojas son cientos; bastan unos cuantos repartidos.
                if (list.size() < 24) list.add(p.immutable());
                else if (level.random.nextInt(12) == 0) list.set(level.random.nextInt(24), p.immutable());
            }
            if (site.cursor >= total) {
                site.spots = site.next;
                site.minX = site.nMinX;
                site.maxX = site.nMaxX;
                site.minZ = site.nMinZ;
                site.maxZ = site.nMaxZ;
                site.top = site.nTop;
                site.scanned = site.nTop > 0;
                site.restartScan();
                site.rescanAt = ticks + 600;
            }
        }
    }

    private static Spot classify(BlockState s) {
        if (s.is(Blocks.CAMPFIRE) || s.is(Blocks.SOUL_CAMPFIRE)) return Spot.CHIMNEY;
        if (s.is(Blocks.BLAST_FURNACE) || s.is(Blocks.FURNACE) || s.is(Blocks.SMOKER)) return Spot.FURNACE;
        if (s.is(Blocks.ANVIL)) return Spot.ANVIL;
        if (s.is(Blocks.STONECUTTER)) return Spot.SAW;
        if (s.is(Blocks.WATER)) return Spot.WATER;
        if (s.is(Blocks.WHEAT) || s.is(Blocks.CARROTS) || s.is(Blocks.POTATOES)) return Spot.CROP;
        if (s.is(Blocks.AZALEA_LEAVES) || s.is(Blocks.FLOWERING_AZALEA_LEAVES) || s.is(Blocks.OAK_LEAVES)) return Spot.LEAVES;
        if (s.is(Blocks.LANTERN)) return Spot.LANTERN;
        return null;
    }

    // ---------- Vida de cada edificio ----------

    private static void ambient(ClientLevel level, Site site, RandomSource r, boolean night) {
        Vec3 p;
        if ((p = spot(site, Spot.CHIMNEY, r)) != null && r.nextInt(6) == 0) {
            add(level, ParticleTypes.CAMPFIRE_COSY_SMOKE, p.add(0, 0.8, 0), 0.008, 0.07, 0.003);
        }
        if ((p = spot(site, Spot.FURNACE, r)) != null && r.nextInt(5) == 0) {
            add(level, ParticleTypes.FLAME, p.add(jitter(r, 0.6), 0.1, jitter(r, 0.6)), 0, 0.01, 0);
            add(level, ParticleTypes.SMOKE, p.add(0, 0.7, 0), 0, 0.04, 0);
            if (r.nextInt(8) == 0) add(level, ParticleTypes.LAVA, p.add(0, 0.6, 0), 0, 0, 0);
            if (r.nextInt(6) == 0) play("block.blastfurnace.fire_crackle", p, 0.6F, 1.0F, HEARING);
        }
        if ((p = spot(site, Spot.ANVIL, r)) != null && ticks % 60 < 24 && ticks % 8 == 0) { // tres martillazos
            for (int i = 0; i < 8; i++) {
                add(level, ParticleTypes.CRIT, p.add(0, 0.6, 0), jitter(r, 0.5), r.nextDouble() * 0.4, jitter(r, 0.5));
            }
            play("block.anvil.use", p, 0.25F, 1.2F + r.nextFloat() * 0.3F, 48);
        }
        if ((p = spot(site, Spot.SAW, r)) != null && r.nextInt(7) == 0) {
            add(level, ParticleTypes.DUST_PLUME, p.add(0, 0.3, 0), 0, 0.02, 0);
            if (r.nextInt(8) == 0) play("ui.stonecutter.take_result", p, 0.5F, 0.9F + r.nextFloat() * 0.2F, 48);
        }
        if ((p = spot(site, Spot.WATER, r)) != null) {
            if (r.nextInt(3) == 0) add(level, ParticleTypes.SPLASH, p.add(jitter(r, 0.8), 0.5, jitter(r, 0.8)), 0, 0, 0);
            if (r.nextInt(200) == 0) play("block.water.ambient", p, 0.8F, 1.0F, 40);
        }
        if ((p = spot(site, Spot.CROP, r)) != null && r.nextInt(4) == 0) {
            add(level, r.nextBoolean() ? ParticleTypes.HAPPY_VILLAGER : ParticleTypes.COMPOSTER,
                    p.add(jitter(r, 0.6), 0.4, jitter(r, 0.6)), 0, 0.02, 0);
        }
        if ((p = spot(site, Spot.LEAVES, r)) != null && r.nextInt(5) == 0) {
            add(level, ParticleTypes.CHERRY_LEAVES, p.add(jitter(r, 1.5), 0.2, jitter(r, 1.5)), 0, 0, 0);
        }
        if (night && (p = spot(site, Spot.LANTERN, r)) != null && r.nextInt(8) == 0) { // luciérnagas
            add(level, ParticleTypes.WAX_ON, p.add(jitter(r, 4), jitter(r, 2), jitter(r, 4)), 0, 0, 0);
        }

        BuildingType type = site.type();
        double roof = Math.max(3, site.top);
        switch (type) {
            case PARK -> {
                // Fuente central: chorro que sube y se abre.
                Vec3 c = site.center(2.2);
                for (int i = 0; i < 2; i++) {
                    add(level, ParticleTypes.CLOUD, c, jitter(r, 0.06), 0.18, jitter(r, 0.06));
                    add(level, ParticleTypes.SPLASH, c.add(jitter(r, 2), 1.5, jitter(r, 2)), 0, 0, 0);
                }
                if (!night) sound(site, r, 140, 0.5F, "entity.parrot.ambient");
            }
            case HOSPITAL -> {
                if (r.nextInt(12) == 0) add(level, ParticleTypes.HEART, inside(site, r, 2, roof), 0, 0.02, 0);
                sound(site, r, 120, 0.4F, "block.note_block.chime", "block.brewing_stand.brew");
            }
            case SCHOOL -> {
                if (!night && r.nextInt(6) == 0) add(level, ParticleTypes.NOTE, inside(site, r, 2, roof), r.nextDouble(), 0, 0);
                if (!night) sound(site, r, 180, 0.7F, "entity.villager.celebrate", "block.note_block.flute");
            }
            case LABORATORY, WAR_LAB -> {
                if (r.nextInt(2) == 0) add(level, type == BuildingType.WAR_LAB ? ParticleTypes.ELECTRIC_SPARK : ParticleTypes.ENCHANT,
                        inside(site, r, roof, roof + 3), jitter(r, 0.3), 0.1, jitter(r, 0.3));
                sound(site, r, 160, 0.6F, "block.brewing_stand.brew", "block.beacon.ambient");
            }
            case MARKET, SHOP -> {
                if (r.nextInt(10) == 0) add(level, ParticleTypes.HAPPY_VILLAGER, inside(site, r, 1, 3), 0, 0, 0);
                sound(site, r, night ? 400 : 45, 0.8F, "entity.villager.ambient", "entity.villager.trade", "entity.villager.yes");
            }
            case HOUSE, APARTMENTS, TENT -> {
                if (night && r.nextInt(40) == 0) add(level, ParticleTypes.NOTE, inside(site, r, 3, roof), r.nextDouble(), 0, 0);
                sound(site, r, 500, 0.5F, night ? "block.campfire.crackle" : "entity.villager.ambient",
                        "block.wooden_door.open");
            }
            case BANK -> {
                if (r.nextInt(8) == 0) add(level, ParticleTypes.WAX_OFF, inside(site, r, 2, roof), 0, 0.1, 0);
                sound(site, r, 200, 0.4F, "entity.experience_orb.pickup");
            }
            case PLANT, COAL_PLANT -> {
                if (r.nextInt(2) == 0) {
                    add(level, type == BuildingType.PLANT ? ParticleTypes.CAMPFIRE_COSY_SMOKE : ParticleTypes.CAMPFIRE_SIGNAL_SMOKE,
                            inside(site, r, roof, roof + 0.5), 0.02, 0.09, 0.01);
                }
                if (r.nextInt(5) == 0) add(level, ParticleTypes.ELECTRIC_SPARK, inside(site, r, 1, 4), 0, 0, 0);
                sound(site, r, 60, 0.5F, "block.conduit.ambient", "block.piston.extend");
            }
            case BARRACKS, RIFLE_RANGE -> {
                // Redoble de marcha.
                if (!night && ticks % 600 < 80 && ticks % 5 == 0) {
                    play("block.note_block.snare", site.center(3), 0.5F, ticks % 20 == 0 ? 0.8F : 1.1F, 48);
                }
                if (type == BuildingType.RIFLE_RANGE) sound(site, r, 90, 0.5F, "entity.arrow.hit");
            }
            case POLICE -> { // sirena de luces
                sound(site, r, 140, 0.5F, "block.note_block.bit", "block.iron_door.close");
                Vec3 c = site.center(roof + 1);
                if (ticks % 6 == 0) {
                    boolean red = ticks % 12 == 0;
                    add(level, new DustParticleOptions(red ? new Vector3f(1, 0.1F, 0.1F) : new Vector3f(0.1F, 0.3F, 1), 2.0F),
                            c.add(red ? -1 : 1, 0, 0), 0, 0, 0);
                }
            }
            case FARM, HUNTER -> sound(site, r, 90, 0.7F, "entity.cow.ambient", "entity.chicken.ambient", "entity.sheep.ambient");
            case FISHERY, NAVAL_YARD -> {
                if (r.nextInt(6) == 0) add(level, ParticleTypes.BUBBLE_POP, inside(site, r, 1, 1.5), 0, 0.02, 0);
                sound(site, r, 100, 0.7F, "entity.villager.work_fisherman", "entity.fishing_bobber.splash");
            }
            case SAWMILL, WOOD_WORKSHOP -> sound(site, r, 30, 0.6F, "item.axe.strip", "block.wood.hit");
            case MINE, QUARRY, STONE_WORKSHOP -> {
                if (r.nextInt(6) == 0) add(level, ParticleTypes.DUST_PLUME, inside(site, r, 1, 3), 0, 0.02, 0);
                sound(site, r, 30, 0.7F, "block.stone.hit", "block.deepslate.break");
            }
            case GARAGE, TANK_FACTORY, ARSENAL, ARMORY, ARTILLERY_PARK ->
                    sound(site, r, 70, 0.6F, "entity.villager.work_toolsmith", "block.iron_trapdoor.close");
            case PYLON -> {
                if (r.nextInt(14) == 0) add(level, ParticleTypes.ELECTRIC_SPARK, site.center(roof), jitter(r, 1), 0, jitter(r, 1));
            }
            case MILL -> sound(site, r, 80, 0.5F, "block.wooden_trapdoor.close", "block.composter.fill");
            case TOWN_HALL -> sound(site, r, 160, 0.5F, "item.book.page_turn", "entity.villager.work_librarian");
            case DEPOSIT -> sound(site, r, 110, 0.6F, "block.barrel.open", "block.barrel.close");
            case WATER -> sound(site, r, 60, 0.6F, "block.water.ambient", "item.bucket.fill");
            case GAS -> sound(site, r, 120, 0.5F, "item.bucket.empty_lava", "block.iron_door.close");
            case GREENHOUSE -> sound(site, r, 100, 0.6F, "item.bone_meal.use", "block.grass.place");
            case FIRE -> sound(site, r, 150, 0.5F, "block.bell.use", "block.fire.extinguish");
            case TOWER, SNIPER_POST -> sound(site, r, 180, 0.4F, "item.spyglass.use", "item.armor.equip_chain");
            case BALLISTA, MG_NEST, AIR_DEFENSE -> sound(site, r, 140, 0.5F, "item.crossbow.loading_middle",
                    "item.armor.equip_iron");
            case HELIPAD, AIRPORT, AIRSHIP_DOCK -> sound(site, r, 120, 0.4F, "item.elytra.flying", "block.piston.contract");
            case PLANNING, RADAR -> sound(site, r, 70, 0.4F, "block.note_block.bit", "block.note_block.hat");
            case TESLA_LAB, TESLA_SPIRE -> sound(site, r, 60, 0.4F, "block.beacon.ambient", "block.respawn_anchor.charge");
            case FOUNDRY, TITAN_FORGE, WORKSHOP -> sound(site, r, 40, 0.5F, "block.anvil.use", "block.blastfurnace.fire_crackle");
            case KENNEL -> sound(site, r, 80, 0.6F, "entity.wolf.ambient", "entity.wolf.pant");
            case SHELTER -> sound(site, r, 300, 0.4F, "block.wooden_door.close", "entity.villager.ambient");
            case MISSILE_SILO -> sound(site, r, 160, 0.4F, "block.piston.extend", "block.note_block.didgeridoo");
            default -> { }
        }
    }

    private static void construction(ClientLevel level, Site site, RandomSource r) {
        for (int i = 0; i < site.info.type() % 2 + 2; i++) {
            add(level, ParticleTypes.DUST_PLUME, inside(site, r, 0.5, 4), 0, 0.04, 0);
        }
        if (r.nextInt(12) == 0) add(level, ParticleTypes.CRIT, inside(site, r, 1, 4), 0, 0.3, 0);
        if (r.nextInt(14) == 0) {
            String[] work = {"block.wood.place", "block.stone.place", "block.anvil.place", "block.scaffolding.place"};
            play(work[r.nextInt(work.length)], inside(site, r, 1, 2), 0.6F, 0.8F + r.nextFloat() * 0.4F, 48);
        }
    }

    private static void decay(ClientLevel level, Site site, RandomSource r) {
        if (site.info.infected()) {
            for (int i = 0; i < 3; i++) {
                add(level, new DustParticleOptions(new Vector3f(0.3F, 0.55F, 0.1F), 1.8F), inside(site, r, 0.5, 6), 0, 0, 0);
            }
            add(level, ParticleTypes.SPORE_BLOSSOM_AIR, inside(site, r, 2, 8), 0, 0, 0);
            sound(site, r, 120, 0.7F, "entity.zombie.ambient", "block.sculk.spread");
        } else if (r.nextInt(3) == 0) {
            add(level, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, inside(site, r, 1, 3), 0, 0.06, 0);
        }
    }

    // ---------- Eventos de la ciudad ----------

    private static void calendar(ClientLevel level, RandomSource r) {
        long now = level.getDayTime() % 24000L;
        Site hall = sites.values().stream()
                .filter(s -> s.type() == BuildingType.TOWN_HALL && s.working()).findFirst().orElse(null);
        if (hall != null && lastDayTime >= 0) {
            if (crossed(now, 500)) bells = 6;    // amanecer
            if (crossed(now, 6000)) bells = 4;   // mediodía
            if (crossed(now, 12500)) bells = 2;  // atardecer
            if (bells > 0 && ticks % 24 == 0) {
                bells--;
                play("block.bell.use", hall.center(hall.top), 1.0F, 0.8F, 200);
            }
            // Noche de fiesta: una de cada tres, con la ciudad ya crecida.
            long day = level.getDayTime() / 24000L;
            if (CityView.watching() && day % 3 == 0 && now > 13000 && now < 15000 && Network.latest.civils() >= 20 && ticks % 30 == 0) {
                firework(level, hall.center(hall.top + 8).add(jitter(r, 30), r.nextDouble() * 8, jitter(r, 30)), r);
            }
        }
        lastDayTime = now;
    }

    private static boolean crossed(long now, long mark) {
        return lastDayTime < mark && now >= mark && now - lastDayTime < 200;
    }

    private static void celebrate(ClientLevel level, Site site) {
        int rockets = CityView.watching() ? 2 + site.info.level() : 0;
        for (int i = 0; i < rockets; i++) {
            firework(level, site.center(14 + i * 2).add(jitter(level.random, 8), 0, jitter(level.random, 8)), level.random);
        }
        play("entity.player.levelup", site.center(4), 0.9F, 1.0F, 160);
        play("entity.villager.celebrate", site.center(2), 1.0F, 1.0F, HEARING);
    }

    private static void firework(ClientLevel level, Vec3 p, RandomSource r) {
        int[] colors = {0xff4d4d, 0xffd23f, 0x4dd2ff, 0x8cff66, 0xd17bff, 0xff9933};
        var shapes = FireworkExplosion.Shape.values();
        var burst = new FireworkExplosion(shapes[r.nextInt(3)],
                IntList.of(colors[r.nextInt(colors.length)], colors[r.nextInt(colors.length)]),
                IntList.of(0xffffff), true, r.nextBoolean());
        level.createFireworks(p.x, p.y, p.z, 0, 0, 0, List.of(burst));
        play("entity.firework_rocket.large_blast", p, 0.6F, 0.9F + r.nextFloat() * 0.3F, 160);
    }

    // ---------- Utilidades ----------

    private static Vec3 spot(Site site, Spot spot, RandomSource r) {
        List<BlockPos> list = site.spots.get(spot);
        return list == null ? null : Vec3.atCenterOf(list.get(r.nextInt(list.size())));
    }

    private static Vec3 inside(Site site, RandomSource r, double low, double high) {
        return new Vec3(site.from.getX() + 2 + r.nextDouble() * (site.side - 4),
                site.from.getY() + low + r.nextDouble() * (high - low),
                site.from.getZ() + 2 + r.nextDouble() * (site.side - 4));
    }

    private static double jitter(RandomSource r, double size) {
        return (r.nextDouble() - 0.5) * size;
    }

    private static void add(ClientLevel level, ParticleOptions type, Vec3 p, double vx, double vy, double vz) {
        if (drawing) level.addParticle(type, true, p.x, p.y, p.z, vx, vy, vz);
    }

    /** Sonido ocasional de un edificio: de media, uno cada {@code every} ticks. */
    private static void sound(Site site, RandomSource r, int every, float volume, String... ids) {
        if (r.nextInt(every) != 0 || soundCooldown > 0) return;
        soundCooldown = 6; // que la ciudad suene viva, no saturada
        play(ids[r.nextInt(ids.length)], site.center(3), volume, 0.85F + r.nextFloat() * 0.3F, HEARING);
    }

    /** El volumen depende de la distancia a la cámara (no al jugador), para que funcione en vista RTS. */
    static void play(String id, Vec3 at, float volume, float pitch, double range) {
        double d = Math.sqrt(at.distanceToSqr(camera()));
        if (d >= range) return;
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(
                ResourceLocation.parse(id), SoundSource.AMBIENT, (float) (volume * (1 - d / range)), pitch,
                RandomSource.create(), false, 0, SoundInstance.Attenuation.NONE, 0, 0, 0, true));
    }
}
