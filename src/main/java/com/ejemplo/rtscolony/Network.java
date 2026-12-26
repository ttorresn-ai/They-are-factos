package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

public final class Network {
    /** Último estado recibido; lo lee la interfaz del cliente. */
    public static Sync latest = new Sync(0, 0, 0, 0, 0, 0, false, BlockPos.ZERO);

    /** Edificios conocidos por el cliente. */
    public static List<Info> buildings = List.of();

    public record Info(int type, int cx, int cz, int level, int height, int defense, int maxDefense,
                       int health, int maxHealth, boolean complete, boolean infected) {
        public BuildingType buildingType() {
            return BuildingType.values()[type];
        }

        private void write(RegistryFriendlyByteBuf buf) {
            for (int v : new int[] {type, cx, cz, level, height, defense, maxDefense, health, maxHealth}) {
                buf.writeInt(v); // las celdas pueden ser negativas
            }
            buf.writeBoolean(complete);
            buf.writeBoolean(infected);
        }

        private static Info read(RegistryFriendlyByteBuf buf) {
            return new Info(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readBoolean(), buf.readBoolean());
        }
    }

    public record Buildings(List<Info> list) implements CustomPacketPayload {
        public static final Type<Buildings> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "buildings"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Buildings> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    p.list.forEach(info -> info.write(buf));
                },
                buf -> {
                    int size = buf.readVarInt();
                    List<Info> list = new ArrayList<>();
                    for (int i = 0; i < size; i++) list.add(Info.read(buf));
                    return new Buildings(list);
                });

        @Override
        public Type<Buildings> type() {
            return TYPE;
        }
    }

    public record Wire(BlockPos from, BlockPos to) {}

    /** Último estado de la red eléctrica recibido. */
    public static Power power = new Power(0, 0, 0, 0, List.of(), List.of());

    public record Power(int energy, int capacity, int generation, int demand,
                        List<int[]> covered, List<Wire> wires) implements CustomPacketPayload {
        public static final Type<Power> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "power"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Power> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.energy);
                    buf.writeVarInt(p.capacity);
                    buf.writeVarInt(p.generation);
                    buf.writeVarInt(p.demand);
                    buf.writeVarInt(p.covered.size());
                    for (int[] c : p.covered) {
                        buf.writeInt(c[0]);
                        buf.writeInt(c[1]);
                    }
                    buf.writeVarInt(p.wires.size());
                    for (Wire w : p.wires) {
                        buf.writeBlockPos(w.from());
                        buf.writeBlockPos(w.to());
                    }
                },
                buf -> {
                    int energy = buf.readVarInt(), capacity = buf.readVarInt();
                    int generation = buf.readVarInt(), demand = buf.readVarInt();
                    List<int[]> covered = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) covered.add(new int[] {buf.readInt(), buf.readInt()});
                    List<Wire> wires = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) wires.add(new Wire(buf.readBlockPos(), buf.readBlockPos()));
                    return new Power(energy, capacity, generation, demand, covered, wires);
                });

        @Override
        public Type<Power> type() {
            return TYPE;
        }
    }

    public static void reset() {
        TroopNet.units = List.of();
        TroopNet.research = new TroopNet.Progress(0, -1, 0);
        power = new Power(0, 0, 0, 0, List.of(), List.of());
        buildings = List.of();
        latest = new Sync(0, 0, 0, 0, 0, 0, false, BlockPos.ZERO);
    }

    public record Place(int building, BlockPos pos) implements CustomPacketPayload {
        public static final Type<Place> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "place"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Place> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.building);
                    buf.writeBlockPos(p.pos);
                },
                buf -> new Place(buf.readVarInt(), buf.readBlockPos()));

        @Override
        public Type<Place> type() {
            return TYPE;
        }
    }

    public record Sync(int wood, int stone, int food, int gold, int civils, int housing,
                       boolean founded, BlockPos origin)
            implements CustomPacketPayload {
        public static final Type<Sync> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "sync"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Sync> CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeVarInt(s.wood);
                    buf.writeVarInt(s.stone);
                    buf.writeVarInt(s.food);
                    buf.writeVarInt(s.gold);
                    buf.writeVarInt(s.civils);
                    buf.writeVarInt(s.housing);
                    buf.writeBoolean(s.founded);
                    buf.writeBlockPos(s.origin);
                },
                buf -> new Sync(buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        buf.readBoolean(), buf.readBlockPos()));

        @Override
        public Type<Sync> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        registrar.playToClient(Sync.TYPE, Sync.CODEC,
                (payload, context) -> context.enqueueWork(() -> latest = payload));
        registrar.playToClient(Buildings.TYPE, Buildings.CODEC,
                (payload, context) -> context.enqueueWork(() -> buildings = payload.list()));
        registrar.playToClient(Power.TYPE, Power.CODEC,
                (payload, context) -> context.enqueueWork(() -> power = payload));
        TroopNet.register(registrar);
        registrar.playToServer(Place.TYPE, Place.CODEC,
                (payload, context) -> context.enqueueWork(() -> {
                    // El servidor no confía en el cliente: valida índice, dimensión y distancia.
                    if (!(context.player() instanceof ServerPlayer player)) return;
                    if (player.isSpectator() || player.level().dimension() != Level.OVERWORLD) return;
                    Colony colony = Colony.get(player.serverLevel());
                    String message;
                    if (payload.building() == -1) {
                        message = colony.deposit(player);
                    } else {
                        BuildingType[] types = BuildingType.values();
                        if (payload.building() < 0 || payload.building() >= types.length) return;
                        if (!player.blockPosition().closerThan(payload.pos(), 160)) return;
                        message = colony.place(player.serverLevel(), types[payload.building()], payload.pos());
                    }
                    player.displayClientMessage(Component.literal(message), true);
                }));
    }
}
