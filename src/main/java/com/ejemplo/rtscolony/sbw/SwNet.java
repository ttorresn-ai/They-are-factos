package com.ejemplo.rtscolony.sbw;

import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.RtsColony;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class SwNet {
    /** Pedidos en curso: x, z, producto, segundos restantes (0: esperando sitio). */
    public static List<int[]> orders = List.of();

    public record Orders(List<int[]> list) implements CustomPacketPayload {
        public static final Type<Orders> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "sw_orders"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Orders> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    p.list.forEach(buf::writeVarIntArray);
                },
                buf -> {
                    List<int[]> list = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) list.add(buf.readVarIntArray());
                    return new Orders(list);
                });

        @Override
        public Type<Orders> type() {
            return TYPE;
        }
    }

    public record Produce(int cx, int cz, int product) implements CustomPacketPayload {
        public static final Type<Produce> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "sw_produce"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Produce> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeInt(p.cx);
                    buf.writeInt(p.cz);
                    buf.writeVarInt(p.product);
                },
                buf -> new Produce(buf.readInt(), buf.readInt(), buf.readVarInt()));

        @Override
        public Type<Produce> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Orders.TYPE, Orders.CODEC,
                (payload, context) -> context.enqueueWork(() -> orders = payload.list()));
        registrar.playToServer(Produce.TYPE, Produce.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || player.isSpectator() || !player.isAlive()
                    || player.level().dimension() != Level.OVERWORLD) return;
            SwProduct[] all = SwProduct.values();
            if (payload.product() < 0 || payload.product() >= all.length) return;
            player.displayClientMessage(Component.literal(Colony.get(player.serverLevel())
                    .produce(player, payload.cx(), payload.cz(), all[payload.product()])), true);
        }));
    }
}
