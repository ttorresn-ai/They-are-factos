package com.ejemplo.rtscolony.ai;

import com.ejemplo.rtscolony.CivilEntity;
import com.ejemplo.rtscolony.CivilProfile;
import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.Command;
import com.ejemplo.rtscolony.Gesture;
import com.ejemplo.rtscolony.RtsColony;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.Villager;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforge.network.PacketDistributor;

/** Lado servidor: la clave nunca sale de aquí y las llamadas no bloquean el juego. */
public final class AiService {
    private static final String TAG = "rtscolony_rol", CUSTOM = "rtscolony_rol_texto";
    private static final int MAX_ADVISORS = 6;

    public enum Persona {
        ALCALDE("Alcalde", "cálido y político; te preocupan la vivienda, la comida y el ánimo de la gente"),
        CORONEL("Coronel", "seco, directo y disciplinado; piensas en defensa, tropas y murallas"),
        INGENIERO("Ingeniero", "práctico y algo gruñón; piensas en electricidad, materiales y obras"),
        CIENTIFICO("Científico", "curioso y entusiasta; te apasionan las investigaciones del Laboratorio"),
        MEDICO("Médico", "sereno y compasivo; vigilas la infección y la salud"),
        OTRO("Habitante", "");

        public final String label, style;

        Persona(String label, String style) {
            this.label = label;
            this.style = style;
        }
    }

    private static final ExecutorService EXECUTOR = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "rtscolony-ia");
        thread.setDaemon(true);
        return thread;
    });
    private static final Set<UUID> BUSY = new HashSet<>();           // jugadores esperando respuesta
    private static final Map<UUID, Deque<AiClient.Message>> MEMORY = new HashMap<>(); // por NPC

    private AiService() {}

    /** Al cerrar el mundo, las respuestas pendientes ya no llegan: nadie queda "ocupado". */
    public static void resetBusy() {
        BUSY.clear();
    }

    private record Settings(AiClient.Config chat, AiClient.Config hearing, String hearingModel,
                            String voiceProvider, String voiceUrl, String voiceModel, String voiceKey,
                            String voiceMap, Path voiceCache) {}

    /** Quién contesta: nombre en el chat, instrucciones para el modelo y voz. */
    private record Speaker(String name, String prompt, String voice, String style) {}

    private static Settings settings() throws IOException {
        Path file = FMLPaths.CONFIGDIR.get().resolve("rtscolony-ia.properties");
        if (!Files.exists(file)) {
            Files.writeString(file, """
                    # Texto con formato OpenAI. DeepSeek: https://api.deepseek.com y deepseek-chat.
                    # Clave: variable RTSCOLONY_IA_KEY o DEEPSEEK_API_KEY, o escríbela en clave=.
                    # No compartas este archivo: puede contener tu clave.
                    url=https://api.deepseek.com
                    modelo=deepseek-chat
                    clave=
                    # Voz a texto (Whisper compatible; DeepSeek no transcribe audio).
                    # Vacío en oido_url/oido_clave = usa la url y la clave de arriba.
                    oido_url=
                    oido_clave=
                    modelo_oido=whisper-large-v3-turbo
                    # Voz: proveedor elevenlabs o gemini.
                    voz_proveedor=elevenlabs
                    voz_url=https://api.elevenlabs.io/v1
                    # eleven_flash_v2_5 gasta menos créditos; eleven_multilingual_v2 da más calidad.
                    voz_modelo=eleven_flash_v2_5
                    # Clave: RTSCOLONY_VOZ_KEY o ELEVENLABS_API_KEY, o escríbela en voz_clave=.
                    voz_clave=
                    # Opcional: voces del juego a IDs de ElevenLabs: Charon=id,Orus=id,Kore=id,Aoede=id
                    voz_mapa=
                    """);
        }
        Properties p = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            p.load(reader);
        }
        String url = p.getProperty("url", "").trim();
        String key = firstNonBlank(System.getenv("RTSCOLONY_IA_KEY"), p.getProperty("clave", "").trim());
        if (key.isBlank() && isDeepSeek(url)) key = firstNonBlank(System.getenv("DEEPSEEK_API_KEY"), "");
        AiClient.Config chat = new AiClient.Config(url, p.getProperty("modelo", "").trim(), key);
        String hearingModel = p.getProperty("modelo_oido", "whisper-large-v3-turbo").trim();
        AiClient.Config hearing = new AiClient.Config(
                firstNonBlank(p.getProperty("oido_url", "").trim(), url), hearingModel,
                firstNonBlank(p.getProperty("oido_clave", "").trim(), key));
        String provider = p.getProperty("voz_proveedor", "").trim().toLowerCase(java.util.Locale.ROOT);
        String voiceUrl = p.getProperty("voz_url", "").trim();
        if (provider.isBlank()) provider = voiceUrl.contains("elevenlabs") ? "elevenlabs" : "gemini";
        if (voiceUrl.isBlank()) {
            voiceUrl = provider.equals("elevenlabs") ? "https://api.elevenlabs.io/v1"
                    : "https://generativelanguage.googleapis.com/v1beta";
        }
        String defaultVoiceModel = provider.equals("elevenlabs") ? "eleven_flash_v2_5" : "gemini-3.8-flash-lite-tts";
        String voiceModel = firstNonBlank(p.getProperty("voz_modelo", "").trim(), defaultVoiceModel);
        String voiceKey = firstNonBlank(System.getenv("RTSCOLONY_VOZ_KEY"), p.getProperty("voz_clave", "").trim());
        if (voiceKey.isBlank() && provider.equals("elevenlabs")) {
            voiceKey = firstNonBlank(System.getenv("ELEVENLABS_API_KEY"), "");
        }
        return new Settings(chat, hearing, p.getProperty("modelo_oido", "whisper-large-v3-turbo").trim(),
                provider, voiceUrl, voiceModel, voiceKey, p.getProperty("voz_mapa", "").trim(),
                FMLPaths.CONFIGDIR.get().resolve("rtscolony-voz-cache"));
    }

    private static String firstNonBlank(String a, String b) {
        return a != null && !a.isBlank() ? a.trim() : b == null ? "" : b.trim();
    }

    private static boolean isDeepSeek(String url) {
        return url != null && url.toLowerCase(java.util.Locale.ROOT).contains("deepseek");
    }

    /** Deja creado el archivo de configuración para que el jugador pegue su clave. */
    public static void createConfig() {
        try {
            settings();
        } catch (IOException e) {
            RtsColony.LOGGER.warn("No se pudo crear config/rtscolony-ia.properties", e);
        }
    }

    private static void reply(ServerPlayer player, String speaker, String text) {
        String clean = text.replaceAll("[§\\r]", "");
        PacketDistributor.sendToPlayer(player,
                new AiNet.Reply(speaker, clean.substring(0, Math.min(900, clean.length()))));
    }

    /** El NPC apuntado, si está cerca y el jugador puede darle personalidad. */
    static LivingEntity npc(ServerPlayer player, int id) {
        Entity e = player.serverLevel().getEntity(id);
        if (!(e instanceof LivingEntity living) || !living.isAlive() || living.distanceTo(player) > 10) return null;
        boolean mine = e instanceof OwnableEntity owned && player.getUUID().equals(owned.getOwnerUUID());
        return mine || e instanceof CivilEntity || e instanceof Villager ? living : null;
    }

    private static Persona persona(LivingEntity npc) {
        String name = npc.getPersistentData().getString(TAG);
        for (Persona p : Persona.values()) {
            if (p.name().equals(name)) return p;
        }
        return null;
    }

    static void setRole(ServerPlayer player, AiNet.SetRole request) {
        LivingEntity npc = npc(player, request.entity());
        if (npc == null) {
            reply(player, "", "Acércate a un civil, un aldeano o una de tus tropas");
            return;
        }
        if (npc instanceof CivilEntity civil && civil.rank() > 0 && !request.role().equals("?")) {
            reply(player, "", "Ya tiene su cargo");
            return;
        }
        if (!request.role().equals("?")) {
            AiData data = AiData.get(player.serverLevel());
            Persona chosen = null;
            for (Persona p : Persona.values()) {
                if (p.name().equals(request.role())) chosen = p;
            }
            if (chosen == null) {
                npc.getPersistentData().remove(TAG);
                npc.getPersistentData().remove(CUSTOM);
                if (npc instanceof CivilEntity civil) civil.applyName(null);
                else npc.setCustomName(null);
                data.advisors.remove(npc.getUUID());
            } else {
                if (!data.advisors.contains(npc.getUUID()) && data.advisors.size() >= MAX_ADVISORS) {
                    reply(player, "", "Máximo " + MAX_ADVISORS + " NPC con personalidad: quita uno primero");
                    return;
                }
                data.advisors.add(npc.getUUID());
                npc.getPersistentData().putString(TAG, chosen.name());
                npc.getPersistentData().putString(CUSTOM, request.custom().trim());
                if (npc instanceof CivilEntity civil) {
                    civil.applyName(chosen.label);
                } else {
                    npc.setCustomName(Component.literal(chosen.label));
                    npc.setCustomNameVisible(true);
                }
            }
            data.setDirty();
            MEMORY.remove(npc.getUUID());
        }
        Persona now = persona(npc);
        PacketDistributor.sendToPlayer(player, new AiNet.Role(request.entity(), now == null ? "" : now.name()));
    }

    /** Se llama al morir un NPC. */
    public static void forget(LivingEntity entity) {
        if (!(entity.level() instanceof net.minecraft.server.level.ServerLevel level)) return;
        AiData data = AiData.get(level);
        if (data.advisors.remove(entity.getUUID())) data.setDirty();
        MEMORY.remove(entity.getUUID());
    }

    /** Los civiles traen personalidad propia; el resto necesita un rol puesto con J. */
    static boolean canTalk(LivingEntity npc) {
        return npc instanceof CivilEntity || persona(npc) != null;
    }

    private static Speaker character(LivingEntity npc) {
        if (npc instanceof CivilEntity civil && civil.rank() > 0) {
            CivilProfile p = civil.profile();
            boolean mayor = civil.rank() == CivilEntity.MAYOR;
            String duty = mayor
                    ? "Gobiernas la colonia desde el Ayuntamiento. Informas con precisión y aconsejas prioridades."
                    : "Comandas todas las tropas desde la Sala de mando. Eres directo y disciplinado; informas de las "
                            + "murallas y la defensa y recuerdas lo que ha pasado. " + Command.instructions();
            return new Speaker(p.name(), p.describe() + " " + duty, p.voice(),
                    "Habla en español latino, con autoridad serena" + (mayor ? " y cercanía" : " militar"));
        }
        Persona persona = persona(npc);
        String role = persona == null ? "" : persona == Persona.OTRO
                ? npc.getPersistentData().getString(CUSTOM) : persona.style;
        if (npc instanceof CivilEntity civil) {
            CivilProfile p = civil.profile();
            String office = persona == null ? "" : " Además ocupas el cargo de " + persona.label + ": " + role + ".";
            return new Speaker(p.name(), p.describe() + office, p.voice(),
                    "Habla en español latino, en tono " + p.trait() + ", natural y cercano");
        }
        // Aldeanos y tropas: voz fija según su identificador.
        String[] voices = {"Charon", "Orus", "Kore", "Aoede"};
        return new Speaker(persona.label, "Eres " + persona.label + ". Personalidad: " + role + ".",
                voices[Math.floorMod(npc.getUUID().hashCode(), voices.length)], "Habla en español latino y natural");
    }

    /** Reserva el turno del jugador y lee la configuración; null si no se puede. */
    private static Settings begin(ServerPlayer player) {
        if (!BUSY.add(player.getUUID())) {
            reply(player, "", "Espera la respuesta anterior");
            return null;
        }
        try {
            return settings();
        } catch (IOException e) {
            BUSY.remove(player.getUUID());
            reply(player, "", "No se pudo leer config/rtscolony-ia.properties");
            return null;
        }
    }

    static void say(ServerPlayer player, AiNet.Say request) {
        String text = request.text().trim();
        if (text.isEmpty()) return;
        LivingEntity npc = npc(player, request.entity());
        if (!request.design() && (npc == null || !canTalk(npc))) {
            reply(player, "", "Ese NPC no tiene personalidad: elige un rol");
            return;
        }
        if (text.equals(AiNet.REPORT) && npc instanceof CivilEntity civil && civil.rank() > 0) {
            report(player, civil); // datos del juego tal cual: no usa la IA ni necesita clave
            return;
        }
        Settings settings = begin(player);
        if (settings == null) return;
        reply(player, "Tú", text);
        MinecraftServer server = player.getServer();
        UUID playerId = player.getUUID();
        if (request.design()) design(server, playerId, settings.chat(), text, request.size() == 2 ? 2 : 1);
        else talk(server, playerId, settings, npc, text, false);
    }

    /** Una frase dicha por el chat de voz: se transcribe y se contesta. */
    static void heard(ServerPlayer player, LivingEntity npc, short[] audio) {
        Settings settings = begin(player);
        if (settings == null) return;
        MinecraftServer server = player.getServer();
        UUID playerId = player.getUUID();
        EXECUTOR.execute(() -> {
            String text = "", error = null;
            try {
                text = VoiceApi.transcribe(settings.hearing(), settings.hearingModel(), audio);
            } catch (AiClient.AiException e) {
                error = e.getMessage();
            }
            String heard = text.substring(0, Math.min(300, text.length())), problem = error;
            server.execute(() -> {
                ServerPlayer now = server.getPlayerList().getPlayer(playerId);
                if (now == null || heard.isBlank() || !npc.isAlive()) {
                    BUSY.remove(playerId);
                    if (now != null && problem != null) spoken(now, "", problem);
                    return;
                }
                spoken(now, "Tú", heard);
                talk(server, playerId, settings, npc, heard, true);
            });
        });
    }

    /** Guarda la línea en el historial (J) y, como en voz no hay pantalla abierta, la escribe en el chat. */
    private static void spoken(ServerPlayer player, String speaker, String text) {
        reply(player, speaker, text);
        player.sendSystemMessage(Component.literal((speaker.isEmpty() ? "" : speaker + ": ")
                + text.replaceAll("[§\\r]", "")));
    }

    private static void talk(MinecraftServer server, UUID playerId, Settings settings,
                             LivingEntity npc, String text, boolean aloud) {
        UUID npcId = npc.getUUID();
        Speaker who = character(npc);
        List<AiClient.Message> messages = new ArrayList<>();
        int rank = npc instanceof CivilEntity c ? c.rank() : 0;
        ServerPlayer asker = server.getPlayerList().getPlayer(playerId);
        String state = Colony.get(server.overworld()).summary();
        if (rank > 0 && asker != null) {
            state = String.join(". ", facts(server, asker, rank))
                    + ". Usa SOLO estos datos para cifras y hechos; si algo no está aquí, di que no lo sabes.";
        }
        messages.add(new AiClient.Message("system", who.prompt() + " Vives en una colonia fortificada de la Frontera, "
                + "un mundo post-apocalíptico de ruinas, infectados, armas modernas recuperadas y viejas máquinas de "
                + "vapor: hay murallas, torres y raciones contadas. El tono es de tensión y esperanza, con algo de "
                + "humor; sin gore, sin desesperación extrema ni crueldad. Responde en "
                + "español, en tu personaje, en " + (rank > 0 ? 70 : 40) + " palabras o menos, sin markdown ni acotaciones. "
                + (rank == CivilEntity.COMMANDER ? "" : "No puedes ejecutar órdenes del juego, solo conversar y aconsejar. ")
                + "Estado actual de la colonia: " + state
                + (npc instanceof CivilEntity ? ". " + Gesture.instructions() : "")));
        Deque<AiClient.Message> memory = MEMORY.computeIfAbsent(npcId, id -> new ArrayDeque<>());
        messages.addAll(memory);
        AiClient.Message question = new AiClient.Message("user", text);
        messages.add(question);
        ServerPlayer asking = server.getPlayerList().getPlayer(playerId);
        if (asking != null && npc instanceof CivilEntity civil) civil.listen(asking, 200);
        EXECUTOR.execute(() -> {
            String answer = null, error = null;
            try {
                answer = AiClient.chat(settings.chat(), messages, 700, false);
            } catch (AiClient.AiException e) {
                error = e.getMessage();
            }
            String a = answer, problem = error;
            server.execute(() -> {
                BUSY.remove(playerId);
                if (a != null) {
                    memory.add(question);
                    memory.add(new AiClient.Message("assistant", a));
                    while (memory.size() > 6) memory.poll();
                }
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                // El gesto va en la etiqueta: se quita antes de mostrar o decir la frase.
                // Las órdenes van en etiquetas: se separan antes del gesto y de mostrar el texto.
                Command.Parsed command = a == null ? null : Command.parse(a);
                Gesture.Reply said = a == null ? null : Gesture.parse(command.text());
                if (player != null) {
                    String speaker = a != null ? who.name() : "", line = a != null ? said.text() : problem;
                    if (aloud) spoken(player, speaker, line);
                    else reply(player, speaker, line);
                }
                if (a == null) return;
                if (rank == CivilEntity.COMMANDER && player != null && npc.isAlive()) {
                    obey(server, player, command, aloud);
                }
                // Con voz (clave o audio ya en caché), el gesto empieza junto con el audio; sin ella, ahora.
                boolean voiced = Voice.available() && VoiceApi.canSpeak(settings.voiceCache(),
                        settings.voiceProvider(), settings.voiceKey(), settings.voiceModel(), who.voice(),
                        settings.voiceMap(), said.text());
                if (voiced) voice(server, playerId, settings, npc, who, said);
                else gesture(npc, player, said.gesture(), Gesture.readingTicks(said.text()));
            });
        });
    }

    /** Lo que sabe cada cargo, leído del juego en este momento. */
    private static List<String> facts(MinecraftServer server, ServerPlayer player, int rank) {
        Colony colony = Colony.get(server.overworld());
        List<String> out = new ArrayList<>(rank == CivilEntity.MAYOR
                ? colony.cityReport() : colony.warReport(server.overworld(), player));
        out.addAll(colony.history());
        return out;
    }

    private static void report(ServerPlayer player, CivilEntity official) {
        reply(player, "", "--- Informe de " + official.profile().title() + " ---");
        for (String line : facts(player.getServer(), player, official.rank())) reply(player, "", line);
    }

    private static void obey(MinecraftServer server, ServerPlayer player, Command.Parsed command, boolean aloud) {
        Colony colony = Colony.get(server.overworld());
        command.notes().forEach(colony::remember);
        for (Command.Order order : command.orders()) {
            String result = colony.command(server.overworld(), player, order);
            if (aloud) spoken(player, "", result);
            else reply(player, "", result);
        }
    }

    private static void gesture(LivingEntity npc, ServerPlayer player, Gesture gesture, int ticks) {
        if (!(npc instanceof CivilEntity civil) || !civil.isAlive()) return;
        civil.gesture(gesture, ticks);
        if (player != null) civil.listen(player, ticks + 20); // mira a quien le habla mientras contesta
    }

    /** Convierte la respuesta en audio; si falla, queda el texto y se avisa. */
    private static void voice(MinecraftServer server, UUID playerId, Settings settings,
                              LivingEntity npc, Speaker who, Gesture.Reply said) {
        EXECUTOR.execute(() -> {
            try {
                short[] audio = VoiceApi.speakCached(settings.voiceCache(), settings.voiceProvider(),
                        settings.voiceUrl(), settings.voiceKey(), settings.voiceModel(), who.voice(),
                        settings.voiceMap(), who.style(), said.text());
                server.execute(() -> {
                    Voice.play(npc, audio);
                    gesture(npc, server.getPlayerList().getPlayer(playerId), said.gesture(),
                            audio.length / (VoiceApi.RATE / 20));
                });
            } catch (AiClient.AiException e) {
                String problem = e.getMessage();
                server.execute(() -> {
                    ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                    if (player != null) spoken(player, "", problem);
                    gesture(npc, player, said.gesture(), Gesture.readingTicks(said.text()));
                });
            }
        });
    }

    private static void design(MinecraftServer server, UUID playerId, AiClient.Config config, String text, int size) {
        int side = size * 15;
        List<AiClient.Message> messages = List.of(new AiClient.Message("system", DesignSpec.prompt(side)),
                new AiClient.Message("user", text));
        ServerPlayer first = server.getPlayerList().getPlayer(playerId);
        if (first != null) reply(first, "", "Dibujando el plano... puede tardar un minuto");
        EXECUTOR.execute(() -> {
            DesignSpec.Design result = null;
            String error = null;
            try {
                result = DesignSpec.parse(AiClient.chat(config, messages, 6000, true), side);
            } catch (AiClient.AiException e) {
                error = e.getMessage();
            } catch (IllegalArgumentException e) {
                error = "El plano salió mal (" + e.getMessage() + "); intenta de nuevo";
            } catch (RuntimeException e) {
                RtsColony.LOGGER.error("Error al generar el plano", e);
                error = "No se pudo generar el plano";
            }
            DesignSpec.Design design = result;
            String problem = error;
            server.execute(() -> {
                BUSY.remove(playerId);
                ServerPlayer player = server.getPlayerList().getPlayer(playerId);
                if (design == null) {
                    if (player != null) reply(player, "", problem);
                    return;
                }
                AiData data = AiData.get(server.overworld());
                if (data.plans.size() >= AiData.MAX_DESIGNS) {
                    if (player != null) reply(player, "", "Ya hay demasiados planos guardados");
                    return;
                }
                int id = data.plans.stream().mapToInt(AiData.Plan::id).max().orElse(0) + 1;
                data.plans.add(new AiData.Plan(id, design.name(), size, design.wood(), design.stone(),
                        Structures.write(design)));
                data.setDirty();
                sync(server);
                if (player != null) {
                    reply(player, "Arquitecto", "Plano listo: " + design.name() + " (" + design.wood()
                            + " madera, " + design.stone() + " piedra). Colócalo con K, pestaña Planos.");
                }
            });
        });
    }

    /** Manda a todos los 8 planos más recientes. */
    public static void sync(MinecraftServer server) {
        List<AiData.Plan> all = AiData.get(server.overworld()).plans;
        PacketDistributor.sendToAllPlayers(new AiNet.Plans(all.subList(Math.max(0, all.size() - 8), all.size())
                .stream().map(p -> new AiNet.PlanInfo(p.id(), p.name(), p.size(), p.wood(), p.stone())).toList()));
    }
}
