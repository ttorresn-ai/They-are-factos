package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class TroopNet {
    /** Tropas propias conocidas por el cliente. */
    public static List<Unit> units = List.of();

    public record Unit(UUID id, double x, double y, double z, int kind, float health, float maxHealth, int stance,
            int posture, boolean rearguard, List<Rutas.Paso> route) {}

    public record Troops(List<Unit> list) implements CustomPacketPayload {
        public static final Type<Troops> TYPE = TroopNet.type("troops");
        public static final StreamCodec<RegistryFriendlyByteBuf, Troops> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    for (Unit u : p.list) {
                        buf.writeUUID(u.id());
                        buf.writeDouble(u.x());
                        buf.writeDouble(u.y());
                        buf.writeDouble(u.z());
                        buf.writeVarInt(u.kind());
                        buf.writeFloat(u.health());
                        buf.writeFloat(u.maxHealth());
                        buf.writeVarInt(u.stance());
                        buf.writeVarInt(u.posture());
                        buf.writeBoolean(u.rearguard());
                        buf.writeVarInt(u.route().size());
                        for (Rutas.Paso s : u.route()) {
                            buf.writeFloat((float) s.x());
                            buf.writeFloat((float) s.y());
                            buf.writeFloat((float) s.z());
                            buf.writeByte(s.tipo());
                            buf.writeBoolean(s.nodo());
                        }
                    }
                },
                buf -> {
                    List<Unit> list = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        list.add(new Unit(buf.readUUID(), buf.readDouble(), buf.readDouble(), buf.readDouble(),
                                buf.readVarInt(), buf.readFloat(), buf.readFloat(), buf.readVarInt(), buf.readVarInt(),
                                buf.readBoolean(), readRoute(buf)));
                    }
                    return new Troops(list);
                });

        @Override
        public Type<Troops> type() {
            return TYPE;
        }
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> type(String name) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, name));
    }

    private static void writeIds(RegistryFriendlyByteBuf buf, List<UUID> ids) {
        buf.writeVarInt(ids.size());
        ids.forEach(buf::writeUUID);
    }

    private static List<UUID> readIds(RegistryFriendlyByteBuf buf) {
        int size = Math.min(256, buf.readVarInt());
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < size; i++) ids.add(buf.readUUID());
        return ids;
    }

    private static List<Rutas.Paso> readRoute(RegistryFriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<Rutas.Paso> route = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            route.add(new Rutas.Paso(buf.readFloat(), buf.readFloat(), buf.readFloat(), buf.readByte(),
                    buf.readBoolean()));
        }
        return route;
    }

    public static final int STOP = 0, HOLD = 1, DISMISS = 2, BOARD = 3, RESUPPLY = 4;

    public record Command(List<UUID> ids, int action) implements CustomPacketPayload {
        public static final Type<Command> TYPE = TroopNet.type("troop_command");
        public static final StreamCodec<RegistryFriendlyByteBuf, Command> CODEC = StreamCodec.of(
                (buf, c) -> {
                    writeIds(buf, c.ids);
                    buf.writeVarInt(c.action);
                },
                buf -> new Command(readIds(buf), buf.readVarInt()));

        @Override
        public Type<Command> type() {
            return TYPE;
        }
    }

    public record Cancel(int cx, int cz, int index) implements CustomPacketPayload {
        public static final Type<Cancel> TYPE = TroopNet.type("cancel_training");
        public static final StreamCodec<RegistryFriendlyByteBuf, Cancel> CODEC = StreamCodec.of(
                (buf, c) -> {
                    buf.writeInt(c.cx);
                    buf.writeInt(c.cz);
                    buf.writeVarInt(c.index);
                },
                buf -> new Cancel(buf.readInt(), buf.readInt(), buf.readVarInt()));

        @Override
        public Type<Cancel> type() {
            return TYPE;
        }
    }

    public record SetRally(int cx, int cz, int x, int z) implements CustomPacketPayload {
        public static final Type<SetRally> TYPE = TroopNet.type("set_rally");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetRally> CODEC = StreamCodec.of(
                (buf, r) -> {
                    buf.writeInt(r.cx);
                    buf.writeInt(r.cz);
                    buf.writeInt(r.x);
                    buf.writeInt(r.z);
                },
                buf -> new SetRally(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()));

        @Override
        public Type<SetRally> type() {
            return TYPE;
        }
    }

    public record Ready(int kind) implements CustomPacketPayload {
        public static final Type<Ready> TYPE = TroopNet.type("unit_ready");
        public static final StreamCodec<RegistryFriendlyByteBuf, Ready> CODEC = StreamCodec.of(
                (buf, r) -> buf.writeVarInt(r.kind), buf -> new Ready(buf.readVarInt()));

        @Override
        public Type<Ready> type() {
            return TYPE;
        }
    }

    public record Training(int cx, int cz, List<Integer> kinds, int seconds) {}

    public record Rally(int cx, int cz, int x, int z) {}

    /** Plazas, mantenimiento, colas y puntos de reunión conocidos por el cliente. */
    public static ArmyInfo army = new ArmyInfo(0, 0, 0, List.of(), List.of());

    public record ArmyInfo(int used, int limit, int upkeep, List<Training> queues, List<Rally> rallies)
            implements CustomPacketPayload {
        public static final Type<ArmyInfo> TYPE = TroopNet.type("army_info");
        public static final StreamCodec<RegistryFriendlyByteBuf, ArmyInfo> CODEC = StreamCodec.of(
                (buf, a) -> {
                    buf.writeVarInt(a.used);
                    buf.writeVarInt(a.limit);
                    buf.writeVarInt(a.upkeep);
                    buf.writeVarInt(a.queues.size());
                    for (Training t : a.queues) {
                        buf.writeInt(t.cx());
                        buf.writeInt(t.cz());
                        buf.writeVarInt(t.seconds());
                        buf.writeVarInt(t.kinds().size());
                        t.kinds().forEach(buf::writeVarInt);
                    }
                    buf.writeVarInt(a.rallies.size());
                    for (Rally r : a.rallies) {
                        buf.writeInt(r.cx());
                        buf.writeInt(r.cz());
                        buf.writeInt(r.x());
                        buf.writeInt(r.z());
                    }
                },
                buf -> {
                    int used = buf.readVarInt(), limit = buf.readVarInt(), upkeep = buf.readVarInt();
                    List<Training> queues = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        int cx = buf.readInt(), cz = buf.readInt(), seconds = buf.readVarInt();
                        List<Integer> kinds = new ArrayList<>();
                        for (int k = buf.readVarInt(); k > 0; k--) kinds.add(buf.readVarInt());
                        queues.add(new Training(cx, cz, kinds, seconds));
                    }
                    List<Rally> rallies = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        rallies.add(new Rally(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()));
                    }
                    return new ArmyInfo(used, limit, upkeep, queues, rallies);
                });

        @Override
        public Type<ArmyInfo> type() {
            return TYPE;
        }
    }

    /** Investigaciones conocidas por el cliente: máscara de hechas, en curso (-1) y segundos. */
    public static Progress research = new Progress(0L, -1, 0);

    public record Progress(long done, int current, int seconds) implements CustomPacketPayload {
        public static final Type<Progress> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "progress"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Progress> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeLong(p.done);
                    buf.writeInt(p.current);
                    buf.writeInt(p.seconds);
                },
                buf -> new Progress(buf.readLong(), buf.readInt(), buf.readInt()));

        public boolean has(Research r) {
            return r == null || (done & 1L << r.ordinal()) != 0;
        }

        @Override
        public Type<Progress> type() {
            return TYPE;
        }
    }

    public record Study(int research) implements CustomPacketPayload {
        public static final Type<Study> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "study"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Study> CODEC = StreamCodec.of(
                (buf, s) -> buf.writeVarInt(s.research),
                buf -> new Study(buf.readVarInt()));

        @Override
        public Type<Study> type() {
            return TYPE;
        }
    }

    public static final int MOVE = 0, ATTACK = 1, PATROL = 2;

    public record Order(List<UUID> ids, int x, int z, int mode, boolean queue, int formation, float rumbo,
            int frente) implements CustomPacketPayload {
        public static final Type<Order> TYPE = TroopNet.type("order");
        public static final StreamCodec<RegistryFriendlyByteBuf, Order> CODEC = StreamCodec.of(
                (buf, o) -> {
                    writeIds(buf, o.ids);
                    buf.writeInt(o.x);
                    buf.writeInt(o.z);
                    buf.writeVarInt(o.mode);
                    buf.writeBoolean(o.queue);
                    buf.writeVarInt(o.formation);
                    buf.writeFloat(o.rumbo);
                    buf.writeVarInt(o.frente);
                },
                buf -> new Order(readIds(buf), buf.readInt(), buf.readInt(), buf.readVarInt(), buf.readBoolean(),
                        buf.readVarInt(), buf.readFloat(), buf.readVarInt()));

        @Override
        public Type<Order> type() {
            return TYPE;
        }
    }

    /** Atacar a un enemigo concreto, por su id de entidad. */
    public record Focus(List<UUID> ids, int entity, boolean queue) implements CustomPacketPayload {
        public static final Type<Focus> TYPE = TroopNet.type("focus");
        public static final StreamCodec<RegistryFriendlyByteBuf, Focus> CODEC = StreamCodec.of(
                (buf, f) -> {
                    writeIds(buf, f.ids);
                    buf.writeVarInt(f.entity);
                    buf.writeBoolean(f.queue);
                },
                buf -> new Focus(readIds(buf), buf.readVarInt(), buf.readBoolean()));

        @Override
        public Type<Focus> type() {
            return TYPE;
        }
    }

    /** Atacar a un zombi que se ve como punto, por el identificador del punto. */
    public record FocusDot(List<UUID> ids, int dot, boolean queue) implements CustomPacketPayload {
        public static final Type<FocusDot> TYPE = TroopNet.type("focus_dot");
        public static final StreamCodec<RegistryFriendlyByteBuf, FocusDot> CODEC = StreamCodec.of(
                (buf, f) -> {
                    writeIds(buf, f.ids);
                    buf.writeVarInt(f.dot);
                    buf.writeBoolean(f.queue);
                },
                buf -> new FocusDot(readIds(buf), buf.readVarInt(), buf.readBoolean()));

        @Override
        public Type<FocusDot> type() {
            return TYPE;
        }
    }

    /** Tomar el control de una unidad; el UUID nulo lo suelta. */
    public record Possess(UUID id) implements CustomPacketPayload {
        public static final Type<Possess> TYPE = TroopNet.type("possess");
        public static final StreamCodec<RegistryFriendlyByteBuf, Possess> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeUUID(p.id), buf -> new Possess(buf.readUUID()));

        @Override
        public Type<Possess> type() {
            return TYPE;
        }
    }

    public record Possessed(int kind) implements CustomPacketPayload {
        public static final Type<Possessed> TYPE = TroopNet.type("possessed");
        public static final StreamCodec<RegistryFriendlyByteBuf, Possessed> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeInt(p.kind), buf -> new Possessed(buf.readInt()));

        @Override
        public Type<Possessed> type() {
            return TYPE;
        }
    }

    public record Reform(List<UUID> ids, int formation) implements CustomPacketPayload {
        public static final Type<Reform> TYPE = TroopNet.type("reform");
        public static final StreamCodec<RegistryFriendlyByteBuf, Reform> CODEC = StreamCodec.of(
                (buf, r) -> {
                    writeIds(buf, r.ids);
                    buf.writeVarInt(r.formation);
                },
                buf -> new Reform(readIds(buf), buf.readVarInt()));

        @Override
        public Type<Reform> type() {
            return TYPE;
        }
    }

    public record SetPosture(List<UUID> ids, int posture) implements CustomPacketPayload {
        public static final Type<SetPosture> TYPE = TroopNet.type("posture");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetPosture> CODEC = StreamCodec.of(
                (buf, p) -> {
                    writeIds(buf, p.ids);
                    buf.writeVarInt(p.posture);
                },
                buf -> new SetPosture(readIds(buf), buf.readVarInt()));

        @Override
        public Type<SetPosture> type() {
            return TYPE;
        }
    }

    /** Marca o desmarca a las tropas como retaguardia (T35). */
    public record SetRearguard(List<UUID> ids, boolean rearguard) implements CustomPacketPayload {
        public static final Type<SetRearguard> TYPE = TroopNet.type("rearguard");
        public static final StreamCodec<RegistryFriendlyByteBuf, SetRearguard> CODEC = StreamCodec.of(
                (buf, p) -> {
                    writeIds(buf, p.ids);
                    buf.writeBoolean(p.rearguard);
                },
                buf -> new SetRearguard(readIds(buf), buf.readBoolean()));

        @Override
        public Type<SetRearguard> type() {
            return TYPE;
        }
    }

    public record Recruit(int cx, int cz, int kind) implements CustomPacketPayload {
        public static final Type<Recruit> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "recruit"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Recruit> CODEC = StreamCodec.of(
                (buf, r) -> {
                    buf.writeInt(r.cx);
                    buf.writeInt(r.cz);
                    buf.writeVarInt(r.kind);
                },
                buf -> new Recruit(buf.readInt(), buf.readInt(), buf.readVarInt()));

        @Override
        public Type<Recruit> type() {
            return TYPE;
        }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Troops.TYPE, Troops.CODEC,
                (payload, context) -> context.enqueueWork(() -> units = payload.list()));
        registrar.playToClient(Progress.TYPE, Progress.CODEC,
                (payload, context) -> context.enqueueWork(() -> research = payload));
        registrar.playToServer(Study.TYPE, Study.CODEC, (payload, context) -> context.enqueueWork(() -> {
            // La investigación solo necesita que se valida al jugador y el índice.
            if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) return;
            if (player.level().dimension() != Level.OVERWORLD) return;
            Research[] all = Research.values();
            if (payload.research() < 0 || payload.research() >= all.length) return;
            say(player, Colony.get(player.serverLevel()).study(player.serverLevel(), all[payload.research()]));
        }));
        registrar.playToServer(Order.TYPE, Order.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            BlockPos column = new BlockPos(payload.x(), 0, payload.z());
            var far = com.ejemplo.rtscolony.army.VirtualArmy.get(player.serverLevel());
            if (far.order(player, payload.ids(), payload.x(), payload.z(), payload.mode(), payload.queue()) > 0
                    && payload.ids().stream().allMatch(id -> player.serverLevel().getEntity(id) == null)) return;
            boolean loaded = player.serverLevel().isLoaded(column);
            Ruins.Order ruin = Ruins.get(player.serverLevel()).command(player.serverLevel(), column, payload.ids(),
                    payload.mode() == ATTACK);
            BlockPos ground = ruin != null ? ruin.ground() : loaded ? player.serverLevel()
                    .getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below()
                    : com.ejemplo.rtscolony.army.Army.groundFor(player, payload.ids(), column);
            // Clic de marcha sobre un vehículo: subir a él.
            if (loaded && ruin == null && payload.mode() == MOVE && com.ejemplo.rtscolony.sbw.SwBridge.available()) {
                var above = new net.minecraft.world.phys.AABB(ground).expandTowards(0, 2, 0);
                for (Entity vehicle : com.ejemplo.rtscolony.sbw.SwBridge.vehicles(player.serverLevel(), above)) {
                    if (com.ejemplo.rtscolony.army.Army.boardInto(player, payload.ids(), vehicle)) return;
                }
            }
            if (ruin != null && ruin.target() != null
                    && com.ejemplo.rtscolony.army.Army.attack(player, payload.ids(), ruin.target(), payload.queue())) return;
            if (ruin == null && payload.mode() == MOVE && com.ejemplo.rtscolony.army.Army
                    .garrison(player, payload.ids(), column, ground, payload.queue())) {
                CombatFx.send(player.serverLevel(), CombatFx.Kind.ORDER_MOVE, ground.above(), 0);
                return;
            }
            if (!com.ejemplo.rtscolony.army.Army.order(player, payload.ids(), ground, payload.mode() == ATTACK || ruin != null && ruin.target() != null,
                    payload.mode() == PATROL, payload.queue(), payload.formation(),
                    payload.rumbo(), Math.clamp(payload.frente(), 0, 64))) {
                say(player, "No se pudo dar la orden");
            } else {
                CombatFx.send(player.serverLevel(), payload.mode() == ATTACK ? CombatFx.Kind.ORDER_ATTACK
                        : CombatFx.Kind.ORDER_MOVE, ground.above(), 0);
            }
        }));
        registrar.playToServer(Focus.TYPE, Focus.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            if (player.serverLevel().getEntity(payload.entity()) instanceof net.minecraft.world.entity.LivingEntity t
                    && t instanceof net.minecraft.world.entity.monster.Enemy && t.isAlive()
                    && com.ejemplo.rtscolony.army.Army.attack(player, payload.ids(), t, payload.queue())) {
                CombatFx.send(player.serverLevel(), CombatFx.Kind.ORDER_ATTACK, t.blockPosition(), 0);
            }
        }));
        registrar.playToServer(FocusDot.TYPE, FocusDot.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            ServerLevel level = player.serverLevel();
            FronteraDots dots = FronteraDots.get(level);
            net.minecraft.world.phys.Vec3 at = dots.position(payload.dot());
            if (at == null) { // justo pasó a ser entidad
                var mob = dots.entity(level, payload.dot());
                if (mob != null && com.ejemplo.rtscolony.army.Army.attack(player, payload.ids(), mob, payload.queue())) {
                    CombatFx.send(level, CombatFx.Kind.ORDER_ATTACK, mob.blockPosition(), 0);
                }
                return;
            }
            BlockPos ground = BlockPos.containing(at.x, at.y - 1, at.z);
            // Las unidades lejanas marchan a donde está ahora.
            int far = com.ejemplo.rtscolony.army.VirtualArmy.get(level)
                    .order(player, payload.ids(), ground.getX(), ground.getZ(), ATTACK, payload.queue());
            if (com.ejemplo.rtscolony.army.Army.hunt(player, payload.ids(), payload.dot(), at, payload.queue())
                    || far > 0) {
                CombatFx.send(level, CombatFx.Kind.ORDER_ATTACK, ground.above(), 0);
            }
        }));
        registrar.playToServer(SetPosture.TYPE, SetPosture.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            com.ejemplo.rtscolony.army.Army.posture(player, payload.ids(), payload.posture());
            com.ejemplo.rtscolony.army.VirtualArmy.get(player.serverLevel())
                    .posture(player, payload.ids(), payload.posture());
        }));
        registrar.playToServer(SetRearguard.TYPE, SetRearguard.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            com.ejemplo.rtscolony.army.Army.rearguard(player, payload.ids(), payload.rearguard());
            com.ejemplo.rtscolony.army.VirtualArmy.get(player.serverLevel())
                    .rearguard(player, payload.ids(), payload.rearguard());
        }));
        registrar.playToServer(Reform.TYPE, Reform.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            com.ejemplo.rtscolony.army.Army.reform(player, payload.ids(), payload.formation());
        }));
        registrar.playToServer(Possess.TYPE, Possess.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player)) return;
            if (payload.id().equals(new UUID(0, 0))) com.ejemplo.rtscolony.army.Possession.release(player, false);
            else if (allowed(player)) com.ejemplo.rtscolony.army.Possession.possess(player, payload.id());
        }));
        registrar.playToClient(Possessed.TYPE, Possessed.CODEC, (payload, context) -> context.enqueueWork(
                () -> com.ejemplo.rtscolony.client.ControlClient.possessed(payload.kind())));
        registrar.playToClient(ArmyInfo.TYPE, ArmyInfo.CODEC,
                (payload, context) -> context.enqueueWork(() -> army = payload));
        registrar.playToClient(Ready.TYPE, Ready.CODEC, (payload, context) -> context.enqueueWork(
                () -> com.ejemplo.rtscolony.client.ClientSetup.unitReady(payload.kind())));
        registrar.playToServer(Command.TYPE, Command.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            if (payload.action() == DISMISS) com.ejemplo.rtscolony.army.Army.dismiss(player, payload.ids());
            else if (payload.action() == BOARD) say(player, com.ejemplo.rtscolony.army.Army.toggleBoard(player, payload.ids()));
            else if (payload.action() == RESUPPLY) say(player, com.ejemplo.rtscolony.army.Army.resupply(player, payload.ids()));
            else com.ejemplo.rtscolony.army.Army.stop(player, payload.ids(), payload.action() == HOLD);
            var far = com.ejemplo.rtscolony.army.VirtualArmy.get(player.serverLevel());
            if (payload.action() == DISMISS) far.dismiss(player, payload.ids());
            else far.stop(player, payload.ids(), payload.action() == HOLD);
        }));
        registrar.playToServer(Cancel.TYPE, Cancel.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            Colony.get(player.serverLevel()).cancelTraining(payload.cx(), payload.cz(), payload.index());
        }));
        registrar.playToServer(SetRally.TYPE, SetRally.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            BlockPos column = new BlockPos(payload.x(), 0, payload.z());
            if (!player.serverLevel().isLoaded(column)) {
                say(player, "Esa zona no está cargada");
                return;
            }
            say(player, Colony.get(player.serverLevel()).setRally(payload.cx(), payload.cz(), player.serverLevel()
                    .getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below()));
        }));
        registrar.playToServer(Recruit.TYPE, Recruit.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            UnitKind[] kinds = UnitKind.values();
            if (payload.kind() < 0 || payload.kind() >= kinds.length) return;
            say(player, Colony.get(player.serverLevel())
                    .recruit(player, payload.cx(), payload.cz(), kinds[payload.kind()]));
        }));
    }

    private static boolean allowed(ServerPlayer player) {
        if (player.isSpectator() || !player.isAlive() || player.level().dimension() != Level.OVERWORLD) {
            return false;
        }
        return true;
    }

    private static void say(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), true);
    }

    private static final SyncGate.PerPlayer<Troops> SENT = new SyncGate.PerPlayer<>();

    /** El cliente vacía sus tropas al salir: al volver a entrar hay que mandárselas de nuevo. */
    static void resend(UUID player) {
        SENT.forget(player);
    }

    /** Cada segundo manda a cada jugador sus unidades cargadas, solo si cambiaron. */
    static void sync(ServerLevel level) {
        if (level.getGameTime() % 20 != 0) return;
        List<ServerPlayer> players = level.players();
        if (players.isEmpty()) {
            SENT.retain(List.of());
            return;
        }
        // Un solo recorrido de entidades para todos los jugadores (antes era uno por jugador).
        Map<UUID, List<Unit>> owned = new HashMap<>();
        for (Entity e : level.getAllEntities()) {
            if (e instanceof com.ejemplo.rtscolony.army.SoldierEntity s) {
                UUID owner = s.getOwnerUUID();
                if (owner != null) {
                    owned.computeIfAbsent(owner, k -> new ArrayList<>())
                            .add(new Unit(e.getUUID(), e.getX(), e.getY(), e.getZ(), s.kind().ordinal(),
                                    s.getHealth(), s.getMaxHealth(), s.stance(), s.posture(), s.rearguard(),
                                    s.mapRoute()));
                }
            }
        }
        var virtual = com.ejemplo.rtscolony.army.VirtualArmy.get(level);
        List<UUID> online = new ArrayList<>(players.size());
        for (ServerPlayer player : players) {
            UUID id = player.getUUID();
            online.add(id);
            List<Unit> mine = owned.get(id);
            if (mine == null) mine = new ArrayList<>();
            virtual.addTo(player, mine);
            Troops packet = new Troops(mine);
            if (SENT.shouldSend(id, packet)) PacketDistributor.sendToPlayer(player, packet);
        }
        SENT.retain(online);
    }
}
