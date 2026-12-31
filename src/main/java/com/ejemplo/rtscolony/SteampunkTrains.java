package com.ejemplo.rtscolony;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

/**
 * Trenes Steampunk modulares sobre tramos rectos de vía (15x15).
 * Ocupan across = 5..9 y y = 2..8 para no tocar la vía (y = 1), las farolas (across = 3, 11)
 * ni el andén de la estación (across = 10..13).
 */
final class SteampunkTrains {
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;

    private SteampunkTrains() {}

    static void build(ServerLevel level, BlockPos from, boolean alongZ, BuildingType type) {
        clearSpace(level, from, alongZ);
        switch (type) {
            case LOCOMOTIVE -> buildLocomotive(level, from, alongZ);
            case TENDER -> buildTender(level, from, alongZ);
            case CAR_PASSENGER -> buildPassenger(level, from, alongZ);
            case CAR_CARGO -> buildCargo(level, from, alongZ);
            case CAR_TANK -> buildTank(level, from, alongZ);
            case CAR_ARMORED -> buildArmored(level, from, alongZ);
            case CAR_TURRET -> buildTurretCar(level, from, alongZ);
            case CAR_MISSILE -> buildMissileCar(level, from, alongZ);
            default -> {}
        }
    }

    static void clear(ServerLevel level, BlockPos from, boolean alongZ) {
        for (int a = 0; a < BuildingType.CELL; a++) {
            for (int w = 5; w <= 9; w++) {
                for (int y = 8; y >= 2; y--) {
                    Blast.remove(level, at(from, a, w, y, alongZ));
                }
            }
        }
        Blast.explode(level, at(from, 7, 7, 3, alongZ), Blocks.COPPER_BLOCK.defaultBlockState());
    }

    private static void clearSpace(ServerLevel level, BlockPos from, boolean alongZ) {
        BlockState air = Blocks.AIR.defaultBlockState();
        for (int a = 0; a < BuildingType.CELL; a++) {
            for (int w = 5; w <= 9; w++) {
                for (int y = 2; y <= 8; y++) {
                    level.setBlock(at(from, a, w, y, alongZ), air, FLAGS);
                }
            }
        }
    }

    /** Chasis común de vagón con topes/acoples en los extremos (a=0 y a=14) y bogies en a=3 y a=11. */
    private static void chassis(ServerLevel level, BlockPos from, boolean alongZ, boolean frontCoupler, boolean rearCoupler) {
        BlockState railCasing = block("create", "railway_casing", Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        BlockState iron = block("create", "industrial_iron_block", Blocks.DEEPSLATE_TILES).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.RAW_GOLD_BLOCK).defaultBlockState();
        BlockState slab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        BlockState anvil = with(Blocks.ANVIL.defaultBlockState(), "facing", alongZ ? "north" : "west");
        BlockState chain = with(Blocks.CHAIN.defaultBlockState(), "axis", alongZ ? "z" : "x");

        // Plataforma base (a = 1..13, w = 5..9, y = 2)
        for (int a = 1; a <= 13; a++) {
            for (int w = 5; w <= 9; w++) {
                boolean bogie = (a == 3 || a == 4 || a == 10 || a == 11) && (w == 5 || w == 9);
                boolean rim = (w == 5 || w == 9);
                BlockState s = bogie ? iron : rim ? railCasing : Blocks.DARK_OAK_PLANKS.defaultBlockState();
                level.setBlock(at(from, a, w, 2, alongZ), s, FLAGS);
            }
        }
        // Detalles de latón en los ejes de rueda
        for (int a : new int[] {3, 11}) {
            level.setBlock(at(from, a, 5, 2, alongZ), brass, FLAGS);
            level.setBlock(at(from, a, 9, 2, alongZ), brass, FLAGS);
        }
        // Acoples frontales y traseros
        if (frontCoupler) {
            level.setBlock(at(from, 0, 6, 2, alongZ), slab, FLAGS);
            level.setBlock(at(from, 0, 7, 2, alongZ), chain, FLAGS);
            level.setBlock(at(from, 0, 8, 2, alongZ), slab, FLAGS);
        }
        if (rearCoupler) {
            level.setBlock(at(from, 14, 6, 2, alongZ), slab, FLAGS);
            level.setBlock(at(from, 14, 7, 2, alongZ), chain, FLAGS);
            level.setBlock(at(from, 14, 8, 2, alongZ), slab, FLAGS);
        } else {
            level.setBlock(at(from, 14, 7, 2, alongZ), anvil, FLAGS);
        }
    }

    // ---------- 1. LOCOMOTORA STEAMPUNK ----------
    private static void buildLocomotive(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, false, true);

        BlockState copper = block("create", "copper_casing", Blocks.CUT_COPPER).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        BlockState iron = block("create", "industrial_iron_block", Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        BlockState darkOak = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState glass = block("create", "framed_glass", Blocks.TINTED_GLASS).defaultBlockState();
        BlockState frontStair = with(Blocks.DEEPSLATE_BRICK_STAIRS.defaultBlockState(), "facing", alongZ ? "south" : "east");
        BlockState lampFront = lamp("createdeco", "yellow_andesite_lamp", alongZ ? "north" : "west");
        BlockState lampDown = lamp("createdeco", "yellow_andesite_lamp", "down");

        // Quitapiedras (cowcatcher) frontal en a = 0
        for (int w = 5; w <= 9; w++) {
            level.setBlock(at(from, 0, w, 2, alongZ), frontStair, FLAGS);
        }
        level.setBlock(at(from, 1, 7, 3, alongZ), iron, FLAGS);
        level.setBlock(at(from, 0, 7, 4, alongZ), lampFront, FLAGS);

        // Caldera cilíndrica de cobre y latón (a = 2..8)
        for (int a = 2; a <= 8; a++) {
            boolean band = (a == 2 || a == 5 || a == 8);
            BlockState shell = band ? brass : copper;
            for (int w = 6; w <= 8; w++) {
                level.setBlock(at(from, a, w, 3, alongZ), iron, FLAGS);
                level.setBlock(at(from, a, w, 4, alongZ), shell, FLAGS);
                level.setBlock(at(from, a, w, 5, alongZ), w == 7 ? shell : Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState(), FLAGS);
            }
            // Pasarela lateral de latón/hierro
            level.setBlock(at(from, a, 5, 3, alongZ), Blocks.IRON_TRAPDOOR.defaultBlockState(), FLAGS);
            level.setBlock(at(from, a, 9, 3, alongZ), Blocks.IRON_TRAPDOOR.defaultBlockState(), FLAGS);
        }

        // Chimenea humeante (a = 3, w = 7, y = 6..8) con fogata real dentro
        level.setBlock(at(from, 3, 7, 6, alongZ), iron, FLAGS);
        level.setBlock(at(from, 3, 7, 7, alongZ), Blocks.CAMPFIRE.defaultBlockState(), FLAGS);
        level.setBlock(at(from, 3, 7, 8, alongZ), Blocks.DEEPSLATE_BRICK_WALL.defaultBlockState(), FLAGS);

        // Silbato de vapor y domo de latón (a = 6, w = 7)
        BlockState whistle = block("create", "steam_whistle", Blocks.LIGHTNING_ROD).defaultBlockState();
        level.setBlock(at(from, 6, 7, 6, alongZ), whistle, FLAGS);
        level.setBlock(at(from, 6, 7, 7, alongZ), Blocks.LIGHTNING_ROD.defaultBlockState(), FLAGS);

        // Cabina del maquinista (a = 9..13, w = 5..9, y = 3..6)
        for (int a = 9; a <= 13; a++) {
            for (int w = 5; w <= 9; w++) {
                boolean edgeA = (a == 9 || a == 13);
                boolean edgeW = (w == 5 || w == 9);
                if (edgeA || edgeW) {
                    level.setBlock(at(from, a, w, 3, alongZ), (edgeA && edgeW) ? brass : darkOak, FLAGS);
                    boolean window = (a == 11 && edgeW) || (a == 9 && w >= 6 && w <= 8);
                    boolean doorGap = (a == 13 && w == 7);
                    level.setBlock(at(from, a, w, 4, alongZ), doorGap ? Blocks.AIR.defaultBlockState()
                            : window ? glass : (edgeA && edgeW ? brass : darkOak), FLAGS);
                    level.setBlock(at(from, a, w, 5, alongZ), doorGap ? Blocks.AIR.defaultBlockState() : brass, FLAGS);
                }
                // Techo abovedado de cobre y roble oscuro
                BlockState roof = (w == 5 || w == 9) ? Blocks.DARK_OAK_SLAB.defaultBlockState() : copper;
                level.setBlock(at(from, a, w, 6, alongZ), roof, FLAGS);
            }
        }
        // Controles de Create, asiento y luz interior de cabina
        BlockState controls = with(block("create", "controls", Blocks.LEVER).defaultBlockState(),
                "facing", alongZ ? "south" : "east");
        level.setBlock(at(from, 10, 7, 3, alongZ), controls, FLAGS);
        level.setBlock(at(from, 11, 7, 3, alongZ),
                with(block("handcrafted", "spruce_chair", Blocks.OAK_STAIRS).defaultBlockState(),
                        "facing", alongZ ? "north" : "west"), FLAGS);
        level.setBlock(at(from, 11, 7, 5, alongZ), lampDown, FLAGS);
    }

    // ---------- 2. TÉNDER CARBONERO Y AGUA ----------
    private static void buildTender(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);

        BlockState iron = block("create", "industrial_iron_block", Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        BlockState copper = block("create", "copper_casing", Blocks.CUT_COPPER).defaultBlockState();
        BlockState fence = block("createdeco", "andesite_mesh_fence", Blocks.IRON_BARS).defaultBlockState();
        BlockState lampBack = lamp("createdeco", "yellow_andesite_lamp", alongZ ? "south" : "east");

        for (int a = 1; a <= 13; a++) {
            for (int w = 5; w <= 9; w++) {
                boolean edge = (a == 1 || a == 13 || w == 5 || w == 9);
                if (edge) {
                    boolean corner = (a == 1 || a == 13) && (w == 5 || w == 9);
                    level.setBlock(at(from, a, w, 3, alongZ), corner ? brass : iron, FLAGS);
                    level.setBlock(at(from, a, w, 4, alongZ), corner ? brass : (a >= 10 ? copper : iron), FLAGS);
                    if (a >= 2 && a <= 12 && (w == 5 || w == 9)) {
                        level.setBlock(at(from, a, w, 5, alongZ), fence, FLAGS);
                    }
                } else {
                    // Carbón apilado delante (a = 2..9), tanque de agua detrás (a = 10..12)
                    if (a <= 9) {
                        level.setBlock(at(from, a, w, 3, alongZ), Blocks.COAL_BLOCK.defaultBlockState(), FLAGS);
                        level.setBlock(at(from, a, w, 4, alongZ), Blocks.COAL_BLOCK.defaultBlockState(), FLAGS);
                        if (w == 7 && a >= 3 && a <= 8) {
                            level.setBlock(at(from, a, w, 5, alongZ), Blocks.COAL_BLOCK.defaultBlockState(), FLAGS);
                        }
                    } else {
                        level.setBlock(at(from, a, w, 3, alongZ), copper, FLAGS);
                        level.setBlock(at(from, a, w, 4, alongZ), copper, FLAGS);
                    }
                }
            }
        }
        level.setBlock(at(from, 13, 7, 5, alongZ), lampBack, FLAGS);
    }

    // ---------- 3. VAGÓN DE PASAJEROS VICTORIANO ----------
    private static void buildPassenger(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);

        BlockState darkOak = Blocks.DARK_OAK_PLANKS.defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        BlockState copperSlab = Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState();
        BlockState glass = block("create", "framed_glass", Blocks.YELLOW_STAINED_GLASS).defaultBlockState();
        BlockState lampDown = lamp("createdeco", "yellow_andesite_lamp", "down");
        BlockState seatL = with(block("handcrafted", "spruce_chair", Blocks.SPRUCE_STAIRS).defaultBlockState(),
                "facing", alongZ ? "east" : "south");
        BlockState seatR = with(block("handcrafted", "spruce_chair", Blocks.SPRUCE_STAIRS).defaultBlockState(),
                "facing", alongZ ? "west" : "north");

        for (int a = 1; a <= 13; a++) {
            for (int w = 5; w <= 9; w++) {
                boolean endWall = (a == 1 || a == 13);
                boolean sideWall = (w == 5 || w == 9);
                boolean door = endWall && w == 7;
                if (endWall || sideWall) {
                    boolean pillar = (a == 1 || a == 4 || a == 7 || a == 10 || a == 13) && sideWall;
                    level.setBlock(at(from, a, w, 3, alongZ), door ? Blocks.AIR.defaultBlockState()
                            : pillar ? brass : darkOak, FLAGS);
                    level.setBlock(at(from, a, w, 4, alongZ), door ? Blocks.AIR.defaultBlockState()
                            : (sideWall && !pillar) ? glass : darkOak, FLAGS);
                    level.setBlock(at(from, a, w, 5, alongZ), door ? brass : darkOak, FLAGS);
                } else {
                    // Alfombra roja en el pasillo central
                    if (w == 7) {
                        level.setBlock(at(from, a, w, 3, alongZ), Blocks.RED_CARPET.defaultBlockState(), FLAGS);
                    }
                }
                // Techo abovedado Steampunk
                if (sideWall) {
                    level.setBlock(at(from, a, w, 6, alongZ), Blocks.DARK_OAK_SLAB.defaultBlockState(), FLAGS);
                } else {
                    level.setBlock(at(from, a, w, 6, alongZ), darkOak, FLAGS);
                    if (w == 7) {
                        level.setBlock(at(from, a, w, 7, alongZ), copperSlab, FLAGS);
                    }
                }
            }
        }
        // Asientos, mesas y lámparas interiores
        for (int a : new int[] {3, 5, 9, 11}) {
            level.setBlock(at(from, a, 6, 3, alongZ), seatL, FLAGS);
            level.setBlock(at(from, a, 8, 3, alongZ), seatR, FLAGS);
        }
        for (int a : new int[] {4, 10}) {
            level.setBlock(at(from, a, 7, 5, alongZ), lampDown, FLAGS);
        }
        level.setBlock(at(from, 7, 6, 3, alongZ), block("handcrafted", "spruce_side_table", Blocks.OAK_FENCE).defaultBlockState(), FLAGS);
        level.setBlock(at(from, 7, 6, 4, alongZ),
                with(block("supplementaries", "candle_holder", Blocks.LANTERN).defaultBlockState(), "lit", "true"), FLAGS);
    }

    // ---------- 4. VAGÓN DE CARGA LOGÍSTICO (CREATE VAULT + PSI) ----------
    private static void buildCargo(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);

        BlockState vault = block("create", "item_vault", Blocks.BARREL).defaultBlockState();
        BlockState psi = block("create", "portable_storage_interface", Blocks.HOPPER).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        BlockState fence = block("createdeco", "andesite_mesh_fence", Blocks.IRON_BARS).defaultBlockState();
        BlockState sack = block("supplementaries", "sack", Blocks.BARREL).defaultBlockState();

        // Bóveda de carga Create 3x2x7 en el centro (a = 3..9, w = 6..8, y = 3..4)
        for (int a = 3; a <= 9; a++) {
            for (int w = 6; w <= 8; w++) {
                level.setBlock(at(from, a, w, 3, alongZ), vault, FLAGS);
                level.setBlock(at(from, a, w, 4, alongZ), vault, FLAGS);
            }
        }
        // Interfaz de almacenamiento portátil mirando hacia el andén (w = 9) y lado opuesto (w = 5)
        level.setBlock(at(from, 6, 9, 3, alongZ), with(psi, "facing", alongZ ? "east" : "south"), FLAGS);
        level.setBlock(at(from, 6, 5, 3, alongZ), with(psi, "facing", alongZ ? "west" : "north"), FLAGS);

        // Barandillas metálicas y sacos/barriles en los extremos
        for (int a = 1; a <= 13; a++) {
            if (a == 6) continue;
            level.setBlock(at(from, a, 5, 3, alongZ), (a == 1 || a == 13) ? brass : fence, FLAGS);
            level.setBlock(at(from, a, 9, 3, alongZ), (a == 1 || a == 13) ? brass : fence, FLAGS);
        }
        for (int w = 6; w <= 8; w++) {
            level.setBlock(at(from, 2, w, 3, alongZ), Blocks.BARREL.defaultBlockState(), FLAGS);
            level.setBlock(at(from, 11, w, 3, alongZ), sack, FLAGS);
            level.setBlock(at(from, 12, w, 3, alongZ), Blocks.BARREL.defaultBlockState(), FLAGS);
        }
        level.setBlock(at(from, 1, 7, 4, alongZ), lamp("createdeco", "yellow_industrial_iron_lamp", "up"), FLAGS);
        level.setBlock(at(from, 13, 7, 4, alongZ), lamp("createdeco", "yellow_industrial_iron_lamp", "up"), FLAGS);
    }

    // ---------- 5. VAGÓN CISTERNA DE COBRE Y LATÓN ----------
    private static void buildTank(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);

        BlockState tank = block("create", "fluid_tank", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        BlockState copper = block("create", "copper_casing", Blocks.CUT_COPPER).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_OXIDIZED_COPPER).defaultBlockState();
        BlockState fence = block("createdeco", "andesite_mesh_fence", Blocks.IRON_BARS).defaultBlockState();

        // Dos tanques cilíndricos de fluidos (a = 2..5 y a = 9..12) + cuerpo central de cobre (a = 6..8)
        for (int a = 2; a <= 12; a++) {
            boolean band = (a == 2 || a == 6 || a == 8 || a == 12);
            for (int w = 6; w <= 8; w++) {
                BlockState body = band ? brass : (a == 7 ? copper : tank);
                level.setBlock(at(from, a, w, 3, alongZ), body, FLAGS);
                level.setBlock(at(from, a, w, 4, alongZ), body, FLAGS);
                level.setBlock(at(from, a, w, 5, alongZ), w == 7 ? body : Blocks.WAXED_CUT_COPPER_SLAB.defaultBlockState(), FLAGS);
            }
            // Pasarelas de inspección laterales
            level.setBlock(at(from, a, 5, 3, alongZ), fence, FLAGS);
            level.setBlock(at(from, a, 9, 3, alongZ), fence, FLAGS);
        }
        // Pasarela superior y válvulas
        for (int a = 3; a <= 11; a++) {
            level.setBlock(at(from, a, 7, 6, alongZ), Blocks.IRON_TRAPDOOR.defaultBlockState(), FLAGS);
        }
        level.setBlock(at(from, 7, 7, 6, alongZ), brass, FLAGS);
        level.setBlock(at(from, 7, 7, 7, alongZ), Blocks.LIGHTNING_ROD.defaultBlockState(), FLAGS);
        level.setBlock(at(from, 1, 7, 3, alongZ), lamp("createdeco", "yellow_industrial_iron_lamp", "up"), FLAGS);
        level.setBlock(at(from, 13, 7, 3, alongZ), lamp("createdeco", "yellow_industrial_iron_lamp", "up"), FLAGS);
    }

    // ---------- 6. VAGÓN BLINDADO / TORRETA DEFENSIVA ----------
    private static void buildArmored(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);

        BlockState iron = block("create", "industrial_iron_block", Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        BlockState bars = Blocks.IRON_BARS.defaultBlockState();
        BlockState slab = Blocks.DEEPSLATE_TILE_SLAB.defaultBlockState();
        BlockState lampDown = lamp("createdeco", "yellow_industrial_iron_lamp", "down");

        // Casco blindado con troneras laterales
        for (int a = 1; a <= 13; a++) {
            for (int w = 5; w <= 9; w++) {
                boolean endWall = (a == 1 || a == 13);
                boolean sideWall = (w == 5 || w == 9);
                boolean door = endWall && w == 7;
                if (endWall || sideWall) {
                    boolean slit = sideWall && (a == 3 || a == 5 || a == 9 || a == 11);
                    level.setBlock(at(from, a, w, 3, alongZ), door ? Blocks.AIR.defaultBlockState() : iron, FLAGS);
                    level.setBlock(at(from, a, w, 4, alongZ), door ? Blocks.AIR.defaultBlockState()
                            : slit ? bars : ((a == 1 || a == 7 || a == 13) ? brass : iron), FLAGS);
                    level.setBlock(at(from, a, w, 5, alongZ), iron, FLAGS);
                }
                level.setBlock(at(from, a, w, 6, alongZ), (a >= 5 && a <= 9 && w >= 6 && w <= 8) ? iron : slab, FLAGS);
            }
        }
        // Torreta Steampunk superior en el centro (a = 5..9, w = 6..8, y = 7..8)
        for (int a = 5; a <= 9; a++) {
            for (int w = 6; w <= 8; w++) {
                boolean rim = (a == 5 || a == 9 || w == 6 || w == 8);
                if (rim) {
                    level.setBlock(at(from, a, w, 7, alongZ), (a == 7 || w == 7) ? brass : iron, FLAGS);
                }
            }
        }
        // Cañón decorativo apuntando al frente (a = 3..5, w = 7, y = 7)
        level.setBlock(at(from, 4, 7, 7, alongZ), iron, FLAGS);
        level.setBlock(at(from, 3, 7, 7, alongZ), Blocks.ANVIL.defaultBlockState(), FLAGS);
        level.setBlock(at(from, 7, 7, 5, alongZ), lampDown, FLAGS);
        level.setBlock(at(from, 7, 7, 3, alongZ),
                with(block("supplementaries", "globe", Blocks.SMITHING_TABLE).defaultBlockState(), "facing", "south"), FLAGS);
    }

    // ---------- 7. VAGÓN AMETRALLADOR ----------
    private static void buildTurretCar(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);
        BlockState iron = block("create", "industrial_iron_block", Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        BlockState brass = block("create", "brass_casing", Blocks.WAXED_COPPER_BLOCK).defaultBlockState();
        for (int a = 1; a <= 13; a++) { // parapeto de sacos a los lados
            for (int w = 5; w <= 9; w += 4) {
                level.setBlock(at(from, a, w, 3, alongZ), Blocks.SANDSTONE_WALL.defaultBlockState(), FLAGS);
            }
        }
        for (int centre : new int[] {4, 10}) { // dos torretas
            for (int a = centre - 1; a <= centre + 1; a++) {
                for (int w = 6; w <= 8; w++) {
                    level.setBlock(at(from, a, w, 3, alongZ), iron, FLAGS);
                }
            }
            level.setBlock(at(from, centre, 7, 4, alongZ), brass, FLAGS);
            level.setBlock(at(from, centre, 7, 5, alongZ), Blocks.DISPENSER.defaultBlockState(), FLAGS);
            level.setBlock(at(from, centre, 6, 5, alongZ), Blocks.IRON_BARS.defaultBlockState(), FLAGS);
            level.setBlock(at(from, centre, 8, 5, alongZ), Blocks.IRON_BARS.defaultBlockState(), FLAGS);
        }
        level.setBlock(at(from, 7, 7, 3, alongZ), Blocks.BARREL.defaultBlockState(), FLAGS);
    }

    // ---------- 8. VAGÓN LANZAMISILES ----------
    private static void buildMissileCar(ServerLevel level, BlockPos from, boolean alongZ) {
        chassis(level, from, alongZ, true, true);
        BlockState iron = block("create", "industrial_iron_block", Blocks.POLISHED_DEEPSLATE).defaultBlockState();
        BlockState copper = Blocks.WAXED_CUT_COPPER.defaultBlockState();
        for (int a = 3; a <= 11; a++) {
            for (int w = 6; w <= 8; w++) {
                level.setBlock(at(from, a, w, 3, alongZ), iron, FLAGS);
                if (a % 2 == 1) { // hilera escalonada de tubos
                    int top = 4 + (a - 3) / 4;
                    for (int y = 4; y <= top; y++) level.setBlock(at(from, a, w, y, alongZ), copper, FLAGS);
                    level.setBlock(at(from, a, w, top + 1, alongZ), Blocks.LIGHTNING_ROD.defaultBlockState(), FLAGS);
                }
            }
        }
        level.setBlock(at(from, 1, 7, 3, alongZ), Blocks.LECTERN.defaultBlockState(), FLAGS);
        level.setBlock(at(from, 13, 7, 3, alongZ), Blocks.BARREL.defaultBlockState(), FLAGS);
    }

    // ---------- Utilidades ----------
    private static BlockPos at(BlockPos from, int along, int across, int y, boolean alongZ) {
        return alongZ ? from.offset(across, y, along) : from.offset(along, y, across);
    }

    static Block block(String modId, String path, Block fallback) {
        return BuiltInRegistries.BLOCK.getOptional(ResourceLocation.fromNamespaceAndPath(modId, path)).orElse(fallback);
    }

    static BlockState lamp(String modId, String path, String facing) {
        Block b = block(modId, path, Blocks.LANTERN);
        if (b == Blocks.LANTERN) {
            return "down".equals(facing) ? with(b.defaultBlockState(), "hanging", "true") : b.defaultBlockState();
        }
        BlockState s = b.defaultBlockState();
        s = with(s, "facing", facing);
        s = with(s, "inverted", "true");
        s = with(s, "lit", "true");
        s = with(s, "waterlogged", "false");
        return s;
    }

    static BlockState with(BlockState state, String name, String value) {
        Property<?> property = state.getBlock().getStateDefinition().getProperty(name);
        return property == null ? state : set(state, property, value);
    }

    private static <T extends Comparable<T>> BlockState set(BlockState state, Property<T> property, String value) {
        return property.getValue(value).map(v -> state.setValue(property, v)).orElse(state);
    }
}
