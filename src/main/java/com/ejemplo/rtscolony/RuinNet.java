package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Edificios de CityWorld que ve el cliente. */
public final class RuinNet {
    private RuinNet() {}

    public static List<Mark> marks = List.of();

    /** state: -1 sin explorar; si no, una de las constantes de Ruins. life: porcentaje si está infestado. */
    public record Mark(int x, int z, int y, int height, int kind, int state, int people, int life, int danger) {}

    /** Ruinas infestadas y cajas de planos fuera de la ciudad que ve el cliente. */
    public static List<Site> sites = List.of();

    public record Site(int x, int y, int z, int side, int height, String name, int life, int wood, int stone) {}

    /** Reparar la ruina purgada que empieza en esa esquina. */
    public record Repair(int x, int z) implements CustomPacketPayload {
        public static final Type<Repair> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "repair_site"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Repair> CODEC = StreamCodec.of(
                (buf, r) -> {
                    buf.writeInt(r.x);
                    buf.writeInt(r.z);
                },
                buf -> new Repair(buf.readInt(), buf.readInt()));

        @Override
        public Type<Repair> type() {
            return TYPE;
        }
    }

    public record Sites(List<Site> list) implements CustomPacketPayload {
        public static final Type<Sites> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "sites"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sites> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    for (Site s : p.list) {
                        for (int v : new int[] {s.x, s.y, s.z, s.side, s.height, s.life, s.wood, s.stone}) buf.writeInt(v);
                        buf.writeUtf(s.name);
                    }
                },
                buf -> {
                    List<Site> list = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        int x = buf.readInt(), y = buf.readInt(), z = buf.readInt(),
                                side = buf.readInt(), height = buf.readInt(), life = buf.readInt(),
                                wood = buf.readInt(), stone = buf.readInt();
                        list.add(new Site(x, y, z, side, height, buf.readUtf(), life, wood, stone));
                    }
                    return new Sites(list);
                });

        @Override
        public Type<Sites> type() {
            return TYPE;
        }
    }

    public record Marks(List<Mark> list) implements CustomPacketPayload {
        public static final Type<Marks> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "ruins"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Marks> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    for (Mark m : p.list) {
                        for (int v : new int[] {m.x, m.z, m.y, m.height, m.kind, m.state, m.people, m.life, m.danger}) {
                            buf.writeInt(v);
                        }
                    }
                },
                buf -> {
                    List<Mark> list = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        list.add(new Mark(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                                buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt()));
                    }
                    return new Marks(list);
                });

        @Override
        public Type<Marks> type() {
            return TYPE;
        }
    }

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Marks.TYPE, Marks.CODEC,
                (payload, context) -> context.enqueueWork(() -> marks = payload.list()));
        registrar.playToServer(Repair.TYPE, Repair.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof net.minecraft.server.level.ServerPlayer player) || player.isSpectator()
                    || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
            String message = Ruins.get(player.serverLevel()).reclaim(player.serverLevel(), payload.x(), payload.z());
            if (message == null) {
                message = Outposts.get(player.serverLevel()).repair(player.serverLevel(), payload.x(), payload.z());
            }
            player.displayClientMessage(net.minecraft.network.chat.Component.literal(message), true);
        }));
        registrar.playToClient(Sites.TYPE, Sites.CODEC,
                (payload, context) -> context.enqueueWork(() -> sites = payload.list()));
    }
}
