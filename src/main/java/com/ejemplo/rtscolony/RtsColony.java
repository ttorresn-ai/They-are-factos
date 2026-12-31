package com.ejemplo.rtscolony;

import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

@Mod(RtsColony.MODID)
public class RtsColony {
    public static final String MODID = "rtscolony";
    public static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();

    private static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<CivilEntity>> CIVIL =
            ENTITIES.register("civil", () -> EntityType.Builder
                    .of(CivilEntity::new, MobCategory.CREATURE)
                    .sized(0.6F, 1.95F)
                    .build("civil"));

    public static final DeferredHolder<EntityType<?>, EntityType<StructureAnchorEntity>> ANCHOR =
            ENTITIES.register("ancla", () -> EntityType.Builder
                    .of(StructureAnchorEntity::new, MobCategory.MISC)
                    .sized(1.0F, 2.0F)
                    .build("ancla"));

    public static final DeferredHolder<EntityType<?>, EntityType<RuinTargetEntity>> RUIN_TARGET =
            ENTITIES.register("objetivo_ruina", () -> EntityType.Builder
                    .of(RuinTargetEntity::new, MobCategory.MISC)
                    .sized(3.0F, 3.0F)
                    .noSave()
                    .clientTrackingRange(10)
                    .build("objetivo_ruina"));

    public static final DeferredHolder<EntityType<?>, EntityType<InfestedTargetEntity>> INFESTED_TARGET =
            ENTITIES.register("objetivo_infestado", () -> EntityType.Builder
                    .of(InfestedTargetEntity::new, MobCategory.MISC)
                    .sized(3.0F, 3.0F)
                    .noSave()
                    .clientTrackingRange(10)
                    .build("objetivo_infestado"));

    public static final DeferredHolder<EntityType<?>, EntityType<com.ejemplo.rtscolony.army.SoldierEntity>> SOLDIER =
            ENTITIES.register("soldado", () -> EntityType.Builder
                    .<com.ejemplo.rtscolony.army.SoldierEntity>of(com.ejemplo.rtscolony.army.SoldierEntity::new,
                            MobCategory.MISC)
                    .sized(0.6F, 1.95F)
                    .clientTrackingRange(10)
                    .build("soldado"));

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);

    public static final DeferredBlock<Block> INTAKE = BLOCKS.registerSimpleBlock("acometida",
            BlockBehaviour.Properties.of().strength(5.0F, 12.0F).lightLevel(s -> 7));

    public static final DeferredBlock<CargoBlock> CARGO = BLOCKS.register("muelle",
            () -> new CargoBlock(BlockBehaviour.Properties.of().strength(5.0F, 12.0F)));

    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);

    /** Solo lo llevan los zombis del mapa Frontera, para no arder al sol. No se ve ni se puede conseguir. */
    public static final net.neoforged.neoforge.registries.DeferredItem<net.minecraft.world.item.Item> SUN_GUARD =
            ITEMS.registerSimpleItem("protector_solar");

    static {
        ITEMS.registerSimpleBlockItem(CARGO); // el jugador lo coloca junto a la vía
    }

    public RtsColony(IEventBus modBus, net.neoforged.fml.ModContainer container) {
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, DayCycle.SPEC);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, FronteraHorde.SPEC,
                "rtscolony-frontera.toml");
        FronteraHorde.register();
        Siege.register();
        Nests.register();
        Oleadas.register();
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FUNCTIONAL_BLOCKS) e.accept(CARGO.get());
        });
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlock(Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) ->
                        level instanceof ServerLevel server ? new PowerIntake(server, pos) : null,
                INTAKE.get()));
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlock(Capabilities.ItemHandler.BLOCK,
                (level, pos, state, blockEntity, side) ->
                        level instanceof ServerLevel server ? new CargoHandler(server, pos) : null,
                CARGO.get()));
        ENTITIES.register(modBus);
        com.ejemplo.rtscolony.worldgen.FronteraWorldgen.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(CIVIL.get(), CivilEntity.createAttributes().build());
            e.put(SOLDIER.get(), com.ejemplo.rtscolony.army.SoldierEntity.attributes().build());
            e.put(ANCHOR.get(), StructureAnchorEntity.createAttributes().build());
            e.put(RUIN_TARGET.get(), RuinTargetEntity.createAttributes().build());
            e.put(INFESTED_TARGET.get(), RuinTargetEntity.createAttributes().build());
        });
        modBus.addListener(Network::register);
        com.ejemplo.rtscolony.army.Possession.register();
        // Las clases de compat solo se cargan si Hordes Overhaul está instalado.
        if (net.neoforged.fml.ModList.get().isLoaded("hordes_overhaul")) {
            com.ejemplo.rtscolony.compat.HordesBridge.register();
            if (net.neoforged.fml.loading.FMLEnvironment.dist.isClient()) {
                com.ejemplo.rtscolony.compat.HordesClient.register();
            }
        }
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStartedEvent e) ->
                com.ejemplo.rtscolony.ai.AiService.createConfig());
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) ->
                com.ejemplo.rtscolony.ai.AiService.forget(e.getEntity()));
        NeoForge.EVENT_BUS.addListener(CombatFx::damaged);
        NeoForge.EVENT_BUS.addListener(CombatFx::died);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            DayCycle.tick(e.getServer().overworld());
            Colony.get(e.getServer().overworld()).tick(e.getServer().overworld());
            TroopNet.sync(e.getServer().overworld());
            com.ejemplo.rtscolony.ai.Voice.tick(e.getServer());
            Ruins.get(e.getServer().overworld()).tick(e.getServer().overworld());
            Outposts.get(e.getServer().overworld()).tick(e.getServer().overworld());
            com.ejemplo.rtscolony.army.VirtualArmy.get(e.getServer().overworld()).tick(e.getServer().overworld());
            Nests.get(e.getServer().overworld()).tick(e.getServer().overworld());
            Radar.get(e.getServer().overworld()).tick(e.getServer().overworld());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
            var dead = e.getEntity();
            if (!dead.level().isClientSide && dead instanceof com.ejemplo.rtscolony.army.SoldierEntity s) {
                Colony.get(dead.getServer().overworld()).log("Cayó en combate: " + s.kind().label);
            }
        });
        NeoForge.EVENT_BUS.addListener(com.ejemplo.rtscolony.army.Blood::onDamage);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent e) -> {
            // Ni las armas de a pie ni las de un vehículo tripulado (ni sus ruedas) dañan a los tuyos.
            if (com.ejemplo.rtscolony.army.SoldierEntity.isFriendly(e.getEntity())
                    && (crewed(e.getSource().getEntity()) || crewed(e.getSource().getDirectEntity()))) {
                e.setCanceled(true);
            }
        });
    }

    private static boolean crewed(net.minecraft.world.entity.Entity e) {
        return e instanceof com.ejemplo.rtscolony.army.SoldierEntity || e != null
                && e.getPassengers().stream().anyMatch(p -> p instanceof com.ejemplo.rtscolony.army.SoldierEntity);
    }
}
