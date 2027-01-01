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

    /** Última vista de Misiones y Modo Historia recibida por el cliente (T34). */
    public static Misiones.Vista misiones = Misiones.Vista.vacia();

    /** Avisos épicos pendientes de reproducir en el cliente (los consume UnitVoice.tickAvisos). */
    public static final java.util.ArrayDeque<VozEpica.Aviso> avisosVoz = new java.util.ArrayDeque<>();
    private static final int MAX_AVISOS_VOZ = 8;
    public static final String LEJOS = "Demasiado lejos: acerca tu personaje (máximo 160 bloques)";

    public record Info(int type, int cx, int cz, int level, int height, int defense, int maxDefense,
                       int health, int maxHealth, boolean complete, boolean infected, boolean paused,
                       boolean biomass) {
        public BuildingType buildingType() {
            return BuildingType.values()[type];
        }

        private void write(RegistryFriendlyByteBuf buf) {
            // Celdas pueden ser negativas; escritura directa para no crear un int[] por edificio.
            buf.writeInt(type);
            buf.writeInt(cx);
            buf.writeInt(cz);
            buf.writeInt(level);
            buf.writeInt(height);
            buf.writeInt(defense);
            buf.writeInt(maxDefense);
            buf.writeInt(health);
            buf.writeInt(maxHealth);
            buf.writeBoolean(complete);
            buf.writeBoolean(infected);
            buf.writeBoolean(paused);
            buf.writeBoolean(biomass);
        }

        private static Info read(RegistryFriendlyByteBuf buf) {
            return new Info(buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readInt(), buf.readInt(), buf.readInt(), buf.readInt(),
                    buf.readBoolean(), buf.readBoolean(), buf.readBoolean(), buf.readBoolean());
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

        @Override
        public boolean equals(Object o) {
            return o instanceof Power p && energy == p.energy && capacity == p.capacity
                    && generation == p.generation && demand == p.demand
                    && SyncGate.sameCells(covered, p.covered)
                    && java.util.Objects.equals(wires, p.wires);
        }

        @Override
        public int hashCode() {
            int h = java.util.Objects.hash(energy, capacity, generation, demand, wires);
            return 31 * h + SyncGate.cellsHash(covered);
        }
    }

    public record Yield(int cx, int cz, String text) {}

    /** Último estado de la economía. */
    public static Econ econ = emptyEcon();

    private static Econ emptyEcon() {
        int n = Economy.Resource.values().length;
        return new Econ(new int[n], new int[n], Economy.BASE_CAP, 0, 0, Economy.CYCLE_SECONDS, 0, 0, 0, List.of());
    }

    public record Econ(int[] stock, int[] net, int cap, int population, int jobs, int seconds,
                       int income, int expenses, int daySeconds, List<Yield> yields) implements CustomPacketPayload {
        public static final Type<Econ> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "econ"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Econ> CODEC = StreamCodec.of(
                (buf, e) -> {
                    buf.writeVarIntArray(e.stock);
                    buf.writeVarIntArray(e.net);
                    buf.writeVarInt(e.cap);
                    buf.writeVarInt(e.population);
                    buf.writeVarInt(e.jobs);
                    buf.writeVarInt(e.seconds);
                    buf.writeVarInt(e.income);
                    buf.writeVarInt(e.expenses);
                    buf.writeVarInt(e.daySeconds);
                    buf.writeVarInt(e.yields.size());
                    for (Yield y : e.yields) {
                        buf.writeInt(y.cx());
                        buf.writeInt(y.cz());
                        buf.writeUtf(y.text());
                    }
                },
                buf -> {
                    int[] stock = buf.readVarIntArray(), net = buf.readVarIntArray();
                    int cap = buf.readVarInt(), population = buf.readVarInt();
                    int jobs = buf.readVarInt(), seconds = buf.readVarInt();
                    int income = buf.readVarInt(), expenses = buf.readVarInt(), daySeconds = buf.readVarInt();
                    List<Yield> yields = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) {
                        yields.add(new Yield(buf.readInt(), buf.readInt(), buf.readUtf()));
                    }
                    return new Econ(stock, net, cap, population, jobs, seconds, income, expenses, daySeconds, yields);
                });

        @Override
        public Type<Econ> type() {
            return TYPE;
        }
    }

    public static void reset() {
        roads = List.of();
        econ = emptyEcon();
        TroopNet.units = List.of();
        RuinNet.marks = List.of();
        RuinNet.sites = List.of();
        RadarNet.state = RadarNet.OFF;
        com.ejemplo.rtscolony.sbw.SwNet.orders = List.of();
        com.ejemplo.rtscolony.ai.AiNet.reset();
        TroopNet.research = new TroopNet.Progress(0, -1, 0);
        power = new Power(0, 0, 0, 0, List.of(), List.of());
        buildings = List.of();
        misiones = Misiones.Vista.vacia();
        avisosVoz.clear();
        latest = new Sync(0, 0, 0, 0, 0, 0, false, BlockPos.ZERO);
    }

    /** Aviso épico off-line (horda, victoria o derrota) que el cliente reproduce y subtitula. */
    public record AvisoVoz(int aviso) implements CustomPacketPayload {
        public static final Type<AvisoVoz> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "aviso_voz"));
        public static final StreamCodec<RegistryFriendlyByteBuf, AvisoVoz> CODEC = StreamCodec.of(
                (buf, p) -> buf.writeVarInt(p.aviso),
                buf -> new AvisoVoz(buf.readVarInt()));

        @Override
        public Type<AvisoVoz> type() {
            return TYPE;
        }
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

    /** Módulos con túnel, para la vista de rayos X. */
    public static List<int[]> tunnels = List.of();

    public record Tunnels(List<int[]> cells) implements CustomPacketPayload {
        public static final Type<Tunnels> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "tunnels"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Tunnels> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.cells.size());
                    for (int[] c : p.cells) {
                        buf.writeInt(c[0]);
                        buf.writeInt(c[1]);
                        buf.writeInt(c[2]);
                    }
                },
                buf -> {
                    List<int[]> cells = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) cells.add(new int[] {buf.readInt(), buf.readInt(), buf.readInt()});
                    return new Tunnels(cells);
                });

        @Override
        public Type<Tunnels> type() {
            return TYPE;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Tunnels t && SyncGate.sameCells(cells, t.cells);
        }

        @Override
        public int hashCode() {
            return SyncGate.cellsHash(cells);
        }
    }

    /** Estado de los depósitos para el panel RTS (ver Colony.sendCargo). */
    public static List<int[]> cargo = List.of();

    public record Cargo(List<int[]> depots) implements CustomPacketPayload {
        public static final Type<Cargo> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "cargo"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Cargo> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.depots.size());
                    p.depots.forEach(buf::writeVarIntArray);
                },
                buf -> {
                    List<int[]> depots = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) depots.add(buf.readVarIntArray());
                    return new Cargo(depots);
                });

        @Override
        public Type<Cargo> type() {
            return TYPE;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Cargo c && SyncGate.sameCells(depots, c.depots);
        }

        @Override
        public int hashCode() {
            return SyncGate.cellsHash(depots);
        }
    }

    public record SetCargo(int cx, int cz, int what) implements CustomPacketPayload {
        public static final Type<SetCargo> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "set_cargo"));
        public static final StreamCodec<RegistryFriendlyByteBuf, SetCargo> CODEC = StreamCodec.of(
                (buf, s) -> {
                    buf.writeInt(s.cx);
                    buf.writeInt(s.cz);
                    buf.writeVarInt(s.what);
                },
                buf -> new SetCargo(buf.readInt(), buf.readInt(), buf.readVarInt()));

        @Override
        public Type<SetCargo> type() {
            return TYPE;
        }
    }

    /** Módulos con calle, para el tráfico y los peatones decorativos del cliente. */
    public static List<int[]> roads = List.of();

    public record Roads(List<int[]> cells) implements CustomPacketPayload {
        public static final Type<Roads> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "roads"));
        public static final StreamCodec<RegistryFriendlyByteBuf, Roads> CODEC = StreamCodec.of(
                (buf, p) -> {
                    buf.writeVarInt(p.cells.size());
                    for (int[] c : p.cells) {
                        buf.writeInt(c[0]);
                        buf.writeInt(c[1]);
                    }
                },
                buf -> {
                    List<int[]> cells = new ArrayList<>();
                    for (int i = buf.readVarInt(); i > 0; i--) cells.add(new int[] {buf.readInt(), buf.readInt()});
                    return new Roads(cells);
                });

        @Override
        public Type<Roads> type() {
            return TYPE;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Roads r && SyncGate.sameCells(cells, r.cells);
        }

        @Override
        public int hashCode() {
            return SyncGate.cellsHash(cells);
        }
    }

    /** Vista de Misiones y Modo Historia (T34) enviada cuando cambia o al entrar un jugador. */
    public record MisionesSync(Misiones.Vista vista) implements CustomPacketPayload {
        public static final Type<MisionesSync> TYPE = new Type<>(
                ResourceLocation.fromNamespaceAndPath(RtsColony.MODID, "misiones"));
        public static final StreamCodec<RegistryFriendlyByteBuf, MisionesSync> CODEC = StreamCodec.of(
                (buf, p) -> writeVista(buf, p.vista() == null ? Misiones.Vista.vacia() : p.vista()),
                buf -> new MisionesSync(readVista(buf)));

        private static void writeVista(RegistryFriendlyByteBuf buf, Misiones.Vista v) {
            buf.writeBoolean(v.fundada());
            buf.writeUtf(v.arco());
            buf.writeUtf(v.premisa());
            buf.writeUtf(v.consejero());
            buf.writeVarInt(v.capitulo());
            buf.writeVarInt(v.capitulos());
            buf.writeVarInt(v.activasMax());
            buf.writeVarInt(v.misiones().size());
            for (Misiones.MisionVista m : v.misiones()) {
                buf.writeVarInt(m.id());
                buf.writeUtf(m.titulo());
                buf.writeUtf(m.descripcion());
                buf.writeUtf(m.origen());
                buf.writeUtf(m.perfil());
                buf.writeUtf(m.recompensa());
                buf.writeUtf(m.progreso());
                buf.writeVarInt(m.actual());
                buf.writeVarInt(m.total());
                buf.writeVarInt(m.diaLimite());
                buf.writeBoolean(m.reactiva());
                buf.writeBoolean(m.caducada());
            }
            buf.writeVarInt(v.historial().size());
            for (String h : v.historial()) buf.writeUtf(h);
            buf.writeVarInt(v.completadas());
            buf.writeVarInt(v.fallidas());
            buf.writeVarInt(v.arcosCompletados());
        }

        private static Misiones.Vista readVista(RegistryFriendlyByteBuf buf) {
            boolean fundada = buf.readBoolean();
            String arco = buf.readUtf(), premisa = buf.readUtf(), consejero = buf.readUtf();
            int capitulo = buf.readVarInt(), capitulos = buf.readVarInt(), activasMax = buf.readVarInt();
            int count = Math.min(64, buf.readVarInt());
            List<Misiones.MisionVista> misiones = new ArrayList<>(count);
            for (int i = 0; i < count; i++) {
                misiones.add(new Misiones.MisionVista(buf.readVarInt(), buf.readUtf(), buf.readUtf(),
                        buf.readUtf(), buf.readUtf(), buf.readUtf(), buf.readUtf(),
                        buf.readVarInt(), buf.readVarInt(), buf.readVarInt(),
                        buf.readBoolean(), buf.readBoolean()));
            }
            int hCount = Math.min(128, buf.readVarInt());
            List<String> historial = new ArrayList<>(hCount);
            for (int i = 0; i < hCount; i++) historial.add(buf.readUtf());
            int completadas = buf.readVarInt(), fallidas = buf.readVarInt(), arcos = buf.readVarInt();
            return new Misiones.Vista(fundada, arco, premisa, consejero, capitulo, capitulos,
                    activasMax, misiones, completadas, fallidas, arcos, historial);
        }

        @Override
        public Type<MisionesSync> type() {
            return TYPE;
        }
    }

    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar("1");
        CombatFx.register(registrar);
        registrar.playToClient(MisionesSync.TYPE, MisionesSync.CODEC,
                (payload, context) -> context.enqueueWork(() -> misiones = payload.vista()));
        registrar.playToClient(Sync.TYPE, Sync.CODEC,
                (payload, context) -> context.enqueueWork(() -> latest = payload));
        registrar.playToClient(Buildings.TYPE, Buildings.CODEC,
                (payload, context) -> context.enqueueWork(() -> buildings = payload.list()));
        FronteraDots.payloads(registrar);
        registrar.playToClient(Power.TYPE, Power.CODEC,
                (payload, context) -> context.enqueueWork(() -> power = payload));
        registrar.playToClient(Econ.TYPE, Econ.CODEC,
                (payload, context) -> context.enqueueWork(() -> econ = payload));
        registrar.playToClient(Tunnels.TYPE, Tunnels.CODEC,
                (payload, context) -> context.enqueueWork(() -> tunnels = payload.cells()));
        registrar.playToClient(Cargo.TYPE, Cargo.CODEC,
                (payload, context) -> context.enqueueWork(() -> cargo = payload.depots()));
        registrar.playToServer(SetCargo.TYPE, SetCargo.CODEC, (payload, context) -> context.enqueueWork(() -> {
            if (!(context.player() instanceof net.minecraft.server.level.ServerPlayer player) || player.isSpectator()
                    || player.level().dimension() != net.minecraft.world.level.Level.OVERWORLD) return;
            Colony.get(player.serverLevel()).setCargo(player.serverLevel(), payload.cx(), payload.cz(), payload.what());
        }));
        registrar.playToClient(Roads.TYPE, Roads.CODEC,
                (payload, context) -> context.enqueueWork(() -> roads = payload.cells()));
        registrar.playToClient(AvisoVoz.TYPE, AvisoVoz.CODEC, (payload, context) -> context.enqueueWork(() -> {
            VozEpica.Aviso[] todos = VozEpica.Aviso.values();
            if (payload.aviso() >= 0 && payload.aviso() < todos.length && avisosVoz.size() < MAX_AVISOS_VOZ) {
                avisosVoz.add(todos[payload.aviso()]);
            }
        }));
        TroopNet.register(registrar);
        RuinNet.register(registrar);
        RadarNet.register(registrar);
        com.ejemplo.rtscolony.sbw.SwNet.register(registrar);
        com.ejemplo.rtscolony.ai.AiNet.register(registrar);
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
                        if (!player.blockPosition().closerThan(payload.pos(), 160)) {
                            player.displayClientMessage(Component.literal(LEJOS), true);
                            return;
                        }
                        boolean founded = colony.founded();
                        message = colony.place(player.serverLevel(), types[payload.building()], payload.pos());
                        if (!founded && colony.founded()) colony.welcome(player.serverLevel(), player.getUUID());
                    }
                    player.displayClientMessage(Component.literal(message), true);
                }));
    }
}
