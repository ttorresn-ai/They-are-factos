package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class TroopNet {
    /** Tropas propias conocidas por el cliente. */
    public static List<Unit> units = List.of();

    public record Unit(UUID id, double x, double y, double z) {}

    public record Troops(List<Unit> list) implements CustomPacketPayload {
        public static final Type<Troops> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "troops"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Troops> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    for (Unit u : p.list) {
                        buf.writeUUID(u.id());
                        buf.writeDouble(u.x());
                        buf.writeDouble(u.y());
                        buf.writeDouble(u.z());
                    }
                },
                buf -> {
                    List<Unit> list = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        list.add(new Unit(buf.readUUID(), buf.readDouble(), buf.readDouble(), buf.readDouble()));
                    }
                    return new Troops(list);
                });

        @Override
        public Type<Troops> type() {
            return TYPE;
        }
    }

    /** Investigaciones conocidas por el cliente: máscara de hechas, en curso (-1) y segundos. */
    public static Progress research = new Progress(0, -1, 0);

    public record Progress(int done, int current, int seconds) implements CustomPacketPayload {
        public static final Type<Progress> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "progress"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Progress> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeInt(p.done);
                    buf.writeInt(p.current);
                    buf.writeInt(p.seconds);
                },
                buf -> new Progress(buf.readInt(), buf.readInt(), buf.readInt()));

        public boolean has(Research r) {
            return r == null || (done & 1 << r.ordinal()) != 0;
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

    public record Order(List<UUID> ids, int x, int z, boolean attack, boolean queue)
            implements CustomPacketPayload {
        public static final Type<Order> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "order"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Order> CODEC = StreamCodec.of(
                (buf, o) -> {
                    buf.writeVarInt(o.ids.size());
                    o.ids.forEach(buf::writeUUID);
                    buf.writeInt(o.x);
                    buf.writeInt(o.z);
                    buf.writeBoolean(o.attack);
                    buf.writeBoolean(o.queue);
                },
                buf -> {
                    int size = Math.min(256, buf.readVarInt());
                    List<UUID> ids = new ArrayList<>();
                    for (int i = 0; i < size; i++) ids.add(buf.readUUID());
                    return new Order(ids, buf.readInt(), buf.readInt(), buf.readBoolean(), buf.readBoolean());
                });

        @Override
        public Type<Order> type() {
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
            // La investigación no depende de HYW; solo se valida al jugador y el índice.
            if (!(context.player() instanceof ServerPlayer player) || player.isSpectator()) return;
            if (player.level().dimension() != Level.OVERWORLD) return;
            Research[] all = Research.values();
            if (payload.research() < 0 || payload.research() >= all.length) return;
            say(player, Colony.get(player.serverLevel()).study(all[payload.research()]));
        }));
        registrar.playToServer(Order.TYPE, Order.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            BlockPos column = new BlockPos(payload.x(), 0, payload.z());
            if (!player.serverLevel().isLoaded(column)) {
                say(player, "Esa zona no está cargada");
                return;
            }
            BlockPos ground = player.serverLevel()
                    .getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, column).below();
            if (!HywBridge.order(player, payload.ids(), ground, payload.attack(), payload.queue())) {
                say(player, "No se pudo dar la orden");
            }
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
        if (!HywBridge.available()) {
            say(player, "Falta Hundred Years Warfare");
            return false;
        }
        return true;
    }

    private static void say(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), true);
    }

    /** Cada segundo manda a cada jugador sus unidades de HYW cargadas. */
    static void sync(ServerLevel level) {
        if (level.getGameTime() % 20 != 0 || !HywBridge.available()) return;
        for (ServerPlayer player : level.players()) {
            List<Unit> mine = new ArrayList<>();
            for (Entity e : level.getAllEntities()) {
                if (e instanceof OwnableEntity owned && player.getUUID().equals(owned.getOwnerUUID())
                        && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).getNamespace()
                                .equals("hundred_years_war")) {
                    mine.add(new Unit(e.getUUID(), e.getX(), e.getY(), e.getZ()));
                }
            }
            PacketDistributor.sendToPlayer(player, new Troops(mine));
        }
    }
}
