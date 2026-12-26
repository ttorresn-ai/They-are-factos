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

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);

    public static final DeferredBlock<Block> INTAKE = BLOCKS.registerSimpleBlock("acometida",
            BlockBehaviour.Properties.of().strength(5.0F, 12.0F).lightLevel(s -> 7));

    public RtsColony(IEventBus modBus) {
        BLOCKS.register(modBus);
        modBus.addListener((RegisterCapabilitiesEvent e) -> e.registerBlock(Capabilities.EnergyStorage.BLOCK,
                (level, pos, state, blockEntity, side) ->
                        level instanceof ServerLevel server ? new PowerIntake(server, pos) : null,
                INTAKE.get()));
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(CIVIL.get(), CivilEntity.createAttributes().build());
            e.put(ANCHOR.get(), StructureAnchorEntity.createAttributes().build());
        });
        modBus.addListener(Network::register);
        NeoForge.EVENT_BUS.addListener(com.ejemplo.rtscolony.ia.AiCommands::register);
        NeoForge.EVENT_BUS.addListener(com.ejemplo.rtscolony.ia.AiCommands::chat);
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            Colony.get(e.getServer().overworld()).tick(e.getServer().overworld());
            TroopNet.sync(e.getServer().overworld());
        });
        // El arma de cada unidad es fija: no se le puede cambiar con objetos de TACZ.
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.EntityInteract e) -> {
            var item = net.minecraft.core.registries.BuiltInRegistries.ITEM.getKey(e.getItemStack().getItem());
            if (e.getTarget().getPersistentData().getBoolean(HywBridge.TAG) && item.getNamespace().equals("tacz")) {
                e.setCanceled(true);
            }
        });
    }
}
