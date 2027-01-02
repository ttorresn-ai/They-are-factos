package com.ejemplo.rtscolony.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;
import net.minecraft.world.level.levelgen.synth.NormalNoise;

/** Pinta cada chunk según FronteraField: pinos, maleza, roca, yacimientos, arena y estratos. */
public class FronteraDecor extends Feature<NoneFeatureConfiguration> {
    private static final ResourceKey<NormalNoise.NoiseParameters> SEED_NOISE = ResourceKey.create(
            Registries.NOISE, ResourceLocation.fromNamespaceAndPath("rtscolony", "frontera_semilla"));
    /** Separación de troncos: en la espesura hay más de 14 por módulo, así que no se puede limpiar. */
    private static final int THICKET_GRID = 3;
    private static final int WOODS_GRID = 6;
    /** Fracción de la espesura con follaje a la altura del cuerpo. 0 la deja transitable. */
    private static final float UNDERGROWTH = 0.65f;

    public FronteraDecor() {
        super(NoneFeatureConfiguration.CODEC);
    }

    public static long seed(net.minecraft.server.level.ServerLevel level) {
        return FronteraDensity.seedOf(level.getChunkSource().randomState().getOrCreateNoise(SEED_NOISE));
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        WorldGenLevel level = context.level();
        long seed = seed(level.getLevel());
        FronteraField field = new FronteraField(seed);
        int x0 = context.origin().getX() & ~15, z0 = context.origin().getZ() & ~15;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int surface = FronteraField.GROUND - 1;
        var lote = FronteraCiudad.lote(field, seed, x0 >> 4, z0 >> 4);
        if (lote.tipo() != FronteraCiudad.Tipo.NADA) { // chunk urbano: sin maleza
            FronteraEdificios.construir(level, x0, z0, lote);
            return true;
        }
        for (int x = x0; x < x0 + 16; x++) {
            for (int z = z0; z < z0 + 16; z++) {
                FronteraField.Column c = field.column(x, z);
                RandomSource r = RandomSource.create(seed ^ (x * 341873128712L + z * 132897987541L));
                switch (c.zone()) {
                    case PLAIN -> {
                        if (r.nextFloat() < 0.07f) plant(level, p.set(x, surface + 1, z), Blocks.SHORT_GRASS);
                        else if (r.nextFloat() < 0.004f) plant(level, p.set(x, surface + 1, z), Blocks.OXEYE_DAISY);
                    }
                    case WOODS -> {
                        if (isTrunk(seed, x, z, WOODS_GRID) && r.nextFloat() < 0.45f + 0.55f * c.core()) {
                            pine(level, x, z, 5 + r.nextInt(4));
                        } else if (r.nextFloat() < 0.08f) {
                            plant(level, p.set(x, surface + 1, z), Blocks.FERN);
                        }
                    }
                    case THICKET -> {
                        if (isTrunk(seed, x, z, THICKET_GRID)) {
                            pine(level, x, z, 7 + r.nextInt(6));
                        } else if (r.nextFloat() < UNDERGROWTH) {
                            leaf(level, p.set(x, surface + 1, z));
                            leaf(level, p.set(x, surface + 2, z));
                        }
                    }
                    case ROCK -> {
                        float k = r.nextFloat();
                        BlockState rock = (k < 0.6f ? Blocks.STONE : k < 0.85f ? Blocks.ANDESITE : Blocks.COBBLESTONE)
                                .defaultBlockState();
                        level.setBlock(p.set(x, surface, z), rock, 2);
                        level.setBlock(p.set(x, surface - 1, z), Blocks.STONE.defaultBlockState(), 2);
                    }
                    case DEPOSIT -> {
                        Block ore = switch (c.ore()) {
                            case IRON -> Blocks.IRON_ORE;
                            case COAL -> Blocks.COAL_ORE;
                            case COPPER -> Blocks.COPPER_ORE;
                            case GOLD -> Blocks.GOLD_ORE;
                            case DIAMOND -> Blocks.DIAMOND_ORE;
                            case NONE -> Blocks.STONE;
                        };
                        for (int y = surface; y > surface - 3; y--) {
                            level.setBlock(p.set(x, y, z),
                                    (r.nextFloat() < 0.65f ? ore : Blocks.STONE).defaultBlockState(), 2);
                        }
                    }
                    case SHORE -> level.setBlock(p.set(x, surface, z), Blocks.SAND.defaultBlockState(), 2);
                    case WATER -> {
                        int floor = (int) Math.ceil(c.height()) - 1;
                        level.setBlock(p.set(x, floor, z),
                                (r.nextFloat() < 0.7f ? Blocks.SAND : Blocks.GRAVEL).defaultBlockState(), 2);
                    }
                    case CLIFF -> cliff(level, p, x, z, (int) Math.ceil(c.height()) - 1, seed, r);
                }
                Block rare = com.ejemplo.rtscolony.Industria.depositBlock(FronteraZonas.deposit(field, seed, x, z));
                if (rare != null) {
                    level.setBlock(p.set(x, surface, z), rare.defaultBlockState(), 2);
                    level.setBlock(p.set(x, surface + 1, z), Blocks.AIR.defaultBlockState(), 2);
                }
            }
        }
        return true;
    }

    /** Estratos en las paredes y pinos sueltos en la cima. */
    private static void cliff(WorldGenLevel level, BlockPos.MutableBlockPos p, int x, int z, int top, long seed,
                              RandomSource r) {
        for (int y = FronteraField.GROUND; y < top - 2; y++) {
            int band = Math.floorMod(y + (x >> 3) + (z >> 3), 9);
            if (band < 2 && level.getBlockState(p.set(x, y, z)).is(Blocks.STONE)) {
                level.setBlock(p, Blocks.ANDESITE.defaultBlockState(), 2);
            } else if (band == 5 && r.nextFloat() < 0.5f && level.getBlockState(p.set(x, y, z)).is(Blocks.STONE)) {
                level.setBlock(p, Blocks.TUFF.defaultBlockState(), 2);
            }
        }
        if (isTrunk(seed, x, z, 5) && r.nextFloat() < 0.35f) pine(level, x, z, 4 + r.nextInt(4));
    }

    /** Un punto al azar por casilla de grid x grid. */
    private static boolean isTrunk(long seed, int x, int z, int grid) {
        int gx = Math.floorDiv(x, grid), gz = Math.floorDiv(z, grid);
        RandomSource r = RandomSource.create(seed ^ (gx * 668265263L + gz * 2147483647L * 31 + grid));
        return x == gx * grid + r.nextInt(grid - 1) && z == gz * grid + r.nextInt(grid - 1);
    }

    private static void plant(WorldGenLevel level, BlockPos p, Block block) {
        if (level.isEmptyBlock(p) && level.getBlockState(p.below()).is(Blocks.GRASS_BLOCK)) {
            level.setBlock(p, block.defaultBlockState(), 2);
        }
    }

    private static void leaf(WorldGenLevel level, BlockPos p) {
        if (level.isEmptyBlock(p)) {
            level.setBlock(p, Blocks.SPRUCE_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true), 2);
        }
    }

    private static void pine(WorldGenLevel level, int x, int z, int height) {
        // La cima real: en los acantilados el suelo está más alto.
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, FronteraField.GROUND, z);
        while (p.getY() < 120 && (level.getBlockState(p).is(BlockTags.BASE_STONE_OVERWORLD)
                || level.getBlockState(p).is(BlockTags.DIRT))) {
            p.move(0, 1, 0);
        }
        int base = p.getY();
        if (!level.getBlockState(p.set(x, base - 1, z)).is(BlockTags.DIRT)) return;
        level.setBlock(p, Blocks.DIRT.defaultBlockState(), 2);
        for (int i = 0; i < height; i++) {
            level.setBlock(p.set(x, base + i, z), Blocks.SPRUCE_LOG.defaultBlockState(), 2);
        }
        for (int i = 2; i <= height; i++) {
            int radius = i == height ? 0 : (height - i) % 2 == 0 ? 1 : 2;
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (Math.abs(dx) + Math.abs(dz) > radius + (radius > 1 ? 1 : 0)) continue;
                    leaf(level, p.set(x + dx, base + i, z + dz));
                }
            }
        }
        leaf(level, p.set(x, base + height, z));
        leaf(level, p.set(x, base + height + 1, z));
    }
}
