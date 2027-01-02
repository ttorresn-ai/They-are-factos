package com.ejemplo.rtscolony.worldgen;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LadderBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/** Levanta el lote de un chunk. Nunca escribe fuera de sus 16x16. */
final class FronteraEdificios {
    private final WorldGenLevel level;
    private final int x0, z0, y0 = FronteraField.GROUND - 1;
    private final RandomSource random;
    private final BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();

    private FronteraEdificios(WorldGenLevel level, int x0, int z0, long variante) {
        this.level = level;
        this.x0 = x0;
        this.z0 = z0;
        this.random = RandomSource.create(variante);
    }

    static void construir(WorldGenLevel level, int x0, int z0, FronteraCiudad.Lote lote) {
        FronteraEdificios e = new FronteraEdificios(level, x0, z0, lote.variante());
        switch (lote.tipo()) {
            case CALLE -> e.calle();
            case CASA -> e.casa();
            case DEPARTAMENTOS -> e.torre(lote.pisos(), Blocks.BRICKS, Blocks.GLASS);
            case RASCACIELOS -> e.torre(lote.pisos(), e.random.nextBoolean() ? Blocks.LIGHT_GRAY_CONCRETE
                    : Blocks.CYAN_TERRACOTTA, Blocks.LIGHT_BLUE_STAINED_GLASS);
            case SUPERMERCADO -> e.nave(Blocks.WHITE_CONCRETE, Blocks.RED_CONCRETE, true);
            case ALMACEN -> e.nave(Blocks.STONE_BRICKS, Blocks.GRAY_CONCRETE, false);
            case GASOLINERA -> e.gasolinera();
            case HOSPITAL -> {
                e.torre(lote.pisos(), Blocks.WHITE_CONCRETE, Blocks.GLASS);
                e.fill(7, 5, 14, 8, 10, 14, Blocks.RED_CONCRETE);
                e.fill(5, 7, 14, 10, 8, 14, Blocks.RED_CONCRETE);
            }
            case COMISARIA -> {
                e.torre(lote.pisos(), Blocks.STONE_BRICKS, Blocks.IRON_BARS);
                e.fill(1, 5, 14, 14, 5, 14, Blocks.BLUE_CONCRETE);
            }
            case NADA -> {}
        }
        if (lote.tipo() != FronteraCiudad.Tipo.NADA) e.apocalipsis(lote);
    }

    /** Maleza en todo; en los distritos en ruinas, además, derrumbes y escombros. */
    private void apocalipsis(FronteraCiudad.Lote lote) {
        boolean calle = lote.tipo() == FronteraCiudad.Tipo.CALLE;
        if (calle) {
            for (int i = 0; i < (lote.ruinas() ? 45 : 15); i++) {
                set(random.nextInt(16), 0, random.nextInt(16), (random.nextBoolean() ? Blocks.COARSE_DIRT
                        : Blocks.MOSSY_COBBLESTONE).defaultBlockState());
            }
        } else if (lote.ruinas()) {
            int top = switch (lote.tipo()) {
                case RASCACIELOS, DEPARTAMENTOS, HOSPITAL, COMISARIA -> lote.pisos() * 4 + 1;
                case CASA -> 9;
                default -> 6;
            };
            if (top > 12) { // los altos pierden la parte de arriba en diagonal
                int corte = top / 2 + random.nextInt(top / 4);
                boolean porX = random.nextBoolean();
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        int desde = corte + (porX ? x : z) / 2 + random.nextInt(3);
                        for (int y = desde; y <= top; y++) set(x, y, z, Blocks.AIR.defaultBlockState());
                    }
                }
            } else { // los bajos, boquetes en el techo
                for (int i = 0; i < 4; i++) {
                    int x = 3 + random.nextInt(9), z = 3 + random.nextInt(9);
                    fill(x, 5, z, x + 1, top, z + 1, Blocks.AIR);
                }
            }
            for (int i = 0; i < 40; i++) {
                int x = random.nextInt(16), z = random.nextInt(16);
                if (level.isEmptyBlock(p.set(x0 + x, y0 + 1, z0 + z))) {
                    set(x, 1, z, (random.nextBoolean() ? Blocks.GRAVEL : Blocks.COBBLESTONE_SLAB)
                            .defaultBlockState());
                }
            }
        }
        BlockState hojas = Blocks.OAK_LEAVES.defaultBlockState().setValue(LeavesBlock.PERSISTENT, true);
        for (int i = 0; i < (calle ? 10 : 70); i++) {
            int x = random.nextInt(16), z = random.nextInt(16), y = 1 + random.nextInt(calle ? 1 : 6);
            if (!level.isEmptyBlock(p.set(x0 + x, y0 + y, z0 + z))) continue;
            if (y == 1 && !level.isEmptyBlock(p.set(x0 + x, y0, z0 + z))) {
                set(x, y, z, Blocks.MOSS_CARPET.defaultBlockState());
            } else if (x == 0 || x == 15 || z == 0 || z == 15) {
                set(x, y, z, hojas);
            }
        }
    }

    private void set(int x, int y, int z, BlockState state) {
        level.setBlock(p.set(x0 + x, y0 + y, z0 + z), state, 2);
    }

    private void fill(int x1, int y1, int z1, int x2, int y2, int z2, Block block) {
        for (int x = x1; x <= x2; x++) {
            for (int y = y1; y <= y2; y++) {
                for (int z = z1; z <= z2; z++) set(x, y, z, block.defaultBlockState());
            }
        }
    }

    /** Paredes de un rectángulo; en las esquinas y cada 4 bloques va pilar, el resto ventana. */
    private void muros(int a, int b, int y1, int y2, Block wall, Block glass) {
        for (int y = y1; y <= y2; y++) {
            for (int i = a; i <= b; i++) {
                boolean window = y > y1 && y < y2 && (i - a) % 4 != 0 && i != b;
                Block m = window ? glass : wall;
                for (int[] at : new int[][] {{i, a}, {i, b}, {a, i}, {b, i}}) {
                    if (window && random.nextFloat() < 0.18f) set(at[0], y, at[1], Blocks.AIR.defaultBlockState());
                    else set(at[0], y, at[1], m.defaultBlockState());
                }
            }
        }
    }

    private void puerta(int z) {
        fill(7, 1, z, 8, 3, z, Blocks.AIR);
    }

    private void calle() {
        fill(0, 0, 0, 15, 0, 15, Blocks.GRAY_CONCRETE);
        boolean alongZ = Math.floorMod(x0 >> 4, 4) == 0, alongX = Math.floorMod(z0 >> 4, 4) == 0;
        for (int i = 1; i < 16; i += 4) {
            if (alongZ && !alongX) fill(7, 0, i, 7, 0, i + 1, Blocks.YELLOW_CONCRETE);
            if (alongX && !alongZ) fill(i, 0, 7, i + 1, 0, 7, Blocks.YELLOW_CONCRETE);
        }
        if (random.nextInt(5) == 0) { // coche abandonado
            Block paint = random.nextBoolean() ? Blocks.RED_TERRACOTTA : Blocks.BLUE_TERRACOTTA;
            fill(3, 1, 3, 4, 1, 6, paint);
            fill(3, 2, 4, 4, 2, 5, Blocks.TINTED_GLASS);
        }
    }

    private void torre(int pisos, Block wall, Block glass) {
        fill(1, 0, 1, 14, 0, 14, Blocks.SMOOTH_STONE);
        for (int f = 0; f < pisos; f++) {
            int y = f * 4;
            muros(1, 14, y + 1, y + 3, wall, glass);
            fill(1, y + 4, 1, 14, y + 4, 14, Blocks.SMOOTH_STONE);
            for (int i = 0; i < 5; i++) {
                set(3 + random.nextInt(10), y + 1, 3 + random.nextInt(10),
                        (random.nextBoolean() ? Blocks.BOOKSHELF : Blocks.COBWEB).defaultBlockState());
            }
        }
        // Escalera de mano pegada a una columna maciza.
        for (int y = 1; y <= pisos * 4; y++) {
            set(1, y, 7, wall.defaultBlockState());
            set(2, y, 7, Blocks.LADDER.defaultBlockState().setValue(LadderBlock.FACING, Direction.EAST));
        }
        muros(1, 14, pisos * 4 + 1, pisos * 4 + 1, wall, wall); // antepecho
        puerta(14);
    }

    private void casa() {
        Block wall = random.nextBoolean() ? Blocks.OAK_PLANKS : Blocks.WHITE_TERRACOTTA;
        fill(3, 0, 3, 12, 0, 12, Blocks.SPRUCE_PLANKS);
        muros(3, 12, 1, 4, wall, Blocks.GLASS);
        for (int i = 0; i < 5; i++) fill(2 + i, 5 + i, 2, 13 - i, 5 + i, 13, Blocks.DARK_OAK_PLANKS);
        set(4, 1, 4, Blocks.CRAFTING_TABLE.defaultBlockState());
        set(11, 1, 4, Blocks.FURNACE.defaultBlockState());
        set(4, 1, 11, Blocks.BOOKSHELF.defaultBlockState());
        puerta(12);
    }

    private void nave(Block wall, Block trim, boolean shelves) {
        fill(1, 0, 1, 14, 0, 14, Blocks.POLISHED_ANDESITE);
        muros(1, 14, 1, 4, wall, shelves ? Blocks.GLASS : wall);
        muros(1, 14, 5, 5, trim, trim);
        fill(1, 6, 1, 14, 6, 14, Blocks.SMOOTH_STONE);
        for (int x = 3; x <= 12; x += 3) {
            if (shelves) fill(x, 1, 3, x, 2, 10, Blocks.BOOKSHELF);
            else fill(x, 1, 3, x, 1 + random.nextInt(3), 10, Blocks.BARREL);
        }
        puerta(14);
    }

    private void gasolinera() {
        fill(0, 0, 0, 15, 0, 15, Blocks.GRAY_CONCRETE);
        muros(2, 6, 1, 4, Blocks.WHITE_CONCRETE, Blocks.GLASS);
        fill(2, 5, 2, 6, 5, 6, Blocks.RED_CONCRETE);
        fill(4, 1, 6, 4, 2, 6, Blocks.AIR);
        for (int x : new int[] {3, 13}) fill(x, 1, 9, x, 5, 9, Blocks.IRON_BLOCK);
        fill(2, 6, 7, 14, 6, 12, Blocks.WHITE_CONCRETE);
        for (int x : new int[] {6, 10}) {
            set(x, 1, 9, Blocks.RED_CONCRETE.defaultBlockState());
            set(x, 2, 9, Blocks.REDSTONE_LAMP.defaultBlockState());
        }
        fill(11, 1, 2, 13, 2, 4, Blocks.RED_TERRACOTTA); // depósitos de combustible
    }
}
