package com.ejemplo.rtscolony;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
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
import net.neoforged.neoforge.event.RegisterCommandsEvent;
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
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, SuministrosMundo.SPEC,
                "rtscolony-suministros.toml");
        FronteraHorde.register();
        Siege.register();
        Nests.register();
        Oleadas.register();
        BLOCKS.register(modBus);
        Industria.register(modBus);
        PackInicial.register();
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("nether").executes(c -> {
                    ServerPlayer player = c.getSource().getPlayerOrException();
                    String message = Colony.get(player.server.overworld()).collectNether(player);
                    c.getSource().sendSuccess(() -> Component.literal(message), false);
                    return 1;
                })));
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
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> e.getDispatcher().register(
                Commands.literal("rtscolony")
                        .then(Commands.literal("cronica")
                                .executes(ctx -> showChronicle(ctx.getSource(), DEFAULT_CHRONICLE_LINES))
                                .then(Commands.argument("cantidad", IntegerArgumentType.integer(1, Cronica.MAX_ENTRADAS))
                                        .executes(ctx -> showChronicle(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "cantidad")))))
                        .then(Commands.literal("partes")
                                .executes(ctx -> showPartes(ctx.getSource(), ParteGuerra.MAX_PARTES))
                                .then(Commands.argument("cantidad", IntegerArgumentType.integer(1, ParteGuerra.MAX_PARTES))
                                        .executes(ctx -> showPartes(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "cantidad")))))
                        .then(Commands.literal("doctrina")
                                .executes(ctx -> showDoctrine(ctx.getSource()))
                                .then(Commands.literal("industrial")
                                        .executes(ctx -> chooseDoctrine(ctx.getSource(), Doctrina.INDUSTRIAL)))
                                .then(Commands.literal("militar")
                                        .executes(ctx -> chooseDoctrine(ctx.getSource(), Doctrina.MILITAR)))
                                .then(Commands.literal("cientifica")
                                        .executes(ctx -> chooseDoctrine(ctx.getSource(), Doctrina.CIENTIFICA))))
                        .then(Commands.literal("decreto")
                                .executes(ctx -> showDecree(ctx.getSource()))
                                .then(Commands.literal("raciones")
                                        .executes(ctx -> chooseDecree(ctx.getSource(), Decreto.RACIONES)))
                                .then(Commands.literal("toque")
                                        .executes(ctx -> chooseDecree(ctx.getSource(), Decreto.TOQUE_DE_QUEDA)))
                                .then(Commands.literal("servicio")
                                        .executes(ctx -> chooseDecree(ctx.getSource(), Decreto.SERVICIO_CIVICO))))
                        .then(Commands.literal("prestamo")
                                .executes(ctx -> showLoan(ctx.getSource()))
                                .then(Commands.argument("oro", IntegerArgumentType.integer(1, 5000))
                                        .executes(ctx -> takeLoan(ctx.getSource(),
                                                IntegerArgumentType.getInteger(ctx, "oro")))))
                        .then(Commands.literal("dificultad")
                                .executes(ctx -> showDifficulty(ctx.getSource()))
                                .then(Commands.literal("facil")
                                        .executes(ctx -> chooseDifficulty(ctx.getSource(), Dificultad.FACIL)))
                                .then(Commands.literal("normal")
                                        .executes(ctx -> chooseDifficulty(ctx.getSource(), Dificultad.NORMAL)))
                                .then(Commands.literal("despiadado")
                                        .executes(ctx -> chooseDifficulty(ctx.getSource(), Dificultad.DESPIADADO))))
                        .then(Commands.literal("ayuda")
                                .executes(ctx -> showAyuda(ctx.getSource())))
                        .then(Commands.literal("historia")
                                .executes(ctx -> showStory(ctx.getSource())))
                        .then(Commands.literal("moral")
                                .executes(ctx -> showMorale(ctx.getSource())))
                        .then(Commands.literal("radar")
                                .executes(ctx -> showRadar(ctx.getSource()))
                                .then(Commands.literal("marcar")
                                        .then(Commands.argument("x", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                                .then(Commands.argument("z", IntegerArgumentType.integer(-30_000_000, 30_000_000))
                                                        .executes(ctx -> markRadar(ctx.getSource(),
                                                                IntegerArgumentType.getInteger(ctx, "x"),
                                                                IntegerArgumentType.getInteger(ctx, "z"))))))
                                .then(Commands.literal("cancelar")
                                        .executes(ctx -> cancelRadar(ctx.getSource()))))
                        .then(Commands.literal("diplomacia")
                                .executes(ctx -> showDiplomacy(ctx.getSource()))
                                .then(Commands.literal("tributo")
                                        .then(Commands.argument("faccion", StringArgumentType.word())
                                                .executes(ctx -> diplomacyAction(ctx.getSource(), "tributo",
                                                        StringArgumentType.getString(ctx, "faccion")))))
                                .then(Commands.literal("pacto")
                                        .then(Commands.argument("faccion", StringArgumentType.word())
                                                .executes(ctx -> diplomacyAction(ctx.getSource(), "pacto",
                                                        StringArgumentType.getString(ctx, "faccion")))))
                                .then(Commands.literal("comercio")
                                        .then(Commands.argument("faccion", StringArgumentType.word())
                                                .executes(ctx -> diplomacyAction(ctx.getSource(), "comercio",
                                                        StringArgumentType.getString(ctx, "faccion"))))))
                        .then(Commands.literal("tienda")
                                .executes(ctx -> showShop(ctx.getSource()))
                                .then(Commands.literal("oferta")
                                        .then(Commands.argument("numero", IntegerArgumentType.integer(1, 99))
                                                .executes(ctx -> buyShopOffer(ctx.getSource(),
                                                        IntegerArgumentType.getInteger(ctx, "numero")))))
                                .then(Commands.literal("objeto")
                                        .then(Commands.argument("id", StringArgumentType.word())
                                                .executes(ctx -> buyShopObject(ctx.getSource(),
                                                        StringArgumentType.getString(ctx, "id"))))))));
        NeoForge.EVENT_BUS.addListener(
                (net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock e) -> {
                    if (!(e.getLevel() instanceof ServerLevel level) || level.isClientSide()
                            || !(e.getEntity() instanceof ServerPlayer player)) return;
                    Colony colony = Colony.get(level.getServer().overworld());
                    if (!colony.isShopBlock(e.getPos())) return;
                    long today = level.getDayTime() / 24000L;
                    List<String> lines = colony.shopStatus(player, today);
                    for (int i = 0; i < lines.size(); i++) {
                        ChatFormatting color = lines.get(i).contains("acude en persona") ? ChatFormatting.YELLOW
                                : i == 0 || lines.get(i).startsWith("Catálogo") ? ChatFormatting.GOLD
                                : ChatFormatting.GRAY;
                        player.sendSystemMessage(Component.literal(lines.get(i)).withStyle(color));
                    }
                });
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
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedInEvent e) ->
                TroopNet.resend(e.getEntity().getUUID()));
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                com.ejemplo.rtscolony.ai.AiService.resetBusy());
        NeoForge.EVENT_BUS.addListener(Proyectiles::tick);
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.server.ServerStoppedEvent e) ->
                Proyectiles.limpiar());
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
            SuministrosMundo.get(e.getServer().overworld()).tick(e.getServer().overworld());
            HistoriaMundo.get(e.getServer().overworld()).tick(e.getServer().overworld());
        });
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.entity.living.LivingDeathEvent e) -> {
            var dead = e.getEntity();
            if (!dead.level().isClientSide && dead instanceof com.ejemplo.rtscolony.army.SoldierEntity s) {
                Colony colony = Colony.get(dead.getServer().overworld());
                if (colony.triaje(s)) {
                    e.setCanceled(true);
                    s.setHealth(1.0F);
                    return;
                }
                colony.log("Cayó en combate: " + s.kind().label);
                colony.parteBaja();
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

    private static final int DEFAULT_CHRONICLE_LINES = 15;

    /** Muestra en el chat las últimas entradas de la crónica de la colonia. */
    private static int showChronicle(CommandSourceStack source, int cantidad) {
        List<Cronica.Entrada> all = Colony.get(source.getServer().overworld()).cronicaEntradas();
        if (all.isEmpty()) {
            source.sendSuccess(() -> Component.literal("La crónica de la colonia aún está vacía.")
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        int from = Math.max(0, all.size() - cantidad);
        int shown = all.size() - from;
        source.sendSuccess(() -> Component.literal("Crónica de la colonia (" + all.size()
                + (all.size() == 1 ? " entrada" : " entradas") + "; mostrando " + shown + "):")
                .withStyle(ChatFormatting.GOLD), false);
        for (int i = from; i < all.size(); i++) {
            Cronica.Entrada e = all.get(i);
            source.sendSuccess(() -> Component.literal(Cronica.formato(e)).withStyle(ChatFormatting.GRAY), false);
        }
        return all.size();
    }

    /** Muestra en el chat los últimos partes de guerra guardados (hasta 7). */
    private static int showPartes(CommandSourceStack source, int cantidad) {
        List<ParteGuerra.Dia> all = Colony.get(source.getServer().overworld()).partesGuerra();
        if (all.isEmpty()) {
            source.sendSuccess(() -> Component.literal("Aún no hay partes de guerra de la colonia.")
                    .withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        int from = Math.max(0, all.size() - cantidad);
        int shown = all.size() - from;
        source.sendSuccess(() -> Component.literal("Partes de guerra (" + all.size()
                + (all.size() == 1 ? " guardado" : " guardados") + "; mostrando " + shown + "):")
                .withStyle(ChatFormatting.GOLD), false);
        for (int i = from; i < all.size(); i++) {
            ParteGuerra.Dia parte = all.get(i);
            source.sendSuccess(() -> Component.literal(ParteGuerra.formato(parte)).withStyle(ChatFormatting.GRAY), false);
        }
        return all.size();
    }

    /** Muestra en el chat la doctrina activa y cómo cambiarla. */
    private static int showDoctrine(CommandSourceStack source) {
        Colony colony = Colony.get(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal("Doctrina de la colonia: " + colony.doctrineStatus())
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("Opciones: /rtscolony doctrina industrial | militar | cientifica. "
                + "La primera es gratis; cambiarla cuesta " + Doctrina.CHANGE_COST_GOLD + " oro.")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int chooseDoctrine(CommandSourceStack source, Doctrina doctrine) {
        String message = Colony.get(source.getServer().overworld()).setDoctrine(doctrine);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /** Muestra en el chat el decreto cívico activo y cómo cambiarlo. */
    private static int showDecree(CommandSourceStack source) {
        Colony colony = Colony.get(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal("Decreto de la colonia: " + colony.decreeStatus())
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("Opciones: /rtscolony decreto raciones | toque | servicio. "
                + "Requiere el Ayuntamiento en pie; el primero es gratis y cambiarlo cuesta "
                + Decreto.CHANGE_COST_GOLD + " oro.").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int chooseDecree(CommandSourceStack source, Decreto decree) {
        String message = Colony.get(source.getServer().overworld()).setDecree(decree);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /** Muestra el estado del préstamo del Banco. */
    private static int showLoan(CommandSourceStack source) {
        Colony colony = Colony.get(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal(colony.loanStatus()).withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("Pide oro con /rtscolony prestamo <cantidad>. "
                + "Se devuelve con 20 % de recargo en cuotas diarias de un quinto de la deuda.")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int takeLoan(CommandSourceStack source, int amount) {
        String message = Colony.get(source.getServer().overworld()).takeLoan(amount);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /** Muestra en el chat la dificultad activa y cómo cambiarla. */
    private static int showDifficulty(CommandSourceStack source) {
        Colony colony = Colony.get(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal("Dificultad del mundo: " + colony.difficultyStatus())
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("Opciones: /rtscolony dificultad facil | normal | despiadado.")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int chooseDifficulty(CommandSourceStack source, Dificultad difficulty) {
        String message = Colony.get(source.getServer().overworld()).setDifficulty(difficulty);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /** Muestra en el chat los controles, el bucle de juego y los objetivos iniciales. */
    private static int showAyuda(CommandSourceStack source) {
        List<String> lines = Ayuda.lineasChat(Colony.get(source.getServer().overworld()).ayudaSnapshot());
        for (String line : lines) {
            ChatFormatting color = line.startsWith(Ayuda.TITULO) ? ChatFormatting.GOLD
                    : line.equals("Controles:") || line.equals("Bucle de juego:")
                            || line.startsWith("Objetivos iniciales") ? ChatFormatting.YELLOW
                            : ChatFormatting.GRAY;
            source.sendSuccess(() -> Component.literal(line).withStyle(color), false);
        }
        return 1;
    }

    /** Muestra en el chat la moral actual de la ciudad y su efecto. */
    private static int showMorale(CommandSourceStack source) {
        Colony colony = Colony.get(source.getServer().overworld());
        source.sendSuccess(() -> Component.literal("Moral de la ciudad: " + colony.moraleStatus())
                .withStyle(ChatFormatting.GOLD), false);
        source.sendSuccess(() -> Component.literal("Sube con comida, luces y edificios públicos sanos; "
                + "baja con hambre, bajas, hordas y apagones.").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    /** T39: estado de la Torre de Radar y objetivo de bombardeo marcado. */
    private static int showRadar(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        Colony colony = Colony.get(level);
        Colony.RadarSite site = colony.radar();
        if (site == null) {
            source.sendSuccess(() -> Component.literal("Radar sin servicio: necesita una Torre de Radar sana y con luz "
                    + "(o una Planta sobrealimentada con carbón durante un apagón).").withStyle(ChatFormatting.GRAY), false);
            return 0;
        }
        int lvl = Lategame.radarLevel(site.level());
        source.sendSuccess(() -> Component.literal("Torre de Radar nivel " + lvl + ": alcance "
                + Lategame.radarRange(lvl) + " m, aviso con " + Lategame.radarWarningLeadSeconds(lvl)
                + " s de antelación, análisis propio " + Lategame.radarPassiveScouts(lvl) + " contacto(s).")
                .withStyle(ChatFormatting.AQUA), false);
        Radar.Target target = Radar.get(level).target();
        source.sendSuccess(() -> Component.literal(target == null
                ? "Sin objetivo marcado. Usa /rtscolony radar marcar <x> <z>."
                : "Objetivo marcado en X " + target.x() + ", Z " + target.z()
                        + ". Usa /rtscolony radar cancelar para quitarlo.").withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int markRadar(CommandSourceStack source, int x, int z) {
        ServerLevel level = source.getServer().overworld();
        String message = Radar.get(level).markTarget(level, x, z);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.AQUA), false);
        return 1;
    }

    private static int cancelRadar(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        String message = Radar.get(level).clearTarget();
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    /** Muestra el estado del Modo Historia: arco actual, misiones activas y recompensas. */
    private static int showStory(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        Colony colony = Colony.get(level);
        List<String> lines = Historia.lineasChat(HistoriaMundo.get(level).registro(),
                colony.historiaSnapshot());
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            ChatFormatting color = i == 0 ? ChatFormatting.GOLD
                    : line.startsWith("Misiones activas") || line.startsWith("Premisa:") ? ChatFormatting.YELLOW
                    : ChatFormatting.GRAY;
            source.sendSuccess(() -> Component.literal(line).withStyle(color), false);
        }
        return 1;
    }

    /** T40: estado de las relaciones con las facciones rivales y cómo negociar. */
    private static int showDiplomacy(CommandSourceStack source) {
        ServerLevel level = source.getServer().overworld();
        long today = level.getDayTime() / 24000L;
        List<String> lines = Colony.get(level).diplomacyStatus(today);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            ChatFormatting color = i == 0 ? ChatFormatting.GOLD
                    : line.startsWith(" - ") ? ChatFormatting.YELLOW : ChatFormatting.GRAY;
            source.sendSuccess(() -> Component.literal(line).withStyle(color), false);
        }
        source.sendSuccess(() -> Component.literal("Acciones: /rtscolony diplomacia tributo|pacto|comercio <chatarreros|hermandad|vigias>.")
                .withStyle(ChatFormatting.GRAY), false);
        return 1;
    }

    private static int diplomacyAction(CommandSourceStack source, String action, String key) {
        ServerLevel level = source.getServer().overworld();
        long today = level.getDayTime() / 24000L;
        String message = Colony.get(level).diplomacyAction(action, key, today);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    /** T40: stock rotatorio y catálogo de Create; solo funciona junto a un Bazar terminado. */
    private static int showShop(CommandSourceStack source) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("La tienda física requiere un jugador junto al Bazar."));
            return 0;
        }
        ServerLevel level = source.getServer().overworld();
        long today = level.getDayTime() / 24000L;
        List<String> lines = Colony.get(level).shopStatus(player, today);
        for (int i = 0; i < lines.size(); i++) {
            String line = lines.get(i);
            ChatFormatting color = line.contains("acude en persona") ? ChatFormatting.YELLOW
                    : i == 0 || line.startsWith("Catálogo") ? ChatFormatting.GOLD : ChatFormatting.GRAY;
            source.sendSuccess(() -> Component.literal(line).withStyle(color), false);
        }
        return 1;
    }

    private static int buyShopOffer(CommandSourceStack source, int number) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Solo un jugador puede comprar en la tienda física."));
            return 0;
        }
        ServerLevel level = source.getServer().overworld();
        long today = level.getDayTime() / 24000L;
        String message = Colony.get(level).shopBuyOffer(player, number, today);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static int buyShopObject(CommandSourceStack source, String id) {
        ServerPlayer player = source.getPlayer();
        if (player == null) {
            source.sendFailure(Component.literal("Solo un jugador puede comprar en la tienda física."));
            return 0;
        }
        ServerLevel level = source.getServer().overworld();
        long today = level.getDayTime() / 24000L;
        String message = Colony.get(level).shopBuyObject(player, id, today);
        source.sendSuccess(() -> Component.literal(message).withStyle(ChatFormatting.GOLD), false);
        return 1;
    }

    private static boolean crewed(net.minecraft.world.entity.Entity e) {
        return e instanceof com.ejemplo.rtscolony.army.SoldierEntity || e != null
                && e.getPassengers().stream().anyMatch(p -> p instanceof com.ejemplo.rtscolony.army.SoldierEntity);
    }
}
