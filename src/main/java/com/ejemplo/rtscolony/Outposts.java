package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Ruinas de alto riesgo fuera de la ciudad: edificios avanzados ya infestados, alineados con la cuadrícula
 * (al purgarlos pasan a la colonia) y cajas de planos. No necesitan CityWorld.
 */
public final class Outposts extends SavedData {
    private static final int MAX = 3, CELL = BuildingType.CELL;
    private static final int MIN_DISTANCE = 120, MAX_DISTANCE = 320, MAX_HIT = 20;

    /** type null: caja de planos. */
    private record Plan(BuildingType type, int level, Research blueprint) {}

    private static final Plan[] PLANS = {
        new Plan(null, 0, null),
        new Plan(BuildingType.LABORATORY, 2, Research.MEDICINE),
        new Plan(BuildingType.HOSPITAL, 2, Research.MEDICINE),
        new Plan(BuildingType.TESLA_LAB, 3, Research.TESLA),
        new Plan(BuildingType.AIRPORT, 2, Research.AVIATION),
        new Plan(BuildingType.RADAR, 2, Research.GUNPOWDER), // el plano de la pólvora
    };

    private static final class Outpost {
        BlockPos from;
        int side, plan, hp, maxHp;
        boolean purged; // sin infestados: espera que la reparen
    }

    private final Map<Long, Outpost> outposts = new HashMap<>();
    private final Map<Long, UUID[]> targets = new HashMap<>();
    private long nextId = 1, nextTry;

    public static Outposts get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                new SavedData.Factory<>(Outposts::new, Outposts::load), "rtscolony_outposts");
    }

    private static Outposts load(CompoundTag tag, HolderLookup.Provider registries) {
        Outposts o = new Outposts();
        o.nextId = Math.max(1, tag.getLong("nextId"));
        o.nextTry = tag.getLong("nextTry");
        for (Tag t : tag.getList("list", Tag.TAG_COMPOUND)) {
            CompoundTag e = (CompoundTag) t;
            Outpost p = new Outpost();
            p.from = BlockPos.of(e.getLong("from"));
            p.side = e.getInt("side");
            p.plan = e.getInt("plan");
            p.hp = e.getInt("hp");
            p.maxHp = e.getInt("maxHp");
            p.purged = e.getBoolean("purged");
            o.outposts.put(e.getLong("id"), p);
        }
        return o;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("nextId", nextId);
        tag.putLong("nextTry", nextTry);
        ListTag list = new ListTag();
        outposts.forEach((id, p) -> {
            CompoundTag e = new CompoundTag();
            e.putLong("id", id);
            e.putLong("from", p.from.asLong());
            e.putInt("side", p.side);
            e.putInt("plan", p.plan);
            e.putInt("hp", p.hp);
            e.putInt("maxHp", p.maxHp);
            e.putBoolean("purged", p.purged);
            list.add(e);
        });
        tag.put("list", list);
        return tag;
    }

    public void tick(ServerLevel level) {
        long time = level.getGameTime();
        if (time % 20 != 0) return;
        Colony colony = Colony.get(level);
        if (colony.townHallDoor() == null) return;
        if (time >= nextTry) {
            // Si no hay sitio se reintenta pronto; tras generar una, hasta el día siguiente.
            nextTry = time + (outposts.size() >= MAX || generate(level, colony) ? 24000 : 600);
            setDirty();
        }
        outposts.forEach((id, p) -> {
            if (!p.purged && troopsNear(level, p, 96)) placeTargets(level, id, p);
        });
        sync(level);
    }

    private void sync(ServerLevel level) {
        List<RuinNet.Site> sites = outposts.values().stream().map(p -> {
            Plan plan = PLANS[p.plan];
            var template = plan.type() == null ? null : level.getStructureManager().get(ResourceLocation
                    .fromNamespaceAndPath(RtsColony.MODID, plan.type().templateName(0, plan.level()) + "_inf"))
                    .orElse(null);
            int height = template == null ? 3 : template.getSize().getY();
            String name = plan.type() == null ? "Caja de planos" : plan.type().label + " - nivel " + plan.level();
            boolean ready = p.purged && plan.type() != null;
            return new RuinNet.Site(p.from.getX(), p.from.getY(), p.from.getZ(), p.side, height, name,
                    ready ? 0 : Math.max(1, p.hp * 100 / p.maxHp),
                    ready ? cost(plan.type().wood, plan.level()) : 0, ready ? cost(plan.type().stone, plan.level()) : 0);
        }).toList();
        PacketDistributor.sendToAllPlayers(new RuinNet.Sites(sites));
    }

    private boolean generate(ServerLevel level, Colony colony) {
        RandomSource random = level.getRandom();
        BlockPos hall = colony.townHallDoor(), origin = colony.origin();
        for (int attempt = 0; attempt < 48; attempt++) {
            boolean fill = attempt >= 24; // no hubo terreno llano: se nivela a la altura de la ciudad
            int plan = random.nextInt(PLANS.length);
            BuildingType type = PLANS[plan].type();
            int side = type == null ? 3 : type.size * CELL;
            double angle = random.nextDouble() * Math.PI * 2;
            int distance = MIN_DISTANCE + random.nextInt(MAX_DISTANCE - MIN_DISTANCE);
            int x = hall.getX() + (int) (Math.cos(angle) * distance);
            int z = hall.getZ() + (int) (Math.sin(angle) * distance);
            x = origin.getX() + Math.floorDiv(x - origin.getX(), CELL) * CELL;
            z = origin.getZ() + Math.floorDiv(z - origin.getZ(), CELL) * CELL;
            BlockPos from = new BlockPos(x, origin.getY(), z);
            if (!level.isLoaded(from) || !level.isLoaded(from.offset(side - 1, 0, side - 1))) continue;
            if (level.players().stream().anyMatch(pl -> pl.distanceToSqr(from.getX(), pl.getY(), from.getZ()) < 48 * 48)) {
                continue;
            }
            if (colony.usesArea(from, side) || overlaps(from, side)) continue;
            if (fill ? !canLevel(level, from, side) : !flat(level, from, side)) continue;

            var template = type == null ? null : level.getStructureManager().get(ResourceLocation
                    .fromNamespaceAndPath(RtsColony.MODID, type.templateName(0, PLANS[plan].level()) + "_inf"));
            if (template != null && template.isEmpty()) continue; // antes de tocar el terreno
            if (fill) level(level, from, side, template == null ? 4 : template.get().getSize().getY());

            Outpost p = new Outpost();
            p.from = from;
            p.side = side;
            p.plan = plan;
            p.hp = p.maxHp = type == null ? 80 : 200 * PLANS[plan].level();
            if (type == null) {
                level.setBlock(from.offset(1, 1, 1), Blocks.BARREL.defaultBlockState(), Block.UPDATE_CLIENTS);
                level.setBlock(from.offset(1, 2, 1), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_CLIENTS);
            } else {
                template.get().placeInWorld(level, from, from, new StructurePlaceSettings().setKnownShape(true),
                        random, Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE);
            }
            outposts.put(nextId++, p);
            setDirty();
            say(level, "§6Señal detectada: " + label(p) + " en X " + (from.getX() + side / 2) + ", Z "
                    + (from.getZ() + side / 2));
            return true;
        }
        return false;
    }

    /** Terreno a la altura de la ciudad, sin agua ni construcciones. */
    private static boolean flat(ServerLevel level, BlockPos from, int side) {
        for (int x = 0; x < side; x += 2) {
            for (int z = 0; z < side; z += 2) {
                int top = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        from.getX() + x, from.getZ() + z) - 1;
                if (top != from.getY()) return false;
                if (!level.getFluidState(new BlockPos(from.getX() + x, top, from.getZ() + z)).isEmpty()) return false;
            }
        }
        return true;
    }

    private static final int RAMP = 12;       // ancho del talud alrededor del solar
    private static final int MAX_DROP = 16;   // desnivel máximo que se rellena o recorta

    private static int top(ServerLevel level, int x, int z) {
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
    }

    /** Solo se mueve terreno natural, para no llevarse por delante construcciones. */
    private static boolean natural(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(BlockTags.BASE_STONE_OVERWORLD)
                || s.is(BlockTags.TERRACOTTA) || s.is(BlockTags.LOGS) || s.is(BlockTags.LEAVES)
                || s.is(BlockTags.SNOW) || s.is(BlockTags.ICE) || s.is(Blocks.GRAVEL) || s.is(Blocks.CLAY)
                || s.is(Blocks.SANDSTONE) || !s.getFluidState().isEmpty() || s.canBeReplaced();
    }

    private static boolean canLevel(ServerLevel level, BlockPos from, int side) {
        for (int x = -RAMP; x < side + RAMP; x++) {
            for (int z = -RAMP; z < side + RAMP; z++) {
                BlockPos column = from.offset(x, 0, z);
                if (!level.isLoaded(column)) return false;
                int top = top(level, column.getX(), column.getZ());
                if (Math.abs(top - from.getY()) > MAX_DROP) return false;
                if (!natural(level.getBlockState(column.atY(top)))) return false;
            }
        }
        return true;
    }

    /** Rellena o recorta el solar a la altura de la ciudad, con talud para que las tropas puedan subir. */
    private static void level(ServerLevel level, BlockPos from, int side, int height) {
        int flags = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
        for (int x = -RAMP; x < side + RAMP; x++) {
            for (int z = -RAMP; z < side + RAMP; z++) {
                // Distancia al solar: dentro es 0; fuera, el talud admite un bloque de desnivel por paso.
                int away = Math.max(Math.max(-x, x - side + 1), Math.max(-z, z - side + 1));
                away = Math.max(0, away);
                BlockPos column = from.offset(x, 0, z);
                int top = top(level, column.getX(), column.getZ());
                int goal = Math.max(from.getY() - away, Math.min(from.getY() + away, top));
                // Recorta lo que sobra; dentro del solar, también árboles hasta la altura del edificio.
                int ceiling = Math.max(level.getHeight(Heightmap.Types.WORLD_SURFACE, column.getX(), column.getZ()),
                        away == 0 ? from.getY() + height : goal);
                for (int y = ceiling; y > goal; y--) {
                    level.setBlock(column.atY(y), Blocks.AIR.defaultBlockState(), flags);
                }
                if (goal > top) {
                    // Desde el fondo, para no dejar bolsas de agua debajo.
                    int bottom = level.getHeight(Heightmap.Types.OCEAN_FLOOR, column.getX(), column.getZ());
                    for (int y = Math.min(bottom, top + 1); y < goal; y++) {
                        level.setBlock(column.atY(y), Blocks.DIRT.defaultBlockState(), flags);
                    }
                }
                if (goal != top) level.setBlock(column.atY(goal), Blocks.GRASS_BLOCK.defaultBlockState(), flags);
            }
        }
    }

    private boolean overlaps(BlockPos from, int side) {
        return outposts.values().stream().anyMatch(p -> from.getX() < p.from.getX() + p.side
                && from.getX() + side > p.from.getX() && from.getZ() < p.from.getZ() + p.side
                && from.getZ() + side > p.from.getZ());
    }

    String blocks(BlockPos from, int side) {
        return overlaps(from, side) ? "Hay una ruina infestada: purgala con tropas" : null;
    }

    private static boolean troopsNear(ServerLevel level, Outpost p, int range) {
        var area = new net.minecraft.world.phys.AABB(p.from).expandTowards(p.side, 24, p.side).inflate(range, 24, range);
        return !level.getEntitiesOfClass(com.ejemplo.rtscolony.army.SoldierEntity.class, area).isEmpty();
    }

    private void placeTargets(ServerLevel level, long id, Outpost p) {
        UUID[] ids = targets.computeIfAbsent(id, k -> new UUID[4]);
        double x = p.from.getX(), z = p.from.getZ(), mid = p.side / 2.0;
        double[][] spots = {{x + mid, z + 0.5}, {x + mid, z + p.side - 0.5}, {x + 0.5, z + mid},
                {x + p.side - 0.5, z + mid}};
        for (int i = 0; i < 4; i++) {
            if (ids[i] != null && level.getEntity(ids[i]) != null) continue;
            if (!level.isLoaded(BlockPos.containing(spots[i][0], p.from.getY(), spots[i][1]))) continue;
            InfestedTargetEntity target = RtsColony.INFESTED_TARGET.get().create(level);
            if (target == null) return;
            target.outpost = id;
            target.moveTo(spots[i][0], p.from.getY() + 1, spots[i][1], 0, 0);
            level.addFreshEntity(target);
            ids[i] = target.getUUID();
        }
    }

    boolean hit(ServerLevel level, RuinTargetEntity target, Entity attacker, float amount) {
        Outpost p = outposts.get(target.outpost);
        if (p == null || p.purged || !(attacker instanceof Player
                || attacker instanceof com.ejemplo.rtscolony.army.SoldierEntity)) return false;
        int before = p.hp;
        p.hp -= Math.max(1, Math.min(MAX_HIT, Math.round(amount)));
        setDirty();
        // Guardianes con el primer golpe y con cada octavo de vida.
        int step = p.maxHp / 8;
        if (before == p.maxHp || (before - 1) / step != (Math.max(1, p.hp) - 1) / step) {
            RandomSource random = level.getRandom();
            for (int i = 0; i < 2 + p.side / CELL; i++) {
                BlockPos spot = p.from.offset(random.nextInt(p.side + 2) - 1, 1, random.nextBoolean() ? -1 : p.side);
                if (level.isLoaded(spot)) Infected.rise(level, spot);
            }
        }
        if (p.hp <= 0) purge(level, target.outpost, p);
        return true;
    }

    private void purge(ServerLevel level, long id, Outpost p) {
        for (UUID uuid : targets.getOrDefault(id, new UUID[0])) {
            Entity e = uuid == null ? null : level.getEntity(uuid);
            if (e != null) e.discard();
        }
        targets.remove(id);
        setDirty();
        Plan plan = PLANS[p.plan];
        String blueprint = Colony.get(level).blueprint(plan.blueprint());
        if (plan.type() == null) {
            outposts.remove(id);
            level.removeBlock(p.from.offset(1, 2, 1), false);
            level.removeBlock(p.from.offset(1, 1, 1), false);
            say(level, "Caja de planos recuperada" + blueprint);
        } else {
            p.purged = true;
            say(level, plan.type().label + " purgado: selecciónalo para repararlo" + blueprint);
        }
    }

    /** La ruina purgada que empieza en esa esquina pasa a la colonia a cambio de recursos. */
    String repair(ServerLevel level, int x, int z) {
        Colony colony = Colony.get(level);
        for (var entry : outposts.entrySet()) {
            Outpost p = entry.getValue();
            if (p.from.getX() != x || p.from.getZ() != z || !p.purged) continue;
            Plan plan = PLANS[p.plan];
            if (colony.origin() == null || colony.usesArea(p.from, p.side)) return "Ese lote ya está ocupado";
            int wood = cost(plan.type().wood, plan.level()), stone = cost(plan.type().stone, plan.level());
            if (!colony.spend(wood, stone)) return "Necesitas " + wood + " de madera y " + stone + " de piedra";
            outposts.remove(entry.getKey());
            setDirty();
            colony.claim(level, plan.type(), p.from, plan.level());
            return "Reparando: " + plan.type().label;
        }
        return "Primero púrgalo con tropas";
    }

    private static int cost(int base, int level) {
        return Math.max(50, base * level);
    }

    private static String label(Outpost p) {
        BuildingType type = PLANS[p.plan].type();
        return type == null ? "caja de planos" : type.label + " " + PLANS[p.plan].level() + " infestado";
    }

    private static void say(ServerLevel level, String message) {
        for (ServerPlayer player : level.players()) player.sendSystemMessage(Component.literal(message));
    }
}
