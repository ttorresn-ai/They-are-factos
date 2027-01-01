package com.ejemplo.rtscolony;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Lo que muestra el radar en el cliente. */
public final class RadarNet {
    private RadarNet() {}

    public static final int HORDE = 0, CIVILS = 1, SUMINISTROS = 2;

    /** name: clave de traducción, o texto tal cual si literal. */
    public record Part(String name, boolean literal, int amount) {}

    /**
     * count: -1 sin identificar. eta: segundos hasta la ciudad, -1 desconocido. progress: % del reconocimiento.
     * estimated: la composición es la probable, no la contada.
     */
    public record Contact(int kind, int x, int z, int count, int eta, boolean incoming, boolean estimated,
                          int progress, List<Part> parts) {}

    public record State(boolean online, int range, int x, int z, int scouts, List<Contact> contacts)
            implements CustomPacketPayload {
        public static final Type<State> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "radar"));
        public static final StreamCodec<RegistryFriendlyByteBuf, State> CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeBoolean(s.online);
                    buf.writeVarInt(s.range);
                    buf.writeInt(s.x);
                    buf.writeInt(s.z);
                    buf.writeVarInt(s.scouts);
                    buf.writeVarInt(s.contacts.size());
                    for (Contact c : s.contacts) {
                        for (int v : new int[] {c.kind, c.x, c.z, c.count, c.eta, c.progress}) buf.writeInt(v);
                        buf.writeBoolean(c.incoming);
                        buf.writeBoolean(c.estimated);
                        buf.writeVarInt(c.parts.size());
                        for (Part p : c.parts) {
                            buf.writeUtf(p.name);
                            buf.writeBoolean(p.literal);
                            buf.writeVarInt(p.amount);
                        }
                    }
                },
                buf -> {
                    boolean online = buf.readBoolean();
                    int range = buf.readVarInt(), x = buf.readInt(), z = buf.readInt(), scouts = buf.readVarInt();
                    List<Contact> contacts = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        int kind = buf.readInt(), cx = buf.readInt(), cz = buf.readInt(), count = buf.readInt(),
                                eta = buf.readInt(), progress = buf.readInt();
                        boolean incoming = buf.readBoolean(), estimated = buf.readBoolean();
                        List<Part> parts = new ArrayList<>();
                        for (int j = buf.readVarInt(); j > 0; j--) {
                            parts.add(new Part(buf.readUtf(), buf.readBoolean(), buf.readVarInt()));
                        }
                        contacts.add(new Contact(kind, cx, cz, count, eta, incoming, estimated, progress, parts));
                    }
                    return new State(online, range, x, z, scouts, contacts);
                });

        @Override
        public Type<State> type() {
            return TYPE;
        }
    }

    public static final State OFF = new State(false, 0, 0, 0, 0, List.of());

    /** Último estado recibido. */
    public static State state = OFF;

    static void register(PayloadRegistrar registrar) {
        registrar.playToClient(State.TYPE, State.CODEC,
                (payload, context) -> context.enqueueWork(() -> state = payload));
    }
}
