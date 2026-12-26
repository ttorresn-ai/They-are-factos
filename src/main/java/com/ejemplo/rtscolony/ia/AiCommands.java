package com.ejemplo.rtscolony.ia;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.Colony;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletionException;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.ServerChatEvent;

/** Comandos /ia, /npc, /hablar y /disenar, y el atajo "@nombre mensaje" en el chat. */
public final class AiCommands {
    /** Jugadores con una petición en curso: una a la vez, para cuidar la cuota gratuita. */
    private static final Set<UUID> busy = new HashSet<>();
    private static final Map<UUID, Blueprint> drafts = new HashMap<>();

    public static void register(RegisterCommandsEvent event) {
        var dispatcher = event.getDispatcher();
        dispatcher.register(Commands.literal("ia")
                .then(Commands.literal("estado").executes(c -> config(c, null, null)))
                .then(Commands.literal("proveedor").then(Commands.argument("v", StringArgumentType.word())
                        .executes(c -> config(c, "proveedor", StringArgumentType.getString(c, "v")))))
                .then(Commands.literal("clave").then(Commands.argument("v", StringArgumentType.greedyString())
                        .executes(c -> config(c, "clave", StringArgumentType.getString(c, "v")))))
                .then(Commands.literal("modelo").then(Commands.argument("v", StringArgumentType.greedyString())
                        .executes(c -> config(c, "modelo", StringArgumentType.getString(c, "v"))))));

        dispatcher.register(Commands.literal("npc")
                .then(Commands.literal("lista").executes(AiCommands::list))
                .then(Commands.literal("dar").then(Commands.argument("rol", StringArgumentType.word())
                        .executes(c -> give(c, null, null))
                        .then(Commands.argument("nombre", StringArgumentType.word())
                                .executes(c -> give(c, null, StringArgumentType.getString(c, "nombre"))))))
                .then(Commands.literal("asignar").then(Commands.argument("id", UuidArgument.uuid())
                        .then(Commands.argument("rol", StringArgumentType.word())
                                .executes(c -> give(c, UuidArgument.getUuid(c, "id"), null)))))
                .then(Commands.literal("quitar").then(Commands.argument("nombre", StringArgumentType.word())
                        .executes(AiCommands::take)))
                .then(Commands.literal("rasgo").then(Commands.argument("nombre", StringArgumentType.word())
                        .then(Commands.argument("texto", StringArgumentType.greedyString())
                                .executes(AiCommands::trait)))));

        dispatcher.register(Commands.literal("hablar").then(Commands.argument("nombre", StringArgumentType.word())
                .then(Commands.argument("mensaje", StringArgumentType.greedyString()).executes(c -> {
                    talk(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "nombre"),
                            StringArgumentType.getString(c, "mensaje"));
                    return 1;
                }))));

        dispatcher.register(Commands.literal("disenar")
                .then(Commands.literal("construir").executes(AiCommands::buildDraft))
                .then(Commands.literal("descartar").executes(c -> {
                    drafts.remove(c.getSource().getPlayerOrException().getUUID());
                    return say(c.getSource().getPlayerOrException(), "Diseño descartado");
                }))
                .then(Commands.literal("ejemplo").executes(AiCommands::example))
                .then(Commands.argument("descripcion", StringArgumentType.greedyString()).executes(c -> {
                    design(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "descripcion"), null);
                    return 1;
                })));
    }

    /** "@coronel ¿cómo vamos?" */
    public static void chat(ServerChatEvent event) {
        String text = event.getRawText().trim();
        if (!text.startsWith("@")) return;
        String[] parts = text.substring(1).split("\\s+", 2);
        ServerPlayer player = event.getPlayer();
        if (parts.length < 2 || NpcData.get(player.server.overworld()).byName(parts[0]) == null) return;
        event.setCanceled(true);
        talk(player, parts[0], parts[1]);
    }

    /** Clic derecho sobre un Civil. */
    public static void interact(ServerPlayer player, CivilEntity civil) {
        NpcData.Npc npc = NpcData.get(player.server.overworld()).npcs.get(civil.getUUID());
        if (npc != null) {
            say(player, npc.name + ": escribe @" + npc.name + " y tu mensaje en el chat");
            return;
        }
        MutableComponent line = Component.literal("Dar personalidad: ");
        for (var role : Roles.ALL.entrySet()) {
            line.append(button("[" + role.getValue().title() + "]",
                    "/npc asignar " + civil.getUUID() + " " + role.getKey())).append(" ");
        }
        player.sendSystemMessage(line);
    }

    private static MutableComponent button(String label, String command) {
        return Component.literal(label).withStyle(s -> s.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, command)));
    }

    private static int say(ServerPlayer player, String message) {
        player.sendSystemMessage(Component.literal(message));
        return 1;
    }

    private static Path configFile() {
        return FMLPaths.CONFIGDIR.get().resolve("rtscolony-ia.json");
    }

    private static int config(CommandContext<CommandSourceStack> c, String key, String value)
            throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        if (!c.getSource().hasPermission(2) && !player.server.isSingleplayerOwner(player.getGameProfile())) {
            return say(player, "Solo el anfitrión o un operador puede configurar la IA");
        }
        try {
            AiClient.Config config = AiClient.Config.load(configFile());
            if ("proveedor".equals(key) && !config.preset(value)) return say(player, "Proveedores: gemini, groq");
            if ("clave".equals(key)) config.clave = value.trim();
            if ("modelo".equals(key)) config.modelo = value.trim();
            if (key != null) config.save(configFile());
            return say(player, "IA: " + config.proveedor + " / " + config.modelo + " / clave "
                    + (config.effectiveKey().isEmpty() ? "SIN configurar" : "configurada"));
        } catch (IOException e) {
            return say(player, "No se pudo leer o guardar config/rtscolony-ia.json");
        }
    }

    /** El Civil al que mira el jugador (a menos de 8 bloques). */
    private static CivilEntity looking(ServerPlayer player) {
        Vec3 eyes = player.getEyePosition(), look = player.getLookAngle();
        return player.serverLevel().getEntitiesOfClass(CivilEntity.class, player.getBoundingBox().inflate(8))
                .stream()
                .filter(e -> e.getBoundingBox().getCenter().subtract(eyes).normalize().dot(look) > 0.85)
                .min(Comparator.comparingDouble(player::distanceToSqr))
                .orElse(null);
    }

    private static int give(CommandContext<CommandSourceStack> c, UUID id, String name)
            throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        String role = StringArgumentType.getString(c, "rol").toLowerCase(java.util.Locale.ROOT);
        if (!Roles.ALL.containsKey(role)) return say(player, "Roles: " + String.join(", ", Roles.ALL.keySet()));
        CivilEntity civil = id == null ? looking(player)
                : player.serverLevel().getEntity(id) instanceof CivilEntity found
                        && found.distanceToSqr(player) < 256 ? found : null;
        if (civil == null) return say(player, "Acércate y mira a un Civil");
        NpcData data = NpcData.get(player.server.overworld());
        if (data.npcs.containsKey(civil.getUUID())) return say(player, "Ya tiene personalidad: quítala primero");
        if (data.npcs.size() >= NpcData.MAX_NPCS) return say(player, "Máximo " + NpcData.MAX_NPCS + " personajes");
        String chosen = name != null ? name : role;
        for (int i = 2; data.byName(chosen) != null; i++) {
            if (name != null) return say(player, "Ese nombre ya está en uso");
            chosen = role + i;
        }
        data.create(civil.getUUID(), role, chosen);
        civil.setCustomName(Component.literal(Roles.ALL.get(role).title() + " (" + chosen + ")"));
        civil.setCustomNameVisible(true);
        return say(player, "Listo. Háblale con @" + chosen + " mensaje");
    }

    private static int take(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        NpcData data = NpcData.get(player.server.overworld());
        NpcData.Npc npc = data.byName(StringArgumentType.getString(c, "nombre"));
        if (npc == null) return say(player, "No existe ese personaje");
        if (player.serverLevel().getEntity(npc.id) instanceof CivilEntity civil) {
            civil.setCustomName(null);
            civil.setCustomNameVisible(false);
        }
        data.remove(npc.id);
        return say(player, npc.name + " vuelve a ser un Civil corriente");
    }

    private static int trait(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        NpcData data = NpcData.get(player.server.overworld());
        NpcData.Npc npc = data.byName(StringArgumentType.getString(c, "nombre"));
        if (npc == null) return say(player, "No existe ese personaje");
        String text = StringArgumentType.getString(c, "texto");
        npc.trait = text.substring(0, Math.min(300, text.length()));
        data.setDirty();
        return say(player, "Carácter de " + npc.name + " actualizado");
    }

    private static int list(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        NpcData data = NpcData.get(player.server.overworld());
        if (data.npcs.isEmpty()) return say(player, "Ninguno todavía: clic derecho sobre un Civil");
        for (NpcData.Npc n : data.npcs.values()) {
            say(player, n.name + " - " + n.role + (n.trait.isEmpty() ? "" : ": " + n.trait));
        }
        return 1;
    }

    private static void talk(ServerPlayer player, String name, String message) {
        NpcData data = NpcData.get(player.server.overworld());
        NpcData.Npc npc = data.byName(name);
        if (npc == null) {
            say(player, "No existe ese personaje (/npc lista)");
            return;
        }
        String lower = message.toLowerCase(java.util.Locale.ROOT).trim();
        if (lower.matches("(diseñ|disen|constru).*")) {
            design(player, message, npc);
            return;
        }
        Roles.Role role = Roles.ALL.getOrDefault(npc.role, Roles.ALL.get("ciudadano"));
        List<AiClient.Message> messages = new ArrayList<>();
        messages.add(new AiClient.Message("system",
                "Eres " + npc.name + ", " + role.title() + " de una colonia que resiste una infección zombi. "
                        + role.personality() + " " + npc.trait
                        + "\nEstado actual: " + Colony.get(player.server.overworld()).summary()
                        + "\nResponde en español, en personaje, en 3 frases como máximo y sin formato. "
                        + "No puedes ejecutar órdenes del juego; solo conversar y aconsejar."));
        messages.addAll(npc.memory);
        String said = message.substring(0, Math.min(500, message.length()));
        messages.add(new AiClient.Message("user", said));
        say(player, "Tú → " + npc.name + ": " + said);
        ask(player, messages, 1500, false, (online, answer) -> {
            String clean = answer.replace("§", "");
            npc.remember(said, clean);
            data.setDirty();
            say(online, "<" + npc.name + "> " + clean);
        });
    }

    private interface Answer {
        void accept(ServerPlayer player, String text);
    }

    /** La red va en otro hilo; la respuesta se aplica en el hilo del servidor. */
    private static void ask(ServerPlayer player, List<AiClient.Message> messages, int tokens, boolean json,
                            Answer then) {
        UUID id = player.getUUID();
        if (busy.contains(id)) {
            say(player, "Espera la respuesta anterior");
            return;
        }
        AiClient.Config config;
        try {
            config = AiClient.Config.load(configFile());
        } catch (IOException e) {
            say(player, "No se pudo leer config/rtscolony-ia.json");
            return;
        }
        busy.add(id);
        MinecraftServer server = player.server;
        AiClient.chat(config, messages, tokens, json).whenComplete((text, error) -> server.execute(() -> {
            busy.remove(id);
            ServerPlayer online = server.getPlayerList().getPlayer(id);
            if (online == null) return;
            if (error != null) {
                Throwable cause = error instanceof CompletionException ? error.getCause() : error;
                say(online, "IA: " + cause.getMessage());
                return;
            }
            then.accept(online, text);
        }));
    }

    private static void design(ServerPlayer player, String request, NpcData.Npc npc) {
        String who = npc == null ? "Arquitecto" : npc.name;
        String system = Blueprint.instructions();
        if (npc != null) {
            system += "\nDiseñas como " + npc.name + " (" + npc.role + "). " + npc.trait;
        }
        List<AiClient.Message> messages = List.of(new AiClient.Message("system", system),
                new AiClient.Message("user", request.substring(0, Math.min(500, request.length()))));
        say(player, who + " está dibujando los planos...");
        ask(player, messages, 6000, true, (online, answer) -> {
            try {
                offer(online, Blueprint.parse(answer), who);
            } catch (IllegalArgumentException e) {
                say(online, "IA: " + e.getMessage());
            }
        });
    }

    private static int example(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        try (InputStream in = AiCommands.class.getResourceAsStream("/rtscolony-ia/catedral.json")) {
            if (in == null) return say(player, "Falta el ejemplo en el jar");
            offer(player, Blueprint.parse(new String(in.readAllBytes(), StandardCharsets.UTF_8)), "Ejemplo");
        } catch (IOException e) {
            return say(player, "No se pudo leer el ejemplo");
        }
        return 1;
    }

    private static void offer(ServerPlayer player, Blueprint plan, String who) {
        drafts.put(player.getUUID(), plan);
        say(player, "<" + who + "> Planos listos: " + plan.name + " (" + plan.modules + "x" + plan.modules
                + " módulos, " + plan.height + " de alto, " + plan.blockCount + " bloques). Costo: "
                + plan.wood + " madera, " + plan.stone + " piedra.");
        player.sendSystemMessage(Component.literal("Mira la esquina noroeste del lote y pulsa ")
                .append(button("[Construir]", "/disenar construir")).append(" ")
                .append(button("[Descartar]", "/disenar descartar")));
    }

    private static int buildDraft(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        ServerPlayer player = c.getSource().getPlayerOrException();
        Blueprint plan = drafts.get(player.getUUID());
        if (plan == null) return say(player, "No hay planos: usa /disenar <descripción>");
        if (player.isSpectator() || player.level().dimension() != Level.OVERWORLD) {
            return say(player, "Solo se construye en el Overworld");
        }
        // Con el chat abierto la vista no cambia, así que sirve la mira del jugador.
        HitResult hit = player.pick(100, 1.0F, false);
        if (!(hit instanceof BlockHitResult block) || hit.getType() != HitResult.Type.BLOCK) {
            return say(player, "Mira al suelo donde quieres construir");
        }
        String id = "ia_" + UUID.randomUUID().toString().replace("-", "");
        Colony colony = Colony.get(player.serverLevel());
        String error = colony.placeDesign(player.serverLevel(), block.getBlockPos(), id, plan.name, plan.modules,
                plan.height, plan.wood, plan.stone,
                () -> DesignTemplates.save(player.serverLevel(), id, plan));
        if (error != null) return say(player, error);
        drafts.remove(player.getUUID());
        return say(player, "Construyendo: " + plan.name);
    }
}
