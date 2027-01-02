package com.ejemplo.rtscolony;

import com.ejemplo.rtscolony.worldgen.FronteraDensity;
import com.ejemplo.rtscolony.worldgen.FronteraField;
import com.ejemplo.rtscolony.worldgen.FronteraZonas;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.levelgen.synth.NormalNoise;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Industria con Create: yacimientos raros, el extractor y los productos que la ciudad gasta. Las cadenas se
 * montan con máquinas de Create (recetas en data/rtscolony/recipe/industria) y terminan en el muelle.
 * Sin Create instalado no se exige ningún producto.
 */
public final class Industria {
    private Industria() {}

    /** Lo que la ciudad guarda de las fábricas. El orden se usa al guardar: añadir siempre al final. */
    public enum Producto {
        MUNICION("caja_municion", "cajas de munición"),
        CIRCUITO("circuito", "circuitos"),
        PIEZA("pieza_mecanica", "piezas mecánicas"),
        PANEL("panel_reforzado", "paneles reforzados"),
        CELDA("celda_uranio", "celdas de uranio");

        final String id, label;

        Producto(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    public static final int CAP = 500;
    private static final int RANGE = 8; // casillas de zonas que mira /industria

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(RtsColony.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(RtsColony.MODID);

    public static final DeferredBlock<Block> OIL = deposit("yacimiento_petroleo");
    public static final DeferredBlock<Block> SULFUR = deposit("yacimiento_azufre");
    public static final DeferredBlock<Block> URANIUM = deposit("yacimiento_uranio");
    public static final DeferredBlock<Block> SCRAP = deposit("monton_chatarra");
    public static final DeferredBlock<CargoBlock> EXTRACTOR = BLOCKS.register("extractor",
            () -> new CargoBlock(BlockBehaviour.Properties.of().strength(5.0F, 12.0F)));

    public static final DeferredBlock<CargoBlock> NETHER_OUT = BLOCKS.register("salida_nether",
            () -> new CargoBlock(BlockBehaviour.Properties.of().strength(5.0F, 12.0F)));

    private static final Map<String, DeferredItem<Item>> MATERIALS = new LinkedHashMap<>();

    static {
        for (String id : new String[] {"crudo", "azufre_bruto", "uranio_bruto", "chatarra",
                "plastico", "polvo_azufre", "concentrado_uranio", "componente",
                "caja_municion", "circuito", "pieza_mecanica", "panel_reforzado", "celda_uranio"}) {
            MATERIALS.put(id, ITEMS.registerSimpleItem(id));
        }
        ITEMS.registerSimpleBlockItem(EXTRACTOR);
        ITEMS.registerSimpleBlockItem(NETHER_OUT);
        for (DeferredBlock<Block> b : java.util.List.of(OIL, SULFUR, URANIUM, SCRAP)) ITEMS.registerSimpleBlockItem(b);
    }

    /** Irrompible: el yacimiento no se agota ni se puede llevar. */
    private static DeferredBlock<Block> deposit(String id) {
        return BLOCKS.registerSimpleBlock(id, BlockBehaviour.Properties.of().strength(-1.0F, 3600000.0F));
    }

    public static Block depositBlock(FronteraZonas.Recurso r) {
        return switch (r) {
            case PETROLEO -> OIL.get();
            case AZUFRE -> SULFUR.get();
            case URANIO -> URANIUM.get();
            case CHATARRA -> SCRAP.get();
            case NINGUNO -> null;
        };
    }

    static ItemStack stack(Producto p) {
        return new ItemStack(MATERIALS.get(p.id).get());
    }

    static boolean active(ServerLevel level) {
        return ModList.get().isLoaded("create") && FronteraHorde.industry()
                && FronteraHorde.isFrontera(level.getServer().overworld());
    }

    static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
            e.accept(EXTRACTOR.get());
            MATERIALS.values().forEach(i -> e.accept(i.get()));
        });
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) ->
                        level instanceof ServerLevel server ? new Extractor(server, pos) : null,
                EXTRACTOR.get()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) ->
                        level instanceof ServerLevel server ? new NetherOutput(server, pos) : null,
                NETHER_OUT.get()));
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("industria").executes(c -> {
                    report(c.getSource().getLevel(), BlockPos.containing(c.getSource().getPosition()),
                            line -> c.getSource().sendSuccess(() -> line, false));
                    return 1;
                })));
    }

    private static void report(ServerLevel level, BlockPos at, java.util.function.Consumer<Component> out) {
        Colony colony = Colony.get(level.getServer().overworld());
        StringBuilder text = new StringBuilder("Almacén industrial:");
        for (Producto p : Producto.values()) {
            text.append(' ').append(colony.industry(p)).append(' ').append(p.label).append(';');
        }
        out.accept(Component.literal(text.toString()).withStyle(ChatFormatting.AQUA));
        if (!FronteraHorde.isFrontera(level)) return;
        var noise = ResourceKey.create(Registries.NOISE,
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "frontera_semilla"));
        long seed = FronteraDensity.seedOf(level.getChunkSource().randomState().getOrCreateNoise(noise));
        var zones = FronteraZonas.resourcesAround(new FronteraField(seed), seed, at.getX(), at.getZ(), RANGE);
        for (FronteraZonas.Recurso r : FronteraZonas.Recurso.values()) {
            zones.stream().filter(z -> z.recurso() == r)
                    .min(Comparator.comparingDouble(z -> Math.hypot(z.x() - at.getX(), z.z() - at.getZ())))
                    .ifPresent(z -> out.accept(Component.literal(r.name() + " más cercano: X " + z.x() + ", Z " + z.z()
                            + " (" + (int) Math.hypot(z.x() - at.getX(), z.z() - at.getZ()) + " m)")));
        }
    }

    /** Sobre un yacimiento, produce sin fin; un embudo de Create lo saca. Hace ruido al trabajar. */
    private record Extractor(ServerLevel level, BlockPos pos) implements IItemHandler {
        private static final int NOISE = 40;

        private String raw() {
            var below = level.getBlockState(pos.below());
            if (below.is(OIL.get())) return "crudo";
            if (below.is(SULFUR.get())) return "azufre_bruto";
            if (below.is(URANIUM.get())) return "uranio_bruto";
            return below.is(SCRAP.get()) ? "chatarra" : null;
        }

        private ItemStack available(int amount, boolean take) {
            String raw = raw();
            if (raw == null) return ItemStack.EMPTY;
            int ticks = raw.equals("uranio_bruto") ? 200 : 100;
            int n = Colony.get(level.getServer().overworld()).extract(pos, level.getGameTime(), ticks, amount, take);
            if (n <= 0) return ItemStack.EMPTY;
            if (take) FronteraNoise.make(level, pos, NOISE * n);
            return new ItemStack(MATERIALS.get(raw).get(), n);
        }

        @Override
        public int getSlots() {
            return 1;
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return available(64, false);
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return available(Math.min(amount, 64), !simulate);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return stack;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return false;
        }
    }
}
