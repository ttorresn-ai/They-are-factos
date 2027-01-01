package com.ejemplo.rtscolony.ai;

import com.ejemplo.rtscolony.BuildingType;
import com.ejemplo.rtscolony.Colony;
import com.ejemplo.rtscolony.RtsColony;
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
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/** Mensajes de la IA. Los campos estáticos guardan lo que recibe el cliente. */
public final class AiNet {
    /** Texto reservado: pide a un cargo sus datos sin pasar por la IA. */
    public static final String REPORT = "/informe";

    public record PlanInfo(int id, String name, int size, int wood, int stone) {}

    public record Line(String speaker, String text) {}

    public static List<PlanInfo> plans = List.of();
    public static final List<Line> chat = new ArrayList<>();
    /** Personalidad del NPC consultado: id de entidad y rol ("" = ninguna). */
    public static int roleEntity = -1;
    public static String role = "";

    public static void reset() {
        plans = List.of();
        chat.clear();
        roleEntity = -1;
        role = "";
    }

    private static <T extends CustomPacketPayload> CustomPacketPayload.Type<T> id(String path) {
        return new CustomPacketPayload.Type<>(ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, path));
    }

    /** design: la frase pide un edificio; size: módulos por lado. */
    public record Say(int entity, String text, boolean design, int size) implements CustomPacketPayload {
        public static final Type<Say> TYPE = id("ai_say");
        static final StreamCodec<RegistryFriendlyByteBuf, Say> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeInt(p.entity);
                    buf.writeUtf(p.text, 300);
                    buf.writeBoolean(p.design);
                    buf.writeVarInt(p.size);
                },
                buf -> new Say(buf.readInt(), buf.readUtf(300), buf.readBoolean(), buf.readVarInt()));

        @Override
        public Type<Say> type() {
            return TYPE;
        }
    }

    /** Empieza o termina una conversación por voz; entity = -1 solo termina. */
    public record Listen(int entity) implements CustomPacketPayload {
        public static final Type<Listen> TYPE = id("ai_listen");
        static final StreamCodec<RegistryFriendlyByteBuf, Listen> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeInt(p.entity), buf -> new Listen(buf.readInt()));

        @Override
        public Type<Listen> type() {
            return TYPE;
        }
    }

    /** role: nombre del rol, "" para quitarlo o "?" para consultarlo. */
    public record SetRole(int entity, String role, String custom) implements CustomPacketPayload {
        public static final Type<SetRole> TYPE = id("ai_role");
        static final StreamCodec<RegistryFriendlyByteBuf, SetRole> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeInt(p.entity);
                    buf.writeUtf(p.role, 20);
                    buf.writeUtf(p.custom, 200);
                },
                buf -> new SetRole(buf.readInt(), buf.readUtf(20), buf.readUtf(200)));

        @Override
        public Type<SetRole> type() {
            return TYPE;
        }
    }

    public record PlacePlan(int plan, BlockPos pos) implements CustomPacketPayload {
        public static final Type<PlacePlan> TYPE = id("ai_place");
        static final StreamCodec<RegistryFriendlyByteBuf, PlacePlan> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.plan);
                    buf.writeBlockPos(p.pos);
                },
                buf -> new PlacePlan(buf.readVarInt(), buf.readBlockPos()));

        @Override
        public Type<PlacePlan> type() {
            return TYPE;
        }
    }

    public record Reply(String speaker, String text) implements CustomPacketPayload {
        public static final Type<Reply> TYPE = id("ai_reply");
        static final StreamCodec<RegistryFriendlyByteBuf, Reply> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeUtf(p.speaker, 40);
                    buf.writeUtf(p.text, 1000);
                },
                buf -> new Reply(buf.readUtf(40), buf.readUtf(1000)));

        @Override
        public Type<Reply> type() {
            return TYPE;
        }
    }

    public record Role(int entity, String role) implements CustomPacketPayload {
        public static final Type<Role> TYPE = id("ai_info");
        static final StreamCodec<RegistryFriendlyByteBuf, Role> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeInt(p.entity);
                    buf.writeUtf(p.role, 20);
                },
                buf -> new Role(buf.readInt(), buf.readUtf(20)));

        @Override
        public Type<Role> type() {
            return TYPE;
        }
    }

    public record Plans(List<PlanInfo> list) implements CustomPacketPayload {
        public static final Type<Plans> TYPE = id("ai_plans");
        static final StreamCodec<RegistryFriendlyByteBuf, Plans> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.list.size());
                    for (PlanInfo i : p.list) {
                        buf.writeVarInt(i.id());
                        buf.writeUtf(i.name(), 40);
                        buf.writeVarInt(i.size());
                        buf.writeVarInt(i.wood());
                        buf.writeVarInt(i.stone());
                    }
                },
                buf -> {
                    List<PlanInfo> list = new ArrayList<>();
                    for (int n = buf.readVarInt(); n > 0; n--) {
                        list.add(new PlanInfo(buf.readVarInt(), buf.readUtf(40), buf.readVarInt(),
                                buf.readVarInt(), buf.readVarInt()));
                    }
                    return new Plans(list);
                });

        @Override
        public Type<Plans> type() {
            return TYPE;
        }
    }

    public static void register(PayloadRegistrar registrar) {
        registrar.playToClient(Reply.TYPE, Reply.CODEC, (p, context) -> context.enqueueWork(() -> {
            chat.add(new Line(p.speaker(), p.text()));
            while (chat.size() > 60) chat.remove(0);
        }));
        registrar.playToClient(Role.TYPE, Role.CODEC, (p, context) -> context.enqueueWork(() -> {
            roleEntity = p.entity();
            role = p.role();
        }));
        registrar.playToClient(Plans.TYPE, Plans.CODEC,
                (p, context) -> context.enqueueWork(() -> plans = p.list()));
        registrar.playToServer(Say.TYPE, Say.CODEC, (p, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) AiService.say(player, p);
        }));
        registrar.playToServer(Listen.TYPE, Listen.CODEC, (p, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) Voice.toggle(player, p.entity());
        }));
        registrar.playToServer(SetRole.TYPE, SetRole.CODEC, (p, context) -> context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player && allowed(player)) AiService.setRole(player, p);
        }));
        registrar.playToServer(PlacePlan.TYPE, PlacePlan.CODEC, (p, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof ServerPlayer player) || !allowed(player)) return;
            if (!player.blockPosition().closerThan(p.pos(), 160)) {
                player.displayClientMessage(Component.literal(com.ejemplo.rtscolony.Network.LEJOS), true);
                return;
            }
            AiData.Plan plan = AiData.get(player.serverLevel()).plan(p.plan());
            if (plan == null) return;
            BuildingType type = plan.size() == 2 ? BuildingType.DESIGN_BIG : BuildingType.DESIGN_SMALL;
            player.displayClientMessage(Component.literal(Colony.get(player.serverLevel())
                    .place(player.serverLevel(), type, p.pos(), plan)), true);
        }));
    }

    private static boolean allowed(ServerPlayer player) {
        return !player.isSpectator() && player.isAlive() && player.level().dimension() == Level.OVERWORLD;
    }
}
